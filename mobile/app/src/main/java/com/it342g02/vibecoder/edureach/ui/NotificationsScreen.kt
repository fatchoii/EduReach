package com.it342g02.vibecoder.edureach.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.it342g02.vibecoder.edureach.data.remote.NotificationDto
import kotlinx.coroutines.launch

@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<NotificationDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            list = repo.notifications()
        } catch (e: Exception) {
            error = e.friendly()
        }
        loading = false
    }

    AppScaffold(title = "Notifications", onBack = onBack) { inner ->
        when {
            loading -> CenterMessage("Loading…", inner)
            error != null -> CenterMessage(error ?: "", inner)
            list.isEmpty() -> CenterMessage("No notifications yet.", inner)
            else -> LazyColumn(
                modifier = Modifier.padding(inner),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(list, key = { it.id }) { n ->
                    val unread = n.read != true
                    Card(
                        onClick = {
                            if (unread) {
                                scope.launch {
                                    try {
                                        repo.markRead(n.id)
                                        list = list.map { if (it.id == n.id) it.copy(read = true) else it }
                                    } catch (_: Exception) {
                                        // Marking as read is best-effort.
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                n.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                            )
                            n.message?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            n.createdAt?.let { Text(it.replace('T', ' ').take(16), style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
}
