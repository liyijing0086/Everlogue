package com.everlogue.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.everlogue.app.R

private val RolePaper = Color(0xFFF3ECDD)
private val RoleInk = Color(0xFF221F1A)
private val RoleInkSoft = Color(0xFF5D665C)
private val RoleGold = Color(0xFFD8BE86)
private val RoleCream = Color(0xFFF7EEDC)

private data class Role(
    val id: String,
    val name: String,
    val bio: List<String>,
    val portrait: Int,
    val avatar: Int,
    val nameArt: Int,
    val nameOffsetX: Int,
)

private val roles = listOf(
    Role("painter", "画坊学徒",
        listOf("你随师傅学画，初次独游西湖。", "这一路，谁会走进你的画里？"),
        R.drawable.role_painter, R.drawable.avatar_painter, R.drawable.name_painter, 0),
    Role("embroiderer", "绣坊绣娘",
        listOf("你带着一柄尚未绣完的团扇。", "最后一针，会落在哪片春色里？"),
        R.drawable.role_embroiderer, R.drawable.avatar_embroiderer, R.drawable.name_embroiderer, 0),
    Role("traveler", "江湖行客",
        listOf("你戴一顶旧斗笠，沿湖而行。", "这趟西湖之行，会遇见谁？"),
        R.drawable.role_traveler, R.drawable.avatar_traveler, R.drawable.name_traveler, -34),
    Role("florist", "采花姑娘",
        listOf("你背着花篓，循香走过长堤。", "今朝第一枝花，要送给谁？"),
        R.drawable.role_florist, R.drawable.avatar_florist, R.drawable.name_florist, 0),
)

/** 02 选择身份：按素材包原稿 841×1870 坐标复原，原生文字与交互。 */
@Composable
fun RoleSelectionScreen(
    onBack: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var selected by remember { mutableStateOf(0) }
    var muted by remember { mutableStateOf(false) }
    var buttonPressed by remember { mutableStateOf(false) }
    val ringIndex by animateFloatAsState(selected.toFloat(), tween(280), label = "ring")
    val pressScale by animateFloatAsState(
        if (buttonPressed) 0.965f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    val pressedAlpha by animateFloatAsState(if (buttonPressed) 1f else 0f, tween(120), label = "pressed")

    BoxWithConstraints(Modifier.fillMaxSize().background(RolePaper)) {
        // 按高度等比缩放，保证 841×1870 构图完整落在安全区内
        val scale = maxHeight.value / 1870f
        val designWidth = 841f * scale
        val left = (maxWidth.value - designWidth) / 2f
        fun dx(px: Float) = (left + px * scale).dp
        fun dy(px: Float) = (px * scale).dp
        fun ds(px: Float) = (px * scale).dp

        Image(
            painter = painterResource(R.drawable.role_west_lake),
            contentDescription = "西湖身份选择背景",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )

        // 立绘
        Crossfade(selected, animationSpec = tween(320), label = "portrait") { index ->
            Image(
                painter = painterResource(roles[index].portrait),
                contentDescription = roles[index].name,
                modifier = Modifier.offset(dx(123f), dy(234f)).size(ds(693f), ds(924f)),
                contentScale = ContentScale.Fit,
            )
        }
        // 身份题签
        Crossfade(selected, animationSpec = tween(320), label = "nameArt") { index ->
            val role = roles[index]
            Image(
                painter = painterResource(role.nameArt),
                contentDescription = role.name,
                modifier = Modifier
                    .offset(dx(65f + role.nameOffsetX), dy(258f))
                    .size(ds(141f), ds(460f)),
                contentScale = ContentScale.Fit,
            )
        }
        // 装饰小印
        Image(
            painter = painterResource(R.drawable.role_stamp),
            contentDescription = null,
            modifier = Modifier.offset(dx(115f), dy(733f)).size(ds(37f), ds(40f)),
        )

        // 左右切换
        Box(
            Modifier
                .offset(dx(18f), dy(760f))
                .size(70.dp, 110.dp)
                .clickable { selected = (selected + roles.size - 1) % roles.size },
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.role_prev), null, Modifier.size(ds(44f), ds(73f)))
        }
        Box(
            Modifier
                .offset(dx(753f), dy(760f))
                .size(70.dp, 110.dp)
                .clickable { selected = (selected + 1) % roles.size },
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.role_next), null, Modifier.size(ds(44f), ds(73f)))
        }

        // 头像行与选中圈
        roles.forEachIndexed { index, role ->
            val centerX = 129f + 194f * index
            Box(
                Modifier
                    .offset(dx(centerX - 90f), dy(1425f - 90f))
                    .size(ds(180f), ds(180f))
                    .clip(CircleShape)
                    .clickable { selected = index },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(role.avatar),
                    contentDescription = role.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Image(
            painter = painterResource(R.drawable.role_brush_ring),
            contentDescription = null,
            modifier = Modifier
                .offset(dx(129f + 194f * ringIndex - 104f), dy(1425f - 104f))
                .size(ds(208f), ds(208f)),
        )
        Image(
            painter = painterResource(R.drawable.role_selected),
            contentDescription = null,
            modifier = Modifier
                .offset(dx(129f + 194f * ringIndex - 16f), dy(1540f - 16f))
                .size(ds(32f), ds(32f)),
        )

        // 标题与小传
        Text(
            "选 择 身 份",
            modifier = Modifier.align(Alignment.TopCenter).offset(y = dy(88f)),
            color = RoleInk,
            fontSize = (30f * scale).sp,
            letterSpacing = (6f * scale).sp,
            fontFamily = FontFamily.Serif,
        )
        Column(
            Modifier.align(Alignment.TopCenter).offset(y = dy(1176f)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(roles[selected].bio[0], color = RoleInkSoft, fontSize = (13f * scale).sp)
            Spacer(Modifier.height(ds(14f)))
            Text(roles[selected].bio[1], color = RoleInkSoft, fontSize = (13f * scale).sp)
        }

        // 主按钮：确认身份
        Box(
            Modifier
                .offset(dx(6f), dy(1588f))
                .size(ds(830f), ds(210f))
                .graphicsLayer(scaleX = pressScale, scaleY = pressScale)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            buttonPressed = true
                            tryAwaitRelease()
                            buttonPressed = false
                        },
                        onTap = { onConfirm(roles[selected].id) },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.home_button), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Image(
                painterResource(R.drawable.home_button_pressed), null,
                Modifier.fillMaxSize().graphicsLayer(alpha = pressedAlpha),
                contentScale = ContentScale.FillBounds,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.home_diamond), null, Modifier.size(ds(36f)))
                Spacer(Modifier.width(ds(42f)))
                Text(
                    "确 认 身 份",
                    color = RoleGold,
                    fontSize = (34f * scale).sp,
                    letterSpacing = (7f * scale).sp,
                    fontFamily = FontFamily.Serif,
                )
                Spacer(Modifier.width(ds(42f)))
                Image(painterResource(R.drawable.home_diamond), null, Modifier.size(ds(36f)))
            }
        }

        // 顶部返回与声音
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.role_back), "返回", Modifier.size(22.dp))
            }
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f))
                    .clickable { muted = !muted },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painterResource(if (muted) R.drawable.home_sound_off else R.drawable.home_sound_on),
                    if (muted) "打开声音" else "关闭声音",
                    Modifier.size(24.dp),
                )
            }
        }
    }
}