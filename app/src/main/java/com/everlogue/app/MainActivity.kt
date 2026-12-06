package com.everlogue.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.DocumentsContract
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
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import everlogue.contracts.*
import com.everlogue.app.di.AppGraph
import com.everlogue.app.media.PlaybackStatus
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
    val lifecycleOwner = LocalLifecycleOwner.current
    var cardRefresh by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) vm.cancelDialectPlayback()
            if (event == Lifecycle.Event.ON_RESUME) cardRefresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); vm.cancelDialectPlayback() }
    }
    DisposableEffect(trip?.tripId, trip?.currentStopId) {
        onDispose { vm.cancelDialectPlayback() }
    }
    val scope = rememberCoroutineScope()
    val card by produceState<Pair<StoryCardContent, Bitmap?>?>(null, trip?.tripId,
        trip?.tripStatus, vm.photoRevision, cardRefresh) {
        value = if (trip?.tripStatus == TripStatus.COMPLETED) vm.loadStoryCard(trip.tripId) else null
    }
    val photo by produceState<Bitmap?>(null, trip?.tripId, vm.photoAsset?.assetId, vm.photoRevision) {
        value = null
        val id = trip?.tripId
        if (id != null && vm.photoAsset != null) value = vm.decodeSelectedPhoto(id)
    }
    val committedPhotoId = trip?.routePlan?.stops?.firstOrNull()?.taskId?.let { taskId ->
        (trip.taskResults[taskId] as? PhotoResult)?.assetId
    }
    val legacyPhotoReadable by produceState<Boolean?>(null, trip?.tripId, committedPhotoId) {
        value = if (trip != null && committedPhotoId != null && committedPhotoId == "demo-photo/${trip.tripId}")
            vm.legacyPhotoReadable(trip.tripId, committedPhotoId) else null
    }
    val cardBitmap = remember(card) { card?.let { StoryCardRenderer.render(it.first, it.second) } }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.selectPhoto(uri)
    }
    var exportMessage by remember(trip?.tripId) { mutableStateOf<String?>(null) }
    var exporting by remember(trip?.tripId) { mutableStateOf(false) }
    var failNextExport by remember(trip?.tripId) { mutableStateOf(false) }
    val exportCard = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri == null) {
            exportMessage = "已取消导出。"
        } else scope.launch {
            exporting = true
            val injectFailure = failNextExport
            failNextExport = false
            exportMessage = try {
                val journey = checkNotNull(trip)
                val latest = vm.loadStoryCard(journey.tripId) ?: error("Completed trip unavailable")
                withContext(Dispatchers.IO) {
                    if (injectFailure) error("Debug write failure")
                    val rendered = StoryCardRenderer.render(latest.first, latest.second)
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        check(rendered.compress(Bitmap.CompressFormat.PNG, 100, output))
                        output.flush()
                    } ?: error("Cannot open selected file")
                }
                "故事卡 PNG 已保存。"
            } catch (_: Exception) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                    .onFailure { runCatching { context.contentResolver.delete(uri, null, null) } }
                "保存失败，请重试。"
            } finally { exporting = false }
        }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        if (permissions.values.any { it }) vm.gpsArrive() else vm.locationPermissionDenied()
    }
    var tag by remember(trip?.tripId, trip?.currentStopId) { mutableStateOf<String?>(null) }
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
                    if (committedPhotoId != null && vm.photoAsset?.assetId == committedPhotoId) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(checked = vm.photoAsset?.allowStoryCardUse == true,
                                onCheckedChange = vm::setCardConsent)
                            Text(if (vm.photoAsset?.allowStoryCardUse == true) "同意故事卡用图" else "故事卡不使用照片")
                        }
                    }
                    if (legacyPhotoReadable != null) Text(if (legacyPhotoReadable == true)
                        "旧行程照片可读取，但无故事卡用途授权；本次显示文字卡。" else
                        "旧行程照片映射缺失或不可读；本次显示文字卡。",
                        style = MaterialTheme.typography.bodySmall)
                    Image(cardBitmap.asImageBitmap(), contentDescription = "本次行程故事卡预览",
                        modifier = Modifier.fillMaxWidth().height(340.dp), contentScale = ContentScale.Fit)
                    Button(enabled = !exporting, onClick = { exportCard.launch("入景-${trip?.tripId?.take(8)}.png") }) {
                        Text("导出 PNG")
                    }
                    if (BuildConfig.DEBUG) OutlinedButton(onClick = { failNextExport = true }) {
                        Text(if (failNextExport) "下一次保存将模拟失败" else "开发测试：下次保存失败")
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
                Text("选择一张本地照片")
                if (photo != null) {
                    Image(photo!!.asImageBitmap(), contentDescription = "本次行程选择的照片",
                        modifier = Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Crop)
                } else if (vm.photoAsset != null) {
                    Text("照片暂时无法读取，请重新选图；已完成的行程仍可导出文字故事卡。")
                } else Text("本次行程尚无照片，请先选图")
                OutlinedButton(onClick = { pickPhoto.launch(arrayOf("image/*")) }) {
                    Text(if (vm.photoAsset == null) "从设备选图" else "替换照片")
                }
                vm.photoAsset?.let { asset ->
                    Text("照片编号：${asset.assetId.take(8)}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(checked = asset.allowStoryCardUse, onCheckedChange = vm::setCardConsent)
                        Text(if (asset.allowStoryCardUse) "同意用于本趟故事卡" else "不用于故事卡（可随时同意）")
                    }
                }
                Text("也可取消选图后重选；故事卡授权不影响任务完成。", style = MaterialTheme.typography.bodySmall)
                Text("选择景物")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("willow", "water").forEach { id ->
                        FilterChip(selected = tag == id, onClick = { tag = id }, label = { Text(tagName(id)) })
                    }
                }
                Button(enabled = tag != null && photo != null, onClick = {
                    tag?.let(vm::submitPhoto)
                }) { Text("确认景物并提交任务") }
            } else {
                val phraseId = vm.dialectPhraseId
                Text("开发样例 · ${phraseId ?: "短句待配置"}：本地提示音不是正式方言录音。")
                Button(onClick = vm::playDialectSample,
                    enabled = phraseId != null && !vm.busy &&
                        vm.playbackStatus != PlaybackStatus.PLAYING && vm.playbackStatus != PlaybackStatus.READY) {
                    Text(if (vm.playbackStatus == PlaybackStatus.PLAYING) "正在播放…" else
                        if (vm.playbackStatus == PlaybackStatus.FAILED) "重试本地提示音" else "播放本地提示音")
                }
                if (vm.playbackStatus == PlaybackStatus.FAILED)
                    Text("播放失败，请重试。", color = MaterialTheme.colorScheme.error)
                if (vm.playbackStatus == PlaybackStatus.READY) Text("本次提示音已播毕，可以确认体验。")
                OutlinedButton(onClick = vm::armDebugPlaybackFailure,
                    enabled = vm.playbackStatus != PlaybackStatus.PLAYING && vm.playbackStatus != PlaybackStatus.READY) {
                    Text(if (vm.debugFailureArmed) "下一次播放将模拟失败" else "开发测试：下次播放失败")
                }
                Button(enabled = phraseId != null && vm.playbackStatus == PlaybackStatus.READY && !vm.busy,
                    onClick = vm::submitDialect) {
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
