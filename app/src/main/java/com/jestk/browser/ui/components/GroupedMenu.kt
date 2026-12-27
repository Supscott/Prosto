package com.jestk.browser.ui.components

import com.jestk.browser.ui.skin.SkinMenu
import com.jestk.browser.ui.skin.currentSkin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shadow of a menu that floats over the page, which may have the menu's own colour. */
val FloatingMenuElevation = 3.dp

/** Collects the groups of a [GroupedMenu]. */
class MenuGroups {
    internal val groups = mutableListOf<@Composable ColumnScope.() -> Unit>()

    fun group(content: @Composable ColumnScope.() -> Unit) {
        groups += content
    }
}

/**
 * A menu of separate flat tonal groups with a [MenuGroupGap] between them instead of dividers.
 * A menu over a scrim or a sheet passes no [elevation].
 */
@Composable
fun GroupedMenu(
    modifier: Modifier = Modifier,
    elevation: Dp = FloatingMenuElevation,
    build: MenuGroups.() -> Unit,
) {
    val groups = MenuGroups().apply(build).groups
    val skin = currentSkin()
    if (skin != null) {
        SkinMenu(skin, modifier, groups)
        return
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(MenuGroupGap)) {
        groups.forEachIndexed { index, content ->
            Surface(
                shape = groupedShape(index, groups.size, inner = 8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = elevation,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(4.dp), content = content)
            }
        }
    }
}
