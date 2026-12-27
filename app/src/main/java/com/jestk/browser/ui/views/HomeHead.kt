package com.jestk.browser.ui.views

import com.jestk.browser.ui.skin.SkinIcon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalProstoTypography

/** The line under the workspace's name. */
internal enum class HomeHeadLine {
    /** The heading of the blocker's two shapes. */
    BLOCKED,

    /** The blocker itself, while an event or a wallpaper has the scene. */
    STATS,
    SEARCH_HINT,
}

/** The workspace's name, which opens the workspaces, and one line about what is below. */
@Composable
internal fun HomeHead(
    title: String,
    line: HomeHeadLine?,
    blockedAds: Long,
    blockedTrackers: Long,
    ink: Color,
    onTitleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typography = LocalProstoTypography.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
                Modifier
                    .testTag("workspace_title")
                    .clickable(onClickLabel = stringResource(R.string.a11y_open_workspaces), onClick = onTitleClick)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp),
        ) {
            Text(
                text = title,
                style = typography.headlineXl.copy(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            SkinIcon(imageVector = Icons.Default.KeyboardArrowDown, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
        }
        if (line != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(min = 28.dp).padding(horizontal = 16.dp),
            ) {
                if (line == HomeHeadLine.STATS) {
                    SkinIcon(imageVector = Icons.Default.Shield, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                }
                Text(
                    text =
                        when (line) {
                            HomeHeadLine.BLOCKED -> stringResource(R.string.home_stage_blocked)
                            HomeHeadLine.STATS -> stringResource(R.string.home_stats_line, formatStatCount(blockedAds), formatStatCount(blockedTrackers))
                            HomeHeadLine.SEARCH_HINT -> stringResource(R.string.home_search_hint)
                        },
                    style = typography.bodyMd,
                    color = ink,
                    modifier = Modifier.testTag(if (line == HomeHeadLine.SEARCH_HINT) "home_search_hint" else "home_head_line"),
                )
            }
        }
    }
}
