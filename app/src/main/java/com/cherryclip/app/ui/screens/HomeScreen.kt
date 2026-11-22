package com.cherryclip.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cherryclip.app.model.ClipFilter
import com.cherryclip.app.model.ClipItem
import com.cherryclip.app.model.ClipType
import com.cherryclip.app.ui.components.CherryEmptyState
import com.cherryclip.app.ui.components.CherryFilterDropdown
import com.cherryclip.app.ui.components.CherryHeaderAction
import com.cherryclip.app.ui.components.CherryMotion
import com.cherryclip.app.ui.components.CherryPageHeader
import com.cherryclip.app.ui.components.CherrySearchPill
import com.cherryclip.app.ui.components.ClipCard
import com.cherryclip.app.ui.components.LocalAnimatorsEnabled
import com.cherryclip.app.ui.components.cherryPressFeedback
import com.cherryclip.app.ui.theme.CherryDimens
import com.cherryclip.app.ui.theme.CherryShapes
import com.cherryclip.app.ui.theme.CherryTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.EnumMap

@Immutable
internal data class HomeClipSnapshot(
    val filterCounts: Map<ClipFilter, Int>,
    val allTags: List<String>
)

/**
 * 单遍遍历统计筛选数量与全量去重标签，将原有 9 遍全表扫描降为 O(N) 单趟计算。
 */
internal fun buildHomeClipSnapshot(clips: List<ClipItem>): HomeClipSnapshot {
    val typeCounts = EnumMap<ClipType, Int>(ClipType::class.java)
    var pinnedCount = 0
    val tagSet = sortedSetOf<String>()

    clips.forEach { item ->
        if (item.isPinned) pinnedCount++
        typeCounts[item.type] = (typeCounts[item.type] ?: 0) + 1
        item.tags.forEach { tag -> tagSet.add(tag) }
    }

    val counts = EnumMap<ClipFilter, Int>(ClipFilter::class.java)
    ClipFilter.entries.forEach { filter ->
        counts[filter] = when (filter) {
            ClipFilter.ALL -> clips.size
            ClipFilter.PINNED -> pinnedCount
            else -> typeCounts[filter.type] ?: 0
        }
    }
    return HomeClipSnapshot(
        filterCounts = counts,
        allTags = tagSet.toList()
    )
}

@Composable
fun HomeScreen(
    clips: List<ClipItem>,
    isWideRail: Boolean,
    reselectSignal: Int,
    onSelectionModeChange: (Boolean) -> Unit,
    onSyncClipboard: () -> Unit,
    onCreateNew: () -> Unit,
    onCopyClip: (ClipItem) -> Unit,
    onCopyText: (String) -> Unit,
    onQuickAction: (ClipItem) -> Unit,
    onEditClip: (ClipItem) -> Unit,
    onDeleteClip: (String) -> Unit,
    onCutClip: (ClipItem) -> Unit,
    onTogglePin: (String) -> Unit,
    onReorderClips: (List<String>) -> Unit,
    onBatchPin: (Set<String>, Boolean) -> Unit,
    onBatchDelete: (Set<String>) -> Unit,
    onBatchAddTag: (Set<String>, String) -> Unit,
    onOpenMergeSheet: (List<ClipItem>) -> Unit
) {
    val palette = CherryTheme.palette
    val animEnabled = LocalAnimatorsEnabled.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(ClipFilter.ALL) }
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var showBatchTagDialog by remember { mutableStateOf(false) }

    // 自由拖拽状态：dragOffsetY 通过 FloatState 读取，拖拽像素变化期间零 ClipCard 重组
    var draggedItemId by remember { mutableStateOf<String?>(null) }
    val dragOffsetY = remember { mutableFloatStateOf(0f) }
    var activeOrderIds by remember { mutableStateOf<List<String>?>(null) }

    val listState = rememberLazyListState()

    LaunchedEffect(searchQuery) {
        if (searchQuery.isEmpty()) {
            debouncedQuery = ""
        } else {
            delay(70)
            debouncedQuery = searchQuery
        }
    }

    val isSelectionMode by remember { derivedStateOf { selectedIds.isNotEmpty() } }
    LaunchedEffect(isSelectionMode) {
        onSelectionModeChange(isSelectionMode)
    }
    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }
    LaunchedEffect(reselectSignal) {
        if (reselectSignal > 0 && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
            if (!animEnabled) {
                listState.scrollToItem(0)
            } else {
                if (listState.firstVisibleItemIndex > 10) listState.scrollToItem(10)
                listState.animateScrollToItem(0)
            }
        }
    }

    val snapshot by produceState(HomeClipSnapshot(emptyMap(), emptyList()), clips) {
        value = withContext(Dispatchers.Default) { buildHomeClipSnapshot(clips) }
    }
    val filterCounts = snapshot.filterCounts
    val allTags = snapshot.allTags
    val query = debouncedQuery.trim()
    val filter = selectedFilter
    val tag = selectedTag
    val matchingClips by produceState<List<ClipItem>>(emptyList(), clips, query, filter, tag) {
        value = if (query.isEmpty() && filter == ClipFilter.ALL && tag == null) {
            clips
        } else {
            withContext(Dispatchers.Default) {
                clips.filterIndexed { index, item ->
                    if (index % 64 == 0) ensureActive()
                    val matchesFilter = when (filter) {
                        ClipFilter.ALL -> true
                        ClipFilter.PINNED -> item.isPinned
                        else -> item.type == filter.type
                    }
                    matchesFilter && (tag == null || tag in item.tags) && (
                        query.isEmpty() ||
                            item.title.contains(query, ignoreCase = true) ||
                            item.metadata.contains(query, ignoreCase = true) ||
                            item.content.contains(query, ignoreCase = true) ||
                            item.tags.any { it.contains(query, ignoreCase = true) }
                        )
                }
            }
        }
    }
    val unfiltered = query.isEmpty() && filter == ClipFilter.ALL && tag == null
    val baseClips = if (unfiltered) clips else matchingClips

    // 当 Repository 落库新顺序回来且非拖拽态时，释放本地瞬时重排覆盖；避免 IO 提交完成前出现一帧回弹闪烁
    LaunchedEffect(clips, draggedItemId) {
        if (draggedItemId == null && activeOrderIds != null) {
            val order = activeOrderIds
            val currentIds = baseClips.map { it.id }
            if (order != null && order != currentIds) {
                delay(220)
            }
            if (draggedItemId == null) {
                activeOrderIds = null
            }
        }
    }

    val displayedClips = remember(baseClips, activeOrderIds) {
        val order = activeOrderIds
        if (order == null) {
            baseClips
        } else {
            val map = baseClips.associateBy { it.id }
            val arranged = order.mapNotNull { map[it] }
            val seen = arranged.mapTo(HashSet(arranged.size)) { it.id }
            arranged + baseClips.filter { it.id !in seen }
        }
    }

    val latestDisplayedClips by rememberUpdatedState(displayedClips)
    val latestIsSelectionMode by rememberUpdatedState(isSelectionMode)
    val latestOnCopyClip by rememberUpdatedState(onCopyClip)
    val latestOnReorderClips by rememberUpdatedState(onReorderClips)

    fun evaluateDragSwap() {
        val activeId = draggedItemId ?: return
        val order = activeOrderIds ?: return
        val currentList = latestDisplayedClips
        val itemMap = currentList.associateBy { it.id }
        val draggedClip = itemMap[activeId] ?: return
        val visibleItems = listState.layoutInfo.visibleItemsInfo
        val draggedInfo = visibleItems.firstOrNull { it.key == activeId } ?: return
        val draggedIndex = order.indexOf(activeId)
        if (draggedIndex == -1) return

        val draggedTop = draggedInfo.offset + dragOffsetY.floatValue
        val draggedCenter = draggedTop + draggedInfo.size / 2f

        val targetInfo = visibleItems.firstOrNull { info ->
            val targetId = info.key as? String ?: return@firstOrNull false
            if (targetId == activeId) return@firstOrNull false
            val targetClip = itemMap[targetId] ?: return@firstOrNull false
            if (targetClip.isPinned != draggedClip.isPinned) return@firstOrNull false
            val targetIndex = order.indexOf(targetId)
            if (targetIndex == -1) return@firstOrNull false
            if (targetIndex > draggedIndex) {
                draggedCenter > info.offset + info.size / 2f
            } else {
                draggedCenter < info.offset + info.size / 2f
            }
        } ?: return

        val targetId = targetInfo.key as String
        val targetIndex = order.indexOf(targetId)
        if (targetIndex == -1 || targetIndex == draggedIndex) return

        val prevFirstIndex = listState.firstVisibleItemIndex
        val prevFirstOffset = listState.firstVisibleItemScrollOffset
        val next = order.toMutableList()
        val moved = next.removeAt(draggedIndex)
        next.add(targetIndex, moved)
        activeOrderIds = next

        val shift = if (targetIndex > draggedIndex) {
            (targetInfo.offset + targetInfo.size) - (draggedInfo.offset + draggedInfo.size)
        } else {
            targetInfo.offset - draggedInfo.offset
        }
        dragOffsetY.floatValue -= shift.toFloat()

        // 防止顶端 item 交换时 LazyColumn 自动锚定原 key 导致视口整体下移
        if (draggedIndex == prevFirstIndex || targetIndex == prevFirstIndex) {
            listState.requestScrollToItem(prevFirstIndex, prevFirstOffset)
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    // 拖动靠近列表上下边缘时平滑自动滚屏
    val edgeThresholdPx = remember(density) { with(density) { 72.dp.toPx() } }
    val maxAutoScrollPx = remember(density) { with(density) { 10.dp.toPx() } }
    LaunchedEffect(draggedItemId) {
        val activeId = draggedItemId ?: return@LaunchedEffect
        while (isActive && draggedItemId == activeId) {
            val layoutInfo = listState.layoutInfo
            val draggedInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeId }
            if (draggedInfo != null) {
                val top = draggedInfo.offset + dragOffsetY.floatValue
                val bottom = top + draggedInfo.size
                val topEdge = layoutInfo.viewportStartOffset.toFloat()
                val bottomEdge = layoutInfo.viewportEndOffset.toFloat()
                val scrollStep = when {
                    bottom > bottomEdge - edgeThresholdPx && listState.canScrollForward -> {
                        val factor = ((bottom - (bottomEdge - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0.2f, 1f)
                        maxAutoScrollPx * factor
                    }
                    top < topEdge + edgeThresholdPx && listState.canScrollBackward -> {
                        val factor = (((topEdge + edgeThresholdPx) - top) / edgeThresholdPx).coerceIn(0.2f, 1f)
                        -maxAutoScrollPx * factor
                    }
                    else -> 0f
                }
                if (scrollStep != 0f) {
                    val consumed = listState.scrollBy(scrollStep)
                    if (consumed != 0f) {
                        dragOffsetY.floatValue += consumed
                        evaluateDragSwap()
                    }
                }
            }
            delay(16)
        }
    }

    val handleCardClick = remember {
        { item: ClipItem ->
            if (latestIsSelectionMode) {
                selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
            } else {
                latestOnCopyClip(item)
            }
        }
    }
    val handleCardLongClick = remember {
        { item: ClipItem ->
            selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
        }
    }
    val handleDragStart = remember {
        { id: String ->
            draggedItemId = id
            dragOffsetY.floatValue = 0f
            activeOrderIds = latestDisplayedClips.map { it.id }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val handleDragDelta = remember {
        { delta: Float ->
            if (draggedItemId != null) {
                dragOffsetY.floatValue += delta
                evaluateDragSwap()
            }
        }
    }
    val handleDragEnd = remember {
        {
            val finalIds = activeOrderIds
            draggedItemId = null
            dragOffsetY.floatValue = 0f
            if (finalIds != null) {
                latestOnReorderClips(finalIds)
            }
        }
    }
    val dragTranslationProvider = remember { { dragOffsetY.floatValue } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 56dp 精简顶栏：按图 1 保留品牌、标题、数量徽标与单一绿色「新建」主操作按钮
            if (isSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CherryDimens.HeaderHeight)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { selectedIds = emptySet() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "取消多选", tint = palette.foreground)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "已选 ${selectedIds.size} 项",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.foreground
                    )
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .clip(CherryShapes.Pill)
                            .background(palette.secondary)
                            .cherryPressFeedback(pressedAlpha = 0.72f) {
                                selectedIds = if (selectedIds.size == displayedClips.size) emptySet()
                                else displayedClips.map { it.id }.toSet()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = palette.foreground, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (selectedIds.size == displayedClips.size && displayedClips.isNotEmpty()) "取消全选" else "全选",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.foreground
                        )
                    }
                }
            } else {
                CherryPageHeader(
                    title = "剪贴板",
                    badge = displayedClips.size.toString().takeIf { clips.isNotEmpty() },
                    brandMark = true
                ) {
                    CherryHeaderAction(Icons.Rounded.Add, "新建记录", primary = true, onClick = onCreateNew)
                }
            }

            // 固定搜索胶囊 + 锚定下拉筛选菜单
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CherrySearchPill(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    modifier = Modifier.weight(1f)
                )
                CherryFilterDropdown(
                    selected = selectedFilter,
                    counts = filterCounts,
                    onSelect = { selectedFilter = it },
                    onNewClip = onCreateNew
                )
            }

            // 惰性水平标签条
            if (allTags.isNotEmpty() || selectedFilter != ClipFilter.ALL) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedFilter != ClipFilter.ALL) {
                        item(key = "__active_filter__", contentType = "filter-chip") {
                            Row(
                                modifier = Modifier
                                    .clip(CherryShapes.Pill)
                                    .background(palette.primarySoft)
                                    .border(1.dp, palette.primary.copy(alpha = 0.35f), CherryShapes.Pill)
                                    .cherryPressFeedback(pressedAlpha = 0.72f) { selectedFilter = ClipFilter.ALL }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedFilter.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "清除筛选",
                                    tint = palette.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    items(allTags, key = { it }, contentType = { "tag-chip" }) { tagItem ->
                        val active = selectedTag == tagItem
                        Box(
                            modifier = Modifier
                                .clip(CherryShapes.Pill)
                                .background(if (active) palette.brandSoft else palette.secondary)
                                .border(
                                    1.dp,
                                    if (active) palette.brand.copy(alpha = 0.4f) else palette.borderSubtle,
                                    CherryShapes.Pill
                                )
                                .cherryPressFeedback(pressedAlpha = 0.72f) {
                                    selectedTag = if (active) null else tagItem
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "#$tagItem",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) palette.brand else palette.mutedForeground
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Box(modifier = Modifier.weight(1f)) {
                if (displayedClips.isEmpty()) {
                    CherryEmptyState(
                        icon = Icons.Rounded.ContentPasteGo,
                        title = if (searchQuery.isBlank() && selectedFilter == ClipFilter.ALL && selectedTag == null) "暂无剪贴记录" else "没有找到匹配项",
                        subtitle = "切回应用时自动采集系统剪贴板，也可点右上角「+」或通过系统分享保存",
                        actionLabel = "立即同步系统剪贴板",
                        onAction = onSyncClipboard
                    )
                } else {
                    val bottomInsetPadding = when {
                        isSelectionMode -> 96.dp
                        isWideRail -> 24.dp
                        else -> 16.dp
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = draggedItemId == null,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomInsetPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = displayedClips,
                            key = { it.id },
                            contentType = { it.type }
                        ) { item ->
                            val isSelected = item.id in selectedIds
                            val isDragging = item.id == draggedItemId
                            ClipCard(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = null,
                                    fadeOutSpec = null,
                                    placementSpec = if (animEnabled && !isDragging && (unfiltered || activeOrderIds != null)) {
                                        CherryMotion.ListPlacement
                                    } else null
                                ),
                                item = item,
                                isSelectionMode = isSelectionMode,
                                isSelected = isSelected,
                                isDragging = isDragging,
                                canReorder = !isSelectionMode,
                                dragTranslationProvider = if (isDragging) dragTranslationProvider else null,
                                onCardClick = handleCardClick,
                                onCardLongClick = handleCardLongClick,
                                onCopyOtp = onCopyText,
                                onQuickAction = onQuickAction,
                                onEditClip = onEditClip,
                                onDeleteClip = onDeleteClip,
                                onCutClip = onCutClip,
                                onTogglePin = onTogglePin,
                                onDragStart = handleDragStart,
                                onDragDelta = handleDragDelta,
                                onDragEnd = handleDragEnd
                            )
                        }
                    }
                }
            }
        }

        // 多选上下文底部操作栏
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = if (animEnabled) {
                slideInVertically(tween(CherryMotion.FAST, easing = CherryMotion.MenuExit)) { it } +
                    fadeIn(tween(CherryMotion.FAST))
            } else fadeIn(snap()),
            exit = if (animEnabled) {
                slideOutVertically(tween(150)) { it } + fadeOut(tween(150))
            } else fadeOut(snap()),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.card)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(thickness = 1.dp, color = palette.borderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CherryDimens.NavBarHeight)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectionBottomAction(
                        icon = Icons.AutoMirrored.Rounded.MergeType,
                        label = "合并",
                        tint = palette.primary,
                        onClick = {
                            val chosen = clips.filter { it.id in selectedIds }
                            onOpenMergeSheet(chosen)
                            selectedIds = emptySet()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SelectionBottomAction(
                        icon = Icons.AutoMirrored.Rounded.Label,
                        label = "标签",
                        tint = palette.foreground,
                        onClick = { showBatchTagDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    SelectionBottomAction(
                        icon = Icons.Rounded.PushPin,
                        label = "置顶",
                        tint = palette.foreground,
                        onClick = {
                            onBatchPin(selectedIds, true)
                            selectedIds = emptySet()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SelectionBottomAction(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "删除",
                        tint = palette.destructive,
                        onClick = {
                            onBatchDelete(selectedIds)
                            selectedIds = emptySet()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showBatchTagDialog) {
        var tagInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBatchTagDialog = false },
            containerColor = palette.card,
            title = { Text("批量添加标签", color = palette.foreground) },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text("标签名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onBatchAddTag(selectedIds, tagInput)
                        selectedIds = emptySet()
                        showBatchTagDialog = false
                    }
                ) {
                    Text("确定", color = palette.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchTagDialog = false }) {
                    Text("取消", color = palette.mutedForeground)
                }
            }
        )
    }
}

@Composable
private fun SelectionBottomAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(CherryShapes.Xl)
            .cherryPressFeedback(pressedAlpha = 0.68f, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}
