package com.mog30.qschameleon

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.mog30.qschameleon.core.config.ModuleConfig
import com.mog30.qschameleon.core.config.SkinId
import com.mog30.qschameleon.core.config.TintMode
import com.mog30.qschameleon.data.ConfigRepository
import com.mog30.qschameleon.data.FrameworkStatus
import com.mog30.qschameleon.hook.compat.OneUiEnvironment
import com.mog30.qschameleon.ui.theme.QsChameleonTheme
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

            SectionCard(title = "Core") {
                SwitchRow(
                    title = "Enable module",
                    checked = config.moduleEnabled,
                    onCheckedChange = { enabled -> onUpdate { it.copy(moduleEnabled = enabled) } }
                )
                Spacer(Modifier.height(8.dp))
                Text("Skin engine", style = MaterialTheme.typography.labelLarge)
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
            }

            SectionCard(title = "Backdrop Blur & Tint (Stage 2 Skeleton)") {
                SwitchRow(
                    title = "Override shade blur",
                    checked = config.blur.enabled,
                    onCheckedChange = { enabled ->
                        onUpdate { it.copy(blur = it.blur.copy(enabled = enabled)) }
                    }
                )
                Text("Max blur radius: ${config.blur.maxRadiusPx} px")
                Slider(
                    value = config.blur.maxRadiusPx.toFloat(),
                    onValueChange = { v ->
                        onUpdate { it.copy(blur = it.blur.copy(maxRadiusPx = v.roundToInt())) }
                    },
                    valueRange = 20f..220f
                )
                Text("Tint mode", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TintMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.tint.mode == mode,
                            onClick = { onUpdate { it.copy(tint = it.tint.copy(mode = mode)) } },
                            label = { Text(mode.key) }
                        )
                    }
                }
                Text("Scrim alpha: ${(config.tint.scrimAlpha * 100).roundToInt()}%")
                Slider(
                    value = config.tint.scrimAlpha,
                    onValueChange = { v ->
                        onUpdate { it.copy(tint = it.tint.copy(scrimAlpha = v)) }
                    },
                    valueRange = 0f..0.75f
                )
            }

            SectionCard(title = "Diagnostics & Safety") {
                SwitchRow(
                    title = "Debug logging (LSPosed log)",
                    checked = config.debugLogging,
                    onCheckedChange = { enabled -> onUpdate { it.copy(debugLogging = enabled) } }
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        onResetSafeMode()
                        Toast.makeText(context, "Safe Mode token updated", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Reset Safe Mode")
                    }
                    Button(onClick = {
                        val ok = onRestartSystemUi()
                        val msg = if (ok) "SystemUI restarted" else "Root permission denied"
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Restart SystemUI")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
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
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
