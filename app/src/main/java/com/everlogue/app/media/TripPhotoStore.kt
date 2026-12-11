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
// main：原始来源与 tripId 从 input 取；B：后续沿用 tripId / type 局部变量
val tripId = input.tripId
val mediaType = type

// main：自己 app 的 capture 无需持久化授权；外部 uri 则申请读权限
// Captures belong to this app and remain readable across process restarts.
if (!CaptureResultPolicy.isOwnCapture(uri.authority, context.packageName))
    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)

// main：先对原始 uri 做一次预览校验（保留原语句）
val originalPreview = decode(uri) ?: return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
originalPreview.recycle()

// B：复制到 app 私有目录（带大小上限、协程取消检查）
val file = mediaFile(if (mediaType == "PHOTO") "photos" else "recordings",
    if (mediaType == "PHOTO") ".img" else ".m4a")
copy = file
context.contentResolver.openInputStream(uri)?.use { source -> file.outputStream().use { output ->
    val buffer = ByteArray(8192)
    var total = 0L
    while (true) {
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        val size = source.read(buffer)
        if (size < 0) break
        total += size
        check(total <= 32 * 1024 * 1024) { "Media too large" }
        output.write(buffer, 0, size)
    }
    check(total > 0)
} } ?: error("Source unavailable")

// B：对复制后的私有文件再做类型相关校验
val owned = uriFor(file)
if (mediaType == "PHOTO") {
    val preview = decode(owned) ?: return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
    preview.recycle()
} else if (!validAudio(owned)) {
    return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
}

// B 的 type 分支 + main 的 asset.mediaType 写法
val asset = MediaAsset(UUID.randomUUID().toString(), tripId, mediaType, false)
val record = JSONObject()
    .put("assetId", asset.assetId)
    .put("tripId", tripId)
    .put("mediaType", asset.mediaType)
    .put("allowStoryCardUse", false)
    .put("sourceRef", owned.toString())          // B：指向复制后的私有文件
    .put("originalSourceRef", input.sourceRef)   // main：原始来源，保留追溯信息

// B 的可选 selection + main 的 selected/tripId 固定键
val selectedKey = selection ?: if (mediaType == "PHOTO") "selected/${input.tripId}" else null
val editor = preferences.edit().putString("asset/${asset.assetId}", record.toString())
if (selectedKey != null) editor.putString(selectedKey, asset.assetId)
committed = editor.commit()
if (committed) Outcome.Success(asset) else Outcome.Failure(ErrorCode.STORAGE_FAILURE)
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (_: SecurityException) {
    Outcome.Failure(ErrorCode.PERMISSION_DENIED)
}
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
// ───────────────────────── 字段 ─────────────────────────
// B：方言示范音试听播放器
private val previewPlayer = DemoDialectPlayer(context.applicationContext)

// main：游客录音回放播放器。若类中尚未声明，请补：
// private val recordingPlayer = LocalRecordingController(context.applicationContext)

// ─────────────────── saveRecording（两边合并） ───────────────────
/**
 * 可选访客录音：登记为本趟的 RECORDING 资产。
 * - 来源已是本 app 私有文件（如 newRecordingFile/newRecordingDraft 产物）→ 走 main 的直接登记路径；
 * - 来源是外部 content uri → 走 B 的 register 复制进私有目录后再登记。
 * 两条路径都写 selected-recording 索引。
 */
override suspend fun saveRecording(input: RecordingInput): Outcome<MediaAsset> = withContext(Dispatchers.IO) {
    if (input.tripId.isBlank() || input.sourceRef.isBlank())
        return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
    val uri = try { Uri.parse(input.sourceRef) }
        catch (_: Exception) { return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT) }
    if (uri.scheme != "content") return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
    try {
        // Captures belong to this app and remain readable across process restarts.
        if (!CaptureResultPolicy.isOwnCapture(uri.authority, context.packageName))
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (!readableNonEmpty(uri)) return@withContext Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)

        // —— B 路径：外部来源先复制进私有目录并登记 ——
        if (ownedFile(uri) == null) {
            val result = register(input.tripId, input.sourceRef, "RECORDING")
            if (result is Outcome.Success) {
                preferences.edit()
                    .putString("selected-recording/${input.tripId}", result.value.assetId)
                    .apply()
            }
            return@withContext result
        }

        // —— main 路径：来源已是本 app 私有文件，直接登记 ——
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

// ─────────────────── 回放：B 的示范音试听 ───────────────────
suspend fun previewRecording(assetId: String, tripId: String): Outcome<Unit> {
    val asset = (findReadableAsset(assetId) as? Outcome.Success)?.value
        ?: return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
    if (asset.tripId != tripId || asset.mediaType != "RECORDING") return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
    val source = record(assetId)?.optString("sourceRef") ?: return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
    return previewPlayer.playUri(Uri.parse(source))
}

// ─────────────────── 回放：main 的游客录音回放 ───────────────────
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

// ─────────────────── 短语选择与按短语的录音索引（B） ───────────────────
fun selectedPhrase(tripId: String): String? = preferences.getString("phrase/$tripId", null)
fun selectPhrase(tripId: String, phraseId: String): Boolean =
    preferences.edit().putString("phrase/$tripId", phraseId).commit()
fun recording(tripId: String, phraseId: String): MediaAsset? =
    preferences.getString("recording/$tripId/$phraseId", null)?.let(::record)
        ?.takeIf { it.optString("tripId") == tripId && it.optString("mediaType") == "RECORDING" }?.toAsset()

fun bindRecording(tripId: String, phraseId: String, asset: MediaAsset): Boolean =
    asset.tripId == tripId && asset.mediaType == "RECORDING" &&
        preferences.edit().putString("recording/$tripId/$phraseId", asset.assetId).commit()

fun deleteRecording(tripId: String, phraseId: String): Outcome<Unit> {
    val asset = recording(tripId, phraseId) ?: return Outcome.Success(Unit)
    val stored = record(asset.assetId) ?: return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
    val source = Uri.parse(stored.getString("sourceRef"))
    val file = ownedFile(source) ?: return Outcome.Failure(ErrorCode.INVALID_INPUT)
    // Remove only this asset and index; the historical TripService result is retained.
    if (!preferences.edit().remove("asset/${asset.assetId}").remove("recording/$tripId/$phraseId").commit())
        return Outcome.Failure(ErrorCode.STORAGE_FAILURE)
    return if (!file.exists() || file.delete()) Outcome.Success(Unit) else Outcome.Failure(ErrorCode.STORAGE_FAILURE)
}

// ─────────────────── 按趟的"当前选中录音"索引（main） ───────────────────
fun selectedRecording(tripId: String): MediaAsset? =
    preferences.getString("selected-recording/$tripId", null)
        ?.let(::record)
        ?.takeIf { it.optString("tripId") == tripId && it.optString("mediaType") == "RECORDING" }
        ?.toAsset()

fun clearSelectedRecording(tripId: String) {
    preferences.edit().remove("selected-recording/$tripId").apply()
}

// ─────────────────── 录音草稿与中断恢复（B） ───────────────────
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

// ─────────────────── 录音文件与 uri（main） ───────────────────
fun newRecordingFile(): File = File(context.filesDir, "recordings/${UUID.randomUUID()}.m4a")

fun recordingUri(file: File): Uri =
    FileProvider.getUriForFile(context, CaptureResultPolicy.authority(context.packageName), file)

// ─────────────────── 拍照 pending 流程（B） ───────────────────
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

// ─────────────────── 私有工具（B） ───────────────────
private fun mediaFile(folder: String, suffix: String): java.io.File =
    java.io.File(context.filesDir, "media/$folder").apply { mkdirs() }
        .let { java.io.File(it, UUID.randomUUID().toString() + suffix).apply { createNewFile() } }

private fun uriFor(file: java.io.File) =
    androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.media", file)

private fun ownedFile(uri: Uri): java.io.File? {
    if (uri.authority != "${context.packageName}.media") return null
    val segments = uri.pathSegments
    if (segments.size < 2 || segments.first() != "media") return null
    val root = java.io.File(context.filesDir, "media").canonicalFile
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

// ─────────────────── 私有工具（main） ───────────────────
private fun readableNonEmpty(uri: Uri): Boolean = try {
    context.contentResolver.openInputStream(uri)?.use { it.read() >= 0 } == true
} catch (_: Exception) { false }
}
