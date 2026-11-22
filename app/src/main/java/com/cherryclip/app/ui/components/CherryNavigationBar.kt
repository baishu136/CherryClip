package com.cherryclip.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.cherryclip.app.model.MainTab
import com.cherryclip.app.ui.theme.CherryDimens
import com.cherryclip.app.ui.theme.CherryShapes
import com.cherryclip.app.ui.theme.CherryTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 参照 Mihon NavigationSuiteScaffold（窄屏底部 NavigationBar / >=600dp 左侧 NavigationRail，
 * 且多选模式下自动平滑隐藏让位）。
 * v1.5.0 接收扁平化重选计数器，消除每次重组分配 Map 导致非选中 Tab 无效重组。
 */
@Composable
fun CherryAdaptiveNavScaffold(
    currentTab: MainTab,
    navVisible: Boolean,
    historyReselectToken: Int,
    settingsReselectToken: Int,
    onSelectTab: (MainTab) -> Unit,
    onReselectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (isWideRail: Boolean) -> Unit
) {
    val isWide = LocalConfiguration.current.screenWidthDp >= 600
    val animEnabled = LocalAnimatorsEnabled.current

    fun tokenFor(tab: MainTab): Int = when (tab) {
        MainTab.HISTORY -> historyReselectToken
        MainTab.SETTINGS -> settingsReselectToken
    }

    if (isWide) {
        Row(modifier = modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = navVisible,
                enter = if (animEnabled) {
                    slideInHorizontally(tween(CherryMotion.FAST, easing = CherryMotion.MenuExit)) { -it } +
                        fadeIn(tween(CherryMotion.FAST))
                } else fadeIn(snap()),
                exit = if (animEnabled) {
                    slideOutHorizontally(tween(150, easing = FastOutLinearInEasing)) { -it } +
                        fadeOut(tween(150))
                } else fadeOut(snap())
            ) {
                CherryNavigationRail(
                    currentTab = currentTab,
                    tokenFor = ::tokenFor,
                    onSelectTab = onSelectTab,
                    onReselectTab = onReselectTab
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                content(true)
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                content(false)
            }
            AnimatedVisibility(
                visible = navVisible,
                enter = if (animEnabled) {
                    slideInVertically(tween(CherryMotion.FAST, easing = CherryMotion.MenuExit)) { it } +
                        fadeIn(tween(CherryMotion.FAST))
                } else fadeIn(snap()),
                exit = if (animEnabled) {
                    slideOutVertically(tween(150, easing = FastOutLinearInEasing)) { it } +
                        fadeOut(tween(150))
                } else fadeOut(snap())
            ) {
                CherryNavigationBar(
                    currentTab = currentTab,
                    tokenFor = ::tokenFor,
                    onSelectTab = onSelectTab,
                    onReselectTab = onReselectTab
                )
            }
        }
    }
}

@Composable
private fun CherryNavigationBar(
    currentTab: MainTab,
    tokenFor: (MainTab) -> Int,
    onSelectTab: (MainTab) -> Unit,
    onReselectTab: (MainTab) -> Unit
) {
    val palette = CherryTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.card)
    ) {
        HorizontalDivider(thickness = 1.dp, color = palette.borderSubtle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(min = CherryDimens.NavBarHeight)
                .selectableGroup()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val isSelected = currentTab == tab
                CherryNavButton(
                    tab = tab,
                    selected = isSelected,
                    reselectToken = tokenFor(tab),
                    onClick = remember(tab, isSelected, onSelectTab, onReselectTab) {
                        { if (isSelected) onReselectTab(tab) else onSelectTab(tab) }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CherryNavigationRail(
    currentTab: MainTab,
    tokenFor: (MainTab) -> Int,
    onSelectTab: (MainTab) -> Unit,
    onReselectTab: (MainTab) -> Unit
) {
    val palette = CherryTheme.palette
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .background(palette.card)
    ) {
        Column(
            modifier = Modifier
                .width(CherryDimens.NavRailWidth)
                .fillMaxHeight()
                .statusBarsPadding()
                .selectableGroup()
                .navigationBarsPadding()
                .padding(vertical = 16.dp, horizontal = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MainTab.entries.forEach { tab ->
                val isSelected = currentTab == tab
                CherryNavButton(
                    tab = tab,
                    selected = isSelected,
                    reselectToken = tokenFor(tab),
                    onClick = remember(tab, isSelected, onSelectTab, onReselectTab) {
                        { if (isSelected) onReselectTab(tab) else onSelectTab(tab) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        VerticalDivider(thickness = 1.dp, color = palette.borderSubtle)
    }
}

/**
 * Mihon's transform + fill interaction, drawn on a stable 24-unit canvas.
 * Both directions share the current progress, including when taps interrupt a spring.
 */
@Composable
private fun CherryNavButton(
    tab: MainTab,
    selected: Boolean,
    reselectToken: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = CherryTheme.palette
    val animationsEnabled = LocalAnimatorsEnabled.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()

    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = when {
            !animationsEnabled -> snap()
            pressed -> tween(90, easing = FastOutSlowInEasing)
            else -> tween(150, easing = LinearOutSlowInEasing)
        },
        label = "nav-press"
    )
    val selection by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = when {
            !animationsEnabled -> snap()
            selected -> spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium)
            else -> tween(160, easing = CherryMotion.MenuExit)
        },
        label = "nav-selection"
    )
    val bounce = remember { Animatable(0f) }
    var handledToken by remember { mutableIntStateOf(reselectToken) }
    LaunchedEffect(selected, animationsEnabled, reselectToken) {
        if (!selected || !animationsEnabled) {
            handledToken = reselectToken
            bounce.snapTo(0f)
        } else if (handledToken != reselectToken) {
            handledToken = reselectToken
            bounce.animateTo(1f, tween(80, easing = FastOutSlowInEasing))
            bounce.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium))
        }
    }

    val labelStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
    Column(
        modifier = modifier
            .heightIn(min = CherryDimens.NavBarHeight)
            .clip(CherryShapes.Xl)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        Canvas(Modifier.size(width = 56.dp, height = 32.dp)) {
            val t = if (animationsEnabled) selection.coerceIn(0f, 1f) else if (selected) 1f else 0f
            val spring = if (animationsEnabled) selection else t
            val pulse = if (animationsEnabled) bounce.value.coerceIn(0f, 1f) else 0f
            val depression = if (animationsEnabled) press else if (pressed) 1f else 0f
            val capsuleWidth = size.width * (0.45f + 0.55f * spring.coerceIn(0f, 1.05f))
            val capsuleOrigin = Offset((size.width - capsuleWidth) / 2, 1.dp.toPx())
            val capsuleSize = Size(capsuleWidth, size.height - 2.dp.toPx())
            val capsuleCorner = CornerRadius(minOf(capsuleSize.width, capsuleSize.height) / 2f)
            val tint = palette.primarySoft.copy(alpha = palette.primarySoft.alpha * t)
            if (t > 0f) {
                drawRoundRect(tint, capsuleOrigin, capsuleSize, capsuleCorner)
            }
            val pressTint = palette.foreground.copy(alpha = 0.10f * depression)
            if (depression > 0f) {
                drawRoundRect(pressTint, capsuleOrigin, capsuleSize, capsuleCorner)
            }
            if (focused) {
                drawRoundRect(
                    palette.primary, Offset(1.dp.toPx(), 1.dp.toPx()),
                    Size(size.width - 2.dp.toPx(), capsuleSize.height), CornerRadius(capsuleSize.height / 2f),
                    style = Stroke(1.5.dp.toPx())
                )
            }

            // Vector geometry is authored in 24 units. Only the drawing transforms
            // and colors change per frame: touch bounds and label layout stay fixed.
            val iconPx = 24.dp.toPx()
            val transform = iconPx / 24f * (1f - 0.10f * depression + 0.08f * pulse)
            val ink = lerp(palette.mutedForeground, palette.primary, t)
            translate(center.x - 12f, center.y - 12f) {
                scale(transform, transform, pivot = IconCenter) {
                    when (tab) {
                        MainTab.HISTORY -> drawClipboardIcon(t, pulse, ink, palette.primaryForeground)
                        MainTab.SETTINGS -> drawSettingsIcon(t, pulse, ink, palette.primaryForeground)
                    }
                }
            }
        }
        BasicText(
            text = tab.label,
            style = labelStyle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = {
                val t = if (animationsEnabled) selection.coerceIn(0f, 1f) else if (selected) 1f else 0f
                lerp(palette.mutedForeground, palette.primary, t)
            }
        )
    }
}

private val IconCenter = Offset(12f, 12f)
private val IconOutline = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawClipboardIcon(fill: Float, pulse: Float, ink: Color, paper: Color) {
    val sheet = Offset(5.2f, 5.6f + (1f - fill) * 0.8f)
    val body = Size(13.6f, 15f)
    val clip = Offset(8.8f, 3.8f - pulse * 1.4f)
    val tab = Size(6.4f, 4.2f)
    drawRoundRect(ink, sheet, body, CornerRadius(2.6f), style = IconOutline)
    clipRect(left = 3f, top = 22f - fill * 19f, right = 21f, bottom = 22f) {
        drawRoundRect(ink, sheet, body, CornerRadius(2.6f))
    }
    drawRoundRect(lerp(ink, paper, fill), clip, tab, CornerRadius(1.5f))
    val line = lerp(ink, paper, fill)
    drawLine(line, Offset(8.7f, 11.7f), Offset(15.3f, 11.7f), 1.45f, StrokeCap.Round)
    drawLine(line, Offset(8.7f, 16f), Offset(lerp(13.1f, 15.3f, fill), 16f), 1.45f, StrokeCap.Round)
}

private val Gear = Path().apply {
    for (i in 0 until 32) {
        val angle = (i * PI / 16 - PI / 2).toFloat()
        val radius = if (i % 4 in 1..2) 9.3f else 7.4f
        val x = 12f + cos(angle) * radius
        val y = 12f + sin(angle) * radius
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun DrawScope.drawSettingsIcon(fill: Float, pulse: Float, ink: Color, paper: Color) {
    rotate(32f * fill + 24f * pulse, pivot = IconCenter) {
        drawPath(Gear, ink, style = IconOutline)
        if (fill > 0f) {
            drawPath(Gear, ink.copy(alpha = fill))
        }
        drawCircle(lerp(ink, paper, fill), radius = 2.8f, center = IconCenter, style = IconOutline)
    }
}
