package com.jestk.browser.ui.app

import com.jestk.browser.ui.components.PillAction
import com.jestk.browser.ui.components.NoticePill
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.Motion
import kotlin.math.roundToInt
import com.jestk.browser.R
import com.jestk.browser.ui.components.swipeToDismissPill
import com.jestk.browser.ui.components.tabDisplayTitle
import com.jestk.browser.ui.launchExternalApp
import com.jestk.browser.ui.overlays.BlockedAdNavigationBanner
import com.jestk.browser.ui.overlays.ExternalAppNotificationPill
import com.jestk.browser.ui.overlays.PopupBlockedPill
import com.jestk.browser.ui.viewmodel.AllowPopupsForSite
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DismissPopupBlocked
import com.jestk.browser.ui.viewmodel.ExternalAppDismissReason
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.RecordOpenInAppDismissal
import com.jestk.browser.util.DownloadFileOpener

/** The notification pills over the page. They all move with the dock, and [dockLiftPx] raises them with a raised one: read in layout only. */
@Composable
internal fun AppNotificationPills(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    isBottomBarVisible: Boolean,
    dockLiftPx: () -> Float = { 0f },
) {
    val base = animateDpAsState(
        targetValue = noticeBottom(uiState.drawnChrome().bottom, isBottomBarVisible),
        animationSpec = dockSlideSpec(isShown = isBottomBarVisible),
        label = "NoticeBottom",
    )
    Box(Modifier.fillMaxSize().offset { IntOffset(0, -(dockLiftPx() + base.value.toPx()).roundToInt()) }) {
        NotificationPills(uiState, onEvent, isBottomBarVisible)
    }
}

/** The room the undo and download pills take under the other ones. */
internal fun BrowserUiState.lowerNoticesHeight(): Dp =
    (if (showUndoTabCloseSnackbar && recentlyClosedTab != null) 56.dp else 0.dp) +
        (if (showDownloadSnackbar && lastDownloadNotification != null) 56.dp else 0.dp)

@Composable
private fun BoxScope.NotificationPills(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    isBottomBarVisible: Boolean,
) {
    val context = LocalContext.current

    DomainGroupSuggestionHost(uiState, onEvent, isBottomBarVisible)
    LastTabPillHost(uiState, onEvent, isBottomBarVisible)

    // Undo Closed Tab Floating Notification Pill
    AnimatedVisibility(
        visible = uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null,
        enter = Motion.PillEnter,
        exit = Motion.PillExit,
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
    ) {
        val tab = uiState.recentlyClosedTab
        val tabTitle = tab?.let { tabDisplayTitle(it) }.orEmpty()
        val undoText = stringResource(R.string.undo)
        val closedText = stringResource(R.string.tab_closed)

        PillAutoDismissEffect(
            active = uiState.showUndoTabCloseSnackbar,
            restartKey = tab?.id,
            baseTimeoutMs = PILL_TIMEOUT_MS,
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
        enter = Motion.PillEnter,
        exit = Motion.PillExit,
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = if (uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null) 56.dp else 0.dp,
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
            baseTimeoutMs = PILL_TIMEOUT_MS,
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
                    download?.let {
                        DownloadFileOpener.openDownloadedFile(context, it)
                        onEvent(HomeUiEvent.DownloadSeen(it.id))
                    }
                } else {
                    onEvent(BrowserUiEvent.OpenDownloads)
                }
                onEvent(BrowserUiEvent.DismissDownloadSnackbar)
            }
        }
    }

    DownloadFailedPill(uiState, onEvent)
    FavoriteNoticePillHost(uiState, onEvent)
    PreviewsOffPillHost(uiState, onEvent)
    CachedPagePillHost(uiState, onEvent)

    // External App Floating Notification Pill
    AnimatedVisibility(
        visible = uiState.externalAppPrompt?.requiresConfirmation == false,
        enter = Motion.PillEnter,
        exit = Motion.PillExit,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(
                bottom = uiState.lowerNoticesHeight(),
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

    OpenInAppExclusionPillHost(uiState, onEvent)

    // Popup Blocked Floating Pill
    val popupBlocked = uiState.popupBlocked
    AnimatedVisibility(
        visible = popupBlocked != null,
        enter = Motion.PillEnter,
        exit = Motion.PillExit,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(
                bottom = uiState.lowerNoticesHeight(),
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
        ) + fadeIn(Motion.standard(Motion.SHORT2)),
        exit = slideOutVertically(
            targetOffsetY = { it + 200 },
            animationSpec = Motion.exit(),
        ) + fadeOut(Motion.standard(Motion.SHORT4)),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(
                bottom = uiState.lowerNoticesHeight() +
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
