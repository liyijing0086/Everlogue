package com.everlogue.app.trip

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import com.everlogue.app.a3.cardLines
import com.everlogue.app.a3.drawJourney
import com.everlogue.app.media.TripPhotoStore
import everlogue.contracts.*
import everlogue.trip.dynamic.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private fun <T> Outcome<T>.ok(): T {
    check(this is Outcome.Success) { toString() }
    return value
}

private fun route(stops: List<DynamicStop>) = JSONObject().put("stops", JSONArray(stops.map { stop ->
    JSONObject().put("stopId", stop.stopId).put("placeId", stop.placeId)
        .put("tasks", JSONArray(stop.tasks.map {
            JSONObject().put("taskId", it.taskId).put("taskInstanceId", it.taskInstanceId).put("eventId", it.eventId)
        }))
}))

internal suspend fun verifyJourneys(context: Context) {
    val db = Room.inMemoryDatabaseBuilder(context, TripDatabase::class.java).build()
    val prefs = context.getSharedPreferences("p52-test-only", Context.MODE_PRIVATE)
    val photos = TripPhotoStore(object : ContextWrapper(context) {
        override fun getSharedPreferences(name: String, mode: Int) =
            if (name == "trip-photos") prefs else super.getSharedPreferences(name, mode)
    })
    try {
        for (skip in listOf(false, true)) {
            val id = if (skip) "p52-skip" else "p52-normal"
            val uri = photos.prepareCapture(id)
            val marker = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
            marker.eraseColor(Color.MAGENTA)
            context.contentResolver.openOutputStream(uri)!!.use { check(marker.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            marker.recycle()
            val asset = photos.importPhoto(PhotoInput(id, uri.toString())).ok().assetId
            photos.clearCapture()
            val copy = Uri.parse(JSONObject(prefs.getString("asset/$asset", null)!!).getString("sourceRef"))
            try {
                journey(context.cacheDir, RoomTripStore(db), photos, id, asset, skip) {
                    check(context.contentResolver.delete(copy, null, null) == 1)
                }
            } finally {
                context.contentResolver.delete(copy, null, null)
            }
        }
    } finally {
        photos.clearCapture()
        prefs.edit().clear().commit()
        db.close()
    }
}

private suspend fun journey(directory: File, store: RoomTripStore, photos: TripPhotoStore, id: String,
                            asset: String, skip: Boolean, removePhoto: () -> Unit) {
    val theme = "寻信"
    val role = "信使"
    val start = "渡口"
    val end = "小楼"
    val budget = 30
    val pack = PackIdentity("p52-sample", 1)
    val first = DynamicStop("a", start, listOf(
        Instance("portrait", "photo", "capture", choices = mapOf("相信" to setOf("trust"))),
        Instance("listen", "voice", "listen", listOf(setOf("trust")), setOf("heard"))))
    val bridge = DynamicStop("b", "石桥", listOf(
        Instance("bridge", "voice", "bridge", listOf(setOf("heard")), setOf("clue"))))
    val last = DynamicStop("c", end, listOf(
        Instance("deliver", "voice", "deliver", listOf(setOf("clue", "trust")), setOf("sent"))))
    val alternate = DynamicStop("d", end, listOf(
        Instance("relay", "voice", "relay", listOf(setOf("heard", "trust")), setOf("sent"))))
    val original = listOf(first, bridge, last)
    val preview = route(original)
    val plan = DynamicPlan.fromRoute(id, preview, listOf(
        TaskDefinition("photo", TaskType.PHOTO, setOf("湖光")),
        TaskDefinition("voice", TaskType.DIALECT, allowedPhraseIds = setOf("听信", "寻迹", "交信"))),
        EndingRule("信已送达", listOf(setOf("sent", "trust")))) { stop, place, instance ->
        original.single { it.stopId == stop && it.placeId == place }.tasks.single { it.taskInstanceId == instance }
    }.ok().copy(pack = pack)
    check(plan.stops == original && store.read(id) == null)
    val candidate = JSONObject().put("operation", "REPLAN").put("proposalId", "repair-$id")
        .put("endingId", plan.ending.endingId)
        .put("base", JSONObject().put("schemaVersion", "p0.4-draft").put("tripId", id)
            .put("scenePackId", pack.scenePackId).put("scenePackVersion", 1)
            .put("planVersion", 1).put("stateVersion", 5))
        .put("preview", JSONObject().put("totalMinutes", 12).put("placeIdsInOrder", JSONArray(listOf(end))))
        .put("remainingRoute", route(listOf(alternate)))
    val trips = PersistedDynamicTrips(store, photos, RepairVerifier { proposal, current ->
        if (proposal.toString() == candidate.toString() && current.currentStopId == "b" &&
            "trust" in current.facts && proposal.getJSONObject("preview").getInt("totalMinutes") <= budget)
            listOf(alternate) else null
    })
    var s = trips.startTrip(plan).ok()
    suspend fun expect(stop: String?, task: String?, version: Long) {
        check(s.currentStopId == stop && s.currentTaskInstanceId == task)
        check(s.revision == TripRevision(if (skip && version >= 6) 2 else 1, version))
        check(trips.observeTrip(id).first() == s)
    }
    suspend fun arrive(stop: String) {
        s = trips.reportArrival(ArrivalCommand("arrive-$stop", id, stop, ArrivalSource.DEMO), s.revision).ok()
        check(s.stopStates[stop] == StopStatus.IN_PROGRESS)
    }
    suspend fun submit(instance: String, result: TaskResult) {
        val task = if (result is PhotoResult) "photo" else "voice"
        s = trips.submitTaskResult(InstanceCommand(id, s.currentStopId!!, instance, task, result),
            CommandToken(instance, s.revision)).ok()
    }
    expect("a", "portrait", 1)
    check(trips.readStoryCardData(id) == Outcome.Failure(ErrorCode.INVALID_STATE))
    arrive("a")
    expect("a", "portrait", 2)
    val npc = mapOf("相信" to "请替我送信。")
    check(npc.keys == s.route.first().tasks.first().choices.keys && npc.values.single().isNotBlank())
    s = trips.selectChoice(id, "a", "portrait", npc.keys.single(), CommandToken("answer", s.revision)).ok()
    expect("a", "portrait", 3)
    submit("portrait", PhotoResult(asset, "湖光"))
    expect("a", "listen", 4)
    val beforeBag = store.read(id)
    photos.decodeSelected(id)!!.recycle()
    check(store.read(id) == beforeBag && trips.resumeTrip(id).ok() == s)
    submit("listen", DialectResult("听信", true))
    expect("b", "bridge", 5)
    check(s.stopStates["a"] == StopStatus.COMPLETED)
    if (skip) {
        val before = store.read(id)
        val json = candidate.toString()
        check(trips.previewRepair(id, json).ok() == listOf(end))
        check(store.read(id) == before && trips.resumeTrip(id).ok() == s)
        val old = s
        check(trips.previewRepair(id, json).ok() == listOf(end))
        s = trips.confirm(id, "confirm", json).ok()
        expect("d", "relay", 6)
        check(s.choices == old.choices && s.facts == old.facts && s.taskResults == old.taskResults)
        check(s.stopStates.keys == setOf("a", "d") && s.changes.size == 1)
        val stale = Outcome.Failure(ErrorCode.INVALID_STATE, "STALE_VERSION")
        check(trips.previewRepair(id, json) == stale)
        check(trips.reportArrival(ArrivalCommand("late", id, "b", ArrivalSource.DEMO), old.revision) == stale)
        check(trips.resumeTrip(id).ok() == s)
        arrive("d")
        expect("d", "relay", 7)
        submit("relay", DialectResult("交信", true))
    } else {
        arrive("b")
        expect("b", "bridge", 6)
        submit("bridge", DialectResult("寻迹", true))
        expect("c", "deliver", 7)
        arrive("c")
        expect("c", "deliver", 8)
        submit("deliver", DialectResult("交信", true))
    }
    expect(null, null, if (skip) 8 else 9)
    check(s.phase == Phase.COMPLETED && s.stopStates.values.all { it == StopStatus.COMPLETED })
    val card = trips.readStoryCardData(id).ok()
    check(card.tripId == id && card.pack == pack && card.endingId == "信已送达")
    check(card.visits.map { it.placeId } == if (skip) listOf(start, end) else listOf(start, "石桥", end))
    check(card.visits.first().choices == mapOf("portrait" to "相信"))
    check(card.visits.flatMap { it.results.keys } == if (skip) listOf("portrait","listen","relay")
        else listOf("portrait","listen","bridge","deliver"))
    check(card.visits.flatMap { it.results.toList() }.toMap() == s.taskResults)
    val summary = JSONObject().put("theme", theme).put("role", role).put("title", card.endingId)
        .put("stations", card.visits.joinToString(" → ") { it.placeId })
        .put("short", card.visits.flatMap { it.choices.values }.joinToString())
        .put("farewell", card.visits.flatMap { it.results.values }.joinToString(" · ") {
            when (it) { is PhotoResult -> it.sceneryTagId; is DialectResult -> it.phraseId }
        }).put("mode", "演示")
    val lines = cardLines(summary, true, "")
    check(("石桥" in lines[3]) == !skip && "相信" in lines[4] && ("寻迹" in lines[5]) == !skip)
    suspend fun export(withPhoto: Boolean): ByteArray {
        val current = trips.readStoryCardData(id).ok()
        check(current == card)
        val ref = (current.visits.first().results.getValue("portrait") as PhotoResult).assetId
        check(ref == asset)
        val photo = photos.decodeForCard(current.tripId, ref)
        check((photo != null) == withPhoto)
        val bitmap = drawJourney(lines, photo)
        photo?.recycle()
        val file = File.createTempFile(id, ".png", directory)
        val bytes = try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            file.readBytes()
        } finally {
            bitmap.recycle()
            file.delete()
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)!!
        check(decoded.width == 1080 && decoded.height == 1440)
        check((decoded.getPixel(540, 720) == Color.MAGENTA) == withPhoto)
        decoded.recycle()
        return bytes
    }
    photos.setCardConsent(asset, true).ok()
    check(photos.decodeForCard("other", asset) == null)
    val withPhoto = export(true)
    photos.setCardConsent(asset, false).ok()
    val revoked = export(false)
    photos.setCardConsent(asset, true).ok()
    removePhoto()
    val missing = export(false)
    check(revoked.contentEquals(missing) && !revoked.contentEquals(withPhoto))
    android.util.Log.i("P52", "$id ${s.revision} ${lines[3]} PNG=${withPhoto.size}/${revoked.size}/${missing.size}")
}
