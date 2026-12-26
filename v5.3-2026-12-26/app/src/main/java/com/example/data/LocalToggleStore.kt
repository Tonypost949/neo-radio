package com.example.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Immediate on-device persistence for all 12 independent ON/OFF feature toggles,
 * 31-band EQ configuration, visualizer selection, and radio settings so state
 * persists instantaneously across app restarts in addition to Firestore sync.
 */
class LocalToggleStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadToggles(): FeatureToggles {
        return FeatureToggles(
            visualizerOn = prefs.getBoolean("visualizerOn", true),
            randomCycleOn = prefs.getBoolean("randomCycleOn", true),
            lyricsOn = prefs.getBoolean("lyricsOn", true),
            beatResponseOn = prefs.getBoolean("beatResponseOn", true),
            responseLightsOn = prefs.getBoolean("responseLightsOn", true),
            eqEnabled = prefs.getBoolean("eqEnabled", true),
            autoTuneEqOn = prefs.getBoolean("autoTuneEqOn", false),
            radioModeOn = prefs.getBoolean("radioModeOn", false),
            songIdOn = prefs.getBoolean("songIdOn", true),
            lockScreenDisplayOn = prefs.getBoolean("lockScreenDisplayOn", true),
            shuffleOn = prefs.getBoolean("shuffleOn", false),
            repeatOn = prefs.getBoolean("repeatOn", true)
        )
    }

    fun saveToggles(toggles: FeatureToggles) {
        prefs.edit()
            .putBoolean("visualizerOn", toggles.visualizerOn)
            .putBoolean("randomCycleOn", toggles.randomCycleOn)
            .putBoolean("lyricsOn", toggles.lyricsOn)
            .putBoolean("beatResponseOn", toggles.beatResponseOn)
            .putBoolean("responseLightsOn", toggles.responseLightsOn)
            .putBoolean("eqEnabled", toggles.eqEnabled)
            .putBoolean("autoTuneEqOn", toggles.autoTuneEqOn)
            .putBoolean("radioModeOn", toggles.radioModeOn)
            .putBoolean("songIdOn", toggles.songIdOn)
            .putBoolean("lockScreenDisplayOn", toggles.lockScreenDisplayOn)
            .putBoolean("shuffleOn", toggles.shuffleOn)
            .putBoolean("repeatOn", toggles.repeatOn)
            .apply()
    }

    fun loadEqPreset(): EqPreset {
        val raw = prefs.getString("eqPreset", EqPreset.CLUB.name) ?: EqPreset.CLUB.name
        return runCatching { EqPreset.valueOf(raw) }.getOrDefault(EqPreset.CLUB)
    }

    fun saveEqPreset(preset: EqPreset) {
        prefs.edit().putString("eqPreset", preset.name).apply()
    }

    fun loadEqBands31(defaultPreset: EqPreset): List<Float> {
        val raw = prefs.getString("eqBands31", null) ?: return presetBands31(defaultPreset)
        val parsed = raw.split(",").mapNotNull { it.toFloatOrNull() }
        return if (parsed.size == 31) parsed else presetBands31(defaultPreset)
    }

    fun saveEqBands31(bands: List<Float>) {
        if (bands.size != 31) return
        prefs.edit().putString("eqBands31", bands.joinToString(",")).apply()
    }

    fun loadVisualizerPresetId(): String =
        prefs.getString("visualizerPresetId", "classic:TORNADO_VORTEX") ?: "classic:TORNADO_VORTEX"

    fun saveVisualizerPresetId(id: String) {
        prefs.edit().putString("visualizerPresetId", id).apply()
    }

    fun loadRadioSource(): RadioSource {
        val raw = prefs.getString("radioSource", RadioSource.INTERNET_STREAM.name)
            ?: RadioSource.INTERNET_STREAM.name
        return runCatching { RadioSource.valueOf(raw) }.getOrDefault(RadioSource.INTERNET_STREAM)
    }

    fun saveRadioSource(source: RadioSource) {
        prefs.edit().putString("radioSource", source.name).apply()
    }

    fun loadRadioFreqMhz(): Double =
        prefs.getFloat("radioFreqMhz", 101.1f).toDouble().coerceIn(87.5, 108.0)

    fun saveRadioFreqMhz(freqMhz: Double) {
        prefs.edit().putFloat("radioFreqMhz", freqMhz.toFloat()).apply()
    }

    fun loadRtlTcpHost(): String = prefs.getString("rtlTcpHost", "192.168.1.100") ?: "192.168.1.100"

    fun saveRtlTcpHost(host: String) {
        prefs.edit().putString("rtlTcpHost", host.trim()).apply()
    }

    fun loadRtlTcpPort(): Int = prefs.getInt("rtlTcpPort", 1234).coerceIn(1, 65535)

    fun saveRtlTcpPort(port: Int) {
        prefs.edit().putInt("rtlTcpPort", port.coerceIn(1, 65535)).apply()
    }

    fun loadAudioRoute(): AudioRouteMode {
        val raw = prefs.getString("audioRoute", AudioRouteMode.DEFAULT.name)
            ?: AudioRouteMode.DEFAULT.name
        return runCatching { AudioRouteMode.valueOf(raw) }.getOrDefault(AudioRouteMode.DEFAULT)
    }

    fun saveAudioRoute(route: AudioRouteMode) {
        prefs.edit().putString("audioRoute", route.name).apply()
    }

    fun loadTranslationLanguage(): String =
        prefs.getString("translationLanguage", "Off") ?: "Off"

    fun saveTranslationLanguage(language: String) {
        prefs.edit().putString("translationLanguage", language).apply()
    }

    fun loadGuestModeEnabled(): Boolean =
        prefs.getBoolean("guestModeEnabled", false)

    fun saveGuestModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("guestModeEnabled", enabled).apply()
    }

    fun loadPendingCloudSync(): Boolean =
        prefs.getBoolean("pendingCloudSync", false)

    fun savePendingCloudSync(pending: Boolean) {
        prefs.edit().putBoolean("pendingCloudSync", pending).apply()
    }

    fun loadFavoriteTrackIds(): Set<String>? {
        if (!prefs.contains("favoriteTrackIds")) return null
        return prefs.getStringSet("favoriteTrackIds", emptySet())?.toSet() ?: emptySet()
    }

    fun saveFavoriteTrackIds(ids: Set<String>) {
        prefs.edit().putStringSet("favoriteTrackIds", ids.toSet()).apply()
    }

    fun loadPlaylists(): List<NeoPlaylist>? {
        val raw = prefs.getString("localPlaylistsJson", null) ?: return null
        return try {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { continue }
                    val name = obj.optString("name").ifBlank { "Untitled Playlist" }
                    val idsJson = obj.optJSONArray("trackIds")
                    val trackIds = buildList {
                        if (idsJson != null) {
                            for (k in 0 until idsJson.length()) {
                                val tid = idsJson.optString(k)
                                if (tid.isNotBlank()) add(tid)
                            }
                        }
                    }
                    add(NeoPlaylist(id = id, name = name, trackIds = trackIds))
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("NeoRadioStore", "Failed parsing saved local playlists", e)
            null
        }
    }

    fun savePlaylists(playlists: List<NeoPlaylist>) {
        try {
            val arr = org.json.JSONArray()
            playlists.forEach { pl ->
                val obj = org.json.JSONObject()
                obj.put("id", pl.id)
                obj.put("name", pl.name)
                val tids = org.json.JSONArray()
                pl.trackIds.forEach { tids.put(it) }
                obj.put("trackIds", tids)
                arr.put(obj)
            }
            prefs.edit().putString("localPlaylistsJson", arr.toString()).apply()
        } catch (e: Exception) {
            android.util.Log.w("NeoRadioStore", "Failed saving local playlists", e)
        }
    }

    companion object {
        private const val PREFS_NAME = "neoradio_persisted_state_v2"
    }
}
