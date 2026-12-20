package com.kailashkhatiwada.kazo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.kailashkhatiwada.kazo.player.PlayerController
import com.kailashkhatiwada.kazo.player.PlayerService
import com.kailashkhatiwada.kazo.ui.AiFinderScreen
import com.kailashkhatiwada.kazo.ui.AppViewModel
import com.kailashkhatiwada.kazo.ui.CollectionDetailScreen
import com.kailashkhatiwada.kazo.ui.CreditsScreen
import com.kailashkhatiwada.kazo.ui.DownloadsScreen
import com.kailashkhatiwada.kazo.ui.EqualizerScreen
import com.kailashkhatiwada.kazo.ui.HistoryScreen
import com.kailashkhatiwada.kazo.ui.HomeScreen
import com.kailashkhatiwada.kazo.ui.ImportScreen
import com.kailashkhatiwada.kazo.ui.KazoTheme
import com.kailashkhatiwada.kazo.ui.LibraryScreen
import com.kailashkhatiwada.kazo.ui.LikedScreen
import com.kailashkhatiwada.kazo.ui.LocalFilesScreen
import com.kailashkhatiwada.kazo.ui.LyricsScreen
import com.kailashkhatiwada.kazo.ui.MiniPlayer
import com.kailashkhatiwada.kazo.ui.NowPlayingScreen
import com.kailashkhatiwada.kazo.ui.PlaylistDetailScreen
import com.kailashkhatiwada.kazo.ui.PlaylistsScreen
import com.kailashkhatiwada.kazo.ui.QueueScreen
import com.kailashkhatiwada.kazo.ui.Screen
import com.kailashkhatiwada.kazo.ui.SearchScreen
import com.kailashkhatiwada.kazo.ui.SettingsScreen
import com.kailashkhatiwada.kazo.ui.SignInScreen
import com.kailashkhatiwada.kazo.ui.StatsScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : FragmentActivity() {
    private val vm: AppViewModel by viewModels()
    private var unlocked by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PlayerController.init(this)
        requestNotificationPermission()
        handleAppLink(intent)

        val biometricEnabled = runBlocking {
            runCatching { vm.settingsStore.settings.first().biometricLock }
                .getOrDefault(false)
        }
        if (biometricEnabled) {
            showBiometricPrompt()
        } else {
            unlocked = true
        }

        setContent {
            val settings by vm.settings.collectAsState()
            KazoTheme(themeMode = settings.themeMode, accent = settings.accent) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    if (unlocked) {
                        KazoRoot(vm)
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Text(
                                "🔒 Kazo is locked",
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.padding(24.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAppLink(intent)
    }

    /** kazo://search?q=... , kazo://song?url=... and YouTube links. */
    private fun handleAppLink(intent: Intent?) {
        val data = intent?.data ?: return
        when {
            data.scheme == "kazo" && data.host == "search" -> {
                val q = data.getQueryParameter("q").orEmpty()
                if (q.isNotBlank()) vm.searchFromLink(q)
            }
            data.scheme == "kazo" && data.host == "song" -> {
                val url = data.getQueryParameter("url").orEmpty()
                if (url.isNotBlank()) vm.playFromLink(url)
            }
            data.host?.contains("youtube") == true || data.host == "youtu.be" -> {
                vm.playFromLink(data.toString())
            }
        }
    }

    private fun showBiometricPrompt() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val canAuth = BiometricManager.from(this).canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            unlocked = true
            return
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult,
                ) {
                    unlocked = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    Toast.makeText(this@MainActivity, errString, Toast.LENGTH_LONG).show()
                    finish()
                }
            },
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Kazo")
                .setSubtitle("Use fingerprint, face or PIN")
                .setAllowedAuthenticators(authenticators)
                .build(),
        )
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001,
            )
        }
    }
}

@Composable
private fun KazoRoot(vm: AppViewModel) {
    val screen by vm.screen.collectAsState()
    val message by vm.message.collectAsState()
    val playerError by PlayerService.lastError.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMessage()
        }
    }
    // Playback errors stay visible with recovery actions (Retry /
    // SoundCloud / Sign in) instead of a disappearing snackbar.

    BackHandler(enabled = screen !is Screen.Home) {
        if (!vm.goBack()) vm.goTab(Screen.Home)
    }

    val showMiniPlayer = screen !is Screen.NowPlaying && screen !is Screen.SignIn
    val selectedTab = when (screen) {
        Screen.Home -> 0
        Screen.Search -> 1
        Screen.Library, Screen.Liked, Screen.History, Screen.Downloads,
        Screen.LocalFiles, Screen.Playlists, is Screen.PlaylistDetail,
        Screen.Stats, Screen.AiFinder, Screen.Import -> 2
        Screen.Equalizer -> 3
        Screen.Settings, Screen.Credits, Screen.SignIn -> 4
        else -> -1
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column {
                val errorText = playerError
                if (errorText != null) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                errorText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row {
                                Button(onClick = { vm.retryPlayback() }) { Text("Retry") }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(onClick = { vm.playSoundCloudVersion() }) {
                                    Text("SoundCloud")
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(onClick = {
                                    PlayerService.clearError()
                                    vm.navigate(Screen.SignIn)
                                }) { Text("Sign in") }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(onClick = { PlayerService.clearError() }) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
                if (showMiniPlayer) MiniPlayer(vm)
                // 5-tab bottom bar:
                // Home / Search / Library / Audio / Settings
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { vm.goTab(Screen.Home) },
                        icon = {
                            Icon(
                                if (selectedTab == 0) Icons.Filled.Home
                                else Icons.Outlined.Home,
                                contentDescription = "Home",
                            )
                        },
                        label = { Text("Home") },
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { vm.goTab(Screen.Search) },
                        icon = {
                            Icon(
                                if (selectedTab == 1) Icons.Filled.Search
                                else Icons.Outlined.Search,
                                contentDescription = "Search",
                            )
                        },
                        label = { Text("Search") },
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { vm.goTab(Screen.Library) },
                        icon = {
                            Icon(
                                if (selectedTab == 2) Icons.Filled.LibraryMusic
                                else Icons.Outlined.LibraryMusic,
                                contentDescription = "Library",
                            )
                        },
                        label = { Text("Library") },
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { vm.goTab(Screen.Equalizer) },
                        icon = {
                            Icon(
                                if (selectedTab == 3) Icons.Filled.GraphicEq
                                else Icons.Outlined.GraphicEq,
                                contentDescription = "Audio",
                            )
                        },
                        label = { Text("Audio") },
                    )
                    NavigationBarItem(
                        selected = selectedTab == 4,
                        onClick = { vm.goTab(Screen.Settings) },
                        icon = {
                            Icon(
                                if (selectedTab == 4) Icons.Filled.Settings
                                else Icons.Outlined.Settings,
                                contentDescription = "Settings",
                            )
                        },
                        label = { Text("Settings") },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (val s = screen) {
                Screen.Home -> HomeScreen(vm)
                Screen.Search -> SearchScreen(vm)
                Screen.Library -> LibraryScreen(vm)
                Screen.NowPlaying -> NowPlayingScreen(vm)
                Screen.Queue -> QueueScreen(vm)
                Screen.Settings -> SettingsScreen(vm)
                Screen.Credits -> CreditsScreen(vm)
                Screen.Lyrics -> LyricsScreen(vm)
                Screen.Equalizer -> EqualizerScreen(vm)
                Screen.Stats -> StatsScreen(vm)
                Screen.AiFinder -> AiFinderScreen(vm)
                Screen.Import -> ImportScreen(vm)
                Screen.SignIn -> SignInScreen(vm)
                Screen.Liked -> LikedScreen(vm)
                Screen.History -> HistoryScreen(vm)
                Screen.Downloads -> DownloadsScreen(vm)
                Screen.LocalFiles -> LocalFilesScreen(vm)
                Screen.Playlists -> PlaylistsScreen(vm)
                is Screen.PlaylistDetail -> PlaylistDetailScreen(vm, s.id, s.name)
                is Screen.CollectionDetail -> CollectionDetailScreen(vm, s.item)
            }
        }
    }
}
