package com.jestk.browser.ui.views

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalProstoTypography

/** Corner radius of the cards on Home. */
internal val HomeCardCorner = 28.dp

fun formatStatCount(count: Long): String {
    if (count <= 0) return "0"
    if (count < 1000) return count.toString()
    if (count < 1_000_000) {
        val thousands = count / 1000.0
        val formatted = String.format(java.util.Locale.US, "%.1f", thousands)
        return if (formatted.endsWith(".0")) "${count / 1000}k" else "${formatted}k"
    }
    val millions = count / 1_000_000.0
    val formatted = String.format(java.util.Locale.US, "%.1f", millions)
    return if (formatted.endsWith(".0")) "${count / 1_000_000}M" else "${formatted}M"
}

@Composable
fun PrivacyProtectionCard(
    blockedAdsCount: Long,
    blockedTrackersCount: Long,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(HomeCardCorner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.home_protection_active),
                    style = LocalProstoTypography.current.bodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Two stat cards of equal height
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProtectionStat(
                    title = stringResource(R.string.privacy_stat_ads_blocked),
                    count = formatStatCount(blockedAdsCount),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                ProtectionStat(
                    title = stringResource(R.string.privacy_stat_trackers_stopped),
                    count = formatStatCount(blockedTrackersCount),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun ProtectionStat(
    title: String,
    count: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = count,
            style = LocalProstoTypography.current.headlineLg.copy(fontSize = 28.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = title,
            style = LocalProstoTypography.current.bodySm.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
