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
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ledge.app.ble.BleState
import com.ledge.app.data.LedScene
import com.ledge.app.ui.components.ColorWheel
import com.ledge.app.ui.theme.LedgeColors

@Composable
fun ColorScreen(
    bleState: BleState,
    scenes: List<LedScene>,
    onColorSelected: (r: Int, g: Int, b: Int) -> Unit,
    onKelvinSelected: (Int) -> Unit,
    onBrightnessChanged: (Int) -> Unit,
    onSceneSelected: (LedScene) -> Unit,
    onSaveScene: (String) -> Unit,
    onDeleteScene: (String) -> Unit
) {
    val enabled = bleState.isConnected
    val currentColor = Color(bleState.currentR, bleState.currentG, bleState.currentB)
    val uiAccent = LedgeColors.DefaultAccent
    var kelvinSlider by remember { mutableFloatStateOf(4000f) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var newSceneName by remember { mutableStateOf("") }

    val quickSwatches = remember {
        listOf(
            Triple(255, 46, 84),
            Triple(255, 130, 0),
            Triple(255, 224, 51),
            Triple(0, 230, 118),
            Triple(0, 229, 255),
            Triple(68, 102, 255),
            Triple(168, 85, 247),
            Triple(255, 244, 224)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Live LED strip glow bar preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(
                    Brush.horizontalGradient(
                        if (enabled && bleState.isPowerOn) {
                            listOf(
                                currentColor.copy(alpha = (bleState.brightness / 100f).coerceIn(0.25f, 1f)),
                                Color.White.copy(alpha = 0.55f * (bleState.brightness / 100f)),
                                currentColor.copy(alpha = (bleState.brightness / 100f).coerceIn(0.25f, 1f))
                            )
                        } else {
                            listOf(LedgeColors.SurfaceElevated, LedgeColors.Border, LedgeColors.SurfaceElevated)
                        }
                    )
                )
        )

        // Color Wheel Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(26.dp))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            ColorWheel(
                selectedColor = currentColor,
                enabled = enabled,
                onColorSelected = onColorSelected,
                modifier = Modifier.fillMaxWidth(0.76f)
            )
        }

        // Quick swatches
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            quickSwatches.forEach { (r, g, b) ->
                val swatch = Color(r, g, b)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(swatch.copy(alpha = if (enabled) 1f else 0.35f))
                        .border(
                            width = 2.dp,
                            color = if (bleState.currentR == r && bleState.currentG == g && bleState.currentB == b) {
                                Color.White
                            } else {
                                LedgeColors.Border
                            },
                            shape = CircleShape
                        )
                        .clickable(enabled = enabled) { onColorSelected(r, g, b) }
                )
            }
        }

        // Brightness + White Temperature card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(LedgeColors.Surface)
                .border(1.dp, LedgeColors.Border, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BrightnessHigh,
                        contentDescription = null,
                        tint = if (enabled) uiAccent else LedgeColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Parlaklık",
                        color = LedgeColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
                Text(
                    text = "%${bleState.brightness}",
                    color = LedgeColors.TextSecondary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                )
            }
            Slider(
                value = bleState.brightness.toFloat(),
                onValueChange = { onBrightnessChanged(it.toInt()) },
                valueRange = 1f..100f,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = uiAccent,
                    inactiveTrackColor = LedgeColors.SurfaceElevated
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = Color(0xFFFFD580),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Beyaz Sıcaklığı",
                        color = LedgeColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
                Text(
                    text = "${kelvinSlider.toInt()}K",
                    color = LedgeColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFFFF9329), Color(0xFFFFF4E0), Color(0xFFCDE6FF))
                        )
                    )
            )
            Slider(
                value = kelvinSlider,
                onValueChange = {
                    kelvinSlider = it
                    onKelvinSelected(it.toInt())
                },
                valueRange = 2000f..9000f,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent
                )
            )
        }

        // Scenes section
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Sahneler",
                color = LedgeColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(LedgeColors.SurfaceElevated)
                    .clickable(enabled = enabled) { showSaveDialog = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = if (enabled) currentColor else LedgeColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Kaydet",
                    color = if (enabled) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        val chunked = scenes.chunked(2)
        chunked.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { scene ->
                    val swatch = Color(scene.colorInt)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(LedgeColors.Surface)
                            .border(1.dp, LedgeColors.Border, RoundedCornerShape(18.dp))
                            .clickable(enabled = enabled) { onSceneSelected(scene) }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(swatch.copy(alpha = if (enabled) 1f else 0.35f))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = scene.name,
                                color = if (enabled) LedgeColors.TextPrimary else LedgeColors.TextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "%${scene.brightness}",
                                color = LedgeColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        if (scene.isCustom) {
                            IconButton(
                                onClick = { onDeleteScene(scene.id) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Sil",
                                    tint = LedgeColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = LedgeColors.Surface,
            title = { Text("Sahne Kaydet", color = LedgeColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newSceneName,
                    onValueChange = { newSceneName = it },
                    label = { Text("Sahne adı (örn. Film Gecesi)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveScene(newSceneName)
                        newSceneName = ""
                        showSaveDialog = false
                    }
                ) {
                    Text("Kaydet", color = uiAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("İptal", color = LedgeColors.TextSecondary)
                }
            }
        )
    }
}
