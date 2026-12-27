package com.everlogue.app.a3

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.everlogue.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal fun JSONObject.rows(key: String): List<JSONObject> {
    val data = optJSONArray(key) ?: JSONArray()
    return (0 until data.length()).mapNotNull { data.optJSONObject(it) }
}
internal fun JSONObject.strings(key: String): List<String> {
    val data = optJSONArray(key) ?: JSONArray()
    return (0 until data.length()).map { data.optString(it) }
}
internal fun JSONObject.words(key: String) = if (isNull(key)) "" else optString(key)

private val Paper = Color(0xFFF6F1E5)
private val Ink = Color(0xFF222E2B)
private val Green = Color(0xFF315D4C)
private val Seal = Color(0xFF9D4739)

@Composable
fun A3Screen(vm: A3ViewModel, legacy: () -> Unit) {
    val model = vm.snapshot
    var tab by rememberSaveable { mutableStateOf("故事") }

    LaunchedEffect(Unit) { if (vm.catalog == null) vm.loadCatalog() }
    MaterialTheme(colorScheme = lightColorScheme(primary = Green, secondary = Seal, surface = Paper,
        background = Paper, onSurface = Ink, onBackground = Ink)) {
        Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("入景 · 西湖", style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(vertical = 12.dp))
                if (model != null || vm.t1 != null) TextButton(onClick = vm::home, enabled = !vm.busy) { Text("重新选景") }
            }
            if (vm.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(if (vm.generating) "正在创作并核对剧情，请稍候" else "正在处理，请稍候", Modifier.padding(horizontal = 16.dp))
            }
            if (vm.error.isNotBlank()) {
                Text(vm.error, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vm.canRetry) TextButton(onClick = vm::retry, enabled = !vm.busy) { Text("重试本次操作") }
                    if (model != null) TextButton(onClick = vm::restore, enabled = !vm.busy) { Text("恢复最新进度") }
                }
            }
            key(vm.t1, model?.optString("token"), tab, model?.isNull("prologue"), model?.isNull("opening"), model?.isNull("recap")) {
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val result = vm.t1
                    if (result != null) {
                        val test = result.getString("source") == "NARRATIVE_TEST"
                        Head(when (result.getString("source")) {
                            "T1" -> "T1 联合规划 · 只读预览"
                            "NARRATIVE_TEST" -> "西湖叙事测试 · 未经 T1 求解"
                            else -> "合成规划测试"
                        })
                        val names = vm.catalog?.rows("places").orEmpty().associate { it.words("id") to it.words("name") }
                        result.strings("placeIdsInOrder").forEachIndexed { i, id ->
                            Text("第${i + 1}站 · ${names[id] ?: id}")
                        }
                        if (!test) Text("含终点接驳共 ${result.getInt("totalMinutes")} 分钟")
                        Text("方案尚未写入旅程。可返回首页调整条件。")
                        val copy = vm.story
                        if (result.optBoolean("practice")) {
                            vm.exercise?.let { ExercisePane(vm, it) }
                        } else if (copy == null) {
                            Button(vm::generate, enabled = !vm.busy) { Text("用 AI 生成开场") }
                        } else {
                            if (test && vm.exercise != null) ExercisePane(vm, vm.exercise!!)
                            else {
                            Head(copy.getString("title"))
                            Text(copy.optString("attribution", "故事演绎，场景以现场为准"))
                            Text("你的身份 · " + copy.getString("identity"))
                            Text(copy.getString("motive"))
                            Text("旅程目标 · " + copy.getString("goal"))
                            Text(copy.getString("introduction"))
                            Head("开场")
                            Text(copy.getString("opening"))
                            Text(copy.getString("speaker") + " · " + copy.getString("line"))
                            copy.strings("guides").forEach { Text(it) }
                            if (test) Button({ vm.interact() }, enabled = !vm.busy) { Text("进入互动测试") }
                            }
                        }
                        Button(vm::home,enabled=!vm.busy) { Text("返回选景") }
                    } else if (model == null) SetupPane(vm, legacy)
                    else {
                        Text("开发路线 · 时长为体验估算", color = Green, style = MaterialTheme.typography.labelLarge)
                        Head(model.words("title"))
                        val recap = model.optJSONObject("recap")
                        val pending = model.optJSONObject("pending")
                        when {
                            recap != null -> {
                                RecapPane(recap)
                                var archived by remember { mutableStateOf(false) }
                                Button({vm.shelf.demo(model,vm.catalog); archived=true},enabled=!archived) {
                                    Text(if(archived) "已存入行迹" else "保存本次演示故事卡至行迹")
                                }
                            }
                            model.isNull("prologue") -> PreviewPane(vm, model)
                            pending != null -> {
                                Head("确认行程调整")
                                Text(pending.words("reason"))
                                RouteRows(pending)
                                Button({ vm.command("apply") }, enabled = !vm.busy) { Text("确认调整") }
                                OutlinedButton({ vm.command("cancel_adjust") }, enabled = !vm.busy) { Text("保留原行程") }
                            }
                            model.isNull("opening") -> {
                                if (model.strings("visited").isEmpty()) {
                                    Head("序章")
                                    Text(model.words("prologue"), style = MaterialTheme.typography.bodyLarge)
                                }
                                RouteRows(model)
                                if (model.optBoolean("hasNext")) Button({ vm.command("arrive") }, enabled = !vm.busy) {
                                    Text(if (model.strings("visited").isEmpty()) "模拟到达第一站" else "模拟到达下一站")
                                }
                                OutlinedButton({ vm.command("finish") }, enabled = !vm.busy) { Text("生成旅程回顾") }
                            }
                            else -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("故事", "任务", "行程").forEach { name ->
                                        FilterChip(selected = tab == name, onClick = { tab = name }, label = { Text(name) })
                                    }
                                }
                                when (tab) {
                                    "任务" -> TaskPane(vm, model)
                                    "行程" -> RoutePane(vm, model)
                                    else -> StoryPane(vm, model, onTask = { tab = "任务" })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Head(text: String) = Text(text, style = MaterialTheme.typography.titleLarge, color = Ink)

@Composable
private fun SetupPane(vm: A3ViewModel, legacy: () -> Unit) {
    Image(painterResource(R.drawable.home_west_lake), null, Modifier.fillMaxWidth().height(126.dp),
        contentScale = ContentScale.Crop)
    Image(painterResource(R.drawable.home_title), "入景", Modifier.width(170.dp).height(56.dp),
        contentScale = ContentScale.Fit)
    Text("从一处湖景出发，走进你的故事。")
    var archive by rememberSaveable { mutableStateOf(false) }
    if (vm.saves.isNotEmpty()) {
        OutlinedButton(vm::restore, enabled = !vm.busy) { Text("继续上次旅程") }
        TextButton({ archive = !archive }, enabled = !vm.busy) {
            Text(if (archive) "收起旅程存档" else "打开其他旅程存档")
        }
        if (archive) vm.saves.forEach { entry ->
            OutlinedButton({ vm.restoreSaved(entry.token) }, enabled = !vm.busy) { Text(entry.title) }
        }
        Text("下方可换主题或身份开新旅程，已确认的旅程仍保存在存档列表。")
    }
    val catalog = vm.catalog
    if (catalog != null) {
        var theme by rememberSaveable { mutableStateOf("") }
        var role by rememberSaveable { mutableStateOf("") }
        var place by rememberSaveable { mutableStateOf("") }
        var duration by rememberSaveable { mutableStateOf("30") }
        var custom by rememberSaveable { mutableStateOf(false) }
        var locationNote by rememberSaveable { mutableStateOf("") }
        val context = LocalContext.current
        fun locate() {
            val m = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val found = runCatching { m.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: m.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
            locationNote = if (found != null) "已读取本机位置。正式景点坐标尚未接入，请选择模拟起点。"
            else "当前位置暂不可用，请选择模拟起点。"
        }
        val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) locate() else locationNote = "已拒绝定位，可以继续使用模拟起点。"
        }
        val joint = catalog.optBoolean("t1Available")
        if (joint && vm.hasPrevious) {
            OutlinedButton(vm::reopen, enabled = !vm.busy) { Text("查看上次预览（不重新生成）") }
        }
        var formal by rememberSaveable(joint) { mutableStateOf(joint) }
        if (joint) {
            Row {
                Pick("正式 T1 预览", formal, !vm.busy) { vm.home(); formal = true; place = "" }
                if (com.everlogue.app.BuildConfig.DEBUG) Pick("A3.5 开发演示", !formal, !vm.busy) { vm.home(); formal = false; place = "" }
            }
        } else Text("A3.5 开发演示")
        Head("选择主题")
        catalog.rows("themes").forEach { row ->
            val id = row.words("themeId")
            Pick(row.words("displayName"), id == theme, !vm.busy) { theme = id; role = ""; place = "" }
        }
        val validRoles = catalog.rows("themes").firstOrNull { it.words("themeId") == theme }
            ?.strings("playableCharacterIds").orEmpty()
        if (validRoles.isNotEmpty()) {
            Head("选择身份")
            catalog.rows("roles").filter { it.words("id") in validRoles }.forEach { row ->
                Pick(row.words("name"), row.words("id") == role, !vm.busy) { role = row.words("id"); place = "" }
            }
        }
        if (role.isNotEmpty()) {
            if (com.everlogue.app.BuildConfig.DEBUG && formal && catalog.optBoolean("outlineAvailable") && theme == "romance" && role in listOf("scholar", "painter", "messenger")) {
                OutlinedButton({ vm.storyTest(role) }, enabled = !vm.busy) {
                    Text("独立体验断桥故事（测试，未经 T1）")
                }
            }
            if (com.everlogue.app.BuildConfig.DEBUG && joint && formal) {
                key(theme,role) { PracticeMenu(vm,theme,role) }
            }
            Head("游玩时长")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("30", "60", "90", "120").forEach { n ->
                    Pick(n, !custom && n == duration, !vm.busy) { duration = n; custom = false }
                }
            }
            Pick("自定义分钟", custom, !vm.busy) { custom = true }
            if (custom) OutlinedTextField(duration, { duration = it.filter(Char::isDigit).take(3) },
                label = { Text("12–240 分钟") }, enabled = !vm.busy)
            Head("确认出发位置")
            TextButton({
                if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) locate()
                else location.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }, enabled = !vm.busy) { Text("读取当前位置") }
            if (locationNote.isNotBlank()) Text(locationNote)
            val available = catalog.optJSONObject("availability")?.optJSONObject(theme)?.strings(role).orEmpty()
            var open by remember { mutableStateOf(false) }
            Box {
                OutlinedButton({ open = true }, enabled = !vm.busy) {
                    Text(catalog.rows("places").find { it.words("id") == place }?.words("name") ?: "选择模拟起点")
                }
                DropdownMenu(open, { open = false }) {
                    catalog.rows("places").filter { formal || it.words("id") in available }.forEach { row ->
                        DropdownMenuItem(text = { Text(row.words("name")) }, onClick = {
                            place = row.words("id"); open = false
                        })
                    }
                }
            }
            val minutes = duration.toIntOrNull()
            if (formal) {
                var end by rememberSaveable { mutableStateOf("") }
                var expanded by remember { mutableStateOf(false) }
                var time by rememberSaveable { mutableStateOf("") }
                var tags by rememberSaveable { mutableStateOf("") }
                Box {
                    OutlinedButton({ expanded = true }, enabled = !vm.busy) {
                        Text("终点 · " + (catalog.rows("places").find { it.words("id") == end }?.words("name") ?: "请选择"))
                    }
                    DropdownMenu(expanded, { expanded = false }) {
                        catalog.rows("places").forEach { row ->
                            DropdownMenuItem(text = { Text(row.words("name")) }, onClick = {
                                end = row.words("id"); expanded = false
                            })
                        }
                    }
                }
                OutlinedTextField(time, { time = it }, label = { Text("杭州出发时间，留空即现在") },
                    placeholder = { Text("2026-12-23 09:00") }, enabled = !vm.busy)
                OutlinedTextField(tags, { tags = it }, label = { Text("偏好标签（选填，逗号分隔）") }, enabled = !vm.busy)
                val departure = runCatching { departureTime(time) }.getOrNull()
                if (departure == null) Text("请输入有效时间，例如 2026-12-23 09:00")
                Button({ vm.plan(t1Body(theme, role, place, end, duration.toInt(), departureTime(time), tags)) },
                    enabled = !vm.busy && place.isNotBlank() && end.isNotBlank() &&
                        minutes != null && minutes in 12..240 && departure != null) { Text("预览联合路线") }
            } else Button({ if (minutes != null) vm.preview(theme, role, minutes, place) },
                enabled = !vm.busy && place.isNotBlank() && minutes != null && minutes in 12..240) {
                Text("生成我的故事")
            }
        }
    }
    if (com.everlogue.app.BuildConfig.DEBUG) TextButton(legacy, enabled = !vm.busy) { Text("旧版离线演示") }
}

@Composable private fun Pick(title: String, selected: Boolean, enabled: Boolean, action: () -> Unit) =
    FilterChip(selected, action, { Text(title) }, enabled = enabled)

@Composable private fun RouteRows(model: JSONObject) {
    model.rows("route").forEachIndexed { i, place ->
        val name = place.words("place")
        val minutes = place.optInt("minutes")
        val style = place.words("style").ifBlank { place.words("task") }
        Text(("" + (i + 1) + "  " + name + "    约 " + minutes + " 分钟") +
            "\n" + place.words("npc") + " · " + style)
    }
}

@Composable private fun PreviewPane(vm: A3ViewModel, model: JSONObject) {
    Text(model.words("teaser"), style = MaterialTheme.typography.bodyLarge)
    Text(model.words("mood"), color = Green)
    RouteRows(model)
    Button({ vm.command("confirm") }, enabled = !vm.busy) { Text("确认出发") }
    val setup = model.optJSONObject("setup")
    if (setup != null) OutlinedButton({
        vm.preview(setup.words("theme"), setup.words("role"), setup.optInt("minutes"), setup.words("start"))
    }, enabled = !vm.busy) { Text("重新生成预告") }
}

@Composable private fun BeatText(beat: JSONObject) {
    Text(beat.words("narration"), style = MaterialTheme.typography.bodyLarge)
    if (beat.words("dialogue").isNotBlank()) {
        Text(beat.words("speaker"), color = Seal, style = MaterialTheme.typography.titleMedium)
        Text(beat.words("dialogue"), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable private fun StoryPane(vm: A3ViewModel, model: JSONObject, onTask: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val turns = model.rows("turns")
    model.optJSONObject("progress")?.let { Head(it.words("place")) }
    OutlinedButton(onTask, enabled = !vm.busy) { Text("查看本站互动委托") }
    OutlinedTextField(input, { input = it.take(1200) }, Modifier.fillMaxWidth(),
        label = { Text("和人物说说你的想法") }, enabled = !vm.busy, maxLines = 4)
    Button({ vm.command("chat", input, done = { input = "" }) }, enabled = !vm.busy && input.isNotBlank()) { Text("发送") }
    val latest = turns.lastOrNull()?.optJSONObject("reply") ?: model.optJSONObject("opening")
    latest?.strings("suggestions")?.forEach { item ->
        OutlinedButton({ vm.command("chat", item) }, enabled = !vm.busy) { Text(item) }
    }
    if (turns.isNotEmpty()) {
        Head("最新回应")
        turns.takeLast(4).asReversed().forEach { turn ->
            HorizontalDivider()
            Text("你 · " + turn.words("utterance"), color = Green)
            turn.optJSONObject("reply")?.let { BeatText(it) }
        }
        TextButton(onTask, enabled = !vm.busy) { Text("查看任务与反馈") }
    }
    model.optJSONObject("opening")?.let {
        HorizontalDivider()
        Head("到站剧情")
        BeatText(it)
    }
}

@Composable private fun RoutePane(vm: A3ViewModel, model: JSONObject) {
    RouteRows(model)
    model.optJSONObject("progress")?.let { progress ->
        Text("本站已交流 " + progress.optInt("exchanges") + " 次")
        progress.optJSONObject("next")?.let { Text("下一站 · " + it.words("place") + "\n" + it.words("goal")) }
    }
    var time by rememberSaveable { mutableStateOf("30") }
    OutlinedTextField(time, { time = it.filter(Char::isDigit).take(3) }, label = { Text("剩余分钟") },
        enabled = !vm.busy)
    Button({ vm.command("adjust", "我只剩" + time + "分钟了") }, enabled = !vm.busy && time.isNotBlank()) {
        Text("预览缩时")
    }
    OutlinedButton({ vm.command("adjust", "我不想去下一站") }, enabled = !vm.busy) { Text("预览跳过下一站") }
    OutlinedButton({ vm.command("adjust", "我不想拍照") }, enabled = !vm.busy) { Text("改为文字互动") }
    var finish by rememberSaveable { mutableStateOf(false) }
    OutlinedButton({ finish = true }, enabled = !vm.busy) { Text("提前结束并生成回顾") }
    if (finish) AlertDialog(onDismissRequest = { finish = false }, title = { Text("结束这趟旅程？") },
        confirmButton = { TextButton({ finish = false; vm.command("finish") }) { Text("生成回顾") } },
        dismissButton = { TextButton({ finish = false }) { Text("继续游玩") } })
}

@Composable private fun RecapPane(recap: JSONObject) {
    Head("旅程回顾")
    Text(recap.words("story"), style = MaterialTheme.typography.bodyLarge)
    recap.strings("record").forEach { Text(it) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("故事卡", color = Seal)
            Head(recap.words("cardTitle"))
            Text(recap.words("cardText"))
        }
    }
}
