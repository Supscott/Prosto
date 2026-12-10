package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.ui.components.ProstoSwitchRow
import com.jestk.browser.ui.theme.DarkOnSurface
import com.jestk.browser.ui.theme.DarkSurfaceVariant
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.ProstoBorders
import com.jestk.browser.ui.theme.ProstoCanvasFloor
import com.jestk.browser.ui.theme.ProstoDarkText
import com.jestk.browser.ui.theme.ProstoShapes

/** The JavaScript and desktop User-Agent switches of the workspace sheet. */
@Composable
internal fun WorkspaceWebPrefsSwitches(
    isDark: Boolean,
    webPrefs: WebPrefs,
    onChange: (WebPrefs) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ProstoShapes.Md)
            .background(if (isDark) DarkSurfaceVariant.copy(alpha = 0.4f) else ProstoCanvasFloor)
            .border(border = ProstoBorders.hairlineBorder(isDark), shape = ProstoShapes.Md)
            .padding(vertical = 4.dp),
    ) {
        WebPrefSwitch(
            isDark = isDark,
            label = stringResource(R.string.workspace_javascript),
            checked = webPrefs.javaScript,
            onCheckedChange = { onChange(webPrefs.copy(javaScript = it)) },
            tag = "workspace_javascript_switch",
        )
        WebPrefSwitch(
            isDark = isDark,
            label = stringResource(R.string.workspace_desktop_user_agent),
            checked = webPrefs.desktopUa,
            onCheckedChange = { onChange(webPrefs.copy(desktopUa = it)) },
            tag = "workspace_desktop_ua_switch",
        )
    }
}

@Composable
private fun WebPrefSwitch(
    isDark: Boolean,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    ProstoSwitchRow(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.testTag(tag),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = LocalProstoTypography.current.bodyMd,
            color = if (isDark) DarkOnSurface else ProstoDarkText,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
    }
}
