package com.ledge.app.effects

import com.ledge.app.ble.BleLedManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

enum class SoftwareEffect(
    val title: String,
    val subtitle: String,
    val accentHex: Long
) {
    FIREPLACE("Şömine", "Sıcak mum / odun ateşi titremesi", 0xFFFF6B1A),
    BREATHE("Derin Nefes", "Mevcut rengin yumuşak solunumu", 0xFF00E5FF),
    THUNDER("Fırtına", "Koyu mavi gökyüzü ve ani şimşek", 0xFF60A5FA),
    CYBERWAVE("Siber Dalga", "Neon mor → camgöbeği → pembe akış", 0xFFD946EF),
    AURORA("Kuzey Işıkları", "Zümrüt, turkuaz ve mor geçişi", 0xFF10B981),
    POLICE("Polis / Alarm", "Hızlı kırmızı / mavi uyarı çakarı", 0xFFEF4444)
}

class SoftwareEffectEngine(
    private val bleManager: BleLedManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val _activeEffect = MutableStateFlow<SoftwareEffect?>(null)
    val activeEffect: StateFlow<SoftwareEffect?> = _activeEffect.asStateFlow()

    fun start(effect: SoftwareEffect) {
        stop()
        _activeEffect.value = effect
        bleManager.setPower(true)
        bleManager.setBrightness(100, fast = false)

        job = scope.launch {
            var tick = 0
            while (isActive) {
                val speedFactor = 0.4f + (bleManager.state.value.speed / 100f) * 1.8f
                val maxBright = bleManager.state.value.brightness.coerceIn(10, 100)
                val (r, g, b, relBright) = when (effect) {
                    SoftwareEffect.FIREPLACE -> {
                        val flicker = Random.nextFloat()
                        val bRel = (0.42f + flicker * 0.58f).coerceIn(0.3f, 1f)
                        val green = (55 + flicker * 72).toInt()
                        val blue = (Random.nextInt(0, 10))
                        Frame(255, green, blue, bRel)
                    }

                    SoftwareEffect.BREATHE -> {
                        val s = bleManager.state.value
                        val wave = ((sin(tick * 0.08 * speedFactor) + 1.0) * 0.5).toFloat()
                        val bRel = 0.12f + wave * 0.88f
                        Frame(s.currentR, s.currentG, s.currentB, bRel)
                    }

                    SoftwareEffect.THUNDER -> {
                        if (Random.nextFloat() < 0.045f * speedFactor) {
                            Frame(220, 235, 255, 1f)
                        } else {
                            val calm = (0.14f + sin(tick * 0.05).toFloat() * 0.06f).coerceIn(0.08f, 0.25f)
                            Frame(20, 48, 128, calm)
                        }
                    }

                    SoftwareEffect.CYBERWAVE -> {
                        val phase = (tick * 0.055 * speedFactor) % (Math.PI * 2)
                        val c = blend3(
                            phase.toFloat() / (Math.PI * 2).toFloat(),
                            Triple(0, 240, 255),
                            Triple(139, 92, 246),
                            Triple(255, 38, 152)
                        )
                        Frame(c.first, c.second, c.third, 0.92f)
                    }

                    SoftwareEffect.AURORA -> {
                        val phase = (tick * 0.04 * speedFactor) % (Math.PI * 2)
                        val c = blend3(
                            phase.toFloat() / (Math.PI * 2).toFloat(),
                            Triple(0, 255, 145),
                            Triple(0, 185, 255),
                            Triple(110, 68, 255)
                        )
                        val bRel = 0.55f + ((sin(tick * 0.07) + 1.0) * 0.22).toFloat()
                        Frame(c.first, c.second, c.third, bRel)
                    }

                    SoftwareEffect.POLICE -> {
                        val phase = (tick / (3f / speedFactor).toInt().coerceAtLeast(1)) % 4
                        when (phase) {
                            0 -> Frame(255, 0, 0, 1f)
                            1 -> Frame(255, 0, 0, 0.15f)
                            2 -> Frame(0, 60, 255, 1f)
                            else -> Frame(0, 60, 255, 0.15f)
                        }
                    }
                }

                val targetBrightness = (maxBright * relBright).toInt().coerceIn(2, 100)
                if (bleManager.state.value.isConnected) {
                    bleManager.setColorAndBrightnessFast(r, g, b, targetBrightness)
                }

                tick++
                delay(if (effect == SoftwareEffect.FIREPLACE) (70L..140L).random() else 55L)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _activeEffect.value = null
    }

    private fun blend3(
        t: Float,
        c0: Triple<Int, Int, Int>,
        c1: Triple<Int, Int, Int>,
        c2: Triple<Int, Int, Int>
    ): Triple<Int, Int, Int> {
        val x = (t % 1f + 1f) % 1f
        val (a, b, f) = when {
            x < 1f / 3f -> Triple(c0, c1, x * 3f)
            x < 2f / 3f -> Triple(c1, c2, (x - 1f / 3f) * 3f)
            else -> Triple(c2, c0, (x - 2f / 3f) * 3f)
        }
        return Triple(
            (a.first + (b.first - a.first) * f).toInt().coerceIn(0, 255),
            (a.second + (b.second - a.second) * f).toInt().coerceIn(0, 255),
            (a.third + (b.third - a.third) * f).toInt().coerceIn(0, 255)
        )
    }

    private data class Frame(val r: Int, val g: Int, val b: Int, val relBright: Float)
}
