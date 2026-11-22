package com.cherryclip.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cherryclip.app.BuildConfig
import com.cherryclip.app.model.AppSettings
import com.cherryclip.app.model.ThemeMode
import com.cherryclip.app.ui.components.CherryPageHeader
import com.cherryclip.app.ui.components.LocalAnimatorsEnabled
import com.cherryclip.app.ui.components.CherrySectionDivider
import com.cherryclip.app.ui.components.CherrySectionGroup
import com.cherryclip.app.ui.components.CherrySectionRow
import com.cherryclip.app.ui.components.CherrySectionSwitchRow
import com.cherryclip.app.ui.components.CherrySegmentedTabs
import com.cherryclip.app.ui.components.cherryPressFeedback
import com.cherryclip.app.ui.theme.CherryDimens
import com.cherryclip.app.ui.theme.CherryShapes
import com.cherryclip.app.ui.theme.CherryTheme

private val historyLimitOptions = listOf(100 to "100条", 500 to "500条", 1000 to "1000条", 0 to "不限")

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isWideRail: Boolean,
    clipCount: Int,
    reselectSignal: Int,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onToggleForegroundService: (Boolean) -> Unit,
    onSetPinLock: (String?) -> Unit,
    onLockNow: () -> Unit,
    onClearUnpinned: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val palette = CherryTheme.palette
    val animationsEnabled = LocalAnimatorsEnabled.current
    var showPinDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val themeTabItems = remember {
        ThemeMode.entries.map { it to it.label }
    }

    LaunchedEffect(reselectSignal) {
        if (reselectSignal > 0 && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
            if (animationsEnabled) listState.animateScrollToItem(0) else listState.scrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .let { if (isWideRail) it.navigationBarsPadding() else it }
    ) {
        CherryPageHeader(title = "设置", badge = "v${BuildConfig.VERSION_NAME}")
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "appearance", contentType = "settings-group") {
                CherrySectionGroup(title = "外观主题") {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text("色彩模式", style = MaterialTheme.typography.titleSmall, color = palette.foreground)
                        Spacer(Modifier.height(10.dp))
                        CherrySegmentedTabs(
                            items = themeTabItems,
                            selected = settings.themeMode,
                            onSelect = { mode -> onUpdateSettings { it.copy(themeMode = mode) } }
                        )
                    }
                    CherrySectionDivider(rowIndexBefore = 0, hasLeadingIcon = false)
                    CherrySectionSwitchRow(
                        rowIndex = 1,
                        icon = Icons.Rounded.Vibration,
                        title = "复制触感反馈",
                        subtitle = "点击复制、导航切换或同步时提供轻柔震动反馈",
                        checked = settings.hapticFeedback,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(hapticFeedback = v) } }
                    )
                }
            }

            item(key = "capture", contentType = "settings-group") {
                CherrySectionGroup(title = "剪贴板采集") {
                    CherrySectionSwitchRow(
                        rowIndex = 0,
                        icon = Icons.Rounded.Sync,
                        title = "切回应用自动同步",
                        subtitle = "打开或回到 CherryClip 时自动读取最新剪贴板",
                        checked = settings.autoCaptureOnFocus,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoCaptureOnFocus = v) } }
                    )
                    CherrySectionDivider(rowIndexBefore = 0)
                    CherrySectionSwitchRow(
                        rowIndex = 1,
                        icon = Icons.Rounded.NotificationsActive,
                        title = "常驻快捷通知栏",
                        subtitle = "在通知栏保留快捷入口，下拉随时同步/粘贴",
                        checked = settings.foregroundServiceEnabled,
                        onCheckedChange = onToggleForegroundService
                    )
                    CherrySectionDivider(rowIndexBefore = 1)
                    CherrySectionSwitchRow(
                        rowIndex = 2,
                        icon = Icons.Rounded.AutoDelete,
                        title = "自动去重并置顶时间",
                        subtitle = "重复复制相同内容时不产生多余卡片",
                        checked = settings.deduplicateClips,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(deduplicateClips = v) } }
                    )
                    CherrySectionDivider(rowIndexBefore = 2)
                    CherrySectionSwitchRow(
                        rowIndex = 3,
                        icon = Icons.Rounded.PrivacyTip,
                        title = "自动跳过敏感文本",
                        subtitle = "自动采集时跳过包含密钥、密码或银行卡号的内容",
                        checked = settings.ignoreSensitiveClips,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(ignoreSensitiveClips = v) } }
                    )
                }
            }

            item(key = "privacy-storage", contentType = "settings-group") {
                CherrySectionGroup(title = "隐私锁与存储") {
                    CherrySectionRow(
                        rowIndex = 0,
                        icon = Icons.Rounded.Lock,
                        title = "PIN 应用锁",
                        subtitle = if (settings.pinLockHash != null) "已启用 · 点击修改或关闭" else "未设置 · 保护你的历史隐私",
                        onClick = { showPinDialog = true }
                    )
                    var nextIndex = 1
                    if (settings.pinLockHash != null) {
                        CherrySectionDivider(rowIndexBefore = 0)
                        CherrySectionRow(
                            rowIndex = nextIndex,
                            icon = Icons.Rounded.Lock,
                            title = "立即锁定",
                            subtitle = "切换到锁屏界面",
                            onClick = onLockNow
                        )
                        nextIndex++
                    }
                    CherrySectionDivider(rowIndexBefore = nextIndex - 1)
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text("保留历史上限", style = MaterialTheme.typography.titleSmall, color = palette.foreground)
                        Spacer(Modifier.height(3.dp))
                        Text("置顶项目不受上限限制（当前共 $clipCount 条记录）", style = MaterialTheme.typography.bodySmall, color = palette.mutedForeground)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            historyLimitOptions.forEach { (limit, label) ->
                                val active = settings.maxHistoryCount == limit
                                Box(
                                    modifier = Modifier
                                        .clip(CherryShapes.Pill)
                                        .background(if (active) palette.primary else palette.secondary)
                                        .cherryPressFeedback(pressedAlpha = 0.72f) {
                                            onUpdateSettings { it.copy(maxHistoryCount = limit) }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) palette.primaryForeground else palette.foreground
                                    )
                                }
                            }
                        }
                    }
                    CherrySectionDivider(rowIndexBefore = nextIndex, hasLeadingIcon = false)
                    CherrySectionRow(
                        rowIndex = nextIndex + 1,
                        icon = Icons.Rounded.DeleteSweep,
                        title = "清空未置顶记录",
                        subtitle = "保留置顶内容，清理其余临时历史",
                        tint = palette.destructive,
                        iconTint = palette.destructive,
                        onClick = { showClearConfirm = true }
                    )
                }
            }

            item(key = "backup", contentType = "settings-group") {
                CherrySectionGroup(title = "备份与迁移") {
                    CherrySectionRow(
                        rowIndex = 0,
                        icon = Icons.Rounded.Upload,
                        title = "导出 JSON 备份",
                        subtitle = "导出全部 $clipCount 条剪贴记录",
                        onClick = onExportBackup
                    )
                    CherrySectionDivider(rowIndexBefore = 0)
                    CherrySectionRow(
                        rowIndex = 1,
                        icon = Icons.Rounded.Download,
                        title = "从 JSON 备份恢复",
                        subtitle = "合并导入之前导出的剪贴记录",
                        onClick = onImportBackup
                    )
                }
            }

            item(key = "capture-tips", contentType = "settings-group") {
                CherrySectionGroup(title = "系统级快捷采集技巧 (Android 10+)") {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("无需 Root，三种方式随处采集", style = MaterialTheme.typography.titleSmall, color = palette.foreground)
                        }
                        Text(
                            text = "1. 选词即存：在任意 App 长按选中文字，在弹出菜单点「存入 CherryClip」。\n" +
                                "2. 快捷瓷贴：下拉系统控制中心，添加「CherryClip」磁贴，随时呼出浮窗并同步。\n" +
                                "3. 系统分享：分享图片或文本到 CherryClip，直接永久归档。",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedForeground
                        )
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = palette.card,
            title = { Text(if (settings.pinLockHash != null) "修改或关闭 PIN 锁" else "设置 PIN 锁", color = palette.foreground) },
            text = {
                Column {
                    Text("输入 4~8 位数字 PIN 码；留空并确定可关闭锁定。", style = MaterialTheme.typography.bodySmall, color = palette.mutedForeground)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 8 && it.all { ch -> ch.isDigit() }) pinInput = it },
                        label = { Text("PIN 码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pinInput.isBlank()) {
                            onSetPinLock(null)
                            showPinDialog = false
                        } else if (pinInput.length >= 4) {
                            onSetPinLock(pinInput)
                            showPinDialog = false
                        }
                    }
                ) {
                    Text("确定", color = palette.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("取消", color = palette.mutedForeground)
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = palette.card,
            title = { Text("清空未置顶记录？", color = palette.foreground) },
            text = { Text("置顶的记录会完整保留，其余历史记录将被永久删除。", style = MaterialTheme.typography.bodyMedium, color = palette.mutedForeground) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearUnpinned()
                        showClearConfirm = false
                    }
                ) {
                    Text("确认清空", color = palette.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("取消", color = palette.mutedForeground)
                }
            }
        )
    }
}
