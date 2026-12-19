package com.jestk.browser.ui.overlays

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import com.jestk.browser.R

/**
 * One story of the tour: a title and one or two sentences under an animated [scene]
 * drawn from the story progress 0..1.
 */
internal data class TutorialSlide(
    @StringRes val title: Int,
    @StringRes val body: Int,
    /** The body for a dock on top, where the gestures point the other way. */
    @StringRes val topDockBody: Int = body,
    val durationMs: Int = 7000,
    val scene: @Composable (progress: Float) -> Unit,
)

internal val TutorialSlides: List<TutorialSlide> =
    listOf(
        TutorialSlide(R.string.tutorial_dock_title, R.string.tutorial_dock_body, topDockBody = R.string.tutorial_dock_body_top_dock, durationMs = DOCK_SCENE_DURATION_MS) { p ->
            TutorialDockScene(p)
        },
        TutorialSlide(
            R.string.tutorial_tabmenu_title,
            R.string.tutorial_tabmenu_body,
            durationMs = TAB_MENU_SCENE_DURATION_MS,
        ) { p ->
            TutorialTabMenuScene(p)
        },
        TutorialSlide(R.string.tutorial_folders_title, R.string.tutorial_folders_body, durationMs = FOLDER_SCENE_DURATION_MS) { p ->
            TutorialFolderScene(p)
        },
        TutorialSlide(
            R.string.tutorial_workspaces_title,
            R.string.tutorial_workspaces_body,
            topDockBody = R.string.tutorial_workspaces_body_top_dock,
            durationMs = WORKSPACE_SCENE_DURATION_MS,
        ) { p ->
            TutorialWorkspaceScene(p)
        },
        TutorialSlide(
            R.string.tutorial_incognito_title,
            R.string.tutorial_incognito_body,
            durationMs = INCOGNITO_SCENE_DURATION_MS,
        ) { p ->
            TutorialIncognitoScene(p)
        },
        TutorialSlide(
            R.string.tutorial_search_title,
            R.string.tutorial_search_body,
            durationMs = SEARCH_SCENE_DURATION_MS,
        ) { p ->
            TutorialSearchScene(p)
        },
        TutorialSlide(
            R.string.tutorial_protection_title,
            R.string.tutorial_protection_body,
            durationMs = PROTECTION_SCENE_DURATION_MS,
        ) { p ->
            TutorialProtectionScene(p)
        },
        TutorialSlide(
            R.string.tutorial_default_title,
            R.string.tutorial_default_body,
            durationMs = DEFAULT_SCENE_DURATION_MS,
        ) { p ->
            TutorialDefaultBrowserScene(p)
        },
    )
