package com.jestk.browser.ui.overlays

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.SearchInputAutocompleteMatcher
import com.jestk.browser.ui.components.SiteFavicon
import com.jestk.browser.ui.components.SiteLetterTile
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.util.displayTitle

/**
 * Horizontal carousel displayed directly above the search input field when the typed query
 * matches one or more currently open tabs.
 * Allows 1-tap switching to existing tabs, following the Prosto Canvas NO BLUR specification.
 */
@Composable
fun OpenTabSwitchCarousel(
    tabs: List<Tab>,
    onTabClick: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(tabs, key = { it.id }) { tab ->
            OpenTabSwitchCapsule(
                tab = tab,
                cleanDomain = SearchInputAutocompleteMatcher.extractDomain(tab.url),
                onClick = { onTabClick(tab) },
            )
        }
    }
}

@Composable
private fun OpenTabSwitchCapsule(
    tab: Tab,
    cleanDomain: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val switchLabel = stringResource(R.string.switch_to_tab)
    val actionDesc = stringResource(R.string.switch_to_open_tab)
    val tabDescription =
        stringResource(
            R.string.switch_to_tab_with_title,
            actionDesc,
            displayTitle(tab.title).ifEmpty { cleanDomain },
        )

    Surface(
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        modifier = Modifier
            .heightIn(min = 44.dp)
            .widthIn(min = 160.dp, max = 260.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = tabDescription },
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Favicon
            // An incognito tab never asks its site for an icon: it shows the letter tile instead.
            val faviconUrl =
                tab.faviconUrl ?: if (tab.isIncognito) null else FaviconManager.extractFallbackFaviconUrl(tab.url)
            SiteFavicon(
                faviconUrl = faviconUrl,
                imageSize = 20.dp,
                shape = CircleShape,
                placeholder = { SiteLetterTile(site = tab.url, size = 20.dp, shape = CircleShape) },
            )

            // Title & Domain
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = displayTitle(tab.title).ifBlank { cleanDomain },
                    style = LocalProstoTypography.current.labelMd,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (cleanDomain.isNotBlank()) {
                    Text(
                        text = cleanDomain,
                        style = LocalProstoTypography.current.bodySm.copy(fontSize = 12.sp),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Accent "Switch to tab" Badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterNone,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = switchLabel,
                        style = LocalProstoTypography.current.labelSm,
                        color = colors.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
