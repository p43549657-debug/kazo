package com.kailashkhatiwada.kazo.ui.kazo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kailashkhatiwada.kazo.BuildConfig
import com.kailashkhatiwada.kazo.ui.extras.KazoWave
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel

/**
 * Profile tab (v2.3): who you are in Kazo, your Wrapped and stats, and the
 * home for Downloads & Cloud, Equalizer, Settings, YouTube sign-in and
 * About (Settings and Downloads are no longer tabs of their own).
 */
@Composable
fun ProfileTabScreen(
    viewModel: MusicPlayerViewModel,
    onOpenRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val kazoName by viewModel.settingsDataStore.kazoUserName
        .collectAsStateWithLifecycle(initialValue = null)
    val kazoEmail by viewModel.settingsDataStore.kazoUserEmail
        .collectAsStateWithLifecycle(initialValue = null)
    val youTubeName by viewModel.youTubeAccountName.collectAsStateWithLifecycle()
    val isYouTubeLoggedIn by viewModel.isYouTubeLoggedIn.collectAsStateWithLifecycle()
    val liked by viewModel.favoriteTracks.collectAsStateWithLifecycle()
    val downloads by viewModel.dbCompletedDownloads.collectAsStateWithLifecycle()
    val playlists by viewModel.userPlaylistsWithTracks
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val playCounts by viewModel.trackPlayCounts.collectAsStateWithLifecycle()
    val totalPlays = playCounts.values.sum()
    val cloudFolderName by viewModel.settingsDataStore.cloudDownloadFolderName
        .collectAsStateWithLifecycle(initialValue = null)

    val displayName = kazoName?.takeIf { it.isNotBlank() }
        ?: youTubeName?.takeIf { it.isNotBlank() }
    val accountLine = when {
        !kazoEmail.isNullOrBlank() -> kazoEmail!!
        isYouTubeLoggedIn -> "Signed in with YouTube"
        else -> "Kazo by Kailash Khatiwada"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "profile_header") {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Your music, your Kazo",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    KazoWave(modifier = Modifier.width(58.dp).height(14.dp), barCount = 15)
                }
                Spacer(Modifier.height(16.dp))

                // User card -------------------------------------------------
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                    Color(0xFFD946EF).copy(alpha = 0.22f),
                                    Color(0xFF22D3EE).copy(alpha = 0.18f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(28.dp)
                        )
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        KazoAvatar(name = displayName, size = 64.dp)
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName ?: "Kazo listener",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = accountLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ProfileChip(
                                    label = if (isYouTubeLoggedIn) "YouTube connected"
                                    else "YouTube not connected",
                                    highlighted = isYouTubeLoggedIn
                                )
                                ProfileChip(
                                    label = if (!kazoEmail.isNullOrBlank()) "Cloud sync on"
                                    else "Cloud sync off",
                                    highlighted = !kazoEmail.isNullOrBlank()
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "profile_wrapped") {
            KazoHubCard(
                icon = Icons.Default.EmojiEvents,
                title = "Kazo Wrapped",
                subtitle = "Your top songs, artists and listening story",
                colors = listOf(Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF8B5CF6)),
                badge = "YOUR STORY",
                filled = true,
                onClick = { onOpenRoute(KazoRoutes.WRAPPED) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item(key = "profile_stats") {
            KazoSectionHeader(
                title = "Your listening",
                actionLabel = "All stats",
                onAction = { onOpenRoute(KazoRoutes.STATS) }
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { onOpenRoute(KazoRoutes.STATS) },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileStat(
                        icon = Icons.Default.PlayArrow,
                        value = totalPlays.toString(),
                        label = "Plays",
                        colors = KazoPalette.VioletMagenta
                    )
                    ProfileStat(
                        icon = Icons.Default.Favorite,
                        value = liked.size.toString(),
                        label = "Liked",
                        colors = KazoPalette.Rose
                    )
                    ProfileStat(
                        icon = Icons.Default.Download,
                        value = downloads.size.toString(),
                        label = "Downloads",
                        colors = KazoPalette.Ocean
                    )
                    ProfileStat(
                        icon = Icons.Default.LibraryMusic,
                        value = playlists.size.toString(),
                        label = "Playlists",
                        colors = KazoPalette.Teal
                    )
                }
            }
        }

        item(key = "profile_menu") {
            KazoSectionHeader(title = "Your Kazo")
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    KazoMenuRow(
                        icon = Icons.Default.CloudDownload,
                        title = "Downloads & Cloud",
                        subtitle = when {
                            !cloudFolderName.isNullOrBlank() ->
                                "Cloud folder: $cloudFolderName · ${downloads.size} offline songs"
                            downloads.isEmpty() ->
                                "Pick a Drive folder — downloads copy there automatically"
                            else ->
                                "${downloads.size} songs saved for offline · add a cloud folder in Settings"
                        },
                        colors = KazoPalette.Ocean,
                        onClick = { onOpenRoute(KazoRoutes.DOWNLOADS) }
                    )
                    KazoMenuRow(
                        icon = Icons.Default.BarChart,
                        title = "Listening Stats",
                        subtitle = "Top songs, artists and play history",
                        colors = KazoPalette.Teal,
                        onClick = { onOpenRoute(KazoRoutes.STATS) }
                    )
                    KazoMenuRow(
                        icon = Icons.Default.GraphicEq,
                        title = "Equalizer",
                        subtitle = "Bass, treble and sound effects",
                        colors = KazoPalette.VioletCyan,
                        onClick = { onOpenRoute(KazoRoutes.EQUALIZER) }
                    )
                    KazoMenuRow(
                        icon = Icons.Default.Tune,
                        title = "Kazo Lab",
                        subtitle = "All Kazo extras in one place",
                        colors = KazoPalette.VioletMagenta,
                        onClick = { onOpenRoute(KazoRoutes.KAZO_LAB) }
                    )
                }
            }
        }

        item(key = "profile_account") {
            KazoSectionHeader(title = "Account & app")
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    KazoMenuRow(
                        icon = Icons.Default.AccountCircle,
                        title = "YouTube sign-in",
                        subtitle = if (isYouTubeLoggedIn) {
                            "Connected — your YouTube library syncs to Kazo"
                        } else {
                            "Connect YouTube Music for your library and likes"
                        },
                        colors = KazoPalette.Ember,
                        onClick = { onOpenRoute(KazoRoutes.YOUTUBE_LOGIN) }
                    )
                    KazoMenuRow(
                        icon = Icons.Default.Settings,
                        title = "Settings",
                        subtitle = "Theme, playback, downloads, AI and more",
                        colors = KazoPalette.IndigoNight,
                        onClick = { onOpenRoute(KazoRoutes.SETTINGS) }
                    )
                    KazoMenuRow(
                        icon = Icons.Default.Info,
                        title = "About Kazo",
                        subtitle = "Kazo v${BuildConfig.VERSION_NAME} · by Kailash Khatiwada · free, no ads",
                        colors = KazoPalette.MagentaCyan,
                        onClick = { onOpenRoute("settings?category=ABOUT") }
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                KazoWave(modifier = Modifier.width(90.dp).height(16.dp), barCount = 20)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Made with love by Kailash Khatiwada",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileChip(label: String, highlighted: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlighted) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    colors: List<Color>
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(KazoPalette.brush(colors)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
