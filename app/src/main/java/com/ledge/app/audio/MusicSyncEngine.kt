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
    SYSTEM_AUDIO("Sistem Sesi"),
    MICROPHONE("Mikrofon")
}

enum class MusicMode(val label: String, val subtitle: String) {
    BEAT_PULSE("Bas Vuruşu", "Her kick vuruşunda parlaklık darbesi"),
    SPECTRUM_BLEND("Spektrum", "Bas / Vokal / Tiz frekanslarını renge eşler"),
    BEAT_CYCLE("Ritim Geçişi", "Her güçlü vuruşta sonraki renge geçer"),
    AMBIENT_FLOW("Enerji Nefesi", "Göz yormayan yumuşak müzik atmosferi")
}

data class MusicPalette(
    val id: String,
    val name: String,
    val colors: List<Triple<Int, Int, Int>>,
    val isAlbumArt: Boolean = false
)

data class MusicUiState(
    val isActive: Boolean = false,
    val source: AudioSource = AudioSource.SYSTEM_AUDIO,
    val mode: MusicMode = MusicMode.SPECTRUM_BLEND,
    val selectedPaletteId: String = "cyberpunk",
    val sensitivity: Float = 0.65f,
    val smoothing: Float = 0.45f,
    val minBrightness: Int = 18,
    val bars: List<Float> = List(16) { 0f },
    val isBeatFlash: Boolean = false,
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
    private var smoothBright = 30f
    private var beatPulse = 0f
    private var paletteIndex = 0
    private var ambientPhase = 0.0
    private var lastBlePushMs = 0L

    fun activePaletteColors(): List<Triple<Int, Int, Int>> {
        val id = _state.value.selectedPaletteId
        if (id == ALBUM_ART_PALETTE_ID) {
            val albumColors = NowPlayingState.state.value.paletteColors
            if (albumColors.isNotEmpty()) return albumColors
        }
        return palettes.firstOrNull { it.id == id }?.colors ?: palettes.first().colors
    }

    fun setSource(source: AudioSource) {
        _state.update { it.copy(source = source, errorMessage = null) }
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

    fun setActive(active: Boolean, source: AudioSource = _state.value.source) {
        _state.update {
            it.copy(
                isActive = active,
                source = source,
                bars = if (active) it.bars else List(16) { 0f },
                isBeatFlash = false,
                errorMessage = if (active) null else it.errorMessage
            )
        }
        if (active) {
            // Ensure full controller brightness; we pre-scale RGB per frame for silky speed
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

        val colors = activePaletteColors()
        val c0 = colors.getOrElse(0) { Triple(0, 229, 255) }
        val c1 = colors.getOrElse(1) { c0 }
        val c2 = colors.getOrElse(2) { c0 }

        if (frame.isBeat) {
            beatPulse = 1f
            if (current.mode == MusicMode.BEAT_CYCLE || current.mode == MusicMode.BEAT_PULSE) {
                paletteIndex = (paletteIndex + 1) % colors.size
            }
        } else {
            beatPulse = (beatPulse * 0.78f).coerceAtLeast(0f)
        }

        val minB = current.minBrightness.toFloat()
        val (targetR, targetG, targetB, targetBright) = when (current.mode) {
            MusicMode.BEAT_PULSE -> {
                val col = colors[paletteIndex % colors.size]
                val bright = minB + (100f - minB) * (frame.bass * 0.65f + beatPulse * 0.6f).coerceIn(0f, 1f)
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
                val drive = (frame.energy * 0.75f + beatPulse * 0.45f).coerceIn(0f, 1f)
                val bright = minB + (100f - minB) * drive
                Quad(r, g, b, bright)
            }

            MusicMode.BEAT_CYCLE -> {
                val col = colors[paletteIndex % colors.size]
                val drive = (frame.energy * 0.6f + frame.bass * 0.4f + beatPulse * 0.35f).coerceIn(0f, 1f)
                val bright = minB + (100f - minB) * drive
                Quad(col.first.toFloat(), col.second.toFloat(), col.third.toFloat(), bright)
            }

            MusicMode.AMBIENT_FLOW -> {
                ambientPhase += 0.025 + frame.energy * 0.05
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
                val bright = minB + (100f - minB) * (0.28f + frame.energy * 0.72f).coerceIn(0f, 1f)
                Quad(r, g, b, bright)
            }
        }

        val alpha = (1f - current.smoothing).coerceIn(0.08f, 0.95f)
        smoothR += (targetR - smoothR) * alpha
        smoothG += (targetG - smoothG) * alpha
        smoothB += (targetB - smoothB) * alpha
        smoothBright += (targetBright - smoothBright) * alpha

        val outR = smoothR.toInt().coerceIn(0, 255)
        val outG = smoothG.toInt().coerceIn(0, 255)
        val outB = smoothB.toInt().coerceIn(0, 255)
        val outBright = smoothBright.toInt().coerceIn(0, 100)

        _state.update {
            it.copy(
                bars = frame.bars,
                isBeatFlash = beatPulse > 0.55f,
                previewR = outR,
                previewG = outG,
                previewB = outB
            )
        }

        val now = System.currentTimeMillis()
        if (now - lastBlePushMs >= 38L) {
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
                id = "cyberpunk",
                name = "Siberpunk",
                colors = listOf(Triple(255, 0, 128), Triple(139, 92, 246), Triple(0, 240, 255))
            ),
            MusicPalette(
                id = "sunset",
                name = "Gün Batımı",
                colors = listOf(Triple(255, 46, 0), Triple(255, 136, 0), Triple(208, 0, 150))
            ),
            MusicPalette(
                id = "ocean",
                name = "Okyanus",
                colors = listOf(Triple(0, 102, 255), Triple(0, 229, 255), Triple(0, 255, 163))
            ),
            MusicPalette(
                id = "fire",
                name = "Ateş",
                colors = listOf(Triple(255, 20, 0), Triple(255, 95, 0), Triple(255, 195, 0))
            ),
            MusicPalette(
                id = "neon",
                name = "Neon",
                colors = listOf(Triple(0, 255, 102), Triple(255, 230, 0), Triple(255, 0, 212))
            ),
            MusicPalette(
                id = ALBUM_ART_PALETTE_ID,
                name = "Albüm Kapağı",
                colors = listOf(Triple(0, 229, 255), Triple(139, 92, 246), Triple(255, 46, 151)),
                isAlbumArt = true
            )
        )
    }
}
