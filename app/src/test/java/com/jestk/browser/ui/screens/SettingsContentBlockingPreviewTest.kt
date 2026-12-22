package com.jestk.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.ProtectionLevel
import com.jestk.browser.domain.model.SiteAllowlistEntry
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.adblock.ContentBlockingStatus
import com.jestk.browser.engine.adblock.FilterLanguage
import com.jestk.browser.engine.adblock.FilterListProblem
import com.jestk.browser.engine.adblock.OwnFilterList
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.AddOwnFilterList
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CancelStrictDownload
import com.jestk.browser.ui.viewmodel.RemoveSiteAllowlistEntry
import com.jestk.browser.ui.viewmodel.RemoveOwnFilterList
import com.jestk.browser.ui.viewmodel.SetFilterLanguage
import com.jestk.browser.ui.viewmodel.SetOwnFilterList
import com.jestk.browser.ui.viewmodel.SetProtectionLevel
import com.jestk.browser.ui.viewmodel.UpdateFilterListsNow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsContentBlockingPreviewTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val workspace = Workspace(id = "w-work", name = "Work", color = 0)
    private val unnamed = Workspace.DEFAULT_WORK

    private val sampleState = BrowserUiState(
        workspaces = listOf(Workspace.DEFAULT_PERSONAL, workspace, unnamed),
        contentBlocking = ContentBlockingStatus(
            level = ProtectionLevel.STRICT,
            lastUpdatedAt = 1_760_000_000_000L,
            ruleCount = 187_342,
            isUpdating = true,
            cosmeticSupported = false,
        ),
        siteAllowlist = listOf(
            SiteAllowlistEntry("example.com", null, 1L),
            SiteAllowlistEntry("news.example.org", workspace.id, 2L),
            SiteAllowlistEntry("shop.example.net", unnamed.id, 3L),
        ),
    )

    private fun show(state: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit = {}) {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                Column(Modifier.padding(16.dp)) {
                    SettingsContentBlockingSection(uiState = state, onEvent = onEvent)
                }
            }
        }
    }

    @Test
    fun section_showsStrictDownloadNoticeNetworkOnlyNoticeAndAllowlistScopes() {
        show(sampleState)

        composeRule.onNodeWithText("Strict lists are downloading. Standard protection is active until they finish.").assertExists()
        composeRule.onNodeWithText("Your WebView supports network blocking only.", substring = true).assertExists()
        composeRule.onNodeWithText("Rules: 187,342", substring = true).assertExists()
        composeRule.onNodeWithText("example.com").assertExists()
        composeRule.onNodeWithText("All workspaces").assertExists()
        composeRule.onNodeWithText("Work").assertExists()
        composeRule.onNodeWithText("Workspace 3").assertExists()
    }

    @Test
    fun section_hidesNoticesOnStandardWithCosmeticSupport() {
        show(BrowserUiState())

        composeRule.onNodeWithText("Standard").assertExists()
        composeRule.onNodeWithText("Strict lists are downloading.", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Your WebView supports network blocking only.", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Blocking is on everywhere.", substring = true).assertExists()
    }

    @Test
    fun strictDownloadShowsItsProgressAndTheCloseButtonCancelsIt() {
        var event: BrowserUiEvent? = null
        show(
            BrowserUiState(
                contentBlocking = ContentBlockingStatus(
                    level = ProtectionLevel.STRICT,
                    isUpdating = true,
                    downloadProgress = 0.42f,
                ),
            ),
        ) { event = it }

        composeRule.onNodeWithText("Strict lists are downloading: 42%", substring = true).assertExists()
        composeRule.onNodeWithContentDescription("Cancel the Strict download").performClick()
        assertThat(event).isEqualTo(CancelStrictDownload)
    }

    @Test
    fun failedStrictDownloadOffersRetry() {
        var event: BrowserUiEvent? = null
        show(
            BrowserUiState(contentBlocking = ContentBlockingStatus(level = ProtectionLevel.STRICT, hasError = true)),
        ) { event = it }

        composeRule.onNodeWithText("Could not download the Strict lists.", substring = true).assertExists()
        composeRule.onNodeWithText("Retry").performClick()
        assertThat(event).isEqualTo(UpdateFilterListsNow)
    }

    @Test
    fun failedStrictDownloadNamesTheFailingListAndReason() {
        show(
            BrowserUiState(
                contentBlocking = ContentBlockingStatus(
                    level = ProtectionLevel.STRICT,
                    hasError = true,
                    errorDetail = "adguard-tracking: out of memory",
                ),
            ),
        )

        composeRule.onNodeWithText("Details: adguard-tracking: out of memory").assertExists()
    }

    @Test
    fun levelSelectorAndRemoveAndUpdateNowEmitEvents() {
        val events = mutableListOf<BrowserUiEvent>()
        show(sampleState.copy(contentBlocking = ContentBlockingStatus(lastUpdatedAt = 1L))) { events += it }

        composeRule.onNodeWithText("Strict").performClick()
        composeRule.onNodeWithText("Update filter lists now").performClick()
        composeRule.onNodeWithContentDescription("Turn blocking back on for news.example.org").performClick()

        assertThat(events).containsExactly(
            SetProtectionLevel(ProtectionLevel.STRICT),
            UpdateFilterListsNow,
            RemoveSiteAllowlistEntry("news.example.org", workspace.id),
        ).inOrder()
    }

    private val languages = listOf(
        FilterLanguage("de", isOn = false),
        FilterLanguage("indic", isOn = false),
        FilterLanguage("ru", isOn = true, isPending = true),
        FilterLanguage("fr", isOn = true),
    )

    @Test
    fun languageRowNamesTheLanguagesThatAreOn_andItsListTogglesThem() {
        val events = mutableListOf<BrowserUiEvent>()
        show(BrowserUiState(contentBlocking = ContentBlockingStatus(languages = languages))) { events += it }

        composeRule.onNodeWithText("French, Russian").performClick()
        composeRule.onNodeWithText("Downloads when you are online.").assertExists()
        composeRule.onNodeWithText("Languages of India").assertExists()
        composeRule.onNodeWithText("German").performScrollTo().performClick()

        assertThat(events).containsExactly(SetFilterLanguage("de", true))
    }

    private val ownLists = listOf(
        OwnFilterList("own-1", "https://stanev.org/abp/adblock_bg.txt", "Bulgarian adblock list"),
        OwnFilterList("own-2", "https://example.org/filters.txt", problem = FilterListProblem.NOT_A_LIST),
    )

    @Test
    fun ownListsShowTheirProblemAndCanBeTurnedOffAndRemoved() {
        val events = mutableListOf<BrowserUiEvent>()
        show(BrowserUiState(contentBlocking = ContentBlockingStatus(languages = languages, ownLists = ownLists))) { events += it }

        composeRule.onNodeWithText("French, Russian, Bulgarian adblock list, example.org/filters.txt").performClick()
        composeRule.onNodeWithText("This is not a filter list. You need the link to the file itself.").assertExists()
        composeRule.onNodeWithText("Always on").assertExists()
        composeRule.onNodeWithText("Bulgarian adblock list").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Remove example.org/filters.txt").performScrollTo().performClick()

        assertThat(events).containsExactly(SetOwnFilterList("own-1", false), RemoveOwnFilterList("own-2")).inOrder()
    }

    @Test
    fun aListWithoutATitleIsCalledByItsSiteAndFile() {
        fun name(url: String) = OwnFilterList("own-1", url).displayName

        assertThat(name("https://example.org/a/b/filters.txt")).isEqualTo("example.org/…/filters.txt")
        assertThat(name("https://example.org/filters.txt")).isEqualTo("example.org/filters.txt")
        assertThat(name("https://small.oisd.nl/")).isEqualTo("small.oisd.nl")
    }

    @Test
    fun theFormAddsACompleteAddressAndRefusesABadOrKnownOne() {
        val events = mutableListOf<BrowserUiEvent>()
        show(BrowserUiState(contentBlocking = ContentBlockingStatus(languages = languages, ownLists = ownLists))) { events += it }
        composeRule.onNodeWithText("Filters").performClick()
        composeRule.onNodeWithText("Add your own list").performClick()
        val field = composeRule.onNode(hasSetTextAction())

        field.performTextInput("http://a.example/l.txt")
        composeRule.onNodeWithText("Add").performClick()
        composeRule.onNodeWithText("Enter an address that starts with https://").assertExists()
        field.performTextReplacement("example.org/filters.txt")
        composeRule.onNodeWithText("Add").performClick()
        composeRule.onNodeWithText("You have already added this list.").assertExists()
        assertThat(events).isEmpty()

        field.performTextReplacement("a.example/l.txt")
        composeRule.onNodeWithText("Add").performClick()

        assertThat(events).containsExactly(AddOwnFilterList("https://a.example/l.txt"))
        composeRule.onNodeWithText("Your lists").assertExists()
    }

    @Test
    fun renderLanguageFiltersLightPreview() = renderLanguages(ThemeMode.LIGHT, 1f, "settings_language_filters_light_preview.png")

    @Test
    fun renderLanguageFiltersDarkLargeFontPreview() = renderLanguages(ThemeMode.DARK, 1.3f, "settings_language_filters_dark_font13_preview.png")

    private fun renderLanguages(mode: ThemeMode, fontScale: Float, fileName: String) {
        renderComposePreview(
            fileName = fileName,
            width = 440,
            height = 1500,
            content = {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    JestkBrowserTheme(themeMode = mode) {
                        val status = ContentBlockingStatus(languages = languages, ownLists = ownLists, isUpdating = true)
                        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainer).padding(20.dp)) {
                            SettingsGroup { row { LanguageFiltersRow(status) {} } }
                            Spacer(Modifier.height(20.dp))
                            AddFilterListCard(existing = emptyList(), onAdd = {}, onCancel = {})
                            Spacer(Modifier.height(20.dp))
                            FiltersCard(status, onEvent = {}, onAdd = {}, onDone = {})
                        }
                    }
                }
            },
        )
    }

    @Test
    fun licencesRowExpandsToTheAttributions() {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                Column { LicensesRows(context = androidx.compose.ui.platform.LocalContext.current) }
            }
        }

        composeRule.onNodeWithText("MPL-2.0").assertDoesNotExist()
        composeRule.onNodeWithText("Open-source licences").performClick()
        composeRule.onNodeWithText("adblock-rust 0.13.9").assertExists()
        composeRule.onNodeWithText("MPL-2.0").assertExists()
        composeRule.onNodeWithText("uBlock Origin resources").assertExists()
    }

    @Test
    fun renderContentBlockingSectionLightPreview() = render(ThemeMode.LIGHT, "settings_content_blocking_light_preview.png")

    @Test
    fun renderContentBlockingSectionDarkPreview() = render(ThemeMode.DARK, "settings_content_blocking_dark_preview.png")

    private fun render(mode: ThemeMode, fileName: String) {
        renderComposePreview(
            fileName = fileName,
            width = 440,
            height = 1000,
            content = {
                JestkBrowserTheme(themeMode = mode) {
                    Column(
                        Modifier
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(20.dp),
                    ) {
                        SettingsContentBlockingSection(uiState = sampleState, onEvent = {})
                    }
                }
            },
        )
    }
}
