package com.jestk.browser.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.SettingsRepositoryImpl
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.engine.ExternalAppResolver
import com.jestk.browser.engine.JestkWebViewClient
import com.jestk.browser.engine.WebViewClientHooks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * End-to-end (JVM) regression tests for the "Open in app" notification pipeline.
 *
 * These wire the real [BrowserViewModel] to a real [JestkWebViewClient] exactly like
 * `JestkApp`/`WebViewContainer` do, so they exercise the full chain:
 * WebKit callback -> resolver -> coordinator -> UI state.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ExternalAppFlowTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var tabRepo: TabRepositoryImpl
    private lateinit var historyRepo: HistoryRepositoryImpl
    private lateinit var favoriteRepo: FavoriteRepositoryImpl
    private lateinit var settingsRepo: SettingsRepositoryImpl
    private lateinit var context: Context

    private val redditUrl = "https://www.reddit.com/r/android/comments/123"

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        ExternalAppResolver.clearBrowserPackagesCache()
        db = AppDatabase.createInMemory(context)
        tabRepo = TabRepositoryImpl(db.tabDao(), testDispatcher)
        historyRepo = HistoryRepositoryImpl(db.historyDao(), testDispatcher)
        favoriteRepo = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher)
        settingsRepo = SettingsRepositoryImpl(db.settingDao(), testDispatcher)
        registerRedditApp()
        registerTelegramApp()
    }

    @After
    fun teardown() {
        ExternalAppResolver.clearBrowserPackagesCache()
        Dispatchers.resetMain()
        db.close()
    }

    private fun createViewModel(): BrowserViewModel =
        BrowserViewModel(
            tabRepository = tabRepo,
            historyRepository = historyRepo,
            favoriteRepository = favoriteRepo,
            settingsRepository = settingsRepo,
            ioDispatcher = testDispatcher,
        )

    /** Mirrors the production wiring in `JestkApp.onWebViewCreated`. */
    private fun createClient(viewModel: BrowserViewModel, tabId: String): JestkWebViewClient =
        JestkWebViewClient(
            tabId = tabId,
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { id, url -> viewModel.onEvent(BrowserUiEvent.OnPageStarted(id, url)) },
                onPageFinished = { id, url, title -> viewModel.onEvent(BrowserUiEvent.OnPageFinished(id, url, title)) },
                onNavigationStateChanged = { id, back, forward ->
                    viewModel.onEvent(BrowserUiEvent.OnNavigationStateChanged(id, back, forward))
                },
                onSnapshotReady = { _, _ -> },
                isOpenInAppsEnabled = { viewModel.uiState.value.settings.isOpenInAppsEnabled },
                onExternalAppOffered = { id, prompt, userInitiated ->
                    viewModel.onEvent(BrowserUiEvent.OnExternalAppOffered(id, prompt, userInitiated))
                },
            ),
            externalAppExecutor = { it.run() },
        )

    private fun registerRedditApp() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(redditUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.reddit.frontpage"
                name = "com.reddit.frontpage.MainActivity"
                applicationInfo = ApplicationInfo().apply {
                    packageName = "com.reddit.frontpage"
                    nonLocalizedLabel = "Reddit"
                }
            }
        }
        shadowOf(context.packageManager).addResolveInfoForIntent(intent, resolveInfo)
    }

    private fun registerTelegramApp() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=durov"))
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "org.telegram.messenger"
                name = "org.telegram.ui.LaunchActivity"
                applicationInfo = ApplicationInfo().apply {
                    packageName = "org.telegram.messenger"
                    nonLocalizedLabel = "Telegram"
                }
            }
        }
        shadowOf(context.packageManager).addResolveInfoForIntent(intent, resolveInfo)
    }

    private fun customSchemeRequest(url: String, isForMainFrame: Boolean): WebResourceRequest =
        object : WebResourceRequest {
            override fun getUrl(): Uri = Uri.parse(url)
            override fun isForMainFrame(): Boolean = isForMainFrame
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = true
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

    // ---------------------------------------------------------------------
    // Bug 1: navigating to a site from another app must offer the native app.
    // ---------------------------------------------------------------------

    @Test
    fun externalLink_pillAppears_whenUrlIsAlreadyOpenInRestoredTab() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()

            // First external launch (e.g. link tapped in Telegram).
            viewModel.onEvent(BrowserUiEvent.OpenNewTab(redditUrl))
            advanceUntilIdle()
            val tabId = viewModel.uiState.value.activeTabId!!
            val webView = WebView(context)
            val client = createClient(viewModel, tabId)

            client.onPageStarted(webView, redditUrl, null)
            assertThat(viewModel.uiState.value.externalAppPrompt).isNotNull()

            // The pill was dismissed by the user.
            viewModel.onEvent(BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.EXPLICIT))
            assertThat(viewModel.uiState.value.externalAppPrompt).isNull()

            // Later the user taps the same link in Telegram again.
            viewModel.onEvent(BrowserUiEvent.OpenNewTab(redditUrl))
            advanceUntilIdle()
            val reopenedTabId = viewModel.uiState.value.activeTabId!!

            client.onPageStarted(webView, redditUrl, null)

            // The notification must be offered again for a new external navigation.
            assertThat(viewModel.uiState.value.externalAppPrompt).isNotNull()
            assertThat(reopenedTabId).isEqualTo(tabId)
        }

    // ---------------------------------------------------------------------
    // Bug 2: a website's own "Open in app" control must open the app.
    // ---------------------------------------------------------------------

    @Test
    fun timedOutHint_doesNotBlockUserInitiatedHandoffFromSiteButton() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://example.com"))
            advanceUntilIdle()
            val tabId = viewModel.uiState.value.activeTabId!!
            val webView = WebView(context)
            val client = createClient(viewModel, tabId)

            // t.me-style page: a scripted, gesture-less attempt offers Telegram...
            client.handleExternalNavigation(
                webView,
                "tg://resolve?domain=durov",
                userInitiated = false,
            )
            assertThat(viewModel.uiState.value.externalAppPrompt).isNotNull()

            // ...the hint times out while the user does nothing...
            viewModel.onEvent(
                BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.TIMEOUT)
            )
            assertThat(viewModel.uiState.value.externalAppPrompt).isNull()

            // ...another passive attempt stays suppressed (no nagging)...
            client.handleExternalNavigation(
                webView,
                "tg://resolve?domain=durov",
                userInitiated = false,
            )
            assertThat(viewModel.uiState.value.externalAppPrompt).isNull()

            // ...but a deliberate tap on the site's own "Open in app" button works.
            client.handleExternalNavigation(
                webView,
                "tg://resolve?domain=durov",
                userInitiated = true,
            )
            assertThat(viewModel.uiState.value.externalAppPrompt).isNotNull()
            assertThat(viewModel.uiState.value.externalAppPrompt?.appPackage)
                .isEqualTo("org.telegram.messenger")
        }

    @Test
    fun explicitDismiss_suppressesSubsequentUserInitiatedHandoffOnSameTab() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://example.com"))
            advanceUntilIdle()
            val tabId = viewModel.uiState.value.activeTabId!!
            val webView = WebView(context)
            val client = createClient(viewModel, tabId)

            client.handleExternalNavigation(
                webView,
                "tg://resolve?domain=durov",
                userInitiated = true,
            )
            assertThat(viewModel.uiState.value.externalAppPrompt).isNotNull()

            // User explicitly clicked "X" to dismiss the pill
            viewModel.onEvent(
                BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.EXPLICIT)
            )
            assertThat(viewModel.uiState.value.externalAppPrompt).isNull()

            // Subsequent user tap must remain suppressed because the user explicitly dismissed it
            client.handleExternalNavigation(
                webView,
                "tg://resolve?domain=durov",
                userInitiated = true,
            )
            assertThat(viewModel.uiState.value.externalAppPrompt).isNull()
        }

    @Test
    fun deliberateTap_asksForConfirmation_andCancelDoesNotSuppressTheNextTap() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://example.com"))
            advanceUntilIdle()
            val tabId = viewModel.uiState.value.activeTabId!!
            val webView = WebView(context)
            val client = createClient(viewModel, tabId)

            client.handleExternalNavigation(webView, "tg://resolve?domain=durov", userInitiated = true)
            assertThat(viewModel.uiState.value.externalAppPrompt?.requiresConfirmation).isTrue()

            // A passive hint arriving meanwhile must not replace the pending confirmation.
            client.handleExternalNavigation(webView, "tg://resolve?domain=durov", userInitiated = false)
            assertThat(viewModel.uiState.value.externalAppPrompt?.requiresConfirmation).isTrue()

            // Cancel is transient: the user's next deliberate tap is offered again.
            viewModel.onEvent(BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.TRANSIENT))
            assertThat(viewModel.uiState.value.externalAppPrompt).isNull()
            client.handleExternalNavigation(webView, "tg://resolve?domain=durov", userInitiated = true)
            assertThat(viewModel.uiState.value.externalAppPrompt?.requiresConfirmation).isTrue()
        }

    @Test
    fun uninstalledApp_tapOpensItsPlayPage_andNothingElseOffersIt() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://example.com"))
            advanceUntilIdle()
            val client = createClient(viewModel, viewModel.uiState.value.activeTabId!!)
            val webView = WebView(context)
            val commands = mutableListOf<NavigationCommand>()
            val job = backgroundScope.launch { viewModel.navigationCommands.collect { commands += it } }
            runCurrent()
            // The market:// fallback a site declares itself, as Suno does (PRO-14).
            val url = "intent://suno.example/#Intent;scheme=suno;package=com.suno.android;" +
                "S.browser_fallback_url=market%3A%2F%2Fdetails%3Fid%3Dcom.suno.android;end"

            client.handleExternalNavigation(webView, url, userInitiated = false)
            runCurrent()
            assertThat(commands).isEmpty()

            assertThat(client.handleExternalNavigation(webView, url, userInitiated = true)).isTrue()
            runCurrent()
            val opened = commands.single() as NavigationCommand.OpenStorePage
            assertThat(opened.prompt.intentUri).isEqualTo("market://details?id=com.suno.android")
            assertThat(viewModel.uiState.value.externalAppPrompt).isNull()
            job.cancel()
        }

    @Test
    fun scriptedHandoff_staysAPassiveHint() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://example.com"))
            advanceUntilIdle()
            val tabId = viewModel.uiState.value.activeTabId!!
            val webView = WebView(context)
            val client = createClient(viewModel, tabId)

            client.handleExternalNavigation(webView, "tg://resolve?domain=durov", userInitiated = false)

            assertThat(viewModel.uiState.value.externalAppPrompt).isNotNull()
            assertThat(viewModel.uiState.value.externalAppPrompt?.requiresConfirmation).isFalse()
        }

    @Test
    fun customSchemeFromSubframe_offersAppInsteadOfDoingNothing() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://example.com"))
            advanceUntilIdle()
            val tabId = viewModel.uiState.value.activeTabId!!
            val webView = WebView(context)
            val client = createClient(viewModel, tabId)

            // Hidden iframe technique widely used by "Open in app" banners.
            val handled = client.shouldOverrideUrlLoading(
                webView,
                customSchemeRequest("tg://resolve?domain=durov", isForMainFrame = false),
            )

            assertThat(handled).isTrue()
            assertThat(viewModel.uiState.value.externalAppPrompt).isNotNull()
            assertThat(viewModel.uiState.value.externalAppPrompt?.appPackage)
                .isEqualTo("org.telegram.messenger")
        }

    @Test
    fun intentUrlWithBrowserFallback_loadsFallbackPage() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://example.com"))
            advanceUntilIdle()
            val tabId = viewModel.uiState.value.activeTabId!!
            val webView = WebView(context)
            val client = createClient(viewModel, tabId)

            val fallback = "https://example.com/app-not-installed"
            val intentUrl = "intent://open#Intent;scheme=myapp;S.browser_fallback_url=" +
                Uri.encode(fallback) + ";end"

            client.shouldOverrideUrlLoading(
                webView,
                customSchemeRequest(intentUrl, isForMainFrame = true),
            )

            assertThat(shadowOf(webView).lastLoadedUrl).isEqualTo(fallback)
        }

    private fun installLinearApp() {
        val component = android.content.ComponentName("app.linear", "app.linear.ui.MainActivity")
        val pm = shadowOf(context.packageManager)
        pm.addActivityIfNotPresent(component)
        pm.addIntentFilterForActivity(
            component,
            android.content.IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("https")
                addDataAuthority("linear.app", null)
                addDataPath("/auth/redirect", android.os.PatternMatcher.PATTERN_LITERAL)
            },
        )
    }

    @Test
    fun tappedAppOnlyWebLink_holdsTheNavigationForTheDialog_andNeverBecomesADeadTap() =
        runTest(testDispatcher) {
            installLinearApp()
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://linear.app/login"))
            advanceUntilIdle()
            val tabId = viewModel.uiState.value.activeTabId!!
            val commands = mutableListOf<NavigationCommand>()
            backgroundScope.launch(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)) {
                viewModel.navigationCommands.collect { commands += it }
            }
            val webView = WebView(context)
            val client = createClient(viewModel, tabId)
            val url = "https://linear.app/auth/redirect?code=abc"

            // PRO-15: the tap shows the dialog and the page does not load.
            assertThat(client.handleExternalNavigation(webView, url, userInitiated = true)).isTrue()
            val prompt = viewModel.uiState.value.externalAppPrompt
            assertThat(prompt?.requiresConfirmation).isTrue()
            assertThat(prompt?.webFallbackUrl).isEqualTo(url)

            // A link the app does not claim by exact path keeps loading in the browser.
            assertThat(client.handleExternalNavigation(webView, "https://linear.app/settings", userInitiated = true)).isFalse()

            // After the user explicitly turned the offers off, the same tap loads the page instead.
            viewModel.onEvent(BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.EXPLICIT))
            advanceUntilIdle()
            client.handleExternalNavigation(webView, url, userInitiated = true)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.externalAppPrompt).isNull()
            assertThat(commands).contains(NavigationCommand.LoadUrl(url))
        }
}
