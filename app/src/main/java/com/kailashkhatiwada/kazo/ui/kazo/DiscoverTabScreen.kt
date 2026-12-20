package com.kailashkhatiwada.kazo.ui.kazo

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kailashkhatiwada.kazo.ui.extras.KazoWave
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel

private data class GenreTile(val label: String, val query: String, val colors: List<Color>)

private val genreTiles = listOf(
    GenreTile("Hindi", "Hindi songs", KazoPalette.Rose),
    GenreTile("Nepali", "Nepali songs", KazoPalette.CrimsonBlue),
    GenreTile("Punjabi", "Punjabi songs", KazoPalette.Gold),
    GenreTile("Bollywood", "Bollywood hits", KazoPalette.Sunset),
    GenreTile("English Pop", "English pop hits", KazoPalette.MagentaCyan),
    GenreTile("Lo-fi", "Lo-fi beats", KazoPalette.Teal),
    GenreTile("Devotional", "Devotional bhajan songs", KazoPalette.Ember),
    GenreTile("Old Classics", "Old classic songs", KazoPalette.IndigoNight),
    GenreTile("Romantic", "Romantic songs", KazoPalette.VioletMagenta)
)

/**
 * Discover tab (v2.3): mood radio, Daily Mixes, the personalised Made For
 * You feed, charts / new releases (via search), because-you-listened from
 * real history, a genre browse grid (via search) and a stats teaser.
 */
@Composable
fun DiscoverTabScreen(
    viewModel: MusicPlayerViewModel,
    onSearch: (String?) -> Unit,
    onOpenRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val history by viewModel.playbackHistory.collectAsStateWithLifecycle(initialValue = emptyList())
    val playCounts by viewModel.trackPlayCounts.collectAsStateWithLifecycle()
    val totalPlays = playCounts.values.sum()
    val lastPlayed = history.firstOrNull()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "discover_header") {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KazoGradientIconBox(
                        icon = Icons.Default.Explore,
                        colors = KazoPalette.MagentaCyan,
                        boxSize = 46.dp,
                        iconSize = 25.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Discover",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "New songs, moods and mixes — picked for you",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    KazoWave(modifier = Modifier.width(58.dp).height(14.dp), barCount = 15)
                }
                Spacer(Modifier.height(16.dp))
                KazoSearchBar(
                    onClick = { onSearch(null) },
                    hint = "Search or ask AI Finder…"
                )
            }
        }

        item(key = "mood_radio") {
            KazoSectionHeader(
                title = "Mood radio",
                subtitle = "Tap a mood — Kazo finds songs that match"
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                kazoMoods.take(8).chunked(2).forEach { rowMoods ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowMoods.forEach { mood ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(76.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(KazoPalette.brush(mood.colors))
                                    .clickable { onSearch("${mood.query} radio") }
                                    .padding(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Radio,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier
                                        .size(40.dp)
                                        .align(Alignment.TopEnd)
                                )
                                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                                    Text(
                                        text = mood.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${mood.label} radio",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                        }
                        if (rowMoods.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        item(key = "made_for_you") {
            KazoSectionHeader(title = "Made for you")
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KazoHubCard(
                    icon = Icons.Default.Shuffle,
                    title = "Daily Mixes",
                    subtitle = "Fresh mixes built from your listening, every day",
                    colors = KazoPalette.VioletCyan,
                    badge = "DAILY",
                    filled = true,
                    onClick = { onOpenRoute(KazoRoutes.DAILY_MIXES) }
                )
                KazoHubCard(
                    icon = Icons.Default.Explore,
                    title = "For You feed",
                    subtitle = "A personalised stream of songs based on your taste",
                    colors = KazoPalette.VioletMagenta,
                    onClick = { onOpenRoute(KazoRoutes.DISCOVER_FEED) }
                )
                if (lastPlayed != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .clickable { onSearch("${lastPlayed.artist} songs") },
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (lastPlayed.thumbnailUrl.isNotBlank()) {
                                AsyncImage(
                                    model = lastPlayed.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                            } else {
                                KazoGradientIconBox(
                                    icon = Icons.Default.History,
                                    colors = KazoPalette.Rose,
                                    boxSize = 56.dp,
                                    iconSize = 27.dp
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Because you listened to ${lastPlayed.artist}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "More like “${lastPlayed.title}”",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "charts_new") {
            KazoSectionHeader(title = "Charts & new music")
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KazoFeatureTile(
                    icon = Icons.Default.TrendingUp,
                    title = "Top Charts",
                    subtitle = "What everyone is playing",
                    colors = KazoPalette.Ember,
                    onClick = { onSearch("Top charts songs") },
                    modifier = Modifier.weight(1f)
                )
                KazoFeatureTile(
                    icon = Icons.Default.NewReleases,
                    title = "New Releases",
                    subtitle = "Fresh songs, just out",
                    colors = KazoPalette.Ocean,
                    onClick = { onSearch("New release songs") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "genres") {
            KazoSectionHeader(
                title = "Browse by genre",
                subtitle = "Tap a tile to explore"
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                genreTiles.chunked(3).forEach { rowGenres ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowGenres.forEach { genre ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(KazoPalette.brush(genre.colors))
                                    .clickable { onSearch(genre.query) }
                                    .padding(12.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                Text(
                                    text = genre.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(3 - rowGenres.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        item(key = "stats_teaser") {
            KazoHubCard(
                icon = Icons.Default.BarChart,
                title = "Your listening stats",
                subtitle = if (totalPlays > 0) {
                    "$totalPlays plays so far — see your top songs and artists"
                } else {
                    "Play some songs and watch your taste take shape"
                },
                colors = KazoPalette.Teal,
                onClick = { onOpenRoute(KazoRoutes.STATS) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}
