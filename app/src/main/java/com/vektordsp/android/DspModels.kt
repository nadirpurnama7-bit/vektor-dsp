package com.vektordsp.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

val EQ_FREQUENCIES = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
val EQ_CUTOFF_FREQS = floatArrayOf(45f, 90f, 180f, 355f, 710f, 1400f, 2800f, 5600f, 11200f, 20000f)
val EQ_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

data class DspSettings(
    val bands: List<Float> = List(10) { 0f },
    val preamp: Float = 0f,
    val bassBoost: Float = 0f,
    val virtualizer: Int = 0,
    val limiterEnabled: Boolean = true,
    val limiterThreshold: Float = -1.0f,
    val bypassed: Boolean = false
)

data class DspPreset(
    val id: String,
    val name: String,
    val category: String,
    val isCustom: Boolean,
    val settings: DspSettings
)

val BUILTIN_PRESETS = listOf(
    DspPreset(
        id = "flat",
        name = "Flat Referensi",
        category = "Referensi",
        isCustom = false,
        settings = DspSettings()
    ),
    DspPreset(
        id = "harman-iem",
        name = "Harman Target IEM",
        category = "IEM & Headphone",
        isCustom = false,
        settings = DspSettings(
            bands = listOf(3.5f, 2.5f, 0.5f, -1.0f, -0.5f, 0.5f, 2.5f, 3.0f, 1.5f, 1.0f),
            preamp = -3.0f,
            bassBoost = 1.5f,
            virtualizer = 15
        )
    ),
    DspPreset(
        id = "bass-kepala",
        name = "Bass Kepala",
        category = "Bass & Club",
        isCustom = false,
        settings = DspSettings(
            bands = listOf(6.0f, 5.5f, 3.0f, 0.0f, -1.5f, -0.5f, 1.0f, 2.0f, 2.5f, 1.5f),
            preamp = -4.5f,
            bassBoost = 4.5f,
            virtualizer = 20,
            limiterThreshold = -1.5f
        )
    ),
    DspPreset(
        id = "vokal-jernih",
        name = "Vokal Jernih",
        category = "Vokal & YouTube",
        isCustom = false,
        settings = DspSettings(
            bands = listOf(-2.0f, -1.5f, -0.5f, 0.5f, 2.0f, 3.0f, 3.5f, 2.5f, 1.0f, 0.5f),
            preamp = -2.0f,
            virtualizer = 18
        )
    ),
    DspPreset(
        id = "edm-club",
        name = "EDM & Club",
        category = "Bass & Club",
        isCustom = false,
        settings = DspSettings(
            bands = listOf(4.5f, 4.0f, 1.5f, -1.5f, -2.0f, 0.0f, 2.0f, 3.5f, 4.0f, 3.0f),
            preamp = -3.5f,
            bassBoost = 3.0f,
            virtualizer = 38
        )
    ),
    DspPreset(
        id = "gaming-fps",
        name = "Gaming FPS",
        category = "IEM & Headphone",
        isCustom = false,
        settings = DspSettings(
            bands = listOf(-4.0f, -3.0f, -1.5f, 0.0f, 1.5f, 2.5f, 4.0f, 4.5f, 3.0f, 1.0f),
            preamp = -2.0f,
            virtualizer = 48
        )
    )
)

object PresetStorage {
    private const val PREF_NAME = "vektor_dsp_prefs"
    private const val KEY_CUSTOM_PRESETS = "custom_presets_json"
    private const val KEY_ACTIVE_SETTINGS = "active_settings_json"

    fun loadCustomPresets(context: Context): List<DspPreset> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_PRESETS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val sObj = obj.getJSONObject("settings")
                val bandsArr = sObj.getJSONArray("bands")
                val bands = (0 until 10).map { b -> bandsArr.optDouble(b, 0.0).toFloat() }
                DspPreset(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    category = obj.optString("category", "Kustom"),
                    isCustom = true,
                    settings = DspSettings(
                        bands = bands,
                        preamp = sObj.optDouble("preamp", 0.0).toFloat(),
                        bassBoost = sObj.optDouble("bassBoost", 0.0).toFloat(),
                        virtualizer = sObj.optInt("virtualizer", 0),
                        limiterEnabled = sObj.optBoolean("limiterEnabled", true),
                        limiterThreshold = sObj.optDouble("limiterThreshold", -1.0).toFloat(),
                        bypassed = false
                    )
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveCustomPresets(context: Context, list: List<DspPreset>) {
        val arr = JSONArray()
        list.filter { it.isCustom }.forEach { preset ->
            val obj = JSONObject()
            obj.put("id", preset.id)
            obj.put("name", preset.name)
            obj.put("category", preset.category)
            val sObj = JSONObject()
            val bandsArr = JSONArray()
            preset.settings.bands.forEach { bandsArr.put(it.toDouble()) }
            sObj.put("bands", bandsArr)
            sObj.put("preamp", preset.settings.preamp.toDouble())
            sObj.put("bassBoost", preset.settings.bassBoost.toDouble())
            sObj.put("virtualizer", preset.settings.virtualizer)
            sObj.put("limiterEnabled", preset.settings.limiterEnabled)
            sObj.put("limiterThreshold", preset.settings.limiterThreshold.toDouble())
            obj.put("settings", sObj)
            arr.put(obj)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_PRESETS, arr.toString())
            .apply()
    }

    fun saveActiveSettings(context: Context, settings: DspSettings) {
        val obj = JSONObject()
        val bandsArr = JSONArray()
        settings.bands.forEach { bandsArr.put(it.toDouble()) }
        obj.put("bands", bandsArr)
        obj.put("preamp", settings.preamp.toDouble())
        obj.put("bassBoost", settings.bassBoost.toDouble())
        obj.put("virtualizer", settings.virtualizer)
        obj.put("limiterEnabled", settings.limiterEnabled)
        obj.put("limiterThreshold", settings.limiterThreshold.toDouble())
        obj.put("bypassed", settings.bypassed)
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_SETTINGS, obj.toString())
            .apply()
    }

    fun loadActiveSettings(context: Context): DspSettings {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_SETTINGS, null) ?: return BUILTIN_PRESETS[1].settings
        return try {
            val obj = JSONObject(raw)
            val bandsArr = obj.getJSONArray("bands")
            DspSettings(
                bands = (0 until 10).map { bandsArr.optDouble(it, 0.0).toFloat() },
                preamp = obj.optDouble("preamp", 0.0).toFloat(),
                bassBoost = obj.optDouble("bassBoost", 0.0).toFloat(),
                virtualizer = obj.optInt("virtualizer", 0),
                limiterEnabled = obj.optBoolean("limiterEnabled", true),
                limiterThreshold = obj.optDouble("limiterThreshold", -1.0).toFloat(),
                bypassed = obj.optBoolean("bypassed", false)
            )
        } catch (_: Throwable) {
            BUILTIN_PRESETS[1].settings
        }
    }

    fun toGraphicEqText(settings: DspSettings): String {
        val pairs = EQ_FREQUENCIES.mapIndexed { idx, freq ->
            val gain = settings.bands.getOrElse(idx) { 0f }
            "$freq ${String.format(java.util.Locale.US, "%.1f", gain)}"
        }
        return "GraphicEQ: ${pairs.joinToString("; ")}"
    }
}
