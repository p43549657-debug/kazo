package com.kailashkhatiwada.kazo.ui.kazo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kailashkhatiwada.kazo.ui.extras.KazoWave
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue

private data class HeroPage(
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val cta: String,
    val route: String,
    val icon: ImageVector,
    val colors: List<Color>
)

private val heroPages = listOf(
    HeroPage(
        eyebrow = "CREATE WITH KAZO",
        title = "Artist Mix Maker",
        subtitle = "Pick your favourite artists — Kazo builds the playlist for you.",
        cta = "Make my mix",
        route = KazoRoutes.ARTIST_MIX,
        icon = Icons.Default.AutoAwesome,
        colors = listOf(Color(0xFF8B5CF6), Color(0xFFD946EF), Color(0xFF22D3EE))
    ),
    HeroPage(
        eyebrow = "YOUR STORY IN MUSIC",
        title = "Kazo Wrapped",
        subtitle = "Your top songs, artists and listening story, wrapped up.",
        cta = "See my Wrapped",
        route = KazoRoutes.WRAPPED,
        icon = Icons.Default.EmojiEvents,
        colors = listOf(Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF8B5CF6))
    ),
    HeroPage(
        eyebrow = "MADE FOR YOU",
        title = "Daily Mixes",
        subtitle = "Fresh mixes built from what you actually listen to.",
        cta = "Open Daily Mixes",
        route = KazoRoutes.DAILY_MIXES,
        icon = Icons.Default.Shuffle,
        colors = listOf(Color(0xFF06B6D4), Color(0xFF2563EB), Color(0xFF7C3AED))
    ),
    HeroPage(
        eyebrow = "KNOW YOUR TASTE",
        title = "Listening Stats",
        subtitle = "Plays, top artists and the songs you can't stop replaying.",
        cta = "View stats",
        route = KazoRoutes.STATS,
        icon = Icons.Default.BarChart,
        colors = listOf(Color(0xFF10B981), Color(0xFF06B6D4), Color(0xFF8B5CF6))
    )
)

/**
 * Magazine-style Home header (v2.3): greeting + profile shortcut, prominent
 * search bar, auto-rotating hero carousel for the Kazo extras, a feature
 * grid so every extra is visible without scrolling, a listening flame strip
 * from real play data, and mood orbs. Song rails render below this.
 */
@Composable
fun HomeMagazineHeader(
    userName: String?,
    totalPlays: Int,
    historyCount: Int,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onShuffle: () -> Unit,
    onOpenProfile: () -> Unit,
    onSearch: () -> Unit,
    onOpenRoute: (String) -> Unit,
    onSelectMood: (KazoMood) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Greeting row ------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "KAZO",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    KazoWave(modifier = Modifier.width(52.dp).height(11.dp), barCount = 14)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (userName.isNullOrBlank()) {
                        kazoGreeting()
                    } else {
                        "${kazoGreeting()}, ${userName.trim().substringBefore(" ")}"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "What are we playing today?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onShuffle) {
                Icon(
                    imageVector = Icons.Default.Casino,
                    contentDescription = "Shuffle play",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (isRefreshing) {
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh home feed",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            KazoAvatar(name = userName, onClick = onOpenProfile)
            Spacer(Modifier.width(8.dp))
        }

        Spacer(Modifier.height(16.dp))

        // Search ------------------------------------------------------------
        KazoSearchBar(
            onClick = onSearch,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(18.dp))

        // Hero carousel -----------------------------------------------------
        HeroCarousel(onOpenRoute = onOpenRoute)

        Spacer(Modifier.height(22.dp))

        // Feature grid: every extra, above the song rails ------------------
        KazoSectionHeader(
            title = "Only on Kazo",
            subtitle = "Tools you won't find in other music apps",
            actionLabel = "Create",
            onAction = { onOpenRoute(KazoRoutes.CREATE) }
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KazoFeatureTile(
                    icon = Icons.Default.AutoAwesome,
                    title = "Artist Mix Maker",
                    subtitle = "Artists in, playlist out",
                    colors = KazoPalette.VioletMagenta,
                    onClick = { onOpenRoute(KazoRoutes.ARTIST_MIX) },
                    modifier = Modifier.weight(1f)
                )
                KazoFeatureTile(
                    icon = Icons.Default.EmojiEvents,
                    title = "Kazo Wrapped",
                    subtitle = "Your music story",
                    colors = KazoPalette.Sunset,
                    onClick = { onOpenRoute(KazoRoutes.WRAPPED) },
                    modifier = Modifier.weight(1f)
                )
                KazoFeatureTile(
                    icon = Icons.Default.BarChart,
                    title = "Stats",
                    subtitle = "Top songs & artists",
                    colors = KazoPalette.Teal,
                    onClick = { onOpenRoute(KazoRoutes.STATS) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KazoFeatureTile(
                    icon = Icons.Default.CloudDownload,
                    title = "Smart Downloads",
                    subtitle = "Auto-save favourites",
                    colors = KazoPalette.Ocean,
                    onClick = { onOpenRoute(KazoRoutes.SMART_DOWNLOADS) },
                    modifier = Modifier.weight(1f)
                )
                KazoFeatureTile(
                    icon = Icons.Default.Explore,
                    title = "Discover",
                    subtitle = "Moods, genres, charts",
                    colors = KazoPalette.MagentaCyan,
                    onClick = { onOpenRoute(KazoRoutes.DISCOVER_TAB) },
                    modifier = Modifier.weight(1f)
                )
                KazoFeatureTile(
                    icon = Icons.Default.DirectionsCar,
                    title = "Car Mode",
                    subtitle = "Big buttons, safe taps",
                    colors = KazoPalette.IndigoNight,
                    onClick = { onOpenRoute(KazoRoutes.CAR_MODE) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Listening flame strip (real play data, no invented streak) --------
        ListeningFlameStrip(
            totalPlays = totalPlays,
            historyCount = historyCount,
            onClick = {
                onOpenRoute(
                    if (totalPlays > 0 || historyCount > 0) KazoRoutes.STATS
                    else KazoRoutes.WRAPPED
                )
            }
        )

        Spacer(Modifier.height(22.dp))

        // Mood orbs ---------------------------------------------------------
        KazoSectionHeader(
            title = "How are you feeling?",
            subtitle = "Tap a mood and Kazo loads songs for it"
        )
        Spacer(Modifier.height(12.dp))
        KazoMoodOrbRow(onSelectMood = onSelectMood)
    }
}

@Composable
private fun HeroCarousel(onOpenRoute: (String) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { heroPages.size })

    // Auto-rotate; pauses while the user is swiping.
    LaunchedEffect(pagerState) {
        while (true) {
            delay(4500)
            if (heroPages.size > 1 && !pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % heroPages.size
                runCatching { pagerState.animateScrollToPage(next) }
            }
        }
    }

    Column {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp
        ) { page ->
            val hero = heroPages.getOrNull(page) ?: heroPages.first()
            val pageOffset = (
                (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                ).absoluteValue
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .graphicsLayer {
                        val scale = lerp(0.96f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                        scaleX = scale
                        scaleY = scale
                        alpha = lerp(0.75f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(hero.colors))
                    .clickable { onOpenRoute(hero.route) }
                    .padding(20.dp)
            ) {
                Icon(
                    imageVector = hero.icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.20f),
                    modifier = Modifier
                        .size(128.dp)
                        .align(Alignment.CenterEnd)
                )
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Text(
                        text = hero.eyebrow,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = hero.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = hero.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(0.78f)
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = hero.cta,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = hero.colors.first()
                            )
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = hero.colors.first(),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                KazoWave(
                    modifier = Modifier
                        .width(72.dp)
                        .height(16.dp)
                        .align(Alignment.TopStart),
                    barCount = 18
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            heroPages.indices.forEach { index ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(7.dp)
                        .width(if (selected) 22.dp else 7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                )
            }
        }
    }
}

@Composable
private fun ListeningFlameStrip(
    totalPlays: Int,
    historyCount: Int,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(KazoPalette.brush(KazoPalette.Ember)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Whatshot,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        totalPlays > 0 -> "$totalPlays plays and counting"
                        historyCount > 0 -> "$historyCount songs in your history"
                        else -> "Your listening story starts here"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        totalPlays > 0 || historyCount > 0 ->
                            "Keep the flame going — see your top songs in Stats"
                        else ->
                            "Play a few songs and Kazo Wrapped will build itself"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
