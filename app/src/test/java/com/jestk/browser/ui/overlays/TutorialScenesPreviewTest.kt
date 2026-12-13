package com.jestk.browser.ui.overlays

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the animated tutorial scenes as contact sheets: one scene at several story progress
 * values, top to bottom, so the whole motion can be reviewed in one PNG.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TutorialScenesPreviewTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val dockFrames = listOf(0f, 0.19f, 0.40f, 0.58f, 0.71f, 0.79f, 0.86f, 1f)
    private val workspaceFrames = listOf(0f, 0.18f, 0.34f, 0.47f, 0.60f, 0.70f, 0.76f, 1f)
    private val searchFrames = listOf(0f, 0.20f, 0.30f, 0.46f, 0.55f, 0.70f, 1f)
    private val protectionFrames = listOf(0f, 0.15f, 0.36f, 0.50f, 0.66f, 1f)
    private val defaultFrames = listOf(0f, 0.20f, 0.30f, 0.44f, 0.60f, 0.72f, 1f)
    private val incognitoFrames = listOf(0f, 0.34f, 0.48f, 0.56f, 0.63f, 0.68f, 0.72f, 0.80f, 0.93f)
    private val folderFrames = listOf(0f, 0.13f, 0.20f, 0.30f, 0.43f, 0.50f, 0.68f, 1f)

    @Test
    fun dockSceneLight() = renderSheet("tutorial_dock_scene_light_preview.png", isDark = false, dockFrames) { p ->
        TutorialDockScene(p)
    }

    @Test
    fun dockSceneDark() = renderSheet("tutorial_dock_scene_dark_preview.png", isDark = true, dockFrames) { p ->
        TutorialDockScene(p)
    }

    @Test
    fun folderSceneLight() = renderSheet("tutorial_folder_scene_light_preview.png", isDark = false, folderFrames) { p ->
        TutorialFolderScene(p)
    }

    @Test
    fun folderSceneDark() = renderSheet("tutorial_folder_scene_dark_preview.png", isDark = true, folderFrames) { p ->
        TutorialFolderScene(p)
    }

    @Test
    fun workspaceSceneLight() = renderSheet("tutorial_workspace_scene_light_preview.png", isDark = false, workspaceFrames) { p ->
        TutorialWorkspaceScene(p)
    }

    @Test
    fun workspaceSceneDark() = renderSheet("tutorial_workspace_scene_dark_preview.png", isDark = true, workspaceFrames) { p ->
        TutorialWorkspaceScene(p)
    }

    @Test
    fun searchSceneLight() = renderSheet("tutorial_search_scene_light_preview.png", isDark = false, searchFrames) { p ->
        TutorialSearchScene(p)
    }

    @Test
    fun searchSceneDark() = renderSheet("tutorial_search_scene_dark_preview.png", isDark = true, searchFrames) { p ->
        TutorialSearchScene(p)
    }

    @Test
    fun protectionSceneLight() = renderSheet("tutorial_protection_scene_light_preview.png", isDark = false, protectionFrames) { p ->
        TutorialProtectionScene(p)
    }

    @Test
    fun protectionSceneDark() = renderSheet("tutorial_protection_scene_dark_preview.png", isDark = true, protectionFrames) { p ->
        TutorialProtectionScene(p)
    }

    @Test
    fun defaultSceneLight() = renderSheet("tutorial_default_scene_light_preview.png", isDark = false, defaultFrames) { p ->
        TutorialDefaultBrowserScene(p)
    }

    @Test
    fun defaultSceneDark() = renderSheet("tutorial_default_scene_dark_preview.png", isDark = true, defaultFrames) { p ->
        TutorialDefaultBrowserScene(p)
    }

    @Test
    fun incognitoSceneLight() = renderSheet("tutorial_incognito_scene_light_preview.png", isDark = false, incognitoFrames) { p ->
        TutorialIncognitoScene(p)
    }

    @Test
    fun incognitoSceneDark() = renderSheet("tutorial_incognito_scene_dark_preview.png", isDark = true, incognitoFrames) { p ->
        TutorialIncognitoScene(p)
    }

    @Test
    fun dockSceneTopDock() = renderSheet("tutorial_dock_scene_top_dock_preview.png", isDark = false, dockFrames) { p ->
        AtTop { TutorialDockScene(p) }
    }

    @Test
    fun folderSceneTopDock() = renderSheet("tutorial_folder_scene_top_dock_preview.png", isDark = false, folderFrames) { p ->
        AtTop { TutorialFolderScene(p) }
    }

    @Test
    fun workspaceSceneTopDock() = renderSheet("tutorial_workspace_scene_top_dock_preview.png", isDark = false, workspaceFrames) { p ->
        AtTop { TutorialWorkspaceScene(p) }
    }

    @Test
    fun incognitoSceneTopDock() = renderSheet("tutorial_incognito_scene_top_dock_preview.png", isDark = true, incognitoFrames) { p ->
        AtTop { TutorialIncognitoScene(p) }
    }

    @Test
    fun defaultSceneTopDock() = renderSheet("tutorial_default_scene_top_dock_preview.png", isDark = false, defaultFrames) { p ->
        AtTop { TutorialDefaultBrowserScene(p) }
    }

    @Composable
    private fun AtTop(scene: @Composable () -> Unit) = CompositionLocalProvider(LocalMockDockAtTop provides true, content = scene)

    private fun renderSheet(
        name: String,
        isDark: Boolean,
        frames: List<Float>,
        scene: @Composable (Float) -> Unit,
    ) {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                Column(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    frames.forEach { p -> scene(p) }
                }
            }
        }
        composeRule.capturePreview(name)
    }
}
