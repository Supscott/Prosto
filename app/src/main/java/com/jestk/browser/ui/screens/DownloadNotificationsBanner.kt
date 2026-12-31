package com.jestk.browser.ui.screens

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jestk.browser.R
import com.jestk.browser.engine.download.HoriDownloadService
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.theme.LocalProstoTypography

/** True when the progress of a download cannot be shown: the app's notifications or their channel are off. */
internal fun areDownloadNotificationsBlocked(context: Context): Boolean {
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return true
    // The channel does not exist before the first download, which is not the same as switched off.
    val channel = manager.getNotificationChannel(HoriDownloadService.CHANNEL_ID_DOWNLOADS)
    return channel?.importance == NotificationManager.IMPORTANCE_NONE
}

/** Asked again on every return to the screen, so it follows what the user did in Android settings. */
@Composable
internal fun rememberDownloadNotificationsBlocked(): Boolean {
    val context = LocalContext.current
    var blocked by remember(context) { mutableStateOf(areDownloadNotificationsBlocked(context)) }
    LifecycleResumeEffect(context) {
        blocked = areDownloadNotificationsBlocked(context)
        onPauseOrDispose {}
    }
    return blocked
}

@Composable
internal fun DownloadNotificationsBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    GroupedRow(
        index = 0,
        count = 1,
        modifier = modifier,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Icon(
            imageVector = Icons.Default.NotificationsOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.downloads_notifications_off),
                style = LocalProstoTypography.current.bodyMd,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(R.string.downloads_notifications_open))
            }
        }
    }
}
