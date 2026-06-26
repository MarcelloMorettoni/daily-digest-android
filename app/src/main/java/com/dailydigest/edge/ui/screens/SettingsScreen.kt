package com.dailydigest.edge.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailydigest.edge.BuildConfig
import com.dailydigest.edge.data.Engine
import com.dailydigest.edge.ui.DigestViewModel
import com.dailydigest.edge.ui.ModelState
import com.dailydigest.edge.ui.components.LabeledRow
import com.dailydigest.edge.ui.components.ScreenTitle
import com.dailydigest.edge.ui.components.SectionCard

@Composable
fun SettingsScreen(vm: DigestViewModel) {
    val config by vm.config.collectAsStateWithLifecycle()
    val modelState by vm.modelState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var hfToken by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            // Resolve a display name for the picked file.
            var name = "model.task"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx)
            }
            vm.importModel(uri, name)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Settings", "Everything runs on-device")

        // --- Engine -------------------------------------------------------
        SectionCard("On-device engine") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.model.engine == Engine.LOCAL,
                    onClick = { vm.updateConfig { it.copy(model = it.model.copy(engine = Engine.LOCAL)) } },
                    label = { Text(BuildConfig.LOCAL_ENGINE_LABEL) },
                )
                FilterChip(
                    selected = config.model.engine == Engine.GEMINI_NANO,
                    onClick = { vm.updateConfig { it.copy(model = it.model.copy(engine = Engine.GEMINI_NANO)) } },
                    label = { Text("Gemini Nano") },
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                when (config.model.engine) {
                    Engine.LOCAL -> "${BuildConfig.LOCAL_ENGINE_LABEL}: runs the on-device model bundled with this build, fully offline."
                    Engine.GEMINI_NANO -> "Gemini Nano via AICore. Requires a supported device and the AICore SDK (see README)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // --- Model --------------------------------------------------------
        if (config.model.engine == Engine.LOCAL) {
            SectionCard("Model") {
                LabeledRow("Name", config.model.modelName)
                LabeledRow("File", config.model.modelPath.ifBlank { "— not set —" }.substringAfterLast('/'))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = config.model.downloadUrl,
                    onValueChange = { v -> vm.updateConfig { it.copy(model = it.model.copy(downloadUrl = v)) } },
                    label = { Text("Model URL (.task / .litertlm)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = hfToken,
                    onValueChange = { hfToken = it },
                    label = { Text("Hugging Face token (gated models)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                when (val s = modelState) {
                    is ModelState.Downloading -> {
                        val frac = if (s.total > 0) s.downloaded.toFloat() / s.total else 0f
                        LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                        Text("${s.downloaded / 1_000_000}MB / ${if (s.total > 0) s.total / 1_000_000 else "?"}MB", style = MaterialTheme.typography.bodySmall)
                    }
                    is ModelState.Failed -> Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    is ModelState.Ready -> Text("Model ready.", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    ModelState.Idle -> {}
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.downloadModel(hfToken.ifBlank { null }) },
                        enabled = modelState !is ModelState.Downloading,
                    ) { Text("Download") }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) { Text("Import file") }
                }
                Text(
                    "Tip: you can also sideload a model with `adb push model.task /sdcard/` then Import it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // --- Generation ---------------------------------------------------
        SectionCard("Generation") {
            SliderRow("Temperature", config.temperature, 0f..1f) { v ->
                vm.updateConfig { it.copy(temperature = v) }
            }
            SliderRow("Target minutes", config.targetMinutes.toFloat(), 2f..10f, steps = 7) { v ->
                vm.updateConfig { it.copy(targetMinutes = v.toInt()) }
            }
            SliderRow("Window (hours)", config.windowHours.toFloat(), 6f..72f, steps = 10) { v ->
                vm.updateConfig { it.copy(windowHours = v.toInt()) }
            }
            SliderRow("Max items / source", config.maxItemsPerSource.toFloat(), 3f..12f, steps = 8) { v ->
                vm.updateConfig { it.copy(maxItemsPerSource = v.toInt()) }
            }
        }

        // --- Tone & prompt -----------------------------------------------
        SectionCard("Editorial voice") {
            OutlinedTextField(
                value = config.tone,
                onValueChange = { v -> vm.updateConfig { it.copy(tone = v) } },
                label = { Text("Tone") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = config.systemPrompt,
                onValueChange = { v -> vm.updateConfig { it.copy(systemPrompt = v) } },
                label = { Text("System prompt") },
                modifier = Modifier.fillMaxWidth().height(220.dp),
            )
        }

        // --- Voice --------------------------------------------------------
        SectionCard("Narration (TextToSpeech)") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Enabled")
                Switch(checked = config.voice.enabled, onCheckedChange = { v -> vm.updateConfig { it.copy(voice = it.voice.copy(enabled = v)) } })
            }
            SliderRow("Speed", config.voice.speed, 0.5f..2f) { v -> vm.updateConfig { it.copy(voice = it.voice.copy(speed = v)) } }
            SliderRow("Pitch", config.voice.pitch, 0.5f..2f) { v -> vm.updateConfig { it.copy(voice = it.voice.copy(pitch = v)) } }
            OutlinedTextField(
                value = config.voice.locale,
                onValueChange = { v -> vm.updateConfig { it.copy(voice = it.voice.copy(locale = v)) } },
                label = { Text("Locale (e.g. en-US, it-IT)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().height(64.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(if (steps > 0 || value % 1f == 0f) value.toInt().toString() else "%.2f".format(value), style = MaterialTheme.typography.bodyMedium)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}
