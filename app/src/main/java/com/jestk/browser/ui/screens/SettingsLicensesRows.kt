package com.jestk.browser.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.components.GroupedRow

/** One third-party component. Names and licence identifiers are proper nouns and are not translated. */
internal data class Attribution(val name: String, val licence: String, val url: String)

/**
 * Mirrors `LICENSES/filter-lists.md` and `NOTICE`. The adblock-rust version is the one pinned in
 * `native/adblock-jni/Cargo.toml`.
 */
internal val ATTRIBUTIONS: List<Attribution> = listOf(
    Attribution("Acorn 8.19.0", "MIT", "https://github.com/acornjs/acorn"),
    Attribution("adblock-rust 0.13.9", "MPL-2.0", "https://crates.io/crates/adblock/0.13.9"),
    Attribution("uBlock Origin resources", "GPL-3.0", "https://github.com/gorhill/uBlock"),
    Attribution("EasyList, EasyPrivacy, EasyList Cookie", "GPL-3.0-or-later / CC BY-SA 3.0", "https://easylist.to/"),
    Attribution("RU AdList (language filter)", "CC BY 3.0", "https://forums.lanik.us/viewforum.php?f=102"),
    Attribution("uBlock filters (uAssets)", "GPL-3.0", "https://github.com/uBlockOrigin/uAssets"),
    Attribution("AdGuard Mobile Ads, Tracking Protection", "GPL-3.0", "https://github.com/AdguardTeam/AdguardFilters"),
)

/**
 * A collapsible "Open-source licences" entry, the last one of the About list; each line opens the
 * component's page. The expanded lines join the list, so they take over its closing corners.
 */
@Composable
internal fun LicensesRows(context: Context) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val position = LocalRowPosition.current
    val count = position.count + if (expanded) ATTRIBUTIONS.size else 0
    CompositionLocalProvider(LocalRowPosition provides position.copy(count = count)) {
        HyperlinkRow(
            icon = Icons.Default.Description,
            title = stringResource(R.string.about_licenses_title),
            subtitle = stringResource(R.string.about_licenses_summary),
            onClick = { expanded = !expanded },
        )
    }
    if (expanded) {
        ATTRIBUTIONS.forEachIndexed { index, item ->
            GroupedRow(index = position.index + 1 + index, count = count, onClick = { openLink(context, item.url) }) {
                // As wide as a row icon, so the names line up with the titles above.
                Spacer(modifier = Modifier.width(22.dp))
                SettingsRowTexts(title = item.name, summary = item.licence, modifier = Modifier.weight(1f))
            }
        }
    }
}

private fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, R.string.error_cannot_open_link, Toast.LENGTH_SHORT).show()
    }
}
