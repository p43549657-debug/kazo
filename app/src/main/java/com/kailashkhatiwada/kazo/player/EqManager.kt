package com.kailashkhatiwada.kazo.player

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class EqState(
    val enabled: Boolean = false,
    val bandLevels: List<Int> = emptyList(), // millibels per band
    val bandFreqsHz: List<Int> = emptyList(),
    val minLevel: Int = -1500,
    val maxLevel: Int = 1500,
    val bassBoost: Int = 0, // 0..1000
    val available: Boolean = false,
)

/** 5-band (device permitting) equalizer + bass boost attached to the
 *  player's audio session. Settings persist on-device only. */
object EqManager {
    private var equalizer: Equalizer? = null
    private var bassBoostFx: BassBoost? = null
    private var appContext: Context? = null

    private val _state = MutableStateFlow(EqState())
    val state: StateFlow<EqState> = _state

    fun attach(context: Context, audioSessionId: Int) {
        appContext = context.applicationContext
        release()
        try {
            val eq = Equalizer(0, audioSessionId)
            val bb = BassBoost(0, audioSessionId)
            equalizer = eq
            bassBoostFx = bb
            val prefs = prefs(context)
            val bands = eq.numberOfBands.toInt()
            val levels = (0 until bands).map { i ->
                val saved = prefs.getInt("band_$i", 0)
                runCatching { eq.setBandLevel(i.toShort(), saved.toShort()) }
                saved
            }
            val freqs = (0 until bands).map { i -> eq.getCenterFreq(i.toShort()) / 1000 }
            val enabled = prefs.getBoolean("eq_enabled", false)
            val bass = prefs.getInt("bass_boost", 0)
            eq.enabled = enabled
            bb.enabled = enabled && bass > 0
            runCatching { bb.setStrength(bass.toShort()) }
            _state.value = EqState(
                enabled = enabled,
                bandLevels = levels,
                bandFreqsHz = freqs,
                minLevel = eq.bandLevelRange[0].toInt(),
                maxLevel = eq.bandLevelRange[1].toInt(),
                bassBoost = bass,
                available = true,
            )
        } catch (e: Exception) {
            _state.value = EqState(available = false)
        }
    }

    fun setEnabled(enabled: Boolean) {
        val eq = equalizer ?: return
        eq.enabled = enabled
        bassBoostFx?.enabled = enabled && _state.value.bassBoost > 0
        appContext?.let { prefs(it).edit().putBoolean("eq_enabled", enabled).apply() }
        _state.value = _state.value.copy(enabled = enabled)
    }

    fun setBandLevel(band: Int, levelMb: Int) {
        val eq = equalizer ?: return
        runCatching { eq.setBandLevel(band.toShort(), levelMb.toShort()) }
        appContext?.let { prefs(it).edit().putInt("band_$band", levelMb).apply() }
        val levels = _state.value.bandLevels.toMutableList()
        if (band in levels.indices) levels[band] = levelMb
        _state.value = _state.value.copy(bandLevels = levels)
    }

    fun setBassBoost(strength: Int) {
        val bb = bassBoostFx ?: return
        runCatching { bb.setStrength(strength.toShort()) }
        bb.enabled = _state.value.enabled && strength > 0
        appContext?.let { prefs(it).edit().putInt("bass_boost", strength).apply() }
        _state.value = _state.value.copy(bassBoost = strength)
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoostFx?.release() }
        equalizer = null
        bassBoostFx = null
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("kazo_eq", Context.MODE_PRIVATE)
}
