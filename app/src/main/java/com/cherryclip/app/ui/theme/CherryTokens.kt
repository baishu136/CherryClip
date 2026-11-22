package com.cherryclip.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 色彩语义令牌对齐 Cherry Studio Mobile（cherry-studio-app，commit e6d157d2）的
 * Vercel Geist OKLCH 映射：
 * - 中性画布优先，动作主色随主题切换 green-900，开关固定 controlActive，品牌红仅作品牌。
 * - 四级单调边框：borderSubtle < border < borderStrong < borderSelected。
 */
@Immutable
data class CherryPalette(
    val isDark: Boolean,
    val background: Color,
    val backgroundSubtle: Color,
    val card: Color,
    val popover: Color,
    val surfaceElevated: Color,
    val codeBlock: Color,
    val foreground: Color,
    val mutedForeground: Color,
    val foregroundTertiary: Color,
    val primary: Color,
    val primaryForeground: Color,
    val primarySoft: Color,
    val controlActive: Color,
    val brand: Color,
    val brandSoft: Color,
    val link: Color,
    val border: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val borderSelected: Color,
    val secondary: Color,
    val secondaryActive: Color,
    val destructive: Color,
    val destructiveSoft: Color,
    val tagBlue: Color,
    val tagBlueFg: Color,
    val tagGreen: Color,
    val tagGreenFg: Color,
    val tagAmber: Color,
    val tagAmberFg: Color,
    val tagRed: Color,
    val tagRedFg: Color,
    val tagViolet: Color,
    val tagVioletFg: Color,
    val scrim: Color
)

val LightCherryPalette = CherryPalette(
    isDark = false,
    background = Color(0xFFF5F5F5),
    backgroundSubtle = Color(0xFFFAFAFA),
    card = Color(0xFFFFFFFF),
    popover = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEBEBEB),
    codeBlock = Color(0xFFF2F2F2),
    foreground = Color(0xFF171717),
    mutedForeground = Color(0xFF4D4D4D),
    foregroundTertiary = Color(0xFF7D7D7D),
    primary = Color(0xFF107D32),
    primaryForeground = Color(0xFFFFFFFF),
    primarySoft = Color(0x18107D32),
    controlActive = Color(0xFF24B242),
    brand = Color(0xFFFF5757),
    brandSoft = Color(0x1AFF5757),
    link = Color(0xFF005FF2),
    border = Color(0x15000000),
    borderSubtle = Color(0x0D000000),
    borderStrong = Color(0x36000000),
    borderSelected = Color(0x70000000),
    secondary = Color(0x0D000000),
    secondaryActive = Color(0x1A000000),
    destructive = Color(0xFFDC2626),
    destructiveSoft = Color(0x14DC2626),
    tagBlue = Color(0xFFF0F7FF),
    tagBlueFg = Color(0xFF005FF2),
    tagGreen = Color(0xFFECFDEC),
    tagGreenFg = Color(0xFF107D32),
    tagAmber = Color(0xFFFFF6DE),
    tagAmberFg = Color(0xFFAA4D00),
    tagRed = Color(0xFFFFEEEF),
    tagRedFg = Color(0xFFD8001B),
    tagViolet = Color(0xFFF5F3FF),
    tagVioletFg = Color(0xFF6D28D9),
    scrim = Color(0x66000000)
)

val DarkCherryPalette = CherryPalette(
    isDark = true,
    background = Color(0xFF000000),
    backgroundSubtle = Color(0xFF060606),
    card = Color(0xFF1A1A1A),
    popover = Color(0xFF1A1A1A),
    surfaceElevated = Color(0xFF252525),
    codeBlock = Color(0xFF1A1A1A),
    foreground = Color(0xFFEDEDED),
    mutedForeground = Color(0xFFA0A0A0),
    foregroundTertiary = Color(0xFF7D7D7D),
    primary = Color(0xFF00CA50),
    primaryForeground = Color(0xFF000000),
    primarySoft = Color(0x2400CA50),
    controlActive = Color(0xFF24B242),
    brand = Color(0xFFFF5757),
    brandSoft = Color(0x24FF5757),
    link = Color(0xFF47A8FF),
    border = Color(0x17FFFFFF),
    borderSubtle = Color(0x12FFFFFF),
    borderStrong = Color(0x3DFFFFFF),
    borderSelected = Color(0x8AFFFFFF),
    secondary = Color(0x12FFFFFF),
    secondaryActive = Color(0x21FFFFFF),
    destructive = Color(0xFFF13242),
    destructiveSoft = Color(0x24F13242),
    tagBlue = Color(0xFF06193A),
    tagBlueFg = Color(0xFF47A8FF),
    tagGreen = Color(0xFF002608),
    tagGreenFg = Color(0xFF00CA50),
    tagAmber = Color(0xFF2A1700),
    tagAmberFg = Color(0xFFFF9300),
    tagRed = Color(0xFF330A11),
    tagRedFg = Color(0xFFFF565F),
    tagViolet = Color(0xFF211738),
    tagVioletFg = Color(0xFFCCA7F8),
    scrim = Color(0x66000000)
)

/** 基准圆角 8dp（Cherry Mobile --radius = 0.5rem）及其倍数刻度与通用间距常量。 */
object CherryDimens {
    val RadiusSm = 4.8.dp
    val RadiusMd = 6.4.dp
    val RadiusLg = 8.dp
    val RadiusXl = 11.2.dp
    val Radius2Xl = 14.4.dp
    val Radius3Xl = 17.6.dp
    val Radius4Xl = 20.8.dp
    val RadiusSheet = 24.dp
    val RadiusFull = 999.dp

    val HeaderHeight = 56.dp
    val NavBarHeight = 68.dp
    val NavRailWidth = 80.dp
    val TouchTargetMin = 48.dp
}

/** 预分配静态 Shape 实例池，消除滚动重组期每帧 RoundedCornerShape 对象分配。 */
object CherryShapes {
    val Sm = RoundedCornerShape(CherryDimens.RadiusSm)
    val Md = RoundedCornerShape(CherryDimens.RadiusMd)
    val Lg = RoundedCornerShape(CherryDimens.RadiusLg)
    val Xl = RoundedCornerShape(CherryDimens.RadiusXl)
    val Card = RoundedCornerShape(CherryDimens.Radius2Xl)
    val Section = RoundedCornerShape(CherryDimens.Radius2Xl)
    val Menu = RoundedCornerShape(CherryDimens.Radius4Xl)
    val Sheet = RoundedCornerShape(topStart = CherryDimens.RadiusSheet, topEnd = CherryDimens.RadiusSheet)
    val Pill = RoundedCornerShape(CherryDimens.RadiusFull)
}

val LocalCherryPalette = staticCompositionLocalOf { LightCherryPalette }
