package com.jestk.browser.ui.viewmodel.tabs

import com.jestk.browser.domain.model.ExternalAppPrompt
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.ui.viewmodel.ExternalAppDismissReason
import com.jestk.browser.ui.viewmodel.NavigationCommand
import com.jestk.browser.ui.viewmodel.OpenInAppExclusionPrompt
import java.util.concurrent.ConcurrentHashMap

internal class ExternalAppPrompts(
    ctx: TabCoordinatorContext,
) {
    private val getCurrentState = ctx.getCurrentState
    private val updateUiState = ctx.updateUiState
    private val dismissedExternalAppDomains = ctx.dismissedExternalAppDomains
    private val pendingExternalAppPrompts = ctx.pendingExternalAppPrompts
    private val timedOutExternalAppDomains = ctx.timedOutExternalAppDomains
    private val emitNavigation = ctx.emitNavigation

    fun handleExternalAppOffered(
        tabId: String,
        prompt: ExternalAppPrompt,
        userInitiated: Boolean = false
    ) {
        val current = getCurrentState()
        if (current.tabs.none { it.id == tabId }) return

        // An app that is not installed gets no pill: a tap opens its Play page at once.
        if (!prompt.isInstalled) {
            if (userInitiated && current.activeTabId == tabId) emitNavigation(NavigationCommand.OpenStorePage(prompt))
            return
        }

        // A site the user opted out of, or with the banner hint off every site, gets no passive pill,
        // even after a tap on an ordinary link to it (userInitiated). A deliberate tap on the site's
        // own "Open in app" control arrives with requiresConfirmation and still asks. A tapped store
        // link loads nothing without its pill, so nothing holds that one back, an earlier swipe-away
        // included: a user gesture must never become a no-op.
        val answersTap = userInitiated && prompt.intentUri.startsWith("market:")
        val heldBack = !prompt.requiresConfirmation &&
            (OpenInAppExclusions.isExcluded(current.settings, prompt.domain) ||
                !current.settings.hints.isShown(Hint.OPEN_IN_APP))
        if (!answersTap && (heldBack || isExternalAppDomainSuppressed(tabId, prompt.domain, userInitiated))) {
            // A held-back web link must not become a dead tap: load it as if no app existed.
            prompt.webFallbackUrl?.let { emitNavigation(NavigationCommand.LoadUrl(it)) }
            return
        }

        if (current.activeTabId != tabId) {
            // Keep the offer for a background tab instead of dropping it: the user may switch
            // to that tab right after the link was opened in the background.
            // A confirmation dialog must not pop up later over a different screen.
            pendingExternalAppPrompts.putIfAbsent(tabId, prompt.copy(requiresConfirmation = false))
            return
        }

        val existing = current.externalAppPrompt
        if (existing != null) {
            // A passive hint never replaces a pending confirmation; a confirmation upgrades a hint.
            if (existing.requiresConfirmation && !prompt.requiresConfirmation) return
            if (existing.requiresConfirmation == prompt.requiresConfirmation &&
                areExternalAppDomainsEqual(existing.domain, prompt.domain)
            ) {
                return
            }
        }
        // Not through publish(): its "don't offer" question would not open the store.
        if (answersTap) updateUiState { it.copy(externalAppPrompt = prompt) } else publish(prompt)
    }

    /** After repeated swipe-aways a passive pill turns into the "don't offer" question. */
    private fun publish(prompt: ExternalAppPrompt) {
        val settings = getCurrentState().settings
        if (!prompt.requiresConfirmation && settings.hints.isShown(Hint.OPEN_IN_APP_QUESTION) &&
            OpenInAppExclusions.shouldAsk(settings, prompt.domain)
        ) {
            updateUiState { it.copy(openInAppExclusionPrompt = OpenInAppExclusionPrompt(prompt.tabId, prompt.domain)) }
        } else {
            updateUiState { it.copy(externalAppPrompt = prompt) }
        }
    }

    private fun areExternalAppDomainsEqual(domain1: String, domain2: String): Boolean =
        domain1 == domain2 ||
            com.jestk.browser.engine.ExternalAppResolver.areDomainAliases(domain1, domain2)

    private fun isExternalAppDomainSuppressed(
        tabId: String,
        domain: String,
        userInitiated: Boolean
    ): Boolean {
        // Explicit dismissal suppresses regardless of whether the navigation was user-initiated.
        if (isDomainInSuppressionMap(tabId, domain, dismissedExternalAppDomains)) {
            return true
        }
        // Timeout suppression suppresses passive offers, but deliberate user gestures bypass it.
        if (!userInitiated && isDomainInSuppressionMap(tabId, domain, timedOutExternalAppDomains)) {
            return true
        }
        return false
    }

    private fun isDomainInSuppressionMap(
        tabId: String,
        domain: String,
        suppression: MutableMap<String, MutableSet<String>>
    ): Boolean {
        val suppressed = suppression[tabId] ?: return false
        return suppressed.contains(domain) ||
            suppressed.any {
                com.jestk.browser.engine.ExternalAppResolver.areDomainAliases(it, domain)
            }
    }

    fun publishPendingExternalAppPrompt(tabId: String) {
        val prompt = pendingExternalAppPrompts.remove(tabId) ?: return
        if (isExternalAppDomainSuppressed(tabId, prompt.domain, userInitiated = false)) return
        val settings = getCurrentState().settings
        if (!settings.hints.isShown(Hint.OPEN_IN_APP) || OpenInAppExclusions.isExcluded(settings, prompt.domain)) return
        publish(prompt)
    }

    fun dismissExternalAppPrompt(reason: ExternalAppDismissReason = ExternalAppDismissReason.EXPLICIT) {
        val current = getCurrentState()
        val prompt = current.externalAppPrompt
        if (prompt != null) {
            when (reason) {
                ExternalAppDismissReason.TIMEOUT -> timedOutExternalAppDomains
                    .getOrPut(prompt.tabId) { ConcurrentHashMap.newKeySet() }
                    .add(prompt.domain)
                ExternalAppDismissReason.EXPLICIT -> dismissedExternalAppDomains
                    .getOrPut(prompt.tabId) { ConcurrentHashMap.newKeySet() }
                    .add(prompt.domain)
                ExternalAppDismissReason.TRANSIENT -> Unit
            }
            pendingExternalAppPrompts.remove(prompt.tabId)
        }
        updateUiState { it.copy(externalAppPrompt = null) }
    }
}
