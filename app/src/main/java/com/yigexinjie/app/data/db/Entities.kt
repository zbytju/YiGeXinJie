package com.yigexinjie.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object EventType {
    const val KNOT = "KNOT"
    const val JOY = "JOY"
}

object SyncStatus {
    const val PENDING = "PENDING"
    const val SYNCING = "SYNCING"
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"
    const val DISABLED = "DISABLED"
}

object SyncJobType {
    const val EVENT_ANALYSIS = "EVENT_ANALYSIS"
    const val DAILY_FADE = "DAILY_FADE"
    const val GLOBAL_STATE = "GLOBAL_STATE"
}

object ScoreSource {
    const val INITIAL = "INITIAL"
    const val USER_EDIT = "USER_EDIT"
    const val AI_FADE = "AI_FADE"
    const val RELEASE = "RELEASE"
}

@Entity(tableName = "heart_events")
data class HeartEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: String = EventType.KNOT,
    val title: String,
    val content: String,
    val eventTimeMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val initialScore: Double,
    val currentScore: Double,
    val isReleased: Boolean = false,
    val releasedAtMillis: Long? = null,
    val tags: String = "",
    val imagePath: String? = null,
    val imageAssetId: String? = null,
    val imageCaption: String? = null,
    val aiAnalysis: String? = null,
    val aiReasoning: String? = null,
    val aiReleaseEpilogue: String? = null,
    val aiSyncStatus: String = SyncStatus.PENDING,
    val aiSyncError: String? = null,
    val aiSyncedAtMillis: Long? = null,
    val lastFadeDate: String? = null,
    val fadeNote: String? = null,
    val capsuleRemindAtMillis: Long? = null,
    val capsuleNotified: Boolean = false
)

@Entity(
    tableName = "reflections",
    foreignKeys = [
        ForeignKey(
            entity = HeartEventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("eventId")]
)
data class ReflectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val eventId: Long,
    val content: String,
    val createdAtMillis: Long,
    val scoreDeltaNote: String? = null
)

@Entity(
    tableName = "score_history",
    foreignKeys = [
        ForeignKey(
            entity = HeartEventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("eventId")]
)
data class ScoreHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val eventId: Long,
    val score: Double,
    val source: String,
    val note: String? = null,
    val recordedAtMillis: Long
)

@Entity(tableName = "global_mind_state")
data class GlobalMindStateEntity(
    @PrimaryKey
    val id: Long = 1L,
    val scopeKey: String = "ALL",
    val totalScore: Double = 0.0,
    val eventCount: Int = 0,
    val toneUsed: String = "",
    val analysisText: String = "",
    val suggestionText: String = "",
    val reasoningText: String? = null,
    val syncStatus: String = SyncStatus.PENDING,
    val syncError: String? = null,
    val updatedAtMillis: Long = 0L
)

@Entity(tableName = "one_photos")
data class OnePhotoEntity(
    @PrimaryKey
    val id: String,
    val issueNumber: String,
    val issueDate: String,
    val remoteUrl: String,
    val localPath: String,
    val pictureAuthor: String,
    val quote: String,
    val quoteAuthor: String,
    val fetchedAtMillis: Long,
    val isViewed: Boolean = false,
    val viewedAtMillis: Long? = null,
    val isFavorite: Boolean = false
)

@Entity(tableName = "sync_jobs")
data class SyncJobEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val jobType: String,
    val targetEventId: Long? = null,
    val status: String = SyncStatus.PENDING,
    val errorMessage: String? = null,
    val attemptCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Local-only draft stored in 草稿箱.
 * Strictly isolated from HeartEventEntity so drafts are NEVER uploaded to DeepSeek
 * and NEVER counted in current mind state until explicitly published.
 */
@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: String = EventType.KNOT,
    val title: String = "",
    val content: String = "",
    val eventTimeMillis: Long = System.currentTimeMillis(),
    val scoreText: String = "50",
    val tags: String = "",
    val imagePath: String? = null,
    val imageAssetId: String? = null,
    val imageCaption: String? = null,
    val capsuleRemindAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
