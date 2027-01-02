package com.everlogue.app.a3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.everlogue.app.R
import org.json.JSONObject

@Composable
internal fun StoryStage(vm: A3ViewModel, current: JSONObject, card: JSONObject, exit: () -> Unit) {
    val binding = card.getJSONObject("binding")
    val id = binding.words("taskInstanceId")
    val stateKey = binding.words("tripId") + id
    val chapter = card.optJSONObject("chapter")
    val opening = chapter?.optString("opening").orEmpty()
    val line = chapter?.optString("line").orEmpty()
    val guide = chapter?.optString("guide").orEmpty()
    val npc = card.words("npc")
    val (introBeats, openingDialogue) = remember(id, opening) { splitStory(opening) }
    val npcBeats = remember(id, line, npc) { parsePlain(line, "对话", npc) }
    val guideBeats = remember(id, guide) { parsePlain(guide, "线索", "线索") }
    val beats = remember(id, openingDialogue, npcBeats, guideBeats) { openingDialogue + npcBeats + guideBeats }
    val introPages = remember(introBeats) {
        val perPage = maxOf(8, (introBeats.size + 2) / 3)
        introBeats.chunked(perPage)
    }
    var index by rememberSaveable(stateKey) { mutableIntStateOf(0) }
    var chapterStage by rememberSaveable(stateKey) { mutableStateOf(if (index > 0) "play" else "title") }
    var introPage by rememberSaveable(stateKey) { mutableIntStateOf(0) }
    var introShown by rememberSaveable(stateKey) { mutableIntStateOf(1) }
    val safe = index.coerceIn(0, beats.size)
    val done = safe >= beats.size
    val chapterNo = current.optInt("cursor") + 1
    val chapterCount = current.strings("tasks").size.coerceAtLeast(1)
    val enterChapter = {
        introPage = 0
        introShown = 1
        chapterStage = if (introPages.isEmpty()) "play" else "intro"
    }
    val advanceIntro = {
        val page = introPages.getOrNull(introPage)
        if (page != null && introShown < page.size) introShown++
        else if (introPage < introPages.lastIndex) {
            introPage++
            introShown = 1
        } else chapterStage = "play"
    }
    var review by rememberSaveable(stateKey) { mutableStateOf(false) }
    var routeOpen by rememberSaveable(stateKey) { mutableStateOf(false) }
    var chatting by rememberSaveable(stateKey) { mutableStateOf(false) }
    var question by rememberSaveable(stateKey) { mutableStateOf("") }
    var lastQuestion by rememberSaveable(stateKey) { mutableStateOf("") }
    var toolsOpen by rememberSaveable(stateKey) { mutableStateOf(false) }
    var errorClosed by remember(vm.error) { mutableStateOf(false) }
    val sendChat = {
        val text = question.trim()
        if (text.isNotEmpty() && !vm.busy) {
            chatting = true
            lastQuestion = text
            vm.operate("chat", text = text)
            question = ""
        }
    }
    val reduced = rememberReducedMotion()
    val contentAlpha = remember { Animatable(1f) }
    LaunchedEffect(index) {
        if (reduced) contentAlpha.snapTo(1f)
        else {
            contentAlpha.snapTo(0f)
            contentAlpha.animateTo(1f, tween(260, easing = EverlogueMotion.ink))
        }
    }
    val open = OpenTool.current
    val route = current.strings("route")
    val station = card.words("station")
    val stationNo = route.indexOf(station).takeIf { it >= 0 }?.plus(1) ?: 1
    val routeCount = route.size.coerceAtLeast(1)
    val theme = vm.bookmark("title").substringBefore(" · ").ifBlank { "入景" }
    val seal = when (stationNo) {
        1 -> "壹"; 2 -> "贰"; 3 -> "叁"; 4 -> "肆"; 5 -> "伍"; else -> stationNo.toString()
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(LakePaper)) {
        Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val sheetMax = maxHeight * .68f
        if (chatting && chapterStage != "play") {
            ChatPage(vm, current, card, lastQuestion) { chatting = false }
        } else if (chapterStage == "title") {
            ChapterTitleCard(theme, chapter?.optString("title")?.takeIf { it.length in 2..6 } ?: station, seal, chapterNo, chapterCount,onBack={exit()},onRoute={routeOpen=true}) { enterChapter() }
        } else if (chapterStage == "intro") {
            ChapterIntroReader(theme, chapterNo, chapterCount, introPages, introPage, introShown,onBack={exit()},onRoute={routeOpen=true}) { advanceIntro() }
        } else {
        Box(Modifier.fillMaxSize()) {
            LakeImage(R.drawable.cover_west_lake, Modifier.fillMaxSize(), Alignment.TopCenter)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to LakePaper.copy(.55f), .12f to LakePaper.copy(.15f), .25f to Color.Transparent,
                .56f to Color.Transparent, .72f to LakePaper, 1f to LakePaper
            )))
            Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                PressIconButton({ exit() }) { Mark(3, Jade) }
                Spacer(Modifier.width(6.dp))
                Text(theme, fontFamily = FontFamily.Serif, fontSize = 20.sp, color = LakeInk)
                Spacer(Modifier.weight(1f))
                TextButton({ routeOpen = true }) { Text("查看路线", color = Jade, fontSize = 14.sp) }
            }
            Column(Modifier.align(Alignment.TopStart).padding(start = 26.dp, top = 62.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(station, fontFamily = FontFamily.Serif, fontSize = 34.sp, lineHeight = 38.sp,
                        fontWeight = FontWeight.Bold, color = LakeInk)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(26.dp).background(LakeSeal, RoundedCornerShape(5.dp)),
                        contentAlignment = Alignment.Center) { Text(seal, color = LakePaper, fontSize = 14.sp) }
                }
                Spacer(Modifier.height(6.dp))
                Text("第 $stationNo 站 / 共 $routeCount 站", fontSize = 14.sp,
                    color = LakeInk.copy(.72f), letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    route.forEachIndexed { idx, _ ->
                        Box(Modifier.size(if (idx == stationNo - 1) 9.dp else 7.dp)
                            .background(if (idx < stationNo) LakeSeal else LakeInk.copy(.25f), CircleShape))
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = sheetMax)
                .background(Brush.verticalGradient(listOf(LakePaper.copy(.94f), LakePaper)))
                .padding(horizontal = 22.dp).padding(top = 16.dp, bottom = 12.dp)
                .clickable(enabled = !done && !chatting, indication = null,
                    interactionSource = remember { MutableInteractionSource() }) {
                    if (index < beats.size) index++
                }) {
                Column(Modifier.graphicsLayer { alpha = contentAlpha.value }.verticalScroll(rememberScrollState())) {
                    if (chatting) {
                        ChatSheet(vm, current, card, lastQuestion) { chatting = false }
                    } else if (done) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("现场互动", fontFamily = FontFamily.Serif, fontSize = 18.sp, color = LakeInk)
                            Spacer(Modifier.weight(1f))
                            if (beats.isNotEmpty()) TextButton({ review = true }) { Text("回看", color = Stone, fontSize = 13.sp) }
                        }
                        if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        ExercisePane(vm, card, true)
                        TextButton({ toolsOpen = !toolsOpen }) {
                            Text(if (toolsOpen) "收起资料与行囊" else "资料与行囊", color = Jade, fontSize = 14.sp)
                        }
                        if (toolsOpen) ToolsInline(current, open)
                    } else {
                        val beat = beats.getOrNull(safe)
                        val previous = beats.getOrNull(safe - 1)
                        if (beat != null) {
                            if (previous != null) PreviousBeat(previous)
                            Spacer(Modifier.height(6.dp))
                            BeatSpeaker(beat, safe > 0) { review = true }
                            Spacer(Modifier.height(8.dp))
                            BeatText(beat)
                            Spacer(Modifier.height(16.dp))
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("轻触继续", fontFamily = FontFamily.Serif, fontSize = 15.sp,
                                    color = Jade, letterSpacing = 2.sp)
                                Text("︾", fontSize = 18.sp, color = Jade)
                            }
                        }
                    }
                }
            }
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        }
        }
        }
        ChatBar(vm, question, { question = it.take(300) }, sendChat)
        }
        if (vm.error.isNotBlank() && !vm.busy && !errorClosed) StageError(vm) { errorClosed = true }
        if (review) ReviewDialog(beats, safe, done) { review = false }
        if (routeOpen) RouteDialog(vm, current, card) { routeOpen = false }
    }
}

@Composable
private fun PreviousBeat(beat: StoryBeat) {
    Text(beat.speaker + "   " + beat.text, fontFamily = FontFamily.Serif, fontSize = 13.sp,
        lineHeight = 20.sp, color = Stone, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun BeatSpeaker(beat: StoryBeat, canReview: Boolean, onReview: () -> Unit) {
    val dialogue = beat.kind == "引路人" || beat.kind == "对话"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (dialogue) {
            Text("❖", color = LakeSeal, fontSize = 15.sp)
            Spacer(Modifier.width(7.dp))
            Text(beat.speaker, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                fontSize = 21.sp, color = LakeInk)
        } else {
            Text(beat.speaker, fontFamily = FontFamily.Serif, fontSize = 14.sp, color = Stone, letterSpacing = 1.sp)
        }
        Spacer(Modifier.weight(1f))
        if (canReview) TextButton({ onReview() }) { Text("回看", color = Stone, fontSize = 13.sp) }
    }
}

@Composable
private fun BeatText(beat: StoryBeat) {
    val dialogue = beat.kind == "引路人" || beat.kind == "对话"
    Text(beat.text, fontFamily = FontFamily.Serif,
        fontSize = when {
            dialogue -> 22.sp
            beat.kind == "心理" -> 20.sp
            else -> 18.sp
        },
        lineHeight = when {
            dialogue -> 35.sp
            beat.kind == "心理" -> 32.sp
            else -> 31.sp
        },
        color = if (beat.kind == "线索") Stone else LakeInk,
        fontStyle = if (beat.kind == "心理" || beat.kind == "线索") FontStyle.Italic else FontStyle.Normal,
        fontWeight = if (dialogue) FontWeight.Medium else FontWeight.Normal)
}

@Composable
private fun StageTopBar(theme: String, onBack: () -> Unit, onRoute: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        PressIconButton({ onBack() }) { Mark(3, Jade) }
        Spacer(Modifier.width(6.dp))
        Text(theme, fontFamily = FontFamily.Serif, fontSize = 20.sp, color = LakeInk)
        Spacer(Modifier.weight(1f))
        TextButton({ onRoute() }) { Text("查看路线", color = Jade, fontSize = 14.sp) }
    }
}

@Composable
private fun ChapterTitleCard(theme: String, station: String, seal: String, chapterNo: Int, chapterCount: Int,
                             onBack: () -> Unit, onRoute: () -> Unit, onEnter: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        LakeImage(R.drawable.cover_west_lake, Modifier.fillMaxSize(), Alignment.TopCenter)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to LakePaper.copy(.55f), .18f to LakePaper.copy(.15f), .45f to Color.Transparent,
            .72f to LakePaper.copy(.72f), 1f to LakePaper
        )))
        Box(Modifier.fillMaxSize().clickable(indication = null,
            interactionSource = remember { MutableInteractionSource() }) { onEnter() }) {
            Column(Modifier.fillMaxSize().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("第 $chapterNo 章 / 共 $chapterCount 章", color = LakeSeal, fontSize = 14.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(station, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                        fontSize = 40.sp, lineHeight = 46.sp, color = LakeInk)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(30.dp).background(LakeSeal, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center) { Text(seal, color = LakePaper, fontSize = 16.sp) }
                }
                Spacer(Modifier.height(24.dp))
                Text("轻触进入", fontFamily = FontFamily.Serif, fontSize = 16.sp, color = Jade, letterSpacing = 2.sp)
                Text("︾", color = Jade, fontSize = 20.sp)
            }
        }
        StageTopBar(theme, onBack, onRoute, Modifier.align(Alignment.TopStart))
    }
}

@Composable
private fun ChapterIntroReader(theme: String, chapterNo: Int, chapterCount: Int,
                               pages: List<List<StoryBeat>>, page: Int, shown: Int,
                               onBack: () -> Unit, onRoute: () -> Unit, onAdvance: () -> Unit) {
    val current = pages.getOrNull(page)
    val total = pages.size.coerceAtLeast(1)
    val hint = when {
        current == null -> "进入本章"
        shown < current.size -> "轻触，让旧事浮现"
        page < pages.lastIndex -> "轻触翻页"
        else -> "进入本章"
    }
    Column(Modifier.fillMaxSize().background(LakePaper)) {
        StageTopBar(theme, onBack, onRoute)
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("第 $chapterNo 章 / 共 $chapterCount 章 · 前情", fontFamily = FontFamily.Serif, fontSize = 15.sp, color = Stone)
            Spacer(Modifier.weight(1f))
            Text("${(page + 1).coerceAtMost(total)} / $total", fontSize = 13.sp, color = Stone)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clickable(indication = null,
            interactionSource = remember { MutableInteractionSource() }) { onAdvance() }) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                current?.forEachIndexed { i, beat ->
                    if (i < shown) IntroLine(beat, i == shown - 1)
                }
            }
        }
        TextButton({ onAdvance() }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(hint, fontFamily = FontFamily.Serif, fontSize = 15.sp, color = Jade, letterSpacing = 2.sp)
                Text("︾", color = Jade, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun IntroLine(beat: StoryBeat, animate: Boolean) {
    val alpha = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(beat.text, animate) {
        if (animate) {
            alpha.snapTo(0f)
            alpha.animateTo(1f, tween(320, easing = EverlogueMotion.ink))
        } else alpha.snapTo(1f)
    }
    Text(beat.text, Modifier.graphicsLayer {
        this.alpha = alpha.value
        translationY = (1f - alpha.value) * 6.dp.toPx()
    }, fontFamily = FontFamily.Serif, fontSize = 18.sp, lineHeight = 31.sp, color = LakeInk,
        fontStyle = if (beat.kind == "心理") FontStyle.Italic else FontStyle.Normal)
}

@Composable
private fun ChatPage(vm: A3ViewModel, current: JSONObject, card: JSONObject, lastQuestion: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(LakePaper).verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp, vertical = 12.dp)) {
        ChatSheet(vm, current, card, lastQuestion, onBack)
    }
}

@Composable
private fun StageError(vm: A3ViewModel, onClose: () -> Unit) {
    val message = if ("DATA_NOT_READY" in vm.error) "正式景区资料尚未发布，请选择实时体验。" else vm.error
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("需要处理") },
        text = { Text(message) },
        confirmButton = {
            Row {
                if (vm.canRetry) TextButton({ vm.retry() }) { Text("重试") }
                if (vm.tourId.isNotEmpty()) TextButton({ vm.operate("resume") }) { Text("重新读取进度") }
                TextButton({ onClose() }) { Text("关闭") }
            }
        },
        dismissButton = {
            if (vm.tourId.isNotEmpty()) TextButton({ vm.leaveTour() }) { Text("放弃本次体验") }
        }
    )
}

@Composable
private fun ReviewDialog(beats: List<StoryBeat>, safe: Int, done: Boolean, onClose: () -> Unit) {
    val shown = beats.take(if (done) beats.size else (safe + 1).coerceAtMost(beats.size))
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("回看") },
        text = {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                shown.forEach { beat ->
                    Text(beat.speaker, fontFamily = FontFamily.Serif, fontSize = 13.sp, color = Stone)
                    Text(beat.text, fontFamily = FontFamily.Serif, fontSize = 16.sp, lineHeight = 27.sp, color = LakeInk)
                }
            }
        },
        confirmButton = { TextButton({ onClose() }) { Text("关闭") } }
    )
}

@Composable
private fun RouteDialog(vm: A3ViewModel, current: JSONObject, card: JSONObject, onClose: () -> Unit) {
    var ending by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("路线") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                RouteList(current.strings("route"), card.words("station"))
                Caption("下一站 · " + current.words("next").ifBlank { "本次终站" })
                if (current.optBoolean("canAdjust")) {
                    Primary("跳过下一站，剩余30分钟", !vm.busy) { vm.operate("adjust"); onClose() }
                } else Caption("这条体验路线目前没有可用的调整方案。")
                TextButton({ ending = true }, enabled = !vm.busy) { Text("提前结束") }
            }
        },
        confirmButton = { TextButton({ onClose() }) { Text("关闭") } }
    )
    if (ending) AlertDialog(
        onDismissRequest = { ending = false },
        title = { Text("提前结束旅程？") },
        text = { Text("只回顾已有经历，未完成的任务不会计入。") },
        confirmButton = {
            TextButton({ ending = false; vm.operate("finish"); onClose() }) { Text("结束并回顾") }
        },
        dismissButton = { TextButton({ ending = false }) { Text("继续游玩") } }
    )
}

@Composable
private fun ChatBar(vm: A3ViewModel, value: String, onValueChange: (String) -> Unit, onSend: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(LakePaper).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value, onValueChange, modifier = Modifier.weight(1f), singleLine = true,
            enabled = !vm.busy, shape = RoundedCornerShape(28.dp),
            placeholder = { Text("我想自己说…") })
        Spacer(Modifier.width(6.dp))
        TextButton({ onSend() }, enabled = !vm.busy && value.isNotBlank()) { Text("发送", color = Jade) }
    }
}

@Composable
private fun ChatSheet(vm: A3ViewModel, current: JSONObject, card: JSONObject, lastQuestion: String, onBack: () -> Unit) {
    val npc = card.words("npc")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("与$npc 对话", fontFamily = FontFamily.Serif, fontSize = 18.sp, color = LakeInk)
        Spacer(Modifier.weight(1f))
        TextButton({ onBack() }) { Text("返回当前", color = Stone, fontSize = 13.sp) }
    }
    if (lastQuestion.isNotBlank()) {
        Text(UserProfile.name + "   " + lastQuestion, fontFamily = FontFamily.Serif, fontSize = 15.sp,
            lineHeight = 25.sp, color = LakeInk)
    }
    val latest = current.rows("dialogue").lastOrNull()
    if (vm.busy) {
        Text("对方正在回应…", fontFamily = FontFamily.Serif, fontSize = 15.sp, color = Stone)
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else if (latest != null) {
        Text(npc + "   " + latest.words("answer"), fontFamily = FontFamily.Serif, fontSize = 21.sp,
            lineHeight = 34.sp, color = LakeInk)
    } else {
        Text("写下你想说的话。", fontFamily = FontFamily.Serif, fontSize = 17.sp, color = Stone)
    }
    Row { TextButton({ vm.operate("forget") }, enabled = !vm.busy) { Text("撤回历史授权") } }
}

@Composable
private fun ToolsInline(current: JSONObject, open: (String) -> Unit) {
    Row { listOf("听景", "识景", "拾遗").forEach { name -> TextButton({ open(name) }) { Text(name) } } }
    current.rows("culture").forEach {
        Caption(it.words("kind") + " · " + it.words("text") + "\n" + it.words("source"))
    }
}
