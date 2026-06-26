package com.dailydigest.edge.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailydigest.edge.data.DigestRecord
import com.dailydigest.edge.ui.DigestViewModel
import com.dailydigest.edge.ui.components.ScreenTitle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(vm: DigestViewModel) {
    val history by vm.history.collectAsStateWithLifecycle()
    val speaking by vm.isSpeaking.collectAsStateWithLifecycle()
    var expandedId by remember { mutableLongStateOf(-1L) }

    LazyColumn(Modifier.fillMaxSize()) {
        item { ScreenTitle("History", "${history.size} stored briefings") }
        if (history.isEmpty()) {
            item {
                Text(
                    "No briefings yet. Generate one from the Briefing tab.",
                    Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(history, key = { it.id }) { entry ->
            HistoryCard(
                entry = entry,
                expanded = expandedId == entry.id,
                speaking = speaking,
                onToggle = { expandedId = if (expandedId == entry.id) -1L else entry.id },
                onPlay = { vm.narrate(entry.script) },
                onStop = vm::stopNarration,
                onDelete = { vm.deleteHistory(entry.id) },
            )
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun HistoryCard(
    entry: DigestRecord,
    expanded: Boolean,
    speaking: Boolean,
    onToggle: () -> Unit,
    onPlay: () -> Unit,
    onStop: () -> Unit,
    onDelete: () -> Unit,
) {
    val date = remember(entry.createdAt) {
        SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault()).format(Date(entry.createdAt))
    }
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clickable { onToggle() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "$date · ${entry.itemCount} items · ${entry.status}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Delete") }
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    if (entry.categoriesCovered.isNotBlank()) {
                        Text(entry.categoriesCovered, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(entry.model, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row {
                        if (speaking) {
                            TextButton(onClick = onStop) { Icon(Icons.Filled.Stop, null); Text("  Stop") }
                        } else {
                            TextButton(onClick = onPlay) { Icon(Icons.Filled.PlayArrow, null); Text("  Listen") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(entry.script, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
