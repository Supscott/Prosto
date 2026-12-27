package com.jestk.browser.ui.skin

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.jestk.browser.domain.model.ThemeTemplateMode
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.ProstoTypographyTokens

/** The theme's colour as Compose sees it. */
internal fun rgb(value: Int): Color = Color(0xFF000000.toInt() or value)

/** Runs [content] in the skin's colours and fonts; without a skin, unchanged. */
@Composable
internal fun SkinTheme(content: @Composable () -> Unit) {
    val skin = currentSkin() ?: return content()
    val colors = skin.template.colors
    val panel = rgb(colors.panel)
    val ink = rgb(colors.content)
    val accent = rgb(colors.accent)
    val background = rgb(colors.background)
    val scheme =
        MaterialTheme.colorScheme.copy(
            primary = accent,
            onPrimary = rgb(colors.accentContent),
            primaryContainer = panel,
            onPrimaryContainer = ink,
            background = background,
            onBackground = ink,
            surface = panel,
            onSurface = ink,
            onSurfaceVariant = lerp(ink, panel, 0.2f),
            surfaceContainerLowest = skin.pill.fill,
            surfaceContainerLow = panel,
            surfaceContainer = panel,
            surfaceContainerHigh = panel,
            surfaceContainerHighest = skin.menuButton.fill,
            inverseSurface = ink,
            outline = rgb(colors.outline),
        )
    val tokens = LocalProstoTypography.current
    val material = MaterialTheme.typography
    val type = remember(skin, tokens) { tokens.skinned(skin) }
    val materialType = remember(skin, material) { material.skinned(skin) }
    MaterialTheme(colorScheme = scheme, typography = materialType) {
        CompositionLocalProvider(
            LocalProstoTypography provides type,
            LocalIsDarkTheme provides (skin.template.mode == ThemeTemplateMode.DARK),
            content = content,
        )
    }
}

private fun TextStyle.of(family: FontFamily?, scale: Float): TextStyle =
    if (family == null) this else copy(fontFamily = family, fontSize = fontSize * scale, lineHeight = lineHeight * scale)

private fun ProstoTypographyTokens.skinned(skin: Skin) =
    copy(
        headlineXl = headlineXl.of(skin.titleFont, skin.titleScale),
        headlineLg = headlineLg.of(skin.titleFont, skin.titleScale),
        headlineSm = headlineSm.of(skin.textFont, skin.textScale),
        headlineMd = headlineMd.of(skin.textFont, skin.textScale),
        bodyLg = bodyLg.of(skin.textFont, skin.textScale),
        bodyMd = bodyMd.of(skin.textFont, skin.textScale),
        bodySm = bodySm.of(skin.textFont, skin.textScale),
        labelMd = labelMd.of(skin.textFont, skin.textScale),
        labelSm = labelSm.of(skin.textFont, skin.textScale),
    )

private fun Typography.skinned(skin: Skin) =
    copy(
        titleLarge = titleLarge.of(skin.textFont, skin.textScale),
        titleMedium = titleMedium.of(skin.textFont, skin.textScale),
        bodyLarge = bodyLarge.of(skin.textFont, skin.textScale),
        bodyMedium = bodyMedium.of(skin.textFont, skin.textScale),
        bodySmall = bodySmall.of(skin.textFont, skin.textScale),
        labelLarge = labelLarge.of(skin.textFont, skin.textScale),
        labelMedium = labelMedium.of(skin.textFont, skin.textScale),
        labelSmall = labelSmall.of(skin.textFont, skin.textScale),
    )
