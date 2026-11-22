package com.it342g02.vibecoder.edureach.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.it342g02.vibecoder.edureach.data.remote.OfflineLesson
import com.it342g02.vibecoder.edureach.data.remote.OfflinePackage
import kotlinx.coroutines.launch

/** Modules, lessons and quizzes of a downloaded course. Everything here is read from the device. */
@Composable
fun CourseScreen(courseId: Long, onBack: () -> Unit, onLesson: (Long) -> Unit, onQuiz: (Long) -> Unit) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    var pkg by remember { mutableStateOf<OfflinePackage?>(null) }
    var loaded by remember { mutableStateOf(false) }
    val completed by remember(courseId) { repo.completedIds(courseId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(courseId) {
        pkg = repo.getPackage(courseId)
        loaded = true
    }

    val current = pkg
    AppScaffold(title = current?.courseTitle ?: "Course", onBack = onBack) { inner ->
        if (current == null) {
            CenterMessage(if (loaded) "This course is not downloaded." else "Loading…", inner)
        } else {
            val totalLessons = current.modules.sumOf { it.lessons.size }
            val doneLessons = current.modules.sumOf { m -> m.lessons.count { it.id in completed } }
            LazyColumn(
                modifier = Modifier.padding(inner),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text("$doneLessons of $totalLessons lessons completed", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (totalLessons == 0) 0f else doneLessons / totalLessons.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                current.modules.sortedBy { it.orderIndex ?: 0 }.forEach { module ->
                    item { Text(module.title, style = MaterialTheme.typography.titleMedium) }
                    items(module.lessons, key = { "l${it.id}" }) { lesson ->
                        Card(onClick = { onLesson(lesson.id) }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp)) {
                                Text(if (lesson.id in completed) "✓" else "○", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(lesson.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        listOfNotNull(
                                            lesson.contentType?.lowercase(),
                                            lesson.durationMinutes?.let { "$it min" },
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                    items(module.assessments, key = { "a${it.id}" }) { assessment ->
                        Card(onClick = { onQuiz(assessment.id) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text("📝 ${assessment.title}", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    listOfNotNull(
                                        assessment.type?.lowercase()?.replaceFirstChar { it.uppercase() },
                                        "${assessment.questions.size} questions",
                                        assessment.dueDate?.let { "due $it" },
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                repo.removeDownload(courseId)
                                onBack()
                            }
                        },
                    ) { Text("Remove download") }
                }
            }
        }
    }
}

@Composable
fun LessonScreen(courseId: Long, lessonId: Long, onBack: () -> Unit) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var lesson by remember { mutableStateOf<OfflineLesson?>(null) }
    var busy by remember { mutableStateOf(false) }
    var linkError by remember { mutableStateOf<String?>(null) }
    val completed by remember(courseId) { repo.completedIds(courseId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(lessonId) {
        lesson = repo.getPackage(courseId)?.modules?.flatMap { it.lessons }?.firstOrNull { it.id == lessonId }
    }

    val current = lesson
    AppScaffold(title = current?.title ?: "Lesson", onBack = onBack) { inner ->
        if (current == null) {
            CenterMessage("Loading…", inner)
        } else {
            Column(
                Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                current.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                current.instructions?.takeIf { it.isNotBlank() }?.let {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Instructions", style = MaterialTheme.typography.titleSmall)
                            Text(it)
                        }
                    }
                }
                current.textContent?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }

                // Video, audio and slides are opened by the phone's browser or player (needs a connection).
                current.contentUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    OutlinedButton(
                        onClick = {
                            try {
                                uriHandler.openUri(url)
                            } catch (_: Exception) {
                                linkError = "Could not open this link. Connect to the internet and try again."
                            }
                        },
                    ) { Text("Open ${current.contentType?.lowercase() ?: "content"}") }
                }
                linkError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                if (lessonId in completed) {
                    Text("✓ Completed", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleMedium)
                } else {
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                repo.completeLesson(courseId, lessonId)
                                busy = false
                                onBack()
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (busy) "Saving…" else "Mark as complete") }
                }
            }
        }
    }
}
