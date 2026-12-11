package com.everlogue.app.media

import android.content.Context
import android.content.Intent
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

/** A-owned photo registry. The selector grant and story-card consent are stored separately. */
class TripPhotoStore(private val context: Context) : MediaService, MediaAssetReader {
    private val preferences = context.getSharedPreferences("trip-photos", Context.MODE_PRIVATE)
    private val dialectPlayer = DemoDialectPlayer(context.applicationContext)
    private val recordingPlayer = RecordingPlayer()
    private var failNextPlayback = false

    override suspend fun importPhoto(input: PhotoInput): Outcome<MediaAsset> = withContext(Dispatchers.IO) {
        if (input.tripId.isBlank() || input.sourceRef.isBlank()) return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
        val uri = try { Uri.parse(input.sourceRef) } catch (_: Exception) { return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT) }
        if (uri.scheme != "content") return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
        try {
            // Captures belong to this app and remain readable across process restarts.
            if (!CaptureResultPolicy.isOwnCapture(uri.authority, context.packageName))
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val preview = decode(uri) ?: return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
            preview.recycle()
            val asset = MediaAsset(UUID.randomUUID().toString(), input.tripId, "PHOTO", false)
            val record = JSONObject().put("assetId", asset.assetId).put("tripId", asset.tripId)
                .put("mediaType", asset.mediaType).put("allowStoryCardUse", false)
                .put("sourceRef", input.sourceRef)
            if (!preferences.edit().putString("asset/${asset.assetId}", record.toString())
                    .putString("selected/${input.tripId}", asset.assetId).commit())
                Outcome.Failure(ErrorCode.STORAGE_FAILURE)
            else Outcome.Success(asset)
        } catch (e: SecurityException) { Outcome.Failure(ErrorCode.PERMISSION_DENIED) }
          catch (_: Exception) { Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE) }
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
        if (!readable(uri))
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

    /** Optional visitor recording: an app-private file registered as RECORDING for this trip. */
    override suspend fun saveRecording(input: RecordingInput): Outcome<MediaAsset> = withContext(Dispatchers.IO) {
        if (input.tripId.isBlank() || input.sourceRef.isBlank())
            return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
        val uri = try { Uri.parse(input.sourceRef) }
            catch (_: Exception) { return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT) }
        if (uri.scheme != "content") return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
        try {
            if (!CaptureResultPolicy.isOwnCapture(uri.authority, context.packageName))
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!readableNonEmpty(uri)) return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
            val asset = MediaAsset(UUID.randomUUID().toString(), input.tripId, "RECORDING", false)
            val record = JSONObject().put("assetId", asset.assetId).put("tripId", asset.tripId)
                .put("mediaType", asset.mediaType).put("allowStoryCardUse", false)
                .put("sourceRef", input.sourceRef)
            if (!preferences.edit().putString("asset/${asset.assetId}", record.toString())
                    .putString("selected-recording/${input.tripId}", asset.assetId).commit())
                Outcome.Failure(ErrorCode.STORAGE_FAILURE)
            else Outcome.Success(asset)
        } catch (_: SecurityException) { Outcome.Failure(ErrorCode.PERMISSION_DENIED) }
          catch (_: Exception) { Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE) }
    }

    fun newRecordingFile(): File = File(context.filesDir, "recordings/${UUID.randomUUID()}.m4a")

    fun recordingUri(file: File): Uri =
        FileProvider.getUriForFile(context, CaptureResultPolicy.authority(context.packageName), file)

    fun selectedRecording(tripId: String): MediaAsset? =
        preferences.getString("selected-recording/$tripId", null)
            ?.let(::record)
            ?.takeIf { it.optString("tripId") == tripId && it.optString("mediaType") == "RECORDING" }
            ?.toAsset()

    fun clearSelectedRecording(tripId: String) {
        preferences.edit().remove("selected-recording/$tripId").apply()
    }

    suspend fun playRecording(assetId: String): Outcome<Unit> = withContext(Dispatchers.IO) {
        val stored = record(assetId) ?: return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        if (stored.optString("mediaType") != "RECORDING")
            return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
        val uri = try { Uri.parse(stored.getString("sourceRef")) }
            catch (_: Exception) { return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE) }
        if (!readableNonEmpty(uri)) return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        recordingPlayer.play(context.applicationContext, uri)
    }

    fun stopRecordingPlayback() = recordingPlayer.stop()

    private fun readableNonEmpty(uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { it.read() >= 0 } == true
    } catch (_: Exception) { false }
}
