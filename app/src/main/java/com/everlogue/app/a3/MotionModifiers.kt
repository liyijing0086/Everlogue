package com.everlogue.app.a3

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 一次按压的视觉状态：缩放、箭头位移与是否处于按下态。 */
internal class PressVisual(
    val scale: State<Float>,
    val arrow: State<Dp>,
    val pressed: State<Boolean>
)

/**
 * 同一个 MutableInteractionSource 同时驱动按钮的按下缩放与箭头前移。
 * 不新增点击层，不读写业务状态；松开、取消或禁用时都会回到 1 / 0dp。
 */
@Composable
internal fun rememberPressVisual(
    source: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = EverlogueMotion.pressScale,
    arrowShift: Dp = EverlogueMotion.pressArrowDp.dp
): PressVisual {
    val pressed = source.collectIsPressedAsState()
    val reduced = rememberReducedMotion()
    val active = pressed.value && enabled
    val scale = animateFloatAsState(
        targetValue = if (active) pressedScale else 1f,
        animationSpec = tween(
            durationMillis = if (reduced) 0 else if (active) EverlogueMotion.pressDownMs else EverlogueMotion.pressUpMs,
            easing = if (active) EverlogueMotion.pressIn else EverlogueMotion.pressOut
        ),
        label = "everloguePressScale"
    )
    val arrow = animateDpAsState(
        targetValue = if (active) arrowShift else 0.dp,
        animationSpec = tween(
            durationMillis = if (reduced) 0 else if (active) EverlogueMotion.pressDownMs else EverlogueMotion.pressUpMs,
            easing = if (active) EverlogueMotion.pressIn else EverlogueMotion.pressOut
        ),
        label = "everloguePressArrow"
    )
    return PressVisual(scale, arrow, pressed)
}

/** 只缩放绘制层，不改变布局和实际触摸区域。 */
internal fun Modifier.pressFeedback(visual: PressVisual): Modifier = graphicsLayer {
    scaleX = visual.scale.value
    scaleY = visual.scale.value
}

/** 让按钮里的箭头在按下时多走 3dp，抬起后归位。 */
internal fun Modifier.pressArrow(visual: PressVisual): Modifier = graphicsLayer {
    translationX = visual.arrow.value.toPx()
}

@Composable
internal fun PressTextButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val visual = rememberPressVisual(source, enabled)
    TextButton(
        onClick = onClick,
        modifier = modifier.pressFeedback(visual),
        enabled = enabled,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content
    )
}

@Composable
internal fun PressIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val visual = rememberPressVisual(source, enabled)
    IconButton(
        onClick = onClick,
        modifier = modifier.pressFeedback(visual),
        enabled = enabled,
        interactionSource = source
    ) {
        content()
    }
}
