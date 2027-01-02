package com.jestk.browser.engine

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.MutableContextWrapper
import android.media.AudioManager
import com.jestk.browser.util.findActivity
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.PageTextZoom
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.repository.DownloadRepository
import com.jestk.browser.engine.download.HoriDownloadManager
import com.jestk.browser.engine.media.HiddenMediaKeeper
import com.jestk.browser.engine.media.DockAudioTracker
import com.jestk.browser.engine.media.PausedStreamCloser
import com.jestk.browser.engine.media.TabMediaPanel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedDeque

class WebViewPool(
    internal val applicationContext: Context,
    var downloadRepository: DownloadRepository? = null,
    var downloadManager: HoriDownloadManager? = null
) {

    companion object {
        internal const val TAG = "WebViewPool"
    }

    var onDownloadStarted: ((DownloadItem) -> Unit)? = null
    var onDownloadFailed: ((fileName: String?, message: String) -> Unit)? = null
    var isAdBlockerEnabled: (() -> Boolean)? = null
    var isTrackingProtectionEnabled: (() -> Boolean)? = null
    var isCleanPlayerEnabled: (() -> Boolean)? = null
    var onCleanPlayerRequested: ((url: String) -> Boolean)? = null
    var onWebViewCreated: ((tabId: String, webView: WebView) -> Unit)? = null

    internal var isUserAgentMetadataSupported: () -> Boolean = {
        WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)
    }

    internal var userAgentMetadataGetter: (WebSettings) -> UserAgentMetadata? = { settings ->
        try {
            WebSettingsCompat.getUserAgentMetadata(settings)
        } catch (_: Throwable) {
            null
        }
    }

    internal var userAgentMetadataApplier: (WebSettings, UserAgentMetadata) -> Unit = { settings, metadata ->
        WebSettingsCompat.setUserAgentMetadata(settings, metadata)
    }

    internal var isMultiProfileSupported: () -> Boolean = {
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
    }

    internal var profileProvider: (String) -> Profile? = { profileName ->
        try {
            ProfileStore.getInstance().getOrCreateProfile(profileName)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to get or create profile $profileName", t)
            null
        }
    }

    internal var profileApplier: (WebView, String) -> Unit = { webView, profileName ->
        WebViewCompat.setProfile(webView, profileName)
    }

    internal var profileDeleter: (String) -> Boolean = { profileName ->
        try {
            ProfileStore.getInstance().deleteProfile(profileName)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to delete profile $profileName", t)
            false
        }
    }

    internal val pendingBlobDownloads = PendingBlobDownloads()

    /** Profiles whose HTTP cache quota was checked in this process. Main thread only. */
    internal val cacheSizedProfiles = HashSet<String>()

    internal val downloads = WebViewDownloads(
        applicationContext = applicationContext,
        pendingBlobDownloads = pendingBlobDownloads,
        downloadRepository = { downloadRepository },
        downloadManager = { downloadManager },
        activeScope = { activeScope() },
        onDownloadStarted = { item -> onDownloadStarted?.invoke(item) },
        onDownloadFailed = { fileName, message -> onDownloadFailed?.invoke(fileName, message) },
        profileOf = { webView -> (webView.tag as? String)?.let { tabProfiles[it] } }
    )

    internal val pool = ConcurrentHashMap<String, WebView>()
    internal val tabProfiles = ConcurrentHashMap<String, String>()
    private val _loadedTabIds = MutableStateFlow<Set<String>>(emptySet())
    val loadedTabIds: StateFlow<Set<String>> = _loadedTabIds.asStateFlow()

    fun getProfileForTab(tabId: String): String? = tabProfiles[tabId]

    private fun updateLoadedTabIds() {
        _loadedTabIds.value = pool.keys.toSet()
    }

    /**
     * Tabs whose WebView shows no page yet for the current navigation: a freshly created
     * WebView, or a navigation that started from Home. The UI keeps a placeholder (Home or the
     * tab snapshot) over such a tab until Chromium commits a visible frame, like Chrome's
     * paint holding, so the user never sees an empty viewport.
     */
    private val _awaitingFirstPaintTabIds = MutableStateFlow<Set<String>>(emptySet())
    val awaitingFirstPaintTabIds: StateFlow<Set<String>> = _awaitingFirstPaintTabIds.asStateFlow()

    fun markAwaitingFirstPaint(tabId: String) {
        _awaitingFirstPaintTabIds.update { it + tabId }
    }

    /** [tabId] committed a visible frame (`onPageCommitVisible`), finished loading, or will paint nothing. */
    fun markFirstPaint(tabId: String) {
        _awaitingFirstPaintTabIds.update { it - tabId }
    }

    /** Resets a tab whose Home hold ends in a download; false when the tab holds no Home. */
    var onHomeHoldDownload: ((tabId: String) -> Boolean)? = null

    /** A download started in a tab whose WebView has shown no page. */
    var onDownloadWithoutPage: ((tabId: String) -> Unit)? = null

    /** Live WebViews kept before the least recently used one is evicted (see [WebViewPoolSizing]). */
    internal var maxWebViews: Int = WebViewPoolSizing.maxWebViews(applicationContext)

    internal val spareWebView = SpareWebView { context, profileName -> createConfiguredWebView(context, profileName) }

    /** Saves the history of every live tab, so it survives the process being killed in the background. */
    fun saveAllStates() {
        pool.forEach { (tabId, webView) -> if (hasPage(webView) && !IncognitoProfile.isIncognito(tabProfiles[tabId])) WebViewStateStore.save(tabId, webView) }
    }

    /**
     * Restores the saved history of [tabId] into [webView] when its current page is [url] (then a
     * pending reload runs once); returns true when that loads [url]. Otherwise the caller loads
     * [url] itself, on top of any restored history, and a pending reload is dropped.
     */
    fun restoreSavedState(tabId: String, webView: WebView, url: String): Boolean {
        val reloadPending = WebViewStateStore.takeReloadPending(tabId)
        if (!WebViewStateStore.restore(tabId, webView)) return false
        val restoredUrl = webView.url?.takeIf { isSameDocument(it, url) } ?: return false
        (webView as? NestedWebView)?.loadedUrl = restoredUrl
        PageLoadTimer.onLoadRequested(tabId, restoredUrl)
        if (reloadPending) webView.reload()
        Log.d(TAG, "Restored saved history of tab $tabId")
        return true
    }

    internal fun hasPage(webView: WebView): Boolean {
        val url = (webView as? NestedWebView)?.loadedUrl ?: webView.url
        return !url.isNullOrBlank() && url != "about:blank"
    }

    private fun isSameDocument(a: String, b: String): Boolean = a.substringBefore('#').trimEnd('/') == b.substringBefore('#').trimEnd('/')

    fun isTabLoaded(tabId: String): Boolean = pool.containsKey(tabId)
    fun getLoadedTabIds(): Set<String> = pool.keys.toSet()

    internal val lruOrder = ConcurrentLinkedDeque<String>()
    internal val mediaPlayingTabs = ConcurrentHashMap.newKeySet<String>()

    /** The dock's mini-player and the tab menu's mute button (open ones only). */
    internal val tabMedia = TabMediaPanel(webViewOf = { pool[it] }, onPlayRequested = { tabId ->
        hiddenMedia.onPlayRequested(tabId)
        pool[tabId]?.let(pausedStreams::onPlay)
    })
    internal val pausedStreams: PausedStreamCloser =
        PausedStreamCloser(isMutedFromMenu = { view -> (view.tag as? String)?.let(tabMedia::isMutedFromMenu) == true })
    /** Keeps a hidden tab playing when the Background playback setting is on (PRO-524). */
    internal val hiddenMedia: HiddenMediaKeeper = HiddenMediaKeeper(
        webViewOf = { pool[it] },
        isMutedFromMenu = tabMedia::isMutedFromMenu,
        isMenuOpen = tabMedia::isWatching,
        onShown = tabMedia::onTabShown,
        protectFromEviction = { tabId, protect -> if (protect) mediaPlayingTabs.add(tabId) else mediaPlayingTabs.remove(tabId) },
    )
    internal var activeTabId: String? = null
        private set
    /** Which tab the dock's player button belongs to (APP-621). */
    internal val dockAudio = DockAudioTracker(
        webViewOf = { pool[it] },
        activeTabId = { activeTabId },
        hiddenPlayingTabIds = { hiddenMedia.playingTabIds.value },
        isHiddenPlaybackEnabled = { hiddenMedia.isEnabled() },
        isDeviceAudioActive = { applicationContext.getSystemService(AudioManager::class.java)?.isMusicActive != false },
        isPlayerOpen = { tabMedia.isOpen },
    )
    /** The WebView of the open Clean YouTube Player, for the headset's buttons. */
    internal val cleanPlayer = MutableStateFlow<WebView?>(null)
    internal var currentIsDark: Boolean? = null
        private set
    internal var siteDarkening = SiteDarkening()
    internal var textZoomPercent = PageTextZoom.DEFAULT
    internal var forceZoom = false

    private val scopeLock = Any()

    @Volatile
    private var coroutineScope: CoroutineScope = createScope()

    private fun createScope(): CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /**
     * Returns the scope that runs the background work of the pool, recreating it when it was
     * cancelled by [shutdown].
     *
     * The pool outlives the activities it renders into, so a shutdown must never leave it unable
     * to handle downloads: the scope is recreated lazily instead of staying dead.
     */
    internal fun activeScope(): CoroutineScope =
        synchronized(scopeLock) {
            val current = coroutineScope
            if (current.coroutineContext[Job]?.isActive == true) {
                current
            } else {
                createScope().also { coroutineScope = it }
            }
        }

    /**
     * Reports whether the background scope of the pool is running.
     * Used by the tests to verify the teardown contract of [shutdown].
     */
    internal fun isScopeActive(): Boolean = coroutineScope.coroutineContext[Job]?.isActive == true

    /**
     * Makes sure the pool owns a running scope, recreating it after a [shutdown].
     * Used by the tests to verify the teardown contract of [shutdown].
     */
    internal fun ensureScope(): Boolean = activeScope().coroutineContext[Job]?.isActive == true

    /**
     * Destroys the pool: every pooled WebView is released and the background scope is cancelled.
     *
     * The WebViews hold their Activity through a [MutableContextWrapper]; destroying them resets
     * the base context to the application context, so no Activity is leaked.
     *
     * The call is idempotent and safe for a live app: the scope is recreated lazily on the next
     * use, so the pool keeps working after a shutdown.
     */
    fun shutdown() {
        synchronized(scopeLock) {
            coroutineScope.cancel()
        }
        clearAll()
    }

    private fun runOnMainThread(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            Handler(Looper.getMainLooper()).post(action)
        }
    }

    fun setMediaPlaying(tabId: String, isPlaying: Boolean) {
        if (isPlaying) {
            mediaPlayingTabs.add(tabId)
            runOnMainThread {
                pool[tabId]?.let { wv ->
                    try { wv.onResume() } catch (t: Throwable) {
                        Log.w(TAG, "Failed to resume WebView for tab $tabId", t)
                    }
                }
            }
        } else {
            mediaPlayingTabs.remove(tabId)
        }
    }

    fun onTabActivated(tabId: String, isMediaPlaying: Boolean = false) {
        activeTabId = tabId
        touchLru(tabId)
        Log.d(TAG, "Activated tab $tabId (mediaPlaying=$isMediaPlaying, poolSize=${pool.size})")
        if (isMediaPlaying) {
            mediaPlayingTabs.add(tabId)
        }
        // No onResume here: the tab container resumes the WebView when it shows it.
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(
        tabId: String,
        context: Context? = null,
        profileName: String? = null,
        webPrefs: WebPrefs? = null, // null keeps what the WebView has
    ): WebView {
        touchLru(tabId)
        val activity = context?.findActivity()
        val isActivityDestroyed = activity != null && (activity.isDestroyed || activity.isFinishing)
        val targetContext = if (isActivityDestroyed) {
            applicationContext
        } else {
            activity ?: context ?: applicationContext
        }

        val existing = pool[tabId]
        if (existing != null) {
            val existingProfile = tabProfiles[tabId]
            if (profileName == existingProfile) {
                try {
                    val wrapper = existing.context as? MutableContextWrapper
                    if (wrapper != null && wrapper.baseContext != targetContext) {
                        wrapper.baseContext = targetContext
                    }
                    webPrefs?.let { followWebPrefs(existing, it) }
                    return existing
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to reuse existing WebView for tab $tabId, recreating", t)
                    removeWebView(tabId)
                }
            } else {
                Log.d(TAG, "Profile mismatch for tab $tabId ($existingProfile != $profileName), recreating")
                removeWebView(tabId)
            }
        }

        // Initialize with MutableContextWrapper using Activity context so Chromium can attach to Window
        // and display the soft keyboard when input fields are focused.
        val createStartedAt = android.os.SystemClock.elapsedRealtime()
        val spare = spareWebView.take(targetContext, profileName)
        val contextWrapper = MutableContextWrapper(targetContext)
        val webView = spare ?: try {
            createConfiguredWebView(contextWrapper, profileName)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to initialize WebView with Activity context, falling back to Application context", t)
            contextWrapper.baseContext = applicationContext
            createConfiguredWebView(contextWrapper, profileName)
        }

        currentIsDark?.let { applyThemeMode(webView, it) }
        applyTextZoom(webView, textZoomPercent)
        applyForceZoom(webView, forceZoom)
        webPrefs?.let { applyWebPrefs(webView, it) }
        webView.tag = tabId
        pool[tabId] = webView
        markAwaitingFirstPaint(tabId)
        if (profileName != null) {
            tabProfiles[tabId] = profileName
        } else {
            tabProfiles.remove(tabId)
        }
        updateLoadedTabIds()
        trimPool(tabId)
        val source = if (spare != null) "spare" else "new"
        Log.d(TAG, "Created WebView for tab $tabId ($source, ${android.os.SystemClock.elapsedRealtime() - createStartedAt}ms)")
        onWebViewCreated?.invoke(tabId, webView)
        if (activity != null && !isActivityDestroyed && !IncognitoProfile.isIncognito(profileName)) spareWebView.schedule(activity, profileName)
        return webView
    }

    fun updateThemeMode(isDark: Boolean) {
        currentIsDark = isDark
        pool.values.forEach { webView ->
            applyThemeMode(webView, isDark)
        }
    }

    fun detachFromParent(tabId: String) {
        pool[tabId]?.let { detachFromParent(it) }
    }

    fun detachFromParent(webView: WebView) {
        try {
            (webView.parent as? ViewGroup)?.removeView(webView)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to detach WebView from parent", t)
        }
    }

    fun getWebView(tabId: String): WebView? = pool[tabId]

    /**
     * Destroys the WebView of [tabId]. With [keepState] (eviction, workspace switch, move) its
     * history is saved first, so the tab comes back where it was (see [WebViewStateStore]).
     * Called off the main thread, all of it is posted there: WebView methods are @UiThread.
     */
    fun removeWebView(tabId: String, keepState: Boolean = true) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            runOnMainThread { removeWebView(tabId, keepState) }
            return
        }
        lruOrder.remove(tabId)
        mediaPlayingTabs.remove(tabId)
        if (activeTabId == tabId) {
            activeTabId = null
        }
        val profile = tabProfiles.remove(tabId)
        markFirstPaint(tabId)
        val webView = pool.remove(tabId) ?: return
        updateLoadedTabIds()
        if (keepState && !IncognitoProfile.isIncognito(profile) && hasPage(webView)) WebViewStateStore.save(tabId, webView)
        Log.d(TAG, "Removing WebView for tab $tabId")
        detachFromParent(webView)
        try {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            (webView as? NestedWebView)?.loadedUrl = null
            webView.clearHistory()
            (webView as? ViewGroup)?.removeAllViews()
            webView.webChromeClient = null
            webView.webViewClient = android.webkit.WebViewClient()
            (webView.context as? MutableContextWrapper)?.baseContext = applicationContext
            webView.destroy()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to destroy WebView for tab $tabId", t)
            try {
                (webView.context as? MutableContextWrapper)?.baseContext = applicationContext
            } catch (t2: Throwable) {
                Log.w(TAG, "Failed to reset baseContext for tab $tabId", t2)
            }
        }
    }

    /**
     * Forgets and destroys the WebView of [tabId] after its renderer died
     * (`onRenderProcessGone`). Such a WebView may only be destroyed, so unlike [removeWebView]
     * no navigation or history call is made on it.
     */
    fun discardCrashedWebView(tabId: String) {
        lruOrder.remove(tabId)
        mediaPlayingTabs.remove(tabId)
        if (activeTabId == tabId) activeTabId = null
        tabProfiles.remove(tabId)
        markFirstPaint(tabId)
        val webView = pool.remove(tabId) ?: return
        updateLoadedTabIds()
        detachFromParent(webView)
        try {
            (webView.context as? MutableContextWrapper)?.baseContext = applicationContext
            webView.destroy()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to destroy crashed WebView for tab $tabId", t)
        }
    }

    fun retainTabs(activeTabIds: Set<String>) {
        val toRemove = pool.keys().toList().filter { it !in activeTabIds && !WindowTransportHandler.isPopupPending(it) }
        toRemove.forEach { removeWebView(it) }
    }

    fun clearAll() {
        spareWebView.clear()
        lruOrder.clear()
        mediaPlayingTabs.clear()
        activeTabId = null
        tabProfiles.clear()
        val keys = pool.keys().toList()
        keys.forEach { removeWebView(it, keepState = false) }
        pool.clear()
        updateLoadedTabIds()
    }

    fun size(): Int = pool.size
}
