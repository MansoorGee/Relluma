package com.mmstudio.relluma.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mmstudio.relluma.i18n.I18n
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.mmstudio.relluma.data.AppTheme
import com.mmstudio.relluma.data.ThemeMode
import com.mmstudio.relluma.data.Source
import com.mmstudio.relluma.data.ViewMode

/** A colour palette: one accent colour plus tinted backgrounds for light and dark mode. */
private class Palette(
    val lightPrimary: Color,
    val darkPrimary: Color,
    val lightBg: Color,
    val darkBg: Color,
    val tertiary: Color,
    val onPrimaryDark: Color = Color(0xFF111111),
    val onPrimaryLight: Color = Color.White,
)

private fun AppTheme.palette(): Palette = when (this) {
    AppTheme.GOLD -> Palette(
        lightPrimary = Color(0xFF9A6700), darkPrimary = Color(0xFFF5B700),
        lightBg = Color(0xFFFFF8EC), darkBg = Color(0xFF0E1729),
        tertiary = Color(0xFF3B82F6),
    )
    AppTheme.EMERALD -> Palette(
        lightPrimary = Color(0xFF0F766E), darkPrimary = Color(0xFF5EEAD4),
        lightBg = Color(0xFFF2FAF8), darkBg = Color(0xFF0A1A1A),
        tertiary = Color(0xFFF59E0B),
    )
    AppTheme.OCEAN -> Palette(
        lightPrimary = Color(0xFF1D4ED8), darkPrimary = Color(0xFF93C5FD),
        lightBg = Color(0xFFF3F7FF), darkBg = Color(0xFF0B1424),
        tertiary = Color(0xFF06B6D4),
    )
    AppTheme.SUNSET -> Palette(
        lightPrimary = Color(0xFFC2410C), darkPrimary = Color(0xFFFB923C),
        lightBg = Color(0xFFFFF6EF), darkBg = Color(0xFF1C1012),
        tertiary = Color(0xFFDB2777),
    )
    AppTheme.LAVENDER -> Palette(
        lightPrimary = Color(0xFF6D28D9), darkPrimary = Color(0xFFC4B5FD),
        lightBg = Color(0xFFF8F5FF), darkBg = Color(0xFF15111F),
        tertiary = Color(0xFFEC4899),
    )
    AppTheme.ROSE -> Palette(
        lightPrimary = Color(0xFFBE185D), darkPrimary = Color(0xFFF9A8D4),
        lightBg = Color(0xFFFFF4F8), darkBg = Color(0xFF1C0F17),
        tertiary = Color(0xFFF59E0B),
    )
    AppTheme.DYNAMIC -> Palette( // fallback below Android 12
        lightPrimary = Color(0xFF0F766E), darkPrimary = Color(0xFF5EEAD4),
        lightBg = Color(0xFFF2FAF8), darkBg = Color(0xFF0A1A1A),
        tertiary = Color(0xFFF59E0B),
    )
}

/** Swatch colour shown in Settings. */
fun AppTheme.swatch(): Color = palette().darkPrimary

private fun Palette.light(): ColorScheme {
    val p = lightPrimary
    val bg = lightBg
    return lightColorScheme(
        primary = p,
        onPrimary = onPrimaryLight,
        primaryContainer = lerp(Color.White, p, 0.20f),
        onPrimaryContainer = lerp(Color.Black, p, 0.45f),
        secondary = lerp(Color(0xFF444444), p, 0.5f),
        secondaryContainer = lerp(bg, p, 0.14f),
        onSecondaryContainer = lerp(Color.Black, p, 0.4f),
        tertiary = tertiary,
        tertiaryContainer = lerp(Color.White, tertiary, 0.22f),
        onTertiaryContainer = lerp(Color.Black, tertiary, 0.35f),
        background = bg,
        surface = bg,
        surfaceVariant = lerp(bg, p, 0.12f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(bg, p, 0.05f),
        surfaceContainer = lerp(bg, p, 0.08f),
        surfaceContainerHigh = lerp(bg, p, 0.11f),
        surfaceContainerHighest = lerp(bg, p, 0.15f),
        outline = lerp(Color(0xFF777777), p, 0.3f),
        outlineVariant = lerp(bg, p, 0.25f),
    )
}

private fun Palette.dark(): ColorScheme {
    val p = darkPrimary
    val bg = darkBg
    return darkColorScheme(
        primary = p,
        onPrimary = onPrimaryDark,
        primaryContainer = lerp(bg, p, 0.32f),
        onPrimaryContainer = lerp(Color.White, p, 0.25f),
        secondary = lerp(Color(0xFFCCCCCC), p, 0.4f),
        secondaryContainer = lerp(bg, p, 0.20f),
        onSecondaryContainer = lerp(Color.White, p, 0.2f),
        tertiary = lerp(Color.White, tertiary, 0.7f),
        tertiaryContainer = lerp(bg, tertiary, 0.35f),
        onTertiaryContainer = lerp(Color.White, tertiary, 0.15f),
        background = bg,
        surface = bg,
        surfaceVariant = lerp(bg, p, 0.14f),
        surfaceContainerLowest = lerp(bg, Color.Black, 0.3f),
        surfaceContainerLow = lerp(bg, p, 0.07f),
        surfaceContainer = lerp(bg, p, 0.10f),
        surfaceContainerHigh = lerp(bg, p, 0.13f),
        surfaceContainerHighest = lerp(bg, p, 0.17f),
        outline = lerp(Color(0xFF8A8A8A), p, 0.3f),
        outlineVariant = lerp(bg, p, 0.28f),
    )
}

@Composable
fun RellumaTheme(
    theme: AppTheme = AppTheme.GOLD,
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = if (theme == AppTheme.DYNAMIC && Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (dark) theme.palette().dark() else theme.palette().light()
    }

    // Status/navigation bar icons: dark icons on light backgrounds and vice versa.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !dark
            ctrl.isAppearanceLightNavigationBars = !dark
        }
    }

    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (I18n.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            content = content,
        )
    }
}

fun Source.color(): Color = when (this) {
    Source.INSTAGRAM -> Color(0xFFE1306C)
    Source.YOUTUBE -> Color(0xFFE62117)
    Source.FACEBOOK -> Color(0xFF1877F2)
    Source.TIKTOK -> Color(0xFF25C2D0)
    Source.X -> Color(0xFF657786)
    Source.LINKEDIN -> Color(0xFF0A66C2)
    Source.WEB -> Color(0xFF5E6AD2)
    Source.IMAGE -> Color(0xFF2E7D32)
    Source.VIDEO -> Color(0xFF7B1FA2)
    Source.FILE -> Color(0xFF546E7A)
    Source.NOTE -> Color(0xFFD99A00)
}

fun Source.icon(): ImageVector = when (this) {
    Source.INSTAGRAM -> Icons.Filled.CameraAlt
    Source.YOUTUBE -> Icons.Filled.PlayCircle
    Source.FACEBOOK -> Icons.Filled.Groups
    Source.TIKTOK -> Icons.Filled.MusicNote
    Source.X -> Icons.Filled.AlternateEmail
    Source.LINKEDIN -> Icons.Filled.Work
    Source.WEB -> Icons.Filled.Language
    Source.IMAGE -> Icons.Filled.Image
    Source.VIDEO -> Icons.Filled.Movie
    Source.FILE -> Icons.Filled.Description
    Source.NOTE -> Icons.Filled.EditNote
}

fun ViewMode.icon(): ImageVector = when (this) {
    ViewMode.LIST -> Icons.AutoMirrored.Filled.ViewList
    ViewMode.GRID3 -> Icons.Filled.ViewModule
    ViewMode.GRID4 -> Icons.Filled.GridView
}
