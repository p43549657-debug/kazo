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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kailashkhatiwada.kazo.ui.extras.KazoSignatureGradient
import com.kailashkhatiwada.kazo.ui.extras.KazoWave
import java.util.Calendar

/**
 * Kazo's own design language for the v2.3 tab surfaces (Home magazine,
 * Discover, Create, Library pins, Profile): deep-navy surfaces from the
 * theme, violet -> magenta -> cyan signature gradients, the Kazo Wave mark,
 * and big rounded "magazine" cards. Colours come from MaterialTheme where
 * they are structural (so theme/accent settings still apply) and from the
 * signature palette where they are identity.
 */
object KazoRoutes {
    const val HOME = "home"
    const val DISCOVER_TAB = "discover_tab"
    const val CREATE = "create"
    const val LIBRARY = "library"
    const val PROFILE = "profile"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val DOWNLOADS = "downloads"
    const val EQUALIZER = "equalizer"
    const val KAZO_LAB = "kazo_lab"
    const val ARTIST_MIX = "artist_mix"
    const val SCREENSHOT_DOWNLOADS = "screenshot_downloads"
    const val STATS = "listening_stats"
    const val DISCOVER_FEED = "discover"
    const val SMART_DOWNLOADS = "smart_downloads"
    const val DUPLICATE_CLEANER = "duplicate_cleaner"
    const val WRAPPED = "kazo_wrapped"
    const val DAILY_MIXES = "daily_mixes"
    const val CAR_MODE = "car_mode"
    const val PLAYLIST_MAKER = "playlist_maker"
    const val YOUTUBE_LOGIN = "youtube_login"
    const val SPOTIFY_IMPORT = "spotify_import"
    const val GEMINI_GUIDE = "gemini_guide"
}

/** Signature gradient pairs used across tiles, orbs and hero cards. */
object KazoPalette {
    val VioletMagenta = listOf(Color(0xFF8B5CF6), Color(0xFFD946EF))
    val MagentaCyan = listOf(Color(0xFFD946EF), Color(0xFF22D3EE))
    val VioletCyan = listOf(Color(0xFF7C3AED), Color(0xFF06B6D4))
    val Sunset = listOf(Color(0xFFF59E0B), Color(0xFFEF4444))
    val Rose = listOf(Color(0xFFEC4899), Color(0xFF8B5CF6))
    val Ocean = listOf(Color(0xFF0EA5E9), Color(0xFF2563EB))
    val Forest = listOf(Color(0xFF10B981), Color(0xFF065F46))
    val Ember = listOf(Color(0xFFF97316), Color(0xFFDC2626))
    val IndigoNight = listOf(Color(0xFF6366F1), Color(0xFF1E1B4B))
    val Gold = listOf(Color(0xFFFACC15), Color(0xFFF97316))
    val Teal = listOf(Color(0xFF14B8A6), Color(0xFF0F766E))
    val CrimsonBlue = listOf(Color(0xFFDC2626), Color(0xFF2563EB))

    fun brush(colors: List<Color>): Brush = Brush.linearGradient(colors)
}

fun kazoGreeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 0..4 -> "Up late"
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Good night"
}

/** Prominent pill search entry. Search is no longer a tab: this bar sits at
 *  the top of Home and Discover and opens the existing search route. */
@Composable
fun KazoSearchBar(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "Search songs, artists, albums…"
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .clickable { onClick() },
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            Color(0xFFD946EF).copy(alpha = 0.35f),
                            Color(0xFF22D3EE).copy(alpha = 0.35f)
                        )
                    ),
                    shape = RoundedCornerShape(50)
                )
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(KazoSignatureGradient)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "AI Finder",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/** Gradient avatar with the listener's initial; tap opens Profile. */
@Composable
fun KazoAvatar(
    name: String?,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    onClick: (() -> Unit)? = null
) {
    val initial = name?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "K"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(KazoSignatureGradient)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
    }
}

/** Section header with the Kazo Wave mark, magazine style. */
@Composable
fun KazoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            KazoWave(modifier = Modifier.width(46.dp).height(10.dp), barCount = 12)
            Spacer(Modifier.height(3.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onAction() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
fun KazoGradientIconBox(
    icon: ImageVector,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    boxSize: Dp = 44.dp,
    iconSize: Dp = 22.dp
) {
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(RoundedCornerShape(14.dp))
            .background(KazoPalette.brush(colors)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** Compact feature tile for the Home grid / Create grid. */
@Composable
fun KazoFeatureTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            KazoGradientIconBox(icon = icon, colors = colors, boxSize = 40.dp, iconSize = 20.dp)
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Wide hub card (Create / Discover / Profile banners). */
@Composable
fun KazoHubCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    filled: Boolean = false
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .then(
                if (filled) {
                    Modifier.background(KazoPalette.brush(colors))
                } else {
                    Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
                }
            )
            .clickable { onClick() }
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (filled) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(27.dp))
                }
            } else {
                KazoGradientIconBox(icon = icon, colors = colors, boxSize = 52.dp, iconSize = 27.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (filled) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (badge != null) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (filled) Color.White.copy(alpha = 0.25f)
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (filled) Color.White else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (filled) Color.White.copy(alpha = 0.9f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = if (filled) Color.White.copy(alpha = 0.85f)
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** Simple menu row for Profile. */
@Composable
fun KazoMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        KazoGradientIconBox(icon = icon, colors = colors, boxSize = 42.dp, iconSize = 21.dp)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

data class KazoMood(
    val label: String,
    val query: String,
    val icon: ImageVector,
    val colors: List<Color>
)

val kazoMoods = listOf(
    KazoMood("Happy", "Happy hits songs", Icons.Default.WbSunny, KazoPalette.Sunset),
    KazoMood("Romantic", "Romance", Icons.Default.Favorite, KazoPalette.Rose),
    KazoMood("Chill", "Relax", Icons.Default.Headphones, KazoPalette.Teal),
    KazoMood("Party", "Party", Icons.Default.Whatshot, KazoPalette.MagentaCyan),
    KazoMood("Workout", "Workout", Icons.Default.Bolt, KazoPalette.Forest),
    KazoMood("Focus", "Focus", Icons.Default.MusicNote, KazoPalette.Ocean),
    KazoMood("Sleep", "Sleep", Icons.Default.NightsStay, KazoPalette.IndigoNight),
    KazoMood("Sad", "Sad songs", Icons.Default.Headphones, KazoPalette.Ocean),
    KazoMood("Devotional", "Devotional bhajan songs", Icons.Default.WbSunny, KazoPalette.Ember),
    KazoMood("Nepali", "Nepali songs", Icons.Default.MusicNote, KazoPalette.CrimsonBlue),
    KazoMood("Hindi Hits", "Hindi hits songs", Icons.Default.Whatshot, KazoPalette.Gold),
    KazoMood("Old Classics", "Old classic songs", Icons.Default.MusicNote, KazoPalette.Ember)
)

/** Mood orbs: gradient circles that load a mood through the home feed engine. */
@Composable
fun KazoMoodOrbRow(
    onSelectMood: (KazoMood) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(kazoMoods, key = { it.label }) { mood ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(66.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelectMood(mood) }
                    .padding(vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(KazoPalette.brush(mood.colors))
                        .border(
                            width = 1.5.dp,
                            color = Color.White.copy(alpha = 0.18f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = mood.icon,
                        contentDescription = mood.label,
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = mood.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
