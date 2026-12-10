package com.jestk.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.ui.theme.LocalProstoTypography

val FavoriteDialSize = 56.dp

/**
 * A circle with its label under it: a favorite, or the "Add" action among favorites.
 * The caller adds the click handling through [modifier]; [circleModifier] decorates the circle.
 */
@Composable
fun FavoriteDial(
    label: String,
    circleColor: Color,
    modifier: Modifier = Modifier,
    circleModifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(FavoriteDialSize)
                    .then(circleModifier)
                    .clip(CircleShape)
                    .background(circleColor),
            contentAlignment = Alignment.Center,
            content = content,
        )
        Text(
            text = label,
            style = LocalProstoTypography.current.bodySm.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The site icon inside a [FavoriteDial], or its letter tile. */
@Composable
fun FavoriteDialIcon(
    site: String,
    faviconUrl: String?,
) {
    SiteFavicon(faviconUrl = faviconUrl, imageSize = 22.dp, containerSize = 26.dp) {
        SiteLetterTile(site = site, size = 26.dp)
    }
}
