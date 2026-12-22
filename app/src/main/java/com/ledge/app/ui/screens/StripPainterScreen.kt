package com.ledge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.ledge.app.protocol.BoxSwatch
import com.ledge.app.protocol.MelkProtocol
import com.ledge.app.ui.theme.LedgeColors

@Composable
fun StripPainterScreen(
    isConnected: Boolean,
    totalLedCount: Int,
    ledCountNote: String?,
    pixels: List<Int>,
    isPlayingStrip: Boolean,
    onSetTotalLedCount: (Int) -> Unit,
    onAutoDetectLedCount: () -> Unit,
    onSetPixelCount: (Int) -> Unit,
    onPaintPixel: (index: Int, swatch: BoxSwatch) -> Unit,
    onFillAll: (BoxSwatch) -> Unit,
    onClearAll: () -> Unit,
    onTogglePlayback: (smooth: Boolean) -> Unit
) {
    val uiAccent = LedgeColors.DefaultAccent
    var selectedSwatchIndex by remember { mutableIntStateOf(9) } // Camgöbeği
    var smoothPlayback by remember { mutableStateOf(true) }
    val selectedSwatch = MelkProtocol.boxPalette.getOrElse(selectedSwatchIndex) { MelkProtocol.boxPalette.first() }
    val segmentOptions = remember(totalLedCount) { MelkProtocol.computeSegmentOptions(totalLedCount) }
    val cols = when {
        pixels.size <= 36 -> 6
        pixels.size <= 64 -> 8
        else -> 10
    }
    val segmentHint = when {
        pixels.size == totalLedCount -> "Birebir ($totalLedCount LED)"
        pixels.isNotEmpty() && totalLedCount % pixels.size == 0 ->
            "${pixels.size} parça • 1 kutu = ${totalLedCount / pixels.size} LED"
        else -> "${pixels.size} parça (toplam $totalLedCount LED)"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Total LED Count + Dynamic Divisors + Pixel Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tek Tek LED Boyama",
                    color = LedgeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${pixels.size} / $totalLedCount",
                    color = uiAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Total Physical Strip LED Count Row + Auto-Detect
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LedgeColors.SurfaceElevated)
                    .border(1.dp, LedgeColors.Border, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Toplam Şerit LED Sayısı",
                        color = LedgeColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(uiAccent.copy(alpha = 0.14f))
                            .border(1.dp, uiAccent.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                            .clickable { onAutoDetectLedCount() }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Algıla",
                            tint = uiAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Algıla", color = uiAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LedgeColors.Surface)
                            .border(1.dp, LedgeColors.Border, RoundedCornerShape(10.dp))
                            .clickable { onSetTotalLedCount(totalLedCount - 1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Azalt", tint = LedgeColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LedgeColors.Surface)
                            .border(1.dp, LedgeColors.Border, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$totalLedCount LED",
                            color = LedgeColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(LedgeColors.Surface)
                            .border(1.dp, LedgeColors.Border, RoundedCornerShape(10.dp))
                            .clickable { onSetTotalLedCount(totalLedCount + 1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Artır", tint = LedgeColors.TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(30, 60, 90, 100, 120).forEach { preset ->
                        val active = totalLedCount == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) uiAccent.copy(alpha = 0.2f) else LedgeColors.Surface)
                                .border(1.dp, if (active) uiAccent else LedgeColors.Border, RoundedCornerShape(8.dp))
                                .clickable { onSetTotalLedCount(preset) }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$preset",
                                color = if (active) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                if (!ledCountNote.isNullOrBlank()) {
                    Text(
                        text = ledCountNote,
                        color = LedgeColors.TextSecondary,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }

            // Dynamic exact divisor buttons (including totalLedCount)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Parça Sayısı (Tam Bölenler)",
                    color = LedgeColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = segmentHint,
                    color = uiAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            segmentOptions.chunked(4).forEach { rowCounts ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowCounts.forEach { count ->
                        val selected = pixels.size == count
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) uiAccent.copy(alpha = 0.18f) else LedgeColors.SurfaceElevated)
                                .border(1.dp, if (selected) uiAccent else LedgeColors.Border, RoundedCornerShape(10.dp))
                                .clickable { onSetPixelCount(count) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (count == totalLedCount) "$count ★" else "$count",
                                color = if (selected) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    repeat(4 - rowCounts.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            // Compact live horizontal strip preview bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(LedgeColors.Background)
                    .border(1.dp, LedgeColors.Border, RoundedCornerShape(99.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                pixels.forEach { colorInt ->
                    val isOff = (colorInt and 0x00FFFFFF) == 0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isOff) LedgeColors.SurfaceElevated else Color(colorInt))
                    )
                }
            }

            // Individual LED Grid
            pixels.chunked(cols).forEachIndexed { rowIdx, rowPixels ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (cols >= 8) 5.dp else 8.dp)
                ) {
                    rowPixels.forEachIndexed { colIdx, colorInt ->
                        val ledIndex = rowIdx * cols + colIdx
                        val isOff = (colorInt and 0x00FFFFFF) == 0
                        val ledColor = if (isOff) LedgeColors.SurfaceElevated else Color(colorInt)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(if (cols >= 8) 8.dp else 12.dp))
                                .background(ledColor)
                                .border(
                                    width = if (isOff) 1.dp else 1.5.dp,
                                    color = if (isOff) LedgeColors.Border else Color.White.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(if (cols >= 8) 8.dp else 12.dp)
                                )
                                .clickable { onPaintPixel(ledIndex, selectedSwatch) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${ledIndex + 1}",
                                color = if (isOff) LedgeColors.TextSecondary else Color(0xFF06080F).copy(alpha = 0.78f),
                                fontSize = if (cols >= 10) 8.sp else if (cols >= 8) 9.sp else 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    repeat(cols - rowPixels.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Simple Boxed Color Palette (5 x 4 distinct squares — NO spectrum wheel!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Renk Kutuları",
                    color = LedgeColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Seçili: ${selectedSwatch.name}",
                    color = LedgeColors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            MelkProtocol.boxPalette.chunked(5).forEachIndexed { rowIdx, rowSwatches ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSwatches.forEachIndexed { colIdx, swatch ->
                        val idx = rowIdx * 5 + colIdx
                        val selected = idx == selectedSwatchIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (swatch.isOff) LedgeColors.Background else Color(swatch.colorInt))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else LedgeColors.Border,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedSwatchIndex = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            if (swatch.isOff) {
                                Text("SİL", color = LedgeColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onFillAll(selectedSwatch) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Brush, contentDescription = null, tint = LedgeColors.TextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hepsini Boya", color = LedgeColors.TextPrimary, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onClearAll,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ClearAll, contentDescription = null, tint = LedgeColors.TextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Temizle", color = LedgeColors.TextPrimary, fontSize = 12.sp)
                }
            }
        }

        // Play Painted Pattern on Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Yumuşak Geçişle Oynat", color = LedgeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Kapalıysa her LED'in rengi sırayla keskin atlar", color = LedgeColors.TextSecondary, fontSize = 11.sp)
                }
                Switch(
                    checked = smoothPlayback,
                    onCheckedChange = { smoothPlayback = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = uiAccent)
                )
            }

            Button(
                onClick = { onTogglePlayback(smoothPlayback) },
                enabled = isConnected || isPlayingStrip,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPlayingStrip) LedgeColors.Danger else uiAccent,
                    contentColor = if (isPlayingStrip) Color.White else Color(0xFF06080F),
                    disabledContainerColor = LedgeColors.SurfaceElevated,
                    disabledContentColor = LedgeColors.TextSecondary
                )
            ) {
                Icon(
                    imageVector = if (isPlayingStrip) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isPlayingStrip -> "Desen Oynatmayı Durdur"
                        !isConnected -> "Önce LED'e Bağlan"
                        else -> "Boyadığım Deseni Şeritte Oynat"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Text(
                text = "Not: Bir kutuya dokunduğunda artık sadece o kutunun rengi değişir (tüm şeridi ezmez). MELK-OA10 kontrolcüsünün stok 7E…EF Bluetooth protokolü aynı anda her LED'e farklı sabit renk göndermeyi desteklemediği için, 'Boyadığım Deseni Şeritte Oynat' ile boyadığın sırayı şeritte canlı akış olarak oynatabilirsin.",
                color = LedgeColors.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}
