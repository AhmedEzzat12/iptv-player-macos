package app.tuner.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tuner.core.models.Category
import app.tuner.core.models.CategoryClassifier
import app.tuner.core.models.CategoryGroup
import app.tuner.core.models.CategoryKind
import app.tuner.core.models.CategoryNameStyle
import app.tuner.core.models.Source
import app.tuner.core.models.VODFormat
import app.tuner.core.models.VODItem
import app.tuner.data.Change
import app.tuner.data.VODSort
import app.tuner.mobile.R
import app.tuner.mobile.app
import app.tuner.player.PlaybackItem
import app.tuner.shared.rememberScreenState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val VOD_FAVORITES = "__favorites"
private const val VOD_PAGE_SIZE = 120

private fun categoryDisplayName(category: Category, style: CategoryNameStyle): String =
    category.alias?.takeIf { it.isNotBlank() } ?: CategoryClassifier.facet(category.name).displayName(style)

/**
 * Movies and TV Shows browse screen (BRW-1…BRW-6): inline header with Sort & Categories organizer, pill search bar,
 * smart grouped category chips, and a responsive dark poster grid paged 120 items at a time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VodBrowseScreen(
    kind: CategoryKind,
    onOpenSettings: () -> Unit,
    onAddPlaylist: (Source.Kind) -> Unit,
    onOpenDetail: (String) -> Unit,
    onPlay: (PlaybackItem) -> Unit,
) {
    val context = LocalContext.current
    val app = context.app
    val palette = AntennaPalette.colors
    val scope = rememberCoroutineScope()
    val sources by rememberSources()
    val syncProgress by app.sync.progress.collectAsState()
    val isMovie = kind == CategoryKind.MOVIE
    val titleRes = if (isMovie) R.string.nav_movies else R.string.nav_shows

    var categories by rememberScreenState("vod.${kind.raw}.categories") { emptyList<Category>() }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var items by remember { mutableStateOf<List<VODItem>?>(app.screens["vod.${kind.raw}.all"]) }
    var favoriteIds by rememberScreenState("vod.favoriteIds") { emptySet<String>() }
    var hasFavorites by remember { mutableStateOf(false) }
    var exhausted by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var organizerOpen by remember { mutableStateOf(false) }
    var groupSheet by remember { mutableStateOf<CategoryGroup?>(null) }
    var menuCategory by remember { mutableStateOf<Category?>(null) }
    var renamingCategory by remember { mutableStateOf<Category?>(null) }
    var menuItem by remember { mutableStateOf<VODItem?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var userRevision by remember { mutableIntStateOf(0) }
    val gridState = rememberLazyGridState()
    val sort = app.prefs.vodSort
    val nameStyle = app.prefs.categoryNameStyle

    LaunchedEffect(Unit) {
        app.database.changes.collect { if (it == Change.LIBRARY) revision++ else if (it == Change.USER) userRevision++ }
    }
    LaunchedEffect(revision) {
        categories = app.library.categories(kind)
        if (selected != null && selected != VOD_FAVORITES && categories.none { it.id == selected }) selected = null
    }
    LaunchedEffect(revision, userRevision) {
        favoriteIds = app.library.vodFavoriteIds()
        hasFavorites = if (isMovie) app.library.favoriteMovies().isNotEmpty() else app.library.favoriteSeries().isNotEmpty()
    }

    suspend fun loadPage(offset: Int, query: String?): List<VODItem> = when {
        selected == VOD_FAVORITES -> {
            if (offset > 0) emptyList()
            else if (isMovie) app.library.favoriteMovies().map { VODItem.MovieItem(it) }
            else app.library.favoriteSeries().map { VODItem.SeriesItem(it) }
        }
        isMovie -> app.library.movies(selected, search = query, sort = sort, limit = VOD_PAGE_SIZE, offset = offset).map { VODItem.MovieItem(it) }
        else -> app.library.series(selected, search = query, sort = sort, limit = VOD_PAGE_SIZE, offset = offset).map { VODItem.SeriesItem(it) }
    }

    var lastQueryKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selected, search, sort, revision, userRevision) {
        val q = search.trim().ifEmpty { null }
        val key = "$selected|$q|${sort.name}"
        if (q != null && lastQueryKey != key) delay(250)
        if (lastQueryKey != null && lastQueryKey != key && q == null) gridState.scrollToItem(0)
        val loaded = loadPage(0, q)
        items = loaded
        exhausted = loaded.size < VOD_PAGE_SIZE
        lastQueryKey = key
        if (selected == null && q == null && sort == VODSort.ADDED) app.screens["vod.${kind.raw}.all"] = loaded
        // Stalker portals load category items lazily on first open.
        val cat = categories.firstOrNull { it.id == selected }
        if (loaded.isEmpty() && cat != null && q == null) {
            scope.launch { runCatching { app.sync.loadStalkerCategory(cat.sourceId, kind, cat.id) } }
        }
    }

    val playlists = sources
    if (playlists == null) {
        Box(Modifier.fillMaxSize().background(palette.canvas))
        return
    }
    if (playlists.isEmpty()) {
        Welcome(Modifier.fillMaxSize().background(palette.canvas), onAddPlaylist)
        return
    }

    val groupedCategories = remember(categories) {
        categories.groupBy { CategoryClassifier.facet(it.name).group }
    }
    val useGroups = categories.size > 10
    val selectedCategory = categories.firstOrNull { it.id == selected }
    val selectedGroup = selectedCategory?.let { CategoryClassifier.facet(it.name).group }
    val countShown = selectedCategory?.itemCount?.takeIf { it > 0 && search.isBlank() } ?: items?.size

    Column(Modifier.fillMaxSize().background(palette.canvas)) {
        TabHeader(
            title = stringResource(titleRes),
            count = countShown,
            onOpenSettings = onOpenSettings,
            extraActions = {
                Box {
                    CinemaCircleButton(
                        icon = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = "Sort",
                        onClick = { sortMenuOpen = true },
                        size = 38.dp,
                        tint = palette.inkPrimary,
                        container = palette.surface2,
                        borderColor = palette.hairline,
                    )
                    DropdownMenu(sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        listOf(VODSort.ADDED to "Recently added", VODSort.NAME to "Name", VODSort.RATING to "Rating").forEach { (option, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                trailingIcon = { if (sort == option) Icon(Icons.Filled.Check, null) },
                                onClick = { app.prefs.vodSortRaw = option.name; sortMenuOpen = false },
                            )
                        }
                    }
                }
                if (categories.isNotEmpty()) {
                    CinemaCircleButton(
                        icon = Icons.Filled.Category,
                        contentDescription = "Categories",
                        onClick = { organizerOpen = true },
                        size = 38.dp,
                        tint = palette.inkPrimary,
                        container = palette.surface2,
                        borderColor = palette.hairline,
                    )
                }
            },
        )

        CinemaSearchBar(
            value = search,
            onValueChange = { search = it },
            placeholder = if (isMovie) "Search movies" else "Search TV shows",
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "__all") {
                CinemaChip("All", selected == null, onClick = { selected = null })
            }
            if (hasFavorites || selected == VOD_FAVORITES) {
                item(key = VOD_FAVORITES) {
                    CinemaChip("Favorites", selected == VOD_FAVORITES, onClick = { selected = VOD_FAVORITES })
                }
            }
            if (useGroups) {
                items(CategoryGroup.displayOrder.filter { !groupedCategories[it].isNullOrEmpty() }, key = { it.raw }) { group ->
                    val activeCat = selectedCategory?.takeIf { selectedGroup == group }
                    CinemaChip(
                        label = if (activeCat != null) categoryDisplayName(activeCat, nameStyle) else group.shortTitle,
                        selected = activeCat != null,
                        trailingIcon = Icons.Filled.ExpandMore,
                        onClick = { groupSheet = group },
                        onLongClick = activeCat?.let { cat -> { menuCategory = cat } },
                    )
                }
            } else {
                items(categories, key = { it.id }) { cat ->
                    CinemaChip(
                        label = categoryDisplayName(cat, nameStyle),
                        selected = selected == cat.id,
                        onClick = { selected = cat.id },
                        onLongClick = { menuCategory = cat },
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    try { playlists.forEach { app.sync.sync(it.id) } } finally { refreshing = false }
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            val rows = items
            when {
                rows == null -> Column(
                    Modifier.fillMaxSize(),
                    Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = palette.accent)
                    Text(if (isMovie) "Loading Movies…" else "Loading TV Shows…", color = palette.inkSecondary)
                }
                rows.isEmpty() -> {
                    val syncing = syncProgress != null && !syncProgress!!.done
                    val syncError = playlists.firstNotNullOfOrNull { it.lastError }
                    when {
                        search.isNotBlank() -> EmptyState("No matches", "Try a different title or clear the search.", action = "Clear search") { search = "" }
                        selected == VOD_FAVORITES -> EmptyState("No favorites yet", "Hold a poster to save it to your favorites.")
                        selected != null -> EmptyState("Nothing in this category", "Hidden items aren't shown.", action = "Show all") { selected = null }
                        syncing -> EmptyState(
                            if (isMovie) "Loading Movies" else "Loading TV Shows",
                            syncProgress?.step ?: "Your playlists are still syncing.",
                        )
                        syncError != null -> EmptyState(
                            if (isMovie) "Couldn't load movies" else "Couldn't load TV shows",
                            syncError,
                            action = "Retry",
                        ) { scope.launch { playlists.forEach { app.sync.sync(it.id) } } }
                        playlists.none { it.lastSyncedAt != null } -> EmptyState(
                            "Not synced yet",
                            "Pull down to refresh your playlists.",
                            action = "Sync now",
                        ) { scope.launch { playlists.forEach { app.sync.sync(it.id) } } }
                        else -> EmptyState(
                            if (isMovie) "No movies" else "No TV shows",
                            "Add a playlist that includes ${if (isMovie) "movies" else "TV shows"}.",
                        )
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 110.dp),
                    state = gridState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = BOTTOM_BAR_CLEARANCE),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(rows, key = { _, it -> it.id }) { index, item ->
                        val badge = item.rating?.let { "★ ${VODFormat.rating(it)}" }
                        PosterCard(
                            title = item.title,
                            subtitle = item.year,
                            imageURLs = listOf(item.posterURL),
                            badge = badge,
                            width = null,
                            onClick = { onOpenDetail(item.mediaId) },
                            onLongClick = { menuItem = item },
                        )
                        if (index == rows.lastIndex && !exhausted) {
                            LaunchedEffect(rows.size, selected, search, sort) {
                                val more = loadPage(rows.size, search.trim().ifEmpty { null })
                                exhausted = more.size < VOD_PAGE_SIZE
                                if (more.isNotEmpty()) items = rows + more
                            }
                        }
                    }
                }
            }
        }
    }

    groupSheet?.let { group ->
        val list = groupedCategories[group].orEmpty()
        ModalBottomSheet(onDismissRequest = { groupSheet = null }, containerColor = palette.surface1, contentColor = palette.inkPrimary) {
            Text(group.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(list, key = { it.id }) { cat ->
                    ListItem(
                        headlineContent = { Text(categoryDisplayName(cat, nameStyle), color = palette.inkPrimary) },
                        supportingContent = if (cat.itemCount > 0) ({ Text("${cat.itemCount} titles", color = palette.inkSecondary) }) else null,
                        trailingContent = { if (selected == cat.id) Icon(Icons.Filled.Check, null, tint = palette.accent) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth().clickable { selected = cat.id; groupSheet = null },
                    )
                }
            }
        }
    }

    if (organizerOpen) {
        CategoriesOrganizerSheet(
            categories = categories,
            selectedId = selected,
            nameStyle = nameStyle,
            onNameStyle = { app.prefs.categoryNameStyleRaw = it.raw },
            onSelect = { selected = it; organizerOpen = false },
            onMenu = { organizerOpen = false; menuCategory = it },
            onDismiss = { organizerOpen = false },
        )
    }

    menuCategory?.let { cat ->
        ActionSheet(
            title = categoryDisplayName(cat, nameStyle),
            actions = listOf(
                SheetAction("Rename…", Icons.Filled.Edit) { renamingCategory = cat },
                SheetAction("Hide category", Icons.Filled.VisibilityOff) {
                    app.scope.launch { app.library.setCategoryHidden(cat.id, true) }
                },
            ),
            onDismiss = { menuCategory = null },
        )
    }
    renamingCategory?.let { cat ->
        RenameDialog(
            title = "Rename category",
            current = cat.displayName,
            original = cat.name,
            onRename = { app.scope.launch { app.library.renameCategory(cat.id, it) } },
            onDismiss = { renamingCategory = null },
        )
    }
    menuItem?.let { item ->
        val isFav = item.mediaId in favoriteIds
        TitleActionSheet(
            title = item.title,
            isSeries = !item.isMovie,
            isFavorite = isFav,
            onPlay = { scope.launch { playVodItem(app, item, onPlay) } },
            onOpenDetail = { onOpenDetail(item.mediaId) },
            onToggleFavorite = { app.scope.launch { app.library.setVodFavorite(item.mediaId, !item.isMovie, !isFav) } },
            onCopyTitle = { context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Title", item.title)) },
            onDismiss = { menuItem = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoriesOrganizerSheet(
    categories: List<Category>,
    selectedId: String?,
    nameStyle: CategoryNameStyle,
    onNameStyle: (CategoryNameStyle) -> Unit,
    onSelect: (String?) -> Unit,
    onMenu: (Category) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = AntennaPalette.colors
    var filter by remember { mutableStateOf("") }
    val filtered = remember(categories, filter, nameStyle) {
        val q = filter.trim().lowercase()
        if (q.isEmpty()) categories
        else categories.filter { categoryDisplayName(it, nameStyle).lowercase().contains(q) || it.name.lowercase().contains(q) }
    }
    val grouped = remember(filtered) { filtered.groupBy { CategoryClassifier.facet(it.name).group } }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surface1, contentColor = palette.inkPrimary) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Categories", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
            CinemaSearchBar(filter, { filter = it }, "Filter categories")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    CategoryNameStyle.AUTOMATIC to "English",
                    CategoryNameStyle.ARABIC to "Arabic",
                    CategoryNameStyle.ORIGINAL to "Original",
                ).forEach { (style, label) ->
                    CinemaChip(label, nameStyle == style, onClick = { onNameStyle(style) })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
        LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
            item(key = "__all") {
                ListItem(
                    headlineContent = { Text("All categories", color = palette.inkPrimary) },
                    trailingContent = { if (selectedId == null) Icon(Icons.Filled.Check, null, tint = palette.accent) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(null) },
                )
            }
            CategoryGroup.displayOrder.forEach { group ->
                val list = grouped[group].orEmpty()
                if (list.isNotEmpty()) {
                    item(key = "hdr_${group.raw}") {
                        Text(
                            group.title.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp),
                        )
                    }
                    items(list, key = { it.id }) { cat ->
                        ListItem(
                            headlineContent = { Text(categoryDisplayName(cat, nameStyle), color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = if (cat.itemCount > 0) ({ Text("${cat.itemCount} titles", color = palette.inkSecondary) }) else null,
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (selectedId == cat.id) Icon(Icons.Filled.Check, null, tint = palette.accent)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Options", style = MaterialTheme.typography.labelMedium, color = palette.inkTertiary,
                                        modifier = Modifier.clickable { onMenu(cat) }.padding(8.dp))
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth().clickable { onSelect(cat.id) },
                        )
                    }
                }
            }
        }
    }
}
