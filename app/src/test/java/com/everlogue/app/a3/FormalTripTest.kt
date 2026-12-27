package com.everlogue.app.a3

import everlogue.contracts.*
import everlogue.trip.dynamic.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.io.File

class FormalTripTest {
    private val source=MediaAssetReader { Outcome.Success(MediaAsset(it,"demo-01","PHOTO",false)) }
    private val photo=TaskDefinition("photo",TaskType.PHOTO,allowedTagIds=setOf("lake"))
    private val bank=DynamicStop("stop_1","bank",listOf(Instance("item_1","photo","event_1")))
    private val market=DynamicStop("stop_2","market",listOf(Instance("item_2","listen","event_2",
        listOf(setOf("trust")),setOf("heard"),mapOf("keep" to setOf("private")))))
    private val plan=DynamicPlan("demo-01",listOf(bank,market),listOf(photo,
        TaskDefinition("listen",TaskType.DIALECT,allowedPhraseIds=setOf("near"))),
        EndingRule("reunited",listOf(setOf("trust","heard"))),setOf("trust"),
        PackIdentity("fixture_lake",1),TripRevision(1,3))

    @Test fun adjustmentUsesOriginalRevision() {
        val capture=Capture("trip",TripRevision(2,7),"stop","instance","task","event")
        val base=adjustmentBody(capture,PackIdentity("scene",4)).getJSONObject("base")
        assertEquals("trip",base.getString("tripId"))
        assertEquals(7L,base.getLong("stateVersion"))
        assertEquals(2L,base.getLong("planVersion"))
        assertEquals(4,base.getInt("scenePackVersion"))
    }

    @Test fun repairInvalidatesCapture()=runBlocking {
        val file="backend/tests/fixtures/p04/confirm.json"
        val json=JSONObject(listOf(File(file),File("../"+file)).first{it.isFile}.readText())
            .getJSONObject("success").getJSONObject("request").getJSONObject("proposal").toString()
        val service=(TripService.startDynamic(plan,source,RepairVerifier { _,_->listOf(market) }) as Outcome.Success).value
        val scope=CoroutineScope(coroutineContext+Job())
        try {
            val ui=FormalTrip(service,scope)
            val original=ui.snapshot.first{it!=null}!!
            val old=PhotoSubmission(original.capture()!!,"asset","lake")
            ui.inspect(json)
            assertEquals(original,service.observeTrip().first())
            ui.accept(ui.preview.value!!)
            val fresh=ui.snapshot.first{it?.revision==TripRevision(2,4)}!!
            assertEquals("item_2",fresh.capture()!!.instance)
            ui.submit(old)
            assertTrue(ui.notice.value.contains("失效"))
            assertEquals(setOf("trust"),fresh.facts)
        } finally {scope.cancel()}
    }

    @Test fun photoReplay()=runBlocking {
        val service=(TripService.startDynamic(plan,source) as Outcome.Success).value
        val scope=CoroutineScope(coroutineContext+Job())
        try {
            val ui=FormalTrip(service,scope)
            ui.arrive(service.observeTrip().first().capture()!!,ArrivalCommand("a","demo-01","stop_1",ArrivalSource.GPS))
            val attempt=PhotoSubmission(service.observeTrip().first().capture()!!,"asset","lake")
            ui.submit(attempt)
            val after=service.observeTrip().first()
            assertTrue("item_1" in after.taskResults)
            ui.submit(attempt)
            assertEquals(after,service.observeTrip().first())
            ui.submit(attempt.copy(asset="changed"))
            assertTrue(ui.notice.value.contains("冲突"))
        } finally {scope.cancel()}
    }
}
