package com.ledge.app.data

import android.content.Context
import android.content.SharedPreferences
import com.ledge.app.protocol.RgbOrder
import org.json.JSONArray
import org.json.JSONObject

data class LedScene(
    val id: String,
    val name: String,
    val r: Int,
    val g: Int,
    val b: Int,
    val brightness: Int,
    val isCustom: Boolean = false
) {
    val colorInt: Int
        get() = (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
}

enum class CustomEffectStyle(val label: String, val description: String) {
    FADE("Yumuşak Geçiş", "Renkler arasında pürüzsüz akış"),
    JUMP("Atla", "Her renge keskin ve net geçiş"),
    BREATHE("Nefes", "Derin sönüp parlayan solunum"),
    STROBE("Flaş", "Keskin ve ritmik flaş patlamaları"),
    HEARTBEAT("Nabız", "Çift vuruşlu kalp atışı ritmi"),
    WAVE("Dalga", "Renk akışıyla dalgalanan parlaklık"),
    SPARKLE("Parıltı", "Yumuşak zemin üzerinde ani parıltılar"),
    FLICKER("Titreme", "Seçili renklerle mum / alev titremesi"),
    PING_PONG("İleri-Geri", "Sırayla ileri gidip geri döner")
}

data class CustomEffect(
    val id: String,
    val name: String,
    val colors: List<Int>,
    val style: CustomEffectStyle
)

class LedgePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ledge_prefs", Context.MODE_PRIVATE)

    var lastDeviceAddress: String?
        get() = prefs.getString(KEY_LAST_ADDRESS, null)
        set(value) = prefs.edit().putString(KEY_LAST_ADDRESS, value).apply()

    var lastDeviceName: String?
        get() = prefs.getString(KEY_LAST_NAME, null)
        set(value) = prefs.edit().putString(KEY_LAST_NAME, value).apply()

    var autoReconnect: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RECONNECT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RECONNECT, value).apply()

    var rgbOrder: RgbOrder
        get() {
            val saved = prefs.getString(KEY_RGB_ORDER, RgbOrder.RGB.name)
            return RgbOrder.entries.firstOrNull { it.name == saved } ?: RgbOrder.RGB
        }
        set(value) = prefs.edit().putString(KEY_RGB_ORDER, value.name).apply()

    var musicSensitivity: Float
        get() = prefs.getFloat(KEY_MUSIC_SENSITIVITY, 0.72f)
        set(value) = prefs.edit().putFloat(KEY_MUSIC_SENSITIVITY, value.coerceIn(0.1f, 1f)).apply()

    var musicSmoothing: Float
        get() = prefs.getFloat(KEY_MUSIC_SMOOTHING, 0.35f)
        set(value) = prefs.edit().putFloat(KEY_MUSIC_SMOOTHING, value.coerceIn(0.05f, 0.92f)).apply()

    var musicMinBrightness: Int
        get() = prefs.getInt(KEY_MUSIC_MIN_BRIGHTNESS, 12)
        set(value) = prefs.edit().putInt(KEY_MUSIC_MIN_BRIGHTNESS, value.coerceIn(0, 80)).apply()

    var githubToken: String?
        get() = prefs.getString(KEY_GITHUB_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_GITHUB_TOKEN, value?.trim()?.takeIf { it.isNotEmpty() }).apply()

    var lastBackgroundTimeMs: Long
        get() = prefs.getLong(KEY_LAST_BACKGROUND_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_BACKGROUND_MS, value).apply()

    var totalStripLedCount: Int
        get() = prefs.getInt(KEY_TOTAL_STRIP_LEDS, 100).coerceIn(6, 150)
        set(value) = prefs.edit().putInt(KEY_TOTAL_STRIP_LEDS, value.coerceIn(6, 150)).apply()

    var favoriteEffectKeys: Set<String>
        get() = prefs.getStringSet(KEY_FAVORITE_EFFECTS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_FAVORITE_EFFECTS, value).apply()

    fun loadCustomScenes(): List<LedScene> {
        val raw = prefs.getString(KEY_CUSTOM_SCENES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        LedScene(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            r = obj.getInt("r"),
                            g = obj.getInt("g"),
                            b = obj.getInt("b"),
                            brightness = obj.getInt("brightness"),
                            isCustom = true
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomScenes(scenes: List<LedScene>) {
        val arr = JSONArray()
        for (scene in scenes.filter { it.isCustom }) {
            arr.put(
                JSONObject().apply {
                    put("id", scene.id)
                    put("name", scene.name)
                    put("r", scene.r)
                    put("g", scene.g)
                    put("b", scene.b)
                    put("brightness", scene.brightness)
                }
            )
        }
        prefs.edit().putString(KEY_CUSTOM_SCENES, arr.toString()).apply()
    }

    fun loadCustomEffects(): List<CustomEffect> {
        val raw = prefs.getString(KEY_CUSTOM_EFFECTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val colsArr = obj.getJSONArray("colors")
                    val cols = buildList {
                        for (j in 0 until colsArr.length()) add(colsArr.getInt(j))
                    }
                    val styleName = obj.optString("style", CustomEffectStyle.FADE.name)
                    val style = CustomEffectStyle.entries.firstOrNull { it.name == styleName }
                        ?: CustomEffectStyle.FADE
                    if (cols.isNotEmpty()) {
                        add(
                            CustomEffect(
                                id = obj.getString("id"),
                                name = obj.getString("name"),
                                colors = cols,
                                style = style
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomEffects(effects: List<CustomEffect>) {
        val arr = JSONArray()
        for (ef in effects) {
            val cols = JSONArray()
            ef.colors.forEach { cols.put(it) }
            arr.put(
                JSONObject().apply {
                    put("id", ef.id)
                    put("name", ef.name)
                    put("colors", cols)
                    put("style", ef.style.name)
                }
            )
        }
        prefs.edit().putString(KEY_CUSTOM_EFFECTS, arr.toString()).apply()
    }

    fun loadStripPixels(defaultCount: Int = 10): List<Int> {
        val raw = prefs.getString(KEY_STRIP_PIXELS, null)
            ?: return List(defaultCount) { 0xFF00E5FF.toInt() }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) add(arr.getInt(i))
            }.ifEmpty { List(defaultCount) { 0xFF00E5FF.toInt() } }
        }.getOrDefault(List(defaultCount) { 0xFF00E5FF.toInt() })
    }

    fun saveStripPixels(pixels: List<Int>) {
        val arr = JSONArray()
        pixels.forEach { arr.put(it) }
        prefs.edit().putString(KEY_STRIP_PIXELS, arr.toString()).apply()
    }

    companion object {
        private const val KEY_LAST_ADDRESS = "last_device_address"
        private const val KEY_LAST_NAME = "last_device_name"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect"
        private const val KEY_RGB_ORDER = "rgb_order"
        private const val KEY_MUSIC_SENSITIVITY = "music_sensitivity"
        private const val KEY_MUSIC_SMOOTHING = "music_smoothing"
        private const val KEY_MUSIC_MIN_BRIGHTNESS = "music_min_brightness"
        private const val KEY_CUSTOM_SCENES = "custom_scenes"
        private const val KEY_FAVORITE_EFFECTS = "favorite_effects"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_CUSTOM_EFFECTS = "custom_effects"
        private const val KEY_STRIP_PIXELS = "strip_pixels"
        private const val KEY_TOTAL_STRIP_LEDS = "total_strip_led_count"
        private const val KEY_LAST_BACKGROUND_MS = "last_background_ms"

        val builtInScenes: List<LedScene> = listOf(
            LedScene("builtin_gaming", "Oyun", 139, 92, 246, 95),
            LedScene("builtin_cinema", "Sinema", 255, 118, 42, 35),
            LedScene("builtin_focus", "Odaklanma", 214, 236, 255, 100),
            LedScene("builtin_night", "Gece", 255, 72, 20, 12),
            LedScene("builtin_party", "Parti", 255, 38, 152, 100),
            LedScene("builtin_chill", "Dinlenme", 0, 212, 200, 55)
        )
    }
}
