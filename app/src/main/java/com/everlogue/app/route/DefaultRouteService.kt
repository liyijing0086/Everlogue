package com.everlogue.app.route

import everlogue.contracts.*
import kotlinx.coroutines.flow.*
import kotlin.math.ceil

/** Map failures do not affect the offline ordered itinerary. */
class DefaultRouteService(private val scenes: ScenePackRepository,
    private val fixes: () -> Flow<LocationFix>, private val now: () -> Long,
    private val config: ArrivalConfig = ArrivalConfig()) : RouteService {
    private var places: Map<String,Place> = emptyMap()
    suspend fun bind(scenePackId: String, version: Int): Outcome<ScenePack> {
        val loaded=scenes.loadScenePack(scenePackId,version)
        places=if(loaded is Outcome.Success) loaded.value.places.associateBy { it.placeId } else emptyMap()
        return loaded
    }
    override suspend fun planRoute(request: RouteRequest): Outcome<RoutePlan> {
        val pack=when(val loaded=bind(request.scenePackId,request.scenePackVersion)) {
            is Outcome.Success -> loaded.value
            is Outcome.Failure -> return loaded
        }
        val stops=pack.stops
        if(stops.size!=2 || stops.map { it.stopId }.distinct().size!=2 ||
            pack.taskDefinitions.singleOrNull { it.taskId==stops[0].taskId }?.taskType!=TaskType.PHOTO ||
            pack.taskDefinitions.singleOrNull { it.taskId==stops[1].taskId }?.taskType!=TaskType.DIALECT ||
            (request.startPoint !in places && LocationArrivalPolicy.endpoint(request.startPoint,places)==null) ||
            (request.endPoint !in places && LocationArrivalPolicy.endpoint(request.endPoint,places)==null) ||
            request.startPoint==stops.last().placeId || request.endPoint==stops.first().placeId)
            return Outcome.Failure(ErrorCode.INVALID_INPUT,"起终点不得倒置必做站点顺序")
        val points=(listOf(request.startPoint)+stops.map { it.placeId }+request.endPoint)
            .map { LocationArrivalPolicy.endpoint(it,places) }
        val walk=if(points.all { it!=null }) ceil(points.filterNotNull().zipWithNext()
            .sumOf { (a,b) -> LocationArrivalPolicy.distance(a,b) }*1.3/75).toInt().coerceAtLeast(1) else 20
        return Outcome.Success(RoutePlan(request.startPoint,request.endPoint,stops,walk,walk+25))
    }
    override fun observeArrivals(target: RouteStop): Flow<ArrivalCandidate> = flow {
        val place=places[target.placeId] ?: error("站点资料不可用")
        check(LocationArrivalPolicy.wgs84(place)!=null) { "本站坐标待核实，可手动到站" }
        val filter=ArrivalFilter(place,config)
        fixes().filter { filter.accept(it,now()) }.take(1).collect { emit(ArrivalCandidate(target.stopId)) }
    }
}
