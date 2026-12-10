package com.jestk.browser.ui.theme

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.jestk.browser.domain.model.Workspace
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme

/** Material You needs Android 12; below it [Workspace.WALLPAPER_COLOR] looks like the fallback colour. */
val isWallpaperColorSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

private val IncognitoSeed = Color(0xFF7C3AED)

/** Below this saturation a seed is a grey, and a tonal-spot palette would invent a hue for it. */
private const val GREY_SATURATION = 0.25f

private fun seedColorScheme(seed: Color, isDark: Boolean): ColorScheme {
    val max = maxOf(seed.red, seed.green, seed.blue)
    val saturation = if (max == 0f) 0f else (max - minOf(seed.red, seed.green, seed.blue)) / max
    return dynamicColorScheme(
        seedColor = seed,
        isDark = isDark,
        isAmoled = false,
        style = if (saturation < GREY_SATURATION) PaletteStyle.Neutral else PaletteStyle.TonalSpot,
    )
}

/** The whole app's colours for a workspace colour; `null` (previews) gives the fallback colour. */
@Composable
fun rememberWorkspaceColorScheme(workspaceColor: Int?, isDark: Boolean): ColorScheme {
    val context = LocalContext.current
    // New wallpaper colours arrive as a configuration change.
    val configuration = LocalConfiguration.current
    return remember(workspaceColor, isDark, context, configuration) {
        if (workspaceColor == Workspace.WALLPAPER_COLOR && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            val seed = workspaceColor?.takeIf { it != Workspace.WALLPAPER_COLOR } ?: Workspace.FALLBACK_COLOR
            seedColorScheme(Color(seed), isDark)
        }
    }
}

/** The colour that stands for a workspace on a dot or a badge. */
@Composable
fun workspaceSwatchColor(workspaceColor: Int): Color =
    if (workspaceColor == Workspace.WALLPAPER_COLOR) {
        rememberWorkspaceColorScheme(workspaceColor, isDark = false).primary
    } else {
        Color(workspaceColor)
    }

/** Incognito stays violet and dark whatever the workspace and the app theme are. */
@Composable
fun rememberIncognitoColorScheme(): ColorScheme = remember { seedColorScheme(IncognitoSeed, isDark = true) }

/** The accent of a workspace that is not necessarily the active one, in the current dark mode. */
@Composable
fun workspaceAccentColor(workspaceColor: Int): Color = rememberWorkspaceColorScheme(workspaceColor, LocalIsDarkTheme.current).primary

/** Theme of the dock: an incognito tab gets the dark violet one. */
@Composable
fun DockTheme(isIncognito: Boolean, content: @Composable () -> Unit) {
    val scheme = if (isIncognito) rememberIncognitoColorScheme() else MaterialTheme.colorScheme
    CompositionLocalProvider(
        LocalIsDarkTheme provides (LocalIsDarkTheme.current || isIncognito),
        LocalActiveWorkspaceColor provides scheme.primary,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
