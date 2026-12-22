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
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.PlayArrow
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
    pixels: List<Int>,
    isPlayingStrip: Boolean,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // LED Count Selector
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
                    text = "${pixels.size} LED",
                    color = uiAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(12, 16, 24, 30).forEach { count ->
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
                            text = "$count",
                            color = if (selected) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Individual LED Grid (6 columns)
            val cols = 6
            pixels.chunked(cols).forEachIndexed { rowIdx, rowPixels ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowPixels.forEachIndexed { colIdx, colorInt ->
                        val ledIndex = rowIdx * cols + colIdx
                        val isOff = (colorInt and 0x00FFFFFF) == 0
                        val ledColor = if (isOff) LedgeColors.SurfaceElevated else Color(colorInt)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ledColor)
                                .border(
                                    width = if (isOff) 1.dp else 1.5.dp,
                                    color = if (isOff) LedgeColors.Border else Color.White.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onPaintPixel(ledIndex, selectedSwatch) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${ledIndex + 1}",
                                color = if (isOff) LedgeColors.TextSecondary else Color(0xFF06080F).copy(alpha = 0.78f),
                                fontSize = 11.sp,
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
                text = "Not: Bir kutuya dokunduğunda o rengi anında şeritte önizlersin. MELK-OA10 protokolü tek seferde tek renk karesi kabul ettiği için çok renkli desenler şeritte canlı akış olarak oynatılır.",
                color = LedgeColors.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}
