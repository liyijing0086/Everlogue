package com.everlogue.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import everlogue.contracts.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlinx.coroutines.ensureActive

/** A-owned photo registry. The selector grant and story-card consent are stored separately. */
class TripPhotoStore(private val context: Context) : MediaService, MediaAssetReader {
    private val preferences = context.getSharedPreferences("trip-photos", Context.MODE_PRIVATE)
    private val dialectPlayer = DemoDialectPlayer(context.applicationContext)
    private val recordingPlayer = RecordingPlayer()
    private var failNextPlayback = false

    override suspend fun importPhoto(input: PhotoInput): Outcome<MediaAsset> =
        register(input.tripId, input.sourceRef, "PHOTO", "selected/${input.tripId}")

    private suspend fun register(tripId: String, sourceRef: String, type: String,
        selection: String? = null): Outcome<MediaAsset> = withContext(Dispatchers.IO) {
        if (tripId.isBlank() || sourceRef.isBlank()) return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
        val uri = Uri.parse(sourceRef)
        if (uri.scheme != "content") return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
        var copy: java.io.File? = null
        var committed = false
        try {
            val file = mediaFile(if (type == "PHOTO") "photos" else "recordings", if (type == "PHOTO") ".img" else ".m4a")
            copy = file
            context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { output ->
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val size = input.read(buffer)
                    if (size < 0) break
                    total += size
                    check(total <= 32 * 1024 * 1024) { "Media too large" }
                    output.write(buffer, 0, size)
                }
                check(total > 0)
            } } ?: error("Source unavailable")
            val owned = uriFor(file)
            if (type == "PHOTO") {
                val preview = decode(owned) ?: return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
                preview.recycle()
            } else if (!validAudio(owned)) return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
            val asset = MediaAsset(UUID.randomUUID().toString(), tripId, type, false)
            val record = JSONObject().put("assetId", asset.assetId).put("tripId", tripId)
                .put("mediaType", type).put("allowStoryCardUse", false).put("sourceRef", owned.toString())
            val editor = preferences.edit().putString("asset/${asset.assetId}", record.toString())
            if (selection != null) editor.putString(selection, asset.assetId)
            committed = editor.commit()
            if (committed) Outcome.Success(asset) else Outcome.Failure(ErrorCode.STORAGE_FAILURE)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
          catch (_: SecurityException) { Outcome.Failure(ErrorCode.PERMISSION_DENIED) }
          catch (_: Exception) { Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE) }
        finally { if (!committed) copy?.delete() }
    }

    override suspend fun findReadableAsset(assetId: String): Outcome<MediaAsset> = withContext(Dispatchers.IO) {
        val raw = try { preferences.getString("asset/$assetId", null) }
            catch (_: Exception) { return@withContext Outcome.Failure(ErrorCode.STORAGE_FAILURE) }
            ?: return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        val record = try { JSONObject(raw) }
            catch (_: Exception) { return@withContext Outcome.Failure(ErrorCode.STORAGE_FAILURE) }
        if (record.optString("assetId") != assetId)
            return@withContext Outcome.Failure(ErrorCode.STORAGE_FAILURE)
        val asset = try { record.toAsset() }
            catch (_: Exception) { return@withContext Outcome.Failure(ErrorCode.STORAGE_FAILURE) }
        val uri = try { Uri.parse(record.getString("sourceRef")) }
            catch (_: Exception) { return@withContext Outcome.Failure(ErrorCode.STORAGE_FAILURE) }
        if (!readable(uri) || (asset.mediaType == "RECORDING" && !validAudio(uri)) ||
            asset.mediaType !in setOf("PHOTO", "RECORDING"))
            return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        Outcome.Success(asset)
    }

    override suspend fun setCardConsent(assetId: String, allowed: Boolean): Outcome<Unit> = withContext(Dispatchers.IO) {
        val record = record(assetId) ?: return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        record.put("allowStoryCardUse", allowed)
        if (preferences.edit().putString("asset/$assetId", record.toString()).commit()) Outcome.Success(Unit)
        else Outcome.Failure(ErrorCode.STORAGE_FAILURE)
    }

    /** The UI's staged photo. A fresh trip has no selected index. */
    fun selected(tripId: String): MediaAsset? = preferences.getString("selected/$tripId", null)
        ?.let(::record)?.takeIf { it.optString("tripId") == tripId }?.toAsset()

    suspend fun decodeSelected(tripId: String): Bitmap? = withContext(Dispatchers.IO) {
        val asset = selected(tripId) ?: return@withContext null
        decodeRegistered(tripId, asset.assetId)
    }

    /** Called for both preview and export, using the committed result rather than a staged selection. */
    suspend fun decodeForCard(tripId: String, assetId: String): Bitmap? = withContext(Dispatchers.IO) {
        val asset = (findReadableAsset(assetId) as? Outcome.Success)?.value ?: return@withContext null
        if (asset.tripId != tripId || asset.mediaType != "PHOTO" || !asset.allowStoryCardUse) return@withContext null
        decodeRegistered(tripId, assetId)
    }

    /** Old demo-photo rows remain in TripService, but do not acquire consent by inference. */
    fun legacyUri(tripId: String, assetId: String): Uri? =
        if (assetId == "demo-photo/$tripId") preferences.getString(tripId, null)?.let(Uri::parse) else null

    suspend fun legacyReadable(tripId: String, assetId: String): Boolean = withContext(Dispatchers.IO) {
        legacyUri(tripId, assetId)?.let { uri -> decode(uri)?.let { it.recycle(); true } } == true
    }

    private fun decodeRegistered(tripId: String, assetId: String): Bitmap? {
        val stored = record(assetId) ?: return null
        if (stored.optString("tripId") != tripId) return null
        return decode(Uri.parse(stored.getString("sourceRef")))
    }

    private fun readable(uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { it.read() >= 0 } == true
    } catch (_: Exception) { false }

    private fun decode(uri: Uri, maxSide: Int = 1200): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null
            val orientation = try {
                context.contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) { ExifInterface.ORIENTATION_NORMAL }
            val matrix = Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                }
            }
            if (matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap, 0, 0,
                bitmap.width, bitmap.height, matrix, true).also { bitmap.recycle() }
        } catch (_: Exception) { null }
    }

    private fun record(assetId: String): JSONObject? = try {
        preferences.getString("asset/$assetId", null)?.let(::JSONObject)
            ?.takeIf { it.optString("assetId") == assetId }
    } catch (_: Exception) { null }

    private fun JSONObject.toAsset() = MediaAsset(getString("assetId"), getString("tripId"),
        getString("mediaType"), getBoolean("allowStoryCardUse"))

    override suspend fun playDialectSample(phraseId: String): Outcome<Unit> {
        if (failNextPlayback) {
            failNextPlayback = false
            return Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE)
        }
        return dialectPlayer.play(phraseId)
    }

    fun failNextPlaybackForDebug() { failNextPlayback = true }
    fun clearDebugPlaybackFailure() { failNextPlayback = false }
    override suspend fun saveRecording(input: RecordingInput): Outcome<MediaAsset> =
        register(input.tripId, input.sourceRef, "RECORDING")

    suspend fun previewRecording(assetId: String, tripId: String): Outcome<Unit> {
        val asset = (findReadableAsset(assetId) as? Outcome.Success)?.value
            ?: return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        if (asset.tripId != tripId || asset.mediaType != "RECORDING") return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        val source = record(assetId)?.optString("sourceRef") ?: return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        return recordingPlayer.play(context.applicationContext, Uri.parse(source))
    }

    fun newRecordingFile(): File = File(context.filesDir, "recordings/${UUID.randomUUID()}.m4a")
    fun recordingUri(file: File): Uri = FileProvider.getUriForFile(context,
        CaptureResultPolicy.authority(context.packageName), file)
    fun selectedRecording(tripId: String): MediaAsset? =
        preferences.getString("selected-recording/$tripId", null)?.let(::record)
            ?.takeIf { it.optString("tripId") == tripId && it.optString("mediaType") == "RECORDING" }?.toAsset()
    fun clearSelectedRecording(tripId: String) { preferences.edit().remove("selected-recording/$tripId").apply() }
    suspend fun playRecording(assetId: String): Outcome<Unit> {
        val asset = (findReadableAsset(assetId) as? Outcome.Success)?.value
            ?: return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        if (asset.mediaType != "RECORDING") return Outcome.Failure(ErrorCode.INVALID_INPUT)
        return previewRecording(assetId, asset.tripId)
    }
    fun stopRecordingPlayback() = recordingPlayer.stop()

    fun selectedPhrase(tripId: String): String? = preferences.getString("phrase/$tripId", null)
    fun selectPhrase(tripId: String, phraseId: String): Boolean =
        preferences.edit().putString("phrase/$tripId", phraseId).commit()
    fun recording(tripId: String, phraseId: String): MediaAsset? =
        preferences.getString("recording/$tripId/$phraseId", null)?.let(::record)
            ?.takeIf { it.optString("tripId") == tripId && it.optString("mediaType") == "RECORDING" }?.toAsset()
            // A's older build only played phrase_01 and saved a per-trip selection.
            ?: selectedRecording(tripId).takeIf { phraseId == "phrase_01" }

    fun bindRecording(tripId: String, phraseId: String, asset: MediaAsset): Boolean =
        asset.tripId == tripId && asset.mediaType == "RECORDING" &&
            preferences.edit().putString("recording/$tripId/$phraseId", asset.assetId).commit()

    fun deleteRecording(tripId: String, phraseId: String): Outcome<Unit> {
        val asset = recording(tripId, phraseId) ?: return Outcome.Success(Unit)
        val stored = record(asset.assetId) ?: return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        val source = Uri.parse(stored.getString("sourceRef"))
        val file = ownedFile(source) ?: return Outcome.Failure(ErrorCode.INVALID_INPUT)
        // Remove only this asset and index; the historical TripService result is retained.
        val editor = preferences.edit().remove("asset/${asset.assetId}").remove("recording/$tripId/$phraseId")
        if (preferences.getString("selected-recording/$tripId", null) == asset.assetId)
            editor.remove("selected-recording/$tripId")
        if (!editor.commit())
            return Outcome.Failure(ErrorCode.STORAGE_FAILURE)
        return if (!file.exists() || file.delete()) Outcome.Success(Unit) else Outcome.Failure(ErrorCode.STORAGE_FAILURE)
    }

    fun prepareCapture(tripId: String): Uri {
        check(preferences.getString("camera/pending", null) == null) { "Camera request pending" }
        val file = mediaFile("pending", ".jpg")
        val uri = uriFor(file)
        check(preferences.edit().putString("camera/pending", JSONObject().put("tripId", tripId)
            .put("sourceRef", uri.toString()).toString()).commit())
        return uri
    }
    fun pendingCapture(): Pair<String, Uri>? = preferences.getString("camera/pending", null)?.let {
        val pending = JSONObject(it)
        pending.getString("tripId") to Uri.parse(pending.getString("sourceRef"))
    }
    fun clearCapture() {
        val pending = pendingCapture()
        if (preferences.edit().remove("camera/pending").commit()) pending?.second?.let { ownedFile(it)?.delete() }
    }
    fun captureDisposition(saved: Boolean): CaptureDisposition {
        val uri = pendingCapture()?.second ?: return CaptureDisposition.DISCARD_EMPTY
        val bytes = ownedFile(uri)?.takeIf { it.isFile }?.length() ?: 0L
        return CaptureResultPolicy.decide(saved, bytes)
    }

    fun newRecordingDraft(tripId: String, phraseId: String): RecordingDraft {
        clearInterruptedRecording()
        val file = mediaFile("pending", ".m4a")
        val draft = RecordingDraft(tripId, phraseId, file, uriFor(file))
        check(preferences.edit().putString("recorder/pending", draft.source.toString()).commit())
        return draft
    }
    fun clearInterruptedRecording() {
        val source = preferences.getString("recorder/pending", null)
        if (preferences.edit().remove("recorder/pending").commit()) source?.let { ownedFile(Uri.parse(it))?.delete() }
    }
    private fun mediaFile(folder: String, suffix: String): java.io.File =
        java.io.File(context.filesDir, "media/$folder").apply { mkdirs() }
            .let { java.io.File(it, UUID.randomUUID().toString() + suffix).apply { createNewFile() } }
    private fun uriFor(file: java.io.File) = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.media", file)
    private fun ownedFile(uri: Uri): java.io.File? {
        val segments = uri.pathSegments
        if (segments.size < 2) return null
        val folder = when {
            uri.authority == "${context.packageName}.media" && segments.first() == "media" -> "media"
            CaptureResultPolicy.isOwnCapture(uri.authority, context.packageName) && segments.first() == "recordings" -> "recordings"
            else -> return null
        }
        val root = java.io.File(context.filesDir, folder).canonicalFile
        val file = java.io.File(root, segments.drop(1).joinToString("/")).canonicalFile
        return file.takeIf { it.toPath().startsWith(root.toPath()) && it != root }
    }
    private fun validAudio(uri: Uri): Boolean = try {
        val retriever = android.media.MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            (retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0) > 0 &&
                retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
        } finally { retriever.release() }
    } catch (_: Exception) { false }

}
