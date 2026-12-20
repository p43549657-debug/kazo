package com.kailashkhatiwada.kazo.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "kazo_settings")

enum class ThemeMode { DARK, AMOLED, DYNAMIC }
enum class AudioQuality { DATA_SAVER, NORMAL, HIGH }
enum class AccentColor(val label: String, val argb: Long) {
    EMERALD("Emerald", 0xFF10B981), VIOLET("Violet", 0xFFB79CFF), PINK("Pink", 0xFFFF7EB6),
    ORANGE("Orange", 0xFFFFB26B), GREEN("Green", 0xFF7BE0A3),
    BLUE("Blue", 0xFF7DD3FC), RED("Red", 0xFFFF8A80),
    GOLD("Gold", 0xFFFFD166),
}

data class KazoSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val quality: AudioQuality = AudioQuality.NORMAL,
    val crossfadeSec: Int = 0,
    val smartDownloads: Boolean = false,
    val biometricLock: Boolean = false,
    val floatingPlayer: Boolean = false,
    val lastFmEnabled: Boolean = false,
    val sleepTimerMin: Int = 0,
    val accent: AccentColor = AccentColor.EMERALD,
    /** SAF tree URI of the user's cloud download folder (e.g. Drive). */
    val downloadFolderUri: String = "",
    val downloadFolderName: String = "",
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val QUALITY = stringPreferencesKey("audio_quality")
        val CROSSFADE = intPreferencesKey("crossfade_sec")
        val SMART_DL = booleanPreferencesKey("smart_downloads")
        val BIOMETRIC = booleanPreferencesKey("biometric_lock")
        val FLOATING = booleanPreferencesKey("floating_player")
        val LASTFM = booleanPreferencesKey("lastfm_enabled")
        val ACCENT = stringPreferencesKey("accent_color")
        val DL_FOLDER = stringPreferencesKey("download_folder_uri")
        val DL_FOLDER_NAME = stringPreferencesKey("download_folder_name")
    }

    val settings: Flow<KazoSettings> = context.dataStore.data.map { p ->
        KazoSettings(
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.THEME] ?: "DARK") }.getOrDefault(ThemeMode.DARK),
            quality = runCatching { AudioQuality.valueOf(p[Keys.QUALITY] ?: "NORMAL") }.getOrDefault(AudioQuality.NORMAL),
            crossfadeSec = p[Keys.CROSSFADE] ?: 0,
            smartDownloads = p[Keys.SMART_DL] ?: false,
            biometricLock = p[Keys.BIOMETRIC] ?: false,
            floatingPlayer = p[Keys.FLOATING] ?: false,
            lastFmEnabled = p[Keys.LASTFM] ?: false,
            accent = runCatching { AccentColor.valueOf(p[Keys.ACCENT] ?: "EMERALD") }
                .getOrDefault(AccentColor.VIOLET),
            downloadFolderUri = p[Keys.DL_FOLDER] ?: "",
            downloadFolderName = p[Keys.DL_FOLDER_NAME] ?: "",
        )
    }

    suspend fun setTheme(v: ThemeMode) = context.dataStore.edit { it[Keys.THEME] = v.name }
    suspend fun setQuality(v: AudioQuality) = context.dataStore.edit { it[Keys.QUALITY] = v.name }
    suspend fun setCrossfade(v: Int) = context.dataStore.edit { it[Keys.CROSSFADE] = v }
    suspend fun setSmartDownloads(v: Boolean) = context.dataStore.edit { it[Keys.SMART_DL] = v }
    suspend fun setBiometric(v: Boolean) = context.dataStore.edit { it[Keys.BIOMETRIC] = v }
    suspend fun setFloating(v: Boolean) = context.dataStore.edit { it[Keys.FLOATING] = v }
    suspend fun setLastFm(v: Boolean) = context.dataStore.edit { it[Keys.LASTFM] = v }
    suspend fun setAccent(v: AccentColor) = context.dataStore.edit { it[Keys.ACCENT] = v.name }
    suspend fun setDownloadFolder(uri: String, name: String) =
        context.dataStore.edit { it[Keys.DL_FOLDER] = uri; it[Keys.DL_FOLDER_NAME] = name }
}

/** Secrets the user types in (API keys, sign-in cookie). Stored ONLY on the
 *  phone in a private preferences file that is excluded from backup.
 *  Never committed to the repo, never sent anywhere except the service the
 *  key belongs to. */
object Secrets {
    private const val FILE = "kazo_secrets"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(ctx: Context, key: String): String = prefs(ctx).getString(key, "") ?: ""
    fun put(ctx: Context, key: String, value: String) {
        prefs(ctx).edit().putString(key, value).apply()
    }
    fun clear(ctx: Context, key: String) { prefs(ctx).edit().remove(key).apply() }

    const val YOUTUBE_COOKIE = "youtube_cookie"
    const val VISITOR_DATA = "visitor_data"
    const val PO_TOKEN = "po_token"
    const val GEMINI_KEY = "gemini_key"
    const val GEMINI_MODEL = "gemini_model"
    const val LASTFM_KEY = "lastfm_key"
    const val LASTFM_SECRET = "lastfm_secret"
    const val LASTFM_SESSION = "lastfm_session"
}
