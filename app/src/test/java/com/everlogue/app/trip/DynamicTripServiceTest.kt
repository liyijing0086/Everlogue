package everlogue.trip.dynamic

import everlogue.contracts.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.io.File

class DynamicTripServiceTest {
    private val photo = TaskDefinition("photo", TaskType.PHOTO, allowedTagIds = setOf("lake"))
    private val speech = TaskDefinition("word", TaskType.DIALECT, allowedPhraseIds = setOf("near"))
    private val media = MediaAssetReader { id ->
        Outcome.Success(MediaAsset(id, if (id == "foreign") "other" else "trip", "PHOTO", false))
    }
    private val first = Instance("a", "photo", "view", produces = setOf("seen"))
    private val word = Instance("b", "word", "interpret", listOf(setOf("seen")), setOf("heard"),
        mapOf("keep" to setOf("private"), "share" to setOf("willing")))
    private val one = DynamicStop("s1", "p1", listOf(first))
    private val two = DynamicStop("s2", "p2", listOf(first.copy(taskInstanceId = "c", eventId = "again")))
    private val plan = DynamicPlan("trip", listOf(one), listOf(photo, speech),
        EndingRule("done", listOf(setOf("seen"))))
    private val arrival = ArrivalCommand("arrive", "trip", "s1", ArrivalSource.DEMO)
    private val submit = InstanceCommand("trip", "s1", "a", "photo", PhotoResult("asset", "lake"))

    private fun start(input: DynamicPlan = plan) =
        (TripService.startDynamic(input, media) as Outcome.Success).value

    @Test fun singleAndReplay() = runBlocking {
        val trip = start()
        val before = trip.observeTrip().first()
        assertTrue(trip.submitTaskResult(submit) is Outcome.Failure)
        assertEquals(before, trip.observeTrip().first())
        trip.reportArrival(arrival)
        assertTrue(trip.submitTaskResult(submit.copy(result = PhotoResult("foreign", "lake"))) is Outcome.Failure)
        val accepted = trip.submitTaskResult(submit)
        assertEquals(accepted, trip.submitTaskResult(submit))
        assertTrue(trip.submitTaskResult(submit.copy(result = PhotoResult("other", "lake"))) is Outcome.Failure)
        assertEquals("done", trip.observeTrip().first().endingId)
        assertTrue(trip.endEarly() is Outcome.Failure)
    }

    @Test fun orderedInstancesAndBranch() = runBlocking {
        val trip = start(plan.copy(stops = listOf(one.copy(tasks = listOf(first, word)), two),
            ending = EndingRule("private_end", listOf(setOf("missing"), setOf("heard", "private")))))
        val second = arrival.copy(commandId = "arrival2", stopId = "s2")
        val spoken = InstanceCommand("trip", "s1", "b", "word", DialectResult("near", true))
        assertTrue(trip.reportArrival(second) is Outcome.Failure)
        trip.reportArrival(arrival)
        assertTrue(trip.submitTaskResult(spoken) is Outcome.Failure)
        trip.submitTaskResult(submit)
        assertEquals("b", trip.observeTrip().first().currentTaskInstanceId)
        assertTrue(trip.reportArrival(second) is Outcome.Failure)
        assertTrue(trip.submitTaskResult(spoken) is Outcome.Failure)
        trip.selectChoice("trip", "s1", "b", "keep")
        assertTrue(trip.selectChoice("trip", "s1", "b", "share") is Outcome.Failure)
        assertTrue(trip.submitTaskResult(spoken.copy(result = DialectResult("near", false))) is Outcome.Failure)
        trip.pause()
        assertTrue(trip.submitTaskResult(spoken) is Outcome.Failure)
        trip.resume()
        trip.submitTaskResult(spoken)
        val waiting = trip.observeTrip().first()
        assertEquals("s2", waiting.currentStopId)
        assertEquals(setOf("s1"), waiting.arrivals.keys)
        assertNull(waiting.endingId)
        assertTrue(trip.submitTaskResult(submit.copy(stopId = "s2")) is Outcome.Failure)
        trip.reportArrival(second)
        trip.submitTaskResult(submit.copy(stopId = "s2", taskInstanceId = "c", result = PhotoResult("new", "lake")))
        val done = trip.observeTrip().first()
        assertEquals(setOf("a", "b", "c"), done.taskResults.keys)
        assertEquals(setOf("seen", "heard", "private"), done.facts)
        assertEquals("private_end", done.endingId)
        assertEquals(Phase.COMPLETED, done.phase)
    }

    @Test fun earlyFinishAndUnmetConditions() = runBlocking {
        val trip = start()
        trip.reportArrival(arrival)
        trip.pause()
        trip.endEarly()
        assertTrue(trip.submitTaskResult(submit) is Outcome.Failure)
        assertNull(trip.observeTrip().first().endingId)
        assertTrue(trip.observeTrip().first().taskResults.isEmpty())
        for (rule in listOf(EndingRule("e", listOf(setOf("delivered"))),
            plan.ending.copy(requiredConfirmations = setOf("delivery_receipt")))) {
            val gated = start(plan.copy(ending = rule))
            gated.reportArrival(arrival)
            gated.submitTaskResult(submit)
            assertNull(gated.observeTrip().first().endingId)
        }
    }

    @Test fun readP34RouteWithoutTakingProjectedFacts() = runBlocking {
        val path = "backend/tests/fixtures/p34/exchange.json"
        val file = listOf(File(path), File("../$path")).first { it.isFile }
        val route = JSONObject(file.readText()).getJSONObject("request")
            .getJSONObject("snapshot").getJSONObject("route")
        val expected = listOf(0, 1, 1, 2, 3, 3)
        fun parse() = DynamicPlan.fromRoute("trip", route, listOf(photo), plan.ending) { stop, place, id ->
            val n = id.removePrefix("item_").toInt()
            val index = expected[n]
            if (stop == "s$index" && place == "p$index") Instance(id, "photo", "event_$n") else null
        }
        val input = (parse() as Outcome.Success).value
        assertEquals(listOf(1, 2, 1, 2), input.stops.map { it.tasks.size })
        val trip = start(input)
        assertTrue(trip.observeTrip().first().facts.isEmpty())
        route.getJSONArray("stops").getJSONObject(0).getJSONArray("tasks")
            .getJSONObject(0).put("eventId", "fake")
        assertTrue(parse() is Outcome.Failure)
        for ((n, index) in expected.withIndex()) {
            val stop = "s$index"
            trip.reportArrival(arrival.copy(commandId = "arrival$index", stopId = stop))
            assertTrue(trip.submitTaskResult(submit.copy(stopId = stop,
                taskInstanceId = "item_$n", result = PhotoResult("asset$n", "lake"))) is Outcome.Success)
        }
        assertEquals(6, trip.observeTrip().first().taskResults.size)
        assertNull(trip.observeTrip().first().endingId)
    }

    @Test fun invalidBindings() {
        for (bad in listOf(emptyList(), listOf(one, one), listOf(one, two.copy(tasks = listOf(first))),
            listOf(one.copy(tasks = emptyList())), listOf(one.copy(tasks = listOf(first.copy(taskId = "unknown")))),
            listOf(one.copy(tasks = listOf(first.copy(excludesEventIds = setOf("again")))), two))) {
            assertTrue(TripService.startDynamic(plan.copy(stops = bad), media) is Outcome.Failure)
        }
    }
}
