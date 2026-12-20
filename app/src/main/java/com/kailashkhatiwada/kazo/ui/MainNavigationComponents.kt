package com.kailashkhatiwada.kazo.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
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
import com.kailashkhatiwada.kazo.ui.theme.Emerald500

internal val topLevelDestinations = listOf(
    BottomNavItem("Home", Icons.Default.Home, Icons.Outlined.Home, "home"),
    BottomNavItem("Search", Icons.Default.Search, Icons.Outlined.Search, "search"),
    BottomNavItem("Library", Icons.Default.LibraryMusic, Icons.Outlined.LibraryMusic, "library"),
    BottomNavItem("Downloads", Icons.Default.Download, Icons.Outlined.Download, "downloads"),
    BottomNavItem("Settings", Icons.Default.Settings, Icons.Outlined.Settings, "settings")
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
        navigate("downloads")
    } else if (cleanId.isNotBlank()) {
        navigate("playlist/${Uri.encode(cleanId)}")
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
                if (!isOnline && currentDestination?.route != "downloads") {
                    Text(
                        text = "Downloads",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { navController.navigate("downloads") }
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
    // Kazo signature navigation: a floating rounded bar with a raised
    // gradient "Kazo Lab" orb in the centre. Selected tab gets a soft
    // gradient pill. This is Kazo's own design language.
    val labSelected = currentDestination.matchesRoute("kazo_lab") ||
        currentDestination.matchesRoute("artist_mix") ||
        currentDestination.matchesRoute("listening_stats") ||
        currentDestination.matchesRoute("discover") ||
        currentDestination.matchesRoute("smart_downloads") ||
        currentDestination.matchesRoute("duplicate_cleaner")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp)
            .padding(bottom = 10.dp, top = 14.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 0.dp,
            shadowElevation = 14.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                topLevelDestinations.take(2).forEach { item ->
                    KazoNavTab(item, currentDestination, navController, haptic, Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.width(58.dp))
                topLevelDestinations.drop(2).forEach { item ->
                    KazoNavTab(item, currentDestination, navController, haptic, Modifier.weight(1f))
                }
            }
        }
        // Centre Lab orb, raised above the bar.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        brush = com.kailashkhatiwada.kazo.ui.extras.KazoSignatureGradient
                    )
                    .clickable {
                        haptic.lightTap()
                        if (!labSelected) {
                            navController.navigate("kazo_lab") { launchSingleTop = true }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Kazo Lab",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "Lab",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (labSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun KazoNavTab(
    item: BottomNavItem,
    currentDestination: NavDestination?,
    navController: NavHostController,
    haptic: com.kailashkhatiwada.kazo.utils.HapticController,
    modifier: Modifier = Modifier
) {
    val isSelected = currentDestination.matchesRoute(item.route)
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "bottom_nav_content"
    )
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .then(
                if (isSelected) {
                    Modifier.background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                Color(0xFFD946EF).copy(alpha = 0.14f)
                            )
                        )
                    )
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) {
                haptic.lightTap()
                if (!isSelected) {
                    navController.navigate(item.route) {
                        popUpTo(navController.graph.findStartDestination().id)
                        launchSingleTop = true
                    }
                }
            }
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
            contentDescription = item.title,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
