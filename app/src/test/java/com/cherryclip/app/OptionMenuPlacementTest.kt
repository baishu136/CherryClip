package com.cherryclip.app

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.cherryclip.app.ui.components.OptionMenuPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OptionMenuPlacementTest {
    @Test fun searchFilterOpensBelowAndAlignsToButton() {
        val position = OptionMenuPlacement.position(
            IntRect(300, 80, 348, 128), IntSize(360, 800), IntSize(208, 480), 16, 8
        )
        assertFalse(position.above)
        assertEquals(IntOffset(136, 136), position.offset)
    }

    @Test fun bottomAnchorOpensAboveInsteadOfCoveringNavigation() {
        val position = OptionMenuPlacement.position(
            IntRect(296, 700, 344, 748), IntSize(360, 800), IntSize(208, 480), 16, 8
        )
        assertTrue(position.above)
        assertEquals(IntOffset(136, 212), position.offset)
    }

    @Test fun narrowScreenKeepsMenuInsideSideMargins() {
        val position = OptionMenuPlacement.position(
            IntRect(16, 60, 64, 108), IntSize(280, 640), IntSize(248, 480), 16, 8
        )
        assertEquals(16, position.offset.x)
        assertTrue(position.offset.y + 480 <= 624)
    }

    @Test fun landscapeMenuIsClampedToVisibleWindow() {
        val position = OptionMenuPlacement.position(
            IntRect(700, 100, 748, 148), IntSize(800, 360), IntSize(208, 328), 16, 8
        )
        assertEquals(16, position.offset.y)
        assertTrue(position.offset.x >= 16)
        assertTrue(position.offset.x + 208 <= 784)
    }
}
