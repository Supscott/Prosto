package com.jestk.browser.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.AppUpdateUiState
import com.jestk.browser.ui.overlays.SUPPORT_URL
import com.jestk.browser.ui.overlays.launchFeedbackUrl
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState

@Composable
internal fun SettingsAboutSection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    context: Context,
    appVersion: String,
) {
    SettingsSectionHeader(title = stringResource(R.string.settings_group_updates))
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.Default.SystemUpdate,
                title = stringResource(R.string.update_setting_title),
                summary = stringResource(R.string.update_setting_summary),
                checked = uiState.settings.isAutoUpdateEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetAutoUpdateEnabled(it)) },
            )
        }

        row {
            HyperlinkRow(
                icon = Icons.Default.SystemUpdate,
                title = stringResource(R.string.update_check_manual),
                subtitle = stringResource(
                    // "Latest" is claimed only after a check has said so.
                    if (uiState.updateState == AppUpdateUiState.UpToDate) {
                        R.string.update_check_up_to_date
                    } else {
                        R.string.update_installed_version
                    },
                    appVersion,
                ),
                onClick = {
                    onEvent(BrowserUiEvent.CheckForUpdate(manual = true))
                },
            )
        }

    }

    SettingsSectionHeader(title = stringResource(R.string.settings_group_help))
    SettingsGroup {
        row {
            HyperlinkRow(
                icon = Icons.Default.School,
                title = stringResource(R.string.settings_tutorial_title),
                subtitle = stringResource(R.string.settings_tutorial_summary),
                onClick = { onEvent(HomeUiEvent.OpenTutorial) },
            )
        }

        row {
            HyperlinkRow(
                icon = Icons.AutoMirrored.Filled.Chat,
                title = stringResource(R.string.settings_about_feedback_title),
                subtitle = stringResource(R.string.settings_about_feedback_summary),
                onClick = {
                    onEvent(BrowserUiEvent.OpenFeedbackSheet)
                },
            )
        }

    }

    SettingsSectionHeader(title = stringResource(R.string.settings_group_project))
    SettingsGroup {
        row {
            HyperlinkRow(
                icon = Icons.Default.Public,
                title = stringResource(R.string.about_app_website_title),
                subtitle = stringResource(R.string.about_app_website_summary),
                onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://prosto.jestk.com"))
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, R.string.error_cannot_open_link, Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }

        row {
            HyperlinkRow(
                icon = Icons.Default.Code,
                title = stringResource(R.string.about_app_github_title),
                subtitle = stringResource(R.string.about_app_github_summary),
                onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Supscott/Prosto"))
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, R.string.error_cannot_open_link, Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }

        row {
            HyperlinkRow(
                icon = Icons.Default.Favorite,
                title = stringResource(R.string.settings_about_support_title),
                subtitle = stringResource(R.string.settings_about_support_summary),
                onClick = { launchFeedbackUrl(context, SUPPORT_URL) },
            )
        }

        row { LicensesRows(context = context) }
    }
}

/** Installed build's versionName, or "" when the package manager cannot tell. */
@Composable
internal fun rememberAppVersion(): String {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: ""
    }
}

@Composable
internal fun SettingsFooter(appVersion: String) {
    // Footer Note
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }

        Text(
            text = stringResource(R.string.about_love_footer),
            style = LocalProstoTypography.current.bodySm,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.about_version, appVersion),
            style = LocalProstoTypography.current.labelSm,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
