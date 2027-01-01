package com.jestk.browser.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jestk.browser.data.backup.BackupRepositoryImpl
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.DownloadRepositoryImpl
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.FrequentSitesRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.IncognitoAwareTabRepository
import com.jestk.browser.data.repository.SearchEngineRepositoryImpl
import com.jestk.browser.data.repository.SettingsBlockedRequestStats
import com.jestk.browser.data.repository.SettingsRepositoryImpl
import com.jestk.browser.data.repository.SharedPrefsDomainGroupDismissalStore
import com.jestk.browser.data.repository.SharedPrefsSitePermissionStore
import com.jestk.browser.data.repository.SiteAllowlistRepositoryImpl
import com.jestk.browser.data.repository.SiteWindowTabRepository
import com.jestk.browser.data.repository.UserScriptRepositoryImpl
import com.jestk.browser.data.repository.TabFolderRepositoryImpl
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.data.repository.WorkspaceRepositoryImpl
import com.jestk.browser.domain.repository.DownloadRepository
import com.jestk.browser.domain.repository.FavoriteRepository
import com.jestk.browser.domain.repository.FrequentSitesRepository
import com.jestk.browser.domain.repository.HistoryRepository
import com.jestk.browser.domain.repository.SearchEngineRepository
import com.jestk.browser.domain.repository.SettingsRepository
import com.jestk.browser.domain.repository.SiteAllowlistRepository
import com.jestk.browser.engine.adblock.FilterListControls
import com.jestk.browser.domain.repository.TabFolderRepository
import com.jestk.browser.domain.repository.TabRepository
import com.jestk.browser.domain.repository.UserScriptRepository
import com.jestk.browser.domain.repository.WorkspaceRepository
import com.jestk.browser.engine.AdBlockerEngine
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.SnapshotEngine
import com.jestk.browser.engine.WallpaperStore
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.download.DownloadLocations
import com.jestk.browser.engine.download.HoriDownloadManager
import com.jestk.browser.engine.EXIT_CLEANUP_PREFS
import com.jestk.browser.engine.ExitCleanup
import com.jestk.browser.engine.onTrimMemory
import com.jestk.browser.ui.viewmodel.BrowserViewModel
import com.jestk.browser.util.installedVersion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

interface AppContainer {
    val database: AppDatabase

    /** For work that outlives the screen that asked for it. */
    val scope: CoroutineScope
    val tabRepository: TabRepository
    val tabFolderRepository: TabFolderRepository
    val workspaceRepository: WorkspaceRepository
    val siteAllowlistRepository: SiteAllowlistRepository
    val userScriptRepository: UserScriptRepository
    val historyRepository: HistoryRepository
    val favoriteRepository: FavoriteRepository
    val settingsRepository: SettingsRepository
    val downloadRepository: DownloadRepository
    val downloadManager: HoriDownloadManager
    val searchEngineRepository: SearchEngineRepository
    val webViewPool: WebViewPool
    val viewModelFactory: ViewModelProvider.Factory

    /** The WebViews of one home-screen shortcut's window, apart from the browser's. */
    fun createSiteWindowPool(): WebViewPool

    fun releaseSiteWindowPool(pool: WebViewPool)

    /** A view model for the window of [shortcutUrl]: the browser's own, over tabs that live in memory. */
    fun siteWindowViewModelFactory(pool: WebViewPool, shortcutUrl: String): ViewModelProvider.Factory

    /** Passes the system's memory warning to every live pool. */
    val exitCleanup: ExitCleanup

    fun onTrimMemory(level: Int)

    /**
     * Releases the resources owned by the container: the pooled WebViews are destroyed and the
     * background scopes of the engine singletons are cancelled.
     *
     * The call is idempotent and safe: every engine recreates its scope lazily, so the app keeps
     * working if the container is used again after a shutdown.
     */
    fun shutdown()
}

/** A page and the popups it may open. */
private const val SITE_WINDOW_WEB_VIEWS = 3

class DefaultAppContainer(
    private val context: Context,
) : AppContainer {
    /** For the life of the process, as the download manager itself. */
    override val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        SnapshotEngine.init(context.applicationContext)
        FaviconManager.init(context.applicationContext)
        WallpaperStore.init(context.applicationContext)
    }

    override val database: AppDatabase by lazy {
        AppDatabase.getInstance(context)
    }

    override val downloadRepository: DownloadRepository by lazy {
        DownloadRepositoryImpl(database.downloadDao(), deleteFileAt = { DownloadLocations.delete(context, it) })
    }

    override val downloadManager: HoriDownloadManager by lazy {
        HoriDownloadManager.getInstance(context, downloadRepository).also { manager ->
            // Not in the view model: a download may finish after the app was swiped away (APP-598).
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                manager.completedDownloads.collect { settingsRepository.setHomeDownload(it.id) }
            }
        }
    }

    private val webViewPoolDelegate =
        lazy {
            WebViewPool(context.applicationContext, downloadRepository, downloadManager)
        }

    override val webViewPool: WebViewPool by webViewPoolDelegate

    override val tabRepository: TabRepository by lazy {
        IncognitoAwareTabRepository(TabRepositoryImpl(database.tabDao()))
    }

    override val tabFolderRepository: TabFolderRepository by lazy {
        TabFolderRepositoryImpl(database.tabFolderDao())
    }

    override val workspaceRepository: WorkspaceRepository by lazy {
        WorkspaceRepositoryImpl(database.workspaceDao())
    }

    override val siteAllowlistRepository: SiteAllowlistRepository by lazy {
        SiteAllowlistRepositoryImpl(database.siteAllowlistDao())
    }

    override val userScriptRepository: UserScriptRepository by lazy {
        UserScriptRepositoryImpl(database.userScriptDao())
    }

    override val historyRepository: HistoryRepository by lazy {
        HistoryRepositoryImpl(database.historyDao())
    }

    override val favoriteRepository: FavoriteRepository by lazy {
        FavoriteRepositoryImpl(database.favoriteDao())
    }

    private val frequentSitesRepository: FrequentSitesRepository by lazy {
        FrequentSitesRepositoryImpl(database)
    }

    override val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(database.settingDao()).also {
            AdBlockerEngine.setBlockedRequestStats(SettingsBlockedRequestStats(it))
        }
    }

    override val searchEngineRepository: SearchEngineRepository by lazy {
        SearchEngineRepositoryImpl(database.searchEngineDao(), context = context.applicationContext)
    }

    private val contentBlockingControls by lazy { FilterListControls.create(context) }

    private val backupRepository by lazy {
        BackupRepositoryImpl(context.applicationContext.contentResolver, database, contentBlockingControls)
    }

    override val viewModelFactory: ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                BrowserViewModel(
                    tabRepository = tabRepository,
                    tabFolderRepository = tabFolderRepository,
                    workspaceRepository = workspaceRepository,
                    siteAllowlistRepository = siteAllowlistRepository,
                    userScriptRepository = userScriptRepository,
                    contentBlockingControls = contentBlockingControls,
                    backupRepository = backupRepository,
                    sitePermissionStore = SharedPrefsSitePermissionStore(context),
                    domainGroupDismissalStore = SharedPrefsDomainGroupDismissalStore(context),
                    historyRepository = historyRepository,
                    favoriteRepository = favoriteRepository,
                    frequentSitesRepository = frequentSitesRepository,
                    settingsRepository = settingsRepository,
                    downloadRepository = downloadRepository,
                    downloadManager = downloadManager,
                    searchEngineRepository = searchEngineRepository,
                    webViewPool = webViewPool,
                    installedVersion = context::installedVersion,
                )
            }
        }

    private val siteWindowPools = mutableListOf<WebViewPool>()

    override fun createSiteWindowPool(): WebViewPool =
        WebViewPool(context.applicationContext, downloadRepository, downloadManager).also { pool ->
            pool.maxWebViews = minOf(pool.maxWebViews, SITE_WINDOW_WEB_VIEWS)
            siteWindowPools += pool
        }

    override fun releaseSiteWindowPool(pool: WebViewPool) {
        siteWindowPools -= pool
        pool.shutdown()
    }

    override fun siteWindowViewModelFactory(pool: WebViewPool, shortcutUrl: String): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                BrowserViewModel(
                    tabRepository = SiteWindowTabRepository(SiteWindowTabRepository.tabIdFor(shortcutUrl), tabRepository),
                    workspaceRepository = workspaceRepository,
                    siteAllowlistRepository = siteAllowlistRepository,
                    userScriptRepository = userScriptRepository,
                    contentBlockingControls = contentBlockingControls,
                    sitePermissionStore = SharedPrefsSitePermissionStore(context),
                    historyRepository = historyRepository,
                    favoriteRepository = favoriteRepository,
                    settingsRepository = settingsRepository,
                    downloadRepository = downloadRepository,
                    downloadManager = downloadManager,
                    searchEngineRepository = searchEngineRepository,
                    webViewPool = pool,
                )
            }
        }

    override val exitCleanup: ExitCleanup by lazy {
        ExitCleanup(
            context.getSharedPreferences(EXIT_CLEANUP_PREFS, Context.MODE_PRIVATE),
            clearHistory = {
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { historyRepository.clearHistory() }
            },
        )
    }

    override fun onTrimMemory(level: Int) {
        if (webViewPoolDelegate.isInitialized()) webViewPoolDelegate.value.onTrimMemory(level)
        siteWindowPools.forEach { it.onTrimMemory(level) }
    }

    override fun shutdown() {
        siteWindowPools.toList().forEach(::releaseSiteWindowPool)
        // The pool is created lazily: only tear it down when it was actually instantiated.
        if (webViewPoolDelegate.isInitialized()) {
            webViewPoolDelegate.value.shutdown()
        }
        SnapshotEngine.shutdown()
        FaviconManager.shutdown()
        AdBlockerEngine.shutdown()
    }
}
