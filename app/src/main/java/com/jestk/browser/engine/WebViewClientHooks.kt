package com.jestk.browser.engine

import com.jestk.browser.domain.model.ExternalAppPrompt
import com.jestk.browser.engine.adblock.BlockPageAction

/**
 * What a [JestkWebViewClient] reads from and reports to its host. Every lambda is called when a
 * WebView callback fires, so the host's current settings and state apply.
 */
data class WebViewClientHooks(
    val isAdBlockerEnabled: () -> Boolean,
    val onPageStarted: (tabId: String, url: String) -> Unit,
    val onPageFinished: (tabId: String, url: String, title: String) -> Unit,
    val onNavigationStateChanged: (tabId: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    val onSnapshotReady: (tabId: String, path: String) -> Unit,
    val onThemeColorDetected: (tabId: String, color: Int?) -> Unit = { _, _ -> },
    val onThemeColorsDetected: (tabId: String, topColor: Int?, bottomColor: Int?, isSampled: Boolean) -> Unit = { _, _, _, _ -> },
    val isDarkTheme: (() -> Boolean)? = null,
    val onBlockedResource: ((url: String, isTracker: Boolean) -> Unit)? = null,
    val onTitleReceived: ((tabId: String, title: String) -> Unit)? = null,
    val isOpenInAppsEnabled: (() -> Boolean)? = null,
    val onExternalAppOffered: ((tabId: String, prompt: ExternalAppPrompt, userInitiated: Boolean) -> Unit)? = null,
    val isTrackingProtectionEnabled: (() -> Boolean)? = null,
    val onInsecureHttpWarning: ((tabId: String, url: String, hasGesture: Boolean) -> Unit)? = null,
    val isInsecureHostAllowed: ((host: String) -> Boolean)? = null,
    val isCleanPlayerEnabled: (() -> Boolean)? = null,
    val onCleanPlayerRequested: ((url: String) -> Boolean)? = null,
    val onBlockedAdNavigation: ((tabId: String, url: String) -> Unit)? = null,
    /** `$document` rules: whether the URL's host was allowed ("Proceed anyway") in this tab. */
    val isDocumentAllowed: ((url: String) -> Boolean)? = null,
    /** A button of the block page was tapped; the URL is the blocked page. */
    val onBlockPageAction: ((tabId: String, action: BlockPageAction, blockedUrl: String) -> Unit)? = null,
    val isAdRedirectProtectionEnabled: (() -> Boolean)? = null,
    /** A popunder was stopped: (tab, page the user tapped, destination). The popup pill reacts. */
    val onPopunderBlocked: ((tabId: String, openerUrl: String?, blockedUrl: String) -> Unit)? = null,
    val isAllowedAdNavigation: ((url: String) -> Boolean)? = null,
    val isAutoConsentEnabled: (() -> Boolean)? = null,
    val onRenderProcessGone: ((tabId: String) -> Unit)? = null,
    /** The page shows its first visible frame, or finished loading without reporting one. */
    val onFirstVisibleFrame: ((tabId: String) -> Unit)? = null,
    /** A restored tab shows [url] as the HTTP cache had it, see [RestoredPageCheck]. */
    val onRestoredFromCache: ((tabId: String, url: String) -> Unit)? = null,
    /** A main-frame app link loaded nothing; [page] is what the WebView still shows, if anything. */
    val onAppLinkCancelled: ((tabId: String, page: PageUnderneath?) -> Unit)? = null,
)
