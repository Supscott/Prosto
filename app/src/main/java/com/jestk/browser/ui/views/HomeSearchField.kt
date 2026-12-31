package com.jestk.browser.ui.views

import com.jestk.browser.ui.skin.SkinCursor
import com.jestk.browser.ui.skin.SkinIcon
import com.jestk.browser.ui.skin.currentSkin
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.jestk.browser.ui.overlays.LocalSearchOpenOrigin
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalProstoTypography

/** Height of the field on Home. The overlay's pill is thinner: `SearchPillHeight`. */
private val HomeSearchFieldHeight = 72.dp

/**
 * The entry point to search on Home. It is not an input: a tap opens the search overlay, so there
 * is one place that takes a query. A tap leaves the field's bounds in [LocalSearchOpenOrigin] so the
 * overlay can fly it into its pill, and a finger coming down already lets the overlay compose; a null [onClick] makes an inert copy, the ghost of that flight.
 * [toPill] is how far that ghost has come: at 0 the paddings, icons and hint are Home's, at 1 those
 * of `HeroSearchInputField`, so nothing jumps when the real pill takes its place.
 */
@Composable
fun HomeSearchField(
    engineName: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    toPill: Float = 0f,
) {
    val iconSize = lerp(24.dp, 20.dp, toPill)
    val origin = LocalSearchOpenOrigin.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val presses = remember { MutableInteractionSource() }
    if (onClick != null && origin != null) {
        LaunchedEffect(presses, origin) {
            presses.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> origin.expect(bounds)
                    is PressInteraction.Cancel -> origin.stopExpecting()
                }
            }
        }
    }
    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier =
            modifier
                .testTag("home_search_field")
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .then(
                    if (onClick == null) {
                        Modifier
                    } else {
                        Modifier.clickable(presses, LocalIndication.current, role = Role.Button) {
                            origin?.publish(bounds)
                            onClick()
                        }
                    },
                ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = HomeSearchFieldHeight)
                    .padding(start = lerp(20.dp, 14.dp, toPill), end = lerp(20.dp, 10.dp, toPill)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(lerp(16.dp, 4.dp, toPill)),
        ) {
            SkinIcon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
            Row(
                modifier = Modifier.weight(1f).padding(vertical = lerp(12.dp, 0.dp, toPill)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.search_with_engine, engineName),
                    style = LocalProstoTypography.current.bodyMd.let { if (toPill < 0.5f) it.copy(fontWeight = FontWeight.Medium) else it },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                val skin = currentSkin()
                if (skin != null && onClick != null) SkinCursor(skin)
            }
            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                SkinIcon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}
