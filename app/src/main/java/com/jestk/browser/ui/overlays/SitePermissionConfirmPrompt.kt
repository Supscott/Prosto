package com.jestk.browser.ui.overlays

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.domain.model.SitePermissionChoice
import com.jestk.browser.domain.model.SiteResource
import com.jestk.browser.ui.components.DockPromptAction
import com.jestk.browser.ui.components.DockPromptCard

/**
 * Asks whether [host] may use the camera and / or microphone, or know the location. Stacked full-width buttons:
 * "Allow always" (only when [canRemember]), "Allow this time" and "Block". Back and a tap outside
 * the card count as Block.
 */
@Composable
internal fun SitePermissionConfirmPrompt(
    host: String,
    resources: Set<SiteResource>,
    canRemember: Boolean,
    onChoice: (SitePermissionChoice) -> Unit,
) {
    val title = stringResource(
        when {
            SiteResource.LOCATION in resources -> R.string.site_permission_title_location
            SiteResource.CAMERA in resources && SiteResource.MICROPHONE in resources ->
                R.string.site_permission_title_camera_microphone
            SiteResource.CAMERA in resources -> R.string.site_permission_title_camera
            else -> R.string.site_permission_title_microphone
        },
        breakableHost(host),
    )
    // Stacked buttons show the last primary action on top.
    val actions = listOfNotNull(
        DockPromptAction(
            stringResource(R.string.site_permission_allow_once),
            { onChoice(SitePermissionChoice.ALLOW_ONCE) },
            primary = !canRemember,
            testTag = "site_permission_allow_once",
        ),
        DockPromptAction(
            stringResource(R.string.site_permission_block),
            { onChoice(SitePermissionChoice.BLOCK) },
            testTag = "site_permission_block",
        ),
        if (canRemember) {
            DockPromptAction(
                stringResource(R.string.site_permission_allow_always),
                { onChoice(SitePermissionChoice.ALLOW_ALWAYS) },
                primary = true,
                testTag = "site_permission_allow_always",
            )
        } else {
            null
        },
    )
    DockPromptCard(
        title = title,
        icon = when {
            SiteResource.LOCATION in resources -> Icons.Outlined.LocationOn
            SiteResource.CAMERA in resources -> Icons.Outlined.Videocam
            else -> Icons.Outlined.Mic
        },
        onDismiss = { onChoice(SitePermissionChoice.BLOCK) },
        actions = actions,
        stackActions = true,
    )
}

/** A long host wraps after a dot instead of in the middle of a label (zero-width space). */
internal fun breakableHost(host: String): String = host.replace(".", ".​")
