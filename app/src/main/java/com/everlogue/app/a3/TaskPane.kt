package com.everlogue.app.a3

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

internal fun copyPicture(context: Context, source: Uri): File {
    val resolver = context.contentResolver
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, options) }
    require(options.outWidth > 0 && options.outHeight > 0) { "无法读取这张图片。" }
    var sample = 1
    while (maxOf(options.outWidth, options.outHeight) / sample > 1800) sample *= 2
    val bitmap = if (android.os.Build.VERSION.SDK_INT >= 28) {
        android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(resolver,source)) { decoder,_,_ ->
            decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(sample)
        }
    } else resolver.openInputStream(source)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("无法解码图片。")
    val file = File.createTempFile("a3-preview-", ".jpg", context.cacheDir)
    try {
        file.outputStream().use { require(bitmap.compress(Bitmap.CompressFormat.JPEG, 86, it)) }
    } finally {
        bitmap.recycle()
    }
    return file
}

@Composable internal fun TaskPane(vm: A3ViewModel, model: JSONObject) {
    val guide = model.optJSONObject("guide") ?: return
    val key = guide.optString("taskId")
    val accepted = guide.optString("status") == "ACCEPTED"
    val done = guide.optString("status") in setOf("TEXT_DONE", "MEDIA_REVIEWED")
    val media = guide.optJSONArray("media")
    val photo = (0 until (media?.length() ?: 0)).any { media?.optString(it) == "photo" }
    val voice = (0 until (media?.length() ?: 0)).any { media?.optString(it) == "audio" }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = LocalLifecycleOwner.current
    var text by rememberSaveable(key) { mutableStateOf("") }
    var notice by remember(key) { mutableStateOf("") }
    var capturePath by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var asset by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var consent by remember(key, asset) { mutableStateOf(false) }
    var recorder by remember(key) { mutableStateOf<A3Recorder?>(null) }
    var recordingPath by remember(key) { mutableStateOf<File?>(null) }
    var finishing by remember { mutableStateOf(false) }
    var leave by rememberSaveable { mutableStateOf(false) }

    fun clearMedia() { asset?.let { File(it).delete() }; asset = null }

    fun installPicture(uri: Uri, cameraFile: File? = null) {
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { copyPicture(context, uri) }
                clearMedia()
                asset = file.absolutePath
                notice = "照片已保存在本机，确认后才上传。"
            } catch (e: Exception) {
                notice = e.message ?: "图片读取失败。"
            } finally {
                cameraFile?.delete()
            }
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) installPicture(uri)
    }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            var file: File? = null
            try {
                file = withContext(Dispatchers.IO) {
                    val target = File.createTempFile("a3-import-", ".wav", context.cacheDir)
                    try {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                            val out = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(8192)
                            while (true) {
                                val count = stream.read(chunk)
                                if (count < 0) break
                                require(out.size() + count <= 8_388_608) { "录音超过 8 MiB。" }
                                out.write(chunk, 0, count)
                            }
                            out.toByteArray()
                        } ?: error("无法读取录音。")
                        require(bytes.size >= 44) { "录音太短。" }
                        target.writeBytes(bytes)
                        target
                    } catch (error: Exception) {
                        target.delete()
                        throw error
                    }
                }
                clearMedia()
                asset = file.absolutePath
                notice = "已选择录音，确认后才上传。"
            } catch (e: Exception) {
                file?.delete()
                notice = e.message ?: "无法选择录音。"
            }
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = capturePath?.let(::File)
        capturePath = null
        if (success && file != null) installPicture(Uri.fromFile(file), file)
        else file?.delete()
    }

    fun startRecording() {
        try {
            val file = File.createTempFile("a3-audio-", ".wav", context.cacheDir)
            val instance = A3Recorder(file)
            instance.start()
            clearMedia()
            recorder = instance
            recordingPath = file
            notice = "正在录音，最长 30 秒。"
        } catch (e: Exception) {
            notice = e.message ?: "无法开始录音。"
        }
    }

    fun stopRecording(keep: Boolean) {
        val instance = recorder ?: return
        val file = recordingPath ?: return
        instance.stop()
        recorder = null
        recordingPath = null
        finishing = true
        scope.launch {
            withContext(Dispatchers.IO) { instance.await() }
            finishing = false
            if (keep && instance.valid) {
                asset = file.absolutePath
                notice = "录音已保存在本机，确认后才上传。"
            } else {
                file.delete()
                notice = "未保留这段录音。"
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) startRecording() else notice = "麦克风未授权，可输入文字。"
    }
    val observedRecorder by rememberUpdatedState(recorder)
    val stopActive by rememberUpdatedState<(Boolean) -> Unit>(::stopRecording)
    val visible=JourneyVisible.current
    androidx.compose.runtime.LaunchedEffect(visible) {
        if(!visible && observedRecorder!=null) stopActive(false)
    }
    DisposableEffect(owner, key) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && observedRecorder != null) stopActive(false)
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            observedRecorder?.stop()
        }
    }

    Text(guide.optString("label") + " · 约 " + guide.optInt("minutes") + " 分钟",
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Text(guide.optString("title"), style = MaterialTheme.typography.titleLarge)
    Text(guide.optString("why"))
    Text(guide.optString("steps"))
    Text(guide.optString("output"))
    val phrases = guide.optJSONArray("phrases")
    for (i in 0 until (phrases?.length() ?: 0)) phrases?.optJSONObject(i)?.let {
        Text(it.optString("dialectText"), style = MaterialTheme.typography.titleMedium)
        Text(it.optString("mandarinMeaning"))
        Text("本条暂无经核验的示范音频。录音转写用于理解内容。")
    }

    if (!accepted && !done) Button({ vm.command("accept") }, enabled = !vm.busy) { Text("接受委托") }
    if (!done && guide.optString("status") != "REFUSED") {
        TextButton({ vm.command("reject", done = { clearMedia() }) }, enabled = !vm.busy && recorder == null) {
            Text("拒绝委托")
        }
    }
    if (!done && !guide.isNull("alternate")) OutlinedButton({
        vm.command("replace", done = { clearMedia() })
    }, enabled = !vm.busy && recorder == null) { Text("换一个任务") }

    if (accepted) {
        if (photo) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    val dir = File(context.filesDir, "captures").apply { mkdirs() }
                    val file = File.createTempFile("a3-camera-", ".jpg", dir)
                    try {
                        capturePath = file.absolutePath
                        camera.launch(FileProvider.getUriForFile(context, context.packageName + ".photos", file))
                    } catch (_: Exception) {
                        file.delete(); capturePath = null; notice = "相机不可用，可以选照片或提交文字。"
                    }
                }, enabled = !vm.busy) { Text("拍照") }
                OutlinedButton({ pick.launch(arrayOf("image/*")) }, enabled = !vm.busy) { Text("选照片") }
            }
        }
        if (voice) {
            if (recorder != null) Button({ stopRecording(true) }, enabled = !finishing) { Text("停止录音") }
            else Button({
                if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                    startRecording() else permission.launch(Manifest.permission.RECORD_AUDIO)
            }, enabled = !vm.busy && !finishing) { Text("开始录音") }
            if (recorder == null) OutlinedButton({ pickAudio.launch(arrayOf("audio/*")) },
                enabled = !vm.busy && !finishing) { Text("选取本地录音") }
        }
        if (asset != null) {
            if (photo) {
                val bitmap = remember(asset) {
                    BitmapFactory.decodeFile(asset, BitmapFactory.Options().apply { inSampleSize = 3 })
                }
                if (bitmap != null) Image(bitmap.asImageBitmap(), "待上传照片", Modifier.fillMaxWidth().height(146.dp),
                    contentScale = ContentScale.Fit)
            }
            if (!photo) {
                val player = remember(asset) { android.media.MediaPlayer() }
                androidx.compose.runtime.LaunchedEffect(visible) { if(!visible) runCatching { player.reset() } }
                androidx.compose.runtime.DisposableEffect(player) { onDispose { player.release() } }
                OutlinedButton({
                    try {
                        player.reset()
                        player.setDataSource(requireNotNull(asset))
                        player.prepare()
                        player.start()
                    } catch (_: Exception) { notice = "无法试听，请检查音频格式。" }
                }, enabled = !vm.busy) { Text("本机试听") }
            }
            Button({ consent = true }, enabled = !vm.busy) { Text(if (photo) "确认提交照片" else "确认提交录音") }
            TextButton(::clearMedia, enabled = !vm.busy) { Text("丢弃这次媒体") }
        }
        OutlinedTextField(text, { text = it.take(1200) }, Modifier.fillMaxWidth(),
            label = { Text("文字替代或创作内容") }, maxLines = 5, enabled = !vm.busy)
        OutlinedButton({ vm.command("submit", text, done = { text = "" }) },
            enabled = !vm.busy && text.isNotBlank()) { Text("提交文字") }
    }

    if (consent && asset != null) AlertDialog(onDismissRequest = { consent = false },
        title = { Text("将所选媒体提交给 AI？") },
        text = { Text("深度识别需将文件发送至本地服务，再交给 DeepSeek。仅提交你有权上传的照片或录音。") },
        confirmButton = { TextButton({
            consent = false
            asset?.let { vm.command("submit", file = File(it), channel = if (photo) "photo" else "audio",
                done = { clearMedia() }) }
        }) { Text("同意并上传") } },
        dismissButton = { TextButton({ consent = false }) { Text("取消") } })

    val result = guide.optJSONObject("assessment")
    if (result != null && !result.isNull("evidence") && guide.optString("submittedAs") != "text") {
        Text(if (guide.optString("submittedAs") == "audio") "录音转写片段" else "AI 观察片段",
            style = MaterialTheme.typography.titleMedium)
        Text(result.optString("evidence"))
    }
    val refs = model.optJSONObject("opening")?.optJSONArray("references")
    if (refs != null && refs.length() > 0) {
        val titles = (0 until refs.length()).mapNotNull { refs.optJSONObject(it)?.optString("title") }
        Text("已核验素材 · " + titles.joinToString("、"), style = MaterialTheme.typography.bodySmall)
    }
    if (notice.isNotBlank()) Text(notice)
    val turns = model.optJSONArray("turns")
    val recent = if (turns != null && turns.length() > 0) turns.optJSONObject(turns.length() - 1)?.optJSONObject("reply") else null
    if ((done || accepted) && recent != null) {
        val line = recent.optString("dialogue").takeUnless { recent.isNull("dialogue") }.orEmpty()
        if (line.isNotBlank()) Text(line, style = MaterialTheme.typography.bodyLarge)
        Text(recent.optString("narration"))
    }
    if (done) {
        Text("本次互动已记录 · 开发体验")
        if (recent != null && text.isEmpty()) OutlinedButton({
            text = recent.optString("dialogue").takeUnless { recent.isNull("dialogue") }
                .orEmpty().ifBlank { recent.optString("narration") }.take(240)
        }, enabled = !vm.busy) { Text("采用反馈为游记草稿") }
        OutlinedTextField(text, { text = it.take(240) }, Modifier.fillMaxWidth(),
            label = { Text("选择或修改后，可带入下一站与故事卡") }, enabled = !vm.busy)
        OutlinedButton({ vm.command("share", text, done = { notice = "已带入游记。"; text = "" }) },
            enabled = !vm.busy && text.isNotBlank()) { Text("确认带入游记") }
    }
    Button({
        if (done) vm.command("close", done = { clearMedia() }) else leave = true
    }, enabled = !vm.busy && recorder == null) { Text(if (done) "结束本站，查看下一站" else "跳过任务并结束本站") }
    if (leave) AlertDialog(onDismissRequest = { leave = false },
        title = { Text("结束本站，保留未完成状态？") },
        confirmButton = { TextButton({
            leave = false
            vm.command("close", omit = true, done = { clearMedia() })
        }) { Text("确认结束本站") } },
        dismissButton = { TextButton({ leave = false }) { Text("留在本站") } })
}
