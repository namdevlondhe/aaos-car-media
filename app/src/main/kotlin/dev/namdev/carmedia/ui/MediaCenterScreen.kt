package dev.namdev.carmedia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.namdev.carmedia.core.ContentStyle
import dev.namdev.hmi.components.HmiButton
import dev.namdev.hmi.components.HmiButtonStyle
import dev.namdev.hmi.components.HmiTextInput
import dev.namdev.hmi.components.RestrictionNotice
import dev.namdev.hmi.focus.hmiFocusRing
import dev.namdev.hmi.theme.HmiTheme
import dev.namdev.hmi.ux.LocalUxRestrictions

/**
 * A small media center: the in-app view of the library for phones, tablets and development. It lays pages out
 * only from what the media items say (browsable/playable, content style, group, explicit), the same contract the
 * AAOS media center and Android Auto follow, so what you see here is what the car shows.
 */
@Composable
fun MediaCenterScreen(client: LibraryClient, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val state = remember(client) { MediaCenterState(client, scope) }
    LaunchedEffect(state) { state.load() }
    val nowPlaying by client.nowPlaying.collectAsState()

    Column(modifier.fillMaxSize().background(HmiTheme.colors.background)) {
        TopBar(state)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (state.searchQuery != null) {
                SearchPage(state, nowPlaying?.mediaId)
            } else {
                BrowsePage(state, nowPlaying?.mediaId, onPlayFolder = { client.play(it.id) })
            }
        }
        nowPlaying?.let { NowPlayingBar(it, client) }
    }
}

@Composable
private fun TopBar(state: MediaCenterState) {
    val dimens = HmiTheme.dimens
    Row(
        Modifier.fillMaxWidth().padding(horizontal = dimens.spacingM, vertical = dimens.spacingS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimens.spacingS),
    ) {
        if (state.canGoBack) {
            BarIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = state::back)
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(dimens.spacingS)) {
            state.tabs.forEach { tab ->
                TabPill(tab.title, selected = tab.id == state.selectedTab?.id && state.searchQuery == null) {
                    state.selectTab(tab)
                }
            }
        }
        if (state.searchSupported) {
            BarIcon(Icons.Filled.Search, "Search", onClick = state::startSearch)
        }
    }
}

@Composable
private fun BrowsePage(state: MediaCenterState, playingId: String?, onPlayFolder: (BrowseItem) -> Unit) {
    val dimens = HmiTheme.dimens
    val ux = LocalUxRestrictions.current
    val visible = ux.limit(state.items)
    val truncated = visible.size < state.items.size
    val folder = state.openFolders.lastOrNull()
    val padding = PaddingValues(horizontal = dimens.spacingL, vertical = dimens.spacingS)

    if (state.style == ContentStyle.Grid || state.style == ContentStyle.CategoryGrid) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (state.style == ContentStyle.Grid) 188.dp else 140.dp),
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(dimens.spacingM),
            verticalArrangement = Arrangement.spacedBy(dimens.spacingM),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(visible, key = { it.id }) { GridTile(it, playing = it.id == playingId, onClick = { state.open(it) }) }
            if (truncated) item(span = { GridItemSpan(maxLineSpan) }) { RestrictionNotice(DRIVING_LIMIT) }
        }
    } else {
        LazyColumn(
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(dimens.spacingXs),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (folder != null && folder.playable) {
                item(key = "header") { FolderHeader(folder, onPlay = { onPlayFolder(folder) }) }
            }
            visible.forEachIndexed { index, item ->
                val group = item.group
                if (group != null && group != visible.getOrNull(index - 1)?.group) {
                    item(key = "group-$index") { GroupTitle(group) }
                }
                item(key = item.id) { ListRow(item, playing = item.id == playingId, onClick = { state.open(item) }) }
            }
            if (truncated) item(key = "limit") { RestrictionNotice(DRIVING_LIMIT) }
        }
    }
}

@Composable
private fun SearchPage(state: MediaCenterState, playingId: String?) {
    val dimens = HmiTheme.dimens
    Column(Modifier.fillMaxSize().padding(horizontal = dimens.spacingL)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimens.spacingS),
        ) {
            HmiTextInput(state.searchQuery.orEmpty(), state::updateQuery, "Song, artist or album", Modifier.weight(1f))
            HmiButton("Search", onClick = { state.search() }, icon = Icons.Filled.Search)
            HmiButton(
                "Play",
                onClick = state::playFromSearch,
                style = HmiButtonStyle.Secondary,
                icon = Icons.Filled.PlayArrow,
            )
        }
        val results = state.searchResults
        when {
            results == null -> Unit
            results.isEmpty() ->
                Text("No results", style = HmiTheme.typography.body, modifier = Modifier.padding(dimens.spacingM))
            else -> LazyColumn(
                contentPadding = PaddingValues(vertical = dimens.spacingS),
                verticalArrangement = Arrangement.spacedBy(dimens.spacingXs),
            ) {
                items(results, key = { it.id }) {
                    ListRow(it, playing = it.id == playingId, onClick = { state.open(it) })
                }
            }
        }
    }
}

@Composable
private fun FolderHeader(folder: BrowseItem, onPlay: () -> Unit) {
    val dimens = HmiTheme.dimens
    Row(
        Modifier.fillMaxWidth().padding(bottom = dimens.spacingS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimens.spacingL),
    ) {
        Artwork(folder.artworkUri, Modifier.size(120.dp))
        Column(Modifier.weight(1f)) {
            Text(folder.title, style = HmiTheme.typography.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            folder.subtitle?.let {
                Text(it, style = HmiTheme.typography.caption, color = HmiTheme.colors.onSurfaceMuted, maxLines = 1)
            }
        }
        HmiButton("Play all", onClick = onPlay, icon = Icons.Filled.PlayArrow)
    }
}

@Composable
private fun GroupTitle(title: String) {
    Text(
        title,
        style = HmiTheme.typography.label,
        color = HmiTheme.colors.onSurfaceMuted,
        modifier = Modifier.padding(top = HmiTheme.dimens.spacingM, bottom = HmiTheme.dimens.spacingXs),
    )
}

@Composable
private fun ListRow(item: BrowseItem, playing: Boolean, onClick: () -> Unit) {
    val colors = HmiTheme.colors
    val dimens = HmiTheme.dimens
    val ux = LocalUxRestrictions.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .hmiFocusRing(interaction)
            .heightIn(min = dimens.touchTarget)
            .clip(RoundedCornerShape(dimens.corner))
            .background(if (playing) colors.surfaceRaised else colors.surface)
            .clickable(interaction, ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = dimens.spacingM, vertical = dimens.spacingS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimens.spacingM),
    ) {
        Artwork(item.artworkUri, Modifier.size(56.dp))
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dimens.spacingS),
            ) {
                Text(
                    ux.limit(item.title),
                    style = HmiTheme.typography.body,
                    color = if (playing) colors.primary else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.explicit) ExplicitBadge()
            }
            item.subtitle?.let {
                Text(ux.limit(it), style = HmiTheme.typography.caption, color = colors.onSurfaceMuted, maxLines = 1)
            }
        }
        if (item.browsable) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceMuted,
                modifier = Modifier.size(dimens.iconSize),
            )
        } else if (playing) {
            Text("Playing", style = HmiTheme.typography.caption, color = colors.primary)
        }
    }
}

@Composable
private fun GridTile(item: BrowseItem, playing: Boolean, onClick: () -> Unit) {
    val colors = HmiTheme.colors
    val dimens = HmiTheme.dimens
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .hmiFocusRing(interaction)
            .clip(RoundedCornerShape(dimens.corner))
            .clickable(interaction, ripple(), role = Role.Button, onClick = onClick)
            .padding(dimens.spacingXs),
    ) {
        Artwork(item.artworkUri, Modifier.fillMaxWidth().aspectRatio(1f))
        Spacer(Modifier.size(dimens.spacingS))
        Text(
            item.title,
            style = HmiTheme.typography.label,
            color = if (playing) colors.primary else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        item.subtitle?.let {
            Text(
                it,
                style = HmiTheme.typography.caption,
                color = colors.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExplicitBadge() {
    Box(
        Modifier.clip(RoundedCornerShape(4.dp)).background(HmiTheme.colors.onSurfaceMuted).padding(horizontal = 6.dp),
    ) {
        Text("E", style = HmiTheme.typography.caption, color = HmiTheme.colors.surface)
    }
}

private const val DRIVING_LIMIT = "More items are available when parked"
