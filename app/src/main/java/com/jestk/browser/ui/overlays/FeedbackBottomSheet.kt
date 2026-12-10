package com.jestk.browser.ui.overlays

import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.GroupedListGap
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.MaterialTheme
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme

const val FEEDBACK_FORM_URL = "https://prostobrowser.com/feedback"
const val DISCORD_COMMUNITY_URL = "https://prostobrowser.com/discord"
const val TELEGRAM_COMMUNITY_URL = "https://t.me/prosto_browser_chat"
const val GITHUB_ISSUES_URL = "https://github.com/Supscott/Prosto/issues"
// A plain tip link: Google Play allows it only while the page grants no perks (no memberships or shop).
const val SUPPORT_URL = "https://ko-fi.com/jestk"

/**
 * Safely dispatches an external URL intent with guard against missing browser/activity
 * or security restrictions.
 */
internal fun launchFeedbackUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.error_cannot_open_link, Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, R.string.error_cannot_open_link, Toast.LENGTH_SHORT).show()
    }
}

/**
 * Thumb-reachable bottom sheet that provides users with four feedback channels, in order: the
 * website message form, the Discord server, Telegram Community Chat and GitHub Issues.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackBottomSheet(
    onDismiss: () -> Unit,
    onFeedbackSubmitted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Half-expanded would hide the last option on short screens.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier,
    ) {
        FeedbackBottomSheetContent(
            onDismiss = onDismiss,
            onFeedbackSubmitted = onFeedbackSubmitted,
        )
    }
}

/**
 * Content container of FeedbackBottomSheet, extracted for reusability and preview/unit testing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackBottomSheetContent(
    onDismiss: () -> Unit,
    onFeedbackSubmitted: () -> Unit,
    modifier: Modifier = Modifier,
    showDragHandle: Boolean = false,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    fun open(url: String) {
        launchFeedbackUrl(context, url)
        onFeedbackSubmitted()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GroupedListGap),
    ) {
        if (showDragHandle) {
            BottomSheetDefaults.DragHandle()
        }

        SheetHeader(
            title = stringResource(R.string.feedback_sheet_title),
            closeDescription = stringResource(R.string.dismiss),
            onClose = onDismiss,
        )

        // Row 1: Message form on the website (no account needed)
        FeedbackChannelRow(
            index = 0,
            icon = Icons.Default.Email,
            iconTint = colors.primary,
            title = stringResource(R.string.feedback_sheet_message_title),
            description = stringResource(R.string.feedback_sheet_message_desc),
            onClick = { open(FEEDBACK_FORM_URL) },
        )
        // Row 2: Discord server (a redirect on the website, so the invite can change)
        FeedbackChannelRow(
            index = 1,
            icon = ImageVector.vectorResource(R.drawable.ic_brand_discord),
            iconTint = Color.Unspecified,
            title = stringResource(R.string.feedback_sheet_discord_title),
            description = stringResource(R.string.feedback_sheet_discord_desc),
            onClick = { open(DISCORD_COMMUNITY_URL) },
        )
        // Row 3: Telegram Community Chat
        FeedbackChannelRow(
            index = 2,
            icon = ImageVector.vectorResource(R.drawable.ic_brand_telegram),
            iconTint = Color.Unspecified,
            title = stringResource(R.string.feedback_sheet_telegram_title),
            description = stringResource(R.string.feedback_sheet_telegram_desc),
            onClick = { open(TELEGRAM_COMMUNITY_URL) },
        )
        // Row 4: GitHub Issues
        FeedbackChannelRow(
            index = 3,
            icon = ImageVector.vectorResource(R.drawable.ic_brand_github),
            iconTint = colors.onSurface,
            title = stringResource(R.string.feedback_sheet_github_title),
            description = stringResource(R.string.feedback_sheet_github_desc),
            onClick = { open(GITHUB_ISSUES_URL) },
        )
    }
}

private const val FEEDBACK_CHANNELS = 4

@Composable
private fun FeedbackChannelRow(
    index: Int,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    GroupedRow(index = index, count = FEEDBACK_CHANNELS, onClick = onClick) {
        Box(
            modifier = Modifier.size(40.dp).background(colors.surfaceContainerLowest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Preview(name = "Feedback Bottom Sheet Light")
@Composable
fun FeedbackBottomSheetLightPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FeedbackBottomSheetContent(
                onDismiss = {},
                onFeedbackSubmitted = {},
                showDragHandle = true,
            )
        }
    }
}

@Preview(name = "Feedback Bottom Sheet Dark")
@Composable
fun FeedbackBottomSheetDarkPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FeedbackBottomSheetContent(
                onDismiss = {},
                onFeedbackSubmitted = {},
                showDragHandle = true,
            )
        }
    }
}
