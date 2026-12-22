package com.ledge.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ledge.app.effects.EffectPreviewFrame
import com.ledge.app.protocol.BoxSwatch
import com.ledge.app.protocol.MelkProtocol
import com.ledge.app.protocol.SymphonyCategory
import com.ledge.app.ui.theme.LedgeColors

@Composable
fun StripPainterScreen(
    isConnected: Boolean,
    totalLedCount: Int,
    ledCountNote: String?,
    pixels: List<Int>,
    isPlayingStrip: Boolean,
    previewFrame: EffectPreviewFrame,
    activeSymphonyModeId: Int?,
    isAnimationFrozen: Boolean,
    speed: Int,
    onTriggerSymphonyMode: (Int) -> Unit,
    onToggleFreeze: () -> Unit,
    onSpeedChanged: (Int) -> Unit,
    onSetTotalLedCount: (Int) -> Unit,
    onAutoDetectLedCount: () -> Unit,
    onSetPixelCount: (Int) -> Unit,
    onPaintRange: (startIndex: Int, brushSize: Int, swatch: BoxSwatch) -> Unit,
    onFillAll: (BoxSwatch) -> Unit,
    onClearAll: () -> Unit,
    onTogglePlayback: (smooth: Boolean) -> Unit
) {
    val uiAccent = LedgeColors.DefaultAccent
    var selectedSwatchIndex by remember { mutableIntStateOf(9) } // Camgöbeği
    var smoothPlayback by remember { mutableStateOf(true) }
    var brushSize by remember { mutableIntStateOf(1) }
    var manualCountText by remember { mutableStateOf(pixels.size.toString()) }
    var selectedCategory by remember { mutableStateOf(SymphonyCategory.RUNBACK) }
    var currentSymphonyMode by remember { mutableIntStateOf(activeSymphonyModeId ?: 138) }

    LaunchedEffect(activeSymphonyModeId) {
        if (activeSymphonyModeId != null) {
            currentSymphonyMode = activeSymphonyModeId
            SymphonyCategory.entries.firstOrNull { activeSymphonyModeId in it.modeIds }?.let {
                selectedCategory = it
            }
        }
    }

    LaunchedEffect(pixels.size) {
        manualCountText = pixels.size.toString()
    }

    val selectedSwatch = MelkProtocol.boxPalette.getOrElse(selectedSwatchIndex) { MelkProtocol.boxPalette.first() }
    val segmentOptions = remember(totalLedCount) { MelkProtocol.computeSegmentOptions(totalLedCount) }
    val cols = when {
        pixels.size <= 25 -> 5
        pixels.size <= 36 -> 6
        pixels.size <= 64 -> 8
        else -> 10
    }
    val segmentHint = when {
        pixels.isEmpty() -> ""
        pixels.size == totalLedCount -> "Birebir ($totalLedCount LED)"
        totalLedCount % pixels.size == 0 ->
            "${pixels.size} parça • 1 parça = ${totalLedCount / pixels.size} LED"
        else -> {
            val lo = totalLedCount / pixels.size
            val hi = (totalLedCount + pixels.size - 1) / pixels.size
            "${pixels.size} parça • ~$lo–$hi LED/parça"
        }
    }

    fun applyManualCount() {
        val parsed = manualCountText.trim().toIntOrNull() ?: return
        val clamped = parsed.coerceIn(1, totalLedCount.coerceAtLeast(1))
        manualCountText = clamped.toString()
        onSetPixelCount(clamped)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Real Hardware Multi-Color Studio (213 Addressable Modes + 0x80 Freeze/Scroll)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(
                    1.dp,
                    if (isAnimationFrozen) LedgeColors.Warning.copy(alpha = 0.7f)
                    else if (activeSymphonyModeId != null) uiAccent.copy(alpha = 0.6f)
                    else LedgeColors.Border,
                    RoundedCornerShape(20.dp)
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Çok Renkli Sabit & Kayan Modlar",
                        color = LedgeColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "MELK-OA10'un 213 gerçek adresli modu • Beğendiğin karede dondur",
                        color = LedgeColors.TextSecondary,
                        fontSize = 10.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            if (isAnimationFrozen) LedgeColors.Warning.copy(alpha = 0.2f)
                            else uiAccent.copy(alpha = 0.14f)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isAnimationFrozen) "DONDU" else "213 mod",
                        color = if (isAnimationFrozen) LedgeColors.Warning else uiAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 8 Category Chips (2 rows x 4)
            SymphonyCategory.entries.chunked(4).forEach { rowCats ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowCats.forEach { cat ->
                        val active = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) uiAccent.copy(alpha = 0.2f) else LedgeColors.SurfaceElevated)
                                .border(1.dp, if (active) uiAccent else LedgeColors.Border, RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedCategory = cat
                                    val first = cat.modeIds.first()
                                    currentSymphonyMode = first
                                    if (isConnected) onTriggerSymphonyMode(first)
                                }
                                .padding(vertical = 7.dp, horizontal = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.label,
                                color = if (active) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Mode Stepper (within selected category)
            val catModes = selectedCategory.modeIds
            val catIdx = catModes.indexOf(currentSymphonyMode).coerceAtLeast(0)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LedgeColors.SurfaceElevated)
                    .border(1.dp, LedgeColors.Border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LedgeColors.Surface)
                        .border(1.dp, LedgeColors.Border, RoundedCornerShape(10.dp))
                        .clickable {
                            val prev = catModes[(catIdx - 1 + catModes.size) % catModes.size]
                            currentSymphonyMode = prev
                            if (isConnected) onTriggerSymphonyMode(prev)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Önceki", tint = LedgeColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = isConnected) { onTriggerSymphonyMode(currentSymphonyMode) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = MelkProtocol.describeSymphonyMode(currentSymphonyMode),
                        color = LedgeColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Mod #${currentSymphonyMode + 1} / 213 • ${selectedCategory.label} (${catIdx + 1}/${catModes.size})",
                        color = uiAccent,
                        fontSize = 10.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LedgeColors.Surface)
                        .border(1.dp, LedgeColors.Border, RoundedCornerShape(10.dp))
                        .clickable {
                            val next = catModes[(catIdx + 1) % catModes.size]
                            currentSymphonyMode = next
                            if (isConnected) onTriggerSymphonyMode(next)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Sonraki", tint = LedgeColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
            }

            // Curated Quick Presets (2 rows x 4)
            MelkProtocol.symphonyQuickPresets.chunked(4).forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowPresets.forEach { preset ->
                        val active = activeSymphonyModeId == preset.modeId
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) uiAccent.copy(alpha = 0.2f) else LedgeColors.SurfaceElevated)
                                .border(1.dp, if (active) uiAccent else LedgeColors.Border, RoundedCornerShape(9.dp))
                                .clickable {
                                    currentSymphonyMode = preset.modeId
                                    SymphonyCategory.entries.firstOrNull { preset.modeId in it.modeIds }?.let {
                                        selectedCategory = it
                                    }
                                    if (isConnected) onTriggerSymphonyMode(preset.modeId)
                                }
                                .padding(vertical = 6.dp, horizontal = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.label,
                                color = if (active) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                                fontSize = 9.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Prominent Freeze / Resume Button (experimental 0x80 hold)
            Button(
                onClick = onToggleFreeze,
                enabled = isConnected,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAnimationFrozen) LedgeColors.Warning else uiAccent,
                    contentColor = Color(0xFF06080F),
                    disabledContainerColor = LedgeColors.SurfaceElevated,
                    disabledContentColor = LedgeColors.TextSecondary
                )
            ) {
                Icon(
                    imageVector = if (isAnimationFrozen) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isAnimationFrozen) "Kaydırmaya Devam Et" else "Bu Karede Dondur (Sabit Çok Renkli)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            // Speed slider to catch exact multi-color frame
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = uiAccent, modifier = Modifier.size(16.dp))
                Text("Kayma Hızı", color = LedgeColors.TextSecondary, fontSize = 11.sp)
                Slider(
                    value = speed.toFloat(),
                    onValueChange = { onSpeedChanged(it.toInt()) },
                    valueRange = 1f..100f,
                    enabled = isConnected,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = uiAccent,
                        inactiveTrackColor = LedgeColors.SurfaceElevated
                    )
                )
                Text("%$speed", color = LedgeColors.TextSecondary, fontSize = 11.sp)
            }

            Text(
                text = "İpucu: Önce hızı %10–25'e düşür, beğendiğin çok renkli kare gelince 'Bu Karede Dondur'a bas (0x80 komutu). Tekrar 'Kaydırmaya Devam Et' ile şeridi kaydırabilirsin.",
                color = LedgeColors.TextSecondary,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }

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
                    listOf(30, 50, 60, 100, 150).forEach { preset ->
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

            // Manual Piece Count Input Row (1..totalLedCount)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LedgeColors.SurfaceElevated)
                        .border(1.dp, LedgeColors.Border, RoundedCornerShape(10.dp))
                        .clickable { onSetPixelCount((pixels.size - 1).coerceAtLeast(1)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Parça Azalt", tint = LedgeColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                OutlinedTextField(
                    value = manualCountText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        manualCountText = digits
                    },
                    label = { Text("Manuel parça (1–$totalLedCount)", fontSize = 10.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LedgeColors.SurfaceElevated)
                        .border(1.dp, LedgeColors.Border, RoundedCornerShape(10.dp))
                        .clickable { onSetPixelCount((pixels.size + 1).coerceAtMost(totalLedCount)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Parça Artır", tint = LedgeColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                Button(
                    onClick = { applyManualCount() },
                    colors = ButtonDefaults.buttonColors(containerColor = uiAccent, contentColor = Color(0xFF06080F)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Uygula", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Glowing 100-LED Live Proportional Strip Preview Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$totalLedCount LED Önizleme",
                        color = LedgeColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isPlayingStrip && previewFrame.isActive) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(previewFrame.r, previewFrame.g, previewFrame.b))
                            )
                            Text(
                                text = "Parça #${previewFrame.activeSegmentIndex + 1} • %${previewFrame.brightness}",
                                color = uiAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(LedgeColors.Background)
                        .border(1.dp, if (isPlayingStrip) uiAccent.copy(alpha = 0.65f) else LedgeColors.Border, RoundedCornerShape(99.dp))
                ) {
                    val beadCount = totalLedCount.coerceAtLeast(1)
                    val segCount = pixels.size.coerceAtLeast(1)
                    val padX = 6f
                    val availW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val stepW = availW / beadCount
                    val beadW = (stepW * 0.78f).coerceAtLeast(1.5f)
                    val beadH = size.height * 0.56f
                    val topY = (size.height - beadH) / 2f
                    val activeSeg = if (isPlayingStrip && previewFrame.isActive) previewFrame.activeSegmentIndex else -1

                    for (i in 0 until beadCount) {
                        val segIdx = (i * segCount) / beadCount
                        val rawCol = pixels.getOrElse(segIdx) { 0xFF000000.toInt() }
                        val isOff = (rawCol and 0x00FFFFFF) == 0
                        val isHighlighted = segIdx == activeSeg
                        val color = when {
                            isOff -> Color(0xFF1D2032)
                            isHighlighted -> Color(rawCol).copy(alpha = 1f)
                            activeSeg >= 0 -> Color(rawCol).copy(alpha = 0.42f)
                            else -> Color(rawCol)
                        }
                        val x = padX + i * stepW
                        if (!isOff && isHighlighted) {
                            drawRoundRect(
                                color = color.copy(alpha = 0.45f),
                                topLeft = Offset(x - 1f, 2f),
                                size = Size(beadW + 2f, size.height - 4f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(x, topY),
                            size = Size(beadW, beadH),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                }
            }

            // Individual LED Grid (10x10 clean layout for 100 LEDs)
            val gapDp = when {
                cols >= 10 -> 3.dp
                cols >= 8 -> 5.dp
                else -> 8.dp
            }
            val cellRadius = when {
                cols >= 10 -> 6.dp
                cols >= 8 -> 8.dp
                else -> 12.dp
            }
            pixels.chunked(cols).forEachIndexed { rowIdx, rowPixels ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gapDp)
                ) {
                    rowPixels.forEachIndexed { colIdx, colorInt ->
                        val ledIndex = rowIdx * cols + colIdx
                        val isOff = (colorInt and 0x00FFFFFF) == 0
                        val ledColor = if (isOff) LedgeColors.SurfaceElevated else Color(colorInt)
                        val isActiveSeg = isPlayingStrip && previewFrame.isActive && previewFrame.activeSegmentIndex == ledIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(cellRadius))
                                .background(ledColor)
                                .border(
                                    width = if (isActiveSeg) 2.2.dp else if (isOff) 1.dp else 1.2.dp,
                                    color = when {
                                        isActiveSeg -> uiAccent
                                        isOff -> LedgeColors.Border
                                        else -> Color.White.copy(alpha = 0.55f)
                                    },
                                    shape = RoundedCornerShape(cellRadius)
                                )
                                .clickable { onPaintRange(ledIndex, brushSize, selectedSwatch) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${ledIndex + 1}",
                                color = if (isOff) LedgeColors.TextSecondary else Color(0xFF06080F).copy(alpha = 0.82f),
                                fontSize = if (cols >= 10) 8.sp else if (cols >= 8) 9.sp else 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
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

            // Brush size selector so painting 100 LEDs is fast and effortless
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Fırça:", color = LedgeColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                listOf(1 to "Tekli (1)", 5 to "5'li", 10 to "10'lu").forEach { (sizeVal, label) ->
                    val active = brushSize == sizeVal
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) uiAccent.copy(alpha = 0.2f) else LedgeColors.SurfaceElevated)
                            .border(1.dp, if (active) uiAccent else LedgeColors.Border, RoundedCornerShape(9.dp))
                            .clickable { brushSize = sizeVal }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isConnected) "Canlı LED + Ekran Önizleme" else "Ekran Önizlemesi (LED bağlı değil)",
                    color = if (isConnected) LedgeColors.Success else LedgeColors.Warning,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = { onTogglePlayback(smoothPlayback) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPlayingStrip) LedgeColors.Danger else uiAccent,
                    contentColor = if (isPlayingStrip) Color.White else Color(0xFF06080F)
                )
            ) {
                Icon(
                    imageVector = if (isPlayingStrip) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isPlayingStrip -> "Önizlemeyi / Oynatmayı Durdur"
                        isConnected -> "Önizle & Şeritte Oynat"
                        else -> "Ekran Önizlemesini Başlat"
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
