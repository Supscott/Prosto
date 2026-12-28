package com.jestk.browser.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jestk.browser.domain.model.DownloadConfirmRequest
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.FeedbackPromptState
import com.jestk.browser.domain.model.InstalledVersion
import com.jestk.browser.domain.model.InsecureNavigationTarget
import com.jestk.browser.domain.repository.BackupRepository
import com.jestk.browser.domain.repository.DomainGroupDismissalStore
import com.jestk.browser.domain.repository.DownloadRepository
import com.jestk.browser.domain.repository.FavoriteRepository
import com.jestk.browser.domain.repository.FrequentSitesRepository
import com.jestk.browser.domain.model.FrequentSites
import com.jestk.browser.domain.repository.HistoryRepository
import com.jestk.browser.domain.repository.SearchEngineRepository
import com.jestk.browser.domain.repository.SettingsRepository
import com.jestk.browser.domain.repository.SitePermissionStore
import com.jestk.browser.domain.repository.SiteAllowlistRepository
import com.jestk.browser.domain.repository.TabFolderRepository
import com.jestk.browser.domain.repository.TabRepository
import com.jestk.browser.domain.repository.UserScriptRepository
import com.jestk.browser.domain.repository.WorkspaceRepository
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.preconnect
import com.jestk.browser.engine.profileNameFor
import com.jestk.browser.engine.download.HoriDownloadManager
import com.jestk.browser.ui.viewmodel.events.BackPressHandler
import com.jestk.browser.ui.viewmodel.events.BackupEventHandler
import com.jestk.browser.ui.viewmodel.events.DomainGroupEventHandler
import com.jestk.browser.ui.viewmodel.events.LibraryEventHandler
import com.jestk.browser.ui.viewmodel.events.MediaEventHandler
import com.jestk.browser.ui.viewmodel.events.OverlayEventHandler
import com.jestk.browser.ui.viewmodel.events.PageEventHandler
import com.jestk.browser.ui.viewmodel.events.SafetyEventHandler
import com.jestk.browser.engine.adblock.ContentBlockingControls
import com.jestk.browser.ui.viewmodel.events.ContentBlockingEventHandler
import com.jestk.browser.ui.viewmodel.events.SiteAllowlistEventHandler
import com.jestk.browser.ui.viewmodel.events.SettingsEventHandler
import com.jestk.browser.engine.WebViewSiteData
import com.jestk.browser.ui.viewmodel.events.SiteDataEventHandler
import com.jestk.browser.ui.viewmodel.events.UserScriptEventHandler
import com.jestk.browser.ui.viewmodel.events.TabEventHandler
import com.jestk.browser.util.UrlSecurityUtils
import com.jestk.browser.util.YouTubeUrlHelper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.ConcurrentHashMap

private const val PRECONNECT_DEBOUNCE_MS = 300L

class BrowserViewModel(
    private val tabRepository: TabRepository,
    private val historyRepository: HistoryRepository,
    private val favoriteRepository: FavoriteRepository,
    val settingsRepository: SettingsRepository,
    private val downloadRepository: DownloadRepository? = null,
    private val downloadManager: HoriDownloadManager? = null,
    private val searchEngineRepository: SearchEngineRepository? = null,
    private val webViewPool: WebViewPool? = null,
    val tabFolderRepository: TabFolderRepository? = null,
    val workspaceRepository: WorkspaceRepository? = null,
    private val siteAllowlistRepository: SiteAllowlistRepository? = null,
    private val contentBlockingControls: ContentBlockingControls? = null,
    sitePermissionStore: SitePermissionStore? = null,
    private val userScriptRepository: UserScriptRepository? = null,
    domainGroupDismissalStore: DomainGroupDismissalStore? = null,
    backupRepository: BackupRepository? = null,
    frequentSitesRepository: FrequentSitesRepository? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val currentTimeProvider: () -> Long = { System.currentTimeMillis() },
    private val installedVersion: () -> InstalledVersion? = { null },
) : ViewModel() {
    private val tabOperationMutex = Mutex()
    private val tabThemeColors = ConcurrentHashMap<String, Int>()
    private val preconnectPlanner = PreconnectPlanner(now = { android.os.SystemClock.elapsedRealtime() })
    private var preconnectJob: Job? = null

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    /**
     * Current vibration preference, read on demand so a toggle takes effect without restarting
     * the gesture that captured this view model.
     */
    val isVibrationEnabled: Boolean
        get() = _uiState.value.settings.isVibrationEnabled

    private val _navigationCommands = MutableSharedFlow<NavigationCommand>(extraBufferCapacity = 16)
    val navigationCommands: SharedFlow<NavigationCommand> = _navigationCommands.asSharedFlow()

    private val downloadCoordinator =
        DownloadCoordinator(
            downloadRepository = downloadRepository,
            downloadManager = downloadManager,
            updateUiState = { transform -> _uiState.update(transform) },
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            askBeforeDownload = { _uiState.value.settings.isAskBeforeDownloadEnabled },
        )

    private val searchCoordinator =
        SearchCoordinator(
            historyRepository = historyRepository,
            searchEngineRepository = searchEngineRepository,
            settingsRepository = settingsRepository,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            onSelectTab = { tabId -> tabCoordinator.activation.selectTab(tabId) },
            onOpenNewTab = { url -> onEvent(BrowserUiEvent.OpenNewTab(url)) },
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
        )

    internal val tabCoordinator =
        TabCoordinator(
            tabRepository = tabRepository,
            favoriteRepository = favoriteRepository,
            historyRepository = historyRepository,
            webViewPool = webViewPool,
            tabOperationMutex = tabOperationMutex,
            tabThemeColors = tabThemeColors,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            emitNavigation = this::emitNavigation,
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            tabFolderRepository = tabFolderRepository,
            workspaceRepository = workspaceRepository,
            frequentSitesRepository = frequentSitesRepository,
        )

    private val lastTabs = LastTabCoordinator.create(_uiState, tabCoordinator, currentTimeProvider)

    private val domainGroupEvents =
        DomainGroupEventHandler(
            tabCoordinator = tabCoordinator,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            scope = viewModelScope,
            store = domainGroupDismissalStore,
        )

    private val tabEvents =
        TabEventHandler(
            tabCoordinator = tabCoordinator,
            searchCoordinator = searchCoordinator,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            scope = viewModelScope,
            dispatch = this::onEvent,
            loadUrl = this::loadUrl,
            shouldWarnForInsecureUrl = this::shouldWarnForInsecureUrl,
            domainGroupEvents = domainGroupEvents,
            lastTabs = lastTabs,
            emitNavigation = this::emitNavigation,
        )

    private val overlayEvents =
        OverlayEventHandler(
            tabCoordinator = tabCoordinator,
            searchCoordinator = searchCoordinator,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            dispatch = this::onEvent,
            handleWebScroll = this::handleWebScroll,
            emitNavigation = this::emitNavigation,
        )

    private val pageEvents =
        PageEventHandler(
            tabCoordinator = tabCoordinator,
            searchCoordinator = searchCoordinator,
            updateUiState = { transform -> _uiState.update(transform) },
            emitNavigation = this::emitNavigation,
            loadUrl = this::loadUrl,
            submitSearch = this::submitSearch,
            schedulePreconnect = this::schedulePreconnect,
            getBypassCleanPlayerVideoId = { bypassCleanPlayerVideoId },
            setBypassCleanPlayerVideoId = { bypassCleanPlayerVideoId = it },
            loadHttpRetry = { loadUrl(it, hasGesture = false) },
        )

    private val libraryEvents =
        LibraryEventHandler(
            tabCoordinator = tabCoordinator,
            searchCoordinator = searchCoordinator,
            settingsRepository = settingsRepository,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            onHistoryCleared = domainGroupEvents::forget,
        )

    private val userScriptEvents =
        UserScriptEventHandler(userScriptRepository, { _uiState.value }, { _uiState.update(it) }, viewModelScope, ioDispatcher)

    private val settingsEvents =
        SettingsEventHandler(
            searchCoordinator = searchCoordinator,
            downloadCoordinator = downloadCoordinator,
            settingsRepository = settingsRepository,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            currentTimeProvider = currentTimeProvider,
            dismissDownloadSnackbar = this::dismissDownloadSnackbar,
            updateDefaultBrowserStatus = this::updateDefaultBrowserStatus,
            userScripts = userScriptEvents,
            backup = BackupEventHandler(backupRepository, { _uiState.update(it) }, viewModelScope),
            siteData = SiteDataEventHandler(webViewPool?.let(::WebViewSiteData), { _uiState.value }, { _uiState.update(it) }, viewModelScope),
        )

    private val siteAllowlistEvents =
        SiteAllowlistEventHandler(
            repository = siteAllowlistRepository,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            emitNavigation = this::emitNavigation,
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
        )

    private val contentBlockingEvents =
        ContentBlockingEventHandler(
            controls = contentBlockingControls,
            updateUiState = { transform -> _uiState.update(transform) },
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
        )

    internal val sitePermissions =
        SitePermissionController(
            store = sitePermissionStore,
            getState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
        )

    private val safetyEvents =
        SafetyEventHandler(
            tabCoordinator = tabCoordinator,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            loadUrl = this::loadUrl,
            emitNavigation = this::emitNavigation,
            siteAllowlistEvents = siteAllowlistEvents,
            sitePermissions = sitePermissions,
        )

    private val mediaEvents =
        MediaEventHandler(
            webViewPool = webViewPool,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            emitNavigation = this::emitNavigation,
            dispatch = this::onEvent,
            getBypassCleanPlayerVideoId = { bypassCleanPlayerVideoId },
            setBypassCleanPlayerVideoId = { bypassCleanPlayerVideoId = it },
        )

    private val backPress =
        BackPressHandler(
            tabCoordinator = tabCoordinator,
            searchCoordinator = searchCoordinator,
            getCurrentState = { _uiState.value },
            updateUiState = { transform -> _uiState.update(transform) },
            emitNavigation = this::emitNavigation,
            dispatch = this::onEvent,
        )

    init {
        webViewPool?.let { viewModelScope.bindWebViewPool(it, _uiState, downloadCoordinator, tabCoordinator.pageEvents, tabCoordinator.closing::closeTabLeftByDownload) }
        viewModelScope.launchDomainGroupSuggestions(_uiState, ioDispatcher)
        viewModelScope.launchSearchSuggestions(_uiState, ioDispatcher)
        viewModelScope.launch { _uiState.collect(sitePermissions::onStateChanged) }
        viewModelScope.launch { _uiState.collect { tabCoordinator.pageEvents.takeDueHttpRetry()?.let { loadUrl(it, hasGesture = false) } } }
        webViewPool?.let { pool -> viewModelScope.launchLeavingTabSnapshots(_uiState) { captureTabThumbnail(pool, it, ::onEvent) } }
        viewModelScope.launch(ioDispatcher) {
            restoreSession(
                workspaceRepository,
                settingsRepository,
                searchEngineRepository,
                _uiState,
                currentTimeProvider,
                tabCoordinator.sessionSync,
                userScriptRepository,
                installedVersion,
            )
            observeDatabaseFlows()
        }
    }

    override fun onCleared() {
        super.onCleared()
        webViewPool?.unbindViewModel()
    }

    var bypassCleanPlayerVideoId: String? = null

    fun shouldInterceptForCleanPlayer(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (!_uiState.value.settings.isCleanYouTubePlayerEnabled) return false
        val videoId = YouTubeUrlHelper.extractVideoId(url) ?: return false
        if (videoId == bypassCleanPlayerVideoId) {
            // Video was explicitly opened on YouTube; do not intercept it during loading/SPA states
            return false
        }
        // A different video is being navigated to; clear bypass and intercept it
        bypassCleanPlayerVideoId = null
        return true
    }

    private fun observeDatabaseFlows() {
        siteAllowlistEvents.observe()
        userScriptEvents.observe()
        contentBlockingEvents.observe()
        tabCoordinator.sessionSync.observeDatabaseFlows()
        searchCoordinator.observeDatabaseFlows()
        downloadCoordinator.observeDatabaseFlows()
        viewModelScope.launch(ioDispatcher) {
            settingsRepository.getBlockedAdsCount().collect { count ->
                _uiState.update { it.copy(blockedAdsCount = count) }
            }
        }
        viewModelScope.launch(ioDispatcher) {
            settingsRepository.getBlockedTrackersCount().collect { count ->
                _uiState.update { it.copy(blockedTrackersCount = count) }
            }
        }
    }

    fun incrementBlockedAds(count: Long = 1) {
        viewModelScope.launch(ioDispatcher) {
            settingsRepository.incrementBlockedAds(count)
        }
    }

    fun incrementBlockedTrackers(count: Long = 1) {
        viewModelScope.launch(ioDispatcher) {
            settingsRepository.incrementBlockedTrackers(count)
        }
    }

    fun onDownloadStarted(item: DownloadItem) {
        downloadCoordinator.onDownloadStarted(item)
    }

    fun onDownloadFailed(fileName: String?, message: String) = downloadCoordinator.onDownloadFailed(fileName, message)

    fun onDuplicateDownload(existing: DownloadItem, proceed: () -> Unit) = downloadCoordinator.onDuplicateDownload(existing, proceed)

    fun onConfirmDownload(request: DownloadConfirmRequest, proceed: () -> Unit) = downloadCoordinator.onConfirmDownload(request, proceed)

    fun dismissDownloadSnackbar() {
        downloadCoordinator.dismissDownloadSnackbar()
    }

    fun updateDefaultBrowserStatus(isDefault: Boolean) {
        _uiState.update {
            it.copy(isDefaultBrowser = isDefault)
        }
    }

    fun isInsecureHostAllowed(urlOrHost: String): Boolean {
        return UrlSecurityUtils.isInsecureHostAllowed(urlOrHost, _uiState.value.allowedInsecureHosts)
    }

    fun shouldWarnForInsecureUrl(url: String): Boolean {
        return url.isNotEmpty() && UrlSecurityUtils.isHttpUrl(url) && !isInsecureHostAllowed(url)
    }

    fun onReturnedToForeground(stamp: BackgroundStamp?, returnedWithLink: Boolean, mediaActiveNow: Boolean) {
        val now = currentTimeProvider()
        // The page that was open counts once for the return, before a fresh Home tab may replace it.
        if (stamp != null && now - stamp.atMs >= FrequentSites.AWAY_MS) {
            tabCoordinator.frequentSites.countReturn(_uiState.value.activeTab, now)
        }
        tabCoordinator.frequentSites.reshuffleIfDue(now)
        lastTabs.onReturnedToForeground(stamp, returnedWithLink || _uiState.value.isSimpleWindow, mediaActiveNow)
    }

    fun onAppResume() {
        val currentSettings = _uiState.value.settings
        if (currentSettings.feedbackPromptState == FeedbackPromptState.SNOOZED) {
            val visible = calculateFeedbackCardVisible(currentSettings, currentTimeProvider)
            if (visible != _uiState.value.isFeedbackCardVisible) {
                _uiState.update { it.copy(isFeedbackCardVisible = visible) }
            }
        }
    }

    fun onEvent(event: BrowserUiEvent) {
        event.usedFeature()?.let { settingsEvents.handle(FeatureTipEvent.Used(it)) }
        when (event) {
            is TabUiEvent -> tabEvents.handle(event)
            is OverlayUiEvent -> overlayEvents.handle(event)
            is PageUiEvent -> pageEvents.handle(event)
            is LibraryUiEvent -> libraryEvents.handle(event)
            is ContentBlockingUiEvent -> contentBlockingEvents.handle(event)
            is SettingsUiEvent -> settingsEvents.handle(event)
            is SafetyUiEvent -> safetyEvents.handle(event)
            is MediaUiEvent -> mediaEvents.handle(event)
            BrowserUiEvent.HandleBackPress -> backPress.handle()
        }
    }

    private fun emitNavigation(command: NavigationCommand) {
        tabCoordinator.pageEvents.dropHttpsUpgradeFor(command, _uiState.value.activeTabId)
        _navigationCommands.tryEmit(command)
    }

    private fun loadUrl(rawUrl: String, hasGesture: Boolean = true) {
        val state = _uiState.value
        val (finalUrl, matchedShortcutEngine, isHttpsAdded) =
            resolveUrlInput(rawUrl, state.searchEngines, state.settings.searchEngine)
        tabCoordinator.pageEvents.dropHttpsUpgrade(state.activeTabId)
        if (matchedShortcutEngine != null) {
            viewModelScope.launch(ioDispatcher) {
                settingsRepository.setSearchEngine(matchedShortcutEngine)
            }
        }

        if (shouldWarnForInsecureUrl(finalUrl)) {
            onEvent(
                BrowserUiEvent.ShowInsecureHttpWarning(
                    url = finalUrl,
                    tabId = _uiState.value.activeTabId,
                    target = InsecureNavigationTarget.ACTIVE_TAB,
                    hasGesture = hasGesture,
                )
            )
            return
        }

        if (shouldInterceptForCleanPlayer(finalUrl)) {
            val videoId = YouTubeUrlHelper.extractVideoId(finalUrl)
            if (videoId != null) {
                val startSeconds = YouTubeUrlHelper.extractStartTimeSeconds(finalUrl)
                onEvent(BrowserUiEvent.OpenCleanPlayer(videoId, finalUrl, startSeconds))
                return
            }
        }

        tabCoordinator.pageEvents.navigateToUrl(finalUrl, matchedShortcutEngine)
        if (isHttpsAdded) tabCoordinator.pageEvents.expectHttpsUpgrade(finalUrl)
    }

    /**
     * Warms the connection to what the user is typing (typed host or search engine) once typing
     * pauses, so the TLS handshake is done before Enter. See [PreconnectPlanner].
     */
    private fun schedulePreconnect(query: String) {
        val pool = webViewPool ?: return
        preconnectJob?.cancel()
        preconnectJob = viewModelScope.launch {
            delay(PRECONNECT_DEBOUNCE_MS)
            val state = _uiState.value
            val origin = preconnectPlanner.originToPreconnect(query) { state.settings.searchEngine.buildSearchUrl(it) }
                ?: return@launch
            val profileName = profileNameFor(state.activeTab, state.workspaces, state.activeWorkspaceId)
            pool.preconnect(origin, profileName)
        }
    }

    private fun submitSearch(query: String) {
        loadUrl(query)
    }

    private fun handleWebScroll(
        deltaY: Float,
        scrollY: Int = 0,
        viewportHeight: Int = 0,
    ) {
        _uiState.update { it.afterWebScroll(deltaY, scrollY, viewportHeight) }
    }

    fun switchWorkspace(workspaceId: String) {
        onEvent(BrowserUiEvent.SwitchWorkspace(workspaceId))
    }

    fun moveTabToWorkspace(tabId: String, targetWorkspaceId: String) {
        onEvent(BrowserUiEvent.MoveTabToWorkspace(tabId, targetWorkspaceId))
    }
}
