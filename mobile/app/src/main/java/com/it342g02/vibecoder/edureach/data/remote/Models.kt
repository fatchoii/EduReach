package com.it342g02.vibecoder.edureach.data.remote

import kotlinx.serialization.Serializable

// These mirror the Java records in the Spring Boot backend (dto/ package).
// Dates stay as ISO strings: the backend sends and accepts local date-times without a timezone.

@Serializable data class LoginRequest(val email: String, val password: String)

@Serializable
data class RegisterRequest(
    val fullName: String,
    val email: String,
    val password: String,
    val role: String,
    val adminCode: String? = null,
)

@Serializable
data class AuthResponse(
    val token: String,
    val userId: Long,
    val fullName: String,
    val email: String,
    val role: String,
)

@Serializable data class ErrorBody(val message: String? = null)

@Serializable
data class CourseDto(
    val id: Long,
    val title: String,
    val description: String? = null,
    val category: String? = null,
    val language: String? = null,
    val status: String? = null,
    val instructorName: String? = null,
)

@Serializable
data class CourseProgressDto(
    val courseId: Long,
    val courseTitle: String,
    val progressPercent: Double = 0.0,
    val lessonsCompleted: Int = 0,
    val lessonsTotal: Int = 0,
    val assessmentsDone: Int = 0,
    val assessmentsTotal: Int = 0,
    val status: String? = null,
)

@Serializable
data class EnrollmentDto(
    val id: Long? = null,
    val courseId: Long? = null,
    val status: String? = null,
    val progressPercent: Double? = null,
)

// ---- Offline package (GET /api/offline/courses/{id}/package). No correct answers are included.

@Serializable
data class OfflinePackage(
    val courseId: Long,
    val courseTitle: String,
    val generatedAt: String? = null,
    val sizeBytes: Long = 0,
    val withinLimit: Boolean = true,
    val maxPackageMb: Int = 0,
    val modules: List<OfflineModule> = emptyList(),
)

@Serializable
data class OfflineModule(
    val id: Long,
    val title: String,
    val orderIndex: Int? = null,
    val lessons: List<OfflineLesson> = emptyList(),
    val assessments: List<OfflineAssessment> = emptyList(),
)

@Serializable
data class OfflineLesson(
    val id: Long,
    val title: String,
    val description: String? = null,
    val contentType: String? = null,
    val contentUrl: String? = null,
    val textContent: String? = null,
    val instructions: String? = null,
    val durationMinutes: Int? = null,
)

@Serializable
data class OfflineAssessment(
    val id: Long,
    val title: String,
    val type: String? = null,
    val passingScore: Double? = null,
    val dueDate: String? = null,
    val questions: List<OfflineQuestion> = emptyList(),
)

@Serializable
data class OfflineQuestion(
    val id: Long,
    val questionText: String,
    val questionType: String? = null,
    val options: List<String> = emptyList(),
    val points: Int? = null,
)

// ---- Sync (POST /api/sync). type is LESSON_COMPLETE or QUIZ_SUBMIT.

@Serializable data class AnswerItem(val questionId: Long, val answer: String? = null)

@Serializable
data class SyncEvent(
    val clientId: String,
    val type: String,
    val occurredAt: String,
    val lessonId: Long? = null,
    val assessmentId: Long? = null,
    val answers: List<AnswerItem>? = null,
)

@Serializable data class SyncRequest(val deviceId: String, val events: List<SyncEvent>)

@Serializable
data class SyncResultDto(
    val clientId: String? = null,
    val status: String,
    val message: String? = null,
    val submissionId: Long? = null,
    val score: Double? = null,
)

@Serializable
data class SyncResponse(
    val synced: Int = 0,
    val duplicates: Int = 0,
    val failed: Int = 0,
    val results: List<SyncResultDto> = emptyList(),
)

@Serializable data class SyncPolicyDto(val autoSyncOnWifi: Boolean? = null, val maxPackageMb: Int? = null)

@Serializable
data class NotificationDto(
    val id: Long,
    val title: String,
    val message: String? = null,
    val type: String? = null,
    val read: Boolean? = null,
    val createdAt: String? = null,
)
