package com.kailashkhatiwada.kazo.ui.kazo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kailashkhatiwada.kazo.ui.library.LibraryScreen
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel

/**
 * Library tab (v2.3): pinned smart shortcuts above the existing
 * [LibraryScreen] (which is left completely untouched). The status-bar
 * inset is consumed here so LibraryScreen's own statusBarsPadding does
 * not double-apply.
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
    val liked by viewModel.favoriteTracks.collectAsStateWithLifecycle()
    val downloads by viewModel.dbCompletedDownloads.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .consumeWindowInsets(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PinnedShortcut(
                icon = Icons.Default.Favorite,
                title = "Liked",
                subtitle = if (liked.isEmpty()) "Tap to find songs" else "${liked.size} songs · play",
                colors = KazoPalette.Rose,
                onClick = {
                    if (liked.isNotEmpty()) {
                        viewModel.playPlaylist(liked, 0)
                        onNavigateToPlayer()
                    } else {
                        onSearch(null)
                    }
                },
                modifier = Modifier.weight(1f)
            )
            PinnedShortcut(
                icon = Icons.Default.Download,
                title = "Downloads",
                subtitle = if (downloads.isEmpty()) "Offline & cloud" else "${downloads.size} offline",
                colors = KazoPalette.Ocean,
                onClick = { onOpenRoute(KazoRoutes.DOWNLOADS) },
                modifier = Modifier.weight(1f)
            )
            PinnedShortcut(
                icon = Icons.Default.BarChart,
                title = "Top Played",
                subtitle = "Your stats",
                colors = KazoPalette.Teal,
                onClick = { onOpenRoute(KazoRoutes.STATS) },
                modifier = Modifier.weight(1f)
            )
            PinnedShortcut(
                icon = Icons.Default.AutoAwesome,
                title = "Artist Mix",
                subtitle = "Make a mix",
                colors = KazoPalette.VioletMagenta,
                onClick = { onOpenRoute(KazoRoutes.ARTIST_MIX) },
                modifier = Modifier.weight(1f)
            )
        }
        Box(modifier = Modifier.weight(1f)) {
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
}

@Composable
private fun PinnedShortcut(
    icon: ImageVector,
    title: String,
    subtitle: String,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(KazoPalette.brush(colors)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
