package com.it342g02.vibecoder.edureach.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** A downloaded course. The whole package JSON is stored as text. Keyed per user so accounts never mix. */
@Entity(tableName = "course_package")
data class CachedPackage(
    @PrimaryKey val key: String, // "<userId>:<courseId>"
    val userId: Long,
    val courseId: Long,
    val json: String,
    val downloadedAt: String,
)

/** Lessons completed on this device (shown as done immediately, before they sync). */
@Entity(tableName = "local_completed", primaryKeys = ["userId", "lessonId"])
data class LocalCompleted(val userId: Long, val lessonId: Long, val courseId: Long)

/** Things the learner did that still have to reach the server. clientId makes retries safe (server de-duplicates). */
@Entity(tableName = "sync_queue")
data class QueuedEvent(
    @PrimaryKey val clientId: String,
    val userId: Long,
    val type: String, // LESSON_COMPLETE or QUIZ_SUBMIT
    val occurredAt: String,
    val lessonId: Long? = null,
    val assessmentId: Long? = null,
    val answersJson: String? = null,
    val attempts: Int = 0,
    val lastError: String? = null,
)

const val MAX_ATTEMPTS = 5

@Dao
interface PackageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(p: CachedPackage)
    @Query("SELECT * FROM course_package WHERE userId = :userId ORDER BY downloadedAt DESC")
    fun all(userId: Long): Flow<List<CachedPackage>>
    @Query("SELECT * FROM course_package WHERE userId = :userId AND courseId = :courseId")
    suspend fun get(userId: Long, courseId: Long): CachedPackage?
    @Query("DELETE FROM course_package WHERE userId = :userId AND courseId = :courseId")
    suspend fun delete(userId: Long, courseId: Long)
}

@Dao
interface CompletedDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(c: LocalCompleted)
    @Query("SELECT lessonId FROM local_completed WHERE userId = :userId AND courseId = :courseId")
    fun ids(userId: Long, courseId: Long): Flow<List<Long>>
}

@Dao
interface QueueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(e: QueuedEvent)
    @Query("SELECT * FROM sync_queue WHERE userId = :userId AND attempts < $MAX_ATTEMPTS ORDER BY occurredAt")
    suspend fun pending(userId: Long): List<QueuedEvent>
    @Query("SELECT COUNT(*) FROM sync_queue WHERE userId = :userId AND attempts < $MAX_ATTEMPTS")
    fun pendingCount(userId: Long): Flow<Int>
    @Query("SELECT * FROM sync_queue WHERE userId = :userId AND attempts >= $MAX_ATTEMPTS")
    fun stuck(userId: Long): Flow<List<QueuedEvent>>
    @Query("DELETE FROM sync_queue WHERE clientId = :clientId") suspend fun delete(clientId: String)
    @Query("UPDATE sync_queue SET attempts = attempts + 1, lastError = :error WHERE clientId = :clientId")
    suspend fun markFailed(clientId: String, error: String?)
}

@Database(
    entities = [CachedPackage::class, LocalCompleted::class, QueuedEvent::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDb : RoomDatabase() {
    abstract fun packages(): PackageDao
    abstract fun completed(): CompletedDao
    abstract fun queue(): QueueDao
}
