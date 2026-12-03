package com.jestk.browser.ui.overlays

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.jestk.browser.ui.theme.ProstoBorders
import com.jestk.browser.ui.theme.ProstoShapes

/**
 * The whole body of a bordered `ModalBottomSheet`: drag handle, content and the window insets,
 * all inside the card border.
 *
 * The border must live here, inside the sheet's Surface. Material3 applies the sheet's `modifier`
 * before `draggableAnchors`, so a border passed there stays at the top of the screen. The sheet
 * must be given `dragHandle = null` and zero `contentWindowInsets`; the insets are applied here,
 * inside the border, so that it reaches the bottom of the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BorderedSheetColumn(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(border = ProstoBorders.cardBorder(isDark), shape = ProstoShapes.BottomSheet)
            .windowInsetsPadding(BottomSheetDefaults.windowInsets),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}
