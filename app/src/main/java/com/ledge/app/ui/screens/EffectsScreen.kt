package com.ledge.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ledge.app.ble.BleState
import com.ledge.app.data.CustomEffect
import com.ledge.app.data.CustomEffectStyle
import com.ledge.app.effects.EffectGroup
import com.ledge.app.effects.EffectPreviewFrame
import com.ledge.app.effects.SoftwareEffect
import com.ledge.app.protocol.HardwareEffect
import com.ledge.app.protocol.MelkProtocol
import com.ledge.app.ui.theme.LedgeColors

private enum class EffectSection {
    SMART,
    ZENGGE,
    DESIGNER,
    EXPLORER,
    HARDWARE
}

@Composable
fun EffectsScreen(
    bleState: BleState,
    activeSoftwareEffect: SoftwareEffect?,
    activeCustomEffectId: String?,
    previewFrame: EffectPreviewFrame,
    customEffects: List<CustomEffect>,
    activeHardwareEffectKey: String?,
    favoriteKeys: Set<String>,
    onStartSoftwareEffect: (SoftwareEffect) -> Unit,
    onStopSoftwareEffect: () -> Unit,
    onStartCustomEffect: (CustomEffect) -> Unit,
    onPreviewCustomEffect: (colors: List<Int>, style: CustomEffectStyle) -> Unit,
    onSaveCustomEffect: (name: String, colors: List<Int>, style: CustomEffectStyle) -> Unit,
    onDeleteCustomEffect: (String) -> Unit,
    onTriggerHardwareEffect: (modeId: Int, subType: Int) -> Unit,
    onToggleFavorite: (HardwareEffect) -> Unit,
    onSpeedChanged: (Int) -> Unit
) {
    val enabled = bleState.isConnected
    val accent = LedgeColors.DefaultAccent

    // Collapsible accordion state — clean list of headers, tap to expand
    var expandedSection by remember { mutableStateOf<EffectSection?>(null) }

    var probeMode by remember { mutableIntStateOf(0x87) }
    var probeSubType by remember { mutableIntStateOf(0x03) }
    var zenggeFilter by remember { mutableIntStateOf(0) }

    // Custom effect designer state (simple: name + 2..6 colors + 9 transition styles)
    var designName by remember { mutableStateOf("") }
    var designStyle by remember { mutableStateOf(CustomEffectStyle.FADE) }
    val designColors = remember {
        mutableStateListOf(0xFF00E5FF.toInt(), 0xFF8B5CF6.toInt(), 0xFFFF2094.toInt())
    }
    val isPreviewing = activeCustomEffectId == "__preview__"

    val smartEffects = remember {
        SoftwareEffect.entries.filter { it.group == EffectGroup.SMART }
    }
    val allZenggeEffects = remember {
        SoftwareEffect.entries.filter { it.group != EffectGroup.SMART }
    }
    val classicCount = remember {
        SoftwareEffect.entries.count { it.group == EffectGroup.ZENGGE_CLASSIC }
    }
    val sceneCount = remember {
        SoftwareEffect.entries.count { it.group == EffectGroup.ZENGGE_SCENE }
    }
    val visibleZenggeEffects = remember(zenggeFilter) {
        when (zenggeFilter) {
            1 -> allZenggeEffects.filter { it.group == EffectGroup.ZENGGE_CLASSIC }
            2 -> allZenggeEffects.filter { it.group == EffectGroup.ZENGGE_SCENE }
            else -> allZenggeEffects
        }
    }

    fun toggleSection(sec: EffectSection) {
        expandedSection = if (expandedSection == sec) null else sec
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Speed control card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Efekt Hızı", color = LedgeColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                Text("%${bleState.speed}", color = LedgeColors.TextSecondary, fontSize = 14.sp)
            }
            Slider(
                value = bleState.speed.toFloat(),
                onValueChange = { onSpeedChanged(it.toInt()) },
                valueRange = 1f..100f,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = accent,
                    inactiveTrackColor = LedgeColors.SurfaceElevated
                )
            )
        }

        // 1. Akıllı Efektler
        AccordionSectionCard(
            title = "Akıllı Efektler",
            subtitle = "Şömine, Nefes, Fırtına, Siber Dalga, Aurora, Polis",
            badge = "${smartEffects.size}",
            icon = Icons.Rounded.AutoAwesome,
            isExpanded = expandedSection == EffectSection.SMART,
            hasActive = activeSoftwareEffect?.group == EffectGroup.SMART,
            onToggle = { toggleSection(EffectSection.SMART) }
        ) {
            SoftwareEffectGrid(
                effects = smartEffects,
                activeEffect = activeSoftwareEffect,
                enabled = enabled,
                onStart = onStartSoftwareEffect,
                onStop = onStopSoftwareEffect
            )
        }

        // 2. Zengge Modları
        AccordionSectionCard(
            title = "Zengge Modları",
            subtitle = "Zengge / Magic Home / Surplife klasik & sahne efektleri",
            badge = "${allZenggeEffects.size}",
            icon = Icons.Rounded.Palette,
            isExpanded = expandedSection == EffectSection.ZENGGE,
            hasActive = activeSoftwareEffect != null && activeSoftwareEffect.group != EffectGroup.SMART,
            onToggle = { toggleSection(EffectSection.ZENGGE) }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to "Tümü (${allZenggeEffects.size})",
                    1 to "Klasik ($classicCount)",
                    2 to "Sahne ($sceneCount)"
                ).forEach { (id, label) ->
                    val selected = zenggeFilter == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accent.copy(alpha = 0.18f) else LedgeColors.SurfaceElevated)
                            .border(1.dp, if (selected) accent else LedgeColors.Border, RoundedCornerShape(12.dp))
                            .clickable { zenggeFilter = id }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SoftwareEffectGrid(
                effects = visibleZenggeEffects,
                activeEffect = activeSoftwareEffect,
                enabled = enabled,
                onStart = onStartSoftwareEffect,
                onStop = onStopSoftwareEffect
            )
        }

        // 3. Kendi Efektini Tasarla (Simple Custom Effect Builder)
        AccordionSectionCard(
            title = "Kendi Efektini Tasarla",
            subtitle = "Renklerini seç, geçiş tarzını belirle ve kaydet",
            badge = if (customEffects.isEmpty()) "Yeni" else "${customEffects.size} kayıtlı",
            icon = Icons.Rounded.Brush,
            isExpanded = expandedSection == EffectSection.DESIGNER,
            hasActive = activeCustomEffectId != null,
            onToggle = { toggleSection(EffectSection.DESIGNER) }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = designName,
                    onValueChange = { designName = it },
                    label = { Text("Efekt adı (örn. Gece Neon)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Selected sequence (tap to remove if > 2)
                Text(
                    text = "Seçili Renk Sırası (${designColors.size}/6 — çıkarmak için dokun)",
                    color = LedgeColors.TextSecondary,
                    fontSize = 11.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    designColors.forEachIndexed { idx, colInt ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(colInt))
                                .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .clickable {
                                    if (designColors.size > 2) {
                                        designColors.removeAt(idx)
                                        if (isPreviewing) {
                                            onPreviewCustomEffect(designColors.toList(), designStyle)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${idx + 1}", color = Color(0xFF06080F), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Simple boxed color palette to add colors
                Text(
                    text = "Renk eklemek için kutuya dokun:",
                    color = LedgeColors.TextSecondary,
                    fontSize = 11.sp
                )
                val addableSwatches = remember { MelkProtocol.boxPalette.filterNot { it.isOff } }
                addableSwatches.chunked(6).forEach { rowSwatches ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowSwatches.forEach { sw ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(sw.colorInt))
                                    .border(1.dp, LedgeColors.Border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (designColors.size < 6) {
                                            designColors.add(sw.colorInt)
                                            if (isPreviewing) {
                                                onPreviewCustomEffect(designColors.toList(), designStyle)
                                            }
                                        }
                                    }
                            )
                        }
                        repeat(6 - rowSwatches.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // Style grid (3x3 — 9 distinct transition modes)
                Text(
                    text = "Geçiş / Efekt Tarzı",
                    color = LedgeColors.TextSecondary,
                    fontSize = 11.sp
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CustomEffectStyle.entries.chunked(3).forEach { rowStyles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowStyles.forEach { st ->
                                val selected = designStyle == st
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (selected) accent.copy(alpha = 0.2f) else LedgeColors.SurfaceElevated)
                                        .border(1.dp, if (selected) accent else LedgeColors.Border, RoundedCornerShape(11.dp))
                                        .clickable {
                                            designStyle = st
                                            if (isPreviewing && designColors.size >= 2) {
                                                onPreviewCustomEffect(designColors.toList(), st)
                                            }
                                        }
                                        .padding(vertical = 9.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = st.label,
                                        color = if (selected) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            repeat(3 - rowStyles.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Text(
                    text = "${designStyle.label}: ${designStyle.description}",
                    color = accent,
                    fontSize = 11.sp
                )

                // Live Effect Preview Bar (works both offline in-app and live on BLE strip!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LedgeColors.SurfaceElevated)
                        .border(
                            1.dp,
                            if (isPreviewing || activeCustomEffectId != null) accent.copy(alpha = 0.65f) else LedgeColors.Border,
                            RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPreviewing) "Canlı Önizleme Aktif" else "Renk Akışı Önizleme",
                            color = LedgeColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                previewFrame.isActive && activeCustomEffectId != null -> "%${previewFrame.brightness}"
                                enabled -> "Canlı LED + Ekran"
                                else -> "Ekran Önizlemesi"
                            },
                            color = if (previewFrame.isActive && activeCustomEffectId != null) accent else LedgeColors.TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    val showLive = previewFrame.isActive && activeCustomEffectId != null
                    val liveColor = if (showLive) {
                        val a = (previewFrame.brightness / 100f).coerceIn(0f, 1f)
                        Color(previewFrame.r, previewFrame.g, previewFrame.b).copy(alpha = a)
                    } else {
                        Color.Transparent
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(LedgeColors.Background)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (showLive) {
                                        Brush.horizontalGradient(
                                            listOf(
                                                liveColor.copy(alpha = (liveColor.alpha * 0.72f)),
                                                liveColor,
                                                liveColor.copy(alpha = (liveColor.alpha * 0.72f))
                                            )
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            designColors.map { Color(it) }.ifEmpty { listOf(accent, accent) }
                                        )
                                    }
                                )
                        )
                    }
                }

                // Preview / Stop + Save (Preview works offline too!)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isPreviewing) {
                        Button(
                            onClick = onStopSoftwareEffect,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = LedgeColors.Danger, contentColor = Color.White)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Durdur", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onPreviewCustomEffect(designColors.toList(), designStyle) },
                            enabled = designColors.size >= 2,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = LedgeColors.TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Önizle", color = LedgeColors.TextPrimary, fontSize = 13.sp)
                        }
                    }
                    Button(
                        onClick = {
                            val title = designName.trim().ifEmpty { "Özel Efekt ${customEffects.size + 1}" }
                            onSaveCustomEffect(title, designColors.toList(), designStyle)
                            designName = ""
                        },
                        enabled = designColors.size >= 2,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06080F))
                    ) {
                        Text("Kaydet", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                // Saved Custom Effects
                if (customEffects.isNotEmpty()) {
                    Text(
                        text = "Kayıtlı Özel Efektlerin",
                        color = LedgeColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    customEffects.forEach { ef ->
                        val active = activeCustomEffectId == ef.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) accent.copy(alpha = 0.16f) else LedgeColors.SurfaceElevated)
                                .border(1.dp, if (active) accent else LedgeColors.Border, RoundedCornerShape(14.dp))
                                .clickable(enabled = enabled) {
                                    if (active) onStopSoftwareEffect() else onStartCustomEffect(ef)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ef.name, color = LedgeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ef.colors.forEach { c ->
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .clip(CircleShape)
                                                .background(Color(c))
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text(ef.style.label, color = LedgeColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                            IconButton(onClick = { onDeleteCustomEffect(ef.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Sil", tint = LedgeColors.TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // 4. Efekt Keşfet (Human-readable names instead of bare hex!)
        AccordionSectionCard(
            title = "Efekt Keşfet (Canlı Test)",
            subtitle = "MELK-OA10 gömülü modlarını isimleriyle sırayla dene",
            badge = "256 mod",
            icon = Icons.Rounded.Tune,
            isExpanded = expandedSection == EffectSection.EXPLORER,
            hasActive = false,
            onToggle = { toggleSection(EffectSection.EXPLORER) }
        ) {
            val friendlyName = MelkProtocol.describeMode(probeMode, probeSubType)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0x03 to "Klasik Seri", 0x06 to "Adresli Senfoni").forEach { (sub, label) ->
                        val selected = probeSubType == sub
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) accent.copy(alpha = 0.2f) else LedgeColors.SurfaceElevated)
                                .border(1.dp, if (selected) accent else LedgeColors.Border, RoundedCornerShape(12.dp))
                                .clickable(enabled = enabled) {
                                    probeSubType = sub
                                    onTriggerHardwareEffect(probeMode, probeSubType)
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = LedgeColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = enabled,
                        onClick = {
                            probeMode = (probeMode - 1) and 0xFF
                            onTriggerHardwareEffect(probeMode, probeSubType)
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(LedgeColors.SurfaceElevated)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Önceki", tint = LedgeColors.TextPrimary)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .clickable(enabled = enabled) {
                                onTriggerHardwareEffect(probeMode, probeSubType)
                            }
                    ) {
                        Text(
                            text = friendlyName,
                            color = LedgeColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Mod #${probeMode + 1} • dokun & şeride gönder",
                            color = accent,
                            fontSize = 11.sp
                        )
                    }

                    IconButton(
                        enabled = enabled,
                        onClick = {
                            probeMode = (probeMode + 1) and 0xFF
                            onTriggerHardwareEffect(probeMode, probeSubType)
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(LedgeColors.SurfaceElevated)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Sonraki", tint = LedgeColors.TextPrimary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    val explorerEffect = HardwareEffect(
                        modeId = probeMode,
                        subType = probeSubType,
                        name = friendlyName,
                        category = if (probeSubType == 0x06) "Adresli" else "Klasik"
                    )
                    val isFav = favoriteKeys.contains(explorerEffect.key)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LedgeColors.SurfaceElevated)
                            .clickable { onToggleFavorite(explorerEffect) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = if (isFav) LedgeColors.Warning else LedgeColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isFav) "Favoride" else "Favorilere Ekle",
                            color = LedgeColors.TextPrimary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // 5. Donanım Efektleri (MELK-OA10)
        AccordionSectionCard(
            title = "Donanım Efektleri (MELK-OA10)",
            subtitle = "Kontrolcünün içindeki hazır efektler ve favoriler",
            badge = "${MelkProtocol.hardwareEffects.size}",
            icon = Icons.Rounded.Star,
            isExpanded = expandedSection == EffectSection.HARDWARE,
            hasActive = activeHardwareEffectKey != null,
            onToggle = { toggleSection(EffectSection.HARDWARE) }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val favoriteItems = MelkProtocol.hardwareEffects.filter { favoriteKeys.contains(it.key) }
                if (favoriteItems.isNotEmpty()) {
                    Text("Favoriler", color = LedgeColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    favoriteItems.chunked(2).forEach { rowItems ->
                        HardwareEffectRow(rowItems, activeHardwareEffectKey, favoriteKeys, accent, enabled, onTriggerHardwareEffect, onToggleFavorite)
                    }
                }
                MelkProtocol.hardwareEffects.chunked(2).forEach { rowItems ->
                    HardwareEffectRow(rowItems, activeHardwareEffectKey, favoriteKeys, accent, enabled, onTriggerHardwareEffect, onToggleFavorite)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AccordionSectionCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    isExpanded: Boolean,
    hasActive: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val accent = LedgeColors.DefaultAccent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LedgeColors.Surface)
            .border(
                width = 1.dp,
                color = if (isExpanded || hasActive) accent.copy(alpha = 0.55f) else LedgeColors.Border,
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isExpanded || hasActive) accent.copy(alpha = 0.16f) else LedgeColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isExpanded || hasActive) accent else LedgeColors.TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = title,
                        color = LedgeColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (hasActive) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(LedgeColors.Success)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    color = LedgeColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(LedgeColors.SurfaceElevated)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(badge, color = LedgeColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = LedgeColors.TextSecondary
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SoftwareEffectGrid(
    effects: List<SoftwareEffect>,
    activeEffect: SoftwareEffect?,
    enabled: Boolean,
    onStart: (SoftwareEffect) -> Unit,
    onStop: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        effects.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { effect ->
                    val selected = activeEffect == effect
                    val effColor = Color(effect.accentHex)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) effColor.copy(alpha = 0.18f) else LedgeColors.SurfaceElevated)
                            .border(
                                1.2.dp,
                                if (selected) effColor else LedgeColors.Border,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable(enabled = enabled) {
                                if (selected) onStop() else onStart(effect)
                            }
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(effColor)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = effect.title,
                                color = if (enabled) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = effect.subtitle,
                            color = LedgeColors.TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HardwareEffectRow(
    items: List<HardwareEffect>,
    activeKey: String?,
    favoriteKeys: Set<String>,
    accent: Color,
    enabled: Boolean,
    onTrigger: (Int, Int) -> Unit,
    onToggleFavorite: (HardwareEffect) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { effect ->
            val selected = activeKey == effect.key
            val isFav = favoriteKeys.contains(effect.key)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) accent.copy(alpha = 0.16f) else LedgeColors.SurfaceElevated)
                    .border(1.dp, if (selected) accent else LedgeColors.Border, RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled) { onTrigger(effect.modeId, effect.subType) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = effect.name,
                        color = if (enabled) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = effect.category,
                        color = LedgeColors.TextSecondary,
                        fontSize = 10.sp
                    )
                }
                IconButton(
                    onClick = { onToggleFavorite(effect) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Favori",
                        tint = if (isFav) LedgeColors.Warning else LedgeColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (items.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}
