package com.cherryclip.app.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.cherryclip.app.model.AppSettings
import com.cherryclip.app.model.BackupPayload
import com.cherryclip.app.model.ClipItem
import com.cherryclip.app.model.ClipSnippet
import com.cherryclip.app.model.ClipType
import com.cherryclip.app.model.ContentClassifier
import com.cherryclip.app.model.ThemeMode
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

class ClipRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = ClipDatabaseHelper(appContext)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    private val _clips = MutableStateFlow<List<ClipItem>>(emptyList())
    val clips: StateFlow<List<ClipItem>> = _clips.asStateFlow()

    private val _clipCount = MutableStateFlow(0)
    val clipCount: StateFlow<Int> = _clipCount.asStateFlow()

    private val _snippets = MutableStateFlow<List<ClipSnippet>>(emptyList())
    val snippets: StateFlow<List<ClipSnippet>> = _snippets.asStateFlow()

    private val _snippetCount = MutableStateFlow(0)
    val snippetCount: StateFlow<Int> = _snippetCount.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _isLocked = MutableStateFlow(_settings.value.pinLockHash != null)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    @Volatile
    private var lastHandledClipSignature: String = prefs.getString(KEY_LAST_HANDLED_CLIP_HASH, "") ?: ""

    @Volatile
    private var lastHandledClipTimestamp: Long = prefs.getLong(KEY_LAST_HANDLED_CLIP_TS, 0L)

    private val imageDir: File
        get() = File(appContext.filesDir, "clip_images").apply { if (!exists()) mkdirs() }

    private val clipComparator = compareByDescending<ClipItem> { it.isPinned }
        .thenByDescending { it.sortOrder }
        .thenByDescending { it.updatedAt }
    private val snippetComparator = compareByDescending<ClipSnippet> { it.isFavorite }
        .thenByDescending { it.usageCount }
        .thenByDescending { it.updatedAt }

    init {
        scope.launch {
            writeMutex.withLock {
                seedFirstRunIfNeeded()
                setClips(db.getAllClips())
                setSnippets(db.getAllSnippets())
                applyRetentionPolicyLocked()
            }
        }
    }

    /** 提供给短生命周期入口（如 ShareCaptureActivity）在应用级 IO 作用域下安全落库。 */
    fun enqueueWrite(block: suspend ClipRepository.() -> Unit) {
        scope.launch {
            block()
        }
    }

    private fun setClips(next: List<ClipItem>) {
        _clips.value = next
        _clipCount.value = next.size
    }

    private fun setSnippets(next: List<ClipSnippet>) {
        _snippets.value = next
        _snippetCount.value = next.size
    }

    private fun nextTopSortOrderLocked(pinned: Boolean, stepOffset: Long = 0L): Long {
        val now = System.currentTimeMillis()
        val maxExisting = _clips.value.asSequence()
            .filter { it.isPinned == pinned }
            .maxOfOrNull { it.sortOrder } ?: 0L
        return maxOf(now, maxExisting + 100L) + stepOffset
    }

    private fun publishClips(next: List<ClipItem>) {
        setClips(next.sortedWith(clipComparator))
    }

    private fun publishSnippets(next: List<ClipSnippet>) {
        setSnippets(next.sortedWith(snippetComparator))
    }

    private fun seedFirstRunIfNeeded() {
        if (prefs.getBoolean(KEY_INITIALIZED, false)) return
        val now = System.currentTimeMillis()
        val defaultSnippets = listOf(
            ClipSnippet(
                title = "今日日期",
                content = "{{date}}",
                category = "快捷变量",
                isFavorite = true,
                createdAt = now,
                updatedAt = now
            ),
            ClipSnippet(
                title = "当前时间",
                content = "{{datetime}}",
                category = "快捷变量",
                isFavorite = true,
                createdAt = now - 1000,
                updatedAt = now - 1000
            ),
            ClipSnippet(
                title = "随机 UUID",
                content = "{{uuid}}",
                category = "开发工具",
                isFavorite = false,
                createdAt = now - 2000,
                updatedAt = now - 2000
            ),
            ClipSnippet(
                title = "引用剪贴板整理格式",
                content = "【摘录 {{date}}】\n{{clipboard}}",
                category = "模板",
                isFavorite = false,
                createdAt = now - 3000,
                updatedAt = now - 3000
            )
        )
        db.upsertSnippets(defaultSnippets)

        val starterClips = listOf(
            ClipItem(
                content = "欢迎使用 CherryClip 樱桃剪贴板！点击任意卡片即可一键复制，长按可进入多选合并模式。",
                title = "快速上手指南",
                type = ClipType.TEXT,
                tags = listOf("指南"),
                isPinned = true,
                metadata = "43 字符",
                createdAt = now,
                updatedAt = now
            ),
            ClipItem(
                content = "#FF5757",
                title = "Cherry Brand Coral",
                type = ClipType.COLOR,
                tags = listOf("配色"),
                metadata = "#FF5757",
                createdAt = now - 1000,
                updatedAt = now - 1000
            ),
            ClipItem(
                content = """{"app":"CherryClip","style":"Cherry Studio","features":["自动识别","自由拖拽","文本工具箱","二维码"]}""",
                title = "JSON 智能识别示例",
                type = ClipType.CODE,
                tags = listOf("JSON"),
                metadata = "JSON",
                createdAt = now - 2000,
                updatedAt = now - 2000
            ),
            ClipItem(
                content = "https://github.com/CherryHQ/cherry-studio-app",
                title = "Cherry Studio Mobile",
                type = ClipType.URL,
                tags = listOf("开源"),
                metadata = "github.com",
                createdAt = now - 3000,
                updatedAt = now - 3000
            )
        )
        db.upsertClips(starterClips)
        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
    }

    suspend fun addTextClip(
        rawText: String,
        title: String = "",
        tags: List<String> = emptyList(),
        fromAutoCapture: Boolean = false
    ): ClipItem? = withContext(Dispatchers.IO) {
        val cleaned = rawText
        if (cleaned.isBlank()) return@withContext null

        val currentSettings = _settings.value
        val classification = ContentClassifier.classify(cleaned)
        if (fromAutoCapture && currentSettings.ignoreSensitiveClips && classification.isSensitive) {
            return@withContext null
        }

        writeMutex.withLock {
            val now = System.currentTimeMillis()
            val currentList = _clips.value
            val existing = if (currentSettings.deduplicateClips) {
                currentList.firstOrNull { it.imagePath == null && it.content == cleaned }
            } else null

            val item = if (existing != null) {
                existing.copy(
                    updatedAt = now,
                    copyCount = existing.copyCount + 1,
                    tags = if (tags.isNotEmpty()) (existing.tags + tags).distinct() else existing.tags,
                    sortOrder = nextTopSortOrderLocked(existing.isPinned)
                )
            } else {
                ClipItem(
                    content = cleaned,
                    title = title,
                    type = classification.type,
                    tags = tags,
                    isSensitive = classification.isSensitive,
                    metadata = classification.metadata,
                    createdAt = now,
                    updatedAt = now,
                    sortOrder = nextTopSortOrderLocked(false)
                )
            }
            db.upsertClip(item)
            val updatedList = if (existing != null) {
                currentList.map { if (it.id == item.id) item else it }
            } else {
                currentList + item
            }
            publishClips(updatedList)
            applyRetentionPolicyLocked()
            item
        }
    }

    suspend fun addImageClip(uri: Uri, caption: String = ""): ClipItem? = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val savedFile = copyUriToImageFile(uri) ?: return@withLock null
            val now = System.currentTimeMillis()
            val item = ClipItem(
                content = caption.ifBlank { "图片 (${savedFile.name})" },
                title = caption,
                type = ClipType.IMAGE,
                imagePath = savedFile.absolutePath,
                metadata = "${(savedFile.length() / 1024).coerceAtLeast(1)} KB",
                createdAt = now,
                updatedAt = now,
                sortOrder = nextTopSortOrderLocked(false)
            )
            db.upsertClip(item)
            publishClips(_clips.value + item)
            applyRetentionPolicyLocked()
            item
        }
    }

    suspend fun addBitmapClip(bitmap: Bitmap, caption: String = ""): ClipItem? = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val file = File(imageDir, "clip_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
            val ok = runCatching {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
            }.isSuccess
            if (!ok) return@withLock null
            val now = System.currentTimeMillis()
            val item = ClipItem(
                content = caption.ifBlank { "剪贴板图片" },
                title = caption,
                type = ClipType.IMAGE,
                imagePath = file.absolutePath,
                metadata = "${bitmap.width}×${bitmap.height}",
                createdAt = now,
                updatedAt = now,
                sortOrder = nextTopSortOrderLocked(false)
            )
            db.upsertClip(item)
            publishClips(_clips.value + item)
            applyRetentionPolicyLocked()
            item
        }
    }

    private fun copyUriToImageFile(uri: Uri): File? {
        return runCatching {
            val file = File(imageDir, "clip_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (file.length() == 0L) {
                file.delete()
                return null
            }
            file
        }.getOrNull()
    }

    suspend fun updateClip(updated: ClipItem): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val classification = if (updated.imagePath != null) {
                ContentClassifier.classify(updated.content, hasImage = true)
            } else {
                ContentClassifier.classify(updated.content)
            }
            val finalItem = updated.copy(
                type = classification.type,
                metadata = if (updated.imagePath != null) updated.metadata else classification.metadata,
                isSensitive = classification.isSensitive,
                updatedAt = System.currentTimeMillis()
            )
            db.upsertClip(finalItem)
            publishClips(_clips.value.map { if (it.id == finalItem.id) finalItem else it })
        }
    }

    suspend fun togglePin(id: String): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val currentList = _clips.value
            val target = currentList.firstOrNull { it.id == id } ?: return@withLock
            val nextPinned = !target.isPinned
            val updated = target.copy(
                isPinned = nextPinned,
                sortOrder = nextTopSortOrderLocked(nextPinned)
            )
            db.upsertClip(updated)
            publishClips(currentList.map { if (it.id == id) updated else it })
        }
    }

    suspend fun pinClips(ids: Collection<String>, pinned: Boolean): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val idSet = ids.toSet()
            val changed = mutableListOf<ClipItem>()
            var offset = 0L
            val next = _clips.value.map { item ->
                if (item.id in idSet && item.isPinned != pinned) {
                    offset += 10L
                    item.copy(
                        isPinned = pinned,
                        sortOrder = nextTopSortOrderLocked(pinned, stepOffset = -offset)
                    ).also { changed.add(it) }
                } else item
            }
            if (changed.isNotEmpty()) {
                db.upsertClips(changed)
                publishClips(next)
            }
        }
    }

    /** 持久化拖拽重排后的顺序：分别保持置顶区与普通区内的相对位置并更新 sort_order。 */
    suspend fun reorderClipsByIds(orderedIds: List<String>): Unit = withContext(Dispatchers.IO) {
        if (orderedIds.isEmpty()) return@withContext
        writeMutex.withLock {
            val current = _clips.value
            val next = applyReorderedClipIds(current, orderedIds)
            val prevOrders = current.associate { it.id to it.sortOrder }
            val changedOrders = next.mapNotNull { item ->
                if (prevOrders[item.id] != item.sortOrder) item.id to item.sortOrder else null
            }
            if (changedOrders.isNotEmpty()) {
                db.updateClipSortOrders(changedOrders)
                publishClips(next)
            }
        }
    }

    suspend fun addTagToClips(ids: Collection<String>, tag: String): Unit = withContext(Dispatchers.IO) {
        val cleanTag = tag.trim()
        if (cleanTag.isEmpty()) return@withContext
        writeMutex.withLock {
            val idSet = ids.toSet()
            val changed = mutableListOf<ClipItem>()
            val next = _clips.value.map { item ->
                if (item.id in idSet) {
                    item.copy(tags = (item.tags + cleanTag).distinct()).also { changed.add(it) }
                } else item
            }
            if (changed.isNotEmpty()) {
                db.upsertClips(changed)
                publishClips(next)
            }
        }
    }

    suspend fun recordCopyUsage(id: String): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val currentList = _clips.value
            val target = currentList.firstOrNull { it.id == id } ?: return@withLock
            val updated = target.copy(copyCount = target.copyCount + 1)
            db.upsertClip(updated)
            // copyCount 不影响排序，直接原地替换即可，无需全量重新排序
            setClips(currentList.map { if (it.id == id) updated else it })
        }
    }

    suspend fun deleteClips(ids: Collection<String>): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val idSet = ids.toSet()
            val currentList = _clips.value
            currentList.filter { it.id in idSet }.forEach { item ->
                item.imagePath?.let { path ->
                    ClipImageCache.evict(path)
                    runCatching { File(path).delete() }
                }
            }
            db.deleteClipsByIds(ids)
            setClips(currentList.filter { it.id !in idSet })
        }
    }

    suspend fun clearUnpinned(): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val currentList = _clips.value
            currentList.filter { !it.isPinned }.forEach { item ->
                item.imagePath?.let { path ->
                    ClipImageCache.evict(path)
                    runCatching { File(path).delete() }
                }
            }
            db.clearUnpinnedClips()
            setClips(currentList.filter { it.isPinned })
        }
    }

    suspend fun upsertSnippet(snippet: ClipSnippet): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val updated = snippet.copy(updatedAt = System.currentTimeMillis())
            db.upsertSnippet(updated)
            val currentList = _snippets.value
            val exists = currentList.any { it.id == updated.id }
            val next = if (exists) currentList.map { if (it.id == updated.id) updated else it } else currentList + updated
            publishSnippets(next)
        }
    }

    suspend fun incrementSnippetUsage(id: String): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val currentList = _snippets.value
            val target = currentList.firstOrNull { it.id == id } ?: return@withLock
            val updated = target.copy(usageCount = target.usageCount + 1, updatedAt = System.currentTimeMillis())
            db.upsertSnippet(updated)
            publishSnippets(currentList.map { if (it.id == id) updated else it })
        }
    }

    suspend fun toggleSnippetFavorite(id: String): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val currentList = _snippets.value
            val target = currentList.firstOrNull { it.id == id } ?: return@withLock
            val updated = target.copy(isFavorite = !target.isFavorite)
            db.upsertSnippet(updated)
            publishSnippets(currentList.map { if (it.id == id) updated else it })
        }
    }

    suspend fun deleteSnippet(id: String): Unit = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            db.deleteSnippet(id)
            setSnippets(_snippets.value.filter { it.id != id })
        }
    }

    suspend fun exportBackupJsonAsync(): String = withContext(Dispatchers.Default) {
        exportBackupJson()
    }

    fun exportBackupJson(): String {
        val payload = BackupPayload(
            version = 1,
            exportedAt = System.currentTimeMillis(),
            clips = _clips.value,
            snippets = _snippets.value
        )
        return gson.toJson(payload)
    }

    suspend fun importBackupJson(json: String): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = withContext(Dispatchers.Default) {
                gson.fromJson(json, BackupPayload::class.java)
                    ?: throw IllegalArgumentException("备份文件格式无效")
            }
            writeMutex.withLock {
                val preparedClips = payload.clips.map { clip ->
                    val validPath = clip.imagePath?.takeIf { File(it).exists() }
                    clip.copy(imagePath = validPath)
                }
                db.upsertClips(preparedClips)
                db.upsertSnippets(payload.snippets)
                setClips(db.getAllClips())
                setSnippets(db.getAllSnippets())
            }
            payload.clips.size to payload.snippets.size
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        saveSettings(next)
        if (next.pinLockHash == null) {
            _isLocked.value = false
        }
        scope.launch {
            writeMutex.withLock {
                applyRetentionPolicyLocked()
            }
        }
    }

    fun setPinLock(pin: String?) {
        val hash = pin?.takeIf { it.isNotBlank() }?.let { sha256(it) }
        updateSettings { it.copy(pinLockHash = hash) }
        _isLocked.value = false
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val expected = _settings.value.pinLockHash ?: return true
        val matched = sha256(pin) == expected
        if (matched) {
            _isLocked.value = false
        }
        return matched
    }

    fun lockNowIfEnabled() {
        if (_settings.value.pinLockHash != null) {
            _isLocked.value = true
        }
    }

    private fun applyRetentionPolicyLocked() {
        val s = _settings.value
        val all = _clips.value
        val unpinned = all.filter { !it.isPinned }
        val toDelete = mutableSetOf<String>()

        if (s.retentionDays > 0) {
            val cutoff = System.currentTimeMillis() - s.retentionDays * 24L * 3600L * 1000L
            unpinned.filter { it.updatedAt < cutoff }.forEach { toDelete.add(it.id) }
        }

        val remainingUnpinned = unpinned.filter { it.id !in toDelete }
        if (s.maxHistoryCount > 0 && remainingUnpinned.size > s.maxHistoryCount) {
            remainingUnpinned.drop(s.maxHistoryCount).forEach { toDelete.add(it.id) }
        }

        if (toDelete.isNotEmpty()) {
            all.filter { it.id in toDelete }.forEach { item ->
                item.imagePath?.let { path ->
                    ClipImageCache.evict(path)
                    runCatching { File(path).delete() }
                }
            }
            db.deleteClipsByIds(toDelete)
            setClips(all.filter { it.id !in toDelete })
        }
    }

    private fun loadSettings(): AppSettings {
        val themeName = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        return AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM),
            autoCaptureOnFocus = prefs.getBoolean(KEY_AUTO_FOCUS, true),
            foregroundServiceEnabled = prefs.getBoolean(KEY_FGS_ENABLED, false),
            deduplicateClips = prefs.getBoolean(KEY_DEDUP, true),
            ignoreSensitiveClips = prefs.getBoolean(KEY_IGNORE_SENSITIVE, false),
            maxHistoryCount = prefs.getInt(KEY_MAX_HISTORY, 500),
            retentionDays = prefs.getInt(KEY_RETENTION_DAYS, 0),
            pinLockHash = prefs.getString(KEY_PIN_HASH, null),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC, true)
        )
    }

    private fun saveSettings(s: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME, s.themeMode.name)
            .putBoolean(KEY_AUTO_FOCUS, s.autoCaptureOnFocus)
            .putBoolean(KEY_FGS_ENABLED, s.foregroundServiceEnabled)
            .putBoolean(KEY_DEDUP, s.deduplicateClips)
            .putBoolean(KEY_IGNORE_SENSITIVE, s.ignoreSensitiveClips)
            .putInt(KEY_MAX_HISTORY, s.maxHistoryCount)
            .putInt(KEY_RETENTION_DAYS, s.retentionDays)
            .putString(KEY_PIN_HASH, s.pinLockHash)
            .putBoolean(KEY_HAPTIC, s.hapticFeedback)
            .apply()
    }

    /** 判断焦点恢复/监听自动捕获是否应跳过该文本（同一内容且剪贴板时间戳未更新时跨进程仍跳过）。 */
    fun shouldSkipAutoCapture(rawText: String, clipTimestamp: Long): Boolean {
        if (rawText.isBlank()) return true
        return shouldSkipAutoCapturedClipboard(
            signature = sha256(rawText),
            clipTimestamp = clipTimestamp,
            lastHandledSignature = lastHandledClipSignature,
            lastHandledTimestamp = lastHandledClipTimestamp
        )
    }

    /** 持久化记录最近一次由应用写入或已处理的系统剪贴板摘要与时间戳。 */
    fun markClipboardTextHandled(rawText: String, clipTimestamp: Long = 0L) {
        if (rawText.isBlank()) return
        val sig = sha256(rawText)
        val safeTs = clipTimestamp.coerceAtLeast(0L)
        lastHandledClipSignature = sig
        lastHandledClipTimestamp = safeTs
        prefs.edit()
            .putString(KEY_LAST_HANDLED_CLIP_HASH, sig)
            .putLong(KEY_LAST_HANDLED_CLIP_TS, safeTs)
            .apply()
    }

    private fun sha256(input: String): String = computeClipboardSignature(input)

    companion object {
        private const val PREFS_NAME = "cherry_clip_prefs"
        private const val KEY_INITIALIZED = "initialized_v1"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_AUTO_FOCUS = "auto_capture_focus"
        private const val KEY_FGS_ENABLED = "fgs_enabled"
        private const val KEY_DEDUP = "dedup_clips"
        private const val KEY_IGNORE_SENSITIVE = "ignore_sensitive"
        private const val KEY_MAX_HISTORY = "max_history"
        private const val KEY_RETENTION_DAYS = "retention_days"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_HAPTIC = "haptic_feedback"
        private const val KEY_LAST_HANDLED_CLIP_HASH = "last_handled_clip_hash"
        private const val KEY_LAST_HANDLED_CLIP_TS = "last_handled_clip_ts"
    }
}

/** 计算文本的 SHA-256 摘要，避免将剪贴板明文直接持久化到轻量配置存储。 */
internal fun computeClipboardSignature(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

/**
 * 纯函数判定：当剪贴板文本摘要与上次已处理/本应用写入的摘要一致，且时间戳未递增时跳过自动捕获。
 */
internal fun shouldSkipAutoCapturedClipboard(
    signature: String,
    clipTimestamp: Long,
    lastHandledSignature: String?,
    lastHandledTimestamp: Long
): Boolean {
    if (signature.isBlank() || lastHandledSignature.isNullOrBlank()) return false
    if (signature != lastHandledSignature) return false
    if (clipTimestamp <= 0L || lastHandledTimestamp <= 0L) return true
    return clipTimestamp <= lastHandledTimestamp
}

/**
 * 纯函数重排辅助：按 orderedIds 调整同置顶分区内的卡片顺位，并生成严格递减的 sortOrder。
 */
internal fun applyReorderedClipIds(
    current: List<ClipItem>,
    orderedIds: List<String>,
    baseOrder: Long = System.currentTimeMillis()
): List<ClipItem> {
    if (current.isEmpty() || orderedIds.isEmpty()) return current
    val rank = HashMap<String, Int>(orderedIds.size)
    orderedIds.forEachIndexed { index, id -> rank.putIfAbsent(id, index) }

    fun reorderPartition(group: List<ClipItem>, startOrder: Long): List<ClipItem> {
        if (group.isEmpty()) return emptyList()
        val slots = mutableListOf<Int>()
        val participating = mutableListOf<ClipItem>()
        group.forEachIndexed { index, item ->
            if (item.id in rank) {
                slots.add(index)
                participating.add(item)
            }
        }
        val sortedParticipating = participating.sortedBy { rank.getValue(it.id) }
        val arranged = group.toMutableList()
        slots.forEachIndexed { i, slotIndex ->
            arranged[slotIndex] = sortedParticipating[i]
        }
        return arranged.mapIndexed { idx, item ->
            item.copy(sortOrder = startOrder - idx * 100L)
        }
    }

    val pinned = current.filter { it.isPinned }
    val unpinned = current.filter { !it.isPinned }
    val safeBase = maxOf(baseOrder, current.maxOfOrNull { it.sortOrder } ?: baseOrder) + 1000L
    val reorderedPinned = reorderPartition(pinned, safeBase)
    val unpinnedBase = safeBase - (reorderedPinned.size + 1) * 100L
    val reorderedUnpinned = reorderPartition(unpinned, unpinnedBase)
    return reorderedPinned + reorderedUnpinned
}
