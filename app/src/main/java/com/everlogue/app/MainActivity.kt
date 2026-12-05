package com.everlogue.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.viewmodel.compose.viewModel
import everlogue.contracts.*
import com.everlogue.app.di.AppGraph
import com.everlogue.app.recap.StoryCardContent
import com.everlogue.app.recap.StoryCardRenderer
import com.everlogue.app.ui.TripViewModel
import com.everlogue.app.ui.theme.EverlogueTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val demo = AppGraph.demoTrip(this)
        setContent {
            val vm: TripViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = TripViewModel(demo) as T
            })
            EverlogueTheme { TripScreen(vm) }
        }
    }
}

@Composable
private fun TripScreen(vm: TripViewModel) {
    val trip = vm.trip
    val context = LocalContext.current
    val card = remember(trip) { trip?.let(StoryCardContent::fromTrip) }
    val photo by produceState<Bitmap?>(null, trip?.tripId, vm.photoUri) {
        value = null
        val id = trip?.tripId
        if (id != null && vm.photoUri != null) value = withContext(Dispatchers.IO) { vm.decodePhoto(id) }
    }
    val cardBitmap = remember(card, photo) { card?.let { StoryCardRenderer.render(it, photo) } }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.selectPhoto(uri)
    }
    var exportMessage by remember(trip?.tripId) { mutableStateOf<String?>(null) }
    val exportCard = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri == null) {
            exportMessage = "已取消导出。"
        } else {
            exportMessage = try {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    check(cardBitmap?.compress(Bitmap.CompressFormat.PNG, 100, output) == true)
                } ?: error("Cannot open selected file")
                "故事卡 PNG 已保存。"
            } catch (_: Exception) { "保存失败，请重新选择位置。" }
        }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        if (permissions.values.any { it }) vm.gpsArrive() else vm.locationPermissionDenied()
    }
    var tag by remember(trip?.tripId, trip?.currentStopId) { mutableStateOf<String?>(null) }
    var played by remember(trip?.tripId, trip?.currentStopId) { mutableStateOf(false) }
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("入景", style = MaterialTheme.typography.headlineLarge)
            if (!vm.available) {
                Text("演示内容仅在 Debug 版本提供。")
                return@Column
            }
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (vm.busy) {
                Text(if (vm.generating) "正在为本次行程准备完整剧本…" else "正在处理…")
                CircularProgressIndicator()
                return@Column
            }
            vm.pendingStart?.let { pending ->
                Text("确认西湖路线", style = MaterialTheme.typography.headlineSmall)
                Text("身份：画坊学徒")
                Text("主题：${if (pending.themeId == "old_friend") "故人重逢" else "江湖送信"}")
                Text("路线：${vm.pendingRouteNames.joinToString(" → ")}")
                Text("确认后将为本次行程准备开场、两站对白、景物分支与结局。")
                Text(if (vm.hasOnlineModel) "在线生成失败时使用同主题内置剧本。" else
                    "当前未配置在线模型，使用同主题内置示例剧本。",
                    style = MaterialTheme.typography.bodySmall)
                Button(onClick = { vm.startPrepared() }) {
                    Text(if (vm.startFailed) "重试准备剧本" else "确认路线并开始")
                }
                if (vm.startFailed) OutlinedButton(onClick = { vm.startPrepared(useBuiltIn = true) }) {
                    Text("使用内置剧本继续")
                }
                OutlinedButton(onClick = vm::cancelPreparation) { Text("返回主题选择") }
                return@Column
            }
            if (trip != null) {
                Text(if (trip.themeId == "old_friend") "西湖 · 故人重逢" else "西湖 · 江湖送信")
                Text("本次剧本：${trip.scriptId ?: "准备中"}" +
                    if (vm.hasOnlineModel) "" else "（内置示例）", style = MaterialTheme.typography.bodySmall)
                trip.activeDialogue?.let { node ->
                    val speaker = when (node.npcId) {
                        "master" -> "画坊师傅"
                        "gardener" -> "柳园花匠"
                        "merchant" -> "老街摊主"
                        else -> node.npcId
                    }
                    Dialogue(speaker, node.text)
                }
            }
            if (trip == null || trip.tripStatus == TripStatus.COMPLETED) {
                Text(if (trip == null) "选择本次西湖委托" else "委托已完成，可选择新委托重新体验")
                if (cardBitmap != null) {
                    Text("本次行程故事卡", style = MaterialTheme.typography.titleLarge)
                    Image(cardBitmap.asImageBitmap(), contentDescription = "本次行程故事卡预览",
                        modifier = Modifier.fillMaxWidth().height(340.dp), contentScale = ContentScale.Fit)
                    Button(onClick = { exportCard.launch("入景-${trip?.tripId?.take(8)}.png") }) {
                        Text("导出 PNG")
                    }
                    exportMessage?.let { Text(it) }
                }
                Button(onClick = { vm.prepare("old_friend") }) { Text(if (trip == null) "开始西湖演示 · 故人重逢" else "重新体验 · 故人重逢") }
                OutlinedButton(onClick = { vm.prepare("jianghu_letter") }) { Text("江湖送信") }
                return@Column
            }
            if (trip.activeDialogue?.choices?.isNotEmpty() == true) {
                Button(onClick = vm::accept) { Text("接受委托") }
                return@Column
            }
            val stop = trip.routePlan.stops.firstOrNull { it.stopId == trip.currentStopId } ?: return@Column
            val first = stop == trip.routePlan.stops.first()
            val name = if (first) "柳浪闻莺" else "清河坊"
            if (trip.stopStates[stop.stopId] == StopStatus.PENDING) {
                Text("下一站：$name", style = MaterialTheme.typography.headlineSmall)
                Button(onClick = { vm.arrive(ArrivalSource.DEMO) }) { Text("演示到站 · $name") }
                OutlinedButton(onClick = { vm.arrive(ArrivalSource.MANUAL) }) { Text("手动到站 · $name") }
                OutlinedButton(onClick = {
                    val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        .any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
                    if (granted) vm.gpsArrive() else locationPermission.launch(arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }) { Text("使用当前位置到站") }
                Text("GPS 到站需景区提供已核实的坐标和半径；演示到站无需定位。",
                    style = MaterialTheme.typography.bodySmall)
            } else if (first) {
                Text("选择一张本地照片（可跳过）")
                if (photo != null) {
                    Image(photo!!.asImageBitmap(), contentDescription = "本次行程选择的照片",
                        modifier = Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Crop)
                } else if (vm.photoUri != null) {
                    Text("照片暂时无法读取，仍可继续并导出文字故事卡。")
                } else Text("本次行程尚无照片")
                OutlinedButton(onClick = { pickPhoto.launch(arrayOf("image/*")) }) {
                    Text(if (vm.photoUri == null) "从设备选图" else "替换照片")
                }
                Text("也可跳过照片，继续选择景物。", style = MaterialTheme.typography.bodySmall)
                Text("选择景物")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("willow", "water").forEach { id ->
                        FilterChip(selected = tag == id, onClick = { tag = id }, label = { Text(tagName(id)) })
                    }
                }
                Button(enabled = tag != null, onClick = {
                    tag?.let { vm.submit(PhotoResult("demo-photo/${trip.tripId}", it)) }
                }) { Text("确认景物并提交任务") }
            } else {
                Text("方言演示使用模拟播放事件。")
                Button(onClick = { played = true }, enabled = !played) { Text("模拟播放完成") }
                Button(enabled = played, onClick = { vm.submit(DialectResult("phrase_01", true)) }) {
                    Text("确认方言体验")
                }
            }
        }
    }
}

@Composable
private fun Dialogue(speaker: String, text: String) {
    Card { Column(Modifier.fillMaxWidth().padding(20.dp)) {
        Text(speaker, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    } }
}

private fun tagName(tagId: String?): String = when (tagId) {
    "willow" -> "柳影"
    "water" -> "湖光"
    else -> "未选择"
}
