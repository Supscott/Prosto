package com.jestk.browser.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.SetDockOptions

/** What the dock shows (PRO-447), as rows of the group under the layout picker. */
internal fun SettingsGroupScope.dockOptionRows(
    options: DockOptions,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    row {
        SettingToggleRow(
            icon = Icons.Default.Search,
            title = stringResource(R.string.dock_search_button_title),
            summary = stringResource(R.string.dock_search_button_summary),
            checked = options.showSearchButton,
            onCheckedChange = { onEvent(SetDockOptions(options.copy(showSearchButton = it))) },
        )
    }
    row {
        SettingToggleRow(
            icon = Icons.Default.Close,
            title = stringResource(R.string.dock_close_button_title),
            summary = stringResource(R.string.dock_close_button_summary),
            checked = options.showCloseButton,
            onCheckedChange = { onEvent(SetDockOptions(options.copy(showCloseButton = it))) },
        )
    }
    row {
        SettingToggleRow(
            icon = Icons.Default.Link,
            title = stringResource(R.string.dock_address_title),
            summary = stringResource(R.string.dock_address_summary),
            checked = options.showAddress,
            onCheckedChange = { onEvent(SetDockOptions(options.copy(showAddress = it))) },
        )
    }
    row {
        SettingToggleRow(
            icon = Icons.Default.ViewCarousel,
            title = stringResource(R.string.dock_previews_title),
            summary = stringResource(R.string.dock_previews_summary),
            checked = options.showPreviews,
            onCheckedChange = { onEvent(SetDockOptions(options.copy(showPreviews = it))) },
        )
    }
    row {
        SettingToggleRow(
            icon = Icons.Default.GridView,
            title = stringResource(R.string.dock_tabs_button_title),
            summary = stringResource(R.string.dock_tabs_button_summary),
            checked = options.showTabsButton,
            onCheckedChange = { onEvent(SetDockOptions(options.copy(showTabsButton = it))) },
        )
    }
}
