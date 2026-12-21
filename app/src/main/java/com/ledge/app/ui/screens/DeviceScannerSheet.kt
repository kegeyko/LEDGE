package com.ledge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ledge.app.ble.BleState
import com.ledge.app.ble.ScannedLedDevice
import com.ledge.app.ui.theme.LedgeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceScannerSheet(
    bleState: BleState,
    onDismiss: () -> Unit,
    onRescan: () -> Unit,
    onSelectDevice: (ScannedLedDevice) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAllDevices by remember { mutableStateOf(false) }

    val devices = if (showAllDevices) {
        bleState.scannedDevices
    } else {
        bleState.scannedDevices.filter { it.isLikelyLed }.ifEmpty { bleState.scannedDevices }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LedgeColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, tint = LedgeColors.DefaultAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("LED Cihazı Seç", color = LedgeColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                if (bleState.isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = LedgeColors.DefaultAccent
                    )
                } else {
                    IconButton(onClick = onRescan) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Yeniden tara", tint = LedgeColors.TextPrimary)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tüm Bluetooth cihazlarını göster", color = LedgeColors.TextSecondary, fontSize = 13.sp)
                Switch(checked = showAllDevices, onCheckedChange = { showAllDevices = it })
            }

            if (devices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (bleState.isScanning) {
                            "Yakındaki LED kontrolcüleri aranıyor..."
                        } else {
                            "Cihaz bulunamadı. Magic Lantern'in kapalı ve LED'in açık olduğundan emin ol."
                        },
                        color = LedgeColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(devices, key = { it.address }) { dev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(LedgeColors.SurfaceElevated)
                                .border(
                                    1.dp,
                                    if (dev.isLikelyLed) LedgeColors.DefaultAccent.copy(alpha = 0.5f) else LedgeColors.Border,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelectDevice(dev) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = null,
                                tint = if (dev.isLikelyLed) LedgeColors.DefaultAccent else LedgeColors.TextSecondary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dev.name,
                                    color = LedgeColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "${dev.address}${if (dev.isLikelyLed) " • LED Kontrolcü" else ""}",
                                    color = LedgeColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = "${dev.rssi} dBm",
                                color = when {
                                    dev.rssi >= -65 -> LedgeColors.Success
                                    dev.rssi >= -80 -> LedgeColors.Warning
                                    else -> LedgeColors.TextSecondary
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
