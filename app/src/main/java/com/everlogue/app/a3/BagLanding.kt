package com.everlogue.app.a3

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.*
import com.everlogue.app.R

internal val BagPaper = Color(0xfffbf6ee)
private val Ink = Color(0xff24362d)
private val Cinnabar = Color(0xffac492b)

private data class Entry(val name: String, val subtitle: String, val art: Int, val fraction: Float)
private val entries = listOf(
    Entry("听景", "聆听西湖故事", R.drawable.bag_listen, .61f),
    Entry("识景", "拍照识别景物", R.drawable.bag_vision, .58f),
    Entry("拾遗", "收藏见闻与心情", R.drawable.bag_collect, .52f)
)

@Composable
private fun BagArt(id: Int, width: Dp, modifier: Modifier = Modifier, title: String? = null) {
    val density = LocalDensity.current
    val aspect = if (title == null) 1.25f else 2f
    val needW = with(density) { width.roundToPx().coerceAtLeast(1) }
    val needH = with(density) { (width / aspect).roundToPx().coerceAtLeast(1) }
    val bitmap = rememberSampledImage(id, needW, needH)
    val reduced = rememberReducedMotion()
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(bitmap, reduced) {
        if (reduced) {
            alpha.snapTo(if (bitmap != null) 1f else 0f)
        } else if (bitmap != null) {
            alpha.snapTo(0f)
            alpha.animateTo(1f, tween(EverlogueMotion.imageInMs, easing = EverlogueMotion.ink))
        } else {
            alpha.snapTo(0f)
        }
    }
    Box(modifier.width(width).aspectRatio(aspect)) {
        bitmap?.let {
            Image(it, title, Modifier.matchParentSize().graphicsLayer { this.alpha = alpha.value })
        }
    }
}

@Composable
internal fun BagLanding(open: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(BagPaper), contentAlignment = Alignment.TopCenter) {
        val w = minOf(maxWidth, 600.dp)
        val scale = (w / 390.dp).coerceIn(.9f, 1.32f)
        val compact = LocalDensity.current.fontScale > 1.1f && w < 390.dp
        val header = maxOf(maxHeight * .20f, 110.dp * scale)
        val row = ((maxHeight - header - 8.dp) / 3).coerceAtLeast(144.dp * scale)
        Column(Modifier.width(w).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().heightIn(min = header)) {
                Column(Modifier.padding(start = w * .06f, top = header * .17f).width(w * .43f)) {
                    BagArt(R.drawable.bag_title, w * .245f, title = "行囊")
                    Text("随身收好，一路湖山", Modifier.padding(top = 6.dp), color = Ink,
                        fontSize = 12.sp * scale, lineHeight = 18.sp * scale,
                        letterSpacing = if (compact) .3.sp else 1.5.sp * scale, fontFamily = FontFamily.Serif)
                }
                Image(painterResource(R.drawable.bag_swallows), null,
                    Modifier.padding(start = w * .48f, top = header * .48f).width(w * .16f))
                Row(Modifier.align(Alignment.TopEnd).padding(end = w * .05f, top = header * .10f)
                    .widthIn(max = w * .33f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.cover_pin), null, Modifier.size(18.dp * scale), tint = Ink)
                    Text("杭州 · 西湖", color = Ink, fontSize = 14.sp * scale, lineHeight = 20.sp * scale)
                }
            }
            entries.forEachIndexed { index, entry ->
                val leftArt = index == 1
                val artWidth = if (compact && index == 2) .47f else entry.fraction
                val source = remember { MutableInteractionSource() }
                val visual = rememberPressVisual(source)
                val pressed by visual.pressed
                val nameColor by animateColorAsState(
                    if (pressed) Cinnabar else Ink,
                    tween(EverlogueMotion.fadeMs, easing = EverlogueMotion.standard),
                    label = "bagNamePress"
                )
                Box(Modifier.fillMaxWidth().heightIn(min = row)
                    .clickable(
                        interactionSource = source,
                        indication = LocalIndication.current,
                        role = Role.Button
                    ) { open(entry.name) }) {
                    BagArt(entry.art, minOf(w * artWidth, row * (if (index == 2) 1.17f else 1.25f)),
                        Modifier.align(if (leftArt) Alignment.CenterStart else Alignment.CenterEnd)
                            .padding(end = if (index == 2) w * .03f else 0.dp)
                            .graphicsLayer {
                                scaleX = visual.scale.value
                                scaleY = visual.scale.value
                            })
                    Column(Modifier.align(Alignment.CenterStart)
                        .padding(start = w * (if (leftArt) .64f else .08f), top = 6.dp, bottom = 6.dp)
                        .width(w * (if (compact && index == 2) .42f else if (index == 2) .37f else .34f))) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("0${index + 1}", fontStyle = FontStyle.Italic, color = Cinnabar,
                                fontFamily = FontFamily.Serif, fontSize = 16.sp * scale, lineHeight = 21.sp * scale)
                            Spacer(Modifier.width(7.dp))
                            Spacer(Modifier.size(24.dp * scale, 1.dp).background(Cinnabar))
                        }
                        Text(entry.name, Modifier.padding(vertical = 4.dp), color = nameColor,
                            fontFamily = FontFamily.Serif, fontSize = 32.sp * scale,
                            lineHeight = 41.sp * scale, letterSpacing = 3.sp * scale)
                        Text(entry.subtitle, color = Ink, fontFamily = FontFamily.Serif,
                            fontSize = 14.sp * scale, lineHeight = 21.sp * scale, letterSpacing = if (compact) .5.sp else 1.sp * scale)
                        Icon(painterResource(R.drawable.cover_arrow), null,
                            Modifier.size(32.dp * scale).graphicsLayer {
                                scaleY = .55f
                                translationX = visual.arrow.value.toPx()
                            }, tint = Color(0xff475f49))
                    }
                }
            }
        }
    }
}
