package com.it342g02.vibecoder.edureach.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.it342g02.vibecoder.edureach.data.remote.CourseDto
import com.it342g02.vibecoder.edureach.data.remote.CourseProgressDto
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(onOpenCourse: (Long) -> Unit, onSync: () -> Unit, onNotifications: () -> Unit) {
    val repo = rememberRepo()
    val container = rememberContainer()
    val scope = rememberCoroutineScope()

    val user by container.session.state.collectAsStateWithLifecycle()
    val downloads by remember { repo.downloads() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val pending by remember { repo.pendingCount() }.collectAsStateWithLifecycle(initialValue = 0)

    var progress by remember { mutableStateOf<List<CourseProgressDto>>(emptyList()) }
    var courses by remember { mutableStateOf<List<CourseDto>>(emptyList()) }
    var online by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<Long?>(null) }

    fun load() {
        scope.launch {
            loading = true
            try {
                progress = repo.progress()
                courses = repo.courses()
                online = true
                message = null
                repo.refreshPolicy()
            } catch (e: Exception) {
                online = false
                message = e.friendly()
            }
            loading = false
        }
    }

    fun open(courseId: Long) {
        scope.launch {
            busyId = courseId
            try {
                if (downloads.none { it.courseId == courseId }) repo.download(courseId)
                onOpenCourse(courseId)
            } catch (e: Exception) {
                message = e.friendly()
            }
            busyId = null
        }
    }

    LaunchedEffect(Unit) { load() }

    val enrolledIds = progress.map { it.courseId }.toSet()

    AppScaffold(
        title = "My learning",
        actions = {
            TextButton(onClick = onSync) { Text(if (pending > 0) "Sync ($pending)" else "Sync") }
            TextButton(onClick = onNotifications) { Text("Alerts") }
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            item { Text("Hi, ${user?.name ?: ""}", style = MaterialTheme.typography.headlineSmall) }

            if (pending > 0) item { Banner("$pending change(s) waiting to sync. They upload when you are online.") }
            if (!online) item { Banner("Offline mode: showing downloaded courses. ${message ?: ""}", isError = true) }
            else if (message != null) item { Banner(message ?: "", isError = true) }
            if (loading) item { CircularProgressIndicator() }

            if (online) {
                item { Text("My courses", style = MaterialTheme.typography.titleMedium) }
                if (progress.isEmpty() && !loading) item { Text("You are not enrolled in any course yet.") }
                items(progress, key = { "p${it.courseId}" }) { p ->
                    val downloaded = downloads.any { it.courseId == p.courseId }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(p.courseTitle, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (p.progressPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "${p.progressPercent.toInt()}% · ${p.lessonsCompleted}/${p.lessonsTotal} lessons · " +
                                    "${p.assessmentsDone}/${p.assessmentsTotal} quizzes",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { open(p.courseId) }, enabled = busyId == null) {
                                Text(
                                    when {
                                        busyId == p.courseId -> "Downloading…"
                                        downloaded -> "Open"
                                        else -> "Download & open"
                                    },
                                )
                            }
                        }
                    }
                }

                val available = courses.filter { it.id !in enrolledIds }
                if (available.isNotEmpty()) {
                    item { Text("Available courses", style = MaterialTheme.typography.titleMedium) }
                    items(available, key = { "c${it.id}" }) { c ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(c.title, style = MaterialTheme.typography.titleMedium)
                                c.description?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            try {
                                                repo.enroll(c.id)
                                                load()
                                            } catch (e: Exception) {
                                                message = e.friendly()
                                            }
                                        }
                                    },
                                ) { Text("Enroll") }
                            }
                        }
                    }
                }
            } else {
                item { Text("Downloaded courses", style = MaterialTheme.typography.titleMedium) }
                if (downloads.isEmpty()) item { Text("Nothing downloaded yet. Connect once to download a course.") }
                items(downloads, key = { "d${it.courseId}" }) { d ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(d.courseTitle, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { onOpenCourse(d.courseId) }) { Text("Open") }
                        }
                    }
                }
                item { OutlinedButton(onClick = { load() }) { Text("Try again") } }
            }

            item {
                OutlinedButton(onClick = { repo.logout() }, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
            }
        }
    }
}
