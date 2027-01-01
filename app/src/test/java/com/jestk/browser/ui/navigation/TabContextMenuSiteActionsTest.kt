package com.jestk.browser.ui.navigation

import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.SiteAllowlistEntry
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabMediaProbe
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.EnableBlockingForSite
import com.jestk.browser.ui.viewmodel.GoForwardTab
import com.jestk.browser.ui.viewmodel.OpenDisableBlockingPrompt
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.ui.viewmodel.SetTabWebPrefs
import com.jestk.browser.ui.viewmodel.ToggleSiteDarkening
import com.jestk.browser.ui.viewmodel.ToggleTabFavorite
import com.jestk.browser.ui.viewmodel.UnwatchTabMedia
import com.jestk.browser.ui.viewmodel.WatchTabMedia
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The favorite star and the site settings of the tab long-tap menu (moved out of the three-dots menu, PRO-194). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabContextMenuSiteActionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()
    private var dismissed = false

    private fun string(id: Int): String = RuntimeEnvironment.getApplication().getString(id)

    private fun show(base: BrowserUiState, tab: Tab, theme: ThemeMode = ThemeMode.LIGHT) {
        // The page has already answered the media probe, so the menu opens at once.
        val state = base.copy(tabMedia = base.tabMedia ?: TabMediaProbe(tab.id, null))
        composeRule.setContent {
            JestkBrowserTheme(themeMode = theme) {
                // Opening the menu starts the media watch; these tests are about the other actions.
                val actions = tabMenuSiteActions(tab, state) { if (it !is WatchTabMedia && it !is UnwatchTabMedia) events += it }
                TabContextMenu(
                    expanded = true,
                    onDismissRequest = { dismissed = true },
                    onCloseTab = {},
                    onCopyUrl = {},
                    isFavorite = actions.isFavorite,
                    onToggleFavorite = actions.onToggleFavorite,
                    isSiteAllowlisted = actions.isSiteAllowlisted,
                    onToggleBlocking = actions.onToggleBlocking,
                    onShareLink = {},
                    onReload = actions.onReload,
                    onForward = actions.onForward,
                    webPrefs = actions.webPrefs,
                    onWebPrefsChange = actions.onWebPrefsChange,
                    onFindInPage = actions.onFindInPage,
                    media = actions.media,
                    darkening = actions.darkening,
                )
            }
        }
    }

    private fun openSiteSettings() {
        composeRule.onNodeWithTag("tab_context_site_settings").performClick()
    }

    private fun node(tag: String) = composeRule.onNodeWithTag(tag)

    /** The active tab is "a"; an optional inactive tab is "b". Returns the state and its tabs. */
    private fun stateOf(
        activeUrl: String,
        inactiveUrl: String? = null,
        favorites: List<FavoriteItem> = emptyList(),
        allowlist: List<SiteAllowlistEntry> = emptyList(),
    ): Pair<BrowserUiState, List<Tab>> {
        val active = Tab(id = "a", url = activeUrl, title = "Active", isActive = true)
        val inactive = inactiveUrl?.let { Tab(id = "b", url = it, title = "Other") }
        val tabs = listOfNotNull(active, inactive)
        val state =
            BrowserUiState(
                currentUrl = activeUrl,
                pageTitle = "Active",
                tabs = tabs,
                activeTabId = "a",
                favorites = favorites,
                siteAllowlist = allowlist,
            )
        return state to tabs
    }

    @Test
    fun webTabOffersAddAndTapTogglesThatTabThenDismisses() {
        val (state, tabs) = stateOf("https://example.com/a")
        show(state, tabs.first())

        composeRule.onNodeWithContentDescription(string(R.string.menu_add_to_favorites)).performClick()

        assertThat(events).containsExactly(ToggleTabFavorite("a"))
        assertThat(dismissed).isTrue()
    }

    @Test
    fun inactiveTabMenuOffersReloadForThatTabAndDismisses() {
        val (state, tabs) = stateOf("https://example.com/a", inactiveUrl = "https://other.test/x")
        show(state, tabs.last())

        composeRule.onNodeWithContentDescription(string(R.string.reload_tab)).performClick()

        assertThat(events).containsExactly(ReloadTab("b"))
        assertThat(dismissed).isTrue()
    }

    @Test
    fun activeTabMenuReloadIsTiedToItsTabId() {
        val (state, tabs) = stateOf("https://example.com/a")
        show(state, tabs.first())

        composeRule.onNodeWithContentDescription(string(R.string.reload_tab)).performClick()

        assertThat(events).containsExactly(ReloadTab("a"))
    }

    @Test
    fun closeAndReloadShareTheTopRowCloseFirstAndLinkActionsTheBottomRow() {
        val (state, tabs) = stateOf("https://example.com/a", inactiveUrl = "https://other.test/x")
        show(state, tabs.last())

        fun pos(description: Int) =
            composeRule.onNodeWithContentDescription(string(description)).fetchSemanticsNode().positionInRoot
        val reload = pos(R.string.reload_tab)
        val close = pos(R.string.a11y_close_tab)
        val links = listOf(R.string.copy_link_url, R.string.share_link, R.string.menu_add_to_favorites).map(::pos)

        assertThat(reload.y).isEqualTo(close.y)
        assertThat(close.x).isLessThan(reload.x)
        assertThat(links.map { it.x }).isInStrictOrder()
        assertThat(links.map { it.y }.distinct()).hasSize(1)
        assertThat(links.first().y).isGreaterThan(close.y)
    }

    @Test
    fun tabThatWentBackOffersForwardBeforeReload() {
        val (state, tabs) = stateOf("https://example.com/a")
        show(state.copy(canGoForward = true), tabs.first())
        val forward = composeRule.onNodeWithContentDescription(string(R.string.tab_context_forward))
        val reload = composeRule.onNodeWithContentDescription(string(R.string.reload_tab))
        assertThat(forward.fetchSemanticsNode().positionInRoot.x).isLessThan(reload.fetchSemanticsNode().positionInRoot.x)

        forward.performClick()

        assertThat(events).containsExactly(GoForwardTab("a"))
        assertThat(dismissed).isTrue()
    }

    @Test
    fun tabWithNothingAheadHasNoForward() {
        val (state, tabs) = stateOf("https://example.com/a")
        show(state, tabs.first())
        node("tab_context_forward").assertDoesNotExist()
    }

    @Test
    fun backgroundTabGoesForwardOnlyWhileItIsLoaded() {
        val (base, tabs) = stateOf("https://example.com/a", inactiveUrl = "https://other.test/x")
        val other = tabs.last().copy(canGoForward = true)

        assertThat(tabMenuSiteActions(other, base) {}.onForward).isNull()
        tabMenuSiteActions(other, base.copy(loadedTabIds = setOf("b"))) { events += it }.onForward!!.invoke()

        assertThat(events).containsExactly(GoForwardTab("b"))
    }

    @Test
    fun inactiveTabMenuHasNoFindInPage() {
        val (state, tabs) = stateOf("https://example.com/a", inactiveUrl = "https://other.test/x")
        show(state, tabs.last())
        node("tab_context_find_in_page").assertDoesNotExist()
    }

    @Test
    fun activeTabMenuHasFindInPage() {
        val (state, tabs) = stateOf("https://example.com/a")
        show(state, tabs.first())
        node("tab_context_find_in_page").assertExists()
    }

    @Test
    fun siteSwitchesSitOnASecondPageAndBackReturns() {
        val (state, tabs) = stateOf("https://example.com/a")
        show(state, tabs.first())
        node("tab_context_blocking").assertDoesNotExist()

        openSiteSettings()
        node("tab_context_blocking").assertIsOn()
        node("tab_context_javascript").assertIsOn()
        node("tab_context_user_agent").assertIsOff()
        node("tab_context_close").assertDoesNotExist()
        node("tab_context_site_back").performClick()

        node("tab_context_close").assertExists()
        assertThat(events).isEmpty()
        assertThat(dismissed).isFalse()
    }

    @Test
    fun darkThemeOffersTheDarkeningSwitchForTheSite() {
        val (state, tabs) = stateOf("https://news.example.com/a")
        show(state, tabs.first(), theme = ThemeMode.DARK)

        openSiteSettings()
        node("tab_context_darkening").assertIsOn()
        node("tab_context_darkening").performClick()

        assertThat(events).containsExactly(ToggleSiteDarkening("https://news.example.com/a"))
        assertThat(dismissed).isTrue()
    }

    @Test
    fun aSiteWithoutDarkeningSaysSoAndTheSwitchIsOff() {
        val (base, tabs) = stateOf("https://news.example.com/a")
        show(base.copy(settings = base.settings.copy(darkeningOffSites = setOf("example.com"))), tabs.first(), theme = ThemeMode.DARK)

        composeRule.onNodeWithText(string(R.string.tab_context_darkening_off), substring = true).assertExists()
        openSiteSettings()
        node("tab_context_darkening").assertIsOff()
    }

    @Test
    fun lightThemeHasNoDarkeningSwitch() {
        val (state, tabs) = stateOf("https://example.com/a")
        show(state, tabs.first())

        openSiteSettings()
        node("tab_context_darkening").assertDoesNotExist()
    }

    @Test
    fun darkeningSwitchedOffInSettingsHidesTheSiteSwitch() {
        val (base, tabs) = stateOf("https://example.com/a")
        show(base.copy(settings = base.settings.copy(isSiteDarkeningEnabled = false)), tabs.first(), theme = ThemeMode.DARK)

        openSiteSettings()
        node("tab_context_darkening").assertDoesNotExist()
    }

    @Test
    fun savedPageOffersRemove() {
        val saved = FavoriteItem(id = 7, title = "Page", url = "https://example.com/a", workspaceId = Workspace.DEFAULT_PERSONAL_ID)
        val (state, tabs) = stateOf("https://example.com/a", favorites = listOf(saved))
        show(state, tabs.first())

        composeRule.onNodeWithContentDescription(string(R.string.menu_remove_from_favorites)).assertExists()
        composeRule.onNodeWithContentDescription(string(R.string.menu_add_to_favorites)).assertDoesNotExist()
    }

    @Test
    fun inactiveTabActsOnItsOwnPageNotTheActiveOne() {
        val saved = FavoriteItem(id = 7, title = "Other", url = "https://other.test/x", workspaceId = Workspace.DEFAULT_PERSONAL_ID)
        val (state, tabs) = stateOf("https://example.com/a", inactiveUrl = "https://other.test/x", favorites = listOf(saved))
        show(state, tabs.last())

        composeRule.onNodeWithContentDescription(string(R.string.menu_remove_from_favorites)).performClick()

        assertThat(events).containsExactly(ToggleTabFavorite("b"))
    }

    @Test
    fun blockingSwitchOfAnInactiveTabNamesThatTabsSite() {
        val (state, tabs) = stateOf("https://example.com/a", inactiveUrl = "https://www.other.test/x")
        show(state, tabs.last())
        composeRule.onNodeWithText(string(R.string.tab_context_blocking_off)).assertDoesNotExist()

        openSiteSettings()
        node("tab_context_blocking").performClick()

        assertThat(events).containsExactly(OpenDisableBlockingPrompt("https://www.other.test/x", Workspace.DEFAULT_PERSONAL_ID))
        assertThat(dismissed).isTrue()
    }

    @Test
    fun allowlistedSiteSaysBlockingIsOffAndTurnsItBackOn() {
        val entry = SiteAllowlistEntry("other.test", null, 1L)
        val (state, tabs) = stateOf("https://example.com/a", inactiveUrl = "https://www.other.test/x", allowlist = listOf(entry))
        show(state, tabs.last())
        composeRule.onNodeWithText(string(R.string.tab_context_blocking_off)).assertExists()

        openSiteSettings()
        node("tab_context_blocking").assertIsOff().performClick()

        assertThat(events).containsExactly(EnableBlockingForSite("https://www.other.test/x", Workspace.DEFAULT_PERSONAL_ID))
    }

    @Test
    fun blockingStateFollowsTheClickedTabsWorkspaceNotTheActiveOne() {
        // The active workspace is Personal and the site is switched off there only; the tab lives in Work.
        val entry = SiteAllowlistEntry("other.test", Workspace.DEFAULT_PERSONAL_ID, 1L)
        val workTab = Tab(id = "w", url = "https://www.other.test/x", title = "Other", workspaceId = Workspace.DEFAULT_WORK_ID)
        val state =
            BrowserUiState(
                currentUrl = "https://example.com/a",
                tabs = listOf(Tab(id = "a", url = "https://example.com/a", isActive = true), workTab),
                activeTabId = "a",
                activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                siteAllowlist = listOf(entry),
            )

        val actions = tabMenuSiteActions(workTab, state) { events += it }

        assertThat(actions.isSiteAllowlisted).isFalse()
        actions.onToggleBlocking!!.invoke()
        assertThat(events).containsExactly(OpenDisableBlockingPrompt("https://www.other.test/x", Workspace.DEFAULT_WORK_ID))
    }

    @Test
    fun incognitoTabHasNoStarButKeepsTheBlockingRow() {
        val incognito = Tab(id = "i", url = "https://secret.example/", title = "Secret", isIncognito = true)
        val state = BrowserUiState(currentUrl = "https://example.com/a", tabs = listOf(incognito), activeTabId = "x")

        val actions = tabMenuSiteActions(incognito, state) {}

        assertThat(actions.onToggleFavorite).isNull()
        assertThat(actions.isFavorite).isFalse()
        assertThat(actions.onToggleBlocking).isNotNull()
    }

    @Test
    fun homeAndAboutTabsOfferNoReload() {
        // The active tab on Home (no URL) and tabs on about: or other non-web pages: no Reload button.
        for (url in listOf("", "about:blank", "about:home", "chrome://version")) {
            val (state, tabs) = stateOf(url)
            assertThat(tabMenuSiteActions(tabs.first(), state) {}.onReload).isNull()
        }
        val (state, tabs) = stateOf("https://example.com/a", inactiveUrl = "about:blank")
        assertThat(tabMenuSiteActions(tabs.last(), state) {}.onReload).isNull()
        assertThat(tabMenuSiteActions(tabs.first(), state) {}.onReload).isNotNull()
    }

    @Test
    fun whileTheActiveTabLoadsItsReloadButtonStops() {
        val (state, tabs) = stateOf("https://example.com/a", inactiveUrl = "https://other.example/")
        val events = mutableListOf<BrowserUiEvent>()

        val loading = tabMenuSiteActions(tabs.first(), state.copy(isLoading = true)) { events += it }
        loading.onReload!!()
        val idle = tabMenuSiteActions(tabs.first(), state) { events += it }
        idle.onReload!!()

        assertThat(loading.isLoading).isTrue()
        assertThat(idle.isLoading).isFalse()
        assertThat(events).containsExactly(BrowserUiEvent.StopLoading, ReloadTab(tabs.first().id)).inOrder()
        // The state knows only the active tab's load.
        assertThat(tabMenuSiteActions(tabs.last(), state.copy(isLoading = true)) {}.isLoading).isFalse()
    }

    @Test
    fun homeAndInternalTabsHaveNeitherStarNorBlockingRow() {
        for (url in listOf("", "about:blank", "chrome://version")) {
            val (state, tabs) = stateOf("https://example.com/a", inactiveUrl = url)
            val actions = tabMenuSiteActions(tabs.last(), state) {}
            assertThat(actions.onToggleFavorite).isNull()
            assertThat(actions.onToggleBlocking).isNull()
            assertThat(actions.onReload).isNull()
        }
    }

    @Test
    fun theWebRowsSwitchThatTab() {
        val (state, tabs) = stateOf("https://a.com/")
        show(state, tabs.first())

        openSiteSettings()
        node("tab_context_javascript").performClick()

        assertThat(events).containsExactly(SetTabWebPrefs("a", WebPrefs(javaScript = false)))
        assertThat(dismissed).isTrue()
    }
}
