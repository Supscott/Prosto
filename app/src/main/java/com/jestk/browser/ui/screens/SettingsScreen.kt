package com.jestk.browser.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState

/**
 * Settings destination: a root list of categories, each opening a sub-screen of grouped lists.
 * Back returns from a sub-screen to the root before the Settings overlay itself is dismissed.
 */
@Composable
fun SettingsScreen(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    initialCategory: SettingsCategory? = null,
    initialTarget: SettingsTarget? = null,
) {
    val target = rememberSaveable { mutableStateOf(initialTarget) }
    var selected by rememberSaveable { mutableStateOf(initialTarget?.category ?: initialCategory) }
    // The category a link led from: Back returns there instead of to the root.
    var linkedFrom by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }
    val back = {
        selected = linkedFrom
        linkedFrom = null
    }

    BackHandler(enabled = selected != null) { back() }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        AnimatedContent(
            targetState = selected,
            transitionSpec = {
                val forward = targetState != null
                val offset = { width: Int -> if (forward) width / 4 else -width / 4 }
                (Motion.moving(slideInHorizontally(Motion.enterScreen()) { offset(it) }) + fadeIn(Motion.standard(Motion.MEDIUM1))) togetherWith
                    (Motion.moving(slideOutHorizontally(Motion.exitScreen()) { -offset(it) }) + fadeOut(Motion.standard(Motion.SHORT2)))
            },
            modifier = Modifier.fillMaxSize(),
            label = "settingsCategory",
        ) { category ->
            Column(modifier = Modifier.fillMaxSize()) {
                if (category == null) {
                    ScreenBackButton(onClick = { onEvent(BrowserUiEvent.DismissOverlay) })
                    SettingsCategoryList(
                        uiState = uiState,
                        onEvent = onEvent,
                        onSelect = { selected = it },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    ScreenBackButton(onClick = back)
                    CompositionLocalProvider(LocalSettingsTarget provides target) {
                        SettingsCategoryContent(
                            category = category,
                            uiState = uiState,
                            onEvent = onEvent,
                            modifier = Modifier.weight(1f),
                            onOpenCategory = {
                                linkedFrom = category
                                selected = it
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPreview(
    mode: ThemeMode,
    category: SettingsCategory?,
) {
    JestkBrowserTheme(themeMode = mode) {
        SettingsScreen(uiState = BrowserUiState(), onEvent = {}, initialCategory = category)
    }
}

@Preview(name = "Settings Root Light", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsScreenLightPreview() = SettingsPreview(ThemeMode.LIGHT, null)

@Preview(name = "Settings Root Dark", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsScreenDarkPreview() = SettingsPreview(ThemeMode.DARK, null)

@Preview(name = "Settings General Light", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsAppearanceLightPreview() = SettingsPreview(ThemeMode.LIGHT, SettingsCategory.APPEARANCE)

@Preview(name = "Settings General Dark", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsAppearanceDarkPreview() = SettingsPreview(ThemeMode.DARK, SettingsCategory.APPEARANCE)

@Preview(name = "Settings Search Light", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsSearchLightPreview() = SettingsPreview(ThemeMode.LIGHT, SettingsCategory.SEARCH)

@Preview(name = "Settings Search Dark", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsSearchDarkPreview() = SettingsPreview(ThemeMode.DARK, SettingsCategory.SEARCH)

@Preview(name = "Settings Protection Light", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsProtectionLightPreview() = SettingsPreview(ThemeMode.LIGHT, SettingsCategory.PROTECTION)

@Preview(name = "Settings Protection Dark", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsProtectionDarkPreview() = SettingsPreview(ThemeMode.DARK, SettingsCategory.PROTECTION)

@Preview(name = "Settings About Light", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsAboutLightPreview() = SettingsPreview(ThemeMode.LIGHT, SettingsCategory.ABOUT)

@Preview(name = "Settings About Dark", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun SettingsAboutDarkPreview() = SettingsPreview(ThemeMode.DARK, SettingsCategory.ABOUT)
