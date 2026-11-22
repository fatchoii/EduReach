package com.it342g02.vibecoder.edureach.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Only the learner-facing endpoints of the existing Spring Boot API. */
interface EduReachApi {
    @POST("api/auth/login") suspend fun login(@Body body: LoginRequest): AuthResponse
    @POST("api/auth/register") suspend fun register(@Body body: RegisterRequest): AuthResponse

    @GET("api/courses") suspend fun courses(@Query("status") status: String = "PUBLISHED"): List<CourseDto>
    @POST("api/me/enroll/{courseId}") suspend fun enroll(@Path("courseId") courseId: Long): EnrollmentDto
    @GET("api/me/progress") suspend fun progress(): List<CourseProgressDto>
    @GET("api/me/completed-lessons") suspend fun completedLessons(@Query("courseId") courseId: Long): List<Long>

    @GET("api/offline/courses/{courseId}/package")
    suspend fun coursePackage(@Path("courseId") courseId: Long): OfflinePackage

    @POST("api/sync") suspend fun sync(@Body body: SyncRequest): SyncResponse
    @GET("api/sync-policy") suspend fun syncPolicy(): SyncPolicyDto

    @GET("api/me/notifications") suspend fun notifications(): List<NotificationDto>
    @POST("api/me/notifications/{id}/read") suspend fun markRead(@Path("id") id: Long)
}
