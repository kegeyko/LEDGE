package com.ledge.app.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ledge.app.BuildConfig
import com.ledge.app.ble.BleState
import com.ledge.app.effects.TimerState
import com.ledge.app.media.NowPlayingState
import com.ledge.app.protocol.RgbOrder
import com.ledge.app.ui.theme.LedgeColors
import com.ledge.app.updater.UpdateState

@Composable
fun SettingsScreen(
    bleState: BleState,
    autoReconnect: Boolean,
    timerState: TimerState,
    updateState: UpdateState,
    initialGithubToken: String,
    onOpenScanner: () -> Unit,
    onDisconnect: () -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    onRgbOrderChange: (RgbOrder) -> Unit,
    onRunRgbTest: () -> Unit,
    onStartSleepFade: (Int) -> Unit,
    onStartSunriseFade: (Int) -> Unit,
    onCancelTimer: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallReadyUpdate: () -> Unit,
    onSaveGithubToken: (String) -> Unit
) {
    val context = LocalContext.current
    val accent = Color(bleState.currentR, bleState.currentG, bleState.currentB)
    val notifEnabled = NowPlayingState.isNotificationAccessEnabled(context)
    var tokenInput by remember(initialGithubToken) { mutableStateOf(initialGithubToken) }
    var showTokenField by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active Timer Card
        if (timerState.isActive) {
            val mins = timerState.remainingSeconds / 60
            val secs = timerState.remainingSeconds % 60
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${timerState.mode?.label} Aktif",
                        color = LedgeColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Kalan süre: %02d:%02d".format(mins, secs),
                        color = LedgeColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
                OutlinedButton(onClick = onCancelTimer) {
                    Text("İptal", color = LedgeColors.TextPrimary)
                }
            }
        }

        // App Updates (In-App OTA from GitHub Releases)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = accent)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Uygulama Güncellemesi",
                        color = LedgeColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Mevcut sürüm: v${BuildConfig.VERSION_NAME}",
                        color = LedgeColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            when (updateState) {
                is UpdateState.Idle -> {
                    Button(
                        onClick = onCheckUpdates,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06080F))
                    ) {
                        Text("Güncelleme Kontrol Et", fontWeight = FontWeight.Bold)
                    }
                }
                is UpdateState.Checking -> {
                    Text("Kontrol ediliyor...", color = LedgeColors.TextSecondary, fontSize = 13.sp)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent)
                }
                is UpdateState.UpToDate -> {
                    Text("Uygulaman güncel (v${updateState.currentVersion}).", color = LedgeColors.Success, fontSize = 13.sp)
                    OutlinedButton(onClick = onCheckUpdates, modifier = Modifier.fillMaxWidth()) {
                        Text("Tekrar Kontrol Et", color = LedgeColors.TextPrimary)
                    }
                }
                is UpdateState.Available -> {
                    val mb = "%.1f MB".format(updateState.sizeBytes / (1024f * 1024f))
                    Text(
                        text = "Yeni sürüm hazır: v${updateState.version} ($mb)",
                        color = LedgeColors.Success,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = onDownloadUpdate,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06080F))
                    ) {
                        Text("İndir ve Güncelle", fontWeight = FontWeight.Bold)
                    }
                }
                is UpdateState.Downloading -> {
                    Text(
                        text = "v${updateState.version} indiriliyor... %${(updateState.progress * 100).toInt()}",
                        color = LedgeColors.TextPrimary,
                        fontSize = 13.sp
                    )
                    LinearProgressIndicator(
                        progress = { updateState.progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = accent
                    )
                }
                is UpdateState.ReadyToInstall -> {
                    Button(
                        onClick = onInstallReadyUpdate,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = LedgeColors.Success, contentColor = Color(0xFF06080F))
                    ) {
                        Text("v${updateState.version} Kurulumunu Aç", fontWeight = FontWeight.Bold)
                    }
                }
                is UpdateState.Error -> {
                    Text(updateState.message, color = Color(0xFFFFB4B4), fontSize = 12.sp)
                    OutlinedButton(onClick = onCheckUpdates, modifier = Modifier.fillMaxWidth()) {
                        Text("Tekrar Dene", color = LedgeColors.TextPrimary)
                    }
                }
            }

            Text(
                text = if (showTokenField) "Gizli repo token ayarını gizle" else "Repo gizliyse GitHub token gir (isteğe bağlı)",
                color = LedgeColors.TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.clickable { showTokenField = !showTokenField }
            )
            if (showTokenField) {
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("GitHub Token (read:contents)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onSaveGithubToken(tokenInput) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Token Kaydet", color = LedgeColors.TextPrimary)
                }
            }
        }

        // Sleep Fade Timer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = Color(0xFFA78BFA))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Uyku Kısılması", color = LedgeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Seçtiğin sürede yavaşça kısılıp kapanır", color = LedgeColors.TextSecondary, fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 20, 30, 60).forEach { min ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LedgeColors.SurfaceElevated)
                            .clickable(enabled = bleState.isConnected) { onStartSleepFade(min) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$min dk", color = if (bleState.isConnected) LedgeColors.TextPrimary else LedgeColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Sunrise Fade Timer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WbTwilight, contentDescription = null, tint = Color(0xFFFFB020))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Gün Doğumu", color = LedgeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Sıcak kırmızıdan gün ışığına kademeli açılır", color = LedgeColors.TextSecondary, fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30).forEach { min ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LedgeColors.SurfaceElevated)
                            .clickable(enabled = bleState.isConnected) { onStartSunriseFade(min) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$min dk", color = if (bleState.isConnected) LedgeColors.TextPrimary else LedgeColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Device Connection Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = accent)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bleState.connectedName ?: "Cihaz Seçilmedi",
                        color = LedgeColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = buildString {
                            append(bleState.connectedAddress ?: "BLE tarayıcıdan bağlan")
                            bleState.rssi?.let { append(" • $it dBm") }
                        },
                        color = LedgeColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenScanner,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06080F))
                ) {
                    Text("Cihaz Tara", fontWeight = FontWeight.Bold)
                }
                if (bleState.isConnected) {
                    OutlinedButton(onClick = onDisconnect, modifier = Modifier.weight(1f)) {
                        Text("Bağlantıyı Kes", color = LedgeColors.TextPrimary)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Otomatik Yeniden Bağlan", color = LedgeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Açılışta son LED şeride otomatik bağlanır", color = LedgeColors.TextSecondary, fontSize = 11.sp)
                }
                Switch(
                    checked = autoReconnect,
                    onCheckedChange = onAutoReconnectChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = accent)
                )
            }
        }

        // RGB Pin Order Calibration
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = accent)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Renk Kanal Sırası (Kalibrasyon)", color = LedgeColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Kırmızı seçince yeşil yanıyorsa buradan düzelt", color = LedgeColors.TextSecondary, fontSize = 12.sp)
                }
            }
            RgbOrder.entries.chunked(3).forEach { rowOrders ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowOrders.forEach { order ->
                        val selected = bleState.rgbOrder == order
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) accent.copy(alpha = 0.2f) else LedgeColors.SurfaceElevated)
                                .border(1.dp, if (selected) accent else LedgeColors.Border, RoundedCornerShape(12.dp))
                                .clickable { onRgbOrderChange(order) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(order.label, color = LedgeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onRunRgbTest,
                enabled = bleState.isConnected,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Kırmızı → Yeşil → Mavi Test Et", color = if (bleState.isConnected) LedgeColors.TextPrimary else LedgeColors.TextSecondary)
            }
        }

        // Extra System Integration Tips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = if (notifEnabled) LedgeColors.Success else LedgeColors.Warning
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Albüm Kapağı Bildirim Erişimi",
                        color = LedgeColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (notifEnabled) "Aktif — şarkı kapağı renkleri otomatik alınır" else "Kapalı — açmak için dokun",
                        color = LedgeColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            Text(
                text = "İpucu: Bildirim panelini aşağı çekip düzenle diyerek 'LEDGE' Hızlı Ayarlar kutucuğunu ekleyebilirsin.",
                color = LedgeColors.TextSecondary,
                fontSize = 12.sp
            )
            bleState.lastCommandHex?.let { hex ->
                Text(
                    text = "Son paket: $hex (TX: ${bleState.txCount})",
                    color = LedgeColors.TextSecondary.copy(alpha = 0.7f),
                    fontSize = 11.sp
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
