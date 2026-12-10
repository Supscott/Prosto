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
 * Moves [target] into [container] when it is elsewhere, runs [configure], and shows it with
 * [showOnlyTabView]. The incoming view resumes once: a view added here resumes here, unless it is
 * hidden and [showOnlyTabView] resumes it.
 */
internal fun attachAndShowTabView(
    container: ViewGroup,
    target: View,
    isHome: Boolean,
    configure: () -> Unit,
    pause: (View) -> Unit,
    resume: (View) -> Unit,
) {
    val attaching = target.parent !== container
    if (attaching) {
        (target.parent as? ViewGroup)?.removeView(target)
        container.addView(target, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }
    configure()
    if (attaching && target.visibility != View.GONE) resume(target)
    showOnlyTabView(container, target, isHome, pause, resume)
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
