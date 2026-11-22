package com.it342g02.vibecoder.edureach.data

import com.it342g02.vibecoder.edureach.data.local.AppDb
import com.it342g02.vibecoder.edureach.data.local.CachedPackage
import com.it342g02.vibecoder.edureach.data.local.LocalCompleted
import com.it342g02.vibecoder.edureach.data.local.QueuedEvent
import com.it342g02.vibecoder.edureach.data.local.SessionStore
import com.it342g02.vibecoder.edureach.data.remote.AnswerItem
import com.it342g02.vibecoder.edureach.data.remote.CourseDto
import com.it342g02.vibecoder.edureach.data.remote.CourseProgressDto
import com.it342g02.vibecoder.edureach.data.remote.EduReachApi
import com.it342g02.vibecoder.edureach.data.remote.LoginRequest
import com.it342g02.vibecoder.edureach.data.remote.NotificationDto
import com.it342g02.vibecoder.edureach.data.remote.OfflineAssessment
import com.it342g02.vibecoder.edureach.data.remote.OfflinePackage
import com.it342g02.vibecoder.edureach.data.remote.RegisterRequest
import com.it342g02.vibecoder.edureach.data.remote.SyncEvent
import com.it342g02.vibecoder.edureach.data.remote.SyncRequest
import com.it342g02.vibecoder.edureach.data.remote.SyncResponse
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** What happened when the learner submitted a quiz. */
sealed interface QuizOutcome {
    data class Graded(val score: Double, val passed: Boolean?) : QuizOutcome
    data class InReview(val score: Double) : QuizOutcome
    data object SavedOffline : QuizOutcome
    data class Failed(val message: String) : QuizOutcome
}

/**
 * Single place for learner data. Everything the learner does (lesson done, quiz submitted) goes into the
 * local queue first and is uploaded through POST /api/sync, so online and offline use the same code path
 * and retries can never count anything twice.
 */
class Repository(
    private val api: EduReachApi,
    private val db: AppDb,
    private val session: SessionStore,
    private val json: Json,
    private val scheduleSync: () -> Unit,
) {
    private val syncLock = Mutex()

    private fun uid(): Long = session.state.value?.userId ?: error("Not signed in")
    private fun now(): String = LocalDateTime.now().withNano(0).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)

    // ---- account
    suspend fun login(email: String, password: String) {
        val auth = api.login(LoginRequest(email.trim(), password))
        requireLearner(auth.role)
        session.save(auth)
    }

    suspend fun register(name: String, email: String, password: String) {
        val auth = api.register(RegisterRequest(name.trim(), email.trim(), password, "LEARNER"))
        requireLearner(auth.role)
        session.save(auth)
    }

    private fun requireLearner(role: String) {
        if (role != "LEARNER") {
            throw IllegalStateException("The mobile app is for learner accounts. Please use the web app for the $role role.")
        }
    }

    fun logout() = session.clear()

    // ---- online data
    suspend fun courses(): List<CourseDto> = api.courses()
    suspend fun progress(): List<CourseProgressDto> = api.progress()
    suspend fun enroll(courseId: Long) = api.enroll(courseId)
    suspend fun notifications(): List<NotificationDto> = api.notifications()
    suspend fun markRead(id: Long) = api.markRead(id)

    /** Remembers the admin's Wi-Fi-only policy so background sync can respect it. */
    suspend fun refreshPolicy() {
        try {
            session.wifiOnly = api.syncPolicy().autoSyncOnWifi == true
        } catch (_: Exception) {
            // Keep the last known value.
        }
    }

    // ---- downloads
    fun downloads(): Flow<List<OfflinePackage>> =
        db.packages().all(uid()).map { rows -> rows.map { json.decodeFromString<OfflinePackage>(it.json) } }

    suspend fun getPackage(courseId: Long): OfflinePackage? =
        db.packages().get(uid(), courseId)?.let { json.decodeFromString<OfflinePackage>(it.json) }

    suspend fun download(courseId: Long) {
        val pkg = api.coursePackage(courseId)
        if (!pkg.withinLimit) {
            throw IllegalStateException(
                "This course is ${pkg.sizeBytes / 1024} KB, above the ${pkg.maxPackageMb} MB limit set by the admin.",
            )
        }
        val user = uid()
        db.packages().save(CachedPackage("$user:$courseId", user, courseId, json.encodeToString(pkg), now()))
        // Bring in lessons already finished on the web or another device.
        try {
            api.completedLessons(courseId).forEach { db.completed().add(LocalCompleted(user, it, courseId)) }
        } catch (_: Exception) {
            // Not critical; progress is also corrected on the next sync.
        }
    }

    suspend fun removeDownload(courseId: Long) = db.packages().delete(uid(), courseId)

    fun completedIds(courseId: Long): Flow<List<Long>> = db.completed().ids(uid(), courseId)

    // ---- learner actions (queue first, then sync)
    suspend fun completeLesson(courseId: Long, lessonId: Long) {
        val user = uid()
        db.completed().add(LocalCompleted(user, lessonId, courseId))
        db.queue().insert(
            QueuedEvent(
                clientId = UUID.randomUUID().toString(),
                userId = user,
                type = "LESSON_COMPLETE",
                occurredAt = now(),
                lessonId = lessonId,
            ),
        )
        trySyncQuietly()
    }

    suspend fun submitQuiz(assessment: OfflineAssessment, answers: Map<Long, String>): QuizOutcome {
        val clientId = UUID.randomUUID().toString()
        val items = assessment.questions.map { AnswerItem(it.id, answers[it.id]?.takeIf { a -> a.isNotBlank() }) }
        db.queue().insert(
            QueuedEvent(
                clientId = clientId,
                userId = uid(),
                type = "QUIZ_SUBMIT",
                occurredAt = now(),
                assessmentId = assessment.id,
                answersJson = json.encodeToString(items),
            ),
        )
        val response = try {
            syncNow()
        } catch (_: IOException) {
            scheduleSync()
            return QuizOutcome.SavedOffline
        } catch (e: Exception) {
            scheduleSync()
            return QuizOutcome.Failed(e.message ?: "Could not submit")
        }
        val result = response?.results?.firstOrNull { it.clientId == clientId }
            ?: return QuizOutcome.SavedOffline
        if (result.status == "FAILED") return QuizOutcome.Failed(result.message ?: "The server rejected this submission")
        val score = result.score ?: 0.0
        if (assessment.type.equals("ASSIGNMENT", ignoreCase = true)) return QuizOutcome.InReview(score)
        val passing = assessment.passingScore
        return QuizOutcome.Graded(score, if (passing == null) null else score >= passing)
    }

    // ---- sync
    fun pendingCount(): Flow<Int> = db.queue().pendingCount(uid())
    fun stuckEvents(): Flow<List<QueuedEvent>> = db.queue().stuck(uid())
    fun lastSync(): String? = session.lastSync

    /** Uploads everything waiting in the queue. Throws IOException when offline. Returns null if nothing was pending. */
    suspend fun syncNow(): SyncResponse? = syncLock.withLock {
        val user = uid()
        val pending = db.queue().pending(user)
        if (pending.isEmpty()) return@withLock null

        val events = pending.map {
            SyncEvent(
                clientId = it.clientId,
                type = it.type,
                occurredAt = it.occurredAt,
                lessonId = it.lessonId,
                assessmentId = it.assessmentId,
                answers = it.answersJson?.let { raw -> json.decodeFromString<List<AnswerItem>>(raw) },
            )
        }
        val response = api.sync(SyncRequest(session.deviceId(), events))
        val byId = response.results.mapNotNull { r -> r.clientId?.let { it to r } }.toMap()
        for (event in pending) {
            val result = byId[event.clientId]
            if (result == null || result.status == "FAILED") {
                db.queue().markFailed(event.clientId, result?.message ?: "No result from the server")
            } else {
                db.queue().delete(event.clientId) // SYNCED or DUPLICATE
            }
        }
        session.lastSync = "${now().replace('T', ' ')}: ${response.synced} synced, " +
            "${response.duplicates} already on server, ${response.failed} failed"
        response
    }

    private suspend fun trySyncQuietly() {
        try {
            syncNow()
        } catch (_: Exception) {
            scheduleSync() // offline or server error: WorkManager retries when the network is back
        }
    }
}
