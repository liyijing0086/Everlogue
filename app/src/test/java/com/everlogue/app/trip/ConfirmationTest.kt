package everlogue.trip.dynamic

import everlogue.contracts.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ConfirmationTest {
    private val base = TripRevision(1, 3)
    private val media = MediaAssetReader { Outcome.Success(MediaAsset(it, "demo-01", "PHOTO", false)) }
    private val photo = TaskDefinition("photo", TaskType.PHOTO, allowedTagIds = setOf("lake"))
    private val listen = TaskDefinition("listen", TaskType.DIALECT, allowedPhraseIds = setOf("near"))
    private val market = DynamicStop("stop_2", "market", listOf(
        Instance("item_2", "listen", "event_2", listOf(setOf("trust")), setOf("heard"),
            mapOf("keep" to setOf("private")))))
    private val bank = DynamicStop("stop_1", "bank", listOf(Instance("item_1", "photo", "event_1")))
    private val plan = DynamicPlan("demo-01", listOf(bank, market), listOf(photo, listen),
        EndingRule("reunited", listOf(setOf("trust", "heard"))), setOf("trust"),
        PackIdentity("fixture_lake", 1), base)
    private val arrival = ArrivalCommand("gps", "demo-01", "stop_2", ArrivalSource.GPS)
    private val json = fixture("p04/confirm.json").getJSONObject("success")
        .getJSONObject("request").getJSONObject("proposal").toString()

    private fun fixture(name: String): JSONObject {
        val path = "backend/tests/fixtures/$name"
        return JSONObject(listOf(File(path), File("../$path")).first { it.isFile }.readText())
    }

    private fun start(input: DynamicPlan = plan, route: List<DynamicStop> = listOf(market)) =
        (TripService.startDynamic(input, media, RepairVerifier { _, _ -> route }) as Outcome.Success).value

    @Test fun concurrentConfirmationsAndReplay() = runBlocking {
        val trip = start()
        val results = (1..12).map { async(Dispatchers.Default) { trip.confirm("confirm-01", json) } }.awaitAll()
        val first = (results.first() as Outcome.Success).value
        assertTrue(results.all { it == results.first() })
        assertEquals(TripRevision(2, 4), first.revision)
        assertEquals(1, first.changes.size)
        assertEquals(setOf("trust"), first.facts)
        assertEquals("stop_2", first.currentStopId)
        assertFalse("stop_1" in first.arrivals)
        assertEquals("STALE_VERSION", (trip.confirm("second", json) as Outcome.Failure).detail)
        val changed = JSONObject(json).put("reason", "different").toString()
        assertEquals("COMMAND_CONFLICT", (trip.confirm("confirm-01", changed) as Outcome.Failure).detail)
        assertTrue(trip.reportArrival(arrival, base) is Outcome.Failure)
        assertTrue(trip.reportArrival(arrival) is Outcome.Failure)
        assertTrue(trip.reportArrival(arrival, first.revision) is Outcome.Success)
        assertTrue(trip.selectChoice("demo-01", "stop_2", "item_2", "keep",
            CommandToken("old", base)) is Outcome.Failure)
        assertEquals(first, (trip.confirm("confirm-01", json) as Outcome.Success).value)
        assertEquals(TripRevision(2, 5), trip.observeTrip().first().revision)
        assertTrue(trip.observeTrip().first().choices.isEmpty())
    }

    @Test fun taskAfterPreviewInvalidatesProposal() = runBlocking {
        val trip = start(plan.copy(revision = TripRevision(1, 2)))
        trip.reportArrival(arrival.copy(stopId = "stop_1"), TripRevision(1, 2))
        val before = trip.observeTrip().first()
        assertEquals(base, before.revision)
        val command = InstanceCommand("demo-01", "stop_1", "item_1", "photo", PhotoResult("a", "lake"))
        val token = CommandToken("photo", base)
        val first = trip.submitTaskResult(command, token)
        assertEquals(first, trip.submitTaskResult(command, token))
        assertTrue(trip.pause(token) is Outcome.Failure)
        assertEquals("STALE_VERSION", (trip.confirm("late", json) as Outcome.Failure).detail)
        assertEquals(TripRevision(1, 4), trip.observeTrip().first().revision)
        assertTrue(trip.observeTrip().first().changes.isEmpty())
    }

    @Test fun rejectAndInvalidReferencesDoNotWrite() = runBlocking {
        val trip = start()
        val before = trip.observeTrip().first()
        assertTrue(trip.previewRepair(json) is Outcome.Success)
        assertEquals(before, trip.observeTrip().first())
        val invalid = JSONObject(json)
        invalid.getJSONObject("remainingRoute").getJSONArray("stops").getJSONObject(0).put("placeId", "fake")
        assertTrue(trip.confirm("bad", invalid.toString()) is Outcome.Failure)
        val wrongPlan = JSONObject(json)
        wrongPlan.getJSONObject("base").put("planVersion", 2)
        assertEquals("STALE_VERSION", (trip.confirm("bad", wrongPlan.toString()) as Outcome.Failure).detail)
        assertTrue(start(plan.copy(initialFacts = emptySet())).confirm("no-facts", json) is Outcome.Failure)
        assertEquals(before, trip.observeTrip().first())
    }

    @Test fun distinctCommandsRace() = runBlocking {
        val trip = start()
        val results = (1..8).map { async(Dispatchers.Default) { trip.confirm("id-$it", json) } }.awaitAll()
        assertEquals(1, results.count { it is Outcome.Success })
        assertEquals(1, trip.observeTrip().first().changes.size)
    }

    @Test fun recheckActualRepairExchangeAgainstHistory() = runBlocking {
        val exchange = fixture("p34/exchange.json")
        val candidate = exchange.getJSONObject("response").getJSONObject("candidate")
        val request = exchange.getJSONObject("request")
        val original = request.getJSONObject("snapshot").getJSONObject("route")
        val tripId = "repair-demo"
        val definitions = listOf(photo, listen.copy(taskId = "interview"))
        val ending = EndingRule("end", listOf(setOf("trusted", "link", "heard", "answer")))
        fun decode(route: JSONObject): DynamicPlan {
            val result = DynamicPlan.fromRoute(tripId, route, definitions, ending) { _, _, id ->
                when (id) {
                    "item_0" -> Instance(id, "photo", "event_0", produces = setOf("seen"))
                    "item_1" -> Instance(id, "photo", "event_1", choices = mapOf("believe" to setOf("trusted")))
                    "item_2", "item_a41b4514d5e84d60986e011a7e351c17" ->
                        Instance(id, "photo", "event_2", produces = setOf("link"))
                    "item_3" -> Instance(id, "photo", "event_3")
                    "item_4" -> Instance(id, "photo", "event_4", listOf(setOf("heard")), setOf("answer"))
                    "item_5" -> Instance(id, "photo", "event_5")
                    "item_75c20017da074a42bfb06073dacbe1d5" ->
                        Instance(id, "interview", "testimony", listOf(setOf("trusted")), setOf("heard"))
                    else -> null
                }
            }
            return (result as Outcome.Success).value
        }
        val input = decode(original).copy(pack = PackIdentity("fixture_lake", 1), revision = TripRevision(2, 2))
        val replacement = decode(candidate.getJSONObject("remainingRoute"))
        var budget = request.getInt("remainingMinutes")
        val verifier = RepairVerifier { proposal, snapshot ->
            replacement.stops.takeIf {
                proposal.toString() == candidate.toString() && "trusted" in snapshot.facts &&
                    proposal.getJSONObject("preview").getInt("totalMinutes") <= budget
            }
        }
        val assets = MediaAssetReader { Outcome.Success(MediaAsset(it, tripId, "PHOTO", false)) }
        val trip = (TripService.startDynamic(input, assets, verifier) as Outcome.Success).value
        suspend fun token(id: String) = CommandToken(id, trip.observeTrip().first().revision)
        for (i in 0..1) {
            trip.reportArrival(ArrivalCommand("arr$i", tripId, "s$i", ArrivalSource.MANUAL),
                trip.observeTrip().first().revision)
            if (i == 1) trip.selectChoice(tripId, "s1", "item_1", "believe", token("choice"))
            trip.submitTaskResult(InstanceCommand(tripId, "s$i", "item_$i", "photo",
                PhotoResult("asset$i", "lake")), token("submit$i"))
        }
        val before = trip.observeTrip().first()
        val raw = candidate.toString()
        assertEquals(TripRevision(2, 7), before.revision)
        assertEquals(Outcome.Success(listOf("p1", "p3")), trip.previewRepair(raw))
        budget = 26
        assertTrue(trip.confirm("too-short", raw) is Outcome.Failure)
        assertEquals(before, trip.observeTrip().first())
        budget = 30
        val after = (trip.confirm("ok", raw) as Outcome.Success).value
        assertEquals(TripRevision(3, 8), after.revision)
        assertEquals(Outcome.Success(after), trip.confirm("ok", raw))
        assertEquals(after, trip.observeTrip().first())
        assertEquals(1, after.changes.size)
        assertEquals(before.taskResults, after.taskResults)
        assertEquals(before.arrivals, after.arrivals)
        assertEquals(before.choices, after.choices)
        assertEquals(setOf("seen", "trusted"), after.facts)
        assertEquals(replacement.stops, after.route)
        assertFalse("s2" in after.stopStates)
    }
}
