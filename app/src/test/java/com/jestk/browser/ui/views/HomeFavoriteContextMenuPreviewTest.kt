package com.jestk.browser.ui.views

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeFavoriteContextMenuPreviewTest {
    private val workspaces =
        listOf(
            Workspace(id = "w1", name = "Work", color = 0xFF2F80ED.toInt()),
            Workspace(
                id = "w2",
                name = "A very long workspace name that must not push the row wider",
                color = 0xFFEB5757.toInt(),
            ),
        )

    @Composable
    private fun Frame(
        mode: ThemeMode,
        picker: Boolean,
        fontScale: Float = 1f,
    ) {
        val base = LocalDensity.current
        val dark = mode == ThemeMode.DARK
        Box(modifier = Modifier.width(400.dp).height(400.dp)) {
            JestkBrowserTheme(themeMode = mode) {
                CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(if (dark) Color(0xFF0E1513) else Color(0xFFE9F6F2)),
                    ) {
                        // The real container (scrim, positioning, card) with the enter animation
                        // off, so one frame shows the card. The Popup that hosts it in the app
                        // opens its own window, which a View draw does not capture.
                        HomeFavoriteContextMenu(
                            anchor = Offset(200f, 60f),
                            availableWorkspaces = workspaces,
                            canMove = true,
                            canDelete = true,
                            onCopyUrl = {},
                            onMoveToWorkspace = {},
                            onDelete = {},
                            onDismiss = {},
                            initialWorkspacePicker = picker,
                            animateIn = false,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun renderFavoriteContextMenuPreview() {
        renderComposePreview("home_favorite_context_menu_preview.png", width = 808, height = 808) {
            Column(modifier = Modifier.padding(4.dp)) {
                Row {
                    Frame(ThemeMode.LIGHT, picker = false)
                    Frame(ThemeMode.DARK, picker = false)
                }
                Row {
                    Frame(ThemeMode.LIGHT, picker = true)
                    Frame(ThemeMode.DARK, picker = true, fontScale = 1.3f)
                }
            }
        }
    }
}
