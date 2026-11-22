package com.cherryclip.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cherryclip.app.model.ClipFilter
import com.cherryclip.app.model.ClipType
import com.cherryclip.app.ui.theme.CherryShapes
import com.cherryclip.app.ui.theme.CherryTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 基于 Compose IndicationNodeFactory（Modifier.Node）的高性能按压透明反馈（v1.5.0）：
 * - 非 @Composable 实现，保持列表项/按钮 Modifier 100% 可跳过与零分配。
 * - 非按压态直接透传 drawContent()，零额外图层；仅在按压期间在 Draw 阶段应用 alpha。
 * - 通过 CompositionLocalConsumerModifierNode 自动响应 LocalAnimatorsEnabled 开关。
 */
@Immutable
data class CherryPressIndication(
    val pressedAlpha: Float = 0.80f
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode {
        return CherryPressIndicationNode(interactionSource, pressedAlpha)
    }
}

private class CherryPressIndicationNode(
    private val interactionSource: InteractionSource,
    private val pressedAlpha: Float
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private val alphaAnim = Animatable(1f)
    private val layerPaint = Paint()
    private var animJob: Job? = null

    override fun onAttach() {
        coroutineScope.launch {
            var pressCount = 0
            interactionSource.interactions.collect { interaction ->
                val wasPressed = pressCount > 0
                when (interaction) {
                    is PressInteraction.Press -> pressCount++
                    is PressInteraction.Release, is PressInteraction.Cancel ->
                        pressCount = (pressCount - 1).coerceAtLeast(0)
                }
                val nowPressed = pressCount > 0
                if (wasPressed != nowPressed) {
                    val target = if (nowPressed) pressedAlpha else 1f
                    val animEnabled = currentValueOf(LocalAnimatorsEnabled)
                    animJob?.cancel()
                    animJob = coroutineScope.launch {
                        if (animEnabled) {
                            alphaAnim.animateTo(target, tween(if (nowPressed) 90 else 130))
                        } else {
                            alphaAnim.snapTo(target)
                        }
                    }
                }
            }
        }
    }

    override fun onDetach() {
        animJob?.cancel()
        animJob = null
    }

    override fun ContentDrawScope.draw() {
        val alpha = alphaAnim.value
        if (alpha >= 0.999f) {
            drawContent()
        } else {
            layerPaint.alpha = alpha
            val bounds = Rect(0f, 0f, size.width, size.height)
            drawContext.canvas.saveLayer(bounds, layerPaint)
            try {
                drawContent()
            } finally {
                drawContext.canvas.restore()
            }
        }
    }
}

object CherryPressDefaults {
    val Card = CherryPressIndication(pressedAlpha = 0.80f)
    val Control = CherryPressIndication(pressedAlpha = 0.72f)
    val Subtle = CherryPressIndication(pressedAlpha = 0.68f)

    fun of(pressedAlpha: Float): CherryPressIndication = when (pressedAlpha) {
        0.80f -> Card
        0.72f -> Control
        0.68f -> Subtle
        else -> CherryPressIndication(pressedAlpha)
    }
}

/** 非 @Composable 按压反馈修饰符：无重组开销、支持 Skippable，替代旧版 composed modifier。 */
fun Modifier.cherryPressFeedback(
    enabled: Boolean = true,
    pressedAlpha: Float = 0.80f,
    role: Role? = null,
    onClick: () -> Unit
): Modifier = clickable(
    interactionSource = null,
    indication = CherryPressDefaults.of(pressedAlpha),
    enabled = enabled,
    role = role,
    onClick = onClick
)

@Composable
fun CherryBrandMark(
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val palette = CherryTheme.palette

    // 配色取自应用图标（紫蓝剪贴板堆叠），固定色值，不随主题主色变化
    val cardBack = Color(0xFFB8BCFE)
    val cardMiddle = Color(0xFF8A8FFC)
    val clipTab = Color(0xFF8E95FC)
    val cardFront = Color(0xFFDFE2FE)
    val containerBg = if (palette.isDark) Color(0xFF1C1D33) else Color(0xFFF2F3FE)
    val containerOutline = if (palette.isDark) Color(0x33A9AEFC) else Color(0x2E959BFB)
    val shape = remember(size) { RoundedCornerShape(size * 0.30f) }

    Box(
        modifier = modifier
            .size(size)
            .background(containerBg, shape)
            .border(1.dp, containerOutline, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.78f)) {
            val w = this.size.width
            val h = this.size.height

            fun card(x: Float, y: Float, cw: Float, ch: Float, radius: Float, color: Color) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * x, h * y),
                    size = Size(w * cw, h * ch),
                    cornerRadius = CornerRadius(w * radius, w * radius)
                )
            }

            // 三张错位堆叠的卡片：最后一张最靠左上
            card(0.01f, 0.31f, 0.56f, 0.60f, 0.11f, cardBack)
            card(0.13f, 0.20f, 0.56f, 0.60f, 0.11f, cardMiddle)
            // 夹子（先画，随后被前卡片盖住下半部分）
            card(0.405f, 0.07f, 0.26f, 0.26f, 0.09f, clipTab)
            card(0.25f, 0.28f, 0.56f, 0.60f, 0.11f, cardFront)
            // 夹子上的圆孔
            drawCircle(
                color = containerBg,
                radius = w * 0.06f,
                center = Offset(w * 0.535f, h * 0.19f)
            )
        }
    }
}

@Composable
fun CherryCountPill(
    text: String,
    modifier: Modifier = Modifier
) {
    val palette = CherryTheme.palette
    Box(
        modifier = modifier
            .background(palette.secondary, CherryShapes.Pill)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = palette.mutedForeground,
            maxLines = 1
        )
    }
}

@Composable
fun CherrySearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "搜索剪贴历史、标签、链接...",
    modifier: Modifier = Modifier
) {
    val palette = CherryTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(palette.card, CherryShapes.Pill)
            .border(1.dp, palette.border, CherryShapes.Pill)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = palette.foregroundTertiary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.foregroundTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = palette.foreground,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                ),
                cursorBrush = SolidColor(palette.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "清除",
                    tint = palette.foregroundTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun CherryFilterDropdown(
    selected: ClipFilter,
    counts: Map<ClipFilter, Int>,
    onSelect: (ClipFilter) -> Unit,
    onNewClip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = CherryTheme.palette
    var expanded by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Box(modifier) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CherryShapes.Xl)
                .background(if (selected == ClipFilter.ALL) palette.card else palette.primarySoft)
                .border(
                    1.dp,
                    if (selected == ClipFilter.ALL) palette.border else palette.primary.copy(alpha = .35f),
                    CherryShapes.Xl
                )
                .cherryPressFeedback(pressedAlpha = 0.72f) {
                    focus.clearFocus()
                    keyboard?.hide()
                    expanded = !expanded
                }
                .semantics { stateDescription = if (expanded) "已展开" else "已收起" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.FilterList,
                contentDescription = "筛选：${selected.label}",
                tint = if (selected == ClipFilter.ALL) palette.mutedForeground else palette.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        CherryOptionMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("筛选", style = MaterialTheme.typography.labelMedium, color = palette.mutedForeground)
                Spacer(Modifier.weight(1f))
                Text("${counts[ClipFilter.ALL] ?: 0} 条", style = MaterialTheme.typography.labelSmall, color = palette.mutedForeground)
            }
            ClipFilter.entries.forEach { filter ->
                CherryOptionMenuItem(
                    label = "${filter.label} · ${counts[filter] ?: 0}",
                    selected = selected == filter,
                    onClick = { onSelect(filter) }
                )
            }
            CherryHairlineDivider(Modifier.padding(vertical = 4.dp))
            CherryOptionMenuItem(
                label = "新建记录",
                onClick = onNewClip,
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.primary) }
            )
        }
    }
}

@Composable
fun CherryTagBadge(
    text: String,
    bgColor: Color,
    fgColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(bgColor, CherryShapes.Pill)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ClipTypeBadge(type: ClipType) {
    val palette = CherryTheme.palette
    val (bg, fg) = when (type) {
        ClipType.URL -> palette.tagBlue to palette.tagBlueFg
        ClipType.CODE -> palette.tagViolet to palette.tagVioletFg
        ClipType.OTP -> palette.tagGreen to palette.tagGreenFg
        ClipType.COLOR -> palette.tagRed to palette.tagRedFg
        ClipType.EMAIL -> palette.tagBlue to palette.tagBlueFg
        ClipType.PHONE -> palette.tagGreen to palette.tagGreenFg
        ClipType.IMAGE -> palette.tagAmber to palette.tagAmberFg
        ClipType.TEXT -> palette.secondary to palette.mutedForeground
    }
    CherryTagBadge(text = type.label, bgColor = bg, fgColor = fg)
}

@Composable
fun CherrySectionCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = CherryTheme.palette
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CherryShapes.Section)
            .background(palette.card)
            .border(1.dp, palette.borderSubtle, CherryShapes.Section)
    ) {
        content()
    }
}

/**
 * 参照 Cherry Studio Mobile `packages/ui/src/components/section/section.tsx` 实现的分组容器：
 * - 组块头部标题 (`SectionHeader`) 位于卡片上方。
 * - 行与行之间的分割线自动按是否有前置图标缩进，且在按压某行时平滑隐藏相邻分割线。
 */
private class SectionPressScope(
    val onRowPressed: (Int, Boolean) -> Unit,
    val isSeparatorHiddenAfter: (Int) -> Boolean
)

private val LocalSectionScope = staticCompositionLocalOf<SectionPressScope?> { null }

@Composable
fun CherrySectionGroup(
    title: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = CherryTheme.palette
    var pressedIndex by remember { mutableIntStateOf(-1) }
    val scope = remember {
        SectionPressScope(
            onRowPressed = { index, isPressed ->
                pressedIndex = if (isPressed) index else if (pressedIndex == index) -1 else pressedIndex
            },
            isSeparatorHiddenAfter = { index ->
                pressedIndex == index || pressedIndex == index + 1
            }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedForeground,
                modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
            )
        }
        CherrySectionCard {
            CompositionLocalProvider(LocalSectionScope provides scope) {
                Column(modifier = Modifier.fillMaxWidth(), content = content)
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = palette.foregroundTertiary,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }
    }
}

@Composable
fun CherrySectionDivider(
    rowIndexBefore: Int,
    hasLeadingIcon: Boolean = true
) {
    val palette = CherryTheme.palette
    val scope = LocalSectionScope.current
    val animEnabled = LocalAnimatorsEnabled.current
    val hidden = scope?.isSeparatorHiddenAfter(rowIndexBefore) == true
    val alpha by animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = if (animEnabled) tween(120) else snap(),
        label = "section-divider-alpha"
    )
    HorizontalDivider(
        modifier = Modifier
            .padding(start = if (hasLeadingIcon) 48.dp else 16.dp, end = 14.dp)
            .graphicsLayer { this.alpha = alpha },
        thickness = 1.dp,
        color = palette.borderSubtle
    )
}

@Composable
fun CherrySectionRow(
    rowIndex: Int,
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    tint: Color = CherryTheme.palette.foreground,
    iconTint: Color = CherryTheme.palette.mutedForeground,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    val palette = CherryTheme.palette
    val scope = LocalSectionScope.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    if (scope != null) {
        LaunchedEffect(pressed) {
            scope.onRowPressed(rowIndex, pressed)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (pressed) palette.foreground.copy(alpha = 0.05f) else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = tint)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.mutedForeground)
            }
        }
        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.foregroundTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun CherrySectionSwitchRow(
    rowIndex: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = CherryTheme.palette
    val scope = LocalSectionScope.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    if (scope != null) {
        LaunchedEffect(pressed) {
            scope.onRowPressed(rowIndex, pressed)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (pressed) palette.foreground.copy(alpha = 0.05f) else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.mutedForeground, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.foreground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.mutedForeground)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.controlActive,
                uncheckedThumbColor = palette.mutedForeground,
                uncheckedTrackColor = palette.secondary
            )
        )
    }
}

/**
 * 参照 Cherry Studio Mobile `packages/ui/src/components/tabs/tabs.ios.tsx` 实现的分段滑块 Tab：
 * v1.5.0 使用 graphicsLayer { translationX } 在渲染层平移指示胶囊，切换主题零 Layout 重新测量。
 */
@Composable
fun <T> CherrySegmentedTabs(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = CherryTheme.palette
    val animEnabled = LocalAnimatorsEnabled.current
    val density = LocalDensity.current
    val selectedIndex = items.indexOfFirst { it.first == selected }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(CherryShapes.Pill)
            .background(palette.secondary)
            .padding(3.dp)
    ) {
        val segmentWidth = if (items.isNotEmpty()) maxWidth / items.size else 0.dp
        val segmentWidthPx = remember(density, segmentWidth) { with(density) { segmentWidth.toPx() } }
        val indicatorTx by animateFloatAsState(
            targetValue = segmentWidthPx * selectedIndex,
            animationSpec = if (animEnabled) tween(CherryMotion.BASE, easing = CherryMotion.MenuExit) else snap(),
            label = "segmented-indicator-tx"
        )
        if (items.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .graphicsLayer { translationX = indicatorTx }
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .background(palette.card, CherryShapes.Pill)
                    .border(0.5.dp, palette.borderSubtle, CherryShapes.Pill)
            )
        }
        Row(modifier = Modifier.fillMaxSize()) {
            items.forEach { (value, label) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CherryShapes.Pill)
                        .semantics { this.selected = isSelected }
                        .cherryPressFeedback(pressedAlpha = 0.72f, role = Role.Tab) { onSelect(value) },
                    contentAlignment = Alignment.Center
                ) {
                    SegmentedTabLabel(
                        label = label,
                        selected = isSelected,
                        animEnabled = animEnabled
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedTabLabel(
    label: String,
    selected: Boolean,
    animEnabled: Boolean
) {
    val palette = CherryTheme.palette
    val textColor by animateColorAsState(
        targetValue = if (selected) palette.foreground else palette.mutedForeground,
        animationSpec = if (animEnabled) tween(160) else snap(),
        label = "segmented-text-color"
    )
    BasicText(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = { textColor },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun CherryHairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = CherryTheme.palette.borderSubtle
    )
}

@Composable
fun CherryEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = CherryTheme.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(palette.secondary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.mutedForeground,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.foreground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedForeground,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .clip(CherryShapes.Pill)
                    .background(palette.primary)
                    .cherryPressFeedback { onAction() }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primaryForeground,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun CherryToastCapsule(
    message: String?,
    modifier: Modifier = Modifier
) {
    val palette = CherryTheme.palette
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(CherryMotion.Nudge) + slideInVertically(CherryMotion.NudgeSlide) { it / 2 },
        exit = fadeOut(CherryMotion.Nudge) + slideOutVertically(CherryMotion.NudgeSlide) { it / 2 },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .background(if (palette.isDark) Color(0xFF262626) else Color(0xFF171717), CherryShapes.Pill)
                .border(1.dp, Color(0x26FFFFFF), CherryShapes.Pill)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = palette.controlActive,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
