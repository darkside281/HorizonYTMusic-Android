package com.horizon.ytmusic.data

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.UUID
import kotlin.random.Random

data class HorizonSettings(
    val themePreset: ThemePreset = ThemePreset.HORIZON_AURORA,
    val progressBarPreset: ProgressBarPreset = ProgressBarPreset.AURORA,
    val progressBarCustomHex: String = "#38BDF8",
    val artistLogoMode: ArtistLogoMode = ArtistLogoMode.LOGO,
    val backgroundPlayback: Boolean = true,
    val autoDismissStillListening: Boolean = true,
    val mobileAppLayout: Boolean = false,
    val autoCheckUpdates: Boolean = false,
    val eqEnabled: Boolean = false,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandGainsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val connectEnabled: Boolean = true,
    val deviceId: String = "",
    val deviceName: String = Build.MODEL ?: "Android",
    val connectPin: String = "0000",
    val pairedPins: Map<String, String> = emptyMap(),
)

class PrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("horizon_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<HorizonSettings> = _settings.asStateFlow()

    private fun load(): HorizonSettings {
        val bandsRaw = prefs.getString("eq_bands", "0,0,0,0,0") ?: "0,0,0,0,0"
        val bands = bandsRaw.split(",")
            .mapNotNull { it.trim().toFloatOrNull() }
            .let { if (it.size == 5) it else listOf(0f, 0f, 0f, 0f, 0f) }

        var deviceId = prefs.getString("connect_device_id", null)
        if (deviceId.isNullOrBlank()) {
            deviceId = UUID.randomUUID().toString().replace("-", "").take(16)
            prefs.edit().putString("connect_device_id", deviceId).apply()
        }

        var pin = prefs.getString("connect_pin", null)
        if (pin.isNullOrBlank() || pin.length != 4) {
            pin = Random.nextInt(1000, 10000).toString()
            prefs.edit().putString("connect_pin", pin).apply()
        }

        val defaultName = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Horizon Android"
        val deviceName = prefs.getString("connect_device_name", defaultName) ?: defaultName

        val pairedPins = parsePairedPins(prefs.getString("connect_paired_pins", "{}"))

        return HorizonSettings(
            themePreset = ThemePreset.fromId(prefs.getString("theme_preset", ThemePreset.HORIZON_AURORA.id)),
            progressBarPreset = ProgressBarPreset.fromId(prefs.getString("progress_preset", ProgressBarPreset.AURORA.id)),
            progressBarCustomHex = prefs.getString("progress_custom_hex", "#38BDF8") ?: "#38BDF8",
            artistLogoMode = ArtistLogoMode.fromId(prefs.getString("artist_logo_mode", ArtistLogoMode.LOGO.id)),
            backgroundPlayback = prefs.getBoolean("background_playback", true),
            autoDismissStillListening = prefs.getBoolean("auto_dismiss_still_listening", true),
            mobileAppLayout = prefs.getBoolean("mobile_app_layout", false),
            autoCheckUpdates = prefs.getBoolean("auto_check_updates", false),
            eqEnabled = prefs.getBoolean("eq_enabled", false),
            eqPreset = EqPreset.fromId(prefs.getString("eq_preset", EqPreset.FLAT.id)),
            eqBandGainsDb = bands,
            connectEnabled = prefs.getBoolean("connect_enabled", true),
            deviceId = deviceId,
            deviceName = deviceName,
            connectPin = pin,
            pairedPins = pairedPins,
        )
    }

    private fun parsePairedPins(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "")
                if (v.length == 4) map[k] = v
            }
            map
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    fun regeneratePin(): String {
        val nextPin = Random.nextInt(1000, 10000).toString()
        update { it.copy(connectPin = nextPin) }
        return nextPin
    }

    fun update(transform: (HorizonSettings) -> HorizonSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        val pinsJson = JSONObject().apply {
            next.pairedPins.forEach { (k, v) -> put(k, v) }
        }.toString()
        prefs.edit()
            .putString("theme_preset", next.themePreset.id)
            .putString("progress_preset", next.progressBarPreset.id)
            .putString("progress_custom_hex", next.progressBarCustomHex)
            .putString("artist_logo_mode", next.artistLogoMode.id)
            .putBoolean("background_playback", next.backgroundPlayback)
            .putBoolean("auto_dismiss_still_listening", next.autoDismissStillListening)
            .putBoolean("mobile_app_layout", next.mobileAppLayout)
            .putBoolean("auto_check_updates", next.autoCheckUpdates)
            .putBoolean("eq_enabled", next.eqEnabled)
            .putString("eq_preset", next.eqPreset.id)
            .putString("eq_bands", next.eqBandGainsDb.joinToString(","))
            .putBoolean("connect_enabled", next.connectEnabled)
            .putString("connect_device_id", next.deviceId)
            .putString("connect_device_name", next.deviceName)
            .putString("connect_pin", next.connectPin)
            .putString("connect_paired_pins", pinsJson)
            .apply()
    }
}
