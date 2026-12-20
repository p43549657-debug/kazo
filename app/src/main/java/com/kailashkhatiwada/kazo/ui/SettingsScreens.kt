package com.kailashkhatiwada.kazo.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent as AndroidIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kailashkhatiwada.kazo.data.AccentColor
import com.kailashkhatiwada.kazo.data.AudioQuality
import com.kailashkhatiwada.kazo.data.Secrets
import com.kailashkhatiwada.kazo.data.ThemeMode
import com.kailashkhatiwada.kazo.player.EqManager
import com.kailashkhatiwada.kazo.player.FloatingPlayerService
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching { vm.exportBackup(uri) }
                    .onSuccess {
                        vm.showMessage("Backup saved ☁ (playlists, liked, downloads list)")
                    }
                    .onFailure { vm.showMessage("Backup failed: ${it.message}") }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching { vm.importBackup(uri) }
                    .onSuccess { vm.showMessage(it) }
                    .onFailure { vm.showMessage("Restore failed: ${it.message}") }
            }
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val flags = AndroidIntent.FLAG_GRANT_READ_URI_PERMISSION or
                    AndroidIntent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            val name = uri.lastPathSegment?.substringAfterLast(':')
                ?.substringAfterLast('/') ?: "Cloud folder"
            scope.launch {
                vm.settingsStore.setDownloadFolder(uri.toString(), name)
                vm.showMessage("Downloads will save to cloud folder: $name ☁")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 110.dp),
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, top = 24.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Kazo • Developed by Kailash Khatiwada",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            "Free & open source (GPL-3.0) • No ads • No tracking\n" +
                "Music source: YouTube Music & SoundCloud via NewPipe Extractor",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )

        SettingsGroup("Accounts")
        val signedIn = Secrets.get(context, Secrets.YOUTUBE_COOKIE).isNotBlank()
        SettingsRow(
            icon = { Icon(Icons.Filled.AccountCircle, null) },
            title = if (signedIn) "Google account connected" else "Sign in with Google (optional)",
            subtitle = "Helps when YouTube says \"confirm you're not a bot\". " +
                "Cookie stays only on this phone.",
        ) { vm.navigate(Screen.SignIn) }
        if (signedIn) {
            TextButtonRow("Sign out (delete cookie from phone)") {
                Secrets.clear(context, Secrets.YOUTUBE_COOKIE)
                vm.showMessage("Signed out. Cookie deleted from this phone.")
            }
        }

        SettingsGroup("Theme & colors")
        Row(modifier = Modifier.padding(horizontal = 16.dp)) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { scope.launch { vm.settingsStore.setTheme(mode) } },
                    label = {
                        Text(
                            when (mode) {
                                ThemeMode.DARK -> "Dark"
                                ThemeMode.AMOLED -> "AMOLED black"
                                ThemeMode.DYNAMIC -> "Material You"
                            },
                        )
                    },
                )
                Spacer(Modifier.width(8.dp))
            }
        }

        Text(
            "Accent color",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            AccentColor.entries.forEach { accent ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(accent.argb))
                            .then(
                                if (settings.accent == accent) {
                                    Modifier.border(
                                        3.dp, MaterialTheme.colorScheme.onSurface,
                                        CircleShape,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable {
                                scope.launch { vm.settingsStore.setAccent(accent) }
                            },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(accent.label, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(14.dp))
            }
        }

        SettingsGroup("Download settings")
        Text(
            if (settings.downloadFolderName.isNotBlank()) {
                "☁ Cloud download folder: ${settings.downloadFolderName}\n" +
                    "New downloads save there (e.g. Google Drive) and still " +
                    "play offline in Kazo."
            } else {
                "Downloads currently save on this phone. Choose a cloud " +
                    "folder (Google Drive etc.) and downloads will save there."
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Row(modifier = Modifier.padding(16.dp)) {
            Button(onClick = { folderLauncher.launch(null) }) {
                Icon(Icons.Filled.CloudDownload, null)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (settings.downloadFolderName.isBlank()) {
                        "Choose cloud folder"
                    } else {
                        "Change cloud folder"
                    },
                )
            }
            if (settings.downloadFolderName.isNotBlank()) {
                Spacer(Modifier.width(10.dp))
                OutlinedButton(onClick = {
                    scope.launch {
                        vm.settingsStore.setDownloadFolder("", "")
                        vm.showMessage("Downloads will save on this phone")
                    }
                }) { Text("Use phone storage") }
            }
        }
        ToggleRow(
            title = "Smart downloads",
            subtitle = "Auto-download liked songs when on Wi-Fi",
            checked = settings.smartDownloads,
        ) { scope.launch { vm.settingsStore.setSmartDownloads(it) } }

        SettingsGroup("Audio quality")
        Row(modifier = Modifier.padding(horizontal = 16.dp)) {
            AudioQuality.entries.forEach { quality ->
                FilterChip(
                    selected = settings.quality == quality,
                    onClick = { scope.launch { vm.settingsStore.setQuality(quality) } },
                    label = {
                        Text(
                            when (quality) {
                                AudioQuality.DATA_SAVER -> "Data saver"
                                AudioQuality.NORMAL -> "Normal"
                                AudioQuality.HIGH -> "High"
                            },
                        )
                    },
                )
                Spacer(Modifier.width(8.dp))
            }
        }
        Text(
            "Applies to streaming and downloads. High uses more data.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        SettingsGroup("Playback")
        SettingsRow(
            icon = { Icon(Icons.Filled.Equalizer, null) },
            title = "Equalizer & bass boost",
            subtitle = "5-band EQ for your headphones/speaker",
        ) { vm.navigate(Screen.Equalizer) }

        Text(
            "Crossfade: ${settings.crossfadeSec} seconds",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        Slider(
            value = settings.crossfadeSec.toFloat(),
            onValueChange = { v ->
                scope.launch { vm.settingsStore.setCrossfade(v.toInt()) }
            },
            valueRange = 0f..10f,
            steps = 9,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        ToggleRow(
            title = "Floating mini-player",
            subtitle = "Small player over other apps (needs overlay permission)",
            checked = settings.floatingPlayer,
        ) { enabled ->
            scope.launch { vm.settingsStore.setFloating(enabled) }
            if (enabled) {
                if (Settings.canDrawOverlays(context)) {
                    context.startService(Intent(context, FloatingPlayerService::class.java))
                } else {
                    vm.showMessage("Allow \"draw over other apps\" for Kazo, then turn this on again")
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    }
                }
            } else {
                context.stopService(Intent(context, FloatingPlayerService::class.java))
            }
        }

        SettingsGroup("Privacy & security")
        ToggleRow(
            title = "Biometric app lock",
            subtitle = "Fingerprint / face / PIN when opening Kazo",
            checked = settings.biometricLock,
        ) { scope.launch { vm.settingsStore.setBiometric(it) } }
        Text(
            "No ads. No tracking. No analytics. Keys and cookies never leave this phone " +
                "except to the service they belong to.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        SettingsGroup("Cloud backup (Google Drive etc.)")
        Text(
            "Save your playlists, liked songs and downloads list to a file. " +
                "In the picker you can choose Google Drive or any cloud app — " +
                "that is your cloud storage. Restore it on any phone.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Row(modifier = Modifier.padding(16.dp)) {
            Button(onClick = { exportLauncher.launch("kazo-backup.json") }) {
                Icon(Icons.Filled.CloudUpload, null)
                Spacer(Modifier.width(6.dp))
                Text("Back up")
            }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }) {
                Icon(Icons.Filled.CloudDownload, null)
                Spacer(Modifier.width(6.dp))
                Text("Restore")
            }
        }

        SettingsGroup("AI song finder (your own key)")
        SecretField(
            label = "Gemini API key",
            secretKey = Secrets.GEMINI_KEY,
            hint = "Free from Google AI Studio. Stored only on this phone.",
        )
        SecretField(
            label = "Gemini model (optional)",
            secretKey = Secrets.GEMINI_MODEL,
            hint = "Leave empty for gemini-2.0-flash",
            password = false,
        )

        SettingsGroup("Last.fm scrobbling (your own keys)")
        ToggleRow(
            title = "Scrobble to Last.fm",
            subtitle = "Send played songs to your Last.fm profile",
            checked = settings.lastFmEnabled,
        ) { scope.launch { vm.settingsStore.setLastFm(it) } }
        SecretField("Last.fm API key", Secrets.LASTFM_KEY, "From last.fm/api/account/create")
        SecretField("Last.fm shared secret", Secrets.LASTFM_SECRET, "")
        SecretField("Last.fm session key", Secrets.LASTFM_SESSION, "Your authorized session key")

        SettingsGroup("About")
        SettingsRow(
            icon = { Icon(Icons.Filled.Info, null) },
            title = "Credits & licenses",
            subtitle = "NewPipe Extractor and more",
        ) { vm.navigate(Screen.Credits) }
        Text(
            "Kazo 1.1.0 • Developed by Kailash Khatiwada • Free & open source (GPL-3.0)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun SettingsGroup(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TextButtonRow(label: String, onClick: () -> Unit) {
    androidx.compose.material3.TextButton(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) { Text(label) }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SecretField(
    label: String,
    secretKey: String,
    hint: String,
    password: Boolean = true,
) {
    val context = LocalContext.current
    var value by remember { mutableStateOf(Secrets.get(context, secretKey)) }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                value = it
                Secrets.put(context, secretKey, it.trim())
            },
            label = { Text(label) },
            singleLine = true,
            visualTransformation = if (password) {
                PasswordVisualTransformation()
            } else {
                androidx.compose.ui.text.input.VisualTransformation.None
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (hint.isNotBlank()) {
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun EqualizerScreen(vm: AppViewModel) {
    val eq by EqManager.state.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 100.dp),
    ) {
        SectionTitle("Equalizer 🎚")
        if (!eq.available) {
            EmptyState(
                "Equalizer is not available yet. Play a song first, then come back. " +
                    "Some phones also block EQ for other apps.",
            )
            return@Column
        }
        ToggleRow(
            title = "Equalizer on",
            subtitle = "Applies to Kazo playback",
            checked = eq.enabled,
        ) { EqManager.setEnabled(it) }

        eq.bandLevels.forEachIndexed { index, level ->
            val freq = eq.bandFreqsHz.getOrNull(index) ?: 0
            val freqLabel = if (freq >= 1000) "${freq / 1000} kHz" else "$freq Hz"
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text(
                    "$freqLabel  •  ${level / 100} dB",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = level.toFloat(),
                    onValueChange = { EqManager.setBandLevel(index, it.toInt()) },
                    valueRange = eq.minLevel.toFloat()..eq.maxLevel.toFloat(),
                    enabled = eq.enabled,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                "Bass boost  •  ${eq.bassBoost / 10}%",
                style = MaterialTheme.typography.bodyMedium,
            )
            Slider(
                value = eq.bassBoost.toFloat(),
                onValueChange = { EqManager.setBassBoost(it.toInt()) },
                valueRange = 0f..1000f,
                enabled = eq.enabled,
            )
        }
        Row(modifier = Modifier.padding(16.dp)) {
            OutlinedButton(onClick = {
                eq.bandLevels.indices.forEach { EqManager.setBandLevel(it, 0) }
                EqManager.setBassBoost(0)
                vm.showMessage("Equalizer reset to flat")
            }) { Text("Reset (flat)") }
        }
    }
}

@Composable
fun CreditsScreen(vm: AppViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 100.dp),
    ) {
        SectionTitle("Credits ❤")
        CreditBlock(
            "NewPipe & NewPipe Extractor",
            "Kazo's YouTube Music and SoundCloud search/playback is powered by " +
                "NewPipe Extractor, the open-source extraction library from the " +
                "NewPipe project (TeamNewPipe). Licensed under GPL-3.0, same as Kazo. " +
                "Thank you, NewPipe team! github.com/TeamNewPipe/NewPipeExtractor",
        )
        CreditBlock(
            "Kazo",
            "Free, open-source (GPL-3.0), ad-free, no tracking. " +
                "A personal learning project. Not affiliated with YouTube, Google, " +
                "Spotify or SoundCloud.",
        )
        CreditBlock(
            "Libraries used",
            "Kotlin, Jetpack Compose + Material 3, Media3 ExoPlayer, Room, " +
                "DataStore, Coil, OkHttp, Coroutines (Apache-2.0). " +
                "Lyrics from LRCLIB (free API).",
        )
        CreditBlock(
            "Your data",
            "Liked songs, playlists, history, downloads and stats live only on " +
                "this phone unless you export a backup yourself. API keys and the " +
                "Google sign-in cookie are stored only on this phone and are " +
                "excluded from backups.",
        )
    }
}

@Composable
private fun CreditBlock(title: String, body: String) {
    Spacer(Modifier.height(14.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(4.dp))
    Text(body, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun AiFinderScreen(vm: AppViewModel) {
    var prompt by remember { mutableStateOf("") }
    val results by vm.aiResults.collectAsState()
    val state by vm.aiState.collectAsState()
    val busy by vm.busy.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle("AI song finder ✨")
        Text(
            "Describe a mood, a moment, or a song you half-remember. " +
                "Uses YOUR Gemini API key (add it in Settings).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("e.g. sad Hindi songs for a rainy night drive") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            minLines = 2,
        )
        val context = androidx.compose.ui.platform.LocalContext.current
        val photoLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.GetContent(),
        ) { uri ->
            if (uri != null) {
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val bytes = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
                if (bytes != null && bytes.size < 8 * 1024 * 1024) {
                    vm.aiFindImage(bytes, mime)
                } else {
                    vm.showMessage("Could not read that photo (or it is too large)")
                }
            }
        }
        Row(modifier = Modifier.padding(horizontal = 16.dp)) {
            Button(
                onClick = { vm.aiFind(prompt) },
                enabled = prompt.isNotBlank() && !busy,
            ) {
                Icon(Icons.Filled.Favorite, null)
                Spacer(Modifier.width(6.dp))
                Text(if (busy) "Finding…" else "Find songs")
            }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(
                onClick = { photoLauncher.launch("image/*") },
                enabled = !busy,
            ) {
                Text("📷 From photo")
            }
        }
        if (state != null) {
            Text(
                state!!,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
        androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(results) { index, song ->
                SongRow(song, vm, onClick = {
                    com.kailashkhatiwada.kazo.player.PlayerController
                        .playSongs(results, index)
                })
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
    }
}

@Composable
fun ImportScreen(vm: AppViewModel) {
    var url by remember { mutableStateOf("") }
    val state by vm.importState.collectAsState()
    val busy by vm.busy.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        SectionTitle("Import playlist 📥")
        Text(
            "Paste a public playlist link from YouTube Music, YouTube, " +
                "SoundCloud, or Spotify. Spotify songs are matched on YouTube Music.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Playlist link") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
        )
        Button(
            onClick = { vm.importFromLink(url.trim()) },
            enabled = url.isNotBlank() && !busy,
        ) {
            Text(if (busy) "Importing…" else "Import")
        }
        if (state != null) {
            Spacer(Modifier.height(16.dp))
            Text(state!!, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
