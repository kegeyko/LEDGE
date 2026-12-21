package com.ledge.app.effects

import com.ledge.app.ble.BleLedManager
import com.ledge.app.protocol.MelkProtocol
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

enum class TimerMode(val label: String) {
    SLEEP_FADE("Uyku Kısılması"),
    SUNRISE_FADE("Gün Doğumu")
}

data class TimerState(
    val mode: TimerMode? = null,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0
) {
    val isActive: Boolean get() = mode != null && remainingSeconds > 0
}

class TimerController(
    private val bleManager: BleLedManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    fun startSleepFade(minutes: Int) {
        cancel()
        val total = (minutes.coerceIn(1, 180)) * 60
        val startBrightness = bleManager.state.value.brightness.coerceAtLeast(10)
        _state.value = TimerState(TimerMode.SLEEP_FADE, total, total)

        job = scope.launch {
            var remaining = total
            while (isActive && remaining > 0) {
                val fraction = remaining.toFloat() / total.toFloat()
                val nextBright = (startBrightness * fraction).toInt().coerceIn(1, 100)
                if (bleManager.state.value.isConnected) {
                    bleManager.setBrightness(nextBright, fast = false)
                }
                _state.value = TimerState(TimerMode.SLEEP_FADE, total, remaining)
                delay(1000L)
                remaining--
            }
            if (remaining <= 0) {
                bleManager.setPower(false)
                _state.value = TimerState()
            }
        }
    }

    fun startSunriseFade(minutes: Int) {
        cancel()
        val total = (minutes.coerceIn(1, 60)) * 60
        _state.value = TimerState(TimerMode.SUNRISE_FADE, total, total)
        bleManager.setPower(true)

        job = scope.launch {
            var elapsed = 0
            while (isActive && elapsed <= total) {
                val progress = elapsed.toFloat() / total.toFloat()
                val kelvin = (2000 + progress * 3500).toInt()
                val (r, g, b) = MelkProtocol.kelvinToRgb(kelvin)
                val bright = (5 + progress * 95).toInt().coerceIn(5, 100)
                if (bleManager.state.value.isConnected && elapsed % 2 == 0) {
                    bleManager.setColorAndBrightnessFast(r, g, b, bright)
                }
                _state.value = TimerState(TimerMode.SUNRISE_FADE, total, (total - elapsed).coerceAtLeast(0))
                delay(1000L)
                elapsed++
            }
            _state.value = TimerState()
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.value = TimerState()
    }
}
