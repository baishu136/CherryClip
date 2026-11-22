package com.cherryclip.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.cherryclip.app.data.ClipImageCache
import com.cherryclip.app.model.ClipItem
import com.cherryclip.app.model.ClipType
import com.cherryclip.app.model.ContentClassifier
import com.cherryclip.app.ui.theme.CherryDimens
import com.cherryclip.app.ui.theme.CherryShapes
import com.cherryclip.app.ui.theme.CherryTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 裁剪卡片内超长正文预览，防止上万字粘贴内容/Base64/长 JSON 在 LazyColumn 快速滑动首帧触发昂贵文本排版。
 */
internal fun truncateCardPreview(text: String, maxChars: Int = 520, maxLines: Int = 6): String {
    if (text.length <= maxChars) {
        var breaks = 0
        for (i in text.indices) {
            if (text[i] == '\n') {
                breaks++
                if (breaks >= maxLines) {
                    return text.substring(0, i).trimEnd() + "…"
                }
            }
        }
        return text
    }
    var breaks = 0
    var limit = maxChars
    for (i in 0 until maxChars) {
        if (text[i] == '\n') {
            breaks++
            if (breaks >= maxLines) {
                limit = i
                break
            }
        }
    }
    return text.substring(0, limit).trimEnd() + "…"
}

internal fun formatClipCountLabel(item: ClipItem): String {
    val base = if (item.type == ClipType.IMAGE) {
        item.metadata.ifBlank { "图片" }
    } else {
        "${item.content.length} 字符"
    }
    return if (item.copyCount > 1) "$base · 复制${item.copyCount}次" else base
}

/**
 * 剪贴板卡片（v1.6.0 改版）：
 * - 顶部栏左（从左到右）：编辑 / 删除 / 复制 / 剪切
 * - 顶部栏右（从左到右）：置顶 / 拖动排序把手
 * - 中部：标题、类型专属富预览与标签
 * - 底部栏（从左到右）：类型+时间 / 文本数
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ClipCard(
    item: ClipItem,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    isDragging: Boolean = false,
    canReorder: Boolean = true,
    dragTranslationProvider: (() -> Float)? = null,
    onCardClick: (ClipItem) -> Unit,
    onCardLongClick: (ClipItem) -> Unit,
    onCopyOtp: (String) -> Unit,
    onQuickAction: (ClipItem) -> Unit,
    onEditClip: (ClipItem) -> Unit,
    onDeleteClip: (String) -> Unit,
    onCutClip: (ClipItem) -> Unit,
    onTogglePin: (String) -> Unit,
    onDragStart: (String) -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = CherryTheme.palette
    val animEnabled = LocalAnimatorsEnabled.current

    val selectProgress = remember(item.id) { Animatable(if (isSelected) 1f else 0f) }
    LaunchedEffect(item.id, isSelected) {
        val target = if (isSelected) 1f else 0f
        if (selectProgress.targetValue != target) {
            if (animEnabled) {
                selectProgress.animateTo(target, tween(CherryMotion.FAST, easing = CherryMotion.MenuExit))
            } else {
                selectProgress.snapTo(target)
            }
        }
    }

    val baseBorderColor = when {
        isDragging -> palette.primary
        item.isPinned -> palette.primary.copy(alpha = 0.38f)
        else -> palette.border
    }
    val previewText = remember(item.id, item.content) { truncateCardPreview(item.content) }
    val relativeTimeText = remember(item.id, item.updatedAt) { formatRelativeTime(item.updatedAt) }
    val countLabel = remember(item.id, item.content, item.type, item.metadata, item.copyCount) {
        formatClipCountLabel(item)
    }

    val handleClick = remember(item, onCardClick) { { onCardClick(item) } }
    val handleLongClick = remember(item, onCardLongClick) { { onCardLongClick(item) } }
    val handleEdit = remember(item, onEditClip) { { onEditClip(item) } }
    val handleDelete = remember(item.id, onDeleteClip) { { onDeleteClip(item.id) } }
    val handleCut = remember(item, onCutClip) { { onCutClip(item) } }
    val handleTogglePin = remember(item.id, onTogglePin) { { onTogglePin(item.id) } }
    val handleQuickAction = remember(item, onQuickAction) { { onQuickAction(item) } }

    val latestOnDragStart = rememberUpdatedState(onDragStart)
    val latestOnDragDelta = rememberUpdatedState(onDragDelta)
    val latestOnDragEnd = rememberUpdatedState(onDragEnd)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                val ty = dragTranslationProvider?.invoke() ?: 0f
                if (isDragging || ty != 0f) {
                    translationY = ty
                    val s = if (isDragging) 1.018f else 1f
                    scaleX = s
                    scaleY = s
                }
            }
            .drawWithCache {
                val radiusPx = CherryDimens.Radius2Xl.toPx()
                val corner = CornerRadius(radiusPx, radiusPx)
                val normalStrokePx = if (isDragging) 1.6.dp.toPx() else 1.dp.toPx()
                val selectedStrokePx = 1.6.dp.toPx()
                onDrawBehind {
                    val t = selectProgress.value.coerceIn(0f, 1f)
                    val bg = if (t <= 0.001f) palette.card else lerp(palette.card, palette.primarySoft, t)
                    val bd = if (t <= 0.001f) baseBorderColor else lerp(baseBorderColor, palette.primary, t)
                    val strokePx = lerp(normalStrokePx, selectedStrokePx, t)
                    drawRoundRect(color = bg, cornerRadius = corner)
                    drawRoundRect(color = bd, cornerRadius = corner, style = Stroke(width = strokePx))
                }
            }
            .combinedClickable(
                interactionSource = null,
                indication = CherryPressDefaults.Card,
                onClick = handleClick,
                onLongClick = handleLongClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // 顶部动作栏：左（编辑 删除 复制 剪切）  右（置顶 拖动）
        if (isSelectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) palette.primary else palette.foregroundTertiary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isSelected) "已选中" else "点击选中",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) palette.primary else palette.mutedForeground
                )
                Spacer(Modifier.weight(1f))
                if (item.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = palette.brand,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CardHeaderIconButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "编辑",
                        tint = palette.mutedForeground,
                        containerColor = palette.secondary,
                        onClick = handleEdit
                    )
                    CardHeaderIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "删除",
                        tint = palette.destructive,
                        containerColor = palette.destructiveSoft,
                        onClick = handleDelete
                    )
                    CardHeaderIconButton(
                        icon = Icons.Rounded.ContentCopy,
                        contentDescription = "复制",
                        tint = palette.foreground,
                        containerColor = palette.secondary,
                        onClick = handleClick
                    )
                    CardHeaderIconButton(
                        icon = Icons.Rounded.ContentCut,
                        contentDescription = "剪切",
                        tint = palette.mutedForeground,
                        containerColor = palette.secondary,
                        onClick = handleCut
                    )
                }

                Spacer(Modifier.weight(1f))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CardHeaderIconButton(
                        icon = if (item.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (item.isPinned) "取消置顶" else "置顶",
                        tint = if (item.isPinned) palette.brand else palette.mutedForeground,
                        containerColor = if (item.isPinned) palette.brandSoft else palette.secondary,
                        onClick = handleTogglePin
                    )
                    // 拖动把手：独占按下与竖向拖拽事件流，消除与父卡片点击/长按及列表滚动的竞争
                    Box(
                        modifier = Modifier
                            .size(width = 34.dp, height = 30.dp)
                            .clip(CherryShapes.Lg)
                            .background(if (isDragging) palette.primarySoft else palette.secondary)
                            .then(
                                if (canReorder) {
                                    Modifier.pointerInput(item.id) {
                                        val touchSlopPx = 2.dp.toPx()
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            var started = false
                                            var pendingDy = 0f
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                if (change == null || !change.pressed) {
                                                    change?.consume()
                                                    break
                                                }
                                                val dy = change.positionChange().y
                                                if (dy != 0f) {
                                                    change.consume()
                                                    if (!started) {
                                                        pendingDy += dy
                                                        if (kotlin.math.abs(pendingDy) >= touchSlopPx) {
                                                            started = true
                                                            latestOnDragStart.value(item.id)
                                                            latestOnDragDelta.value(pendingDy)
                                                        }
                                                    } else {
                                                        latestOnDragDelta.value(dy)
                                                    }
                                                }
                                            }
                                            if (started) {
                                                latestOnDragEnd.value()
                                            }
                                        }
                                    }
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = "拖动排序",
                            tint = when {
                                isDragging -> palette.primary
                                canReorder -> palette.mutedForeground
                                else -> palette.foregroundTertiary
                            },
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (item.title.isNotBlank()) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
        }

        // 中部类型化富预览
        when (item.type) {
            ClipType.COLOR -> {
                val colorInt = remember(item.metadata) { ContentClassifier.colorHexToInt(item.metadata) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (palette.isDark) palette.surfaceElevated else palette.codeBlock,
                            CherryShapes.Lg
                        )
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(colorInt?.let { Color(it) } ?: palette.secondary, CircleShape)
                            .border(1.dp, palette.borderStrong, CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = item.metadata.ifBlank { previewText },
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                            color = palette.foreground
                        )
                        if (item.content != item.metadata) {
                            Text(
                                text = previewText,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            ClipType.OTP -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.metadata.isNotBlank()) {
                        val copyOtpClick = remember(item.metadata, onCopyOtp) { { onCopyOtp(item.metadata) } }
                        Row(
                            modifier = Modifier
                                .clip(CherryShapes.Lg)
                                .background(palette.tagGreen)
                                .border(1.dp, palette.primary.copy(alpha = 0.25f), CherryShapes.Lg)
                                .cherryPressFeedback(pressedAlpha = 0.72f, onClick = copyOtpClick)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = palette.tagGreenFg,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "复制验证码 ${item.metadata}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.tagGreenFg
                            )
                        }
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedForeground,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            ClipType.CODE -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (palette.isDark) palette.surfaceElevated else palette.codeBlock,
                            CherryShapes.Lg
                        )
                        .padding(10.dp)
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = palette.foreground,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            ClipType.IMAGE -> {
                ClipImageThumbnail(
                    imagePath = item.imagePath,
                    caption = previewText,
                    animEnabled = animEnabled
                )
            }

            ClipType.URL -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.tagBlueFg,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isSelectionMode) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CherryShapes.Pill)
                                .background(palette.tagBlue)
                                .cherryPressFeedback(pressedAlpha = 0.72f, onClick = handleQuickAction)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "打开链接",
                                    tint = palette.tagBlueFg,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "打开",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.tagBlueFg
                                )
                            }
                        }
                    }
                }
            }

            ClipType.PHONE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        color = palette.foreground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isSelectionMode) {
                        Box(
                            modifier = Modifier
                                .clip(CherryShapes.Pill)
                                .background(palette.tagGreen)
                                .cherryPressFeedback(pressedAlpha = 0.72f, onClick = handleQuickAction)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Phone,
                                    contentDescription = "拨号",
                                    tint = palette.tagGreenFg,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "拨打",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.tagGreenFg
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.foreground,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item.tags.forEach { tag ->
                    CherryTagBadge(
                        text = "#$tag",
                        bgColor = palette.secondary,
                        fgColor = palette.mutedForeground
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 底部元信息行：左（类型+时间）始终靠左、右（文本数）始终齐右
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClipTypeBadge(item.type)
                if (item.isSensitive) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "敏感内容",
                        tint = palette.tagAmberFg,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = relativeTimeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.foregroundTertiary,
                    maxLines = 1
                )
                if (item.metadata.isNotBlank() && item.type == ClipType.URL) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "· ${item.metadata}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.foregroundTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = countLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.foregroundTertiary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CardHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(width = 32.dp, height = 30.dp)
            .clip(CherryShapes.Lg)
            .background(containerColor)
            .cherryPressFeedback(pressedAlpha = 0.68f, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun ClipImageThumbnail(
    imagePath: String?,
    caption: String,
    animEnabled: Boolean
) {
    val palette = CherryTheme.palette
    val density = LocalDensity.current
    val reqWidthPx = remember(density) { with(density) { 360.dp.roundToPx() } }
    val reqHeightPx = remember(density) { with(density) { 150.dp.roundToPx() } }
    val cachedInitial = remember(imagePath, reqWidthPx, reqHeightPx) {
        imagePath?.let { ClipImageCache.getCached(it, reqWidthPx, reqHeightPx) }
    }
    val imageBitmap = produceState<ImageBitmap?>(initialValue = cachedInitial, key1 = imagePath, key2 = reqWidthPx) {
        if (value == null && imagePath != null) {
            value = ClipImageCache.loadSampled(imagePath, reqWidthPx, reqHeightPx)
        }
    }

    // 固定 150.dp 容器高度：避免异步图片加载完成瞬间高度突变导致 LazyColumn 列表跳动
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(CherryShapes.Lg)
            .background(if (palette.isDark) palette.surfaceElevated else palette.codeBlock)
            .border(1.dp, palette.borderSubtle, CherryShapes.Lg),
        contentAlignment = Alignment.Center
    ) {
        val bmp = imageBitmap.value
        if (bmp != null) {
            val fadeAlpha = remember(imagePath, cachedInitial != null) {
                Animatable(if (cachedInitial != null || !animEnabled) 1f else 0f)
            }
            LaunchedEffect(bmp) {
                if (fadeAlpha.value < 1f) {
                    fadeAlpha.animateTo(1f, tween(CherryMotion.FAST))
                }
            }
            Image(
                bitmap = bmp,
                contentDescription = caption,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .graphicsLayer { alpha = fadeAlpha.value }
            )
        } else {
            Text(
                text = caption.ifBlank { "正在加载图片…" },
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedForeground
            )
        }
    }
}

private val shortDateFormat = ThreadLocal.withInitial {
    SimpleDateFormat("MM/dd HH:mm", Locale.getDefault())
}

fun formatRelativeTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L}分钟前"
        diff < 86_400_000L -> "${diff / 3_600_000L}小时前"
        diff < 7 * 86_400_000L -> "${diff / 86_400_000L}天前"
        else -> shortDateFormat.get()?.format(Date(timestamp)).orEmpty()
    }
}
