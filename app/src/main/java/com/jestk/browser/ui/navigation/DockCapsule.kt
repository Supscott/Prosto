package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.jestk.browser.ui.components.DockCapsuleHeight
import com.jestk.browser.ui.festive.festiveDockFrost
import kotlin.math.roundToInt

/** How much the capsule narrows and grows at the end of the pull. */
private const val DOCK_PULL_SQUEEZE = 0.03f
private const val DOCK_PULL_STRETCH = 0.1f

/** The corners of the capsule grown around the tab previews. */
private val GrownCorner = 28.dp

/**
 * The dock's tonal capsule around [row]. While the dock is raised it grows towards the page and turns into a
 * rounded rectangle that holds the tab previews (APP-596). The room is real layout, so a touch between the
 * cards stays with the dock instead of reaching the page.
 */
@Composable
internal fun DockCapsule(
    sheet: DockSheetState,
    showPreviews: Boolean,
    atTop: Boolean,
    swipe: Modifier,
    row: @Composable ColumnScope.() -> Unit,
) {
    val color = MaterialTheme.colorScheme.primaryContainer
    val grown = { if (showPreviews) sheet.menuFraction else 0f }
    val corner = { lerp(DockCapsuleHeight / 2, GrownCorner, grown()) }
    val room: @Composable () -> Unit = {
        Spacer(
            Modifier
                .fillMaxWidth()
                // Before the layout: the tag's node must be one that is placed.
                .testTag("dock_preview_room")
                .layout { measurable, constraints ->
                    val height = previewRoomPx(sheet, showPreviews).roundToInt()
                    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                },
        )
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            // Outside the stretch, so the finger is measured in unscaled pixels.
            .then(swipe)
            .graphicsLayer {
                // Not around the previews: their cards are a layer of their own and would not stretch with it.
                val stretch = sheet.pull * (1f - grown())
                scaleX = 1f - DOCK_PULL_SQUEEZE * stretch
                scaleY = 1f + DOCK_PULL_STRETCH * stretch
            }
            .drawBehind { drawRoundRect(color, cornerRadius = CornerRadius(corner().toPx())) }
            .festiveDockFrost(grown, PreviewRoom, DockCapsuleHeight / 2, GrownCorner)
            .systemGestureExclusion(),
    ) {
        if (!atTop) room()
        row()
        if (atTop) room()
    }
}
