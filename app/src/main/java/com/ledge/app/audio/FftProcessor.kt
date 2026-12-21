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
    val isBeat: Boolean
)

/**
 * Pure Kotlin Radix-2 Cooley-Tukey FFT processor with Hann windowing,
 * logarithmic spectrum binning (16 bars), and adaptive rolling-average beat detection.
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

    private val bassHistory = FloatArray(28)
    private var historyIndex = 0
    private var historyCount = 0
    private var lastBeatMs = 0L

    private var smoothBass = 0f
    private var smoothMid = 0f
    private var smoothTreble = 0f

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

        // Gain scaled by user sensitivity (0.1 .. 1.0)
        val gain = 0.85f + sensitivity.coerceIn(0.1f, 1f) * 3.8f

        val rawBass = bandAverage(35.0, 180.0) * gain * 1.15f
        val rawMid = bandAverage(180.0, 2200.0) * gain * 1.75f
        val rawTreble = bandAverage(2200.0, 12000.0) * gain * 2.9f

        // Perceptual compression for natural response across quiet & loud songs
        val cBass = compress(rawBass)
        val cMid = compress(rawMid)
        val cTreble = compress(rawTreble)

        // Asymmetric smoothing: snappy attack, smooth decay
        smoothBass = if (cBass > smoothBass) smoothBass * 0.25f + cBass * 0.75f else smoothBass * 0.72f + cBass * 0.28f
        smoothMid = if (cMid > smoothMid) smoothMid * 0.35f + cMid * 0.65f else smoothMid * 0.78f + cMid * 0.22f
        smoothTreble = if (cTreble > smoothTreble) smoothTreble * 0.3f + cTreble * 0.7f else smoothTreble * 0.8f + cTreble * 0.2f

        val bars = List(16) { i ->
            var sum = 0.0
            var bins = 0
            for (b in barBins[i]) {
                sum += magnitudes[b]
                bins++
            }
            val tilt = 1.0f + (i / 15f) * 1.85f
            val v = (if (bins > 0) (sum / bins).toFloat() else 0f) * gain * tilt
            compress(v)
        }

        val energy = compress(rms * gain * 2.2f)

        // Adaptive beat detection on bass energy
        val avgBass = if (historyCount > 0) {
            var s = 0f
            for (i in 0 until historyCount) s += bassHistory[i]
            s / historyCount
        } else {
            0.15f
        }
        bassHistory[historyIndex] = rawBass
        historyIndex = (historyIndex + 1) % bassHistory.size
        if (historyCount < bassHistory.size) historyCount++

        val now = System.currentTimeMillis()
        val thresholdMultiplier = 1.62f - sensitivity.coerceIn(0.1f, 1f) * 0.42f // 1.58 .. 1.20
        val minFloor = 0.14f - sensitivity.coerceIn(0.1f, 1f) * 0.06f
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
            isBeat = isBeat
        )
    }

    private fun bandAverage(lowHz: Double, highHz: Double): Float {
        val lowBin = (lowHz * fftSize / sampleRate).toInt().coerceIn(1, fftSize / 2 - 2)
        val highBin = (highHz * fftSize / sampleRate).toInt().coerceIn(lowBin, fftSize / 2 - 1)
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
