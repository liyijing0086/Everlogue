package com.everlogue.app.a3

import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 入景共用动效参数。页面、封面、主题卷和按钮只从这里取时长与曲线，
 * 避免每个组件各自发明一套节奏。
 */
internal object EverlogueMotion {
    // 页面与内容切换
    const val pageEnterMs = 230
    const val contentSwapMs = 320
    const val contentRiseDp = 8f
    const val fadeMs = 160
    const val imageInMs = 220

    // 封面：三层独立入场
    const val coverTitleMs = 1100
    const val coverPoemDelayMs = 480
    const val coverPoemMs = 700
    const val coverLatinDelayMs = 640
    const val coverLatinMs = 650
    const val coverTitleRiseDp = 6f
    const val coverPoemRiseDp = 4f
    const val coverLatinRiseDp = 3f

    // 轻按反馈
    const val pressDownMs = 80
    const val pressUpMs = 160
    const val pressScale = 0.975f
    const val pressArrowDp = 3f

    // 主题卷
    const val themeSwitchMs = 480
    const val themeScrollFraction = 0.54f
    const val themeSelectedFraction = 0.575f
    const val themeTitleMinFraction = 0.047f
    const val themeTitleMaxFraction = 0.063f
    const val themeTitleAnchor = 0.1075f
    const val themeTitleFontCap = 1.25f
    const val navMs = 180
    const val sealMs = 220

    val standard: Easing = FastOutSlowInEasing
    val pressOut: Easing = FastOutSlowInEasing
    val pressIn: Easing = LinearOutSlowInEasing
    val ink: Easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)
    val settle: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val mist: Easing = CubicBezierEasing(0.33f, 0f, 0.2f, 1f)
}

/**
 * 读取系统“移除动画/动画时长”开关。Compose 的动画 API 自己也会遵守
 * MotionDurationScale；这里再显式读取一次，让需要直接呈现终态的入口与
 * 自绘卷轴在首帧就确定最终位置。
 */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val system = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    return system || UserProfile.reducedMotion
}

/** 页面进入：透明度从 0 淡到 1，配合 8 dp 上移；首页首次由封面自身入场。 */
@Composable
internal fun rememberPageEnter(enabled: Boolean): Animatable<Float, AnimationVector1D> {
    val reduced = rememberReducedMotion()
    val alpha = remember { Animatable(if (enabled && !reduced) 0f else 1f) }
    LaunchedEffect(enabled, reduced) {
        if (enabled && !reduced) {
            alpha.animateTo(
                1f,
                tween(EverlogueMotion.pageEnterMs, easing = EverlogueMotion.standard)
            )
        } else {
            alpha.snapTo(1f)
        }
    }
    return alpha
}

/** 内容切换：淡入淡出加轻微上移，退出只淡出。 */
internal fun <S> AnimatedContentTransitionScope<S>.everlogueContentSwap(
    risePx: Int,
    reducedMotion: Boolean = false
): ContentTransform {
    val duration = if (reducedMotion) 0 else EverlogueMotion.contentSwapMs
    val fadeSpec = tween<Float>(duration, easing = EverlogueMotion.mist)
    val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(
        duration,
        easing = EverlogueMotion.settle
    )
    val enter = fadeIn(fadeSpec) + slideInVertically(slideSpec) { risePx }
    val exit = fadeOut(tween(duration, easing = EverlogueMotion.standard))
    return (enter togetherWith exit).using(SizeTransform(clip = false))
}

@Composable
internal fun dpToPx(dp: Dp): Int = with(LocalDensity.current) { dp.roundToPx() }

/** 封面轻上移距离，按 dp 保持。 */
internal val coverTitleRise = EverlogueMotion.coverTitleRiseDp.dp
internal val coverPoemRise = EverlogueMotion.coverPoemRiseDp.dp
internal val coverLatinRise = EverlogueMotion.coverLatinRiseDp.dp
