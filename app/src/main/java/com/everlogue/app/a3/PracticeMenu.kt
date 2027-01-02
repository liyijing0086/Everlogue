package com.everlogue.app.a3

import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

import java.util.UUID

internal fun tagFor(tags: JSONObject, label: String) =
    tags.keys().asSequence().single { tags.getString(it) == label }

internal fun practiceLabel(kind: String) = when(kind) {
    "OBSERVE" -> "描述你观察到的细节"
    "LISTEN" -> "静听后的环境声或静默，不录人声"
    "WRITE" -> "私人创作"
    "DIALOGUE" -> "向角色提问或继续追问"
    "READ" -> "选择上方资料，写下理解和依据"
    "CHOICE" -> "说明你的取舍"
    else -> "你的解释"
}

@Composable
internal fun PracticeMenu(vm: A3ViewModel, theme: String, role: String) {
    var expanded by remember { mutableStateOf(false) }
    var series by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf(false) }
    OutlinedButton({
        expanded = !expanded
        if (expanded) vm.listPractice(theme,role)
    }, enabled = !vm.busy) { Text(if (expanded) "收起练习" else "任务练习 · 未经 T1") }
    if (!expanded) return
    val menu = vm.practiceMenu ?: return
    if (menu.words("theme") != theme || menu.words("role") != role) return
    Text("默认仅练习所选任务，后端记录测试回执。多站按素材顺序，每站一项，不代表可行路线。")
    Row { Checkbox(series,{series=it}); Text("同故事多站练习") }
    Row { Checkbox(online,{online=it}); Text("调用在线 AI 生成反馈和后续章节") }
    menu.rows("choices").groupBy { it.words("title") }.forEach { (title, options) ->
        Text(title)
        options.forEach { opt ->
            OutlinedButton({
                vm.startPractice(JSONObject().put("theme",theme).put("role",role)
                    .put("story",opt.words("story")).put("task",opt.words("task"))
                    .put("series",series).put("online",online))
            },enabled=!vm.busy) {
                Text(opt.words("station")+" · "+opt.words("name")+" · "+opt.words("kind"))
            }
        }
    }
}

@Composable
internal fun PracticePhoto(busy: Boolean, preview:Boolean=true, changed: (String, Bitmap?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    fun load(uri: Uri, capture: File? = null) {
        changed("",null)
        error = false
        bitmap = null
        scope.launch {
            try {
                bitmap = withContext(Dispatchers.IO) {
                    val file = copyPicture(context,uri)
                    try { requireNotNull(BitmapFactory.decodeFile(file.path)) }
                    finally { file.delete() }
                }
                changed(UUID.randomUUID().toString().replace("-", ""),bitmap)
            } catch (_: Exception) { error = true }
            finally { capture?.delete() }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        if (it != null) load(it)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        pending?.let { path ->
            val file = File(path)
            if (ok) load(Uri.fromFile(file), file) else file.delete()
        }
        pending = null
    }
    Caption("照片默认只存本机，所选主景不能证明到访。")
    Row {
        OutlinedButton({ runCatching { picker.launch("image/*") }.onFailure { error=true } },enabled=!busy) { Text("选择图片") }
        Spacer(Modifier.width(12.dp))
        Button({
            runCatching {
                val dir = File(context.filesDir,"captures").apply { mkdirs() }
                val file = File.createTempFile("practice-", ".jpg",dir)
                pending = file.path
                camera.launch(FileProvider.getUriForFile(context,context.packageName+".photos",file))
            }.onFailure { pending?.let { File(it).delete() }; pending=null; error=true }
        },enabled=!busy) { Text("拍摄或重拍") }
    }
    if (error) Text("无法读取照片，请重新选择。")
    if(preview) bitmap?.let { Image(it.asImageBitmap(),"主景预览",Modifier.height(160.dp)) }
}
