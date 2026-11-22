package com.cherryclip.app

import com.cherryclip.app.model.MainTab
import com.cherryclip.app.ui.components.CherryMotion
import com.cherryclip.app.ui.theme.DarkCherryPalette
import com.cherryclip.app.ui.theme.LightCherryPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CherryMotionAndTokensTest {
    @Test
    fun tabSlideDirectionReflectsTabOrder() {
        assertEquals(2, MainTab.entries.size)
        assertEquals(1, CherryMotion.resolveTabSlideDirection(MainTab.HISTORY, MainTab.SETTINGS))
        assertEquals(-1, CherryMotion.resolveTabSlideDirection(MainTab.SETTINGS, MainTab.HISTORY))
        assertEquals(0, CherryMotion.resolveTabSlideDirection(MainTab.HISTORY, MainTab.HISTORY))
    }

    @Test
    fun cherryMotionDurationsAlignWithCherryMobileVocabulary() {
        assertEquals(200, CherryMotion.FAST)
        assertEquals(250, CherryMotion.BASE)
        assertEquals(350, CherryMotion.SLOW)
    }

    @Test
    fun cherryTokensMaintainThemeParityAndDistinctControlActive() {
        assertNotEquals(LightCherryPalette.primary, LightCherryPalette.brand)
        assertNotEquals(DarkCherryPalette.primary, DarkCherryPalette.brand)
        assertEquals(LightCherryPalette.controlActive, DarkCherryPalette.controlActive)
        assertTrue(LightCherryPalette.border.alpha < LightCherryPalette.borderStrong.alpha)
        assertTrue(LightCherryPalette.borderStrong.alpha < LightCherryPalette.borderSelected.alpha)
        assertTrue(DarkCherryPalette.border.alpha < DarkCherryPalette.borderStrong.alpha)
        assertTrue(DarkCherryPalette.borderStrong.alpha < DarkCherryPalette.borderSelected.alpha)
    }
}
