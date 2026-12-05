package com.mog30.qschameleon.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mog30.qschameleon.core.theme.ColorMath
import kotlin.math.roundToInt

private val PRESET_COLORS = listOf(
    0xFF1E2638.toInt(), // Obsidian Blue
    0xFF162C28.toInt(), // Deep Emerald
    0xFF282138.toInt(), // Slate Violet
    0xFF341E24.toInt(), // Burgundy Dusk
    0xFF1A2A32.toInt(), // Charcoal Teal
    0xFF33291A.toInt(), // Amber Night
    0xFF3B82F6.toInt(), // Pixel Ocean
    0xFF101215.toInt()  // Pure Pitch
)

@Composable
fun ColorPickerSection(
    colorArgb: Int,
    tileRadiusDp: Float,
    onColorChange: (Int) -> Unit
) {
    val r = ColorMath.red(colorArgb)
    val g = ColorMath.green(colorArgb)
    val b = ColorMath.blue(colorArgb)
    val readableFg = ColorMath.bestReadableOn(colorArgb)

    var hexText by remember { mutableStateOf(ColorMath.toHexRgb(colorArgb)) }
    LaunchedEffect(colorArgb) {
        val canonical = ColorMath.toHexRgb(colorArgb)
        if (ColorMath.parseHexOrNull(hexText) != (colorArgb or 0xFF000000.toInt())) {
            hexText = canonical
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(tileRadiusDp.dp))
                .background(Color(colorArgb or 0xFF000000.toInt()))
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = "Active Pixel Tile Preview (${ColorMath.toHexRgb(colorArgb)})",
                color = Color(readableFg),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PRESET_COLORS.forEach { preset ->
                val isSelected = (preset and 0x00FFFFFF) == (colorArgb and 0x00FFFFFF)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(preset))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onColorChange(preset) }
                )
            }
        }

        OutlinedTextField(
            value = hexText,
            onValueChange = { text ->
                hexText = text
                ColorMath.parseHexOrNull(text)?.let { parsed ->
                    onColorChange(parsed or 0xFF000000.toInt())
                }
            },
            label = { Text("HEX (#RRGGBB)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        ChannelSlider("Red", r) { newR -> onColorChange(ColorMath.argb(0xFF, newR, g, b)) }
        ChannelSlider("Green", g) { newG -> onColorChange(ColorMath.argb(0xFF, r, newG, b)) }
        ChannelSlider("Blue", b) { newB -> onColorChange(ColorMath.argb(0xFF, r, g, newB)) }
    }
}

@Composable
private fun ChannelSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    Column {
        Text("$label: $value", style = MaterialTheme.typography.bodySmall)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f
        )
    }
}
