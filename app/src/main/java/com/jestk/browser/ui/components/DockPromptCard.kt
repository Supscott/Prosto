package com.jestk.browser.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One button of a [DockPromptCard]. A [primary] action is a filled button; the others are tonal.
 * A [destructive] action is red: its fill when primary, its label otherwise.
 */
data class DockPromptAction(
    val label: String,
    val onClick: () -> Unit,
    val primary: Boolean = false,
    val destructive: Boolean = false,
    val testTag: String? = null,
    val enabled: Boolean = true,
)

/** Previews switch the enter animation off so a still frame shows the finished card. */
val LocalDockPromptAnimateEnter = staticCompositionLocalOf { true }

/** Previews set this to simulate an open keyboard (bottom inset of the IME, including the nav bar). */
val LocalDockPromptImeBottom = staticCompositionLocalOf<Dp?> { null }

/** What stands above the navigation bar: the dock, an address bar or nothing. Cards sit above it. */
val LocalDockBottomChrome = compositionLocalOf { DockTopAboveNavBar }

/** Gap between the top edge of the keyboard and the card while the keyboard is open. */
private val CardAboveImeGap = 8.dp

/**
 * In-window confirmation card shown directly above the dock (not a Dialog / Popup window, so the
 * area behind it can get a blur later). It fills its parent: a light dim consumes every touch so the
 * page below cannot be used, a tap on the dim or system Back calls [onDismiss].
 *
 * The enter animation mirrors [com.jestk.browser.ui.navigation.ActionPopupMenu]. Put it in a Box
 * that spans the screen. [icon] on top turns red when an action is destructive. The buttons share
 * one row in equal widths when their labels fit, otherwise (or with [stackActions]) they stack.
 */
@Composable
fun DockPromptCard(
    title: String,
    icon: ImageVector,
    onDismiss: () -> Unit,
    actions: List<DockPromptAction>,
    modifier: Modifier = Modifier,
    message: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    stackActions: Boolean = false,
    undimmedBottom: Dp = LocalDockBottomChrome.current,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // The IME inset animates with the keyboard, so the card follows it frame by frame.
    val imeBottom = LocalDockPromptImeBottom.current ?: WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val cardAboveNavBar = LocalDockBottomChrome.current + (DockCardBottom - DockTopAboveNavBar)
    val cardBottom = maxOf(navBarBottom + cardAboveNavBar, imeBottom + CardAboveImeGap)
    val animateEnter = LocalDockPromptAnimateEnter.current
    val colors = MaterialTheme.colorScheme
    val visibleState = remember { MutableTransitionState(!animateEnter).apply { targetState = true } }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                // Dim the page only: the dock strip stays clear, but a tap on it still dismisses.
                // The keyboard covers the strip as it rises, so the clear part shrinks with it.
                val clearBottom = (navBarBottom.toPx() + undimmedBottom.toPx() - imeBottom.toPx()).coerceAtLeast(0f)
                drawRect(Color.Black.copy(alpha = 0.32f), size = Size(size.width, (size.height - clearBottom).coerceAtLeast(0f)))
            }
            .pointerInput(onDismiss) { detectTapGestures(onTap = { onDismiss() }) },
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter =
                fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.90f, animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                    slideInVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) { it / 3 },
            exit = androidx.compose.animation.ExitTransition.None,
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = cardBottom),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(colors.surface)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .semantics { paneTitle = title }
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (actions.any { it.destructive }) colors.error else colors.primary,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    color = colors.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
                if (message != null) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (content != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(top = 16.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        content = content,
                    )
                }
                if (actions.isNotEmpty()) {
                    PromptActions(
                        stacked = stackActions,
                        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    ) {
                        actions.sortedBy { it.primary }.forEach { action -> PromptButton(action) }
                    }
                }
            }
        }
    }
}

/**
 * Lays the buttons out in one row of equal widths when every label fits its share; otherwise stacks
 * them at full width with the last child (the primary action) on top and the rest below it in order.
 */
@Composable
private fun PromptActions(stacked: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val count = measurables.size
        val share = (constraints.maxWidth - gap * (count - 1)) / count
        if (!stacked && measurables.all { it.maxIntrinsicWidth(constraints.maxHeight) <= share }) {
            val height = measurables.maxOf { it.maxIntrinsicHeight(share) }
            val placeables = measurables.map { it.measure(Constraints(share, share, minOf(height, constraints.maxHeight), constraints.maxHeight)) }
            layout(constraints.maxWidth, placeables.maxOf { it.height }) {
                placeables.forEachIndexed { index, p -> p.placeRelative(index * (share + gap), 0) }
            }
        } else {
            val full = constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)
            val measured = measurables.map { it.measure(full) }
            val placeables = measured.takeLast(1) + measured.dropLast(1)
            layout(constraints.maxWidth, placeables.sumOf { it.height } + gap * (count - 1)) {
                var y = 0
                placeables.forEach { p ->
                    p.placeRelative(0, y)
                    y += p.height + gap
                }
            }
        }
    }
}

@Composable
private fun PromptButton(action: DockPromptAction) {
    val colors = MaterialTheme.colorScheme
    val container = when {
        !action.primary -> colors.surfaceContainerHigh
        action.destructive -> colors.error
        else -> colors.primary
    }
    val label = when {
        action.primary && action.destructive -> colors.onError
        action.primary -> colors.onPrimary
        action.destructive -> colors.error
        else -> colors.onSurface
    }
    Button(
        onClick = action.onClick,
        enabled = action.enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = label),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .then(if (action.testTag != null) Modifier.testTag(action.testTag) else Modifier),
    ) {
        Text(
            text = action.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}
