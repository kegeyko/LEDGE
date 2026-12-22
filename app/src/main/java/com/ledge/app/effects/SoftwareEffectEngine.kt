package com.ledge.app.effects

import android.graphics.Color as AndroidColor
import com.ledge.app.ble.BleLedManager
import com.ledge.app.data.CustomEffect
import com.ledge.app.data.CustomEffectStyle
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
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

enum class EffectGroup(val label: String) {
    SMART("Akıllı"),
    ZENGGE_CLASSIC("Klasik"),
    ZENGGE_SCENE("Sahne")
}

enum class SoftwareEffect(
    val title: String,
    val subtitle: String,
    val accentHex: Long,
    val group: EffectGroup = EffectGroup.SMART
) {
    // Akıllı Efektler (LEDGE)
    FIREPLACE("Şömine", "Sıcak mum / odun ateşi titremesi", 0xFFFF6B1A, EffectGroup.SMART),
    BREATHE("Derin Nefes", "Mevcut rengin yumuşak solunumu", 0xFF00E5FF, EffectGroup.SMART),
    THUNDER("Fırtına", "Koyu mavi gökyüzü ve ani şimşek", 0xFF60A5FA, EffectGroup.SMART),
    CYBERWAVE("Siber Dalga", "Neon mor → camgöbeği → pembe akış", 0xFFD946EF, EffectGroup.SMART),
    AURORA("Kuzey Işıkları", "Zümrüt, turkuaz ve mor geçişi", 0xFF10B981, EffectGroup.SMART),
    POLICE("Polis / Alarm", "Hızlı kırmızı / mavi uyarı çakarı", 0xFFEF4444, EffectGroup.SMART),

    // Zengge / Magic Home Klasik Modları (12)
    ZENGGE_7_FADE("7 Renk Yumuşak Geçiş", "Klasik 7 renk cross fade", 0xFFFF5E7E, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_7_JUMP("7 Renk Atla", "Keskin 7 renk jump döngüsü", 0xFFFFB703, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_7_STROBE("7 Renk Strobe", "7 renkli flaş patlamaları", 0xFFF472B6, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_RG_FADE("Kırmızı / Yeşil", "Kırmızı ve yeşil yumuşak geçiş", 0xFF22C55E, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_RB_FADE("Kırmızı / Mavi", "Kırmızı ve mavi yumuşak geçiş", 0xFFEC4899, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_GB_FADE("Yeşil / Mavi", "Yeşil ve mavi yumuşak geçiş", 0xFF06B6D4, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_RED_GRADUAL("Kırmızı Kademeli", "Kırmızı gradual nefes efekti", 0xFFEF4444, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_BLUE_GRADUAL("Mavi Kademeli", "Mavi gradual nefes efekti", 0xFF3B82F6, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_PURPLE_GRADUAL("Mor Kademeli", "Mor gradual nefes efekti", 0xFFA855F7, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_CYAN_GRADUAL("Camgöbeği Kademeli", "Camgöbeği gradual nefes efekti", 0xFF00E5FF, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_WHITE_STROBE("Beyaz Strobe", "Keskin beyaz flaş modu", 0xFFF8FAFC, EffectGroup.ZENGGE_CLASSIC),
    ZENGGE_RED_STROBE("Kırmızı Strobe", "Hızlı kırmızı flaş modu", 0xFFFF3B30, EffectGroup.ZENGGE_CLASSIC),

    // Zengge / Surplife Sahne Modları (12)
    ZENGGE_RAINBOW("Gökkuşağı Akışı", "360° kesintisiz HSV renk akışı", 0xFF38BDF8, EffectGroup.ZENGGE_SCENE),
    ZENGGE_SUNSET("Gün Batımı", "Mercan → kehribar → koyu mor", 0xFFFF7A2F, EffectGroup.ZENGGE_SCENE),
    ZENGGE_OCEAN("Okyanus Dalgası", "Derin mavi, turkuaz ve köpük", 0xFF0EA5E9, EffectGroup.ZENGGE_SCENE),
    ZENGGE_ROMANTIC("Romantik", "Gül, lavanta ve sıcak pembe", 0xFFFB7185, EffectGroup.ZENGGE_SCENE),
    ZENGGE_FOREST("Orman", "Zümrüt, yosun ve yumuşak yeşil", 0xFF10B981, EffectGroup.ZENGGE_SCENE),
    ZENGGE_CANDLELIGHT("Mum Işığı", "Sakin 2200K sıcak titreme", 0xFFFF9F43, EffectGroup.ZENGGE_SCENE),
    ZENGGE_STARRY("Yıldızlı Gece", "Gece mavisi ve yıldız parıltıları", 0xFF818CF8, EffectGroup.ZENGGE_SCENE),
    ZENGGE_FIREWORKS("Havai Fişek", "Renkli patlama ve yumuşak sönüm", 0xFFE879F9, EffectGroup.ZENGGE_SCENE),
    ZENGGE_CHRISTMAS("Yılbaşı", "Kırmızı, zümrüt ve sıcak altın", 0xFFDC2626, EffectGroup.ZENGGE_SCENE),
    ZENGGE_HALLOWEEN("Cadılar Bayramı", "Balkabağı turuncusu ve mor", 0xFFF97316, EffectGroup.ZENGGE_SCENE),
    ZENGGE_PARTY_DJ("Zengge DJ / Parti", "Hızlı enerjik renk sıçramaları", 0xFFFACC15, EffectGroup.ZENGGE_SCENE),
    ZENGGE_FLOWING_WATER("Akan Su", "Parıldayan buz mavisi dalgalar", 0xFF22D3EE, EffectGroup.ZENGGE_SCENE)
}

class SoftwareEffectEngine(
    private val bleManager: BleLedManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val _activeEffect = MutableStateFlow<SoftwareEffect?>(null)
    val activeEffect: StateFlow<SoftwareEffect?> = _activeEffect.asStateFlow()

    private val _activeCustomEffectId = MutableStateFlow<String?>(null)
    val activeCustomEffectId: StateFlow<String?> = _activeCustomEffectId.asStateFlow()

    private val _activeStripPlayback = MutableStateFlow(false)
    val activeStripPlayback: StateFlow<Boolean> = _activeStripPlayback.asStateFlow()

    fun startCustomEffect(effect: CustomEffect) {
        if (effect.colors.isEmpty()) return
        stop()
        _activeCustomEffectId.value = effect.id
        bleManager.setPower(true)
        bleManager.setBrightness(100, fast = false)

        val palette = effect.colors.map { c ->
            Triple(AndroidColor.red(c), AndroidColor.green(c), AndroidColor.blue(c))
        }

        job = scope.launch {
            var tick = 0
            while (isActive) {
                val speedFactor = 0.4f + (bleManager.state.value.speed / 100f) * 1.8f
                val maxBright = bleManager.state.value.brightness.coerceIn(10, 100)
                val frame = when (effect.style) {
                    CustomEffectStyle.FADE -> {
                        val c = blendList(tick * 0.015f * speedFactor, palette)
                        Frame(c.first, c.second, c.third, 0.96f)
                    }
                    CustomEffectStyle.JUMP -> {
                        val div = (14f / speedFactor).toInt().coerceAtLeast(2)
                        val c = palette[(tick / div) % palette.size]
                        Frame(c.first, c.second, c.third, 1f)
                    }
                    CustomEffectStyle.BREATHE -> {
                        val cycleLen = (36f / speedFactor).toInt().coerceAtLeast(8)
                        val idx = (tick / cycleLen) % palette.size
                        val local = (tick % cycleLen).toFloat() / cycleLen.toFloat()
                        val wave = ((sin((local * Math.PI * 2.0) - Math.PI / 2.0) + 1.0) * 0.5).toFloat()
                        val c = palette[idx]
                        Frame(c.first, c.second, c.third, 0.08f + wave * 0.92f)
                    }
                }
                val targetBrightness = (maxBright * frame.relBright).toInt().coerceIn(2, 100)
                if (bleManager.state.value.isConnected) {
                    bleManager.setColorAndBrightnessFast(frame.r, frame.g, frame.b, targetBrightness)
                }
                tick++
                delay(55L)
            }
        }
    }

    fun startStripSequence(pixels: List<Int>, smooth: Boolean = true) {
        if (pixels.isEmpty()) return
        stop()
        _activeStripPlayback.value = true
        bleManager.setPower(true)
        bleManager.setBrightness(100, fast = false)

        val palette = pixels.map { c ->
            Triple(AndroidColor.red(c), AndroidColor.green(c), AndroidColor.blue(c))
        }

        job = scope.launch {
            var tick = 0
            while (isActive) {
                val speedFactor = 0.35f + (bleManager.state.value.speed / 100f) * 1.85f
                val maxBright = bleManager.state.value.brightness.coerceIn(10, 100)
                val c = if (smooth) {
                    blendList(tick * 0.012f * speedFactor, palette)
                } else {
                    val div = (10f / speedFactor).toInt().coerceAtLeast(2)
                    palette[(tick / div) % palette.size]
                }
                val isBlack = c.first < 4 && c.second < 4 && c.third < 4
                if (bleManager.state.value.isConnected) {
                    bleManager.setColorAndBrightnessFast(c.first, c.second, c.third, if (isBlack) 0 else maxBright)
                }
                tick++
                delay(55L)
            }
        }
    }

    fun start(effect: SoftwareEffect) {
        stop()
        _activeEffect.value = effect
        bleManager.setPower(true)
        bleManager.setBrightness(100, fast = false)

        job = scope.launch {
            var tick = 0
            var fireworkColor = SEVEN_COLORS.first()
            var fireworkIntensity = 0f

            while (isActive) {
                val speedFactor = 0.4f + (bleManager.state.value.speed / 100f) * 1.8f
                val maxBright = bleManager.state.value.brightness.coerceIn(10, 100)
                val stepDelayMs = if (effect == SoftwareEffect.FIREPLACE || effect == SoftwareEffect.ZENGGE_CANDLELIGHT) {
                    (70L..140L).random()
                } else {
                    55L
                }

                val frame = when (effect) {
                    // --- Akıllı Efektler ---
                    SoftwareEffect.FIREPLACE -> {
                        val fl = Random.nextFloat()
                        Frame(255, (55 + fl * 72).toInt(), Random.nextInt(0, 10), (0.42f + fl * 0.58f).coerceIn(0.3f, 1f))
                    }

                    SoftwareEffect.BREATHE -> {
                        val s = bleManager.state.value
                        val wave = ((sin(tick * 0.08 * speedFactor) + 1.0) * 0.5).toFloat()
                        Frame(s.currentR, s.currentG, s.currentB, 0.12f + wave * 0.88f)
                    }

                    SoftwareEffect.THUNDER -> {
                        if (Random.nextFloat() < 0.045f * speedFactor) {
                            Frame(220, 235, 255, 1f)
                        } else {
                            Frame(20, 48, 128, (0.14f + sin(tick * 0.05).toFloat() * 0.06f).coerceIn(0.08f, 0.25f))
                        }
                    }

                    SoftwareEffect.CYBERWAVE -> {
                        val c = blendList((tick * 0.012f * speedFactor), listOf(Triple(0, 240, 255), Triple(139, 92, 246), Triple(255, 38, 152)))
                        Frame(c.first, c.second, c.third, 0.94f)
                    }

                    SoftwareEffect.AURORA -> {
                        val c = blendList((tick * 0.008f * speedFactor), listOf(Triple(0, 255, 145), Triple(0, 185, 255), Triple(110, 68, 255)))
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

                    // --- Zengge Klasik Modları ---
                    SoftwareEffect.ZENGGE_7_FADE -> {
                        val c = blendList(tick * 0.014f * speedFactor, SEVEN_COLORS)
                        Frame(c.first, c.second, c.third, 0.96f)
                    }

                    SoftwareEffect.ZENGGE_7_JUMP -> {
                        val div = (14f / speedFactor).toInt().coerceAtLeast(2)
                        val c = SEVEN_COLORS[(tick / div) % SEVEN_COLORS.size]
                        Frame(c.first, c.second, c.third, 1f)
                    }

                    SoftwareEffect.ZENGGE_7_STROBE -> {
                        val div = (6f / speedFactor).toInt().coerceAtLeast(1)
                        val slot = tick / div
                        val c = SEVEN_COLORS[(slot / 2) % SEVEN_COLORS.size]
                        Frame(c.first, c.second, c.third, if (slot % 2 == 0) 1f else 0.05f)
                    }

                    SoftwareEffect.ZENGGE_RG_FADE -> {
                        val c = blendList(tick * 0.018f * speedFactor, listOf(Triple(255, 0, 0), Triple(0, 255, 0)))
                        Frame(c.first, c.second, c.third, 0.95f)
                    }

                    SoftwareEffect.ZENGGE_RB_FADE -> {
                        val c = blendList(tick * 0.018f * speedFactor, listOf(Triple(255, 0, 0), Triple(0, 80, 255)))
                        Frame(c.first, c.second, c.third, 0.95f)
                    }

                    SoftwareEffect.ZENGGE_GB_FADE -> {
                        val c = blendList(tick * 0.018f * speedFactor, listOf(Triple(0, 255, 0), Triple(0, 120, 255)))
                        Frame(c.first, c.second, c.third, 0.95f)
                    }

                    SoftwareEffect.ZENGGE_RED_GRADUAL -> gradualFrame(255, 0, 0, tick, speedFactor)
                    SoftwareEffect.ZENGGE_BLUE_GRADUAL -> gradualFrame(0, 90, 255, tick, speedFactor)
                    SoftwareEffect.ZENGGE_PURPLE_GRADUAL -> gradualFrame(170, 0, 255, tick, speedFactor)
                    SoftwareEffect.ZENGGE_CYAN_GRADUAL -> gradualFrame(0, 229, 255, tick, speedFactor)

                    SoftwareEffect.ZENGGE_WHITE_STROBE -> {
                        val div = (4f / speedFactor).toInt().coerceAtLeast(1)
                        val on = (tick / div) % 2 == 0
                        Frame(255, 250, 240, if (on) 1f else 0.04f)
                    }

                    SoftwareEffect.ZENGGE_RED_STROBE -> {
                        val div = (4f / speedFactor).toInt().coerceAtLeast(1)
                        val on = (tick / div) % 2 == 0
                        Frame(255, 0, 0, if (on) 1f else 0.04f)
                    }

                    // --- Zengge Sahne Modları ---
                    SoftwareEffect.ZENGGE_RAINBOW -> {
                        val hue = ((tick * 3.2f * speedFactor) % 360f + 360f) % 360f
                        val c = hsvToRgb(hue, 1f, 1f)
                        Frame(c.first, c.second, c.third, 0.96f)
                    }

                    SoftwareEffect.ZENGGE_SUNSET -> {
                        val c = blendList(
                            tick * 0.008f * speedFactor,
                            listOf(Triple(255, 72, 48), Triple(255, 152, 24), Triple(214, 48, 128), Triple(108, 36, 148))
                        )
                        val bRel = 0.65f + ((sin(tick * 0.05) + 1.0) * 0.16).toFloat()
                        Frame(c.first, c.second, c.third, bRel)
                    }

                    SoftwareEffect.ZENGGE_OCEAN -> {
                        val c = blendList(
                            tick * 0.009f * speedFactor,
                            listOf(Triple(0, 56, 180), Triple(0, 180, 255), Triple(0, 242, 195), Triple(12, 118, 224))
                        )
                        val bRel = 0.50f + ((sin(tick * 0.08 * speedFactor) + 1.0) * 0.25).toFloat()
                        Frame(c.first, c.second, c.third, bRel)
                    }

                    SoftwareEffect.ZENGGE_ROMANTIC -> {
                        val c = blendList(
                            tick * 0.007f * speedFactor,
                            listOf(Triple(255, 64, 129), Triple(186, 104, 200), Triple(255, 148, 130))
                        )
                        val bRel = 0.40f + ((sin(tick * 0.05 * speedFactor) + 1.0) * 0.25).toFloat()
                        Frame(c.first, c.second, c.third, bRel)
                    }

                    SoftwareEffect.ZENGGE_FOREST -> {
                        val c = blendList(
                            tick * 0.007f * speedFactor,
                            listOf(Triple(16, 145, 74), Triple(46, 204, 113), Triple(132, 204, 22), Triple(12, 118, 84))
                        )
                        val bRel = 0.55f + ((sin(tick * 0.045 * speedFactor) + 1.0) * 0.2).toFloat()
                        Frame(c.first, c.second, c.third, bRel)
                    }

                    SoftwareEffect.ZENGGE_CANDLELIGHT -> {
                        val fl = Random.nextFloat().pow(1.4f)
                        Frame(255, (112 + fl * 46).toInt(), (18 + fl * 18).toInt(), (0.48f + fl * 0.38f).coerceIn(0.38f, 0.9f))
                    }

                    SoftwareEffect.ZENGGE_STARRY -> {
                        if (Random.nextFloat() < 0.065f * speedFactor) {
                            Frame(220, 232, 255, 0.95f)
                        } else {
                            val glow = (0.18f + ((sin(tick * 0.04) + 1.0) * 0.08).toFloat()).coerceIn(0.14f, 0.36f)
                            Frame(36, 48, 145, glow)
                        }
                    }

                    SoftwareEffect.ZENGGE_FIREWORKS -> {
                        if (fireworkIntensity < 0.14f && Random.nextFloat() < 0.18f * speedFactor) {
                            fireworkColor = SEVEN_COLORS.random()
                            fireworkIntensity = 1f
                        } else {
                            fireworkIntensity = (fireworkIntensity * (0.86f - speedFactor * 0.04f).coerceIn(0.68f, 0.90f)).coerceAtLeast(0.06f)
                        }
                        Frame(fireworkColor.first, fireworkColor.second, fireworkColor.third, fireworkIntensity)
                    }

                    SoftwareEffect.ZENGGE_CHRISTMAS -> {
                        val c = blendList(
                            tick * 0.013f * speedFactor,
                            listOf(Triple(230, 28, 36), Triple(16, 185, 84), Triple(255, 198, 42))
                        )
                        val bRel = 0.72f + ((sin(tick * 0.07 * speedFactor) + 1.0) * 0.14).toFloat()
                        Frame(c.first, c.second, c.third, bRel)
                    }

                    SoftwareEffect.ZENGGE_HALLOWEEN -> {
                        val c = blendList(
                            tick * 0.012f * speedFactor,
                            listOf(Triple(255, 98, 0), Triple(128, 22, 210), Triple(255, 152, 0), Triple(72, 12, 128))
                        )
                        val bRel = 0.50f + ((sin(tick * 0.09 * speedFactor) + 1.0) * 0.25).toFloat()
                        Frame(c.first, c.second, c.third, bRel)
                    }

                    SoftwareEffect.ZENGGE_PARTY_DJ -> {
                        val div = (4f / speedFactor).toInt().coerceAtLeast(1)
                        val idx = ((tick / div) * 3) % SEVEN_COLORS.size
                        val c = SEVEN_COLORS[idx]
                        val pulse = if (tick % div == 0) 1f else 0.38f
                        Frame(c.first, c.second, c.third, pulse)
                    }

                    SoftwareEffect.ZENGGE_FLOWING_WATER -> {
                        val c = blendList(
                            tick * 0.016f * speedFactor,
                            listOf(Triple(0, 145, 255), Triple(0, 232, 255), Triple(160, 248, 255), Triple(0, 196, 228))
                        )
                        val bRel = 0.56f + ((sin(tick * 0.12 * speedFactor) + 1.0) * 0.22).toFloat()
                        Frame(c.first, c.second, c.third, bRel)
                    }
                }

                val targetBrightness = (maxBright * frame.relBright).toInt().coerceIn(2, 100)
                if (bleManager.state.value.isConnected) {
                    bleManager.setColorAndBrightnessFast(frame.r, frame.g, frame.b, targetBrightness)
                }

                tick++
                delay(stepDelayMs)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _activeEffect.value = null
        _activeCustomEffectId.value = null
        _activeStripPlayback.value = false
    }

    private fun gradualFrame(r: Int, g: Int, b: Int, tick: Int, speedFactor: Float): Frame {
        val wave = ((sin(tick * 0.09 * speedFactor) + 1.0) * 0.5).toFloat()
        return Frame(r, g, b, 0.08f + wave * 0.92f)
    }

    private fun blendList(t: Float, colors: List<Triple<Int, Int, Int>>): Triple<Int, Int, Int> {
        val n = colors.size
        if (n == 0) return Triple(0, 229, 255)
        if (n == 1) return colors[0]
        val wrapped = ((t % 1f) + 1f) % 1f
        val scaled = wrapped * n
        val idx = scaled.toInt() % n
        val next = (idx + 1) % n
        val f = scaled - scaled.toInt()
        val a = colors[idx]
        val b = colors[next]
        return Triple(
            (a.first + (b.first - a.first) * f).toInt().coerceIn(0, 255),
            (a.second + (b.second - a.second) * f).toInt().coerceIn(0, 255),
            (a.third + (b.third - a.third) * f).toInt().coerceIn(0, 255)
        )
    }

    private fun hsvToRgb(hue: Float, sat: Float, value: Float): Triple<Int, Int, Int> {
        val c = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
        return Triple(AndroidColor.red(c), AndroidColor.green(c), AndroidColor.blue(c))
    }

    private data class Frame(val r: Int, val g: Int, val b: Int, val relBright: Float)

    companion object {
        private val SEVEN_COLORS = listOf(
            Triple(255, 0, 0),
            Triple(255, 140, 0),
            Triple(255, 235, 0),
            Triple(0, 255, 64),
            Triple(0, 229, 255),
            Triple(48, 88, 255),
            Triple(186, 0, 255)
        )
    }
}
