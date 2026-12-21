package com.jestk.browser.ui.views

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.ui.components.SiteFavicon
import com.jestk.browser.ui.components.SiteLetterTile
import com.jestk.browser.ui.festive.festiveSnowCap
import com.jestk.browser.ui.theme.LocalProstoTypography

internal val HomeTileCorner = 20.dp
private val TileHeight = 64.dp
private val TileLabelGap = 6.dp
private val TileLabelLine = 16.sp

/** A tile with its label, at the current font scale. The sheet derives its heights from it. */
internal fun Density.homeTileHeight(): Dp = TileHeight + TileLabelGap + TileLabelLine.toDp()

/** A site or an action in the favourites grid. The caller adds the click handling through [modifier]. */
@Composable
internal fun HomeTile(
    label: String,
    modifier: Modifier = Modifier,
    snowSeed: Int = 0,
    content: @Composable BoxScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TileLabelGap),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(TileHeight)
                    .festiveSnowCap(HomeTileCorner, 4.dp, seed = snowSeed)
                    .clip(RoundedCornerShape(HomeTileCorner))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
            content = content,
        )
        Text(
            text = label,
            style = LocalProstoTypography.current.bodySm.copy(fontSize = 12.sp, lineHeight = TileLabelLine, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The site icon inside a [HomeTile], or its letter tile. */
@Composable
internal fun HomeTileIcon(site: String, faviconUrl: String?) {
    SiteFavicon(faviconUrl = faviconUrl, imageSize = 30.dp, containerSize = 36.dp) {
        SiteLetterTile(site = site, size = 36.dp)
    }
}
