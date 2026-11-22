package com.it342g02.vibecoder.edureach.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun SyncScreen(onBack: () -> Unit) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val pending by remember { repo.pendingCount() }.collectAsStateWithLifecycle(initialValue = 0)
    val stuck by remember { repo.stuckEvents() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val downloads by remember { repo.downloads() }.collectAsStateWithLifecycle(initialValue = emptyList())
    var lastSync by remember { mutableStateOf(repo.lastSync()) }
    var message by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }

    AppScaffold(title = "Offline and sync", onBack = onBack) { inner ->
        LazyColumn(
            modifier = Modifier.padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Waiting to sync: $pending", style = MaterialTheme.typography.titleMedium)
                        Text(lastSync ?: "Not synced yet", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    syncing = true
                                    message = try {
                                        if (repo.syncNow() == null) "Nothing to sync." else "Sync finished."
                                    } catch (e: Exception) {
                                        e.friendly()
                                    }
                                    lastSync = repo.lastSync()
                                    syncing = false
                                }
                            },
                            enabled = !syncing,
                        ) { Text(if (syncing) "Syncing…" else "Sync now") }
                        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }

            if (stuck.isNotEmpty()) {
                item { Text("Needs attention", style = MaterialTheme.typography.titleMedium) }
                item { Banner("These could not be uploaded after several tries. Ask your teacher if the quiz is still open.", isError = true) }
                items(stuck, key = { it.clientId }) { e ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(if (e.type == "QUIZ_SUBMIT") "Quiz answers" else "Lesson completed")
                            Text(e.lastError ?: "Unknown error", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item { Text("Downloaded courses", style = MaterialTheme.typography.titleMedium) }
            if (downloads.isEmpty()) item { Text("Nothing downloaded yet.") }
            items(downloads, key = { "d${it.courseId}" }) { d ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.courseTitle, style = MaterialTheme.typography.bodyLarge)
                            Text("${d.sizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = { scope.launch { repo.removeDownload(d.courseId) } }) { Text("Remove") }
                    }
                }
            }
        }
    }
}
