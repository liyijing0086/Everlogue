package com.everlogue.app.route

import everlogue.contracts.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

class RouteServiceTest {
    private val a=Place("a","First",30.25,120.15,"WGS84",null)
    private val b=Place("b","Second",30.26,120.15,"WGS84",70.0)
    private val stops=listOf(RouteStop("one","a","photo"),RouteStop("two","b","dialect"))
    private val pack=ScenePack("test",1,1,listOf(a,b),emptyList(),listOf(
        TaskDefinition("photo",TaskType.PHOTO),TaskDefinition("dialect",TaskType.DIALECT)),emptyList(),emptyList(),stops)
    private fun service(pack:ScenePack=this.pack, fixes:()->Flow<LocationFix> = {emptyFlow()}) =
        DefaultRouteService(object:ScenePackRepository {
            override suspend fun loadScenePack(scenePackId:String,scenePackVersion:Int)=Outcome.Success(pack)
        },fixes,{10_000L})
    private fun fix(lat:Double=30.25,accuracy:Double=5.0,t:Long=1_000)=LocationFix(GeoPoint(lat,120.15),accuracy,t)

    @Test fun sharedRouteRequestExamplesMatchContract()=runBlocking {
        val loader=javaClass.classLoader!!
        val scene=loader.getResourceAsStream("v1/scene.json")!!.bufferedReader().use { it.readText() }
        val examples=org.json.JSONArray(loader.getResourceAsStream("route-requests.json")!!.bufferedReader().use { it.readText() })
        val service=DefaultRouteService(everlogue.trip.FixtureScenePackRepository(scene),{emptyFlow()},{0L})
        for(i in 0 until examples.length()) {
            val example=examples.getJSONObject(i)
            val r=example.getJSONObject("request")
            val result=service.planRoute(RouteRequest(r.getString("scenePackId"),r.getInt("scenePackVersion"),
                r.getString("startPoint"),r.getString("endPoint")))
            if(example.has("expectedError")) assertEquals(example.getString("expectedError"),(result as Outcome.Failure).code.name)
            else {
                val expected=example.getJSONArray("expectedStopIds")
                assertEquals((0 until expected.length()).map { expected.getString(it) },(result as Outcome.Success).value.stops.map { it.stopId })
            }
        }
    }

    @Test fun stableFixesNeedTimeAndConfigurableRadius() {
        val filter=ArrivalFilter(a)
        assertFalse(filter.accept(fix(),1_000))
        assertFalse(filter.accept(fix(t=2_000),2_000))
        assertTrue(filter.accept(fix(t=3_000),3_000))
        val narrow=ArrivalFilter(a,ArrivalConfig(defaultRadiusMeters=2.0))
        assertFalse(narrow.accept(fix(),1_000))
        assertFalse(narrow.accept(fix(t=4_000),4_000))
        val configured=ArrivalFilter(a.copy(triggerRadiusMeters=80.0),ArrivalConfig(defaultRadiusMeters=2.0))
        assertFalse(configured.accept(fix(),1_000))
        assertTrue(configured.accept(fix(t=4_000),4_000))
    }
    @Test fun poorStaleFutureInvalidAndJumpFixesDoNotArrive() {
        val filter=ArrivalFilter(a)
        assertFalse(filter.accept(fix(accuracy=100.0),1_000))
        assertFalse(filter.accept(fix(accuracy=Double.NaN),1_000))
        assertFalse(filter.accept(fix(t=1_000),30_000))
        assertFalse(filter.accept(fix(t=4_000),3_000))
        assertFalse(filter.accept(fix(lat=Double.NaN),1_000))
        assertFalse(filter.accept(fix(lat=30.30),1_000))
        assertFalse(filter.accept(fix(t=3_000),3_000))
        assertFalse(filter.accept(fix(t=5_000),5_000))
    }
    @Test fun uncertaintyAndOutsideResetConfirmation() {
        val filter=ArrivalFilter(a)
        assertFalse(filter.accept(fix(),1_000))
        assertFalse(filter.accept(fix(lat=30.2504,accuracy=10.0,t=5_000),5_000))
        assertFalse(filter.accept(fix(t=9_000),9_000))
        assertTrue(filter.accept(fix(t=11_000),11_000))
    }
    @Test fun gcjConversionMatchesKnownReferenceAndRoundTrips() {
        val wgs=GeoPoint(39.908823,116.397470)
        val gcj=LocationArrivalPolicy.gcj02(wgs)
        assertEquals(39.9102265,gcj.latitude,0.000001)
        assertEquals(116.4037135,gcj.longitude,0.000001)
        val restored=LocationArrivalPolicy.wgs84(Place("x","x",gcj.latitude,gcj.longitude,"GCJ02"))!!
        assertTrue(LocationArrivalPolicy.distance(wgs,restored)<0.5)
        assertNull(LocationArrivalPolicy.wgs84(a.copy(coordinateSystem="BD09")))
    }
    @Test fun endpointsKeepRequiredStopsAndRejectReversalAndInvalidCoordinates()=runBlocking {
        val service=service()
        val request=RouteRequest("test",1,"a","b")
        val normal=(service.planRoute(request) as Outcome.Success).value
        val custom=(service.planRoute(request.copy(startPoint="wgs84:30.24,120.15")) as Outcome.Success).value
        assertEquals(stops,custom.stops)
        assertTrue(custom.walkingDurationMinutes>normal.walkingDurationMinutes)
        assertEquals(custom.walkingDurationMinutes+25,custom.estimatedTotalMinutes)
        assertTrue(service.planRoute(request.copy(startPoint="b")) is Outcome.Failure)
        assertTrue(service.planRoute(request.copy(endPoint="a")) is Outcome.Failure)
        assertTrue(service.planRoute(request.copy(startPoint="wgs84:NaN,120")) is Outcome.Failure)
        assertTrue(service(pack.copy(stops=stops.reversed())).planRoute(request) is Outcome.Failure)
    }
    @Test fun unverifiedCoordinatesKeepOfflinePlanButCannotEmitArrival()=runBlocking {
        val service=service(pack.copy(places=listOf(a.copy(latitude=null),b)))
        assertEquals(20,(service.planRoute(RouteRequest("test",1,"a","b")) as Outcome.Success).value.walkingDurationMinutes)
        try { service.observeArrivals(stops[0]).first(); fail("Unverified coordinate must fail") }
        catch (_: IllegalStateException) { }
    }
    @Test fun arrivalEmitsOnlyTargetOnceAndReleasesSource()=runBlocking {
        var released=false
        val service=service(fixes={flow {
            try { emit(fix(t=5_000));emit(fix(t=7_000));emit(fix(t=9_000)) }
            finally {released=true}
        }})
        service.bind("test",1)
        assertEquals(listOf(ArrivalCandidate("one")),service.observeArrivals(stops[0]).toList())
        assertTrue(released)
    }
    @Test fun cancelOldTargetAndLeaveReleaseObservation()=runBlocking {
        var active=0
        val service=service(fixes={flow { active++; try { awaitCancellation() } finally {active--} }})
        service.bind("test",1)
        val old=launch(start=CoroutineStart.UNDISPATCHED) { service.observeArrivals(stops[0]).collect() }
        assertEquals(1,active)
        old.cancelAndJoin()
        val next=launch(start=CoroutineStart.UNDISPATCHED) { service.observeArrivals(stops[1]).collect() }
        assertEquals(1,active)
        next.cancelAndJoin()
        assertEquals(0,active)
    }
}
