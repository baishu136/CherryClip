package com.cherryclip.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cherryclip.app.clipboard.ClipboardHelper
import com.cherryclip.app.data.ClipRepository
import com.cherryclip.app.ui.components.CherryBrandMark
import com.cherryclip.app.ui.components.CherryMotion
import com.cherryclip.app.ui.components.CherrySearchPill
import com.cherryclip.app.ui.components.ClipTypeBadge
import com.cherryclip.app.ui.components.LocalAnimatorsEnabled
import com.cherryclip.app.ui.components.cherryPressFeedback
import com.cherryclip.app.ui.components.truncateCardPreview
import com.cherryclip.app.ui.theme.CherryClipTheme
import com.cherryclip.app.ui.theme.CherryShapes
import com.cherryclip.app.ui.theme.CherryTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class QuickPasteActivity : ComponentActivity() {

    private lateinit var repository: ClipRepository
    private var syncedOnOpen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = (application as CherryClipApp).repository

        setContent {
            val clips by repository.clips.collectAsState()
            val settings by repository.settings.collectAsState()
            val isLocked by repository.isLocked.collectAsState()

            CherryClipTheme(themeMode = settings.themeMode, updateSystemBars = false) {
                val palette = CherryTheme.palette
                val scope = rememberCoroutineScope()
                val density = LocalDensity.current
                val animEnabled = LocalAnimatorsEnabled.current
                val progress = remember { Animatable(if (animEnabled) 0f else 1f) }
                val sheetSlidePx = remember(density) { with(density) { 48.dp.roundToPx().toFloat() } }

                var isDismissing by remember { mutableStateOf(false) }
                var query by remember { mutableStateOf("") }
                var debouncedQuery by remember { mutableStateOf("") }

                LaunchedEffect(query) {
                    if (query.isEmpty()) {
                        debouncedQuery = ""
                    } else {
                        delay(60)
                        debouncedQuery = query
                    }
                }

                fun dismissWithAnimation(after: (() -> Unit)? = null) {
                    if (isDismissing) return
                    isDismissing = true
                    if (!animEnabled) {
                        after?.invoke()
                        finish()
                        return
                    }
                    scope.launch {
                        progress.animateTo(0f, tween(CherryMotion.FAST, easing = FastOutLinearInEasing))
                        after?.invoke()
                        finish()
                    }
                }

                LaunchedEffect(Unit) {
                    if (animEnabled) {
                        progress.animateTo(1f, tween(CherryMotion.BASE, easing = CherryMotion.MenuExit))
                    }
                }

                BackHandler(enabled = true) {
                    dismissWithAnimation()
                }

                // 遮罩透明度放在 drawBehind 绘制阶段，进退场期间 0 次整树重组
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val alpha = (palette.scrim.alpha * progress.value).coerceIn(0f, 1f)
                            if (alpha > 0f) {
                                drawRect(color = palette.scrim, alpha = alpha)
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { dismissWithAnimation() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 540.dp)
                            .graphicsLayer {
                                alpha = progress.value
                                translationY = (1f - progress.value) * sheetSlidePx
                            }
                            .clip(CherryShapes.Sheet)
                            .background(palette.card)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        // Grabber
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(36.dp)
                                .height(4.dp)
                                .background(palette.borderStrong, CherryShapes.Pill)
                        )
                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CherryBrandMark(size = 28.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("快捷剪贴板", style = MaterialTheme.typography.titleSmall, color = palette.foreground)
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { syncNow(showToast = true) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = "同步", tint = palette.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    dismissWithAnimation {
                                        startActivity(Intent(this@QuickPasteActivity, MainActivity::class.java))
                                    }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "打开主界面", tint = palette.mutedForeground, modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        if (isLocked) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "已开启 PIN 锁定，请点击右上角打开主界面解锁",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.mutedForeground
                                )
                            }
                        } else {
                            CherrySearchPill(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = "搜索最近剪贴..."
                            )
                            Spacer(Modifier.height(10.dp))

                            val filteredClips = remember(clips, debouncedQuery) {
                                clips.asSequence().filter {
                                    debouncedQuery.isBlank() || it.content.contains(debouncedQuery, true) || it.title.contains(debouncedQuery, true)
                                }.take(25).toList()
                            }
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredClips, key = { it.id }, contentType = { it.type }) { item ->
                                    val displayLabel = remember(item.id, item.title, item.content) {
                                        truncateCardPreview(item.title.ifBlank { item.content }, maxChars = 160, maxLines = 2)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.backgroundSubtle, CherryShapes.Xl)
                                            .border(1.dp, palette.borderSubtle, CherryShapes.Xl)
                                            .cherryPressFeedback {
                                                if (item.imagePath != null) {
                                                    ClipboardHelper.copyImage(this@QuickPasteActivity, item.imagePath)
                                                } else {
                                                    ClipboardHelper.copyText(this@QuickPasteActivity, item.content, isSensitive = item.isSensitive)
                                                    repository.markClipboardTextHandled(
                                                        item.content,
                                                        ClipboardHelper.currentClipboardTimestamp(this@QuickPasteActivity)
                                                    )
                                                }
                                                repository.enqueueWrite { recordCopyUsage(item.id) }
                                                Toast.makeText(this@QuickPasteActivity, "已复制", Toast.LENGTH_SHORT).show()
                                                dismissWithAnimation()
                                            }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ClipTypeBadge(item.type)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = displayLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.foreground,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !syncedOnOpen) {
            syncedOnOpen = true
            syncNow(showToast = false)
        }
    }

    private fun syncNow(showToast: Boolean) {
        when (val result = ClipboardHelper.readCurrentClipboard(this)) {
            is ClipboardHelper.ClipboardReadResult.Text -> {
                if (showToast || !repository.shouldSkipAutoCapture(result.value, result.timestamp)) {
                    repository.markClipboardTextHandled(result.value, result.timestamp)
                    repository.enqueueWrite { addTextClip(result.value, fromAutoCapture = !showToast) }
                }
                if (showToast) Toast.makeText(this, "已同步当前剪贴板", Toast.LENGTH_SHORT).show()
            }
            is ClipboardHelper.ClipboardReadResult.ImageUri -> {
                if (showToast || !ClipboardHelper.isOwnFileProviderUri(this, result.uri)) {
                    repository.enqueueWrite { addImageClip(result.uri) }
                    if (showToast) Toast.makeText(this, "已同步图片", Toast.LENGTH_SHORT).show()
                }
            }
            ClipboardHelper.ClipboardReadResult.Empty -> {
                if (showToast) Toast.makeText(this, "当前剪贴板为空", Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        const val EXTRA_SYNC_ONLY = "sync_only"
    }
}
