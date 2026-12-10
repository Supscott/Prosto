package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.ProstoSwitchRow
import com.jestk.browser.ui.components.groupedShape

/** The JavaScript and desktop User-Agent switches of the workspace sheet. */
@Composable
internal fun WorkspaceWebPrefsSwitches(
    webPrefs: WebPrefs,
    onChange: (WebPrefs) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(GroupedListGap),
    ) {
        WebPrefSwitch(
            index = 0,
            label = stringResource(R.string.workspace_javascript),
            checked = webPrefs.javaScript,
            onCheckedChange = { onChange(webPrefs.copy(javaScript = it)) },
            tag = "workspace_javascript_switch",
        )
        WebPrefSwitch(
            index = 1,
            label = stringResource(R.string.workspace_desktop_user_agent),
            checked = webPrefs.desktopUa,
            onCheckedChange = { onChange(webPrefs.copy(desktopUa = it)) },
            tag = "workspace_desktop_ua_switch",
        )
    }
}

@Composable
private fun WebPrefSwitch(
    index: Int,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    ProstoSwitchRow(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier
            .clip(groupedShape(index, 2))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .testTag(tag),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
    }
}
