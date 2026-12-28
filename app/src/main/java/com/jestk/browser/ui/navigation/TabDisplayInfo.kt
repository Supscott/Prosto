package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.displayAddress
import com.jestk.browser.util.displayAddressHostLength
import com.jestk.browser.util.displayTitle
import com.jestk.browser.util.extractDomain
import kotlinx.coroutines.isActive

internal data class TabDisplayInfo(
    val title: String,
    val url: String,
    val domain: String,
    val isCertificateError: Boolean = false,
    val isInsecure: Boolean = false,
    /** When [title] is the page's address, the length of the host it starts with; otherwise 0. */
    val titleHostLength: Int = 0,
)

internal fun resolveTabDisplayInfo(
    tab: Tab,
    isActive: Boolean,
    isHome: Boolean,
    uiState: BrowserUiState,
    homeTitle: String,
    fallbackTitle: String,
    certificateTitle: String,
    insecureTitle: String,
): TabDisplayInfo {
    // Display only: the tab keeps its stored title and address under the certificate error screen.
    val certificateError = uiState.certificateErrorsByTab[tab.id]?.takeUnless { isHome }
    val currentTitle =
        when {
            isHome -> homeTitle
            certificateError != null -> certificateTitle
            isActive && uiState.pageTitle.isNotEmpty() -> uiState.pageTitle
            tab.title.isNotEmpty() -> tab.title
            else -> fallbackTitle
        }
    val currentUrl = if (isActive && uiState.currentUrl.isNotEmpty()) uiState.currentUrl else tab.url
    val currentDomain = if (isHome) "" else extractDomain(certificateError?.failedUrl ?: currentUrl)
    // As with a certificate warning, on plain http the title is the message and the line under it says whose page it is.
    if (!isHome && certificateError == null && isInsecurePage(currentUrl)) {
        return TabDisplayInfo(title = insecureTitle, url = currentUrl, domain = currentDomain, isInsecure = true)
    }
    // The certificate warning keeps its own title: it is the message.
    if (uiState.settings.dockOptions.showAddress && !isHome && certificateError == null) {
        val address = displayAddress(currentUrl)
        if (address.isNotEmpty()) {
            return TabDisplayInfo(title = address, url = currentUrl, domain = "", titleHostLength = displayAddressHostLength(currentUrl))
        }
    }
    return TabDisplayInfo(title = displayTitle(currentTitle), url = currentUrl, domain = currentDomain, isCertificateError = certificateError != null)
}

/**
 * Measures the active tab's title and domain and returns the wider of the two as a width in dp.
 */
@Composable
internal fun rememberActiveTabTextWidth(
    activeDisplayInfo: TabDisplayInfo,
    density: Density,
): Dp {
    val textMeasurer = rememberTextMeasurer()
    val typography = LocalProstoTypography.current

    val titleStyle = remember(typography, activeDisplayInfo.domain.isEmpty()) {
        typography.labelMd.copy(
            fontSize = if (activeDisplayInfo.domain.isEmpty()) ActiveTabPillDefaults.TitleFontSizeStandard else ActiveTabPillDefaults.TitleFontSizeWithDomain,
            fontWeight = FontWeight.Bold,
        )
    }
    val domainStyle = remember(typography) {
        typography.bodySm.copy(
            fontSize = ActiveTabPillDefaults.DomainFontSize,
            fontWeight = FontWeight.Normal,
        )
    }

    val measuredTextWidthDp = remember(
        textMeasurer,
        activeDisplayInfo.title,
        activeDisplayInfo.domain,
        titleStyle,
        domainStyle,
        density,
    ) {
        val measuredTitlePx = textMeasurer.measure(
            text = activeDisplayInfo.title,
            style = titleStyle,
            maxLines = 1,
        ).size.width.toFloat()
        val minRealisticTitlePx = with(density) { (activeDisplayInfo.title.length * 3.5.sp.value).sp.toPx() }
        val titleWidthPx = if (measuredTitlePx >= minRealisticTitlePx) {
            measuredTitlePx
        } else {
            with(density) { (activeDisplayInfo.title.length * ActiveTabPillDefaults.FallbackTitleCharWidthSp.value).sp.toPx() }
        }

        val domainWidthPx = if (activeDisplayInfo.domain.isNotEmpty()) {
            val measuredDomainPx = textMeasurer.measure(
                text = activeDisplayInfo.domain,
                style = domainStyle,
                maxLines = 1,
            ).size.width.toFloat()
            val minRealisticDomainPx = with(density) { (activeDisplayInfo.domain.length * 3.0.sp.value).sp.toPx() }
            if (measuredDomainPx >= minRealisticDomainPx) {
                measuredDomainPx
            } else {
                with(density) { (activeDisplayInfo.domain.length * ActiveTabPillDefaults.FallbackDomainCharWidthSp.value).sp.toPx() }
            }
        } else {
            0f
        }

        val maxTextWidthPx = maxOf(titleWidthPx, domainWidthPx)
        with(density) { maxTextWidthPx.toDp() }
    }
    return measuredTextWidthDp
}
