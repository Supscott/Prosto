package com.jestk.browser.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.tabs.tabOfWorkspace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

private const val PAGE_SPACING_DP = 16
private const val CARD_HEIGHT_FRACTION = 0.94f

/** Caps the card width so the neighbouring cards always peek in at both edges. */
private const val MAX_CARD_WIDTH_FRACTION = 0.72f

/** In a very short window the header and footer leave no height; a size below zero would turn the page over. */
private const val MIN_CARD_WIDTH_DP = 24
private const val DISMISS_THRESHOLD_DP = 100
private const val DISMISS_FLING_VELOCITY_PX_PER_S = 1000f
private const val SELECT_FULL_DRAG_DP = 240

/** Header and card chrome appear over the last part of the open transition. */
internal fun chromeAlphaFor(progress: Float): Float = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f)

/** Neighbour cards slide in with the live card; they only fade at the very start. */
private fun neighbourAlphaFor(progress: Float): Float = (progress * 2.5f).coerceIn(0f, 1f)

private val HiddenOverview = Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics {}

/**
 * Lays the screen out beside the window: invisible in its place, it would still take the touches meant for the
 * dock and the page, and its swipe would shrink a page that nothing brings back.
 */
private val AwayFromTouches =
    Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(placeable.width * 2, 0) }
    }

/** Plain holder so layout callbacks can share coordinates without triggering recomposition. */
private class CoordinatesHolder {
    var root: LayoutCoordinates? = null
    var pagerOrigin: Offset = Offset.Zero
}

/**
 * Android Recents-style Workspaces Overview Screen: a horizontal carousel of workspace cards, a
 * "New workspace" button below it, and an options sheet to edit or delete.
 *
 * The transition is driven by [switcher] ([WorkspaceSwitcherState.progress]): the live app content
 * shrinks into the active card's slot and the whole carousel is transformed with it, so opening
 * from the dock follows the finger seamlessly. The active card is a transparent window over the
 * live content.
 *
 * - Tap / swipe down on the active card (or back / close) reverses the same transition.
 * - Tap / swipe down on another card expands that card's snapshot to full screen, then switches.
 */
@Composable
fun WorkspacesOverviewScreen(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    switcher: WorkspaceSwitcherState = rememberWorkspaceSwitcherState(),
    isShown: Boolean = true,
) {
    // Composed ahead of opening, the screen is laid out but not drawn, read out or touchable.
    var wasShown by remember { mutableStateOf(isShown) }
    if (isShown) wasShown = true
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val currentOnEvent by rememberUpdatedState(onEvent)

    val workspaces = uiState.workspaces
    val activeWorkspaceId = uiState.activeWorkspaceId
    val activeWorkspaceIndex = remember(workspaces, activeWorkspaceId) {
        workspaces.indexOfFirst { it.id == activeWorkspaceId }.coerceAtLeast(0)
    }
    val currentActiveIndex by rememberUpdatedState(activeWorkspaceIndex)
    val currentActiveWorkspaceId by rememberUpdatedState(activeWorkspaceId)

    val pageCount = workspaces.size
    val pagerState = rememberPagerState(initialPage = activeWorkspaceIndex, pageCount = { pageCount })

    // Programmatic opens (hint tap, tests) shrink the live app on their own;
    // a dock drag already drives the progress with the finger.
    var isClosing by remember { mutableStateOf(false) }
    LaunchedEffect(isShown) {
        if (!isShown) return@LaunchedEffect
        // Reopened before its exit ended, the screen still remembers the last close.
        isClosing = false
        if (switcher.progress.value < 1f) switcher.animateOpen()
    }

    LiveCardFollowsCarousel(switcher, pagerState, activeIndex = { currentActiveIndex })

    var editingWorkspace by remember { mutableStateOf<Workspace?>(null) }
    var isNewWorkspaceSheetVisible by remember { mutableStateOf(false) }
    var workspaceToDelete by remember { mutableStateOf<Workspace?>(null) }

    val coordinates = remember { CoordinatesHolder() }
    var overviewSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val isSettled by remember { derivedStateOf { switcher.progress.value >= 1f } }

    // Selecting another workspace: its snapshot scales from its own center to full screen.
    var selectingWorkspaceId by remember { mutableStateOf<String?>(null) }
    val selectProgress = remember { Animatable(0f) }
    val cardRects = remember { mutableMapOf<String, Rect>() }
    val crops = rememberCardCrops(uiState)
    var selectingCrop by remember { mutableStateOf(PageCrop.None) }
    val isActiveHome = uiState.activeTab?.isHomeTab != false
    SideEffect { switcher.restCrop = crops.of(isActiveHome) }
    val growingPicture = rememberGraphicsLayer()
    // Not under a picked card: the switch moves the active page while that card still covers the screen.
    LaunchedEffect(activeWorkspaceIndex) {
        val isPicking = selectingWorkspaceId != null
        if (!isPicking && activeWorkspaceIndex in 0 until pageCount && pagerState.currentPage != activeWorkspaceIndex) {
            pagerState.scrollToPage(activeWorkspaceIndex)
        }
    }
    val selectFullDragPx = with(density) { SELECT_FULL_DRAG_DP.dp.toPx() }
    val dismissThresholdPx = with(density) { DISMISS_THRESHOLD_DP.dp.toPx() }

    // A drag that outlives the open screen must not move the page: it is back at full screen, or on its way there.
    val takesDrag = { isShown && !isClosing }
    // Below 1 when the finger catches the screen on its way open: the page goes on from there.
    var dragFromProgress by remember { mutableFloatStateOf(1f) }

    val closeToActive: (scrollFirst: Boolean) -> Unit = { scrollFirst ->
        if (!isClosing && selectingWorkspaceId == null) {
            isClosing = true
            coroutineScope.launch {
                if (scrollFirst && pagerState.currentPage != activeWorkspaceIndex) {
                    try {
                        pagerState.animateScrollToPage(activeWorkspaceIndex)
                    } catch (e: CancellationException) {
                        // A finger that holds the carousel refuses the scroll; the screen still has to close.
                        ensureActive()
                    }
                }
                switcher.animateClose()
                currentOnEvent(BrowserUiEvent.CloseWorkspacesOverview)
            }
        }
    }
    val beginSelection: (String) -> Unit = { targetId ->
        selectingWorkspaceId = targetId
        selectingCrop = crops.of(uiState.tabOfWorkspace(targetId)?.isHomeTab != false)
        switcher.liveAlphaOverride = { 1f - selectProgress.value }
    }
    val completeSelection: (String) -> Unit = { targetId ->
        coroutineScope.launch {
            selectProgress.animateTo(1f, Motion.standard(Motion.MEDIUM3))
            if (targetId != currentActiveWorkspaceId) {
                // The switch takes a while and closes the overview itself once the new workspace is
                // in the state; until then the live app stays hidden, as it shows the page being left.
                currentOnEvent(BrowserUiEvent.SwitchWorkspace(targetId))
            } else {
                // The expanded snapshot covers the screen: restore the live app to full screen
                // underneath, so the exit fade reveals it in place.
                switcher.liveAlphaOverride = null
                switcher.progress.snapTo(0f)
                currentOnEvent(BrowserUiEvent.CloseWorkspacesOverview)
            }
        }
    }
    val cancelSelection: () -> Unit = {
        coroutineScope.launch {
            selectProgress.animateTo(0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium))
            selectingWorkspaceId = null
            switcher.liveAlphaOverride = null
        }
    }
    val selectWorkspace: (Workspace) -> Unit = { workspace ->
        when {
            isClosing || selectingWorkspaceId != null -> Unit
            workspace.id == activeWorkspaceId -> closeToActive(false)
            isSettled -> {
                beginSelection(workspace.id)
                completeSelection(workspace.id)
            }
        }
    }

    BackHandler(enabled = isShown) { closeToActive(true) }

    val selectionEase = selectProgress.value
    val selectionActive = selectingWorkspaceId != null
    // Chrome fades out faster than the selected card reaches full screen.
    val selectionChromeFade = (1f - selectionEase * 1.6f).coerceIn(0f, 1f)

    // Card size keeps the page viewport's aspect ratio, so the live page scales into it uniformly.
    val configuration = LocalConfiguration.current
    val rootSize = switcher.rootSize
    val cardAspect = if (rootSize.width > 0 && rootSize.height > 0) {
        rootSize.width.toFloat() / (rootSize.height - crops.page.height).coerceAtLeast(1f)
    } else {
        configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.toFloat()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Closed, only a picked card is left to fade out in place.
            .then(if (isShown || selectionActive) Modifier else AwayFromTouches)
            .onGloballyPositioned { coordinates.root = it }
            .onSizeChanged {
                overviewSize = it
                if (switcher.rootSize == androidx.compose.ui.unit.IntSize.Zero) switcher.rootSize = it
            }
            .drawGrowingCard(
                picture = growingPicture,
                from = { selectingWorkspaceId?.let { cardRects[it] } },
                crop = { selectingCrop },
                progress = { selectProgress.value },
                cornerRadiusPx = with(density) { WORKSPACE_CARD_CORNER_RADIUS_DP.dp.toPx() },
            )
            // Blocks touches from reaching the (faded) dock and page underneath.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .then(if (wasShown) Modifier.testTag("workspaces_overview_screen") else HiddenOverview),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            WorkspacesOverviewHeader(
                onClose = { closeToActive(true) },
                modifier = Modifier.graphicsLayer {
                    alpha = chromeAlphaFor(switcher.progress.value) * selectionChromeFade
                },
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("workspaces_carousel_box"),
                contentAlignment = Alignment.Center,
            ) {
                val headerPx = with(density) { CARD_HEADER_HEIGHT_DP.dp.toPx() }
                val chromePx = with(density) { (CARD_HEADER_HEIGHT_DP + CARD_FOOTER_HEIGHT_DP).dp.toPx() }
                val maxHeightPx = with(density) { maxHeight.toPx() }
                val maxWidthPx = with(density) { maxWidth.toPx() }
                // The preview keeps the page's aspect; header and footer sit outside it.
                val cardWidthPx = minOf(
                    (maxHeightPx * CARD_HEIGHT_FRACTION - chromePx) * cardAspect,
                    maxWidthPx * MAX_CARD_WIDTH_FRACTION,
                ).coerceAtLeast(with(density) { MIN_CARD_WIDTH_DP.dp.toPx() })
                val cardHeightPx = cardWidthPx / cardAspect
                // Each page is exactly one card wide and centred, so neighbours show their edges.
                val sidePaddingDp = with(density) { ((maxWidthPx - cardWidthPx) / 2f).toDp() }
                val itemHeightPx = cardHeightPx + chromePx
                val cardWidthDp = with(density) { cardWidthPx.toDp() }
                val itemHeightDp = with(density) { itemHeightPx.toDp() }
                val cardHeightDp = with(density) { cardHeightPx.toDp() }

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 2,
                    pageSize = PageSize.Fixed(with(density) { cardWidthPx.toDp() }),
                    // Free scroll: a fling glides across several cards, then centres the nearest one.
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        pagerSnapDistance = PagerSnapDistance.atMost(pageCount),
                    ),
                    userScrollEnabled = isSettled && !selectionActive && !isClosing,
                    contentPadding = PaddingValues(horizontal = sidePaddingDp),
                    pageSpacing = PAGE_SPACING_DP.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        // Measured outside the carousel transform below.
                        .onGloballyPositioned { coords ->
                            val root = coordinates.root ?: return@onGloballyPositioned
                            val origin = root.localPositionOf(coords, Offset.Zero)
                            coordinates.pagerOrigin = origin
                            val centerX = origin.x + coords.size.width / 2f
                            val previewTop = origin.y + (coords.size.height - itemHeightPx) / 2f + headerPx
                            switcher.restCardRect = Rect(
                                centerX - cardWidthPx / 2f,
                                previewTop,
                                centerX + cardWidthPx / 2f,
                                previewTop + cardHeightPx,
                            )
                        }
                        // Outside the transform too, so finger travel is measured in screen space.
                        .carouselSwipeDownGesture(
                            onStart = start@{
                                if (!takesDrag() || selectionActive) return@start false
                                val workspace = workspaces.getOrNull(pagerState.currentPage) ?: return@start false
                                if (workspace.id != activeWorkspaceId) {
                                    if (!isSettled) return@start false
                                    beginSelection(workspace.id)
                                }
                                dragFromProgress = switcher.progress.value
                                true
                            },
                            onDrag = drag@{ downPx ->
                                if (!takesDrag()) return@drag
                                coroutineScope.launch {
                                    val target = selectingWorkspaceId
                                    if (target == null) {
                                        switcher.progress.snapTo((dragFromProgress - downPx / switcher.fullDragDistancePx()).coerceIn(0f, 1f))
                                    } else {
                                        selectProgress.snapTo((downPx / selectFullDragPx).coerceIn(0f, 1f))
                                    }
                                }
                            },
                            onEnd = end@{ downPx, velocity, cancelled ->
                                if (!takesDrag()) return@end
                                val complete = !cancelled &&
                                    (downPx >= dismissThresholdPx || velocity > DISMISS_FLING_VELOCITY_PX_PER_S)
                                val target = selectingWorkspaceId
                                when {
                                    target != null && complete -> completeSelection(target)
                                    target != null -> cancelSelection()
                                    complete -> closeToActive(false)
                                    else -> coroutineScope.launch { switcher.animateOpen() }
                                }
                            },
                        )
                        // Same transform as the live card: maps the active card rect onto the
                        // live rect, so neighbours travel with the shrinking screen.
                        .graphicsLayer {
                            if (selectingWorkspaceId != null) return@graphicsLayer
                            val active = switcher.activeCardRect
                            if (active.width <= 0f) return@graphicsLayer
                            val live = switcher.liveRect
                            val k = live.width / active.width
                            val origin = coordinates.pagerOrigin
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = k
                            scaleY = k
                            translationX = live.center.x - origin.x - k * (active.center.x - origin.x)
                            translationY = live.center.y - origin.y - k * (active.center.y - origin.y)
                        },
                ) { page ->
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val workspace = workspaces.getOrNull(page) ?: return@Box
                        val isSelected = selectingWorkspaceId == workspace.id
                        // A picked card keeps its snapshot after it becomes the active workspace.
                        val isActive = !isSelected && workspace.id == activeWorkspaceId

                        val allTabs = if (uiState.allTabs.isNotEmpty()) uiState.allTabs else uiState.tabs
                        val wsTabs = allTabs.filter { it.workspaceId == workspace.id }
                        val activeTab = if (isActive) {
                            uiState.activeTab ?: wsTabs.find { it.id == uiState.activeTabId } ?: wsTabs.firstOrNull()
                        } else {
                            uiState.tabOfWorkspace(workspace.id)
                        }
                        val activeTabIndex = activeTab?.let { tab ->
                            wsTabs.indexOfFirst { it.id == tab.id }.coerceAtLeast(0)
                        } ?: 0

                        val cardScale = if (isSelected || isActive) 1f else 1f - selectionEase * 0.1f
                        val selectionFade = if (isSelected) 1f else 1f - selectionEase

                        WorkspaceOverviewCard(
                            workspace = workspace,
                            isActive = isActive,
                            isDark = isDark,
                            tabCount = wsTabs.size,
                            activeTab = activeTab,
                            activeTabIndex = activeTabIndex,
                            uiState = uiState,
                            // The growing picture has corners of its own.
                            cornerRadiusDp = if (isSelected) 0.dp else WORKSPACE_CARD_CORNER_RADIUS_DP.dp,
                            isLiveCard = isActive,
                            homeCropTop = crops.home.top,
                            onSelect = { selectWorkspace(workspace) },
                            onEdit = { if (!selectionActive && !isClosing) editingWorkspace = workspace },
                            chromeAlpha = {
                                chromeAlphaFor(switcher.progress.value) *
                                    if (isSelected) selectionChromeFade else selectionFade
                            },
                            modifier = Modifier.size(cardWidthDp, itemHeightDp),
                            previewModifier = Modifier
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                    alpha = when {
                                        isSelected || isActive -> 1f
                                        else -> neighbourAlphaFor(switcher.progress.value) * selectionFade
                                    }
                                    transformOrigin = TransformOrigin.Center
                                }
                                .then(if (isSelected) Modifier.recordCard(growingPicture) else Modifier)
                                .onGloballyPositioned { coords ->
                                    val root = coordinates.root
                                    if (!selectionActive && root != null) {
                                        cardRects[workspace.id] =
                                            Rect(root.localPositionOf(coords, Offset.Zero), coords.size.toSize())
                                    }
                                },
                        )
                    }
                }
            }

            NewWorkspaceButton(
                onClick = { if (isSettled && !selectionActive && !isClosing) isNewWorkspaceSheetVisible = true },
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
                    .graphicsLayer { alpha = chromeAlphaFor(switcher.progress.value) * selectionChromeFade },
            )
        }

        val currentEditing = editingWorkspace
        if (currentEditing != null) {
            WorkspaceEditBottomSheet(
                workspace = currentEditing,
                isLastWorkspace = workspaces.size <= 1,
                onDismiss = { editingWorkspace = null },
                onSave = { newName, newColor, webPrefs, wallpapers ->
                    onEvent(BrowserUiEvent.UpdateWorkspace(currentEditing.copy(name = newName, color = newColor, webPrefs = webPrefs, wallpapers = wallpapers)))
                    editingWorkspace = null
                },
                onDelete = {
                    workspaceToDelete = currentEditing
                    editingWorkspace = null
                },
            )
        }

        if (isNewWorkspaceSheetVisible) {
            WorkspaceEditBottomSheet(
                workspace = null,
                isLastWorkspace = false,
                onDismiss = { isNewWorkspaceSheetVisible = false },
                onSave = { name, color, webPrefs, wallpapers ->
                    onEvent(BrowserUiEvent.CreateWorkspace(name, color, webPrefs, wallpapers))
                    isNewWorkspaceSheetVisible = false
                },
            )
        }

        val toDelete = workspaceToDelete
        if (toDelete != null) {
            WorkspaceDeleteConfirmPrompt(
                workspaceName = workspaceDisplayName(toDelete),
                onConfirm = {
                    onEvent(BrowserUiEvent.DeleteWorkspace(toDelete.id))
                    workspaceToDelete = null
                },
                onDismiss = { workspaceToDelete = null },
            )
        }
    }
}
