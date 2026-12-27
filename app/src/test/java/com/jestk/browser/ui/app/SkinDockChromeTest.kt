package com.jestk.browser.ui.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertWithMessage
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.ui.components.AddressBarCapsuleHeight
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.components.DockCapsuleHeight
import com.jestk.browser.ui.skin.FrameKind
import com.jestk.browser.ui.skin.SkinDock
import com.jestk.browser.ui.skin.SkinFrame
import com.jestk.browser.ui.skin.addressArc
import com.jestk.browser.ui.skin.reach
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test

class SkinDockChromeTest {
    private val docks =
        FrameKind.entries.flatMap { kind ->
            listOf(0f, 13f, 26f).map { arc ->
                SkinDock(SkinFrame(kind, fill = Color.Black, stroke = Color.White, strokeWidth = 4f, corner = 4f), arc = arc)
            }
        }

    @Test
    fun thePageEndsBeforeTheHighestPointOfEveryPanelInEveryLayout() {
        for (dock in docks) {
            for (layout in DockLayout.entries) {
                val state = BrowserUiState(settings = BrowserSettings(dockLayout = layout))
                val chrome = state.pageChrome(SkinRoom(dock, barExtra = 28.dp))
                val dockSide = if (layout.isDockAtTop) chrome.top else chrome.bottom
                val barSide = if (layout.isDockAtTop) chrome.bottom else chrome.top
                val name = "${dock.frame.kind} arc ${dock.arc} $layout"
                assertWithMessage(name).that(dockSide.value).isAtLeast((DockBottomMargin + DockCapsuleHeight + dock.reach).value)
                if (layout.hasAddressBar) {
                    val bar = DockBottomMargin + AddressBarCapsuleHeight + 28.dp + dock.reach
                    assertWithMessage(name).that(barSide.value).isAtLeast(bar.value)
                }
            }
        }
    }

    @Test
    fun theAddressPanelsArcStaysWithinTheLipUnderItsPill() {
        for (dock in docks) assertWithMessage("${dock.arc}").that(dock.addressArc).isAtMost(8f)
    }
}
