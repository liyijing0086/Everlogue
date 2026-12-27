package com.everlogue.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import everlogue.contracts.*
import com.everlogue.app.di.AppGraph
import com.everlogue.app.media.CaptureResultPolicy
import com.everlogue.app.media.DialectAudioCatalog
import com.everlogue.app.media.StoryCardSharePolicy
import com.everlogue.app.media.PlaybackStatus
import com.everlogue.app.recap.StoryCardContent
import com.everlogue.app.recap.StoryCardRenderer
import com.everlogue.app.recap.prepareStoryCardShare

import com.everlogue.app.route.DebugArrivalTargets
import com.everlogue.app.route.MapTargetPolicy
import com.everlogue.app.ui.EverlogueHome
import com.everlogue.app.ui.RoleSelectionScreen
import com.everlogue.app.ui.TripViewModel
import com.everlogue.app.ui.theme.EverlogueTheme
import com.everlogue.app.a3.A3Screen
import com.everlogue.app.a3.A3ViewModel
import androidx.compose.runtime.saveable.rememberSaveable
import java.io.File
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val demo by lazy { AppGraph.demoTrip(this) }
        setContent {
            var legacy by rememberSaveable { mutableStateOf(false) }
            if (!legacy) {
                val prototype: A3ViewModel = viewModel()
                EverlogueTheme { com.everlogue.app.a3.Core(prototype) { legacy = true } }
                return@setContent
            }
            val vm: TripViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = TripViewModel(demo) as T
            })
            androidx.activity.compose.BackHandler { legacy = false }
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

            if (event == Lifecycle.Event.ON_PAUSE) { vm.pauseMedia(); vm.setForeground(false) }
            if (event == Lifecycle.Event.ON_RESUME) vm.setForeground(true)
            if (event == Lifecycle.Event.ON_RESUME) cardRefresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        vm.setForeground(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); vm.pauseMedia(); vm.setForeground(false) }
    }
    DisposableEffect(trip?.tripId, trip?.currentStopId) {
        onDispose { vm.pauseMedia() }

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

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        vm.finishCapture(success)
    }
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startRecording() else vm.microphoneDenied()
    }
    val requestRecording = {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            vm.startRecording()
        else microphone.launch(Manifest.permission.RECORD_AUDIO)
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.selectPhoto(uri)
    }
    var exportMessage by remember(trip?.tripId) { mutableStateOf<String?>(null) }
    var exporting by remember(trip?.tripId) { mutableStateOf(false) }
    var failNextExport by remember(trip?.tripId) { mutableStateOf(false) }
    var exportedUri by remember(trip?.tripId) { mutableStateOf<Uri?>(null) }
    var exportedConsent by remember(trip?.tripId) { mutableStateOf<Boolean?>(null) }
    var shareMessage by remember(trip?.tripId) { mutableStateOf<String?>(null) }
    var previewOpen by remember(trip?.tripId) { mutableStateOf(false) }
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
                exportedUri = uri
                exportedConsent = vm.photoAsset?.allowStoryCardUse == true
                "故事卡 PNG 已保存。"
            } catch (_: Exception) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                    .onFailure { runCatching { context.contentResolver.delete(uri, null, null) } }
                "保存失败，请重试。"
            } finally { exporting = false }
        }
    }
    val shareCard: () -> Unit = share@{
        val journey = trip
        if (exporting) return@share
        if (journey == null || !StoryCardSharePolicy.canShare(journey.tripStatus, cardBitmap != null)) {
            shareMessage = "完成行程后才能分享故事卡。"
            return@share
        }
        exporting = true
        shareMessage = null
        scope.launch {
            val candidate = exportedUri
            val exportedReadable = candidate != null && withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(candidate)?.use { it.read() >= 0 } == true
                }.getOrDefault(false)
            }
            val currentConsent = vm.photoAsset?.allowStoryCardUse == true
            val reuseExport = StoryCardSharePolicy.shouldReuseExport(
                exportedReadable, exportedConsent, currentConsent)
            val uri = if (reuseExport) candidate else withContext(Dispatchers.IO) {
                runCatching {
                    val latest = vm.loadStoryCard(journey.tripId) ?: error("Story card unavailable")
                    val dir = File(context.filesDir, "exports").apply { mkdirs() }
                    val file = File(dir, StoryCardSharePolicy.shareFileName(journey.tripId))
                    val rendered = StoryCardRenderer.render(latest.first, latest.second)
                    file.outputStream().use { output ->
                        check(rendered.compress(Bitmap.CompressFormat.PNG, 100, output))
                        output.flush()
                    }
                    FileProvider.getUriForFile(context,
                        CaptureResultPolicy.authority(context.packageName), file)
                }.getOrNull()
            }
            if (uri == null) {
                shareMessage = "故事卡文件不可用，请先导出或稍后重试。"
                return@launch
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("story-card", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val targets = runCatching {
                context.packageManager.queryIntentActivities(send, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrNull()
            if (targets.isNullOrEmpty()) {
                shareMessage = "未找到可接收图片的应用。"
                return@launch
            }
            try {
                context.startActivity(Intent.createChooser(send, "分享故事卡"))
                shareMessage = if (reuseExport) "已打开分享面板（分享已导出的 PNG）。"
                    else "已打开分享面板（使用应用内故事卡副本）。"
            } catch (_: ActivityNotFoundException) {
                shareMessage = "未找到可接收图片的应用。"
            }
        }
    }
    var requestAutomaticArrival by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        val automatic = requestAutomaticArrival
        requestAutomaticArrival = false
        if (permissions.values.any { it }) {
            if (automatic) vm.gpsArrive() else vm.measureArrival()
        } else vm.locationPermissionDenied()
    }
    var tag by remember(trip?.tripId, trip?.currentStopId) { mutableStateOf<String?>(null) }
    var mapMessage by remember(trip?.tripId, trip?.currentStopId) { mutableStateOf<String?>(null) }
    if (trip == null && vm.pendingStart == null) {
        var showRoles by remember { mutableStateOf(false) }
        var autoThemes by remember { mutableStateOf(false) }
        if (showRoles) {
            RoleSelectionScreen(
                onBack = { showRoles = false },
                onConfirm = {
                    showRoles = false
                    autoThemes = true
                },
            )
        } else {
            EverlogueHome(
                onOldFriend = { autoThemes = false; vm.prepare("old_friend") },
                onJianghuLetter = { autoThemes = false; vm.prepare("jianghu_letter") },
                onStart = { showRoles = true },
                startWithThemes = autoThemes,
            )
        }
        return
    }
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
                RouteOverview(pending.routePlan, vm.routePlaces, vm.currentLocation)
                EndpointEditor("调整起点", vm.routePlaces) { vm.changeEndpoints(it, pending.routePlan.endPoint) }
                EndpointEditor("调整终点", vm.routePlaces) { vm.changeEndpoints(pending.routePlan.startPoint, it) }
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
            if (trip?.tripStatus == TripStatus.COMPLETED && vm.recordingAsset != null)
                RecordingControls(vm, requestRecording, completed = true)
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
                        Text("关闭开关即撤回本趟故事卡用图；已导出的旧 PNG 不会改动。",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (legacyPhotoReadable != null) Text(if (legacyPhotoReadable == true)
                        "旧行程照片可读取，但无故事卡用途授权；本次显示文字卡。" else
                        "旧行程照片映射缺失或不可读；本次显示文字卡。",
                        style = MaterialTheme.typography.bodySmall)
                    Image(cardBitmap.asImageBitmap(), contentDescription = "本次行程故事卡预览",
                        modifier = Modifier.fillMaxWidth().height(340.dp).clickable { previewOpen = true },
                        contentScale = ContentScale.Fit)
                    Text("点击卡片查看大图，可在预览中分享。", style = MaterialTheme.typography.bodySmall)
                    Button(enabled = !exporting, onClick = { exportCard.launch("入景-${trip?.tripId?.take(8)}.png") }) {
                        Text("导出 PNG")
                    }
                    if (BuildConfig.DEBUG) OutlinedButton(onClick = { failNextExport = true }) {
                        Text(if (failNextExport) "下一次保存将模拟失败" else "开发测试：下次保存失败")
                    }
                    exportMessage?.let { Text(it) }
                    Button(enabled = !exporting && cardBitmap != null, onClick = shareCard) {
                        Text("分享故事卡")
                    }
                    shareMessage?.let { Text(it) }
                }
                Button(onClick = { vm.prepare("old_friend") }) { Text(if (trip == null) "开始西湖演示 · 故人重逢" else "重新体验 · 故人重逢") }
                OutlinedButton(onClick = { vm.prepare("jianghu_letter") }) { Text("江湖送信") }
                return@Column
            }
            RouteOverview(trip.routePlan, vm.routePlaces, vm.currentLocation)
            Text(vm.locationMessage, style = MaterialTheme.typography.bodySmall)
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
                val mapTarget = MapTargetPolicy.resolve(name, vm.currentStopPlace)
                OutlinedButton(onClick = {
                    mapMessage = null
                    val uri = if (mapTarget.precise)
                        Uri.parse("geo:${mapTarget.latitude},${mapTarget.longitude}?q=${mapTarget.latitude},${mapTarget.longitude}(${Uri.encode(name)})")
                    else Uri.parse("geo:0,0?q=${Uri.encode("杭州 $name")}")
                    val view = Intent(Intent.ACTION_VIEW, uri)
                    val handlers = runCatching {
                        context.packageManager.queryIntentActivities(view, PackageManager.MATCH_DEFAULT_ONLY)
                    }.getOrNull()
                    if (handlers.isNullOrEmpty()) {
                        mapMessage = "未找到可打开地图的应用，可继续当前行程。"
                    } else try {
                        context.startActivity(view)
                    } catch (_: ActivityNotFoundException) {
                        mapMessage = "未找到可打开地图的应用，可继续当前行程。"
                    }
                }) { Text(mapTarget.actionLabel) }
                Text(if (mapTarget.precise) "将在地图中显示当前站点的已核实坐标。"
                    else "当前站点尚无已核实坐标，将按“杭州 + 站名”搜索地点。",
                    style = MaterialTheme.typography.bodySmall)
                mapMessage?.let { Text(it) }
                if (BuildConfig.DEBUG && !mapTarget.precise) {
                    val debugPlace = DebugArrivalTargets.placeFor(stop.placeId)
                    if (debugPlace != null) {
                        OutlinedButton(onClick = {
                            mapMessage = null
                            val uri = Uri.parse("geo:${debugPlace.latitude},${debugPlace.longitude}?q=${debugPlace.latitude},${debugPlace.longitude}(${Uri.encode(name)})")
                            val view = Intent(Intent.ACTION_VIEW, uri)
                            val handlers = runCatching {
                                context.packageManager.queryIntentActivities(view, PackageManager.MATCH_DEFAULT_ONLY)
                            }.getOrNull()
                            if (handlers.isNullOrEmpty()) {
                                mapMessage = "未找到可打开地图的应用，可继续当前行程。"
                            } else try {
                                context.startActivity(view)
                            } catch (_: ActivityNotFoundException) {
                                mapMessage = "未找到可打开地图的应用，可继续当前行程。"
                            }
                        }) { Text("Debug：在地图中查看测试坐标") }
                        Text("Debug 测试坐标，仅用于模拟器验收。",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("定位到站", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(enabled = !vm.busy && !vm.locating, onClick = {
                    requestAutomaticArrival = false
                    val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        .any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
                    if (granted) vm.measureArrival() else locationPermission.launch(arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))

                }) { Text(if (vm.locating) "正在获取位置…" else "获取当前位置与距离") }
                Button(enabled = vm.canConfirmGpsArrival, onClick = vm::confirmGpsArrival) {
                    Text("用当前位置到站")
                }
                vm.arrivalDistanceMeters?.let {
                    Text("当前距离：约 ${it.roundToInt()} 米")
                }
                vm.arrivalMessage?.let { Text(it) }
                if (vm.arrivalUsingDebugTarget) Text(
                    "Debug 测试坐标：${vm.arrivalPlace?.displayName ?: name}（半径 50 米，仅用于模拟器验收）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = {
                    requestAutomaticArrival = true
                    val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        .any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
                    if (granted) vm.gpsArrive() else locationPermission.launch(arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }) { Text(if (vm.locationEnabled) "重试连续定位与自动到站" else "启用连续定位与自动到站") }
                Text("GPS 到站需景区提供已核实的坐标和半径；演示到站无需定位。",
                    style = MaterialTheme.typography.bodySmall)
            } else if (first) {
                Text("拍摄现场照片或从设备选图")
                Button(enabled = !vm.cameraPending, onClick = {
                    vm.prepareCapture()?.let { uri ->
                        try { takePhoto.launch(uri) } catch (_: Exception) { vm.finishCapture(false) }
                    }
                }) { Text("现场拍照") }
                if (vm.cameraPending) OutlinedButton(onClick = vm::cancelPendingCapture) { Text("放弃未完成拍照") }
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
                val phraseId = vm.selectedPhraseId
                val selectedPhrase = vm.phraseOptions.firstOrNull { it.phraseId == phraseId }
                Text("选择这一站要听的短句")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    vm.phraseOptions.forEach { option ->
                        FilterChip(selected = option.phraseId == phraseId,
                            onClick = { vm.selectPhrase(option.phraseId) },
                            label = { Text(option.displayName) })
                    }
                }
                if (vm.phraseOptions.isEmpty()) Text("本趟绑定场景没有可选短句。")
                selectedPhrase?.let { phrase ->
                    Text("短句编号：${phrase.phraseId}；核验状态：${phrase.verificationStatus}",
                        style = MaterialTheme.typography.bodySmall)
                    phrase.mandarinMeaning?.let {
                        Text("候选含义：$it", style = MaterialTheme.typography.bodySmall)
                    }
                    phrase.dialectText?.let {
                        Text("候选写法：$it（${phrase.verificationStatus}）", style = MaterialTheme.typography.bodySmall)
                    }
                    phrase.sourceGap?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Text(DialectAudioCatalog.statusLabel(phrase.phraseId),
                        color = if (DialectAudioCatalog.hasAudio(phrase.phraseId))
                            MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                }
                Text("切换短句会立即作废上一条的播放确认。", style = MaterialTheme.typography.bodySmall)
                Button(onClick = vm::playDialectSample,
                    enabled = DialectAudioCatalog.hasAudio(phraseId) && !vm.busy && !vm.recordingActive &&
                        vm.playbackStatus != PlaybackStatus.PLAYING && vm.playbackStatus != PlaybackStatus.READY) {
                    Text(if (vm.playbackStatus == PlaybackStatus.PLAYING) "正在播放…" else
                        if (vm.playbackStatus == PlaybackStatus.FAILED) "重试本地试音" else "播放本地试音")
                }
                if (vm.playbackStatus == PlaybackStatus.FAILED)
                    Text("播放失败，请重试。", color = MaterialTheme.colorScheme.error)
                if (vm.playbackStatus == PlaybackStatus.READY) Text("当前短句已播毕，可以确认体验。")
                OutlinedButton(onClick = vm::armDebugPlaybackFailure,
                    enabled = DialectAudioCatalog.hasAudio(phraseId) &&
                        vm.playbackStatus != PlaybackStatus.PLAYING && vm.playbackStatus != PlaybackStatus.READY) {
                    Text(if (vm.debugFailureArmed) "下一次播放将模拟失败" else "开发测试：下次播放失败")
                }
                RecordingControls(vm, requestRecording)
                val canSubmit = phraseId != null && vm.playbackStatus == PlaybackStatus.READY && !vm.busy && !vm.recordingActive
                Button(enabled = canSubmit, onClick = { vm.submitDialect() }) {
                    Text(if (vm.recordingAsset == null) "确认方言体验（不录音）" else "确认方言体验（附录音）")
                }
                if (vm.recordingAsset != null) OutlinedButton(enabled = canSubmit,
                    onClick = { vm.submitDialect(includeRecording = false) }) { Text("不附录音完成") }

            }
        }
    }
    if (previewOpen && cardBitmap != null) {
        Dialog(
            onDismissRequest = { previewOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("本趟故事卡", style = MaterialTheme.typography.titleLarge)
                    Image(cardBitmap.asImageBitmap(), contentDescription = "故事卡大图",
                        modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
                    Button(enabled = !exporting, onClick = shareCard) { Text("分享故事卡") }
                    shareMessage?.let { Text(it) }
                    OutlinedButton(onClick = { previewOpen = false }) { Text("关闭预览") }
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

@Composable
private fun RouteOverview(plan: RoutePlan, places: List<Place>, location: com.everlogue.app.route.LocationFix?) {
    val byId=places.associateBy { it.placeId }
    fun name(id: String)=byId[id]?.displayName ?: if(id.startsWith("wgs84:")) "自选位置" else id
    Text("起点：${name(plan.startPoint)} → 终点：${name(plan.endPoint)}")
    plan.stops.forEachIndexed { i,stop -> Text("${i+1}. ${name(stop.placeId)} · ${if(i==0) "拍照" else "方言体验"}") }
    Text("步行约 ${plan.walkingDurationMinutes} 分钟 · 预计总时长 ${plan.estimatedTotalMinutes} 分钟")
    Text("时长为离线估算；坐标未齐时使用开发参考值，实际以步行道路为准。",style=MaterialTheme.typography.bodySmall)
    Text(location?.let { "当前位置：%.5f, %.5f（精度约 %.0f 米）".format(it.point.latitude,it.point.longitude,it.accuracyMeters) }
        ?: "当前位置：暂无可靠定位")
    com.everlogue.app.route.RouteMap(plan,places,location)
}

@Composable
private fun EndpointEditor(label: String, places: List<Place>, apply: (String)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    var lat by remember { mutableStateOf("") }
    var lon by remember { mutableStateOf("") }
    OutlinedButton(onClick={expanded=!expanded}) { Text(label) }
    if(expanded) {
        places.forEach { place -> TextButton(onClick={apply(place.placeId)}) { Text(place.displayName) } }
        OutlinedTextField(value=lat,onValueChange={lat=it},label={Text("自选位置纬度")})
        OutlinedTextField(value=lon,onValueChange={lon=it},label={Text("自选位置经度")})
        Text("自选坐标使用 WGS84；两处必做任务仍按原顺序保留。",style=MaterialTheme.typography.bodySmall)
        TextButton(onClick={apply("wgs84:$lat,$lon")}) { Text("使用自选位置") }
    }
}

@Composable
private fun RecordingControls(vm: TripViewModel, requestRecording: () -> Unit, completed: Boolean = false) {
    Text("自愿录音 · 不录音也能完成；PNG 不嵌入录音。")
    if (!completed) {
        if (vm.recordingActive) {
            Text("正在录音，最长 60 秒；离开页面会取消本次未完成录音。")
            Button(onClick = vm::stopRecording) { Text("停止并保存录音") }
            OutlinedButton(onClick = vm::cancelRecording) { Text("取消本次录音") }
        } else {
            OutlinedButton(onClick = requestRecording) { Text(if (vm.recordingAsset == null) "自愿录音" else "重新录制") }
            if (BuildConfig.DEBUG) TextButton(onClick = vm::armRecordingFailure) {
                Text(if (vm.recordingFailureArmed) "下次录音将模拟失败" else "开发测试：下次录音失败")
            }
        }
    }
    vm.recordingAsset?.let { asset ->
        Text("本条录音：${asset.assetId.take(8)}")
        OutlinedButton(enabled = !vm.recordingActive, onClick = vm::previewRecording) {
            Text(if (vm.recordingPlaying) "停止试听" else "试听录音")
        }
        OutlinedButton(enabled = !vm.recordingActive, onClick = vm::deleteRecording) { Text("删除本条录音") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = asset.allowStoryCardUse, onCheckedChange = vm::setRecordingConsent)
            Text("同意本条录音用于成果资料（PNG 不嵌入）")
        }
    }
}
