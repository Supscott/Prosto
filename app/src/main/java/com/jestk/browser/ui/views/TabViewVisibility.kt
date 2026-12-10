package com.jestk.browser.ui.views

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView

/**
 * Shows [target], a child of [container], and hides every other tab's view. Hidden tabs are paused
 * like DuckDuckGo's onTabHidden(); the shown tab resumes.
 */
internal fun showOnlyTabView(
    container: ViewGroup,
    target: View,
    isHome: Boolean,
    pause: (View) -> Unit,
    resume: (View) -> Unit,
) {
    for (i in 0 until container.childCount) {
        val child = container.getChildAt(i)
        if (child !== target && child.visibility != View.GONE) {
            child.visibility = View.GONE
            pause(child)
        }
    }
    if (target.visibility == View.GONE) resume(target)
    target.visibility = if (isHome) View.INVISIBLE else View.VISIBLE
    // Reorders the children, so it must stay outside the indexed loop above.
    target.bringToFront()
}

/**
 * Resumes [view], just added to the tab container, unless it is hidden: [showOnlyTabView] resumes
 * that one when it shows it, and a switch resumes the incoming view once.
 */
internal fun resumeAttachedTabView(view: View, resume: () -> Unit) {
    if (view.visibility != View.GONE) resume()
}

internal fun WebView.safePause() {
    try {
        onPause()
    } catch (t: Throwable) {
        android.util.Log.w("WebViewContainer", "Failed to pause WebView", t)
    }
}

internal fun WebView.safeResume() {
    try {
        onResume()
    } catch (t: Exception) {
        android.util.Log.w("WebViewContainer", "Failed to resume WebView", t)
    }
}
