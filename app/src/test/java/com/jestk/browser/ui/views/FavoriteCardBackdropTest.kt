package com.jestk.browser.ui.views

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.CoilIdleTracker
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.components.DARK_ICON_BACKDROP_TAG
import com.jestk.browser.ui.overlays.SearchFavoritesSection
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * PRO-287: favorites on Home (first row) and in search (the card below). Each holds a black icon, a
 * blue icon, a failed one and a missing one; only the black icon gets the light backdrop, and only in
 * the dark theme.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FavoriteCardBackdropTest {
    private companion object {
        const val HOME = "home_favorites"
        const val SEARCH = "search_favorites"
    }

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @After
    fun tearDown() = CoilIdleTracker.uninstall()

    private fun discIcon(name: String, discColor: Int): String {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawCircle(32f, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = discColor })
        val file = File(composeRule.activity.cacheDir, name)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }

    private fun capture(isDark: Boolean, fileName: String, fontScale: Float = 1f) {
        val broken = File(composeRule.activity.cacheDir, "broken.png").apply { writeText("not an image") }
        val sites =
            listOf(
                "GitHub" to discIcon("black.png", 0xFF24292F.toInt()),
                "Blue" to discIcon("blue.png", Color.BLUE),
                "Broken" to broken.absolutePath,
                "Missing" to null,
            )
        val coil = CoilIdleTracker.install(composeRule.activity)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    Column(
                        Modifier.width(380.dp).background(MaterialTheme.colorScheme.surface).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(Modifier.testTag(HOME), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            sites.forEach { (title, icon) ->
                                FavoriteSquircleCard(
                                    item = PresetFavorite(title = title, url = "https://${title.lowercase()}.example", iconUrl = icon),
                                    isDark = isDark,
                                    onClick = {},
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Box(Modifier.testTag(SEARCH)) {
                            SearchFavoritesSection(
                                favorites = sites.map { (title, icon) ->
                                    FavoriteItem(title = title, url = "https://${title.lowercase()}.example", iconUrl = icon)
                                },
                                isDark = isDark,
                                onSelect = {},
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        coil.awaitIdle()
        val px = composeRule.activity.resources.displayMetrics.density
        composeRule.capturePreview(fileName, cropWidthPx = (380 * px).toInt(), cropHeightPx = (230 * px).toInt())
    }

    private fun backdropsIn(container: String): Int =
        composeRule
            .onAllNodes(hasTestTag(DARK_ICON_BACKDROP_TAG) and hasAnyAncestor(hasTestTag(container)), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .size

    @Test
    fun light_neitherCardHasABackdrop() {
        capture(false, "favorite_card_backdrop_light.png")
        assertThat(backdropsIn(HOME)).isEqualTo(0)
        assertThat(backdropsIn(SEARCH)).isEqualTo(0)
    }

    @Test
    fun dark_homeCardPutsABackdropBehindTheBlackIcon() {
        capture(true, "favorite_card_backdrop_dark.png")
        assertThat(backdropsIn(HOME)).isEqualTo(1)
    }

    @Test
    fun dark_searchCardPutsABackdropBehindTheBlackIcon() {
        capture(true, "favorite_card_backdrop_dark_search.png")
        assertThat(backdropsIn(SEARCH)).isEqualTo(1)
    }

    @Test
    fun darkLargeFont() = capture(true, "favorite_card_backdrop_dark_font13.png", fontScale = 1.3f)
}
