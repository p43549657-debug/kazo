package com.kailashkhatiwada.kazo.ui.kazo

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kailashkhatiwada.kazo.ui.extras.KazoWave

/**
 * Create tab (v2.3): the hub for everything Kazo can make for you.
 * Every card opens a real, existing feature screen.
 *
 * Two honest wirings:
 * - AI Song Finder lives inside the Search screen (its sparkle button), so
 *   the card opens Search and says so.
 * - Ringtone Trimmer needs a chosen song first (opening it cold bounces
 *   straight back), so the card explains the path and opens Library.
 */
@Composable
fun CreateTabScreen(
    onSearch: (String?) -> Unit,
    onOpenRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "create_header") {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF8B5CF6),
                                        Color(0xFFD946EF),
                                        Color(0xFF22D3EE)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Create",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Mixes, playlists and tools — made by Kazo, for you",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    KazoWave(modifier = Modifier.width(58.dp).height(14.dp), barCount = 15)
                }
            }
        }

        item(key = "create_hero") {
            KazoHubCard(
                icon = Icons.Default.AutoAwesome,
                title = "Artist Mix Maker",
                subtitle = "Pick 2–5 artists you love and Kazo builds a fresh playlist from their best songs.",
                colors = listOf(Color(0xFF8B5CF6), Color(0xFFD946EF), Color(0xFF22D3EE)),
                badge = "SIGNATURE",
                filled = true,
                onClick = { onOpenRoute(KazoRoutes.ARTIST_MIX) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item(key = "create_screenshot") {
            KazoHubCard(
                icon = Icons.Default.ImageSearch,
                title = "Screenshot to Downloads",
                subtitle = "Upload a photo of a song list — Kazo reads it and downloads every song.",
                colors = KazoPalette.Ocean,
                badge = "NEW",
                onClick = { onOpenRoute(KazoRoutes.SCREENSHOT_DOWNLOADS) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item(key = "create_make") {
            KazoSectionHeader(title = "Make something")
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KazoFeatureTile(
                        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                        title = "Playlist Wizard",
                        subtitle = "Answer a few taps, get a playlist",
                        colors = KazoPalette.VioletCyan,
                        onClick = { onOpenRoute(KazoRoutes.PLAYLIST_MAKER) },
                        modifier = Modifier.weight(1f)
                    )
                    KazoFeatureTile(
                        icon = Icons.Default.SmartToy,
                        title = "AI Song Finder",
                        subtitle = "Opens Search — tap the sparkle to describe a song",
                        colors = KazoPalette.MagentaCyan,
                        onClick = { onSearch(null) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KazoFeatureTile(
                        icon = Icons.Default.EmojiEvents,
                        title = "Wrapped Studio",
                        subtitle = "Your Kazo Wrapped story",
                        colors = KazoPalette.Sunset,
                        onClick = { onOpenRoute(KazoRoutes.WRAPPED) },
                        modifier = Modifier.weight(1f)
                    )
                    KazoFeatureTile(
                        icon = Icons.Default.ContentCut,
                        title = "Ringtone Trimmer",
                        subtitle = "Pick a song in Library, then ⋮ → Make ringtone",
                        colors = KazoPalette.Rose,
                        onClick = { onOpenRoute(KazoRoutes.LIBRARY) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "create_tools") {
            KazoSectionHeader(
                title = "Smart tools",
                subtitle = "Kazo keeps your library tidy and ready offline"
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KazoHubCard(
                    icon = Icons.Default.CloudDownload,
                    title = "Smart Downloads",
                    subtitle = "Automatically download the songs you play most, on Wi-Fi",
                    colors = KazoPalette.Ocean,
                    onClick = { onOpenRoute(KazoRoutes.SMART_DOWNLOADS) }
                )
                KazoHubCard(
                    icon = Icons.Default.LibraryMusic,
                    title = "Duplicate Cleaner",
                    subtitle = "Find and remove repeated songs from your library",
                    colors = KazoPalette.Teal,
                    onClick = { onOpenRoute(KazoRoutes.DUPLICATE_CLEANER) }
                )
                KazoHubCard(
                    icon = Icons.Default.Sync,
                    title = "Spotify Import",
                    subtitle = "Bring your Spotify playlists into Kazo",
                    colors = KazoPalette.Forest,
                    onClick = { onOpenRoute(KazoRoutes.SPOTIFY_IMPORT) }
                )
                KazoHubCard(
                    icon = Icons.Default.Tune,
                    title = "Kazo Lab",
                    subtitle = "Every Kazo extra in one place — stats, discover, car mode and more",
                    colors = KazoPalette.VioletMagenta,
                    badge = "ALL TOOLS",
                    onClick = { onOpenRoute(KazoRoutes.KAZO_LAB) }
                )
            }
        }
    }
}
