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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.it342g02.vibecoder.edureach.data.QuizOutcome
import com.it342g02.vibecoder.edureach.data.remote.OfflineAssessment
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun QuizScreen(courseId: Long, assessmentId: Long, onBack: () -> Unit) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    var assessment by remember { mutableStateOf<OfflineAssessment?>(null) }
    val answers = remember { mutableStateMapOf<Long, String>() }
    var confirm by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<QuizOutcome?>(null) }

    LaunchedEffect(assessmentId) {
        assessment = repo.getPackage(courseId)?.modules?.flatMap { it.assessments }?.firstOrNull { it.id == assessmentId }
    }

    fun submit(a: OfflineAssessment) {
        scope.launch {
            submitting = true
            outcome = try {
                repo.submitQuiz(a, answers.toMap())
            } catch (e: Exception) {
                QuizOutcome.Failed(e.friendly())
            }
            submitting = false
        }
    }

    val current = assessment
    AppScaffold(title = current?.title ?: "Quiz", onBack = onBack) { inner ->
        val result = outcome
        if (current == null) {
            CenterMessage("Loading…", inner)
        } else if (result != null) {
            Column(Modifier.padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutcomeCard(result)
                if (result is QuizOutcome.Failed) {
                    OutlinedButton(onClick = { outcome = null }) { Text("Back to the questions") }
                } else {
                    Button(onClick = onBack) { Text("Back to course") }
                }
            }
        } else {
            val unanswered = current.questions.count { answers[it.id].isNullOrBlank() }
            LazyColumn(
                modifier = Modifier.padding(inner),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(current.questions, key = { _, q -> q.id }) { index, q ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("${index + 1}. ${q.questionText}", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            if (q.options.isNotEmpty()) {
                                q.options.forEach { option ->
                                    Row(
                                        Modifier.fillMaxWidth().selectable(
                                            selected = answers[q.id] == option,
                                            onClick = { answers[q.id] = option },
                                            role = Role.RadioButton,
                                        ),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RadioButton(selected = answers[q.id] == option, onClick = null)
                                        Text(option, modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp))
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = answers[q.id] ?: "",
                                    onValueChange = { answers[q.id] = it },
                                    label = { Text("Your answer") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = { if (unanswered > 0) confirm = true else submit(current) },
                        enabled = !submitting,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (submitting) "Submitting…" else "Submit") }
                }
            }

            // Same safeguard as the web app: blank answers count as wrong, so ask first.
            if (confirm) {
                AlertDialog(
                    onDismissRequest = { confirm = false },
                    title = { Text("Unanswered questions") },
                    text = {
                        Text(
                            "You left $unanswered question(s) unanswered. " +
                                "Unanswered questions count as wrong. Submit anyway?",
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            confirm = false
                            submit(current)
                        }) { Text("Submit anyway") }
                    },
                    dismissButton = { TextButton(onClick = { confirm = false }) { Text("Go back") } },
                )
            }
        }
    }
}

@Composable
private fun OutcomeCard(outcome: QuizOutcome) {
    val (title, body) = when (outcome) {
        is QuizOutcome.Graded -> {
            val verdict = when (outcome.passed) {
                true -> "You passed. Well done!"
                false -> "Not passed yet. You can review the lesson and try again."
                null -> "Graded."
            }
            "Score: ${outcome.score.roundToInt()}%" to verdict
        }
        is QuizOutcome.InReview ->
            "Submitted for review" to "Your teacher will review this. Auto-score so far: ${outcome.score.roundToInt()}%."
        QuizOutcome.SavedOffline ->
            "Saved on this device" to "It will be submitted and graded automatically when you are back online."
        is QuizOutcome.Failed -> "Could not submit" to outcome.message
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
