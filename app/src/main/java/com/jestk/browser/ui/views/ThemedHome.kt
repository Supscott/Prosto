package com.jestk.browser.ui.views

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.jestk.browser.R
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.GenHomeBlock
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.SiteFavicon
import com.jestk.browser.ui.components.SiteLetterTile
import com.jestk.browser.ui.gentheme.FullHeroRoom
import com.jestk.browser.ui.gentheme.GenLook
import com.jestk.browser.ui.gentheme.ThemeDrift
import com.jestk.browser.ui.gentheme.ThemeFullHero
import com.jestk.browser.ui.gentheme.ThemeHomeBackground
import com.jestk.browser.ui.gentheme.ThemeHomeBlocks
import com.jestk.browser.ui.gentheme.ThemeHomeCard
import com.jestk.browser.ui.gentheme.ThemeSearchCard
import com.jestk.browser.ui.gentheme.ThemeSite
import com.jestk.browser.ui.gentheme.ThemeTiles
import com.jestk.browser.ui.gentheme.ThemeTitleBar
import com.jestk.browser.ui.gentheme.hasFullHero
import com.jestk.browser.ui.gentheme.siteColor
import com.jestk.browser.ui.overlays.LocalSearchOpenOrigin
import com.jestk.browser.engine.FaviconManager

private val Gutter = 16.dp

/** What a generated theme's Home shows; null leaves the piece out. */
internal class ThemedHomeContent(
    val title: String,
    val stats: String?,
    val searchHint: String?,
    val favorites: List<FavoriteItem>,
    val workspaces: List<Workspace>,
    val activeWorkspaceId: String,
    /** An event with something to do, under the heading. */
    val event: (@Composable () -> Unit)?,
    val frequentSites: (@Composable (Modifier) -> Unit)?,
)

/** Home as a generated theme lays it out: its background, then the heading, the search and the favourites in its own order. */
@Composable
internal fun ThemedHome(
    look: GenLook,
    content: ThemedHomeContent,
    actions: HomeFavoriteActions,
    onTitleClick: () -> Unit,
    onSearch: () -> Unit,
    bars: HomeBars,
    topRoom: Dp,
    bottomRoom: Dp,
    isPreview: Boolean,
    modifier: Modifier = Modifier,
) {
    val skin = look.skin
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        ThemeHomeBackground(skin)
        ThemeFullHero(skin, maxWidth)
        if (look.isAnimated && !isPreview) ThemeDrift(skin)
        val viewport = maxHeight - bars.top - topRoom - bottomRoom
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = bars.top)
                // A miniature does not scroll: it crops the bottom instead.
                .then(if (isPreview) Modifier.wrapContentHeight(Alignment.Top, unbounded = true) else Modifier.verticalScroll(rememberScrollState()))
                .padding(top = topRoom, bottom = bottomRoom)
                .absolutePadding(left = bars.left + Gutter, right = bars.right + Gutter),
        ) {
            ThemeHomeBlocks(skin, viewport) { block, heroHeight ->
                when (block) {
                    GenHomeBlock.CARD -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ThemeHomeCard(
                            skin, content.title, content.stats, look.home, heroHeight,
                            if (skin.hasFullHero) Modifier.padding(bottom = FullHeroRoom) else Modifier,
                            Modifier.testTag("workspace_title").clickable(onClickLabel = stringResource(R.string.a11y_open_workspaces), onClick = onTitleClick),
                        ) { ThemeTitleBar(skin, "home", content.title, "home", look.home) }
                        content.event?.invoke()
                    }
                    GenHomeBlock.SEARCH -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        content.searchHint?.let { hint ->
                            ThemeSearchCard(skin, hint, look.home, fieldModifier = searchField(onSearch)) {
                                ThemeTitleBar(skin, "search", hint, "search", look.home)
                            }
                        }
                        // The strip scrolls from edge to edge of the screen and has a gutter of its own.
                        content.frequentSites?.invoke(Modifier.widerBy(Gutter))
                    }
                    GenHomeBlock.TILES -> Favorites(look, content, actions)
                }
            }
        }
    }
}

@Composable
private fun Favorites(look: GenLook, content: ThemedHomeContent, actions: HomeFavoriteActions) {
    val sites = content.favorites.mapIndexed { i, favorite ->
        val name = favorite.title.ifEmpty { favorite.url }
        ThemeSite(name, name.take(1).uppercase(), look.skin.siteColor(i, look.skin.ink.accent)) {
            val icon = favorite.iconUrl ?: FaviconManager.extractFallbackFaviconUrl(favorite.url)
            SiteFavicon(faviconUrl = icon, imageSize = 24.dp, containerSize = 28.dp) { SiteLetterTile(site = favorite.url, size = 28.dp) }
        }
    }
    val addSite = stringResource(R.string.a11y_add_favorite)
    ThemeTiles(look.skin, sites, stringResource(R.string.add_action), look.home, Modifier.testTag("home_favorites")) { index, tile ->
        val favorite = index?.let(content.favorites::get)
        if (favorite == null) {
            tile(Modifier.clickable(onClickLabel = addSite, role = Role.Button, onClick = actions.onAdd))
        } else {
            FavoriteTouch(
                item = PresetFavorite(favorite.id, favorite.title.ifEmpty { favorite.url }, favorite.url),
                workspaces = content.workspaces,
                activeWorkspaceId = content.activeWorkspaceId,
                onClick = { actions.onSelect(favorite.url) },
                onDelete = { actions.onDelete(favorite.id) },
                onMoveToWorkspace = { actions.onMoveToWorkspace(favorite.id, it) },
                content = tile,
            )
        }
    }
}

/** The tap that opens search, leaving the field's place for the overlay to fly from, as [HomeSearchField] does. */
@Composable
private fun searchField(onClick: () -> Unit): Modifier {
    val origin = LocalSearchOpenOrigin.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val presses = remember { MutableInteractionSource() }
    LaunchedEffect(presses, origin) {
        presses.interactions.collect {
            when (it) {
                is PressInteraction.Press -> origin?.expect(bounds)
                is PressInteraction.Cancel -> origin?.stopExpecting()
            }
        }
    }
    return Modifier
        .testTag("home_search_field")
        .onGloballyPositioned { bounds = it.boundsInRoot() }
        .clickable(presses, LocalIndication.current, role = Role.Button) {
            origin?.publish(bounds)
            onClick()
        }
}

private fun Modifier.widerBy(side: Dp) = layout { measurable, constraints ->
    val out = side.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = 2 * out))
    layout(placeable.width - 2 * out, placeable.height) { placeable.place(-out, 0) }
}
