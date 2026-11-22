package com.cherryclip.app

import android.Manifest
import android.animation.ValueAnimator
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.animation.PathInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.cherryclip.app.clipboard.ClipboardHelper
import com.cherryclip.app.clipboard.ClipboardMonitorService
import com.cherryclip.app.data.ClipRepository
import com.cherryclip.app.model.AppSettings
import com.cherryclip.app.model.ClipItem
import com.cherryclip.app.model.ClipType
import com.cherryclip.app.model.MainTab
import com.cherryclip.app.ui.components.CherryAdaptiveNavScaffold
import com.cherryclip.app.ui.components.CherryPageHost
import com.cherryclip.app.ui.components.CherryToastCapsule
import com.cherryclip.app.ui.components.ClipDetailAndToolboxSheet
import com.cherryclip.app.ui.components.MergeCopySheet
import com.cherryclip.app.ui.components.NewClipSheet
import com.cherryclip.app.ui.components.QrCodeSheet
import com.cherryclip.app.ui.screens.AppLockScreen
import com.cherryclip.app.ui.screens.HomeScreen
import com.cherryclip.app.ui.screens.SettingsScreen
import com.cherryclip.app.ui.theme.CherryClipTheme
import com.cherryclip.app.ui.theme.CherryTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var repository: ClipRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        val launchTime = SystemClock.uptimeMillis()
        val splash = if (savedInstanceState == null) installSplashScreen() else {
            setTheme(R.style.Theme_CherryClip)
            null
        }
        super.onCreate(savedInstanceState)
        splash?.setKeepOnScreenCondition {
            ValueAnimator.areAnimatorsEnabled() && SystemClock.uptimeMillis() - launchTime < 500L
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            splash?.setOnExitAnimationListener { provider ->
                if (!ValueAnimator.areAnimatorsEnabled()) {
                    provider.remove()
                } else {
                    val content = findViewById<View>(android.R.id.content)
                    content.translationY = 16f * resources.displayMetrics.density
                    content.animate().translationY(0f).setDuration(400L)
                        .setInterpolator(PathInterpolator(0f, 0f, 0.2f, 1f)).start()
                    provider.view.animate().alpha(0f).setDuration(400L)
                        .setInterpolator(PathInterpolator(0.4f, 0f, 0.2f, 1f))
                        .withEndAction { provider.remove(); content.translationY = 0f }.start()
                }
            }
        }
        enableEdgeToEdge()
        repository = (application as CherryClipApp).repository

        if (repository.settings.value.foregroundServiceEnabled) {
            ClipboardMonitorService.start(this)
        }

        setContent {
            CherryClipRoot(
                repository = repository,
                onSyncClipboardNow = { syncClipboardNow(silentIfUnchanged = false) },
                onMarkClipboardHandled = { text ->
                    repository.markClipboardTextHandled(
                        rawText = text,
                        clipTimestamp = ClipboardHelper.currentClipboardTimestamp(this)
                    )
                }
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && repository.settings.value.autoCaptureOnFocus) {
            syncClipboardNow(silentIfUnchanged = true)
        }
    }

    private fun syncClipboardNow(silentIfUnchanged: Boolean): Boolean {
        val result = ClipboardHelper.readCurrentClipboard(this)
        var captured = false
        when (result) {
            is ClipboardHelper.ClipboardReadResult.Text -> {
                if (!silentIfUnchanged || !repository.shouldSkipAutoCapture(result.value, result.timestamp)) {
                    repository.markClipboardTextHandled(result.value, result.timestamp)
                    captured = true
                    lifecycleScope.launch(Dispatchers.IO) {
                        repository.addTextClip(result.value, fromAutoCapture = silentIfUnchanged)
                    }
                }
            }
            is ClipboardHelper.ClipboardReadResult.ImageUri -> {
                if (!silentIfUnchanged || !ClipboardHelper.isOwnFileProviderUri(this, result.uri)) {
                    captured = true
                    lifecycleScope.launch(Dispatchers.IO) {
                        repository.addImageClip(result.uri)
                    }
                }
            }
            ClipboardHelper.ClipboardReadResult.Empty -> Unit
        }
        return captured
    }
}

@Composable
private fun CherryClipRoot(
    repository: ClipRepository,
    onSyncClipboardNow: () -> Boolean,
    onMarkClipboardHandled: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val settings by repository.settings.collectAsState()
    val isLocked by repository.isLocked.collectAsState()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HISTORY) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var historyReselectToken by remember { mutableIntStateOf(0) }
    var settingsReselectToken by remember { mutableIntStateOf(0) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    var detailClip by remember { mutableStateOf<ClipItem?>(null) }
    var showNewClipSheet by remember { mutableStateOf(false) }
    var mergeTargets by remember { mutableStateOf<List<ClipItem>?>(null) }
    var qrContent by remember { mutableStateOf<String?>(null) }

    val showToast = remember { { msg: String -> toastMessage = msg } }
    val triggerHaptic = remember(haptic) {
        {
            if (repository.settings.value.hapticFeedback) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2200)
            toastMessage = null
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = repository.exportBackupJsonAsync()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                }.onSuccess {
                    showToast("已导出备份文件")
                }.onFailure {
                    showToast("导出失败: ${it.message}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readRes = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: throw IllegalStateException("无法读取文件")
                    }
                }
                readRes.onSuccess { json ->
                    repository.importBackupJson(json)
                        .onSuccess { (c, _) -> showToast("已恢复 $c 条剪贴记录") }
                        .onFailure { showToast("恢复失败：文件格式无效") }
                }.onFailure {
                    showToast("读取文件失败")
                }
            }
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            repository.updateSettings { it.copy(foregroundServiceEnabled = true) }
            ClipboardMonitorService.start(context)
            showToast("已开启常驻快捷通知栏")
        } else {
            showToast("需要通知权限以常驻快捷面板")
        }
    }

    CherryClipTheme(themeMode = settings.themeMode) {
        val palette = CherryTheme.palette

        if (isLocked) {
            AppLockScreen(
                onVerifyPin = { pin ->
                    val ok = repository.verifyPinAndUnlock(pin)
                    if (ok) triggerHaptic()
                    ok
                }
            )
            return@CherryClipTheme
        }

        val onSelectTab = remember(triggerHaptic) {
            { nextTab: MainTab ->
                triggerHaptic()
                isSelectionMode = false
                currentTab = nextTab
            }
        }
        val onReselectTab = remember<(MainTab) -> Unit>(triggerHaptic) {
            { tab ->
                triggerHaptic()
                when (tab) {
                    MainTab.HISTORY -> historyReselectToken++
                    MainTab.SETTINGS -> settingsReselectToken++
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
        ) {
            BackHandler(enabled = currentTab != MainTab.HISTORY) {
                currentTab = MainTab.HISTORY
            }

            CherryAdaptiveNavScaffold(
                currentTab = currentTab,
                navVisible = !(currentTab == MainTab.HISTORY && isSelectionMode),
                historyReselectToken = historyReselectToken,
                settingsReselectToken = settingsReselectToken,
                onSelectTab = onSelectTab,
                onReselectTab = onReselectTab
            ) { isWideRail ->
                CherryPageHost(
                    selected = currentTab,
                    isWideRail = isWideRail
                ) { displayedTab ->
                    when (displayedTab) {
                        MainTab.HISTORY -> HomeRoute(
                            repository = repository,
                            isWideRail = isWideRail,
                            reselectSignal = historyReselectToken,
                            onSelectionModeChange = { isSelectionMode = it },
                            onSyncClipboardNow = onSyncClipboardNow,
                            onMarkClipboardHandled = onMarkClipboardHandled,
                            onCreateNew = { showNewClipSheet = true },
                            onOpenDetail = { detailClip = it },
                            onOpenMergeSheet = { mergeTargets = it },
                            onShowToast = showToast,
                            onTriggerHaptic = triggerHaptic
                        )

                        MainTab.SETTINGS -> SettingsRoute(
                            repository = repository,
                            settings = settings,
                            isWideRail = isWideRail,
                            reselectSignal = settingsReselectToken,
                            onToggleForegroundService = { enable ->
                                if (enable) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        repository.updateSettings { it.copy(foregroundServiceEnabled = true) }
                                        ClipboardMonitorService.start(context)
                                        showToast("已开启常驻快捷通知栏")
                                    }
                                } else {
                                    repository.updateSettings { it.copy(foregroundServiceEnabled = false) }
                                    ClipboardMonitorService.stop(context)
                                    showToast("已关闭常驻通知栏")
                                }
                            },
                            onExportBackup = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                exportLauncher.launch("cherryclip_backup_$stamp.json")
                            },
                            onImportBackup = {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onShowToast = showToast
                        )
                    }
                }
            }

            CherryToastCapsule(
                message = toastMessage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 86.dp)
            )
        }

        // Modal Sheets
        detailClip?.let { item ->
            ClipDetailAndToolboxSheet(
                item = item,
                onDismiss = { detailClip = null },
                onSave = { updated ->
                    scope.launch {
                        repository.updateClip(updated)
                        showToast("已保存更改")
                    }
                },
                onCopy = { text ->
                    triggerHaptic()
                    ClipboardHelper.copyText(context, text, isSensitive = item.isSensitive)
                    onMarkClipboardHandled(text)
                    scope.launch { repository.recordCopyUsage(item.id) }
                    showToast("已复制到剪贴板")
                },
                onCopyImage = { path ->
                    triggerHaptic()
                    ClipboardHelper.copyImage(context, path)
                    showToast("已复制图片")
                },
                onShare = { target ->
                    if (target.imagePath != null) ClipboardHelper.shareImage(context, target.imagePath)
                    else ClipboardHelper.shareText(context, target.content)
                },
                onShowQr = { text -> qrContent = text },
                onDelete = { id ->
                    scope.launch {
                        repository.deleteClips(listOf(id))
                        showToast("已删除记录")
                    }
                },
                onShowMessage = showToast
            )
        }

        if (showNewClipSheet) {
            NewClipSheet(
                onDismiss = { showNewClipSheet = false },
                onReadSystemClipboard = {
                    (ClipboardHelper.readCurrentClipboard(context) as? ClipboardHelper.ClipboardReadResult.Text)?.value
                },
                onCreate = { content, title, tags ->
                    scope.launch {
                        repository.addTextClip(content, title = title, tags = tags)
                        showToast("已保存新记录")
                    }
                }
            )
        }

        mergeTargets?.let { items ->
            MergeCopySheet(
                selectedItems = items,
                onDismiss = { mergeTargets = null },
                onMergeCopy = { merged, saveAsNew ->
                    triggerHaptic()
                    ClipboardHelper.copyText(context, merged)
                    onMarkClipboardHandled(merged)
                    if (saveAsNew) {
                        scope.launch { repository.addTextClip(merged, title = "合并剪贴内容") }
                    }
                    showToast(if (saveAsNew) "已合并复制并保存" else "已合并复制到剪贴板")
                }
            )
        }

        qrContent?.let { text ->
            QrCodeSheet(
                content = text,
                onDismiss = { qrContent = null },
                onCopy = {
                    ClipboardHelper.copyText(context, it)
                    onMarkClipboardHandled(it)
                    showToast("已复制文本")
                }
            )
        }
    }
}

@Composable
private fun HomeRoute(
    repository: ClipRepository,
    isWideRail: Boolean,
    reselectSignal: Int,
    onSelectionModeChange: (Boolean) -> Unit,
    onSyncClipboardNow: () -> Boolean,
    onMarkClipboardHandled: (String) -> Unit,
    onCreateNew: () -> Unit,
    onOpenDetail: (ClipItem) -> Unit,
    onOpenMergeSheet: (List<ClipItem>) -> Unit,
    onShowToast: (String) -> Unit,
    onTriggerHaptic: () -> Unit
) {
    val clips by repository.clips.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val handleSync = remember(onTriggerHaptic, onSyncClipboardNow, onShowToast) {
        {
            onTriggerHaptic()
            val captured = onSyncClipboardNow()
            onShowToast(if (captured) "已同步当前剪贴板" else "当前剪贴板为空")
        }
    }
    val handleCopyClip = remember(repository, context, scope, onTriggerHaptic, onMarkClipboardHandled, onShowToast) {
        { item: ClipItem ->
            onTriggerHaptic()
            if (item.imagePath != null) {
                val ok = ClipboardHelper.copyImage(context, item.imagePath)
                if (ok) {
                    scope.launch { repository.recordCopyUsage(item.id) }
                    onShowToast("已复制图片到剪贴板")
                } else {
                    onShowToast("图片文件不存在")
                }
            } else {
                ClipboardHelper.copyText(context, item.content, isSensitive = item.isSensitive)
                onMarkClipboardHandled(item.content)
                scope.launch { repository.recordCopyUsage(item.id) }
                onShowToast("已复制到剪贴板")
            }
        }
    }
    val handleCopyText = remember(context, onTriggerHaptic, onMarkClipboardHandled, onShowToast) {
        { text: String ->
            onTriggerHaptic()
            ClipboardHelper.copyText(context, text)
            onMarkClipboardHandled(text)
            onShowToast("已复制: $text")
        }
    }
    val handleQuickAction = remember<(ClipItem) -> Unit>(context, onMarkClipboardHandled, onShowToast) {
        { item ->
            when (item.type) {
                ClipType.URL -> if (!ClipboardHelper.openUrl(context, item.content)) onShowToast("无法打开链接")
                ClipType.PHONE -> ClipboardHelper.dialPhone(context, item.content)
                ClipType.EMAIL -> ClipboardHelper.sendEmail(context, item.content)
                else -> {
                    ClipboardHelper.copyText(context, item.content)
                    onMarkClipboardHandled(item.content)
                    onShowToast("已复制到剪贴板")
                }
            }
        }
    }
    val handleDeleteClip = remember(repository, scope, onTriggerHaptic, onShowToast) {
        { id: String ->
            onTriggerHaptic()
            scope.launch {
                repository.deleteClips(listOf(id))
                onShowToast("已删除记录")
            }
            Unit
        }
    }
    val handleCutClip = remember(repository, context, scope, onTriggerHaptic, onMarkClipboardHandled, onShowToast) {
        { item: ClipItem ->
            onTriggerHaptic()
            if (item.imagePath != null) {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        ClipboardHelper.copyImageStaged(context, item.imagePath)
                    }
                    if (ok) {
                        repository.deleteClips(listOf(item.id))
                        onShowToast("已剪切图片到剪贴板")
                    } else {
                        onShowToast("图片文件不存在")
                    }
                }
            } else {
                ClipboardHelper.copyText(context, item.content, isSensitive = item.isSensitive)
                onMarkClipboardHandled(item.content)
                scope.launch {
                    repository.deleteClips(listOf(item.id))
                    onShowToast("已剪切到剪贴板")
                }
            }
            Unit
        }
    }
    val handleTogglePin = remember(repository, scope, onTriggerHaptic) {
        { id: String ->
            onTriggerHaptic()
            scope.launch { repository.togglePin(id) }
            Unit
        }
    }
    val handleReorderClips = remember(repository, scope) {
        { orderedIds: List<String> ->
            scope.launch { repository.reorderClipsByIds(orderedIds) }
            Unit
        }
    }
    val handleBatchPin = remember(repository, scope, onShowToast) {
        { ids: Set<String>, pinned: Boolean ->
            scope.launch {
                repository.pinClips(ids, pinned)
                onShowToast("已置顶 ${ids.size} 项")
            }
            Unit
        }
    }
    val handleBatchDelete = remember(repository, scope, onShowToast) {
        { ids: Set<String> ->
            scope.launch {
                repository.deleteClips(ids)
                onShowToast("已删除 ${ids.size} 项")
            }
            Unit
        }
    }
    val handleBatchAddTag = remember(repository, scope, onShowToast) {
        { ids: Set<String>, tag: String ->
            scope.launch {
                repository.addTagToClips(ids, tag)
                onShowToast("已添加标签 #$tag")
            }
            Unit
        }
    }

    HomeScreen(
        clips = clips,
        isWideRail = isWideRail,
        reselectSignal = reselectSignal,
        onSelectionModeChange = onSelectionModeChange,
        onSyncClipboard = handleSync,
        onCreateNew = onCreateNew,
        onCopyClip = handleCopyClip,
        onCopyText = handleCopyText,
        onQuickAction = handleQuickAction,
        onEditClip = onOpenDetail,
        onDeleteClip = handleDeleteClip,
        onCutClip = handleCutClip,
        onTogglePin = handleTogglePin,
        onReorderClips = handleReorderClips,
        onBatchPin = handleBatchPin,
        onBatchDelete = handleBatchDelete,
        onBatchAddTag = handleBatchAddTag,
        onOpenMergeSheet = onOpenMergeSheet
    )
}

@Composable
private fun SettingsRoute(
    repository: ClipRepository,
    settings: AppSettings,
    isWideRail: Boolean,
    reselectSignal: Int,
    onToggleForegroundService: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val clipCount by repository.clipCount.collectAsState()
    val scope = rememberCoroutineScope()

    val handleUpdateSettings = remember(repository) {
        { transform: (AppSettings) -> AppSettings ->
            repository.updateSettings(transform)
        }
    }
    val handleSetPinLock = remember(repository, onShowToast) {
        { pin: String? ->
            repository.setPinLock(pin)
            onShowToast(if (pin == null) "已关闭 PIN 锁" else "PIN 锁已更新")
        }
    }
    val handleLockNow = remember(repository) {
        { repository.lockNowIfEnabled() }
    }
    val handleClearUnpinned = remember(repository, scope, onShowToast) {
        {
            scope.launch {
                repository.clearUnpinned()
                onShowToast("已清空未置顶记录")
            }
            Unit
        }
    }

    SettingsScreen(
        settings = settings,
        isWideRail = isWideRail,
        clipCount = clipCount,
        reselectSignal = reselectSignal,
        onUpdateSettings = handleUpdateSettings,
        onToggleForegroundService = onToggleForegroundService,
        onSetPinLock = handleSetPinLock,
        onLockNow = handleLockNow,
        onClearUnpinned = handleClearUnpinned,
        onExportBackup = onExportBackup,
        onImportBackup = onImportBackup
    )
}
