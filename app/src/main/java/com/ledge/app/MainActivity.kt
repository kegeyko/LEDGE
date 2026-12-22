package com.ledge.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ledge.app.audio.AudioSource
import com.ledge.app.ble.ConnectionStatus
import com.ledge.app.ui.LedgeViewModel
import com.ledge.app.ui.components.EgeSignatureMark
import com.ledge.app.ui.components.SignatureShowcaseOverlay
import com.ledge.app.ui.screens.ColorScreen
import com.ledge.app.ui.screens.DeviceScannerSheet
import com.ledge.app.ui.screens.EffectsScreen
import com.ledge.app.ui.screens.MusicScreen
import com.ledge.app.ui.screens.SettingsScreen
import com.ledge.app.ui.screens.StripPainterScreen
import com.ledge.app.ui.theme.LedgeColors
import com.ledge.app.ui.theme.LedgeTheme
import com.ledge.app.updater.UpdateState

private enum class LedgeTab(val label: String, val icon: ImageVector) {
    COLOR("Renk", Icons.Rounded.ColorLens),
    STRIP("Şerit", Icons.Rounded.GridView),
    MUSIC("Müzik", Icons.Rounded.MusicNote),
    EFFECTS("Efekt", Icons.Rounded.AutoAwesome),
    SETTINGS("Ayar", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    private val viewModel: LedgeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LedgeAppRoot(viewModel)
        }
    }
}

@Composable
private fun LedgeAppRoot(viewModel: LedgeViewModel) {
    val context = LocalContext.current
    val bleState by viewModel.bleState.collectAsStateWithLifecycle()
    val musicState by viewModel.musicState.collectAsStateWithLifecycle()
    val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
    val scenes by viewModel.scenes.collectAsStateWithLifecycle()
    val customEffects by viewModel.customEffects.collectAsStateWithLifecycle()
    val totalStripLedCount by viewModel.totalStripLedCount.collectAsStateWithLifecycle()
    val stripPixels by viewModel.stripPixels.collectAsStateWithLifecycle()
    val activeSoftwareEffect by viewModel.activeSoftwareEffect.collectAsStateWithLifecycle()
    val activeCustomEffectId by viewModel.activeCustomEffectId.collectAsStateWithLifecycle()
    val activeStripPlayback by viewModel.activeStripPlayback.collectAsStateWithLifecycle()
    val effectPreviewFrame by viewModel.effectPreviewFrame.collectAsStateWithLifecycle()
    val activeHardwareKey by viewModel.activeHardwareEffectKey.collectAsStateWithLifecycle()
    val favoriteKeys by viewModel.favoriteEffectKeys.collectAsStateWithLifecycle()
    val autoReconnect by viewModel.autoReconnect.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showScanner by remember { mutableStateOf(false) }
    var showSignatureOverlay by remember { mutableStateOf(false) }

    // Play signature splash on first launch or after being away >= 30 minutes
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val cooldownMs = 30L * 60L * 1000L
        val observer = LifecycleEventObserver { _, event ->
            val now = System.currentTimeMillis()
            when (event) {
                Lifecycle.Event.ON_START -> {
                    val lastBg = viewModel.preferences.lastBackgroundTimeMs
                    if (lastBg == 0L || (now - lastBg) >= cooldownMs) {
                        showSignatureOverlay = true
                    }
                    // Mark active so config changes or quick resume won't retrigger
                    viewModel.preferences.lastBackgroundTimeMs = now
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.preferences.lastBackgroundTimeMs = now
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accentColor = LedgeColors.DefaultAccent

    val blePermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val btOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            grants[Manifest.permission.BLUETOOTH_SCAN] == true &&
                grants[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        }
        if (btOk) {
            viewModel.tryAutoConnect()
        }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            viewModel.startSystemAudioSync(result.resultCode, result.data!!)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            viewModel.musicEngine.setError("Ses izni verilmedi. Ayarlardan Mikrofon iznini açın.")
            return@rememberLauncherForActivityResult
        }
        when (viewModel.musicState.value.source) {
            AudioSource.DIRECT_MIX -> viewModel.startDirectMixSync()
            AudioSource.MICROPHONE -> viewModel.startMicAudioSync()
            AudioSource.SYSTEM_AUDIO -> {
                val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
            }
        }
    }

    LaunchedEffect(Unit) {
        val allGranted = blePermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) {
            viewModel.tryAutoConnect()
        } else {
            permissionLauncher.launch(blePermissions)
        }
        viewModel.checkForUpdates(silent = true)
    }

    fun openScanner() {
        val scanPermOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
        if (!scanPermOk) {
            permissionLauncher.launch(blePermissions)
            return
        }
        showScanner = true
        viewModel.startScan()
    }

    fun toggleMusicSync() {
        if (musicState.isActive) {
            viewModel.stopMusicSync()
            return
        }
        val audioOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!audioOk) {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        when (viewModel.musicState.value.source) {
            AudioSource.DIRECT_MIX -> viewModel.startDirectMixSync()
            AudioSource.MICROPHONE -> viewModel.startMicAudioSync()
            AudioSource.SYSTEM_AUDIO -> {
                val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
            }
        }
    }

    LedgeTheme(accentColor = accentColor) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
            containerColor = LedgeColors.Background,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "LEDGE",
                                    color = LedgeColors.TextPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.6.sp
                                )
                                EgeSignatureMark(
                                    accentColor = accentColor,
                                    onClick = { showSignatureOverlay = true }
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(LedgeColors.Surface)
                                    .border(1.dp, LedgeColors.Border, RoundedCornerShape(99.dp))
                                    .clickable { openScanner() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val dotColor = when (bleState.connectionStatus) {
                                    ConnectionStatus.CONNECTED -> LedgeColors.Success
                                    ConnectionStatus.CONNECTING, ConnectionStatus.RECONNECTING -> LedgeColors.Warning
                                    ConnectionStatus.DISCONNECTED -> LedgeColors.Danger
                                }
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when (bleState.connectionStatus) {
                                        ConnectionStatus.CONNECTED -> bleState.connectedName ?: "Bağlı"
                                        ConnectionStatus.CONNECTING -> "Bağlanıyor..."
                                        ConnectionStatus.RECONNECTING -> "Yeniden bağlanıyor..."
                                        ConnectionStatus.DISCONNECTED -> "Bağlı değil • Dokun"
                                    },
                                    color = LedgeColors.TextPrimary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (bleState.isConnected && bleState.rssi != null) {
                                    Text(
                                        text = " (${bleState.rssi})",
                                        color = LedgeColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = { openScanner() },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(LedgeColors.Surface)
                                    .border(1.dp, LedgeColors.Border, CircleShape)
                            ) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = "Tara", tint = LedgeColors.TextPrimary)
                            }
                            IconButton(
                                onClick = { viewModel.togglePower() },
                                enabled = bleState.isConnected,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (bleState.isConnected && bleState.isPowerOn) accentColor else LedgeColors.Surface
                                    )
                                    .border(1.dp, LedgeColors.Border, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PowerSettingsNew,
                                    contentDescription = "Güç",
                                    tint = if (bleState.isConnected && bleState.isPowerOn) {
                                        Color(0xFF06080F)
                                    } else {
                                        LedgeColors.TextSecondary
                                    }
                                )
                            }
                        }
                    }

                    // In-app Update Banner
                    when (val upd = updateState) {
                        is UpdateState.Available -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(LedgeColors.Success.copy(alpha = 0.14f))
                                    .border(1.dp, LedgeColors.Success.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .clickable { viewModel.downloadAndInstallUpdate(context) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Yeni sürüm v${upd.version} hazır — Güncellemek için dokun",
                                    color = Color(0xFFB9F6CA),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        is UpdateState.Downloading -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(LedgeColors.Surface)
                                    .border(1.dp, LedgeColors.Border, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "v${upd.version} indiriliyor... %${(upd.progress * 100).toInt()}",
                                    color = LedgeColors.TextPrimary,
                                    fontSize = 12.sp
                                )
                                LinearProgressIndicator(
                                    progress = { upd.progress },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = accentColor
                                )
                            }
                        }
                        else -> Unit
                    }

                    // Disconnect / Error banner so user never drags dead controls blindly!
                    if (!bleState.isConnected) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LedgeColors.Warning.copy(alpha = 0.12f))
                                .border(1.dp, LedgeColors.Warning.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
                                .clickable { openScanner() }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bleState.lastError ?: "Şerit bağlı değil — kontroller kilitli. Bağlanmak için dokun.",
                                color = Color(0xFFFFDF99),
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = LedgeColors.Surface,
                    tonalElevation = 0.dp
                ) {
                    LedgeTab.entries.forEachIndexed { index, tab ->
                        val selected = selectedTab == index
                        NavigationBarItem(
                            selected = selected,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color(0xFF06080F),
                                selectedTextColor = accentColor,
                                indicatorColor = accentColor,
                                unselectedIconColor = LedgeColors.TextSecondary,
                                unselectedTextColor = LedgeColors.TextSecondary
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (LedgeTab.entries[selectedTab]) {
                    LedgeTab.COLOR -> ColorScreen(
                        bleState = bleState,
                        scenes = scenes,
                        onColorSelected = { r, g, b -> viewModel.setColor(r, g, b) },
                        onKelvinSelected = { viewModel.setKelvin(it) },
                        onBrightnessChanged = { viewModel.setBrightness(it) },
                        onSceneSelected = { viewModel.applyScene(it) },
                        onSaveScene = { viewModel.saveCurrentAsScene(it) },
                        onDeleteScene = { viewModel.deleteCustomScene(it) }
                    )

                    LedgeTab.STRIP -> StripPainterScreen(
                        isConnected = bleState.isConnected,
                        totalLedCount = totalStripLedCount,
                        ledCountNote = bleState.ledCountDetectionNote,
                        pixels = stripPixels,
                        isPlayingStrip = activeStripPlayback,
                        previewFrame = effectPreviewFrame,
                        activeSymphonyModeId = bleState.activeSymphonyModeId,
                        isAnimationFrozen = bleState.isAnimationFrozen,
                        speed = bleState.speed,
                        onTriggerSymphonyMode = { viewModel.triggerSymphonyMode(it) },
                        onToggleFreeze = { viewModel.toggleFreezeAnimation() },
                        onSpeedChanged = { viewModel.setSpeed(it) },
                        onSetTotalLedCount = { viewModel.setTotalStripLedCount(it) },
                        onAutoDetectLedCount = { viewModel.autoDetectLedCount() },
                        onSetPixelCount = { viewModel.setStripPixelCount(it) },
                        onPaintRange = { idx, brush, sw -> viewModel.paintStripRange(idx, brush, sw) },
                        onFillAll = { viewModel.fillStripPixels(it) },
                        onClearAll = { viewModel.clearStripPixels() },
                        onTogglePlayback = { viewModel.toggleStripPlayback(it) }
                    )

                    LedgeTab.MUSIC -> MusicScreen(
                        isConnected = bleState.isConnected,
                        txCount = bleState.txCount,
                        musicState = musicState,
                        nowPlaying = nowPlaying,
                        onSelectSource = { viewModel.setMusicSource(it) },
                        onToggleSync = { toggleMusicSync() },
                        onSelectMode = { viewModel.setMusicMode(it) },
                        onSelectPalette = { viewModel.setMusicPalette(it) },
                        onSensitivityChange = { viewModel.setMusicSensitivity(it) },
                        onSmoothingChange = { viewModel.setMusicSmoothing(it) },
                        onMinBrightnessChange = { viewModel.setMusicMinBrightness(it) },
                        onToggleHardwareMic = { viewModel.setHardwareMic(it) },
                        onHardwareMicSensitivityChange = { viewModel.setHardwareMicSensitivity(it) }
                    )

                    LedgeTab.EFFECTS -> EffectsScreen(
                        bleState = bleState,
                        activeSoftwareEffect = activeSoftwareEffect,
                        activeCustomEffectId = activeCustomEffectId,
                        previewFrame = effectPreviewFrame,
                        customEffects = customEffects,
                        activeHardwareEffectKey = activeHardwareKey,
                        favoriteKeys = favoriteKeys,
                        onStartSoftwareEffect = { viewModel.startSoftwareEffect(it) },
                        onStopSoftwareEffect = { viewModel.stopSoftwareEffect() },
                        onStartCustomEffect = { viewModel.startCustomEffect(it) },
                        onPreviewCustomEffect = { cols, st -> viewModel.previewCustomEffect(cols, st) },
                        onSaveCustomEffect = { name, cols, st -> viewModel.saveCustomEffect(name, cols, st) },
                        onDeleteCustomEffect = { viewModel.deleteCustomEffect(it) },
                        onTriggerHardwareEffect = { m, s -> viewModel.triggerHardwareEffect(m, s) },
                        onToggleFavorite = { viewModel.toggleFavoriteEffect(it) },
                        onSpeedChanged = { viewModel.setSpeed(it) }
                    )

                    LedgeTab.SETTINGS -> SettingsScreen(
                        bleState = bleState,
                        autoReconnect = autoReconnect,
                        timerState = timerState,
                        updateState = updateState,
                        initialGithubToken = viewModel.preferences.githubToken ?: "",
                        onOpenScanner = { openScanner() },
                        onDisconnect = { viewModel.disconnectDevice() },
                        onAutoReconnectChange = { viewModel.setAutoReconnect(it) },
                        onRgbOrderChange = { viewModel.setRgbOrder(it) },
                        onRunRgbTest = { viewModel.runRgbTest() },
                        onStartSleepFade = { viewModel.startSleepFade(it) },
                        onStartSunriseFade = { viewModel.startSunriseFade(it) },
                        onCancelTimer = { viewModel.cancelTimer() },
                        onCheckUpdates = { viewModel.checkForUpdates(silent = false) },
                        onDownloadUpdate = { viewModel.downloadAndInstallUpdate(context) },
                        onInstallReadyUpdate = { viewModel.installReadyUpdate(context) },
                        onSaveGithubToken = { viewModel.saveGithubToken(it) }
                    )
                }
            }
        }

        if (showScanner) {
            DeviceScannerSheet(
                bleState = bleState,
                onDismiss = {
                    viewModel.stopScan()
                    showScanner = false
                },
                onRescan = { viewModel.startScan() },
                onSelectDevice = { dev ->
                    viewModel.connectDevice(dev.address, dev.name)
                    showScanner = false
                }
            )
        }

            SignatureShowcaseOverlay(
                visible = showSignatureOverlay,
                onDismiss = { showSignatureOverlay = false }
            )
        }
    }
}
