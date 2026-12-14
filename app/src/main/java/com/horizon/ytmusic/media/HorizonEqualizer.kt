package com.horizon.ytmusic.media

import android.media.audiofx.Equalizer
import kotlin.math.roundToInt

/**
 * Native Android Equalizer attached to the global output mix (audioSessionId = 0)
 * so it shapes WebView audio output cleanly with zero Web Audio API latency.
 */
class HorizonEqualizer {

    private var equalizer: Equalizer? = null
    private var minLevelMb: Short = -1500
    private var maxLevelMb: Short = 1500
    private var bandCount: Int = 5

    val isAvailable: Boolean
        get() = equalizer != null

    fun initIfNeeded(): Boolean {
        if (equalizer != null) return true
        return try {
            val eq = Equalizer(0, 0)
            val range = eq.bandLevelRange
            if (range != null && range.size >= 2) {
                minLevelMb = range[0]
                maxLevelMb = range[1]
            }
            bandCount = eq.numberOfBands.toInt().coerceAtLeast(1)
            equalizer = eq
            true
        } catch (_: Throwable) {
            equalizer = null
            false
        }
    }

    fun apply(enabled: Boolean, gainsDb: List<Float>) {
        if (!initIfNeeded()) return
        val eq = equalizer ?: return
        try {
            eq.enabled = enabled
            if (!enabled) return
            val bands = eq.numberOfBands.toInt()
            for (i in 0 until bands) {
                val gainDb = gainsDb.getOrElse(i) { gainsDb.lastOrNull() ?: 0f }
                val levelMb = (gainDb * 100f).roundToInt()
                    .coerceIn(minLevelMb.toInt(), maxLevelMb.toInt())
                    .toShort()
                eq.setBandLevel(i.toShort(), levelMb)
            }
        } catch (_: Throwable) {
            // Some OEMs restrict session 0 EQ when no audio stream is active yet
        }
    }

    fun getBandLabels(): List<String> {
        val defaultLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
        val eq = equalizer ?: return defaultLabels
        return try {
            val bands = eq.numberOfBands.toInt()
            if (bands <= 0) return defaultLabels
            (0 until bands).map { idx ->
                val hz = eq.getCenterFreq(idx.toShort()) / 1000
                if (hz >= 1000) String.format("%.1fkHz", hz / 1000f) else "${hz}Hz"
            }
        } catch (_: Throwable) {
            defaultLabels
        }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Throwable) {
        } finally {
            equalizer = null
        }
    }
}
