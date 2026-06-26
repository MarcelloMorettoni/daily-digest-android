package com.dailydigest.edge.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailydigest.edge.BuildConfig
import com.dailydigest.edge.data.Engine
import com.dailydigest.edge.ui.DigestViewModel
import com.dailydigest.edge.ui.ModelState
import com.dailydigest.edge.ui.components.ScreenTitle
import com.dailydigest.edge.ui.components.SectionCard

@Composable
fun DashboardScreen(vm: DigestViewModel) {
    val config by vm.config.collectAsStateWithLifecycle()
    val run by vm.run.collectAsStateWithLifecycle()
    val modelState by vm.modelState.collectAsStateWithLifecycle()
    val speaking by vm.isSpeaking.collectAsStateWithLifecycle()

    // Only the LOCAL engine with a downloaded/imported model is runnable. Gemini Nano
    // is a stub in this build, so it is never "ready".
    val modelReady = config.model.engine == Engine.LOCAL &&
        (modelState is ModelState.Ready || config.model.modelPath.isNotBlank())

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        ScreenTitle("Daily Digest", "On-device intelligence briefing")

        SectionCard("Engine") {
            val engineLabel = when (config.model.engine) {
                Engine.LOCAL -> "${BuildConfig.LOCAL_ENGINE_LABEL} · ${config.model.modelName}"
                Engine.GEMINI_NANO -> "Gemini Nano · AICore"
            }
            Text(engineLabel, style = MaterialTheme.typography.bodyMedium)
            Text(
                if (modelReady) "Ready — runs fully offline on this device."
                else "No model loaded. Open Settings to download or import one.",
                style = MaterialTheme.typography.bodySmall,
                color = if (modelReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }

        SectionCard("Generate") {
            Button(
                onClick = vm::generate,
                enabled = !run.running && modelReady,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (run.running) {
                    CircularProgressIndicator(Modifier.height(18.dp), strokeWidth = 2.dp)
                    Text("  Generating…")
                } else {
                    Text("Generate today's briefing")
                }
            }
            if (run.error != null) {
                Spacer(Modifier.height(8.dp))
                Text(run.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Live token stream while the model writes.
        if (run.running && run.streaming.isNotBlank()) {
            SectionCard("Writing…") {
                Text(run.streaming, style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Finished briefing.
        run.result?.let { result ->
            SectionCard(result.title) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    result.covered.forEach { AssistChip(onClick = {}, label = { Text(it) }) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (speaking) {
                        OutlinedButton(onClick = vm::stopNarration) {
                            Icon(Icons.Filled.Stop, null); Text("  Stop")
                        }
                    } else {
                        Button(onClick = { vm.narrate(result.script) }) {
                            Icon(Icons.Filled.PlayArrow, null); Text("  Listen")
                        }
                    }
                    Text("${result.itemCount} items", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Text(result.script, style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Run log.
        if (run.log.isNotEmpty()) {
            SectionCard("Run log") {
                Text(
                    run.log.joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
