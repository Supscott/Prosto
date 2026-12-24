package com.jestk.browser.ui

import android.app.ActivityManager.TaskDescription
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.imageLoader
import coil.request.ImageRequest
import com.jestk.browser.data.repository.SiteWindowTabRepository
import com.jestk.browser.domain.model.siteName
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.BrowserViewModel
import com.jestk.browser.ui.viewmodel.OpenSimpleWindow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val STATE_PAGE_URL = "com.jestk.browser.state.PAGE_URL"
private const val TASK_ICON_PX = 144

/** Keeps a window's WebViews across recreations of its Activity and releases them with it. */
private class SiteWindowWebViews(val pool: WebViewPool, private val release: (WebViewPool) -> Unit) : ViewModel() {
    override fun onCleared() = release(pool)
}

/**
 * The window of one home-screen shortcut, in a task of its own (`documentLaunchMode="intoExisting"`): a
 * separate card in Recents with the site's name and icon, and the same shortcut comes back to it. It is the
 * browser's screen without the dock, over its own tabs and WebViews, so nothing of it shows in the browser.
 */
class SiteWindowActivity : MainActivity() {
    private val shortcutUrl: String get() = intent.dataString.orEmpty()

    /** Where the window was when the system took it away. */
    private var restoredUrl: String? = null

    private val webViews by lazy {
        val factory =
            viewModelFactory {
                initializer { SiteWindowWebViews(container.createSiteWindowPool(), container::releaseSiteWindowPool) }
            }
        ViewModelProvider(this, factory)[SiteWindowWebViews::class.java]
    }

    override val webViewPool: WebViewPool get() = webViews.pool

    override fun createViewModel(): BrowserViewModel =
        ViewModelProvider(this, container.siteWindowViewModelFactory(webViewPool, shortcutUrl))[BrowserViewModel::class.java]

    override val handlesRedeliveredIntent: Boolean get() = true

    override fun onCreate(savedInstanceState: Bundle?) {
        restoredUrl = savedInstanceState?.getString(STATE_PAGE_URL)
        super.onCreate(savedInstanceState)
        if (!isFinishing) describeTask()
    }

    override fun handleIntent(intent: Intent?) {
        val url = shortcutUrl
        if (!isWebLink(url)) {
            finishAndRemoveTask()
            return
        }
        val state = viewModel.uiState.value
        // The same shortcut tapped again finds its window as it was left.
        if (state.simpleWindows.isNotEmpty() || state.isSimpleWindowOpening) return
        window.decorView.holdDrawingForSimpleWindow()
        viewModel.onEvent(OpenSimpleWindow(restoredUrl ?: url, shortcutUrl = url))
    }

    /** The browser keeps the time it was last on screen; a shortcut's window is not the browser. */
    override fun onReturnedToForeground() = Unit

    override fun saveBackgroundStamp(mediaActive: Boolean) = Unit

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val page = viewModel.uiState.value.currentUrl.takeIf(::isWebLink) ?: restoredUrl
        outState.putString(STATE_PAGE_URL, page)
    }

    /** [url] becomes a tab of the browser. In the foreground the browser comes up and this window goes. */
    internal fun openInBrowser(url: String, inBackground: Boolean) {
        if (inBackground) {
            val workspaceId = viewModel.uiState.value.activeWorkspaceId
            container.scope.launch { container.tabRepository.createTab(url = url, workspaceId = workspaceId) }
            return
        }
        startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url), this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finishAndRemoveTask()
    }

    /** What Recents shows for this task: the shortcut's name and the site's icon. */
    private fun describeTask() {
        val label = shortcutLabel()
        val tabId = SiteWindowTabRepository.tabIdFor(shortcutUrl)
        lifecycleScope.launch {
            viewModel.uiState
                .map { state -> state.tabs.find { it.id == tabId }?.faviconUrl }
                .distinctUntilChanged()
                .collect { favicon ->
                    @Suppress("DEPRECATION") // The builder that replaces it takes no bitmap.
                    setTaskDescription(TaskDescription(label, taskIcon(favicon, label)))
                }
        }
    }

    private fun shortcutLabel(): String =
        intent.getStringExtra(EXTRA_SHORTCUT_LABEL)
            ?: runCatching {
                ShortcutManagerCompat.getShortcuts(this, ShortcutManagerCompat.FLAG_MATCH_PINNED)
                    .find { it.id == shortcutUrl }?.shortLabel?.toString()
            }.getOrNull()
            ?: siteName(shortcutUrl)
            ?: shortcutUrl

    private suspend fun taskIcon(faviconUrl: String?, label: String): Bitmap {
        val model = FaviconManager.toImageModel(faviconUrl ?: FaviconManager.getCachedFaviconForUrl(shortcutUrl))
        val icon =
            model?.let {
                imageLoader.execute(ImageRequest.Builder(this).data(it).size(TASK_ICON_PX).allowHardware(false).build()).drawable
            }
        return icon?.toBitmap(TASK_ICON_PX, TASK_ICON_PX) ?: shortcutBitmap(null, label)
    }
}
