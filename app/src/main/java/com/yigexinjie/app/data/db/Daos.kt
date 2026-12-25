package com.yigexinjie.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HeartEventDao {
    @Query("SELECT * FROM heart_events ORDER BY eventTimeMillis DESC, id DESC")
    fun observeAllEvents(): Flow<List<HeartEventEntity>>

    @Query("SELECT * FROM heart_events ORDER BY eventTimeMillis DESC, id DESC")
    suspend fun getAllEventsOnce(): List<HeartEventEntity>

    @Query("SELECT * FROM heart_events WHERE id = :id LIMIT 1")
    fun observeEvent(id: Long): Flow<HeartEventEntity?>

    @Query("SELECT * FROM heart_events WHERE id = :id LIMIT 1")
    suspend fun getEventById(id: Long): HeartEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: HeartEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<HeartEventEntity>)

    @Update
    suspend fun updateEvent(event: HeartEventEntity)

    @Query("DELETE FROM heart_events WHERE id = :id")
    suspend fun deleteEventById(id: Long)

    @Query("DELETE FROM heart_events")
    suspend fun clearAll()

    @Query(
        """
        UPDATE heart_events
        SET aiSyncStatus = :status,
            aiSyncError = :error,
            aiSyncedAtMillis = CASE WHEN :status = 'SYNCED' THEN :updatedAt ELSE aiSyncedAtMillis END
        WHERE id = :eventId
        """
    )
    suspend fun updateSyncStatus(eventId: Long, status: String, error: String?, updatedAt: Long)

    @Query(
        """
        UPDATE heart_events
        SET aiAnalysis = :analysis,
            aiReasoning = :reasoning,
            aiReleaseEpilogue = :epilogue,
            aiSyncStatus = :status,
            aiSyncError = NULL,
            aiSyncedAtMillis = :syncedAt
        WHERE id = :eventId
        """
    )
    suspend fun saveAiAnalysis(
        eventId: Long,
        analysis: String,
        reasoning: String?,
        epilogue: String?,
        status: String,
        syncedAt: Long
    )

    @Query(
        """
        UPDATE heart_events
        SET currentScore = :newScore,
            lastFadeDate = :fadeDate,
            fadeNote = :fadeNote,
            updatedAtMillis = :updatedAt
        WHERE id = :eventId
        """
    )
    suspend fun applyAiFade(
        eventId: Long,
        newScore: Double,
        fadeDate: String,
        fadeNote: String,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE heart_events
        SET isReleased = 1,
            currentScore = 0.0,
            releasedAtMillis = :releasedAt,
            updatedAtMillis = :releasedAt
        WHERE id = :eventId
        """
    )
    suspend fun markReleased(eventId: Long, releasedAt: Long)

    @Query("UPDATE heart_events SET capsuleNotified = 1 WHERE id = :eventId")
    suspend fun markCapsuleNotified(eventId: Long)
}

@Dao
interface ReflectionDao {
    @Query("SELECT * FROM reflections WHERE eventId = :eventId ORDER BY createdAtMillis ASC")
    fun observeForEvent(eventId: Long): Flow<List<ReflectionEntity>>

    @Query("SELECT * FROM reflections WHERE eventId = :eventId ORDER BY createdAtMillis ASC")
    suspend fun getForEventOnce(eventId: Long): List<ReflectionEntity>

    @Query("SELECT * FROM reflections ORDER BY createdAtMillis ASC")
    suspend fun getAllOnce(): List<ReflectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reflection: ReflectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ReflectionEntity>)

    @Query("DELETE FROM reflections WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reflections")
    suspend fun clearAll()
}

@Dao
interface ScoreHistoryDao {
    @Query("SELECT * FROM score_history WHERE eventId = :eventId ORDER BY recordedAtMillis ASC")
    fun observeForEvent(eventId: Long): Flow<List<ScoreHistoryEntity>>

    @Query("SELECT * FROM score_history ORDER BY recordedAtMillis ASC")
    fun observeAll(): Flow<List<ScoreHistoryEntity>>

    @Query("SELECT * FROM score_history ORDER BY recordedAtMillis ASC")
    suspend fun getAllOnce(): List<ScoreHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ScoreHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ScoreHistoryEntity>)

    @Query("DELETE FROM score_history")
    suspend fun clearAll()
}

@Dao
interface GlobalMindStateDao {
    @Query("SELECT * FROM global_mind_state WHERE id = 1 LIMIT 1")
    fun observeState(): Flow<GlobalMindStateEntity?>

    @Query("SELECT * FROM global_mind_state WHERE id = 1 LIMIT 1")
    suspend fun getStateOnce(): GlobalMindStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: GlobalMindStateEntity)

    @Query("DELETE FROM global_mind_state")
    suspend fun clearAll()
}

@Dao
interface OnePhotoDao {
    @Query("SELECT * FROM one_photos ORDER BY issueDate DESC, fetchedAtMillis DESC")
    fun observeAll(): Flow<List<OnePhotoEntity>>

    @Query("SELECT * FROM one_photos WHERE isViewed = 1 ORDER BY viewedAtMillis DESC")
    fun observeViewed(): Flow<List<OnePhotoEntity>>

    @Query("SELECT * FROM one_photos ORDER BY fetchedAtMillis DESC")
    suspend fun getAllOnce(): List<OnePhotoEntity>

    @Query("SELECT * FROM one_photos WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): OnePhotoEntity?

    @Query("SELECT * FROM one_photos WHERE localPath = :path LIMIT 1")
    suspend fun getByLocalPath(path: String): OnePhotoEntity?

    @Query("SELECT * FROM one_photos WHERE issueDate = :issueDate LIMIT 1")
    suspend fun getByDate(issueDate: String): OnePhotoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(photo: OnePhotoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(photos: List<OnePhotoEntity>)

    @Query("UPDATE one_photos SET isViewed = 1, viewedAtMillis = :viewedAt WHERE id = :id")
    suspend fun markViewed(id: String, viewedAt: Long)

    @Query("UPDATE one_photos SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("DELETE FROM one_photos")
    suspend fun clearAll()
}

@Dao
interface SyncJobDao {
    @Query("SELECT * FROM sync_jobs ORDER BY createdAtMillis ASC")
    fun observeAllJobs(): Flow<List<SyncJobEntity>>

    @Query("SELECT * FROM sync_jobs WHERE status IN ('PENDING', 'SYNCING', 'FAILED') ORDER BY createdAtMillis ASC")
    suspend fun getIncompleteJobs(): List<SyncJobEntity>

    @Query("SELECT * FROM sync_jobs WHERE jobType = :jobType AND ((targetEventId IS NULL AND :targetEventId IS NULL) OR targetEventId = :targetEventId) AND status IN ('PENDING', 'SYNCING', 'FAILED') LIMIT 1")
    suspend fun findActiveDuplicate(jobType: String, targetEventId: Long?): SyncJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(job: SyncJobEntity): Long

    @Update
    suspend fun update(job: SyncJobEntity)

    @Query("UPDATE sync_jobs SET status = 'PENDING', updatedAtMillis = :now WHERE status = 'SYNCING'")
    suspend fun resetStuckRunningJobs(now: Long)

    @Query("UPDATE sync_jobs SET status = 'PENDING', errorMessage = NULL, updatedAtMillis = :now WHERE status = 'FAILED'")
    suspend fun retryAllFailedJobs(now: Long)

    @Query("DELETE FROM sync_jobs WHERE status = 'SYNCED' AND updatedAtMillis < :olderThanMillis")
    suspend fun pruneOldCompleted(olderThanMillis: Long)

    @Query("DELETE FROM sync_jobs WHERE targetEventId = :eventId")
    suspend fun deleteJobsForEvent(eventId: Long)

    @Query("DELETE FROM sync_jobs")
    suspend fun clearAll()
}

@Dao
interface DraftDao {
    @Query("SELECT * FROM drafts ORDER BY updatedAtMillis DESC, id DESC")
    fun observeAllDrafts(): Flow<List<DraftEntity>>

    @Query("SELECT * FROM drafts ORDER BY updatedAtMillis DESC, id DESC")
    suspend fun getAllOnce(): List<DraftEntity>

    @Query("SELECT * FROM drafts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(draft: DraftEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(drafts: List<DraftEntity>)

    @Query("DELETE FROM drafts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM drafts")
    suspend fun clearAll()
}
