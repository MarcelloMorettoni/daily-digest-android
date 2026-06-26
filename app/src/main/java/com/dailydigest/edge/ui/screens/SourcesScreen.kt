package com.dailydigest.edge.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailydigest.edge.data.Category
import com.dailydigest.edge.data.RssSource
import com.dailydigest.edge.ui.DigestViewModel
import com.dailydigest.edge.ui.components.ScreenTitle
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun SourcesScreen(vm: DigestViewModel) {
    val config by vm.config.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Add feed") },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item { ScreenTitle("Sources", "RSS feeds grouped by category") }

            config.categories.forEach { category ->
                val feeds = config.rssSources.filter { it.category == category.id }
                item(key = "cat-${category.id}") {
                    Text(
                        category.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
                items(feeds, key = { it.id }) { feed ->
                    FeedRow(
                        feed = feed,
                        onToggle = { enabled ->
                            vm.updateConfig { c ->
                                c.copy(rssSources = c.rssSources.map {
                                    if (it.id == feed.id) it.copy(enabled = enabled) else it
                                })
                            }
                        },
                        onDelete = {
                            vm.updateConfig { c -> c.copy(rssSources = c.rssSources.filterNot { it.id == feed.id }) }
                        },
                        vm = vm,
                    )
                }
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }

    if (showAdd) {
        AddFeedDialog(
            categories = config.categories,
            onDismiss = { showAdd = false },
            onAdd = { name, url, categoryId ->
                vm.updateConfig { c ->
                    c.copy(rssSources = c.rssSources + RssSource(UUID.randomUUID().toString().take(8), name, url, categoryId))
                }
                showAdd = false
            },
        )
    }
}

@Composable
private fun FeedRow(
    feed: RssSource,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    vm: DigestViewModel,
) {
    val scope = rememberCoroutineScope()
    var test by remember { mutableStateOf<String?>(null) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(feed.name, style = MaterialTheme.typography.bodyLarge)
            Text(feed.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            test?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        }
        TextButton(onClick = {
            test = "testing…"
            scope.launch {
                test = runCatching { vm.testFeed(feed) }
                    .fold({ "$it items" }, { "error: ${it.message}" })
            }
        }) { Text("Test") }
        Switch(checked = feed.enabled, onCheckedChange = onToggle)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFeedDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String, categoryId: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf(categories.firstOrNull()?.id ?: "") }
    var expanded by remember { mutableStateOf(false) }
    val selectedName = categories.firstOrNull { it.id == categoryId }?.name ?: ""

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add RSS feed") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Feed URL") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat.name) }, onClick = { categoryId = cat.id; expanded = false })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(name.trim(), url.trim(), categoryId) },
                enabled = name.isNotBlank() && url.isNotBlank() && categoryId.isNotBlank(),
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
