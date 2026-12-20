package com.kailashkhatiwada.kazo.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.kailashkhatiwada.kazo.ui.extras.KazoSignatureGradient
import com.kailashkhatiwada.kazo.ui.extras.KazoWave
import com.kailashkhatiwada.kazo.ui.kazo.KazoRoutes
import com.kailashkhatiwada.kazo.ui.theme.Emerald500

/**
 * v2.3 tab paradigm: Home / Discover / Create / Library / Profile.
 * Search is a prominent bar on Home + Discover (not a tab), Settings and
 * the Equalizer live in Profile, Downloads lives in Library + Profile.
 */
internal val topLevelDestinations = listOf(
    BottomNavItem("Home", Icons.Default.Home, Icons.Outlined.Home, KazoRoutes.HOME),
    BottomNavItem("Discover", Icons.Default.Explore, Icons.Outlined.Explore, KazoRoutes.DISCOVER_TAB),
    BottomNavItem("Lab", Icons.Default.Science, Icons.Default.Science, KazoRoutes.CREATE),
    BottomNavItem("Library", Icons.Default.LibraryMusic, Icons.Outlined.LibraryMusic, KazoRoutes.LIBRARY),
    BottomNavItem("Profile", Icons.Default.Person, Icons.Outlined.Person, KazoRoutes.PROFILE)
)

internal val bottomBarBaseHeight = 86.dp
internal val miniPlayerGap = 0.dp

internal fun cleanPlaylistId(id: String): String {
    val trimmed = id.trim()
    val listId = Regex("[?&]list=([^&#]+)").find(trimmed)?.groupValues?.getOrNull(1)
    return listId?.let(Uri::decode) ?: trimmed
}

internal fun NavHostController.navigateToPlaylist(id: String) {
    val cleanId = cleanPlaylistId(id)
    if (cleanId.equals("downloads", ignoreCase = true)) {
        navigate(KazoRoutes.DOWNLOADS)
    } else if (cleanId.isNotBlank()) {
        navigate("playlist/${Uri.encode(cleanId)}")
    }
}

/** Open the existing search route, optionally pre-filled with a query. */
internal fun NavHostController.navigateToSearch(query: String? = null) {
    if (query.isNullOrBlank()) {
        navigate(KazoRoutes.SEARCH) { launchSingleTop = true }
    } else {
        navigate("search?query=${Uri.encode(query)}") { launchSingleTop = true }
    }
}

/** Switch tabs the simple, predictable way: pop back to Home, single top. */
internal fun NavHostController.navigateToTab(route: String) {
    if (currentDestination?.route == route) return
    // Defensive: a bad/stale route must never crash tab switching.
    runCatching {
        navigate(route) {
            popUpTo(graph.findStartDestination().id)
            launchSingleTop = true
        }
    }
}

/**
 * Which tab a destination belongs to. Feature screens keep the bottom bar
 * visible with their owning tab highlighted, so the extras feel like part
 * of the app instead of hidden side rooms. Returns null for focused
 * screens (search, artist, playlist, car mode) where the bar hides.
 */
internal fun NavDestination?.parentTabRoute(): String? {
    if (this == null) return null
    topLevelDestinations.firstOrNull { matchesRoute(it.route) }?.let { return it.route }
    return when {
        matchesRoute(KazoRoutes.DISCOVER_FEED) ||
            matchesRoute(KazoRoutes.DAILY_MIXES) -> KazoRoutes.DISCOVER_TAB
        matchesRoute(KazoRoutes.ARTIST_MIX) ||
            matchesRoute(KazoRoutes.PLAYLIST_MAKER) ||
            matchesRoute(KazoRoutes.SMART_DOWNLOADS) ||
            matchesRoute(KazoRoutes.DUPLICATE_CLEANER) ||
            matchesRoute(KazoRoutes.WRAPPED) ||
            matchesRoute(KazoRoutes.SPOTIFY_IMPORT) ||
            matchesRoute(KazoRoutes.KAZO_LAB) -> KazoRoutes.CREATE
        matchesRoute(KazoRoutes.DOWNLOADS) -> KazoRoutes.LIBRARY
        matchesRoute(KazoRoutes.STATS) ||
            matchesRoute(KazoRoutes.SETTINGS) ||
            matchesRoute(KazoRoutes.EQUALIZER) ||
            matchesRoute(KazoRoutes.YOUTUBE_LOGIN) ||
            matchesRoute(KazoRoutes.GEMINI_GUIDE) -> KazoRoutes.PROFILE
        else -> null
    }
}

@Composable
internal fun ConnectivityStatusBanner(
    isOnline: Boolean,
    justReconnected: Boolean,
    currentDestination: NavDestination?,
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !isOnline || justReconnected,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(220)),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        val containerColor = if (isOnline) {
            Emerald500.copy(alpha = 0.95f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f)
        }
        val contentColor = if (isOnline) {
            Color.White
        } else {
            MaterialTheme.colorScheme.onSurface
        }

        Surface(
            color = containerColor,
            contentColor = contentColor,
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 8.dp,
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = if (isOnline) Color.White else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isOnline) {
                        "Back online • Refreshing music feed..."
                    } else {
                        "Offline mode • Playing from downloads & cache"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (!isOnline && currentDestination?.route != KazoRoutes.DOWNLOADS) {
                    Text(
                        text = "Downloads",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { navController.navigate(KazoRoutes.DOWNLOADS) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SimpleBottomNavBar(
    navController: NavHostController,
    currentDestination: NavDestination?,
    haptic: com.kailashkhatiwada.kazo.utils.HapticController = com.kailashkhatiwada.kazo.utils.rememberHapticController(),
    hasMiniPlayerAbove: Boolean = false
) {
    // Kazo's own bottom bar: a floating rounded bar with a signature
    // gradient border and Kazo Wave mark, a gradient pill behind the
    // selected tab, and Create as an emphasised centre tab (a normal tab,
    // not a hidden-extras orb).
    val selectedTab = currentDestination.parentTabRoute()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp)
            .padding(bottom = 10.dp, top = 12.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 16.dp, shape = RoundedCornerShape(30.dp))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            Color(0xFFD946EF).copy(alpha = 0.28f),
                            Color(0xFF22D3EE).copy(alpha = 0.28f)
                        )
                    ),
                    shape = RoundedCornerShape(30.dp)
                ),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.98f),
            shape = RoundedCornerShape(30.dp),
            tonalElevation = 0.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    topLevelDestinations.forEach { item ->
                        if (item.route == KazoRoutes.CREATE) {
                            KazoCreateTab(
                                item = item,
                                isSelected = selectedTab == item.route,
                                navController = navController,
                                haptic = haptic,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            KazoNavTab(
                                item = item,
                                isSelected = selectedTab == item.route,
                                navController = navController,
                                haptic = haptic,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                // Kazo Wave signature strip along the base of the bar.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    KazoWave(
                        modifier = Modifier
                            .size(width = 64.dp, height = 6.dp),
                        barCount = 18
                    )
                }
            }
        }
    }
}

@Composable
private fun KazoNavTab(
    item: BottomNavItem,
    isSelected: Boolean,
    navController: NavHostController,
    haptic: com.kailashkhatiwada.kazo.utils.HapticController,
    modifier: Modifier = Modifier
) {
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) Color.White
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "bottom_nav_content"
    )
    val pillPadding by animateDpAsState(
        targetValue = if (isSelected) 4.dp else 10.dp,
        label = "bottom_nav_pill"
    )
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) {
                haptic.lightTap()
                if (!isSelected || navController.currentDestination?.route != item.route) {
                    navController.navigateToTab(item.route)
                }
            }
            .padding(horizontal = pillPadding, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(19.dp))
                .then(
                    if (isSelected) {
                        Modifier.background(brush = KazoSignatureGradient)
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.title,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Centre Create tab: raised gradient disc + label, still a normal tab. */
@Composable
private fun KazoCreateTab(
    item: BottomNavItem,
    isSelected: Boolean,
    navController: NavHostController,
    haptic: com.kailashkhatiwada.kazo.utils.HapticController,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) {
                haptic.lightTap()
                if (navController.currentDestination?.route != item.route) {
                    navController.navigateToTab(item.route)
                }
            }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .shadow(elevation = 10.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(brush = KazoSignatureGradient)
                .border(
                    width = if (isSelected) 2.dp else 0.dp,
                    color = Color.White.copy(alpha = 0.85f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.selectedIcon,
                contentDescription = item.title,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun NavDestination?.matchesRoute(route: String): Boolean {
    return this?.hierarchy?.any { destination ->
        val destinationRoute = destination.route ?: return@any false
        destinationRoute == route || destinationRoute.substringBefore("?") == route
    } == true
}

internal fun NavDestination?.isTopLevelDestination(): Boolean {
    return topLevelDestinations.any { matchesRoute(it.route) }
}

data class BottomNavItem(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val route: String
)
