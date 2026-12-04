package com.jestk.browser.engine

import android.webkit.WebView
import com.jestk.browser.engine.adblock.BlockPageHistory

/**
 * The navigation a certificate was refused for was a Back step. [pastIndex] is the history index of
 * the nearest entry before the failed one, null when there is none.
 */
data class FailedBackStep(val pastIndex: Int?)

/** A Back step the app started from [fromIndex], kept until a new document or another load. */
internal data class StartedBackStep(val fromIndex: Int, val targetUrl: String, val failure: FailedBackStep)

/**
 * [WebView.goBackOrForward] by the negative [steps], noting the step in case the certificate of the
 * entry it goes to is refused. Main thread only.
 */
internal fun WebView.stepBack(steps: Int) {
    val list = copyBackForwardList()
    val target = list.currentIndex + steps
    (this as? NestedWebView)?.startedBackStep = list.getItemAtIndex(target)?.url?.let { url ->
        val titles = List(list.size) { list.getItemAtIndex(it)?.title }
        val past = BlockPageHistory.backSteps(titles, target)?.let { target + it }
        StartedBackStep(list.currentIndex, url, FailedBackStep(past))
    }
    goBackOrForward(steps)
}

/**
 * The Back step that the refused certificate of [failedUrl] ends, null for any other load. A refused
 * step leaves the WebView on the entry it started from.
 */
internal fun NestedWebView.takeFailedBackStep(failedUrl: String): FailedBackStep? {
    val step = startedBackStep ?: return null
    startedBackStep = null
    return step.failure.takeIf {
        failedUrl.substringBefore('#') == step.targetUrl.substringBefore('#') &&
            copyBackForwardList().currentIndex == step.fromIndex
    }
}
