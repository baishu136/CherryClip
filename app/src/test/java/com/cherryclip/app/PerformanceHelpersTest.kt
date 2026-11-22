package com.cherryclip.app

import com.cherryclip.app.data.applyReorderedClipIds
import com.cherryclip.app.data.computeClipboardSignature
import com.cherryclip.app.data.shouldSkipAutoCapturedClipboard
import com.cherryclip.app.model.ClipFilter
import com.cherryclip.app.model.ClipItem
import com.cherryclip.app.model.ClipType
import com.cherryclip.app.ui.components.formatClipCountLabel
import com.cherryclip.app.ui.components.truncateCardPreview
import com.cherryclip.app.ui.screens.buildHomeClipSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceHelpersTest {

    @Test
    fun buildHomeClipSnapshotCountsAllTypesAndSortsUniqueTags() {
        val clips = listOf(
            ClipItem(content = "a", type = ClipType.TEXT, isPinned = true, tags = listOf("zeta", "alpha")),
            ClipItem(content = "https://example.com", type = ClipType.URL, isPinned = false, tags = listOf("alpha", "web")),
            ClipItem(content = "fun main() {}", type = ClipType.CODE, isPinned = true, tags = emptyList()),
            ClipItem(content = "#FF5757", type = ClipType.COLOR, isPinned = false, tags = listOf("ui"))
        )

        val snapshot = buildHomeClipSnapshot(clips)
        assertEquals(4, snapshot.filterCounts[ClipFilter.ALL])
        assertEquals(2, snapshot.filterCounts[ClipFilter.PINNED])
        assertEquals(1, snapshot.filterCounts[ClipFilter.URL])
        assertEquals(1, snapshot.filterCounts[ClipFilter.CODE])
        assertEquals(1, snapshot.filterCounts[ClipFilter.COLOR])
        assertEquals(0, snapshot.filterCounts[ClipFilter.OTP])
        assertEquals(listOf("alpha", "ui", "web", "zeta"), snapshot.allTags)
    }

    @Test
    fun buildHomeClipSnapshotHandlesEmptyList() {
        val snapshot = buildHomeClipSnapshot(emptyList())
        ClipFilter.entries.forEach { filter ->
            assertEquals(0, snapshot.filterCounts[filter])
        }
        assertTrue(snapshot.allTags.isEmpty())
    }

    @Test
    fun truncateCardPreviewCapsCharsAndLines() {
        val shortText = "第一行\n第二行\n第三行"
        assertEquals(shortText, truncateCardPreview(shortText, maxChars = 100, maxLines = 4))

        val manyLines = (1..10).joinToString("\n") { "第${it}行" }
        val lineCapped = truncateCardPreview(manyLines, maxChars = 500, maxLines = 4)
        assertEquals("第1行\n第2行\n第3行\n第4行…", lineCapped)

        val longSingleLine = "x".repeat(600)
        val charCapped = truncateCardPreview(longSingleLine, maxChars = 120, maxLines = 6)
        assertEquals(121, charCapped.length)
        assertTrue(charCapped.endsWith("…"))
    }

    @Test
    fun applyReorderedClipIdsPreservesPartitionsAndMaintainsStrictSortOrder() {
        val p1 = ClipItem(id = "p1", content = "pinned1", isPinned = true, sortOrder = 500)
        val p2 = ClipItem(id = "p2", content = "pinned2", isPinned = true, sortOrder = 400)
        val n1 = ClipItem(id = "n1", content = "normal1", isPinned = false, sortOrder = 300)
        val n2 = ClipItem(id = "n2", content = "normal2", isPinned = false, sortOrder = 200)
        val n3 = ClipItem(id = "n3", content = "normal3", isPinned = false, sortOrder = 100)

        val result = applyReorderedClipIds(
            current = listOf(p1, p2, n1, n2, n3),
            orderedIds = listOf("p2", "p1", "n3", "n1", "n2"),
            baseOrder = 10_000L
        )
        assertEquals(listOf("p2", "p1", "n3", "n1", "n2"), result.map { it.id })
        assertTrue(result[0].sortOrder > result[1].sortOrder)
        assertTrue(result[1].sortOrder > result[2].sortOrder)
        assertTrue(result[2].sortOrder > result[3].sortOrder)
        assertTrue(result[3].sortOrder > result[4].sortOrder)
    }

    @Test
    fun formatClipCountLabelDisplaysCharCountAndImageMetadata() {
        val textClip = ClipItem(content = "hello world", copyCount = 1)
        assertEquals("11 字符", formatClipCountLabel(textClip))

        val multiCopied = ClipItem(content = "abc", copyCount = 3)
        assertEquals("3 字符 · 复制3次", formatClipCountLabel(multiCopied))

        val imageClip = ClipItem(content = "img", type = ClipType.IMAGE, metadata = "128 KB")
        assertEquals("128 KB", formatClipCountLabel(imageClip))
    }

    @Test
    fun shouldSkipAutoCapturedClipboardDistinguishesSameSessionAndExternalRecopy() {
        val sigA = computeClipboardSignature("hello world")
        val sigB = computeClipboardSignature("another clip")

        assertFalse(shouldSkipAutoCapturedClipboard(sigA, 1000L, null, 0L))
        assertFalse(shouldSkipAutoCapturedClipboard(sigB, 1000L, sigA, 1000L))
        assertTrue(shouldSkipAutoCapturedClipboard(sigA, 1000L, sigA, 1000L))
        assertTrue(shouldSkipAutoCapturedClipboard(sigA, 0L, sigA, 1000L))
        assertFalse(shouldSkipAutoCapturedClipboard(sigA, 2000L, sigA, 1000L))
    }
}
