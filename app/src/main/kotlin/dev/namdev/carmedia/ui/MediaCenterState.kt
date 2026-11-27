package dev.namdev.carmedia.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.namdev.carmedia.core.ContentStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Navigation of the browse screen: tabs, the folders opened inside the current tab, and search. */
class MediaCenterState(private val client: LibraryClient, private val scope: CoroutineScope) {

    var tabs by mutableStateOf<List<BrowseItem>>(emptyList())
        private set
    var searchSupported by mutableStateOf(false)
        private set
    var selectedTab by mutableStateOf<BrowseItem?>(null)
        private set

    /** Folders opened inside [selectedTab], the deepest last. */
    var openFolders by mutableStateOf<List<BrowseItem>>(emptyList())
        private set
    var items by mutableStateOf<List<BrowseItem>>(emptyList())
        private set

    /** Null when not searching. */
    var searchQuery by mutableStateOf<String?>(null)
        private set
    var searchResults by mutableStateOf<List<BrowseItem>?>(null)
        private set

    val currentFolder: BrowseItem? get() = openFolders.lastOrNull() ?: selectedTab
    val canGoBack: Boolean get() = searchQuery != null || openFolders.isNotEmpty()

    /** The layout the current folder asks for, as the media center would pick it. */
    val style: ContentStyle
        get() {
            val folder = currentFolder
            val allPlayable = items.isNotEmpty() && items.none { it.browsable }
            return (if (allPlayable) folder?.playableStyle else folder?.browsableStyle) ?: ContentStyle.List
        }

    fun load() = scope.launch {
        val (loadedTabs, search) = client.tabs()
        tabs = loadedTabs
        searchSupported = search
        loadedTabs.firstOrNull()?.let { selectTab(it) }
    }

    fun selectTab(tab: BrowseItem) {
        selectedTab = tab
        openFolders = emptyList()
        searchQuery = null
        show(tab)
    }

    /** A folder is opened, a song is played. */
    fun open(item: BrowseItem) {
        if (item.browsable) {
            openFolders = openFolders + item
            show(item)
        } else {
            client.play(item.id)
        }
    }

    fun back() {
        when {
            searchQuery != null -> {
                searchQuery = null
                searchResults = null
            }
            openFolders.isNotEmpty() -> {
                openFolders = openFolders.dropLast(1)
                currentFolder?.let(::show)
            }
        }
    }

    fun startSearch() {
        searchQuery = ""
        searchResults = null
    }

    fun updateQuery(query: String) {
        searchQuery = query
    }

    fun search() = scope.launch {
        val query = searchQuery?.takeIf { it.isNotBlank() } ?: return@launch
        searchResults = client.search(query)
    }

    /** Hands the query to the library to choose, as a voice request would. */
    fun playFromSearch() {
        val query = searchQuery?.takeIf { it.isNotBlank() } ?: return
        client.playFromSearch(query)
        searchQuery = null
        searchResults = null
    }

    private fun show(folder: BrowseItem) {
        items = emptyList()
        scope.launch {
            val children = client.children(folder.id)
            if (currentFolder?.id == folder.id) items = children
        }
    }
}
