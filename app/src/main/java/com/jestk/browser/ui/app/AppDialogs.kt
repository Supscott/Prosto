package com.jestk.browser.ui.app

import androidx.compose.runtime.Composable
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.profileNameFor
import com.jestk.browser.ui.overlays.FeedbackBottomSheet
import com.jestk.browser.ui.overlays.FolderEditBottomSheet
import com.jestk.browser.ui.overlays.ImageContextMenuModal
import com.jestk.browser.ui.overlays.LinkContextMenuModal
import com.jestk.browser.ui.overlays.TutorialStoriesScreen
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState

@Composable
internal fun AppDialogs(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    webViewPool: WebViewPool,
) {
    // Link Context Menu Floating Modal
    uiState.linkContextMenuUrl?.let { linkUrl ->
        LinkContextMenuModal(
            url = linkUrl,
            anchor = uiState.contextMenuAnchor,
            onEvent = onEvent,
        )
    }

    // Image Context Menu Floating Modal
    uiState.selectedImageUrl?.let { imageUrl ->
        ImageContextMenuModal(
            imageUrl = imageUrl,
            linkUrl = uiState.imageContextMenuLinkUrl,
            anchor = uiState.contextMenuAnchor,
            onEvent = onEvent,
            onDownloadImage = { url ->
                // A menu action is already a decision: no confirmation card.
                webViewPool.downloads.handleDownload(
                    url = url,
                    userAgent = null,
                    contentDisposition = null,
                    mimeType = "image/*",
                    contentLength = 0L,
                    webView = null,
                    confirmed = true,
                    profileName = profileNameFor(uiState.activeTab, uiState.workspaces, uiState.activeWorkspaceId),
                )
            },
        )
    }

    // Feedback Bottom Sheet Modal
    if (uiState.isFeedbackSheetVisible) {
        FeedbackBottomSheet(
            onDismiss = { onEvent(BrowserUiEvent.CloseFeedbackSheet) },
            onFeedbackSubmitted = {
                onEvent(BrowserUiEvent.DismissFeedbackPrompt)
                onEvent(BrowserUiEvent.CloseFeedbackSheet)
            },
        )
    }

    // Stories-style tutorial
    if (uiState.isTutorialVisible) {
        TutorialStoriesScreen(
            isDefaultBrowser = uiState.isDefaultBrowser,
            onDefaultBrowserChanged = { onEvent(BrowserUiEvent.UpdateDefaultBrowserStatus(it)) },
            onClose = { onEvent(HomeUiEvent.CloseTutorial) },
            onComplete = { onEvent(HomeUiEvent.CompleteTutorial) },
            isDockAtTop = uiState.settings.dockLayout.isDockAtTop,
        )
    }

    // Folder Edit Bottom Sheet Modal
    if (uiState.isFolderSheetVisible) {
        val editingFolder = uiState.folderSheetEditingFolderId?.let { id -> uiState.getFolder(id) }
        FolderEditBottomSheet(
            initialTitle = editingFolder?.title ?: "",
            initialColor = editingFolder?.color ?: TabFolder.PALETTE.first(),
            isEditing = editingFolder != null,
            onDismiss = { onEvent(BrowserUiEvent.DismissFolderSheet) },
            onSave = { title, color ->
                onEvent(BrowserUiEvent.SaveFolder(title = title, color = color))
            },
        )
    }
}
