package com.jestk.browser.ui.app

import com.jestk.browser.ui.components.PillAction
import com.jestk.browser.ui.components.NoticePill
import com.jestk.browser.ui.components.DockNoticeBottom
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.isVisible
import com.jestk.browser.ui.components.swipeToDismissPill
import com.jestk.browser.ui.components.tabDisplayTitle
import com.jestk.browser.ui.launchExternalApp
import com.jestk.browser.ui.overlays.BlockedAdNavigationBanner
import com.jestk.browser.ui.overlays.ExternalAppNotificationPill
import com.jestk.browser.ui.overlays.PopupBlockedPill
import com.jestk.browser.ui.overlays.UpdateNotificationCard
import com.jestk.browser.ui.viewmodel.AllowPopupsForSite
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DismissPopupBlocked
import com.jestk.browser.ui.viewmodel.ExternalAppDismissReason
import com.jestk.browser.ui.viewmodel.RecordOpenInAppDismissal
import com.jestk.browser.util.DownloadFileOpener

@Composable
internal fun BoxScope.AppNotificationPills(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    isBottomBarVisible: Boolean,
) {
    val context = LocalContext.current
    val snackbarBaseBottomOffset by animateDpAsState(
        targetValue = if (isBottomBarVisible) DockNoticeBottom else 16.dp,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "SnackbarBaseBottomOffset",
    )

    DomainGroupSuggestionHost(uiState, onEvent, isBottomBarVisible, snackbarBaseBottomOffset)
    LastTabPillHost(
        uiState = uiState,
        onEvent = onEvent,
        isBottomBarVisible = isBottomBarVisible,
        bottomOffset = snackbarBaseBottomOffset +
            (if (uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null) 56.dp else 0.dp) +
            (if (uiState.showDownloadSnackbar && uiState.lastDownloadNotification != null) 56.dp else 0.dp),
    )

    // Undo Closed Tab Floating Notification Pill
    AnimatedVisibility(
        visible = uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null,
        enter =
            fadeIn(tween(220, easing = FastOutSlowInEasing)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it },
        exit =
            fadeOut(tween(180, easing = FastOutSlowInEasing)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = snackbarBaseBottomOffset, start = 16.dp, end = 16.dp),
    ) {
        val tab = uiState.recentlyClosedTab
        val tabTitle = tab?.let { tabDisplayTitle(it) }.orEmpty()
        val undoText = stringResource(R.string.undo)
        val closedText = stringResource(R.string.tab_closed)

        PillAutoDismissEffect(
            active = uiState.showUndoTabCloseSnackbar,
            restartKey = tab?.id,
            baseTimeoutMs = 4500,
            containsIcons = false,
            containsControls = true,
            onDismiss = { onEvent(BrowserUiEvent.DismissUndoTabCloseSnackbar) },
        )

        NoticePill(
            modifier =
                Modifier
                    .wrapContentSize()
                    .swipeToDismissPill(tab?.id, onDismiss = { onEvent(BrowserUiEvent.DismissUndoTabCloseSnackbar) }),
        ) {
            val closedMessage = "$closedText: $tabTitle"
            Text(
                text = closedMessage,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            PillAction(undoText) { onEvent(BrowserUiEvent.UndoCloseTab) }
        }
    }

    // Download Floating Notification Pill
    AnimatedVisibility(
        visible = uiState.showDownloadSnackbar && uiState.lastDownloadNotification != null,
        enter =
            fadeIn(tween(220, easing = FastOutSlowInEasing)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it },
        exit =
            fadeOut(tween(180, easing = FastOutSlowInEasing)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = if (uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null) {
                        snackbarBaseBottomOffset + 56.dp
                    } else {
                        snackbarBaseBottomOffset
                    },
                    start = 16.dp,
                    end = 16.dp,
                ),
    ) {
        val download = uiState.lastDownloadNotification
        val defaultFileName = stringResource(R.string.download_default_filename)
        val fileName = download?.fileName?.ifEmpty { defaultFileName } ?: defaultFileName

        PillAutoDismissEffect(
            active = uiState.showDownloadSnackbar,
            restartKey = download?.id to download?.timestamp,
            baseTimeoutMs = 5000,
            containsIcons = true,
            containsControls = true,
            onDismiss = { onEvent(BrowserUiEvent.DismissDownloadSnackbar) },
        )

        NoticePill(
            modifier =
                Modifier
                    .wrapContentSize()
                    .swipeToDismissPill(download?.id, onDismiss = { onEvent(BrowserUiEvent.DismissDownloadSnackbar) }),
        ) {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            val isCompleted = download?.status == com.jestk.browser.domain.model.DownloadStatus.COMPLETED
            Text(
                text = if (isCompleted) {
                    stringResource(R.string.download_completed_notification, fileName)
                } else {
                    stringResource(R.string.download_in_progress_notification, fileName)
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            val action = if (isCompleted) R.string.download_action_open else R.string.download_action_details
            PillAction(stringResource(action)) {
                if (isCompleted) {
                    download?.let { DownloadFileOpener.openDownloadedFile(context, it) }
                } else {
                    onEvent(BrowserUiEvent.OpenDownloads)
                }
                onEvent(BrowserUiEvent.DismissDownloadSnackbar)
            }
        }
    }

    DownloadFailedPill(uiState, onEvent, snackbarBaseBottomOffset)
    FavoriteNoticePillHost(uiState, onEvent, snackbarBaseBottomOffset)

    // External App Floating Notification Pill
    AnimatedVisibility(
        visible = uiState.externalAppPrompt?.requiresConfirmation == false,
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it },
        exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(
                bottom = snackbarBaseBottomOffset +
                    (if (uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null) 56.dp else 0.dp) +
                    (if (uiState.showDownloadSnackbar && uiState.lastDownloadNotification != null) 56.dp else 0.dp),
                start = 16.dp,
                end = 16.dp
            ),
    ) {
        uiState.externalAppPrompt?.takeIf { !it.requiresConfirmation }?.let { prompt ->
            ExternalAppNotificationPill(
                prompt = prompt,
                onOpen = {
                    onEvent(BrowserUiEvent.OpenExternalApp(prompt))
                    context.launchExternalApp(prompt)
                },
                onDismiss = {
                    onEvent(BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.EXPLICIT))
                    onEvent(RecordOpenInAppDismissal(prompt.domain))
                },
                onTimeout = {
                    // A hint the user ignored must not block a later deliberate tap on the
                    // site's own "open in app" control.
                    onEvent(
                        BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.TIMEOUT)
                    )
                }
            )
        }
    }

    OpenInAppExclusionPillHost(uiState, onEvent, snackbarBaseBottomOffset)

    // Update Floating Notification Banner
    AnimatedVisibility(
        visible = uiState.updateState.isVisible,
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it },
        exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = snackbarBaseBottomOffset +
                        (if (uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null) 56.dp else 0.dp) +
                        (if (uiState.showDownloadSnackbar && uiState.lastDownloadNotification != null) 56.dp else 0.dp),
                    start = 16.dp,
                    end = 16.dp,
                ),
    ) {
        UpdateNotificationCard(
            state = uiState.updateState,
            onRedirect = { onEvent(BrowserUiEvent.RedirectToUpdate) },
            onDismiss = { onEvent(BrowserUiEvent.DismissUpdate) },
            onSkip = { onEvent(BrowserUiEvent.SkipUpdate) },
        )
    }

    // Popup Blocked Floating Pill
    val popupBlocked = uiState.popupBlocked
    AnimatedVisibility(
        visible = popupBlocked != null,
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it },
        exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(
                bottom = snackbarBaseBottomOffset +
                    (if (uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null) 56.dp else 0.dp) +
                    (if (uiState.showDownloadSnackbar && uiState.lastDownloadNotification != null) 56.dp else 0.dp),
                start = 16.dp,
                end = 16.dp,
            ),
    ) {
        if (popupBlocked != null) {
            PopupBlockedPill(
                promptKey = popupBlocked,
                onAllow = { onEvent(AllowPopupsForSite) },
                onDismiss = { onEvent(DismissPopupBlocked) },
            )
        }
    }

    // Blocked Ad Navigation Floating Banner
    val blockedNav = uiState.blockedAdNavigation
    AnimatedVisibility(
        visible = blockedNav != null,
        enter = slideInVertically(
            initialOffsetY = { it + 200 },
            animationSpec = spring(
                dampingRatio = 0.58f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) + fadeIn(animationSpec = tween(120)),
        exit = slideOutVertically(
            targetOffsetY = { it + 200 },
            animationSpec = tween(180, easing = FastOutSlowInEasing),
        ) + fadeOut(animationSpec = tween(150)),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(
                bottom = snackbarBaseBottomOffset +
                    (if (uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null) 56.dp else 0.dp) +
                    (if (uiState.showDownloadSnackbar && uiState.lastDownloadNotification != null) 56.dp else 0.dp) +
                    8.dp,
                start = 16.dp,
                end = 16.dp,
            ),
    ) {
        if (blockedNav != null) {
            BlockedAdNavigationBanner(
                url = blockedNav.url,
                onDismiss = { onEvent(BrowserUiEvent.DismissBlockedAdNavigation) },
                onConfirm = { onEvent(BrowserUiEvent.AllowBlockedAdNavigation) },
            )
        }
    }
}
