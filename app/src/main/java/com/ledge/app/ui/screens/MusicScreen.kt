package com.ledge.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ledge.app.audio.AudioSource
import com.ledge.app.audio.MusicMode
import com.ledge.app.audio.MusicSyncEngine
import com.ledge.app.audio.MusicUiState
import com.ledge.app.media.NowPlayingInfo
import com.ledge.app.media.NowPlayingState
import com.ledge.app.ui.components.SpectrumVisualizer
import com.ledge.app.ui.theme.LedgeColors

@Composable
fun MusicScreen(
    isConnected: Boolean,
    txCount: Long,
    musicState: MusicUiState,
    nowPlaying: NowPlayingInfo,
    onSelectSource: (AudioSource) -> Unit,
    onToggleSync: () -> Unit,
    onSelectMode: (MusicMode) -> Unit,
    onSelectPalette: (String) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onSmoothingChange: (Float) -> Unit,
    onMinBrightnessChange: (Int) -> Unit,
    onToggleHardwareMic: (Boolean) -> Unit,
    onHardwareMicSensitivityChange: (Int) -> Unit
) {
    val context = LocalContext.current
    val previewColor = Color(musicState.previewR, musicState.previewG, musicState.previewB)
    val uiAccent = LedgeColors.DefaultAccent
    val notifAccessGranted = NowPlayingState.isNotificationAccessEnabled(context)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SpectrumVisualizer(
            bars = musicState.bars,
            accentColor = previewColor,
            isActive = musicState.isActive,
            isBeatFlash = musicState.isBeatFlash
        )

        // Live signal & BLE TX status strip
        if (musicState.isActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LedgeColors.Surface)
                    .border(1.dp, LedgeColors.Border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (musicState.signalActive) LedgeColors.Success else LedgeColors.Warning)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (musicState.signalActive) {
                            "${musicState.source.label} • Ses alınıyor"
                        } else {
                            "${musicState.source.label} • Ses bekleniyor"
                        },
                        color = LedgeColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    text = if (isConnected) "TX: $txCount" else "Bağlı değil",
                    color = LedgeColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        // 3-way Source switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AudioSource.entries.forEach { src ->
                val selected = musicState.source == src
                val icon = when (src) {
                    AudioSource.DIRECT_MIX -> Icons.Rounded.MusicNote
                    AudioSource.MICROPHONE -> Icons.Rounded.Mic
                    AudioSource.SYSTEM_AUDIO -> Icons.Rounded.SurroundSound
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) LedgeColors.SurfaceElevated else Color.Transparent)
                        .clickable { onSelectSource(src) }
                        .padding(vertical = 9.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) uiAccent else LedgeColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = src.label,
                        color = if (selected) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Start / Stop button
        Button(
            onClick = onToggleSync,
            enabled = isConnected || musicState.isActive,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (musicState.isActive) LedgeColors.Danger else uiAccent,
                contentColor = if (musicState.isActive) Color.White else Color(0xFF06080F),
                disabledContainerColor = LedgeColors.SurfaceElevated,
                disabledContentColor = LedgeColors.TextSecondary
            )
        ) {
            Icon(
                imageVector = if (musicState.isActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = null
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    musicState.isActive -> "Senkronizasyonu Durdur"
                    !isConnected -> "Önce LED'e Bağlan"
                    musicState.source == AudioSource.DIRECT_MIX -> "Direkt Müzik ile Başlat"
                    musicState.source == AudioSource.MICROPHONE -> "Mikrofon ile Başlat"
                    else -> "Sistem Sesi ile Başlat"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }

        musicState.statusHint?.let { hint ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LedgeColors.Warning.copy(alpha = 0.14f))
                    .border(1.dp, LedgeColors.Warning.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(text = hint, color = Color(0xFFFFDF99), fontSize = 12.sp)
            }
        }

        musicState.errorMessage?.let { err ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LedgeColors.Danger.copy(alpha = 0.14f))
                    .border(1.dp, LedgeColors.Danger.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(text = err, color = Color(0xFFFFB4B4), fontSize = 13.sp)
            }
        }

        // Now Playing Album Art Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .clickable {
                    if (!notifAccessGranted) {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    } else {
                        onSelectPalette(MusicSyncEngine.ALBUM_ART_PALETTE_ID)
                    }
                }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (nowPlaying.albumArt != null) {
                Image(
                    bitmap = nowPlaying.albumArt.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LedgeColors.SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = null,
                        tint = uiAccent
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nowPlaying.title ?: if (notifAccessGranted) "Şarkı bekleniyor..." else "Albüm Kapağı Paleti",
                    color = LedgeColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = nowPlaying.artist ?: if (notifAccessGranted) "Çalan şarkının renklerini otomatik çeker" else "Dokun ve Bildirim Erişimini aç",
                    color = LedgeColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (nowPlaying.paletteColors.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    nowPlaying.paletteColors.forEach { (r, g, b) ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Color(r, g, b))
                        )
                    }
                }
            }
        }

        // Music Modes
        Text(
            text = "Tepki Modu (${MusicMode.entries.size})",
            color = LedgeColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        MusicMode.entries.chunked(2).forEach { rowModes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowModes.forEach { mode ->
                    val selected = musicState.mode == mode
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) uiAccent.copy(alpha = 0.16f) else LedgeColors.Surface)
                            .border(
                                1.dp,
                                if (selected) uiAccent else LedgeColors.Border,
                                RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectMode(mode) }
                            .padding(14.dp)
                    ) {
                        Text(
                            text = mode.label,
                            color = LedgeColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = mode.subtitle,
                            color = LedgeColors.TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 2
                        )
                    }
                }
                if (rowModes.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Palette selector
        Text(
            text = "Müzik Renk Paletleri (${MusicSyncEngine.palettes.size})",
            color = LedgeColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MusicSyncEngine.palettes.forEach { palette ->
                val selected = musicState.selectedPaletteId == palette.id
                val paletteColors = if (palette.isAlbumArt && nowPlaying.paletteColors.isNotEmpty()) {
                    nowPlaying.paletteColors
                } else {
                    palette.colors
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(LedgeColors.Surface)
                        .border(
                            1.5.dp,
                            if (selected) uiAccent else LedgeColors.Border,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelectPalette(palette.id) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(78.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                Brush.horizontalGradient(
                                    paletteColors.map { Color(it.first, it.second, it.third) }
                                )
                            )
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = palette.name,
                        color = if (selected) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                    Text(
                        text = palette.genre,
                        color = LedgeColors.TextSecondary.copy(alpha = 0.78f),
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Tuning sliders
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LabeledSlider(
                label = "Bas / Ses Hassasiyeti",
                valueText = "%${(musicState.sensitivity * 100).toInt()}",
                value = musicState.sensitivity,
                range = 0.1f..1f,
                accent = uiAccent,
                onValueChange = onSensitivityChange
            )
            LabeledSlider(
                label = "Yumuşatma (Göz yormaz)",
                valueText = "%${(musicState.smoothing * 100).toInt()}",
                value = musicState.smoothing,
                range = 0.05f..0.92f,
                accent = uiAccent,
                onValueChange = onSmoothingChange
            )
            LabeledSlider(
                label = "Minimum Parlaklık",
                valueText = "%${musicState.minBrightness}",
                value = musicState.minBrightness.toFloat(),
                range = 0f..80f,
                accent = uiAccent,
                onValueChange = { onMinBrightnessChange(it.toInt()) }
            )
        }

        // Built-in controller mic fallback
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = LedgeColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Kontrolcü Dahili Mikrofonu",
                            color = LedgeColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Telefon olmadan LED kutusunun mikrofonu",
                            color = LedgeColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Switch(
                    checked = musicState.hardwareMicEnabled,
                    onCheckedChange = onToggleHardwareMic,
                    enabled = isConnected,
                    colors = SwitchDefaults.colors(checkedTrackColor = uiAccent)
                )
            }
            if (musicState.hardwareMicEnabled) {
                Spacer(Modifier.height(8.dp))
                LabeledSlider(
                    label = "Donanım Mikrofon Hassasiyeti",
                    valueText = "%${musicState.hardwareMicSensitivity}",
                    value = musicState.hardwareMicSensitivity.toFloat(),
                    range = 1f..100f,
                    accent = uiAccent,
                    onValueChange = { onHardwareMicSensitivityChange(it.toInt()) }
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = LedgeColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = LedgeColors.TextSecondary, fontSize = 13.sp)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accent,
                inactiveTrackColor = LedgeColors.SurfaceElevated
            )
        )
    }
}
