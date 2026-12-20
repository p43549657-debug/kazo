package com.kailashkhatiwada.kazo.ui.kazo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kailashkhatiwada.kazo.ui.library.LibraryScreen
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel

/**
 * Library tab: only the existing [LibraryScreen] (paras asked for the top
 * pinned shortcut cards to be removed — Liked Songs/Downloads rows already
 * live inside LibraryScreen).
 */
@Composable
fun LibraryTabScreen(
    viewModel: MusicPlayerViewModel,
    onNavigateToPlayer: () -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToArtist: (String, String) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSpotifyImport: () -> Unit,
    onNavigateToYouTubeLogin: () -> Unit,
    onNavigateToPlaylistMaker: () -> Unit,
    onOpenRoute: (String) -> Unit,
    onSearch: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        LibraryScreen(
            viewModel = viewModel,
            onNavigateToPlayer = onNavigateToPlayer,
            onNavigateToPlaylist = onNavigateToPlaylist,
            onNavigateToSettings = onNavigateToSettings,
            onNavigateToArtist = onNavigateToArtist,
            onNavigateToSpotifyImport = onNavigateToSpotifyImport,
            onNavigateToYouTubeLogin = onNavigateToYouTubeLogin,
            onNavigateToPlaylistMaker = onNavigateToPlaylistMaker
        )
    }
}
