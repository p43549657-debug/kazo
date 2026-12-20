package com.kailashkhatiwada.kazo.ui

import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.kailashkhatiwada.kazo.ui.downloads.DownloadsScreen
import com.kailashkhatiwada.kazo.ui.home.HomeScreen
import com.kailashkhatiwada.kazo.ui.kazo.CreateTabScreen
import com.kailashkhatiwada.kazo.ui.kazo.DiscoverTabScreen
import com.kailashkhatiwada.kazo.ui.kazo.KazoRoutes
import com.kailashkhatiwada.kazo.ui.kazo.LibraryTabScreen
import com.kailashkhatiwada.kazo.ui.kazo.ProfileTabScreen
import com.kailashkhatiwada.kazo.ui.ringtone.RingtoneTrimmerScreen
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel

@Composable
internal fun MainNavHost(
    navController: NavHostController,
    viewModel: MusicPlayerViewModel,
    openPlayerSheet: () -> Unit,
    contentBottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val homeLazyListState = androidx.compose.foundation.lazy.rememberLazyListState()

    // Shared navigation helpers for the v2.3 tab surfaces: tab routes switch
    // tabs, every other route is pushed on top of the current tab.
    val openRoute: (String) -> Unit = { route ->
        if (topLevelDestinations.any { it.route == route }) {
            navController.navigateToTab(route)
        } else {
            runCatching {
                navController.navigate(route) { launchSingleTop = true }
            }
        }
    }
    val openSearch: (String?) -> Unit = { query -> navController.navigateToSearch(query) }

    NavHost(
        navController = navController,
        startDestination = "home",
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = contentBottomPadding),
        enterTransition = {
            if (initialState.destination.isTopLevelDestination() && targetState.destination.isTopLevelDestination()) {
                fadeIn(tween(150))
            } else {
                slideInHorizontally(
                    initialOffsetX = { (it * 0.08f).toInt() },
                    animationSpec = tween(250, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(250))
            }
        },
        exitTransition = {
            if (initialState.destination.isTopLevelDestination() && targetState.destination.isTopLevelDestination()) {
                fadeOut(tween(150))
            } else {
                slideOutHorizontally(
                    targetOffsetX = { -(it * 0.08f).toInt() },
                    animationSpec = tween(250, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(250))
            }
        },
        popEnterTransition = {
            if (initialState.destination.isTopLevelDestination() && targetState.destination.isTopLevelDestination()) {
                fadeIn(tween(150))
            } else {
                slideInHorizontally(
                    initialOffsetX = { -(it * 0.08f).toInt() },
                    animationSpec = tween(250, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(250))
            }
        },
        popExitTransition = {
            if (initialState.destination.isTopLevelDestination() && targetState.destination.isTopLevelDestination()) {
                fadeOut(tween(150))
            } else {
                slideOutHorizontally(
                    targetOffsetX = { (it * 0.08f).toInt() },
                    animationSpec = tween(250, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(250))
            }
        }
    ) {
        composable("home") {
            HomeScreen(
                viewModel = viewModel,
                onNavigateToPlayer = openPlayerSheet,
                onNavigateToPlaylist = { id ->
                    navController.navigateToPlaylist(id)
                },
                onNavigateToArtist = { artistId, artistName ->
                    navController.navigate("artist/$artistId?name=${Uri.encode(artistName)}")
                },
                onNavigateToSearch = { openSearch(null) },
                onOpenArtistMix = { navController.navigate("artist_mix") },
                onOpenKazoLab = { navController.navigate("kazo_lab") },
                onOpenRoute = openRoute,
                onSearch = openSearch,
                contentBottomPadding = contentBottomPadding,
                lazyListState = homeLazyListState
            )
        }
        composable(KazoRoutes.DISCOVER_TAB) {
            DiscoverTabScreen(
                viewModel = viewModel,
                onSearch = openSearch,
                onOpenRoute = openRoute
            )
        }
        composable(KazoRoutes.CREATE) {
            CreateTabScreen(
                onSearch = openSearch,
                onOpenRoute = openRoute
            )
        }
        composable(KazoRoutes.PROFILE) {
            ProfileTabScreen(
                viewModel = viewModel,
                onOpenRoute = openRoute
            )
        }
        composable(
            route = "search?query={query}",
            arguments = listOf(
                navArgument("query") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            SearchScreen(
                playerViewModel = viewModel,
                initialQuery = backStackEntry.arguments?.getString("query"),
                onNavigateToPlayer = openPlayerSheet,
                onNavigateToArtist = { artistId, artistName ->
                    navController.navigate("artist/$artistId?name=${Uri.encode(artistName)}")
                },
                onNavigateToPlaylist = { id ->
                    navController.navigateToPlaylist(id)
                },
                onOpenSettings = {
                    navController.navigate("settings?category=AI_GEMINI")
                },
                onOpenGuide = {
                    navController.navigate("gemini_guide")
                }
            )
        }
        composable("library") {
            LibraryTabScreen(
                viewModel = viewModel,
                onNavigateToPlayer = openPlayerSheet,
                onNavigateToPlaylist = { id ->
                    navController.navigateToPlaylist(id)
                },
                onNavigateToArtist = { artistId, artistName ->
                    navController.navigate("artist/$artistId?name=${Uri.encode(artistName)}")
                },
                onNavigateToSettings = { openRoute(KazoRoutes.SETTINGS) },
                onNavigateToSpotifyImport = { navController.navigate("spotify_import") },
                onNavigateToYouTubeLogin = { navController.navigate("youtube_login") },
                onNavigateToPlaylistMaker = { navController.navigate("playlist_maker") },
                onOpenRoute = openRoute,
                onSearch = openSearch
            )
        }
        composable(
            route = "settings?category={category}",
            arguments = listOf(
                navArgument("category") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            SettingsScreen(
                viewModel = viewModel,
                onNavigateToYouTubeLogin = { navController.navigate("youtube_login") },
                onNavigateToGeminiGuide = { navController.navigate("gemini_guide") },
                onNavigateToEqualizer = { navController.navigate("equalizer") },
                initialCategory = backStackEntry.arguments?.getString("category")
            )
        }
        composable("gemini_guide") {
            com.kailashkhatiwada.kazo.ui.ai.GeminiKeyGuideScreen(
                onClose = { navController.popBackStack() }
            )
        }
        composable("youtube_login") {
            YouTubeLoginScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable("equalizer") {
            EnhancedEqualizerScreen(viewModel = viewModel)
        }
        composable("playlist/{playlistId}") { backStackEntry ->
            val playlistId = backStackEntry.arguments?.getString("playlistId") ?: ""
            com.kailashkhatiwada.kazo.ui.playlist.PlaylistDetailScreen(
                playlistId = playlistId,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPlayer = openPlayerSheet,
                onNavigateToPlaylist = { id -> navController.navigateToPlaylist(id) }
            )
        }
        composable("artist/{artistId}?name={artistName}") { backStackEntry ->
            val artistId = backStackEntry.arguments?.getString("artistId") ?: ""
            val artistName = backStackEntry.arguments?.getString("artistName")
            ArtistScreen(
                artistId = artistId,
                artistName = artistName,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable("downloads") {
            DownloadsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onNavigateToPlayer = openPlayerSheet
            )
        }
        composable("ringtone_trimmer") {
            RingtoneTrimmerScreen(
                viewModel = viewModel,
                onClose = { viewModel.resetRingtoneState() }
            )
        }
        composable("spotify_import") {
            com.kailashkhatiwada.kazo.ui.playlist.SpotifyImportScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPlaylist = { id ->
                    val cleanId = cleanPlaylistId(id)
                    navController.navigate("playlist/${Uri.encode(cleanId)}") {
                        popUpTo("library")
                    }
                }
            )
        }
        composable("kazo_lab") {
            com.kailashkhatiwada.kazo.ui.extras.KazoLabScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenArtistMix = { navController.navigate("artist_mix") },
                onOpenStats = { navController.navigate("listening_stats") },
                onOpenDiscover = { navController.navigate("discover") },
                onOpenSmartDownloads = { navController.navigate("smart_downloads") },
                onOpenDuplicates = { navController.navigate("duplicate_cleaner") },
                onNavigateToPlayer = openPlayerSheet,
                onOpenWrapped = { navController.navigate("kazo_wrapped") },
                onOpenDailyMixes = { navController.navigate("daily_mixes") },
                onOpenCarMode = { navController.navigate("car_mode") },
                onOpenEqualizer = { navController.navigate("equalizer") },
                onOpenSettings = { navController.navigate("settings") }
            )
        }
        composable("artist_mix") {
            com.kailashkhatiwada.kazo.ui.extras.ArtistMixMakerScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onNavigateToPlayer = openPlayerSheet,
                onCreated = { id ->
                    navController.navigate("playlist/${Uri.encode(cleanPlaylistId(id))}") {
                        popUpTo("artist_mix") { inclusive = true }
                    }
                }
            )
        }
        composable("screenshot_downloads") {
            com.kailashkhatiwada.kazo.ui.extras.ScreenshotDownloadsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenGeminiGuide = { navController.navigate("gemini_guide") }
            )
        }
        composable("listening_stats") {
            com.kailashkhatiwada.kazo.ui.extras.ListeningStatsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onNavigateToPlayer = openPlayerSheet
            )
        }
        composable("discover") {
            com.kailashkhatiwada.kazo.ui.extras.DiscoverScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onNavigateToPlayer = openPlayerSheet,
                onNavigateToPlaylist = { id -> navController.navigateToPlaylist(id) }
            )
        }
        composable("smart_downloads") {
            com.kailashkhatiwada.kazo.ui.extras.SmartDownloadsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable("duplicate_cleaner") {
            com.kailashkhatiwada.kazo.ui.extras.DuplicateCleanerScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable("kazo_wrapped") {
            com.kailashkhatiwada.kazo.ui.extras.WrappedScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onNavigateToPlayer = openPlayerSheet
            )
        }
        composable("daily_mixes") {
            com.kailashkhatiwada.kazo.ui.extras.DailyMixesScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onNavigateToPlayer = openPlayerSheet
            )
        }
        composable("car_mode") {
            com.kailashkhatiwada.kazo.ui.extras.CarModeScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable("playlist_maker") {
            com.kailashkhatiwada.kazo.ui.playlistmaker.PlaylistMakerScreen(
                onClose = { navController.popBackStack() },
                onCreated = { id ->
                    val cleanId = cleanPlaylistId(id)
                    if (cleanId.isBlank()) {
                        navController.popBackStack()
                    } else {
                        navController.navigate("playlist/${Uri.encode(cleanId)}") {
                            popUpTo("playlist_maker") { inclusive = true }
                        }
                    }
                }
            )
        }
    }
}
