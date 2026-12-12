package com.everlogue.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.everlogue.app.R
import kotlinx.coroutines.delay

private val Paper = Color(0xFFF3ECDD)
private val Ink = Color(0xFF221F1A)
private val InkSoft = Color(0xFF5D665C)
private val Gold = Color(0xFFD8BE86)
private val Seal = Color(0xFFB23A2E)
private val Cream = Color(0xFFF7EEDC)

/**
 * 首页 V2「青绿江湖」：按素材包原稿 841×1870 坐标复原。
 * 背景与题字、金环、印章、小舟、笔刷按钮分层，原生文字与图标负责交互。
 */
@Composable
fun EverlogueHome(
    onOldFriend: () -> Unit,
    onJianghuLetter: () -> Unit,
    onStart: () -> Unit = {},
    startWithThemes: Boolean = false,
) {
    var showThemes by remember { mutableStateOf(startWithThemes) }
    var themeLaunch by remember { mutableStateOf(startWithThemes) }
    var hint by remember { mutableStateOf<String?>(null) }
    var muted by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }
    var sealLanded by remember { mutableStateOf(false) }
    var buttonPressed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        entered = true
        delay(820)
        sealLanded = true
    }

    val titleProgress by animateFloatAsState(if (entered) 1f else 0f, tween(1100, easing = FastOutSlowInEasing), label = "title")
    val wordmarkAlpha by animateFloatAsState(if (entered) 1f else 0f, tween(600, delayMillis = 650), label = "wordmark")
    val taglineAlpha by animateFloatAsState(if (entered) 1f else 0f, tween(700, delayMillis = 780), label = "tagline")
    val sealScale by animateFloatAsState(
        if (sealLanded) 1f else 1.28f,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
        label = "seal",
    )
    val sealAlpha by animateFloatAsState(if (sealLanded) 1f else 0f, tween(260, delayMillis = 780), label = "sealAlpha")
    val pressScale by animateFloatAsState(
        if (buttonPressed) 0.965f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    val pressedAlpha by animateFloatAsState(if (buttonPressed) 1f else 0f, tween(120), label = "pressed")
    val ambient = rememberInfiniteTransition(label = "ambient")
    val bgScale by ambient.animateFloat(
        1f, 1.035f,
        infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse),
        label = "bg",
    )
    val arcTilt by ambient.animateFloat(
        -2.2f, 2.2f,
        infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse),
        label = "arc",
    )
    val boatDrift by ambient.animateFloat(
        -1f, 1f,
        infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Reverse),
        label = "boat",
    )

    BoxWithConstraints(Modifier.fillMaxSize().background(Paper)) {
        // 原稿 841×1870 等比映射到屏幕；屏幕更宽时上下裁切
        // 按高度等比缩放，保证 841×1870 构图完整落在安全区内
        val scale = maxHeight.value / 1870f
        val designWidth = 841f * scale
        val left = (maxWidth.value - designWidth) / 2f
        fun dx(px: Float) = (left + px * scale).dp
        fun dy(px: Float) = (px * scale).dp
        fun ds(px: Float) = (px * scale).dp

        Image(
            painter = painterResource(R.drawable.home_west_lake),
            contentDescription = "西湖山水",
            modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = bgScale, scaleY = bgScale),
            contentScale = ContentScale.Crop,
        )

        Image(
            painter = painterResource(R.drawable.home_arc),
            contentDescription = null,
            modifier = Modifier
                .offset(dx(130f), dy(410f))
                .size(ds(390f), ds(383f))
                .graphicsLayer(alpha = titleProgress * 0.92f, rotationZ = arcTilt),
        )

        Image(
            painter = painterResource(R.drawable.home_title),
            contentDescription = "入景",
            modifier = Modifier
                .offset(dx(183f), dy(364f))
                .size(ds(466f), ds(620f))
                .graphicsLayer(
                    alpha = titleProgress,
                    scaleX = 0.975f + 0.025f * titleProgress,
                    scaleY = 0.975f + 0.025f * titleProgress,
                )
                .drawWithContent {
                    val content = { drawContent() }
                    clipRect(0f, 0f, size.width, size.height * titleProgress) { content() }
                },
        )

        Image(
            painter = painterResource(R.drawable.home_seal),
            contentDescription = "西湖篇",
            modifier = Modifier
                .offset(dx(500f), dy(346f))
                .size(ds(68f), ds(148f))
                .graphicsLayer(alpha = sealAlpha, scaleX = sealScale, scaleY = sealScale, rotationZ = 2.5f),
        )

        Image(
            painter = painterResource(R.drawable.home_wordmark),
            contentDescription = "EVERLOGUE",
            modifier = Modifier
                .offset(dx(249f), dy(986f))
                .size(ds(338f), ds(30f))
                .graphicsLayer(alpha = wordmarkAlpha),
        )

        Image(
            painter = painterResource(R.drawable.home_tagline),
            contentDescription = "一湖烟雨，等你入画。",
            modifier = Modifier
                .offset(dx(180f), dy(1166f))
                .size(ds(490f), ds(51f))
                .graphicsLayer(alpha = taglineAlpha, translationY = (1f - taglineAlpha) * 12f),
        )

        Image(
            painter = painterResource(R.drawable.home_boat),
            contentDescription = null,
            modifier = Modifier
                .offset(dx(34f + boatDrift * 2.4f), dy(1234f + boatDrift * 1.4f))
                .size(ds(285f), ds(196f))
                .graphicsLayer(alpha = taglineAlpha),
        )

        // 主按钮：笔刷底图 + 按下态墨迹扩散 + 原生金字
        Box(
            Modifier
                .offset(dx(6f), dy(1505f))
                .size(ds(830f), ds(210f))
                .graphicsLayer(scaleX = pressScale, scaleY = pressScale)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            buttonPressed = true
                            tryAwaitRelease()
                            buttonPressed = false
                        },
                        onTap = {
                            hint = null
                            if (showThemes) {
                                showThemes = false
                                themeLaunch = false
                            } else if (themeLaunch) {
                                showThemes = true
                            } else {
                                onStart()
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.home_button),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
            )
            Image(
                painter = painterResource(R.drawable.home_button_pressed),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer(alpha = pressedAlpha),
                contentScale = ContentScale.FillBounds,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.home_diamond), null, Modifier.size(ds(36f)))
                Spacer(Modifier.width(ds(42f)))
                Text(
                    "开 启 旅 程",
                    color = Gold,
                    fontSize = (34f * scale).sp,
                    letterSpacing = (7f * scale).sp,
                    fontFamily = FontFamily.Serif,
                )
                Spacer(Modifier.width(ds(42f)))
                Image(painterResource(R.drawable.home_diamond), null, Modifier.size(ds(36f)))
            }
        }

        // 我的游记
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = dy(1660f))
                .pointerInput(Unit) { detectTapGestures { hint = "完成两站后，故事卡会收进游记。" } }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.home_book), null, Modifier.size(ds(42f)))
            Spacer(Modifier.width(ds(16f)))
            Text(
                "我 的 游 记",
                color = Ink,
                fontSize = (26f * scale).sp,
                letterSpacing = (5f * scale).sp,
            )
        }

        // 顶部：地点与声音
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 22.dp, top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { hint = "当前只开放西湖篇，更多景区敬请期待。" }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.home_location), null, Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("杭州 · 西湖", color = Ink, fontSize = 14.sp, letterSpacing = 1.sp)
                Spacer(Modifier.width(2.dp))
                Image(painterResource(R.drawable.home_down), null, Modifier.size(16.dp))
            }
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f))
                    .clickable {
                        muted = !muted
                        hint = if (muted) "声音已关闭，可在旅程中随时打开。" else "声音已打开。"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(if (muted) R.drawable.home_sound_off else R.drawable.home_sound_on),
                    contentDescription = if (muted) "打开声音" else "关闭声音",
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        hint?.let {
            Text(
                text = it,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 104.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Ink.copy(alpha = 0.84f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                color = Cream,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }

        if (showThemes) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Paper.copy(alpha = 0.97f))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("选择一段西湖故事", color = Ink, fontSize = 12.sp, fontFamily = FontFamily.Serif, letterSpacing = 2.sp)
                    Text("收起", color = Seal, fontSize = 11.sp, modifier = Modifier.clickable { showThemes = false })
                }
                Spacer(Modifier.height(8.dp))
                ThemeRow("故人重逢", "柳浪闻莺 · 一封没有寄出的信", onOldFriend)
                Box(Modifier.fillMaxWidth().height(1.dp).background(Gold.copy(alpha = 0.45f)))
                ThemeRow("江湖送信", "清河坊 · 替人送一封信", onJianghuLetter)
            }
        }
    }
}

@Composable
private fun ThemeRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 19.sp, fontFamily = FontFamily.Serif, letterSpacing = 1.sp)
            Text(subtitle, color = InkSoft, fontSize = 9.sp)
        }
        Text("→", color = Seal, fontSize = 16.sp)
    }
}