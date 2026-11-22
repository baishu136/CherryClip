package com.cherryclip.app.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cherryclip.app.model.MainTab
import com.cherryclip.app.ui.theme.CherryTheme
import kotlinx.coroutines.delay

/** 全局共享系统动画开关，由 CherryClipTheme 通过 ContentObserver 实时维护，避免每帧跨 JNI 查询。 */
val LocalAnimatorsEnabled = staticCompositionLocalOf { true }

/** Cherry Studio Mobile motion vocabulary adapted to Compose. */
internal object CherryMotion {
    const val PAGE_WIDE_IN = 160

    // Cherry Studio Mobile 动效词表
    const val FAST = 200
    const val BASE = 250
    const val SLOW = 350

    // 可中断展开菜单（cherry-studio-app.animation.menu-panel）
    const val MENU_IN = SLOW
    const val MENU_OUT = BASE
    val MenuEnter = CubicBezierEasing(.34f, 1.25f, .64f, 1f)
    val MenuExit = CubicBezierEasing(.22f, 1f, .36f, 1f)

    // 临界阻尼弹簧（ζ = 1.0，来自 motion.spring.settle 阻尼比自适应映射）
    const val SETTLE_DAMPING = 1f
    const val SETTLE_STIFFNESS = 400f // Spring.StiffnessMediumLow

    val ListPlacement = spring<IntOffset>(dampingRatio = SETTLE_DAMPING, stiffness = SETTLE_STIFFNESS)

    /** 短语/提示类微动效：8dp 位移 + 淡变 */
    val Nudge = tween<Float>(FAST, easing = MenuExit)
    val NudgeSlide = tween<IntOffset>(FAST, easing = MenuExit)
    val NudgeDistance = 8f

    /** 计算一级 Tab 切换方向：向右前进返回 +1，向左返回 -1，同页返回 0。 */
    fun resolveTabSlideDirection(from: MainTab, to: MainTab): Int {
        return to.ordinal.compareTo(from.ordinal)
    }

    /** Cherry Mobile `fade_from_bottom` (250ms settle) 过渡，用于浮窗与垂直次级切换。 */
    fun fadeFromBottomTransform(animatorsEnabled: Boolean, verticalOffsetPx: Int): ContentTransform {
        if (!animatorsEnabled) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        val enter = fadeIn(tween(BASE, easing = MenuExit)) +
            slideInVertically(tween(BASE, easing = MenuExit)) { verticalOffsetPx }
        val exit = fadeOut(tween(120, easing = FastOutLinearInEasing)) +
            slideOutVertically(tween(120, easing = FastOutLinearInEasing)) { -verticalOffsetPx / 2 }
        return enter togetherWith exit
    }
}

/**
 * Retain each tab's layout and scroll position after its first visit. Only the current
 * tab is placed. The reveal uses a flat tint and a translation, avoiding offscreen
 * alpha layers and leaving no outgoing page to receive input during a rapid switch.
 */
@Composable
fun CherryPageHost(
    selected: MainTab,
    isWideRail: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable (MainTab) -> Unit
) {
    val states = rememberSaveableStateHolder()
    val focus = LocalFocusManager.current
    val animationsEnabled = LocalAnimatorsEnabled.current
    val background = CherryTheme.palette.background
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var mounted by remember { mutableStateOf(setOf(selected)) }
    var displayed by remember { mutableStateOf(selected) }
    var direction by remember { mutableStateOf(0) }
    val reveal = remember { Animatable(1f) }

    // Warm one layout at a time after the current transition has had time to settle.
    LaunchedEffect(selected) {
        for (tab in MainTab.entries) {
            if (tab !in mounted && tab != selected) {
                delay(350)
                mounted = mounted + tab
            }
        }
    }
    LaunchedEffect(selected, animationsEnabled, isWideRail, isRtl) {
        if (displayed == selected) {
            reveal.snapTo(1f)
            return@LaunchedEffect
        }
        focus.clearFocus(force = true)
        mounted = mounted + selected
        if (animationsEnabled) {
            direction = CherryMotion.resolveTabSlideDirection(displayed, selected) * if (isRtl) -1 else 1
            reveal.snapTo(0f)
        } else {
            reveal.snapTo(1f)
        }
        displayed = selected
        if (animationsEnabled) {
            reveal.animateTo(
                1f,
                tween(if (isWideRail) CherryMotion.PAGE_WIDE_IN else CherryMotion.BASE, easing = CherryMotion.MenuExit)
            )
        }
    }

    val pages = MainTab.entries.filter { it in mounted || it == selected }
    Box(modifier.fillMaxSize().clipToBounds()) {
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                pages.forEach { tab ->
                    key(tab) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                                states.SaveableStateProvider(tab.name) { content(tab) }
                            }
                        }
                    }
                }
            }
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val pageConstraints = Constraints.fixed(width, height)
            val placeables = measurables.map { it.measure(pageConstraints) }
            layout(width, height) {
                val visible = if (animationsEnabled) displayed else selected
                placeables[pages.indexOf(visible)].placeWithLayer(0, 0) {
                    val unsettled = if (animationsEnabled) 1f - reveal.value else 0f
                    translationX = if (isWideRail) 0f else direction * 12.dp.toPx() * unsettled
                    translationY = if (isWideRail) 0f else 5.dp.toPx() * unsettled
                }
            }
        }
        if (animationsEnabled) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        alpha = (1f - reveal.value) * 0.32f
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                    .background(background)
            )
        }
    }
}
