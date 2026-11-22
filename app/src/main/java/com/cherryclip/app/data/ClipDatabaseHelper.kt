package com.cherryclip.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.cherryclip.app.model.ClipItem
import com.cherryclip.app.model.ClipSnippet
import com.cherryclip.app.model.ClipType
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class ClipDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    private val gson = Gson()
    private val tagsType = object : TypeToken<List<String>>() {}.type

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // 启用 WAL 模式提升并发读写吞吐量，避免后台采集阻塞 UI 查询
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_CLIPS (
                id TEXT PRIMARY KEY,
                content TEXT NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                type TEXT NOT NULL,
                tags_json TEXT NOT NULL DEFAULT '[]',
                is_pinned INTEGER NOT NULL DEFAULT 0,
                is_sensitive INTEGER NOT NULL DEFAULT 0,
                image_path TEXT,
                metadata TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                copy_count INTEGER NOT NULL DEFAULT 1,
                sort_order INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_clips_sort ON $TABLE_CLIPS(is_pinned DESC, sort_order DESC, updated_at DESC)")
        db.execSQL("CREATE INDEX idx_clips_type ON $TABLE_CLIPS(type)")

        db.execSQL(
            """
            CREATE TABLE $TABLE_SNIPPETS (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                content TEXT NOT NULL,
                category TEXT NOT NULL DEFAULT '常用',
                is_favorite INTEGER NOT NULL DEFAULT 0,
                usage_count INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_snippets_sort ON $TABLE_SNIPPETS(is_favorite DESC, updated_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE $TABLE_CLIPS ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE $TABLE_CLIPS SET sort_order = updated_at WHERE sort_order = 0")
            db.execSQL("DROP INDEX IF EXISTS idx_clips_sort")
            db.execSQL("CREATE INDEX idx_clips_sort ON $TABLE_CLIPS(is_pinned DESC, sort_order DESC, updated_at DESC)")
        }
    }

    fun getAllClips(): List<ClipItem> {
        val result = mutableListOf<ClipItem>()
        readableDatabase.query(
            TABLE_CLIPS,
            null,
            null,
            null,
            null,
            null,
            "is_pinned DESC, sort_order DESC, updated_at DESC"
        ).use { cursor ->
            if (!cursor.moveToFirst()) return result
            val idIdx = cursor.getColumnIndexOrThrow("id")
            val contentIdx = cursor.getColumnIndexOrThrow("content")
            val titleIdx = cursor.getColumnIndexOrThrow("title")
            val typeIdx = cursor.getColumnIndexOrThrow("type")
            val tagsIdx = cursor.getColumnIndexOrThrow("tags_json")
            val pinnedIdx = cursor.getColumnIndexOrThrow("is_pinned")
            val sensitiveIdx = cursor.getColumnIndexOrThrow("is_sensitive")
            val imagePathIdx = cursor.getColumnIndexOrThrow("image_path")
            val metadataIdx = cursor.getColumnIndexOrThrow("metadata")
            val createdIdx = cursor.getColumnIndexOrThrow("created_at")
            val updatedIdx = cursor.getColumnIndexOrThrow("updated_at")
            val copyCountIdx = cursor.getColumnIndexOrThrow("copy_count")
            val sortOrderIdx = cursor.getColumnIndex("sort_order")

            do {
                val typeStr = cursor.getString(typeIdx)
                val tagsJson = cursor.getString(tagsIdx)
                val tags: List<String> = if (tagsJson == "[]" || tagsJson.isBlank()) {
                    emptyList()
                } else {
                    try {
                        gson.fromJson(tagsJson, tagsType) ?: emptyList()
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
                val updatedAt = cursor.getLong(updatedIdx)
                val rawOrder = if (sortOrderIdx >= 0) cursor.getLong(sortOrderIdx) else 0L
                result.add(
                    ClipItem(
                        id = cursor.getString(idIdx),
                        content = cursor.getString(contentIdx),
                        title = cursor.getString(titleIdx),
                        type = runCatching { ClipType.valueOf(typeStr) }.getOrDefault(ClipType.TEXT),
                        tags = tags,
                        isPinned = cursor.getInt(pinnedIdx) == 1,
                        isSensitive = cursor.getInt(sensitiveIdx) == 1,
                        imagePath = cursor.getString(imagePathIdx),
                        metadata = cursor.getString(metadataIdx),
                        createdAt = cursor.getLong(createdIdx),
                        updatedAt = updatedAt,
                        copyCount = cursor.getInt(copyCountIdx),
                        sortOrder = if (rawOrder > 0L) rawOrder else updatedAt
                    )
                )
            } while (cursor.moveToNext())
        }
        return result
    }

    fun upsertClip(item: ClipItem) {
        writableDatabase.insertWithOnConflict(TABLE_CLIPS, null, item.toContentValues(), SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun upsertClips(items: Collection<ClipItem>) {
        if (items.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            items.forEach { item ->
                db.insertWithOnConflict(TABLE_CLIPS, null, item.toContentValues(), SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun ClipItem.toContentValues(): ContentValues = ContentValues().apply {
        put("id", id)
        put("content", content)
        put("title", title)
        put("type", type.name)
        put("tags_json", gson.toJson(tags))
        put("is_pinned", if (isPinned) 1 else 0)
        put("is_sensitive", if (isSensitive) 1 else 0)
        put("image_path", imagePath)
        put("metadata", metadata)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
        put("copy_count", copyCount)
        put("sort_order", sortOrder)
    }

    fun updateClipSortOrders(orders: List<Pair<String, Long>>) {
        if (orders.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            val stmt = db.compileStatement("UPDATE $TABLE_CLIPS SET sort_order = ? WHERE id = ?")
            stmt.use { compiled ->
                orders.forEach { (id, order) ->
                    compiled.clearBindings()
                    compiled.bindLong(1, order)
                    compiled.bindString(2, id)
                    compiled.executeUpdateDelete()
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteClipsByIds(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.chunked(200).forEach { chunk ->
                val placeholders = chunk.joinToString(",") { "?" }
                db.delete(TABLE_CLIPS, "id IN ($placeholders)", chunk.toTypedArray())
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearUnpinnedClips() {
        writableDatabase.delete(TABLE_CLIPS, "is_pinned = 0", null)
    }

    fun getAllSnippets(): List<ClipSnippet> {
        val result = mutableListOf<ClipSnippet>()
        readableDatabase.query(
            TABLE_SNIPPETS,
            null,
            null,
            null,
            null,
            null,
            "is_favorite DESC, usage_count DESC, updated_at DESC"
        ).use { cursor ->
            if (!cursor.moveToFirst()) return result
            val idIdx = cursor.getColumnIndexOrThrow("id")
            val titleIdx = cursor.getColumnIndexOrThrow("title")
            val contentIdx = cursor.getColumnIndexOrThrow("content")
            val categoryIdx = cursor.getColumnIndexOrThrow("category")
            val favIdx = cursor.getColumnIndexOrThrow("is_favorite")
            val usageIdx = cursor.getColumnIndexOrThrow("usage_count")
            val createdIdx = cursor.getColumnIndexOrThrow("created_at")
            val updatedIdx = cursor.getColumnIndexOrThrow("updated_at")

            do {
                result.add(
                    ClipSnippet(
                        id = cursor.getString(idIdx),
                        title = cursor.getString(titleIdx),
                        content = cursor.getString(contentIdx),
                        category = cursor.getString(categoryIdx),
                        isFavorite = cursor.getInt(favIdx) == 1,
                        usageCount = cursor.getInt(usageIdx),
                        createdAt = cursor.getLong(createdIdx),
                        updatedAt = cursor.getLong(updatedIdx)
                    )
                )
            } while (cursor.moveToNext())
        }
        return result
    }

    fun upsertSnippet(snippet: ClipSnippet) {
        writableDatabase.insertWithOnConflict(TABLE_SNIPPETS, null, snippet.toContentValues(), SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun upsertSnippets(snippets: Collection<ClipSnippet>) {
        if (snippets.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            snippets.forEach { snippet ->
                db.insertWithOnConflict(TABLE_SNIPPETS, null, snippet.toContentValues(), SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun ClipSnippet.toContentValues(): ContentValues = ContentValues().apply {
        put("id", id)
        put("title", title)
        put("content", content)
        put("category", category)
        put("is_favorite", if (isFavorite) 1 else 0)
        put("usage_count", usageCount)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
    }

    fun deleteSnippet(id: String) {
        writableDatabase.delete(TABLE_SNIPPETS, "id = ?", arrayOf(id))
    }

    companion object {
        private const val DB_NAME = "cherry_clip.db"
        private const val DB_VERSION = 2
        private const val TABLE_CLIPS = "clips"
        private const val TABLE_SNIPPETS = "snippets"
    }
}
