package com.ledge.app.ui.screens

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
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ledge.app.ble.BleState
import com.ledge.app.effects.EffectGroup
import com.ledge.app.effects.SoftwareEffect
import com.ledge.app.protocol.HardwareEffect
import com.ledge.app.protocol.MelkProtocol
import com.ledge.app.ui.theme.LedgeColors

@Composable
fun EffectsScreen(
    bleState: BleState,
    activeSoftwareEffect: SoftwareEffect?,
    activeHardwareEffectKey: String?,
    favoriteKeys: Set<String>,
    onStartSoftwareEffect: (SoftwareEffect) -> Unit,
    onStopSoftwareEffect: () -> Unit,
    onTriggerHardwareEffect: (modeId: Int, subType: Int) -> Unit,
    onToggleFavorite: (HardwareEffect) -> Unit,
    onSpeedChanged: (Int) -> Unit
) {
    val enabled = bleState.isConnected
    val accent = LedgeColors.DefaultAccent

    var probeMode by remember { mutableIntStateOf(0x87) }
    var probeSubType by remember { mutableIntStateOf(0x03) }
    // 0 = Tümü, 1 = Klasik, 2 = Sahne
    var zenggeFilter by remember { mutableIntStateOf(0) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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

        // Software Smart Effects
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Akıllı Efektler (Yazılımsal)", color = LedgeColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        SoftwareEffectGrid(
            effects = smartEffects,
            activeEffect = activeSoftwareEffect,
            enabled = enabled,
            onStart = onStartSoftwareEffect,
            onStop = onStopSoftwareEffect
        )

        // Dedicated Zengge Modes section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(LedgeColors.Surface.copy(alpha = 0.65f))
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Zengge Modları",
                        color = LedgeColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Zengge / Magic Home / Surplife klasik & sahne efektleri",
                        color = LedgeColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            // Filter chips: Tümü / Klasik / Sahne
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val chips = listOf(
                    0 to "Tümü (${allZenggeEffects.size})",
                    1 to "Klasik ($classicCount)",
                    2 to "Sahne ($sceneCount)"
                )
                chips.forEach { (id, label) ->
                    val selected = zenggeFilter == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accent.copy(alpha = 0.18f) else LedgeColors.SurfaceElevated)
                            .border(
                                1.dp,
                                if (selected) accent else LedgeColors.Border,
                                RoundedCornerShape(12.dp)
                            )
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

            SoftwareEffectGrid(
                effects = visibleZenggeEffects,
                activeEffect = activeSoftwareEffect,
                enabled = enabled,
                onStart = onStartSoftwareEffect,
                onStop = onStopSoftwareEffect
            )
        }

        // Effect Explorer (live 0x00..0xFF probe for MELK-OA10 firmware modes)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Efekt Keşfet (MELK-OA10 Canlı Test)",
                color = LedgeColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Kontrolcünün tüm gömülü efekt kodlarını sırayla dene, beğendiklerini yıldızla.",
                color = LedgeColors.TextSecondary,
                fontSize = 12.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(0x03 to "0x03 Klasik", 0x06 to "0x06 Adresli").forEach { (sub, label) ->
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
                    modifier = Modifier.clickable(enabled = enabled) {
                        onTriggerHardwareEffect(probeMode, probeSubType)
                    }
                ) {
                    Text(
                        text = "0x%02X".format(probeMode),
                        color = accent,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "sub 0x%02X • dokun & gönder".format(probeSubType),
                        color = LedgeColors.TextSecondary,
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
                    name = "Keşif 0x%02X".format(probeMode),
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

        // Favorites (if any)
        val favoriteItems = MelkProtocol.hardwareEffects.filter { favoriteKeys.contains(it.key) }
        if (favoriteItems.isNotEmpty()) {
            Text("Favori Efektler", color = LedgeColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            favoriteItems.chunked(2).forEach { rowItems ->
                HardwareEffectRow(rowItems, activeHardwareEffectKey, favoriteKeys, accent, enabled, onTriggerHardwareEffect, onToggleFavorite)
            }
        }

        // Hardware Effect Catalog
        Text("Donanım Efektleri (MELK-OA10)", color = LedgeColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        MelkProtocol.hardwareEffects.chunked(2).forEach { rowItems ->
            HardwareEffectRow(rowItems, activeHardwareEffectKey, favoriteKeys, accent, enabled, onTriggerHardwareEffect, onToggleFavorite)
        }

        Spacer(Modifier.height(16.dp))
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
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) effColor.copy(alpha = 0.18f) else LedgeColors.Surface)
                            .border(
                                1.2.dp,
                                if (selected) effColor else LedgeColors.Border,
                                RoundedCornerShape(18.dp)
                            )
                            .clickable(enabled = enabled) {
                                if (selected) onStop() else onStart(effect)
                            }
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(effColor)
                            )
                            Spacer(Modifier.width(8.dp))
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) accent.copy(alpha = 0.16f) else LedgeColors.Surface)
                    .border(1.dp, if (selected) accent else LedgeColors.Border, RoundedCornerShape(16.dp))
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
                        text = "${effect.category} • ${effect.hexLabel}",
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
