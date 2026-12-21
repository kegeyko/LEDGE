package com.ledge.app.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class AudioFrame(
    val bars: List<Float>,
    val bass: Float,
    val mid: Float,
    val treble: Float,
    val energy: Float,
    val isBeat: Boolean,
    val signalLevel: Float
)

/**
 * Pure Kotlin Radix-2 Cooley-Tukey FFT processor with Hann windowing,
 * Automatic Gain Control (AGC), logarithmic 16-bar binning, adaptive beat detection,
 * and native Android Visualizer FFT byte decoding.
 */
class FftProcessor(
    private val sampleRate: Int = 44100,
    val fftSize: Int = 1024
) {
    private val window = DoubleArray(fftSize) { i ->
        0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))
    }
    private val real = DoubleArray(fftSize)
    private val imag = DoubleArray(fftSize)
    private val magnitudes = DoubleArray(fftSize / 2)

    private val bassHistory = FloatArray(26)
    private var historyIndex = 0
    private var historyCount = 0
    private var lastBeatMs = 0L

    private var smoothBass = 0f
    private var smoothMid = 0f
    private var smoothTreble = 0f

    // Fast-attack, slow-decay AGC peak tracker so both quiet mic & loud system audio pop
    private var agcPeak = 0.08f

    // Precompute logarithmic frequency bin boundaries (40 Hz .. 14 kHz) across 16 bars
    private val barBins: Array<IntRange> = Array(16) { bar ->
        val minFreq = 40.0
        val maxFreq = 14000.0
        val f0 = minFreq * (maxFreq / minFreq).pow(bar / 16.0)
        val f1 = minFreq * (maxFreq / minFreq).pow((bar + 1) / 16.0)
        val bin0 = (f0 * fftSize / sampleRate).toInt().coerceIn(1, fftSize / 2 - 2)
        val bin1 = (f1 * fftSize / sampleRate).toInt().coerceIn(bin0, fftSize / 2 - 1)
        bin0..bin1
    }

    fun process(pcm: ShortArray, length: Int, sensitivity: Float): AudioFrame {
        val count = length.coerceAtMost(fftSize)
        var sumSq = 0.0
        for (i in 0 until fftSize) {
            val sample = if (i < count) pcm[i] / 32768.0 else 0.0
            sumSq += sample * sample
            real[i] = sample * window[i]
            imag[i] = 0.0
        }
        val rms = sqrt(sumSq / count.coerceAtLeast(1)).toFloat()

        fft(real, imag)

        val half = fftSize / 2
        for (i in 0 until half) {
            magnitudes[i] = sqrt(real[i] * real[i] + imag[i] * imag[i]) / (fftSize * 0.25)
        }

        return buildFrame(rawSignal = rms, binCount = half, binScale = sampleRate.toDouble() / fftSize, sensitivity = sensitivity)
    }

    /**
     * Decodes Android Visualizer.OnDataCaptureListener FFT byte array (interleaved real/imag bytes).
     */
    fun processVisualizerFft(fftBytes: ByteArray, sensitivity: Float): AudioFrame {
        val n = fftBytes.size
        val bins = (n / 2).coerceAtMost(magnitudes.size)
        var total = 0.0
        magnitudes[0] = (fftBytes.getOrNull(0)?.toInt() ?: 0).let { kotlin.math.abs(it) / 128.0 }
        for (i in 1 until bins) {
            val r = fftBytes[i * 2].toDouble()
            val im = fftBytes[i * 2 + 1].toDouble()
            val mag = sqrt(r * r + im * im) / 128.0
            magnitudes[i] = mag
            total += mag
        }
        for (i in bins until magnitudes.size) {
            magnitudes[i] = 0.0
        }
        val avgSignal = (if (bins > 1) total / (bins - 1) else 0.0).toFloat()
        val effectiveRate = (sampleRate.toDouble() / n.coerceAtLeast(2))
        return buildFrame(rawSignal = avgSignal, binCount = bins, binScale = effectiveRate, sensitivity = sensitivity)
    }

    private fun buildFrame(
        rawSignal: Float,
        binCount: Int,
        binScale: Double,
        sensitivity: Float
    ): AudioFrame {
        // Noise gate so pure silence stays calm
        if (rawSignal < 0.0025f) {
            smoothBass *= 0.80f
            smoothMid *= 0.80f
            smoothTreble *= 0.80f
            return AudioFrame(
                bars = List(16) { 0f },
                bass = smoothBass,
                mid = smoothMid,
                treble = smoothTreble,
                energy = 0f,
                isBeat = false,
                signalLevel = 0f
            )
        }

        // Update AGC peak (fast attack, gentle decay)
        if (rawSignal > agcPeak) {
            agcPeak = agcPeak * 0.35f + rawSignal * 0.65f
        } else {
            agcPeak = (agcPeak * 0.990f).coerceAtLeast(0.015f)
        }

        val sens = sensitivity.coerceIn(0.1f, 1f)
        val agcGain = ((1.0f / agcPeak) * (0.45f + sens * 0.95f)).coerceIn(0.6f, 28f)

        val rawBass = bandAverage(35.0, 185.0, binCount, binScale) * agcGain * 1.15f
        val rawMid = bandAverage(185.0, 2200.0, binCount, binScale) * agcGain * 1.85f
        val rawTreble = bandAverage(2200.0, 12000.0, binCount, binScale) * agcGain * 3.1f

        val cBass = compress(rawBass)
        val cMid = compress(rawMid)
        val cTreble = compress(rawTreble)

        // Asymmetric smoothing: snappy attack, silky decay
        smoothBass = if (cBass > smoothBass) smoothBass * 0.2f + cBass * 0.8f else smoothBass * 0.70f + cBass * 0.30f
        smoothMid = if (cMid > smoothMid) smoothMid * 0.3f + cMid * 0.7f else smoothMid * 0.76f + cMid * 0.24f
        smoothTreble = if (cTreble > smoothTreble) smoothTreble * 0.25f + cTreble * 0.75f else smoothTreble * 0.78f + cTreble * 0.22f

        val bars = List(16) { i ->
            val minFreq = 40.0
            val maxFreq = 14000.0
            val f0 = minFreq * (maxFreq / minFreq).pow(i / 16.0)
            val f1 = minFreq * (maxFreq / minFreq).pow((i + 1) / 16.0)
            val b0 = (f0 / binScale).toInt().coerceIn(1, (binCount - 2).coerceAtLeast(1))
            val b1 = (f1 / binScale).toInt().coerceIn(b0, (binCount - 1).coerceAtLeast(b0))
            var sum = 0.0
            var cnt = 0
            for (b in b0..b1) {
                sum += magnitudes[b]
                cnt++
            }
            val tilt = 1.0f + (i / 15f) * 1.9f
            val v = (if (cnt > 0) (sum / cnt).toFloat() else 0f) * agcGain * tilt
            compress(v)
        }

        val energy = compress(rawSignal * agcGain * 1.1f)

        // Adaptive rolling beat detection on bass energy
        val avgBass = if (historyCount > 0) {
            var s = 0f
            for (i in 0 until historyCount) s += bassHistory[i]
            s / historyCount
        } else {
            0.2f
        }
        bassHistory[historyIndex] = rawBass
        historyIndex = (historyIndex + 1) % bassHistory.size
        if (historyCount < bassHistory.size) historyCount++

        val now = System.currentTimeMillis()
        val thresholdMultiplier = 1.48f - sens * 0.34f // 1.45 .. 1.14
        val minFloor = 0.22f - sens * 0.08f
        val isBeat = rawBass > minFloor &&
            rawBass > avgBass * thresholdMultiplier &&
            (now - lastBeatMs) > 140L

        if (isBeat) {
            lastBeatMs = now
        }

        return AudioFrame(
            bars = bars,
            bass = smoothBass,
            mid = smoothMid,
            treble = smoothTreble,
            energy = energy,
            isBeat = isBeat,
            signalLevel = (rawSignal / 0.05f).coerceIn(0f, 1f)
        )
    }

    private fun bandAverage(lowHz: Double, highHz: Double, binCount: Int, binScale: Double): Float {
        if (binCount <= 2) return 0f
        val lowBin = (lowHz / binScale).toInt().coerceIn(1, binCount - 2)
        val highBin = (highHz / binScale).toInt().coerceIn(lowBin, binCount - 1)
        var sum = 0.0
        var count = 0
        for (i in lowBin..highBin) {
            sum += magnitudes[i]
            count++
        }
        return if (count > 0) (sum / count).toFloat() else 0f
    }

    private fun compress(value: Float): Float {
        if (value <= 0.001f) return 0f
        return (ln(1.0 + value * 4.5) / ln(5.5)).toFloat().coerceIn(0f, 1f)
    }

    private fun fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wLenR = cos(angle)
            val wLenI = sin(angle)
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until len / 2) {
                    val uR = re[i + k]
                    val uI = im[i + k]
                    val vR = re[i + k + len / 2] * wR - im[i + k + len / 2] * wI
                    val vI = re[i + k + len / 2] * wI + im[i + k + len / 2] * wR
                    re[i + k] = uR + vR
                    im[i + k] = uI + vI
                    re[i + k + len / 2] = uR - vR
                    im[i + k + len / 2] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }
}
