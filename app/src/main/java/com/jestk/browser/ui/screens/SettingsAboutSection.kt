package com.jestk.browser.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.HomeUiEvent

internal const val PRIVACY_POLICY_URL = "https://prostobrowser.com/privacy"

@Composable
internal fun SettingsAboutSection(
    onEvent: (BrowserUiEvent) -> Unit,
    context: Context,
) {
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
                onClick = { openLink(context, "https://prostobrowser.com") },
            )
        }

        row {
            HyperlinkRow(
                icon = Icons.Default.PrivacyTip,
                title = stringResource(R.string.about_app_privacy_title),
                subtitle = stringResource(R.string.about_app_privacy_summary),
                onClick = { openLink(context, PRIVACY_POLICY_URL) },
            )
        }

        row {
            HyperlinkRow(
                icon = Icons.Default.Code,
                title = stringResource(R.string.about_app_github_title),
                subtitle = stringResource(R.string.about_app_github_summary),
                onClick = { openLink(context, "https://github.com/Supscott/Prosto") },
            )
        }

        row { LicensesRows(context = context) }
    }
}

private fun openLink(
    context: Context,
    url: String,
) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, R.string.error_cannot_open_link, Toast.LENGTH_SHORT).show()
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
