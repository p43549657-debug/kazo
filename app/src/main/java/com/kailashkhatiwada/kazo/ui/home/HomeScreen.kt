package com.kailashkhatiwada.kazo.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.ui.kazo.HomeMagazineHeader
import com.kailashkhatiwada.kazo.ui.kazo.KazoRoutes
import com.kailashkhatiwada.kazo.viewmodel.HomeSectionType
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel

/**
 * Home tab (v2.3): magazine-style surface. The header (greeting, search
 * bar, hero carousel, feature grid, listening flame, mood orbs) always
 * renders — even while the feed loads or fails — so Kazo's extras are
 * visible immediately. The existing feed sections (quick picks, keep
 * listening, rails) render below with their data wiring unchanged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MusicPlayerViewModel,
    onNavigateToPlayer: () -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToArtist: (String, String) -> Unit,
    onNavigateToSearch: () -> Unit = {},
    onOpenArtistMix: () -> Unit = {},
    onOpenKazoLab: () -> Unit = {},
    onOpenRoute: (String) -> Unit = {},
    onSearch: (String?) -> Unit = { onNavigateToSearch() },
    contentBottomPadding: androidx.compose.ui.unit.Dp = 0.dp,
    lazyListState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
) {
    val homeFeedState by viewModel.homeFeedState.collectAsState()
    val homePage by viewModel.homePage.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val selectedInnerTubeChip by viewModel.selectedInnerTubeChip.collectAsState()
    val kazoName by viewModel.settingsDataStore.kazoUserName
        .collectAsStateWithLifecycle(initialValue = null)
    val youTubeName by viewModel.youTubeAccountName.collectAsStateWithLifecycle()
    val playCounts by viewModel.trackPlayCounts.collectAsStateWithLifecycle()
    val history by viewModel.playbackHistory.collectAsStateWithLifecycle(initialValue = emptyList())
    val effectiveBottomPadding = remember(contentBottomPadding) {
        if (contentBottomPadding > 0.dp) contentBottomPadding + 16.dp else 110.dp
    }

    // Home batch-selection state
    var isHomeSelectionMode by remember { mutableStateOf(false) }
    var selectedHomeTracks by remember { mutableStateOf(setOf<MusicItem>()) }
    var bulkAddToPlaylist by remember { mutableStateOf<List<MusicItem>?>(null) }

    val onHomeToggleSelection: (MusicItem) -> Unit = { item ->
        selectedHomeTracks = if (selectedHomeTracks.contains(item)) {
            selectedHomeTracks - item
        } else {
            selectedHomeTracks + item
        }
    }
    val onHomeEnterSelection: (MusicItem) -> Unit = { item ->
        isHomeSelectionMode = true
        selectedHomeTracks = selectedHomeTracks + item
    }
    val exitHomeSelection: () -> Unit = {
        isHomeSelectionMode = false
        selectedHomeTracks = emptySet()
    }

    LaunchedEffect(selectedHomeTracks) {
        if (selectedHomeTracks.isEmpty() && isHomeSelectionMode) {
            isHomeSelectionMode = false
        }
    }

    LaunchedEffect(isHomeSelectionMode) {
        viewModel.setSelectionModeActive(isHomeSelectionMode)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.setSelectionModeActive(false) }
    }

    val allCategoryChips = remember(homePage?.chips) {
        val dynamicChips = homePage?.chips.orEmpty()
        val defaultTitles = listOf("Podcasts", "Party", "Relax", "Workout", "Focus", "Romance", "Sleep")
        val merged = mutableListOf<com.zionhuang.innertube.pages.HomePage.Chip>()
        dynamicChips.forEach { chip ->
            if (!chip.title.equals("All", ignoreCase = true)) {
                merged.add(chip)
            }
        }
        defaultTitles.forEach { title ->
            if (merged.none { it.title.equals(title, ignoreCase = true) }) {
                merged.add(
                    com.zionhuang.innertube.pages.HomePage.Chip(
                        title = title,
                        endpoint = null,
                        deselectEndPoint = null
                    )
                )
            }
        }
        merged
    }

    val hasFeedSections = homeFeedState.sections.any { it.type != HomeSectionType.STATUS }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = effectiveBottomPadding),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                item(key = "magazine_header") {
                    HomeMagazineHeader(
                        userName = kazoName?.takeIf { it.isNotBlank() }
                            ?: youTubeName?.takeIf { it.isNotBlank() },
                        totalPlays = playCounts.values.sum(),
                        historyCount = history.size,
                        isRefreshing = homeFeedState.isRefreshing || homeFeedState.isLoading,
                        onRefresh = { viewModel.refreshHomeSection("home_status") },
                        onShuffle = {
                            if (viewModel.shuffleHomeFeed()) {
                                onNavigateToPlayer()
                            }
                        },
                        onOpenProfile = { onOpenRoute(KazoRoutes.PROFILE) },
                        onSearch = { onSearch(null) },
                        onOpenRoute = onOpenRoute,
                        onSelectMood = { mood ->
                            viewModel.selectFilterChip(
                                com.zionhuang.innertube.pages.HomePage.Chip(
                                    title = mood.query,
                                    endpoint = null,
                                    deselectEndPoint = null
                                )
                            )
                        }
                    )
                }

                item(key = "category_chips") {
                    ColumnHeaderForFeed(
                        activeCategoryTitle = selectedInnerTubeChip?.title
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HomeCategoryFilterBar(
                        chips = allCategoryChips,
                        selectedChip = selectedInnerTubeChip,
                        onSelectChip = { viewModel.selectFilterChip(it) }
                    )
                }

                when {
                    homeFeedState.isLoading ||
                        (!hasFeedSections && selectedInnerTubeChip != null && homeFeedState.isRefreshing) -> {
                        item(key = "loading_quick_picks") {
                            com.kailashkhatiwada.kazo.ui.components.ShimmerSectionHeader()
                            Spacer(modifier = Modifier.height(10.dp))
                            com.kailashkhatiwada.kazo.ui.components.ShimmerQuickPicksPanel()
                        }
                        item(key = "loading_rail") {
                            com.kailashkhatiwada.kazo.ui.components.ShimmerSectionHeader()
                            Spacer(modifier = Modifier.height(10.dp))
                            com.kailashkhatiwada.kazo.ui.components.ShimmerFeedRail()
                        }
                    }

                    homeFeedState.errorMessage != null && !hasFeedSections -> {
                        item(key = "feed_error") {
                            HomeFeedErrorView(
                                errorMessage = homeFeedState.errorMessage,
                                onRetry = {
                                    if (selectedInnerTubeChip != null) {
                                        viewModel.selectFilterChip(selectedInnerTubeChip)
                                    } else {
                                        viewModel.loadHomeContent()
                                    }
                                }
                            )
                        }
                    }

                    !hasFeedSections -> {
                        item(key = "feed_empty") {
                            HomeFeedEmptyView(
                                onNavigateToSearch = { onSearch(null) }
                            )
                        }
                    }

                    else -> {
                        homeFeedState.sections.forEachIndexed { sectionIndex, section ->
                            when (section.type) {
                                // The magazine header + chips above replace
                                // the old STATUS block.
                                HomeSectionType.STATUS -> Unit

                                HomeSectionType.KEEP_LISTENING -> item(key = "${section.id}_$sectionIndex") {
                                    HomeSectionHeader(section = section, onAction = { viewModel.refreshHomeSection(section.id) })
                                    KeepListeningPanel(
                                        items = section.musicItems(),
                                        viewModel = viewModel,
                                        onNavigateToPlayer = onNavigateToPlayer,
                                        sectionId = section.id,
                                        sourceType = section.sourceType,
                                        isSelectionMode = isHomeSelectionMode,
                                        selectedTracks = selectedHomeTracks,
                                        onToggleSelection = onHomeToggleSelection,
                                        onEnterSelection = onHomeEnterSelection
                                    )
                                }

                                HomeSectionType.QUICK_PICKS -> item(key = "${section.id}_$sectionIndex") {
                                    HomeSectionHeader(section = section, onAction = { viewModel.refreshHomeSection(section.id) })
                                    QuickPicksPanel(
                                        items = section.musicItems(),
                                        viewModel = viewModel,
                                        onNavigateToPlayer = onNavigateToPlayer,
                                        sectionId = section.id,
                                        sourceType = section.sourceType,
                                        isSelectionMode = isHomeSelectionMode,
                                        selectedTracks = selectedHomeTracks,
                                        onToggleSelection = onHomeToggleSelection,
                                        onEnterSelection = onHomeEnterSelection
                                    )
                                }

                                HomeSectionType.FORGOTTEN_FAVORITES -> item(key = "${section.id}_$sectionIndex") {
                                    HomeSectionHeader(section = section)
                                    HomeMusicRail(
                                        section = section,
                                        viewModel = viewModel,
                                        onNavigateToPlayer = onNavigateToPlayer,
                                        isSelectionMode = isHomeSelectionMode,
                                        selectedTracks = selectedHomeTracks,
                                        onToggleSelection = onHomeToggleSelection,
                                        onEnterSelection = onHomeEnterSelection
                                    )
                                }

                                HomeSectionType.MOODS -> item(key = "${section.id}_$sectionIndex") {
                                    HomeSectionHeader(section = section)
                                    MoodRail(section = section, viewModel = viewModel)
                                }

                                HomeSectionType.MOOD_PLAYLISTS -> item(key = "${section.id}_$sectionIndex") {
                                    HomeSectionHeader(section = section)
                                    MoodPlaylistRail(
                                        section = section,
                                        onNavigateToPlaylist = onNavigateToPlaylist
                                    )
                                }

                                HomeSectionType.RECOMMENDATION,
                                HomeSectionType.NEW_RELEASES,
                                HomeSectionType.YOUTUBE_RAIL -> item(key = "${section.id}_$sectionIndex") {
                                    HomeSectionHeader(section = section)
                                    HomeFeedRail(
                                        section = section,
                                        viewModel = viewModel,
                                        onNavigateToPlayer = onNavigateToPlayer,
                                        onNavigateToPlaylist = onNavigateToPlaylist,
                                        onNavigateToArtist = onNavigateToArtist,
                                        isSelectionMode = isHomeSelectionMode,
                                        selectedTracks = selectedHomeTracks,
                                        onToggleSelection = onHomeToggleSelection,
                                        onEnterSelection = onHomeEnterSelection
                                    )
                                }
                            }
                        }

                        if (homePage?.continuation != null && !isLoadingMore) {
                            item(key = "pagination_${homePage?.continuation}") {
                                LaunchedEffect(homePage?.continuation) {
                                    viewModel.loadMoreSections()
                                }
                            }
                        }

                        if (isLoadingMore) {
                            item(key = "loading_more") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val selectionBottomPadding = if (contentBottomPadding > 0.dp) contentBottomPadding + 8.dp else 16.dp
            AnimatedVisibility(
                visible = isHomeSelectionMode,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = selectionBottomPadding)
                    .padding(horizontal = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${selectedHomeTracks.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            if (selectedHomeTracks.isNotEmpty()) {
                                viewModel.playPlaylist(selectedHomeTracks.toList(), 0)
                                exitHomeSelection()
                                onNavigateToPlayer()
                            }
                        }) {
                            Icon(Icons.Filled.PlayArrow, "Play Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = {
                            if (selectedHomeTracks.isNotEmpty()) {
                                viewModel.addToQueue(selectedHomeTracks.toList())
                                exitHomeSelection()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, "Add to Queue", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = {
                            if (selectedHomeTracks.isNotEmpty()) {
                                bulkAddToPlaylist = selectedHomeTracks.toList()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "Add to Playlist", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = {
                            selectedHomeTracks.forEach { viewModel.downloadTrack(it) }
                            exitHomeSelection()
                        }) {
                            Icon(Icons.Default.Download, "Download", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = exitHomeSelection) {
                            Icon(Icons.Default.Close, "Cancel", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // Add To Playlist Dialog
    var showAddToPlaylistItem by remember { mutableStateOf<MusicItem?>(null) }

    if (showAddToPlaylistItem != null) {
        com.kailashkhatiwada.kazo.ui.components.AddToPlaylistDialog(
            viewModel = viewModel,
            tracksToAdd = listOf(showAddToPlaylistItem!!),
            onDismiss = { showAddToPlaylistItem = null },
            onPlaylistSelected = { playlist ->
                viewModel.addToPlaylist(playlist.id, showAddToPlaylistItem!!)
                showAddToPlaylistItem = null
            }
        )
    }

    if (bulkAddToPlaylist != null) {
        com.kailashkhatiwada.kazo.ui.components.AddToPlaylistDialog(
            viewModel = viewModel,
            tracksToAdd = bulkAddToPlaylist!!,
            onDismiss = { bulkAddToPlaylist = null },
            onPlaylistSelected = { playlist ->
                viewModel.addToPlaylist(bulkAddToPlaylist!!, playlist)
                bulkAddToPlaylist = null
                exitHomeSelection()
            }
        )
    }
}

/** Small label above the feed category chips. */
@Composable
private fun ColumnHeaderForFeed(activeCategoryTitle: String?) {
    Text(
        text = activeCategoryTitle?.let { "Showing: $it" } ?: "Your feed",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}
