package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A typographic separator, not a sentence: the same in every language. */
private const val DetailsSeparator = " · "

/**
 * Body of the download prompt cards: a tonal tile with the file name (it wraps freely) and below it
 * one line with the size and the host in the muted colour. The size always stays whole; a long host
 * is cut with an ellipsis. Each part is optional and the separator shows only between two.
 */
@Composable
internal fun DownloadPromptFileInfo(
    fileName: String,
    modifier: Modifier = Modifier,
    size: String? = null,
    host: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyMedium
    val shownSize = size?.takeIf { it.isNotEmpty() }
    val shownHost = host?.takeIf { it.isNotEmpty() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerHigh)
            .heightIn(min = 64.dp)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(colors.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Description, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = fileName, style = style, color = colors.onSurface)
            if (shownSize != null || shownHost != null) {
                val muted = colors.onSurfaceVariant
                // Smaller than the name, so an ordinary host stays whole at a large font.
                val detailStyle = MaterialTheme.typography.bodySmall
                // One TalkBack stop with the full host, and the separator is not read aloud.
                val spokenDetails = listOfNotNull(shownSize, shownHost).joinToString(", ")
                Row(modifier = Modifier.padding(top = 2.dp).clearAndSetSemantics { contentDescription = spokenDetails }) {
                    if (shownSize != null) {
                        Text(text = shownSize, style = detailStyle, color = muted, maxLines = 1, softWrap = false)
                    }
                    if (shownSize != null && shownHost != null) {
                        Text(text = DetailsSeparator, style = detailStyle, color = muted, maxLines = 1, softWrap = false)
                    }
                    if (shownHost != null) {
                        Text(
                            text = shownHost,
                            style = detailStyle,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
        }
    }
}
