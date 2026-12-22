package com.ledge.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import com.ledge.app.LedgeApplication
import com.ledge.app.audio.AudioCaptureService
import com.ledge.app.audio.AudioSource
import com.ledge.app.audio.MusicMode
import com.ledge.app.audio.MusicUiState
import com.ledge.app.ble.BleState
import com.ledge.app.data.CustomEffect
import com.ledge.app.data.CustomEffectStyle
import com.ledge.app.data.LedScene
import com.ledge.app.data.LedgePreferences
import com.ledge.app.effects.SoftwareEffect
import com.ledge.app.effects.TimerState
import com.ledge.app.media.NowPlayingInfo
import com.ledge.app.media.NowPlayingState
import com.ledge.app.protocol.BoxSwatch
import com.ledge.app.protocol.HardwareEffect
import com.ledge.app.protocol.MelkProtocol
import com.ledge.app.protocol.RgbOrder
import com.ledge.app.updater.UpdateState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class LedgeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LedgeApplication
    val preferences = app.preferences
    val bleManager = app.bleManager
    val musicEngine = app.musicEngine
    val softwareEffectEngine = app.softwareEffectEngine
    val timerController = app.timerController
    val appUpdater = app.appUpdater

    val bleState: StateFlow<BleState> = bleManager.state
    val musicState: StateFlow<MusicUiState> = musicEngine.state
    val nowPlaying: StateFlow<NowPlayingInfo> = NowPlayingState.state
    val activeSoftwareEffect: StateFlow<SoftwareEffect?> = softwareEffectEngine.activeEffect
    val activeCustomEffectId: StateFlow<String?> = softwareEffectEngine.activeCustomEffectId
    val activeStripPlayback: StateFlow<Boolean> = softwareEffectEngine.activeStripPlayback
    val timerState: StateFlow<TimerState> = timerController.state
    val updateState: StateFlow<UpdateState> = appUpdater.state

    private val _scenes = MutableStateFlow(
        LedgePreferences.builtInScenes + preferences.loadCustomScenes()
    )
    val scenes: StateFlow<List<LedScene>> = _scenes.asStateFlow()

    private val _customEffects = MutableStateFlow(preferences.loadCustomEffects())
    val customEffects: StateFlow<List<CustomEffect>> = _customEffects.asStateFlow()

    private val _stripPixels = MutableStateFlow(preferences.loadStripPixels(16))
    val stripPixels: StateFlow<List<Int>> = _stripPixels.asStateFlow()

    private val _favoriteEffectKeys = MutableStateFlow(preferences.favoriteEffectKeys)
    val favoriteEffectKeys: StateFlow<Set<String>> = _favoriteEffectKeys.asStateFlow()

    private val _activeHardwareEffectKey = MutableStateFlow<String?>(null)
    val activeHardwareEffectKey: StateFlow<String?> = _activeHardwareEffectKey.asStateFlow()

    private val _autoReconnect = MutableStateFlow(preferences.autoReconnect)
    val autoReconnect: StateFlow<Boolean> = _autoReconnect.asStateFlow()

    fun tryAutoConnect() {
        bleManager.autoConnectLastDevice()
    }

    fun startScan() = bleManager.startScan()
    fun stopScan() = bleManager.stopScan()
    fun connectDevice(address: String, name: String) = bleManager.connect(address, name)
    fun disconnectDevice() = bleManager.disconnect()
    fun clearBleError() = bleManager.clearError()

    fun setAutoReconnect(enabled: Boolean) {
        preferences.autoReconnect = enabled
        _autoReconnect.value = enabled
    }

    fun togglePower() {
        if (bleManager.state.value.isPowerOn) {
            stopAllDynamicModes()
            bleManager.setPower(false)
        } else {
            bleManager.setPower(true)
        }
    }

    fun setColor(r: Int, g: Int, b: Int, fast: Boolean = true) {
        stopAllDynamicModes()
        bleManager.setColor(r, g, b, fast = fast)
    }

    fun setKelvin(kelvin: Int) {
        val (r, g, b) = MelkProtocol.kelvinToRgb(kelvin)
        setColor(r, g, b, fast = true)
    }

    fun setBrightness(percent: Int) {
        bleManager.setBrightness(percent, fast = true)
    }

    fun setSpeed(percent: Int) {
        bleManager.setSpeed(percent)
    }

    fun applyScene(scene: LedScene) {
        stopAllDynamicModes()
        bleManager.setPower(true)
        bleManager.setColor(scene.r, scene.g, scene.b, fast = false)
        bleManager.setBrightness(scene.brightness, fast = false)
    }

    fun saveCurrentAsScene(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val s = bleManager.state.value
        val newScene = LedScene(
            id = "custom_${UUID.randomUUID()}",
            name = trimmed,
            r = s.currentR,
            g = s.currentG,
            b = s.currentB,
            brightness = s.brightness,
            isCustom = true
        )
        val updated = _scenes.value + newScene
        _scenes.value = updated
        preferences.saveCustomScenes(updated)
    }

    fun deleteCustomScene(sceneId: String) {
        val updated = _scenes.value.filterNot { it.id == sceneId && it.isCustom }
        _scenes.value = updated
        preferences.saveCustomScenes(updated)
    }

    fun startSoftwareEffect(effect: SoftwareEffect) {
        stopMusicSync()
        _activeHardwareEffectKey.value = null
        softwareEffectEngine.start(effect)
    }

    fun stopSoftwareEffect() {
        softwareEffectEngine.stop()
    }

    fun startCustomEffect(effect: CustomEffect) {
        stopMusicSync()
        _activeHardwareEffectKey.value = null
        softwareEffectEngine.startCustomEffect(effect)
    }

    fun previewCustomEffect(colors: List<Int>, style: CustomEffectStyle) {
        stopMusicSync()
        _activeHardwareEffectKey.value = null
        softwareEffectEngine.startCustomEffect(
            CustomEffect(id = "__preview__", name = "Önizleme", colors = colors, style = style)
        )
    }

    fun saveCustomEffect(name: String, colors: List<Int>, style: CustomEffectStyle) {
        if (colors.size < 2) return
        val newEf = CustomEffect(
            id = "ce_${UUID.randomUUID()}",
            name = name.trim().ifEmpty { "Özel Efekt" },
            colors = colors,
            style = style
        )
        val updated = _customEffects.value + newEf
        _customEffects.value = updated
        preferences.saveCustomEffects(updated)
    }

    fun deleteCustomEffect(id: String) {
        if (activeCustomEffectId.value == id) softwareEffectEngine.stop()
        val updated = _customEffects.value.filterNot { it.id == id }
        _customEffects.value = updated
        preferences.saveCustomEffects(updated)
    }

    fun setStripPixelCount(count: Int) {
        val clamped = count.coerceIn(4, 60)
        val current = _stripPixels.value
        val resized = List(clamped) { idx ->
            current.getOrElse(idx) { current.lastOrNull() ?: 0xFF00E5FF.toInt() }
        }
        _stripPixels.value = resized
        preferences.saveStripPixels(resized)
    }

    fun paintStripPixel(index: Int, swatch: BoxSwatch) {
        val list = _stripPixels.value.toMutableList()
        if (index !in list.indices) return
        list[index] = swatch.colorInt
        _stripPixels.value = list
        preferences.saveStripPixels(list)
        if (!activeStripPlayback.value && bleManager.state.value.isConnected) {
            if (swatch.isOff) {
                bleManager.setColorAndBrightnessFast(0, 0, 0, 0)
            } else {
                bleManager.setColor(swatch.r, swatch.g, swatch.b, fast = true)
            }
        }
    }

    fun fillStripPixels(swatch: BoxSwatch) {
        val list = List(_stripPixels.value.size) { swatch.colorInt }
        _stripPixels.value = list
        preferences.saveStripPixels(list)
        if (bleManager.state.value.isConnected) {
            stopAllDynamicModes()
            if (swatch.isOff) bleManager.setPower(false)
            else bleManager.setColor(swatch.r, swatch.g, swatch.b, fast = false)
        }
    }

    fun clearStripPixels() {
        val list = List(_stripPixels.value.size) { 0xFF000000.toInt() }
        _stripPixels.value = list
        preferences.saveStripPixels(list)
        softwareEffectEngine.stop()
    }

    fun toggleStripPlayback(smooth: Boolean) {
        if (activeStripPlayback.value) {
            softwareEffectEngine.stop()
        } else {
            stopMusicSync()
            _activeHardwareEffectKey.value = null
            softwareEffectEngine.startStripSequence(_stripPixels.value, smooth = smooth)
        }
    }

    fun triggerHardwareEffect(modeId: Int, subType: Int) {
        stopMusicSync()
        softwareEffectEngine.stop()
        _activeHardwareEffectKey.value = "$subType:$modeId"
        bleManager.setHardwareEffect(modeId, subType)
    }

    fun toggleFavoriteEffect(effect: HardwareEffect) {
        val current = _favoriteEffectKeys.value.toMutableSet()
        if (!current.add(effect.key)) {
            current.remove(effect.key)
        }
        _favoriteEffectKeys.value = current
        preferences.favoriteEffectKeys = current
    }

    fun setMusicSource(source: AudioSource) = musicEngine.setSource(source)
    fun setMusicMode(mode: MusicMode) = musicEngine.setMode(mode)
    fun setMusicPalette(paletteId: String) = musicEngine.setPalette(paletteId)
    fun setMusicSensitivity(value: Float) = musicEngine.setSensitivity(value)
    fun setMusicSmoothing(value: Float) = musicEngine.setSmoothing(value)
    fun setMusicMinBrightness(percent: Int) = musicEngine.setMinBrightness(percent)
    fun setHardwareMic(enabled: Boolean) {
        if (enabled) {
            stopMusicSync()
            softwareEffectEngine.stop()
        }
        musicEngine.setHardwareMic(enabled)
    }
    fun setHardwareMicSensitivity(percent: Int) = musicEngine.setHardwareMicSensitivity(percent)

    fun startDirectMixSync() {
        _activeHardwareEffectKey.value = null
        AudioCaptureService.startDirectMix(getApplication())
    }

    fun startSystemAudioSync(resultCode: Int, data: Intent) {
        _activeHardwareEffectKey.value = null
        AudioCaptureService.startSystem(getApplication(), resultCode, data)
    }

    fun startMicAudioSync() {
        _activeHardwareEffectKey.value = null
        AudioCaptureService.startMic(getApplication())
    }

    fun checkForUpdates(silent: Boolean = false) = appUpdater.checkForUpdate(silent = silent)
    fun downloadAndInstallUpdate(activityContext: Context) = appUpdater.downloadAndInstall(activityContext)
    fun installReadyUpdate(activityContext: Context) = appUpdater.installExisting(activityContext)
    fun saveGithubToken(token: String) {
        preferences.githubToken = token
    }

    fun stopMusicSync() {
        if (musicEngine.state.value.isActive) {
            AudioCaptureService.stop(getApplication())
        }
    }

    fun startSleepFade(minutes: Int) = timerController.startSleepFade(minutes)
    fun startSunriseFade(minutes: Int) {
        stopAllDynamicModes()
        timerController.startSunriseFade(minutes)
    }
    fun cancelTimer() = timerController.cancel()

    fun setRgbOrder(order: RgbOrder) = bleManager.setRgbOrder(order)
    fun runRgbTest() {
        stopAllDynamicModes()
        bleManager.runRgbTestSequence()
    }

    private fun stopAllDynamicModes() {
        softwareEffectEngine.stop()
        _activeHardwareEffectKey.value = null
        stopMusicSync()
    }
}
