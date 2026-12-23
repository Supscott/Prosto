package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.webkit.WebViewFeature
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalProstoTypography

/** Keeps the live card over the card of the workspace at [activeIndex] while the carousel scrolls. */
@Composable
internal fun LiveCardFollowsCarousel(switcher: WorkspaceSwitcherState, pagerState: PagerState, activeIndex: () -> Int) {
    // Right to left, the next cards stand on the left.
    val sign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    DisposableEffect(switcher, pagerState, sign) {
        switcher.activeCardScrollX = {
            val info = pagerState.layoutInfo
            (activeIndex() - pagerState.currentPage - pagerState.currentPageOffsetFraction) *
                (info.pageSize + info.pageSpacing) * sign
        }
        onDispose { switcher.activeCardScrollX = { 0f } }
    }
}

/** Workspaces are separate WebView profiles; without them they share cookies and sign-ins. */
internal var areWorkspaceLoginsShared: () -> Boolean = {
    runCatching { !WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }.getOrDefault(true)
}

/** The large title of the workspaces overview and its round close button. */
@Composable
internal fun WorkspacesOverviewHeader(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.workspaces_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (remember { areWorkspaceLoginsShared() }) {
                Text(
                    text = stringResource(R.string.workspaces_shared_logins_note),
                    style = LocalProstoTypography.current.bodySm,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(
            onClick = onClose,
            modifier =
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .testTag("workspaces_overview_close_button"),
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** The filled "New workspace" button at the bottom right of the overview. */
@Composable
internal fun NewWorkspaceButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        modifier = modifier.heightIn(min = 56.dp).testTag("add_workspace_button"),
    ) {
        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.workspace_add),
            style = LocalProstoTypography.current.bodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}
