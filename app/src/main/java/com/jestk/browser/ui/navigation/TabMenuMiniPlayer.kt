package com.jestk.browser.ui.navigation

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.jestk.browser.R
import com.jestk.browser.domain.model.TabMediaCommand
import com.jestk.browser.domain.model.TabMediaInfo

/**
 * What the mini-player, and the tab menu's mute button, need of a tab. [onWatch] and [onUnwatch] bracket the time the
 * popup or menu is open, [info] is null while the tab plays nothing, [probed] says whether that is known yet,
 * [onOpenTab] is set for a background tab in the mini-player (tapping the track switches to it).
 */
data class TabMenuMedia(
    val info: TabMediaInfo? = null,
    /** The first probe of the page has answered, so [info] is final for the popup's first frame. */
    val probed: Boolean = true,
    val fallbackTitle: String = "",
    val onWatch: () -> Unit = {},
    val onUnwatch: () -> Unit = {},
    val onCommand: (TabMediaCommand) -> Unit = {},
    val onOpenTab: (() -> Unit)? = null,
) {
    companion object {
        val None = TabMenuMedia()
    }
}

/**
 * The mini-player of the dock's [DockAudioButton]: artwork, title and artist, previous / play-pause / next and,
 * when the page reports a length, a seek bar with the times. Previous and next are dimmed and inert where the
 * site gives the browser no such button. It never widens its menu: it takes the width set from outside.
 */
@Composable
internal fun TabMenuMiniPlayer(media: TabMenuMedia, info: TabMediaInfo) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.noIntrinsicWidth().fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).testTag("tab_media_player"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .then(media.onOpenTab?.let { open -> Modifier.clickable(role = Role.Button, onClick = open) } ?: Modifier)
                    .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Artwork(info.artworkUrl)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = info.title ?: media.fallbackTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("tab_media_title"),
                )
                if (info.artist != null) {
                    Text(
                        text = info.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerButton(Icons.Default.SkipPrevious, stringResource(R.string.tab_media_previous), info.canPrevious, "tab_media_previous") {
                media.onCommand(TabMediaCommand.Previous)
            }
            PlayerButton(
                icon = if (info.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                description = stringResource(if (info.isPlaying) R.string.tab_media_pause else R.string.tab_media_play),
                enabled = true,
                testTag = "tab_media_play_pause",
            ) { media.onCommand(TabMediaCommand.SetPlaying(!info.isPlaying)) }
            PlayerButton(Icons.Default.SkipNext, stringResource(R.string.tab_media_next), info.canNext, "tab_media_next") {
                media.onCommand(TabMediaCommand.Next)
            }
        }
        info.durationSeconds?.let { duration -> SeekBar(info.positionSeconds, duration) { media.onCommand(TabMediaCommand.SeekTo(it)) } }
    }
}

@Composable
private fun Artwork(url: String?) {
    Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        if (url != null) {
            AsyncImage(
                model = artworkRequest(LocalContext.current, url),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(40.dp),
            )
        }
    }
}

/** The tab may be incognito, and the disk cache would keep what it played after the session. */
internal fun artworkRequest(
    context: Context,
    url: String,
): ImageRequest = ImageRequest.Builder(context).data(url).diskCachePolicy(CachePolicy.DISABLED).build()

@Composable
private fun PlayerButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .alpha(if (enabled) 1f else 0.38f)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(28.dp))
    }
}

/** The thumb follows the finger; the seek is sent on release, and the thumb stays there until the page reports a new position. */
@Composable
private fun SeekBar(position: Double, duration: Double, onSeek: (Double) -> Unit) {
    var shown by remember { mutableFloatStateOf(position.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(position) { if (!dragging) shown = position.toFloat() }
    val description = stringResource(R.string.tab_media_position)
    val labelStyle = MaterialTheme.typography.labelSmall
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(formatMediaTime(shown.toDouble()), style = labelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Slider(
            value = shown.coerceIn(0f, duration.toFloat()),
            onValueChange = {
                dragging = true
                shown = it
            },
            onValueChangeFinished = {
                dragging = false
                onSeek(shown.toDouble())
            },
            valueRange = 0f..duration.toFloat(),
            track = { state -> SeekTrack(state) },
            thumb = { Box(Modifier.size(SeekThumbWidth, SeekThumbHeight).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(SeekThumbWidth / 2))) },
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp).semantics { contentDescription = description }.testTag("tab_media_seek"),
        )
        Text(formatMediaTime(duration), style = labelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

private val SeekThumbWidth = 4.dp
private val SeekThumbHeight = 24.dp
private val SeekTrackHeight = 8.dp
private val SeekThumbGap = 6.dp

/** The flat slider of the README banner: a thick tonal track, a tall thin handle with a gap on each side, no end dot. */
@Composable
private fun SeekTrack(state: SliderState) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.primaryContainer
    val span = state.valueRange.endInclusive - state.valueRange.start
    val fraction = if (span > 0f) ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f) else 0f
    Canvas(Modifier.fillMaxWidth().height(SeekThumbHeight)) {
        val thumbW = SeekThumbWidth.toPx()
        val gap = SeekThumbGap.toPx()
        val h = SeekTrackHeight.toPx()
        val top = (size.height - h) / 2
        val centre = thumbW / 2 + fraction * (size.width - thumbW)
        val activeEnd = centre - thumbW / 2 - gap
        val inactiveStart = centre + thumbW / 2 + gap
        if (activeEnd > 0f) drawRoundRect(active, Offset(0f, top), Size(activeEnd, h), CornerRadius(h / 2))
        if (inactiveStart < size.width) drawRoundRect(inactive, Offset(inactiveStart, top), Size(size.width - inactiveStart, h), CornerRadius(h / 2))
    }
}

/** `4:05`, or `1:02:03` from an hour up. */
internal fun formatMediaTime(seconds: Double): String {
    val total = seconds.coerceAtLeast(0.0).toLong()
    val h = total / 3600
    val m = total % 3600 / 60
    val s = total % 60
    val ss = s.toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$ss" else "$m:$ss"
}

private fun Modifier.noIntrinsicWidth(): Modifier = this.then(NoIntrinsicWidth)

/** Reports no intrinsic width, so a long track title cannot stretch a menu sized by its other rows. */
private object NoIntrinsicWidth : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = 0
}
