package com.jestk.browser.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NoEncryption
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalProstoTypography

/** A page sent without encryption: anyone on the way can read and change it. */
internal fun isInsecurePage(url: String): Boolean = url.startsWith("http://", ignoreCase = true)

/**
 * The red struck-through lock of a plain http page, in place of the site's icon, which must not hide
 * it. A tap says what it means. It takes a [slot] of the icon's size and a touch area wider than it.
 */
@Composable
internal fun InsecureLock(size: Dp, modifier: Modifier = Modifier, slot: Dp = 18.dp, tint: Color = MaterialTheme.colorScheme.error) {
    var isExplained by remember { mutableStateOf(false) }
    val typography = LocalProstoTypography.current
    Box(modifier = modifier.size(slot), contentAlignment = Alignment.Center) {
        Box(
            modifier =
                Modifier
                    .requiredSize(32.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { isExplained = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.NoEncryption,
                contentDescription = stringResource(R.string.connection_insecure_short),
                tint = tint,
                modifier = Modifier.size(size),
            )
        }
        DropdownMenu(expanded = isExplained, onDismissRequest = { isExplained = false }) {
            Column(Modifier.widthIn(max = 260.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = stringResource(R.string.connection_insecure_title),
                    style = typography.bodyMd.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = stringResource(R.string.connection_insecure_hint),
                    style = typography.bodySm,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
