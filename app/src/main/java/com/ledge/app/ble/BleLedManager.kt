package com.ledge.app.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import com.ledge.app.data.LedgePreferences
import com.ledge.app.protocol.MelkProtocol
import com.ledge.app.protocol.RgbOrder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING
}

data class ScannedLedDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val isLikelyLed: Boolean
)

data class BleState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val connectedAddress: String? = null,
    val connectedName: String? = null,
    val rssi: Int? = null,
    val isScanning: Boolean = false,
    val scannedDevices: List<ScannedLedDevice> = emptyList(),
    val isPowerOn: Boolean = true,
    val currentR: Int = 0,
    val currentG: Int = 229,
    val currentB: Int = 255,
    val brightness: Int = 85,
    val speed: Int = 60,
    val rgbOrder: RgbOrder = RgbOrder.RGB,
    val lastError: String? = null,
    val lastCommandHex: String? = null,
    val txCount: Long = 0L,
    val detectedLedCount: Int? = null,
    val ledCountDetectionNote: String? = null,
    val isAnimationFrozen: Boolean = false,
    val activeSymphonyModeId: Int? = null
) {
    val isConnected: Boolean get() = connectionStatus == ConnectionStatus.CONNECTED
}

@SuppressLint("MissingPermission")
class BleLedManager(
    private val context: Context,
    private val preferences: LedgePreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(
        BleState(
            connectedAddress = preferences.lastDeviceAddress,
            connectedName = preferences.lastDeviceName,
            rgbOrder = preferences.rgbOrder
        )
    )
    val state: StateFlow<BleState> = _state.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var userInitiatedDisconnect = false
    private var reconnectJob: Job? = null
    private var rssiJob: Job? = null
    private var scanTimeoutJob: Job? = null
    private val discoveredMap = ConcurrentHashMap<String, ScannedLedDevice>()

    @Volatile
    private var pendingWrite: CompletableDeferred<Unit>? = null

    // Priority queue for discrete commands (power, effects, brightness, calibration)
    private val priorityChannel = Channel<ByteArray>(capacity = 32)
    // Conflated slot for rapid color updates (color wheel drag, music sync, software effects)
    private val fastColorChannel = Channel<ByteArray>(capacity = Channel.CONFLATED)

    init {
        startSenderLoop()
    }

    private fun startSenderLoop() {
        scope.launch {
            var lastWriteTime = 0L
            while (isActive) {
                var packet = priorityChannel.tryReceive().getOrNull()
                if (packet == null) {
                    packet = fastColorChannel.tryReceive().getOrNull()
                }
                if (packet == null) {
                    delay(12L)
                    continue
                }
                val elapsed = System.currentTimeMillis() - lastWriteTime
                val minGap = 75L
                if (elapsed < minGap) {
                    delay(minGap - elapsed)
                }
                writeRawNow(packet)
                lastWriteTime = System.currentTimeMillis()
            }
        }
    }

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    fun startScan(timeoutMs: Long = 10_000L) {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            _state.update { it.copy(lastError = "Bluetooth kapalı. Lütfen Bluetooth'u açın.") }
            return
        }
        val scanner = btAdapter.bluetoothLeScanner ?: run {
            _state.update { it.copy(lastError = "BLE tarayıcı kullanılamıyor.") }
            return
        }

        stopScan()
        discoveredMap.clear()
        _state.update { it.copy(isScanning = true, scannedDevices = emptyList(), lastError = null) }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, scanCallback)
        }.onFailure { err ->
            _state.update {
                it.copy(isScanning = false, lastError = "Tarama başlatılamadı: ${err.message}")
            }
            return
        }

        scanTimeoutJob = scope.launch {
            delay(timeoutMs)
            stopScan()
        }
    }

    fun stopScan() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        runCatching {
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        }
        _state.update { it.copy(isScanning = false) }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val name = result.scanRecord?.deviceName ?: device.name ?: "Bilinmeyen Cihaz"
            val uuids = result.scanRecord?.serviceUuids?.map { it.uuid.toString() }.orEmpty()
            val likelyLed = MelkProtocol.isLikelyLedDevice(name, uuids)

            discoveredMap[address] = ScannedLedDevice(
                address = address,
                name = name,
                rssi = result.rssi,
                isLikelyLed = likelyLed
            )

            val sorted = discoveredMap.values.sortedWith(
                compareByDescending<ScannedLedDevice> { it.isLikelyLed }
                    .thenByDescending { it.rssi }
            )
            _state.update { it.copy(scannedDevices = sorted) }
        }

        override fun onScanFailed(errorCode: Int) {
            _state.update {
                it.copy(isScanning = false, lastError = "BLE tarama hatası ($errorCode)")
            }
        }
    }

    fun connect(address: String, name: String? = null) {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            _state.update { it.copy(lastError = "Bluetooth kapalı.") }
            return
        }
        stopScan()
        reconnectJob?.cancel()
        userInitiatedDisconnect = false

        val device = runCatching { btAdapter.getRemoteDevice(address) }.getOrNull() ?: run {
            _state.update { it.copy(lastError = "Geçersiz cihaz adresi.") }
            return
        }

        closeGattOnly()
        val displayName = name ?: device.name ?: preferences.lastDeviceName ?: "MELK-OA10"
        _state.update {
            it.copy(
                connectionStatus = ConnectionStatus.CONNECTING,
                connectedAddress = address,
                connectedName = displayName,
                lastError = null
            )
        }

        gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun autoConnectLastDevice() {
        if (!preferences.autoReconnect) return
        val address = preferences.lastDeviceAddress ?: return
        if (_state.value.connectionStatus != ConnectionStatus.DISCONNECTED) return
        connect(address, preferences.lastDeviceName)
    }

    fun disconnect() {
        userInitiatedDisconnect = true
        reconnectJob?.cancel()
        rssiJob?.cancel()
        closeGattOnly()
        _state.update {
            it.copy(
                connectionStatus = ConnectionStatus.DISCONNECTED,
                rssi = null,
                lastError = null
            )
        }
    }

    private fun closeGattOnly() {
        rssiJob?.cancel()
        writeChar = null
        pendingWrite?.complete(Unit)
        pendingWrite = null
        runCatching {
            gatt?.disconnect()
            gatt?.close()
        }
        gatt = null
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _state.update { it.copy(lastError = null) }
                    gatt.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    rssiJob?.cancel()
                    writeChar = null
                    pendingWrite?.complete(Unit)
                    pendingWrite = null
                    runCatching { gatt.close() }
                    this@BleLedManager.gatt = null

                    if (!userInitiatedDisconnect && preferences.autoReconnect && _state.value.connectedAddress != null) {
                        _state.update { it.copy(connectionStatus = ConnectionStatus.RECONNECTING, rssi = null) }
                        scheduleReconnect()
                    } else {
                        _state.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED, rssi = null) }
                    }
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.DISCONNECTED,
                        lastError = "Servisler okunamadı ($status)"
                    )
                }
                return
            }

            val service = gatt.getService(MelkProtocol.SERVICE_UUID)
            val characteristic = service?.getCharacteristic(MelkProtocol.WRITE_CHAR_UUID)
            if (characteristic == null) {
                _state.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.DISCONNECTED,
                        lastError = "Bu cihazda FFF0/FFF3 LED servisi bulunamadı."
                    )
                }
                disconnect()
                return
            }

            writeChar = characteristic
            preferences.lastDeviceAddress = gatt.device.address
            val finalName = _state.value.connectedName ?: gatt.device.name ?: "MELK-OA10"
            preferences.lastDeviceName = finalName

            // NOTE: Intentionally NOT subscribing to fff4 (MELK-OA10 drops connection on some stacks).
            _state.update {
                it.copy(
                    connectionStatus = ConnectionStatus.CONNECTED,
                    connectedAddress = gatt.device.address,
                    connectedName = finalName,
                    lastError = null
                )
            }
            startRssiPolling(gatt)
            probeTotalLedCount()
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            handleCharacteristicRead(characteristic, value, status)
        }

        @Suppress("DEPRECATION")
        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            handleCharacteristicRead(characteristic, characteristic.value ?: ByteArray(0), status)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            pendingWrite?.complete(Unit)
        }

        override fun onReadRemoteRssi(gatt: BluetoothGatt, rssi: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                _state.update { it.copy(rssi = rssi) }
            }
        }
    }

    private fun handleCharacteristicRead(
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
        status: Int
    ) {
        if (characteristic.uuid != MelkProtocol.WRITE_CHAR_UUID) return
        if (status != BluetoothGatt.GATT_SUCCESS) {
            _state.update {
                it.copy(
                    detectedLedCount = null,
                    ledCountDetectionNote = "Kontrolcü LED sayısını bildirmedi. Aşağıdan şerit LED sayını 1 kez seç; tam bölenler otomatik listelenir."
                )
            }
            return
        }
        val parsed = MelkProtocol.parseReportedLedCount(value)
        if (parsed != null) {
            _state.update {
                it.copy(
                    detectedLedCount = parsed,
                    ledCountDetectionNote = "Kontrolcüden algılandı: $parsed LED"
                )
            }
        } else {
            _state.update {
                it.copy(
                    detectedLedCount = null,
                    ledCountDetectionNote = "3 telli adreslenebilir şeritler ve MELK-OA10 kontrolcüsü fiziksel LED sayısını BLE'den raporlamıyor. Toplam LED sayını aşağıdan 1 kez gir; tüm tam bölenler otomatik listelenir."
                )
            }
        }
    }

    fun probeTotalLedCount() {
        val activeGatt = gatt
        val characteristic = writeChar
        if (activeGatt == null || characteristic == null || !_state.value.isConnected) {
            _state.update {
                it.copy(
                    detectedLedCount = null,
                    ledCountDetectionNote = "Cihaz bağlı değil. Şerit bağlı olsa da 3 telli adreslenebilir şeritler ve MELK-OA10 LED sayısını BLE'den raporlamadığı için aşağıdan 1 kez girebilirsin."
                )
            }
            return
        }
        val canRead = (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0
        if (!canRead) {
            _state.update {
                it.copy(
                    detectedLedCount = null,
                    ledCountDetectionNote = "3 telli adreslenebilir şeritler ve MELK-OA10 kontrolcüsü fiziksel LED sayısını BLE'den raporlamıyor. Toplam LED sayını aşağıdan 1 kez gir; tüm tam bölenler otomatik listelenir."
                )
            }
            return
        }
        val started = runCatching { activeGatt.readCharacteristic(characteristic) }.getOrDefault(false)
        if (!started) {
            _state.update {
                it.copy(
                    ledCountDetectionNote = "LED sayısı okunamadı (BLE meşgul). Toplam LED sayını aşağıdan manuel girebilirsin."
                )
            }
        }
    }

    private fun startRssiPolling(activeGatt: BluetoothGatt) {
        rssiJob?.cancel()
        rssiJob = scope.launch {
            while (isActive && gatt === activeGatt) {
                runCatching { activeGatt.readRemoteRssi() }
                delay(4_000L)
            }
        }
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        val address = _state.value.connectedAddress ?: return
        val name = _state.value.connectedName
        reconnectJob = scope.launch {
            var attempt = 0
            while (isActive && !userInitiatedDisconnect && attempt < 6) {
                val waitMs = (2_000L * (attempt + 1)).coerceAtMost(10_000L)
                delay(waitMs)
                if (_state.value.isConnected || userInitiatedDisconnect) break
                attempt++
                connect(address, name)
                delay(4_500L)
                if (_state.value.isConnected) break
            }
            if (!_state.value.isConnected && !userInitiatedDisconnect) {
                _state.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.DISCONNECTED,
                        lastError = "Bağlantı koptu. Şeridin açık olduğundan emin olun."
                    )
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun attemptCharacteristicWrite(
        activeGatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        payload: ByteArray,
        writeType: Int
    ): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val res = activeGatt.writeCharacteristic(characteristic, payload, writeType)
                res == BluetoothStatusCodes.SUCCESS
            } else {
                characteristic.writeType = writeType
                characteristic.value = payload
                activeGatt.writeCharacteristic(characteristic)
            }
        }.getOrDefault(false)
    }

    private suspend fun writeRawNow(payload: ByteArray) {
        val activeGatt = gatt ?: return
        val characteristic = writeChar ?: return
        val supportsNoResponse =
            (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
        val writeType = if (supportsNoResponse) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        val done = CompletableDeferred<Unit>()
        pendingWrite = done

        var started = attemptCharacteristicWrite(activeGatt, characteristic, payload, writeType)
        if (!started) {
            // Android GATT mDeviceBusy can briefly reject rapid writes; retry once after short pause
            delay(25L)
            started = attemptCharacteristicWrite(activeGatt, characteristic, payload, writeType)
        }

        if (started) {
            // Wait for onCharacteristicWrite callback (with safety timeout so loop never deadlocks)
            withTimeoutOrNull(120L) { done.await() }
            _state.update {
                it.copy(
                    lastCommandHex = MelkProtocol.toHexString(payload),
                    txCount = it.txCount + 1L
                )
            }
        }
        if (pendingWrite === done) {
            pendingWrite = null
        }
    }

    private fun enqueuePriority(payload: ByteArray) {
        priorityChannel.trySend(payload)
    }

    private fun enqueueFast(payload: ByteArray) {
        fastColorChannel.trySend(payload)
    }

    fun clearError() {
        _state.update { it.copy(lastError = null) }
    }

    fun setPower(on: Boolean) {
        _state.update {
            if (!on) it.copy(isPowerOn = false, isAnimationFrozen = false, activeSymphonyModeId = null)
            else it.copy(isPowerOn = true)
        }
        enqueuePriority(if (on) MelkProtocol.powerOn() else MelkProtocol.powerOff())
    }

    fun togglePower(): Boolean {
        val next = !_state.value.isPowerOn
        setPower(next)
        return next
    }

    fun setColor(r: Int, g: Int, b: Int, fast: Boolean = true) {
        val rr = r.coerceIn(0, 255)
        val gg = g.coerceIn(0, 255)
        val bb = b.coerceIn(0, 255)
        val order = _state.value.rgbOrder
        _state.update {
            it.copy(
                currentR = rr,
                currentG = gg,
                currentB = bb,
                isPowerOn = true,
                isAnimationFrozen = false,
                activeSymphonyModeId = null
            )
        }
        val packet = MelkProtocol.setRgb(rr, gg, bb, order)
        if (fast) enqueueFast(packet) else enqueuePriority(packet)
    }

    fun setBrightness(percent: Int, fast: Boolean = false) {
        val p = percent.coerceIn(0, 100)
        _state.update { it.copy(brightness = p) }
        val packet = MelkProtocol.setBrightness(p)
        if (fast) enqueueFast(packet) else enqueuePriority(packet)
    }

    /**
     * Raises hardware dimmer to 100% without overwriting the user's UI brightness slider,
     * so software/custom effects can smoothly pre-scale RGB relative to the user's chosen brightness.
     */
    fun ensureFullHardwareBrightness() {
        enqueuePriority(MelkProtocol.setBrightness(100))
    }

    fun setColorAndBrightnessFast(r: Int, g: Int, b: Int, brightnessPercent: Int) {
        val rr = r.coerceIn(0, 255)
        val gg = g.coerceIn(0, 255)
        val bb = b.coerceIn(0, 255)
        val clampedBright = brightnessPercent.coerceIn(0, 100)
        val scale = if (clampedBright == 0) 0f else clampedBright / 100f
        // Pre-scale RGB directly for silky single-packet music/effect frames!
        var sr = (rr * scale).toInt().coerceIn(0, 255)
        var sg = (gg * scale).toInt().coerceIn(0, 255)
        var sb = (bb * scale).toInt().coerceIn(0, 255)
        if (clampedBright > 0 && sr == 0 && sg == 0 && sb == 0) {
            val maxC = maxOf(rr, gg, bb).coerceAtLeast(1)
            sr = if (rr == maxC) 2 else 0
            sg = if (gg == maxC) 2 else 0
            sb = if (bb == maxC) 2 else 0
        }
        _state.update {
            it.copy(currentR = rr, currentG = gg, currentB = bb, isPowerOn = true)
        }
        enqueueFast(MelkProtocol.setRgb(sr, sg, sb, _state.value.rgbOrder))
    }

    fun setHardwareEffect(modeId: Int, subType: Int = 0x03) {
        _state.update {
            it.copy(isPowerOn = true, isAnimationFrozen = false, activeSymphonyModeId = null)
        }
        enqueuePriority(MelkProtocol.setEffect(modeId, subType))
    }

    fun setSymphonyMode(modeId: Int) {
        val m = modeId.coerceIn(0, 212)
        _state.update {
            it.copy(isPowerOn = true, isAnimationFrozen = false, activeSymphonyModeId = m)
        }
        enqueuePriority(MelkProtocol.setSymphonyMode(m))
    }

    fun toggleFreezeAnimation() {
        val freeze = !_state.value.isAnimationFrozen
        _state.update { it.copy(isAnimationFrozen = freeze) }
        if (freeze) {
            enqueuePriority(MelkProtocol.freezeAnimation())
        } else {
            enqueuePriority(MelkProtocol.setSpeed(_state.value.speed))
        }
    }

    fun setSpeed(percent: Int) {
        val p = percent.coerceIn(0, 100)
        _state.update { it.copy(speed = p, isAnimationFrozen = false) }
        enqueuePriority(MelkProtocol.setSpeed(p))
    }

    fun setExternalMic(enabled: Boolean) {
        enqueuePriority(MelkProtocol.setExternalMic(enabled))
    }

    fun setExternalMicSensitivity(percent: Int) {
        enqueuePriority(MelkProtocol.setExternalMicSensitivity(percent))
    }

    fun setRgbOrder(order: RgbOrder) {
        preferences.rgbOrder = order
        _state.update { it.copy(rgbOrder = order) }
        val s = _state.value
        if (s.isConnected && s.isPowerOn) {
            enqueuePriority(MelkProtocol.setRgb(s.currentR, s.currentG, s.currentB, order))
        }
    }

    fun runRgbTestSequence() {
        scope.launch {
            if (!_state.value.isConnected) return@launch
            enqueuePriority(MelkProtocol.powerOn())
            enqueuePriority(MelkProtocol.setBrightness(100))
            delay(150)
            setColor(255, 0, 0, fast = false)
            delay(900)
            setColor(0, 255, 0, fast = false)
            delay(900)
            setColor(0, 0, 255, fast = false)
            delay(900)
            setColor(0, 229, 255, fast = false)
        }
    }
}
