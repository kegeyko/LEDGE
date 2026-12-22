package com.ledge.app.audio

import com.ledge.app.ble.BleLedManager
import com.ledge.app.data.LedgePreferences
import com.ledge.app.media.NowPlayingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.sin

enum class AudioSource(val label: String) {
    DIRECT_MIX("Direkt Müzik"),
    MICROPHONE("Mikrofon"),
    SYSTEM_AUDIO("Sistem Sesi")
}

enum class MusicMode(val label: String, val subtitle: String) {
    BEAT_PULSE("Bas Vuruşu", "Her kick vuruşunda güçlü parlaklık darbesi"),
    SPECTRUM_BLEND("Spektrum", "Bas / Vokal / Tiz frekanslarını renge harmanlar"),
    BEAT_CYCLE("Ritim Geçişi", "Her güçlü vuruşta sonraki renge geçer"),
    AMBIENT_FLOW("Enerji Nefesi", "Lo-Fi & slow için göz yormayan yumuşak akış"),
    STROBE_DROP("Drop / Flaş", "Techno, Phonk ve EDM drop anlarında keskin flaş"),
    VOCAL_GLOW("Vokal Odaklı", "Melodi ve vokal orta frekanslarını öne çıkarır"),
    COLOR_BOUNCE("Bas / Tiz Kontrast", "Basta sıcak ton, tizde soğuk tona zıplar")
}

data class MusicPalette(
    val id: String,
    val name: String,
    val genre: String,
    val colors: List<Triple<Int, Int, Int>>,
    val isAlbumArt: Boolean = false
)

data class MusicUiState(
    val isActive: Boolean = false,
    val source: AudioSource = AudioSource.DIRECT_MIX,
    val mode: MusicMode = MusicMode.SPECTRUM_BLEND,
    val selectedPaletteId: String = "cyberpunk",
    val sensitivity: Float = 0.72f,
    val smoothing: Float = 0.35f,
    val minBrightness: Int = 12,
    val bars: List<Float> = List(16) { 0f },
    val isBeatFlash: Boolean = false,
    val signalActive: Boolean = false,
    val statusHint: String? = null,
    val previewR: Int = 0,
    val previewG: Int = 229,
    val previewB: Int = 255,
    val hardwareMicEnabled: Boolean = false,
    val hardwareMicSensitivity: Int = 60,
    val errorMessage: String? = null
)

class MusicSyncEngine(
    private val bleManager: BleLedManager,
    private val preferences: LedgePreferences
) {
    private val _state = MutableStateFlow(
        MusicUiState(
            sensitivity = preferences.musicSensitivity,
            smoothing = preferences.musicSmoothing,
            minBrightness = preferences.musicMinBrightness
        )
    )
    val state: StateFlow<MusicUiState> = _state.asStateFlow()

    private var smoothR = 0f
    private var smoothG = 229f
    private var smoothB = 255f
    private var smoothBright = 25f
    private var beatPulse = 0f
    private var paletteIndex = 0
    private var ambientPhase = 0.0
    private var lastBlePushMs = 0L
    private var silentSinceMs = 0L

    fun activePaletteColors(): List<Triple<Int, Int, Int>> {
        val id = _state.value.selectedPaletteId
        if (id == ALBUM_ART_PALETTE_ID) {
            val albumColors = NowPlayingState.state.value.paletteColors
            if (albumColors.isNotEmpty()) return albumColors
        }
        return palettes.firstOrNull { it.id == id }?.colors ?: palettes.first().colors
    }

    fun setSource(source: AudioSource) {
        _state.update { it.copy(source = source, errorMessage = null, statusHint = null) }
    }

    fun setMode(mode: MusicMode) {
        _state.update { it.copy(mode = mode) }
    }

    fun setPalette(paletteId: String) {
        paletteIndex = 0
        _state.update { it.copy(selectedPaletteId = paletteId) }
    }

    fun setSensitivity(value: Float) {
        val clamped = value.coerceIn(0.1f, 1f)
        preferences.musicSensitivity = clamped
        _state.update { it.copy(sensitivity = clamped) }
    }

    fun setSmoothing(value: Float) {
        val clamped = value.coerceIn(0.05f, 0.92f)
        preferences.musicSmoothing = clamped
        _state.update { it.copy(smoothing = clamped) }
    }

    fun setMinBrightness(percent: Int) {
        val clamped = percent.coerceIn(0, 80)
        preferences.musicMinBrightness = clamped
        _state.update { it.copy(minBrightness = clamped) }
    }

    fun setError(message: String?) {
        _state.update { it.copy(errorMessage = message) }
    }

    fun setStatusHint(hint: String?) {
        _state.update { it.copy(statusHint = hint) }
    }

    fun setActive(active: Boolean, source: AudioSource = _state.value.source, hint: String? = null) {
        silentSinceMs = if (active) System.currentTimeMillis() else 0L
        _state.update {
            it.copy(
                isActive = active,
                source = source,
                bars = if (active) it.bars else List(16) { 0f },
                isBeatFlash = false,
                signalActive = false,
                statusHint = hint,
                errorMessage = if (active) null else it.errorMessage
            )
        }
        if (active) {
            bleManager.setPower(true)
            bleManager.setBrightness(100, fast = false)
        }
    }

    fun setHardwareMic(enabled: Boolean) {
        _state.update { it.copy(hardwareMicEnabled = enabled) }
        bleManager.setExternalMic(enabled)
    }

    fun setHardwareMicSensitivity(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        _state.update { it.copy(hardwareMicSensitivity = clamped) }
        bleManager.setExternalMicSensitivity(clamped)
    }

    fun onAudioFrame(frame: AudioFrame) {
        val current = _state.value
        if (!current.isActive) return

        val now = System.currentTimeMillis()
        val hasSignal = frame.signalLevel >= 0.01f
        val newHint = if (hasSignal) {
            silentSinceMs = 0L
            null
        } else {
            if (silentSinceMs == 0L) silentSinceMs = now
            if (now - silentSinceMs > 3_500L) {
                when (current.source) {
                    AudioSource.DIRECT_MIX -> "Ses gelmiyor. Bir şarkı başlatın veya 'Mikrofon' modunu deneyin."
                    AudioSource.SYSTEM_AUDIO -> "Uygulama sesi kısıtlamış olabilir (DRM). 'Direkt Müzik' veya 'Mikrofon' deneyin."
                    AudioSource.MICROPHONE -> "Ortam sesi çok düşük. Müziğin sesini açın veya hassasiyeti artırın."
                }
            } else {
                current.statusHint
            }
        }

        val colors = activePaletteColors()
        val c0 = colors.getOrElse(0) { Triple(0, 229, 255) }
        val c1 = colors.getOrElse(1) { c0 }
        val c2 = colors.getOrElse(2) { c0 }

        if (frame.isBeat) {
            beatPulse = 1f
            if (current.mode == MusicMode.BEAT_CYCLE ||
                current.mode == MusicMode.BEAT_PULSE ||
                current.mode == MusicMode.STROBE_DROP
            ) {
                paletteIndex = (paletteIndex + 1) % colors.size
            }
        } else {
            beatPulse = (beatPulse * 0.72f).coerceAtLeast(0f)
        }

        val minB = current.minBrightness.toFloat()
        val (targetR, targetG, targetB, targetBright) = when (current.mode) {
            MusicMode.BEAT_PULSE -> {
                val col = colors[paletteIndex % colors.size]
                val bright = minB + (100f - minB) * (frame.bass * 0.55f + beatPulse * 0.75f).coerceIn(0f, 1f)
                Quad(col.first.toFloat(), col.second.toFloat(), col.third.toFloat(), bright)
            }

            MusicMode.SPECTRUM_BLEND -> {
                val total = (frame.bass + frame.mid + frame.treble).coerceAtLeast(0.05f)
                val wb = frame.bass / total
                val wm = frame.mid / total
                val wt = frame.treble / total
                val r = (c0.first * wb + c1.first * wm + c2.first * wt).coerceIn(0f, 255f)
                val g = (c0.second * wb + c1.second * wm + c2.second * wt).coerceIn(0f, 255f)
                val b = (c0.third * wb + c1.third * wm + c2.third * wt).coerceIn(0f, 255f)
                val drive = (frame.energy * 0.7f + beatPulse * 0.55f).coerceIn(0f, 1f)
                val bright = minB + (100f - minB) * drive
                Quad(r, g, b, bright)
            }

            MusicMode.BEAT_CYCLE -> {
                val col = colors[paletteIndex % colors.size]
                val drive = (frame.energy * 0.55f + frame.bass * 0.45f + beatPulse * 0.45f).coerceIn(0f, 1f)
                val bright = minB + (100f - minB) * drive
                Quad(col.first.toFloat(), col.second.toFloat(), col.third.toFloat(), bright)
            }

            MusicMode.AMBIENT_FLOW -> {
                ambientPhase += 0.03 + frame.energy * 0.06
                val t = ((sin(ambientPhase) + 1.0) * 0.5).toFloat()
                val (r, g, b) = if (t < 0.5f) {
                    val f = t * 2f
                    Triple(
                        c0.first + (c1.first - c0.first) * f,
                        c0.second + (c1.second - c0.second) * f,
                        c0.third + (c1.third - c0.third) * f
                    )
                } else {
                    val f = (t - 0.5f) * 2f
                    Triple(
                        c1.first + (c2.first - c1.first) * f,
                        c1.second + (c2.second - c1.second) * f,
                        c1.third + (c2.third - c1.third) * f
                    )
                }
                val bright = minB + (100f - minB) * (0.25f + frame.energy * 0.75f).coerceIn(0f, 1f)
                Quad(r, g, b, bright)
            }

            MusicMode.STROBE_DROP -> {
                val col = colors[paletteIndex % colors.size]
                val hit = if (frame.isBeat || beatPulse > 0.65f) 1f else (frame.bass * 0.35f)
                val flashWhite = if (beatPulse > 0.85f && frame.energy > 0.65f) 0.55f else 0f
                val r = col.first * (1f - flashWhite) + 255f * flashWhite
                val g = col.second * (1f - flashWhite) + 255f * flashWhite
                val b = col.third * (1f - flashWhite) + 255f * flashWhite
                val bright = minB + (100f - minB) * hit.coerceIn(0f, 1f)
                Quad(r, g, b, bright)
            }

            MusicMode.VOCAL_GLOW -> {
                val vocalRatio = (frame.mid / (frame.bass + frame.mid + 0.1f)).coerceIn(0f, 1f)
                val r = c0.first + (c1.first - c0.first) * vocalRatio
                val g = c0.second + (c1.second - c0.second) * vocalRatio
                val b = c0.third + (c1.third - c0.third) * vocalRatio
                val drive = (frame.mid * 0.85f + frame.energy * 0.3f).coerceIn(0f, 1f)
                val bright = minB + (100f - minB) * drive
                Quad(r, g, b, bright)
            }

            MusicMode.COLOR_BOUNCE -> {
                val col = when {
                    frame.bass >= frame.treble && frame.bass >= frame.mid -> c0
                    frame.treble >= frame.mid -> c2
                    else -> c1
                }
                val drive = (maxOf(frame.bass, frame.mid, frame.treble) * 0.75f + beatPulse * 0.4f).coerceIn(0f, 1f)
                val bright = minB + (100f - minB) * drive
                Quad(col.first.toFloat(), col.second.toFloat(), col.third.toFloat(), bright)
            }
        }

        val effectiveSmooth = if (current.mode == MusicMode.STROBE_DROP) {
            (current.smoothing * 0.35f).coerceIn(0.05f, 0.45f)
        } else {
            current.smoothing
        }
        val alpha = (1f - effectiveSmooth).coerceIn(0.12f, 0.96f)
        val brightAlpha = if (targetBright > smoothBright) (alpha * 1.45f).coerceAtMost(0.98f) else alpha
        smoothR += (targetR - smoothR) * alpha
        smoothG += (targetG - smoothG) * alpha
        smoothB += (targetB - smoothB) * alpha
        smoothBright += (targetBright - smoothBright) * brightAlpha

        val outR = smoothR.toInt().coerceIn(0, 255)
        val outG = smoothG.toInt().coerceIn(0, 255)
        val outB = smoothB.toInt().coerceIn(0, 255)
        val outBright = smoothBright.toInt().coerceIn(0, 100)

        _state.update {
            it.copy(
                bars = frame.bars,
                isBeatFlash = beatPulse > 0.50f,
                signalActive = hasSignal,
                statusHint = newHint,
                previewR = outR,
                previewG = outG,
                previewB = outB
            )
        }

        if (now - lastBlePushMs >= 50L) {
            lastBlePushMs = now
            if (bleManager.state.value.isConnected) {
                bleManager.setColorAndBrightnessFast(outR, outG, outB, outBright)
            }
        }
    }

    private data class Quad(val r: Float, val g: Float, val b: Float, val bright: Float)

    companion object {
        const val ALBUM_ART_PALETTE_ID = "album_art"

        val palettes: List<MusicPalette> = listOf(
            MusicPalette(
                id = ALBUM_ART_PALETTE_ID,
                name = "Albüm Kapağı",
                genre = "Otomatik",
                colors = listOf(Triple(0, 229, 255), Triple(139, 92, 246), Triple(255, 46, 151)),
                isAlbumArt = true
            ),
            MusicPalette(
                id = "cyberpunk",
                name = "Siberpunk",
                genre = "Synthwave",
                colors = listOf(Triple(255, 0, 128), Triple(139, 92, 246), Triple(0, 240, 255))
            ),
            MusicPalette(
                id = "techno_rave",
                name = "Techno / Rave",
                genre = "EDM",
                colors = listOf(Triple(0, 110, 255), Triple(0, 255, 115), Triple(240, 250, 255))
            ),
            MusicPalette(
                id = "hiphop_trap",
                name = "Hip-Hop / Trap",
                genre = "Rap & Bas",
                colors = listOf(Triple(145, 0, 255), Triple(255, 196, 0), Triple(255, 24, 48))
            ),
            MusicPalette(
                id = "phonk_drift",
                name = "Phonk / Drift",
                genre = "Gece & Bas",
                colors = listOf(Triple(115, 0, 255), Triple(255, 0, 60), Triple(255, 0, 195))
            ),
            MusicPalette(
                id = "lofi_chill",
                name = "Lo-Fi / Chill",
                genre = "Rahatlatıcı",
                colors = listOf(Triple(255, 148, 112), Triple(168, 128, 255), Triple(72, 219, 200))
            ),
            MusicPalette(
                id = "rock_metal",
                name = "Rock / Metal",
                genre = "Sert",
                colors = listOf(Triple(255, 16, 24), Triple(255, 102, 0), Triple(210, 232, 255))
            ),
            MusicPalette(
                id = "pop_dance",
                name = "Pop / Dance",
                genre = "Enerjik",
                colors = listOf(Triple(255, 42, 168), Triple(0, 229, 255), Triple(255, 230, 32))
            ),
            MusicPalette(
                id = "jazz_soul",
                name = "Jazz / Soul",
                genre = "Sıcak",
                colors = listOf(Triple(255, 122, 20), Triple(176, 24, 72), Triple(255, 204, 88))
            ),
            MusicPalette(
                id = "slow_acoustic",
                name = "Slow / Akustik",
                genre = "Yumuşak",
                colors = listOf(Triple(255, 138, 60), Triple(255, 92, 142), Triple(46, 98, 224))
            ),
            MusicPalette(
                id = "sunset",
                name = "Gün Batımı",
                genre = "Atmosfer",
                colors = listOf(Triple(255, 46, 0), Triple(255, 136, 0), Triple(208, 0, 150))
            ),
            MusicPalette(
                id = "ocean",
                name = "Okyanus",
                genre = "Ambient",
                colors = listOf(Triple(0, 102, 255), Triple(0, 229, 255), Triple(0, 255, 163))
            ),
            MusicPalette(
                id = "fire",
                name = "Ateş",
                genre = "Yüksek Enerji",
                colors = listOf(Triple(255, 20, 0), Triple(255, 95, 0), Triple(255, 195, 0))
            ),
            MusicPalette(
                id = "neon_club",
                name = "Neon Club",
                genre = "Parti",
                colors = listOf(Triple(0, 255, 102), Triple(255, 230, 0), Triple(255, 0, 212))
            )
        )
    }
}
