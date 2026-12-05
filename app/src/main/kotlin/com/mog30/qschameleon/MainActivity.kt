package com.mog30.qschameleon

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mog30.qschameleon.core.config.BlurMode
import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.data.ConfigRepository
import com.mog30.qschameleon.data.FrameworkStatus
import com.mog30.qschameleon.hook.compat.OneUiEnvironment
import com.mog30.qschameleon.ui.components.ColorPickerSection
import com.mog30.qschameleon.ui.theme.QsChameleonTheme
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var repository: ConfigRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = ConfigRepository(this).apply { bindService() }

        setContent {
            QsChameleonTheme {
                val config by repository.config.collectAsState()
                val status by repository.frameworkStatus.collectAsState()
                val env = remember { OneUiEnvironment.detect() }

                DashboardScreen(
                    config = config,
                    status = status,
                    env = env,
                    onUpdate = repository::update,
                    onResetDefaults = repository::resetToPixelDefaults,
                    onResetSafeMode = repository::resetSafeMode,
                    onRestartSystemUi = repository::restartSystemUi
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardScreen(
    config: ModuleConfig,
    status: FrameworkStatus,
    env: OneUiEnvironment,
    onUpdate: ((ModuleConfig) -> ModuleConfig) -> Unit,
    onResetDefaults: () -> Unit,
    onResetSafeMode: () -> Unit,
    onRestartSystemUi: () -> Boolean
) {
    val context = LocalContext.current

    Scaffold(
        topBar = { TopAppBar(title = { Text("QS-Chameleon") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusCard(status = status, env = env)

            SectionCard(title = "Core & Skin Engine") {
                SwitchRow(
                    title = "Enable QS-Chameleon",
                    checked = config.moduleEnabled,
                    onCheckedChange = { enabled -> onUpdate { it.copy(moduleEnabled = enabled) } }
                )
                Text("Active skin", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = config.skinId == SkinId.PIXEL,
                        onClick = { onUpdate { it.copy(skinId = SkinId.PIXEL) } },
                        label = { Text("Pixel") }
                    )
                    FilterChip(
                        selected = config.skinId == SkinId.COLOR_OS_GLASS,
                        enabled = false,
                        onClick = {},
                        label = { Text("ColorOS Glass (Stage 4)") }
                    )
                }
                OutlinedButton(
                    onClick = {
                        onResetDefaults()
                        Toast.makeText(context, "Restored Pixel 1:1 defaults", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reset to Pixel 1:1 Defaults")
                }
            }

            SectionCard(title = "Backdrop Blur") {
                Text("Blur mode", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChipOption("Pixel Blur", config.blur.mode == BlurMode.PIXEL) {
                        onUpdate { it.copy(blur = it.blur.copy(mode = BlurMode.PIXEL)) }
                    }
                    ChipOption("Stock Samsung", config.blur.mode == BlurMode.STOCK) {
                        onUpdate { it.copy(blur = it.blur.copy(mode = BlurMode.STOCK)) }
                    }
                    ChipOption("Transparent (0%)", config.blur.mode == BlurMode.TRANSPARENT) {
                        onUpdate { it.copy(blur = it.blur.copy(mode = BlurMode.TRANSPARENT)) }
                    }
                }

                if (config.blur.mode == BlurMode.PIXEL) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Max blur radius: ${config.blur.maxRadiusPx} px")
                    Slider(
                        value = config.blur.maxRadiusPx.toFloat(),
                        onValueChange = { v ->
                            onUpdate { it.copy(blur = it.blur.copy(maxRadiusPx = v.roundToInt())) }
                        },
                        valueRange = 20f..240f
                    )
                    Text(String.format(Locale.US, "Backdrop saturation: %.2fx", config.blur.saturation))
                    Slider(
                        value = config.blur.saturation,
                        onValueChange = { v ->
                            onUpdate { it.copy(blur = it.blur.copy(saturation = v)) }
                        },
                        valueRange = 0.70f..1.85f
                    )
                    Text(String.format(Locale.US, "Expansion curve exponent: %.2f", config.blur.curveExponent))
                    Slider(
                        value = config.blur.curveExponent,
                        onValueChange = { v ->
                            onUpdate { it.copy(blur = it.blur.copy(curveExponent = v)) }
                        },
                        valueRange = 0.40f..1.60f
                    )
                }
            }

            SectionCard(title = "Shade & Material You Tint") {
                Text("Tint source", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChipOption("Material You", config.tint.mode == TintMode.MATERIAL_YOU) {
                        onUpdate { it.copy(tint = it.tint.copy(mode = TintMode.MATERIAL_YOU)) }
                    }
                    ChipOption("Custom Color", config.tint.mode == TintMode.CUSTOM) {
                        onUpdate { it.copy(tint = it.tint.copy(mode = TintMode.CUSTOM)) }
                    }
                    ChipOption("None", config.tint.mode == TintMode.NONE) {
                        onUpdate { it.copy(tint = it.tint.copy(mode = TintMode.NONE)) }
                    }
                }

                if (config.tint.mode != TintMode.NONE) {
                    Text("Shade scrim tint strength: ${(config.tint.scrimAlpha * 100).roundToInt()}%")
                    Slider(
                        value = config.tint.scrimAlpha,
                        onValueChange = { v ->
                            onUpdate { it.copy(tint = it.tint.copy(scrimAlpha = v)) }
                        },
                        valueRange = 0.05f..0.85f
                    )
                }

                Text("QS tile surface opacity: ${(config.tint.tileSurfaceAlpha * 100).roundToInt()}%")
                Slider(
                    value = config.tint.tileSurfaceAlpha,
                    onValueChange = { v ->
                        onUpdate { it.copy(tint = it.tint.copy(tileSurfaceAlpha = v)) }
                    },
                    valueRange = 0.35f..1.0f
                )

                if (config.tint.mode == TintMode.CUSTOM) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    ColorPickerSection(
                        colorArgb = config.tint.customColorArgb,
                        tileRadiusDp = config.styling.tileCornerRadiusDp,
                        onColorChange = { newColor ->
                            onUpdate { it.copy(tint = it.tint.copy(customColorArgb = newColor)) }
                        }
                    )
                }
            }

            SectionCard(title = "Pixel Layout & Geometry") {
                SwitchRow(
                    title = "Style QS Tiles",
                    checked = config.styling.styleTiles,
                    onCheckedChange = { v ->
                        onUpdate { it.copy(styling = it.styling.copy(styleTiles = v)) }
                    }
                )
                if (config.styling.styleTiles) {
                    Text("Tile corner radius: ${config.styling.tileCornerRadiusDp.roundToInt()} dp")
                    Slider(
                        value = config.styling.tileCornerRadiusDp,
                        onValueChange = { v ->
                            onUpdate { it.copy(styling = it.styling.copy(tileCornerRadiusDp = v)) }
                        },
                        valueRange = 10f..40f
                    )
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                SwitchRow(
                    title = "Style QS Bars (Brightness & Containers)",
                    checked = config.styling.styleQsBars,
                    onCheckedChange = { v ->
                        onUpdate { it.copy(styling = it.styling.copy(styleQsBars = v)) }
                    }
                )
                if (config.styling.styleQsBars) {
                    Text("Bar corner radius: ${config.styling.barCornerRadiusDp.roundToInt()} dp")
                    Slider(
                        value = config.styling.barCornerRadiusDp,
                        onValueChange = { v ->
                            onUpdate { it.copy(styling = it.styling.copy(barCornerRadiusDp = v)) }
                        },
                        valueRange = 10f..36f
                    )
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                SwitchRow(
                    title = "Style Notification Cards",
                    checked = config.styling.styleNotifications,
                    onCheckedChange = { v ->
                        onUpdate { it.copy(styling = it.styling.copy(styleNotifications = v)) }
                    }
                )
                if (config.styling.styleNotifications) {
                    SwitchRow(
                        title = "Tint notification surfaces",
                        checked = config.styling.tintNotifications,
                        onCheckedChange = { v ->
                            onUpdate { it.copy(styling = it.styling.copy(tintNotifications = v)) }
                        }
                    )
                    Text("Outer card radius: ${config.styling.notifCornerRadiusDp.roundToInt()} dp")
                    Slider(
                        value = config.styling.notifCornerRadiusDp,
                        onValueChange = { v ->
                            onUpdate { it.copy(styling = it.styling.copy(notifCornerRadiusDp = v)) }
                        },
                        valueRange = 10f..34f
                    )
                    Text("Grouped inner radius: ${config.styling.notifGroupInnerRadiusDp.roundToInt()} dp")
                    Slider(
                        value = config.styling.notifGroupInnerRadiusDp,
                        onValueChange = { v ->
                            onUpdate { it.copy(styling = it.styling.copy(notifGroupInnerRadiusDp = v)) }
                        },
                        valueRange = 2f..16f
                    )
                    Text("Card surface opacity: ${(config.styling.notifSurfaceAlpha * 100).roundToInt()}%")
                    Slider(
                        value = config.styling.notifSurfaceAlpha,
                        onValueChange = { v ->
                            onUpdate { it.copy(styling = it.styling.copy(notifSurfaceAlpha = v)) }
                        },
                        valueRange = 0.45f..1.0f
                    )
                }
            }

            SectionCard(title = "Diagnostics & Safety") {
                SwitchRow(
                    title = "Debug logging (LSPosed log)",
                    checked = config.debugLogging,
                    onCheckedChange = { enabled -> onUpdate { it.copy(debugLogging = enabled) } }
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onResetSafeMode()
                            Toast.makeText(context, "Safe Mode token updated", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset Safe Mode")
                    }
                    Button(
                        onClick = {
                            val ok = onRestartSystemUi()
                            val msg = if (ok) "SystemUI restarted" else "Root permission denied"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Restart SystemUI")
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ChipOption(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) }
    )
}

@Composable
private fun StatusCard(status: FrameworkStatus, env: OneUiEnvironment) {
    val containerColor = if (status.active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (status.active) "LSPosed Active (${status.frameworkName}, API ${status.apiVersion})" else "LSPosed Inactive",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Detected: ${env.displayVersion} -> track=${env.track}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
