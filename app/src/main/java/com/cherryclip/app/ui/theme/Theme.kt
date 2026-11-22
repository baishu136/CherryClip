package com.cherryclip.app.ui.theme

import android.animation.ValueAnimator
import android.app.Activity
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.cherryclip.app.model.ThemeMode
import com.cherryclip.app.ui.components.LocalAnimatorsEnabled

/**
 * 排版阶梯对齐 Cherry Studio Mobile：仅使用 Normal(400) / Medium(500) / SemiBold(600) 三档字重，
 * 正文走平台系统默认字体族，避免字重跳阶。
 */
private val CherryTypography = Typography(
    titleLarge = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleSmall = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        fontFamily = FontFamily.Default
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

private val LightColorScheme = lightColorScheme(
    primary = LightCherryPalette.primary,
    onPrimary = LightCherryPalette.primaryForeground,
    secondary = LightCherryPalette.secondary,
    onSecondary = LightCherryPalette.foreground,
    background = LightCherryPalette.background,
    onBackground = LightCherryPalette.foreground,
    surface = LightCherryPalette.card,
    onSurface = LightCherryPalette.foreground,
    surfaceVariant = LightCherryPalette.surfaceElevated,
    onSurfaceVariant = LightCherryPalette.mutedForeground,
    surfaceContainer = LightCherryPalette.card,
    surfaceContainerHigh = LightCherryPalette.surfaceElevated,
    outline = LightCherryPalette.border,
    outlineVariant = LightCherryPalette.borderSubtle,
    error = LightCherryPalette.destructive,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkCherryPalette.primary,
    onPrimary = DarkCherryPalette.primaryForeground,
    secondary = DarkCherryPalette.secondary,
    onSecondary = DarkCherryPalette.foreground,
    background = DarkCherryPalette.background,
    onBackground = DarkCherryPalette.foreground,
    surface = DarkCherryPalette.card,
    onSurface = DarkCherryPalette.foreground,
    surfaceVariant = DarkCherryPalette.surfaceElevated,
    onSurfaceVariant = DarkCherryPalette.mutedForeground,
    surfaceContainer = DarkCherryPalette.card,
    surfaceContainerHigh = DarkCherryPalette.surfaceElevated,
    outline = DarkCherryPalette.border,
    outlineVariant = DarkCherryPalette.borderSubtle,
    error = DarkCherryPalette.destructive,
    onError = Color.White
)

object CherryTheme {
    val palette: CherryPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalCherryPalette.current
}

@Composable
fun CherryClipTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    updateSystemBars: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val palette = if (isDark) DarkCherryPalette else LightCherryPalette
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    val context = LocalContext.current
    var animatorsEnabled by remember {
        mutableStateOf(ValueAnimator.areAnimatorsEnabled())
    }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                animatorsEnabled = ValueAnimator.areAnimatorsEnabled()
            }
        }
        runCatching {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer
            )
        }
        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }

    if (updateSystemBars) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            LaunchedEffect(view, isDark) {
                val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
                window.decorView.setBackgroundColor(palette.background.toArgb())
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !isDark
                insetsController.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalCherryPalette provides palette,
        LocalAnimatorsEnabled provides animatorsEnabled
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CherryTypography,
            content = content
        )
    }
}
