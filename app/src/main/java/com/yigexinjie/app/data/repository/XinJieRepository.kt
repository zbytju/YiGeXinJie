package com.yigexinjie.app.data.repository

import android.net.Uri
import com.yigexinjie.app.data.backup.BackupManager
import com.yigexinjie.app.data.backup.BackupSummary
import com.yigexinjie.app.data.db.AppDatabase
import com.yigexinjie.app.data.db.DraftEntity
import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.data.db.GlobalMindStateEntity
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.db.OnePhotoEntity
import com.yigexinjie.app.data.db.ReflectionEntity
import com.yigexinjie.app.data.db.ScoreHistoryEntity
import com.yigexinjie.app.data.db.ScoreSource
import com.yigexinjie.app.data.db.SyncStatus
import com.yigexinjie.app.data.network.OneFetchResult
import com.yigexinjie.app.data.network.OnePhotoFetcher
import com.yigexinjie.app.data.network.PickRandomPhotoResult
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.data.prefs.SettingsRepository
import com.yigexinjie.app.data.sync.AiSyncEngine
import com.yigexinjie.app.data.sync.StrictSyncOverview
import com.yigexinjie.app.util.Formatters
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class XinJieRepository(
    val db: AppDatabase,
    val settingsRepo: SettingsRepository,
    val onePhotoFetcher: OnePhotoFetcher,
    val syncEngine: AiSyncEngine,
    val backupManager: BackupManager
) {
    val eventsFlow: Flow<List<HeartEventEntity>> = db.heartEventDao().observeAllEvents()
    val globalStateFlow: Flow<GlobalMindStateEntity?> = db.globalMindStateDao().observeState()
    val settingsFlow: Flow<AppSettings> = settingsRepo.settingsFlow
    val allPhotosFlow: Flow<List<OnePhotoEntity>> = db.onePhotoDao().observeAll()
    val viewedPhotosFlow: Flow<List<OnePhotoEntity>> = db.onePhotoDao().observeViewed()
    val scoreHistoryFlow: Flow<List<ScoreHistoryEntity>> = db.scoreHistoryDao().observeAll()
    val draftsFlow: Flow<List<DraftEntity>> = db.draftDao().observeAllDrafts()
    val syncOverviewFlow: Flow<StrictSyncOverview> = syncEngine.syncOverviewFlow

    fun observeEvent(id: Long): Flow<HeartEventEntity?> = db.heartEventDao().observeEvent(id)
    fun observeReflections(eventId: Long): Flow<List<ReflectionEntity>> = db.reflectionDao().observeForEvent(eventId)
    fun observeEventScoreHistory(eventId: Long): Flow<List<ScoreHistoryEntity>> = db.scoreHistoryDao().observeForEvent(eventId)

    suspend fun initializeApp() {
        onePhotoFetcher.ensureStarterPhotosSeeded()
        syncEngine.onAppStartOrResume()
    }

    /**
     * Auto-saves or manually saves a draft to local 草稿箱 ONLY.
     * Never writes to heart_events and never triggers DeepSeek AI sync.
     */
    suspend fun upsertDraft(
        draftId: Long?,
        type: String,
        title: String,
        content: String,
        eventTimeMillis: Long,
        scoreText: String,
        tags: String,
        imagePath: String?,
        imageAssetId: String?,
        imageCaption: String?,
        capsuleRemindAtMillis: Long?
    ): Long {
        val now = System.currentTimeMillis()
        val existing = draftId?.let { db.draftDao().getById(it) }
        val entity = DraftEntity(
            id = existing?.id ?: (draftId ?: 0L),
            type = type,
            title = title,
            content = content,
            eventTimeMillis = eventTimeMillis,
            scoreText = scoreText,
            tags = tags,
            imagePath = imagePath,
            imageAssetId = imageAssetId,
            imageCaption = imageCaption,
            capsuleRemindAtMillis = capsuleRemindAtMillis,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        return db.draftDao().upsert(entity)
    }

    suspend fun deleteDraft(draftId: Long) {
        db.draftDao().deleteById(draftId)
    }

    suspend fun createEvent(
        type: String,
        title: String,
        content: String,
        eventTimeMillis: Long,
        signedScore: Double,
        tags: String,
        imagePath: String?,
        imageAssetId: String?,
        imageCaption: String?,
        capsuleRemindAtMillis: Long?,
        sourceDraftId: Long? = null
    ): Long {
        val now = System.currentTimeMillis()
        val settings = settingsRepo.getSettingsOnce()
        val entity = HeartEventEntity(
            type = type,
            title = title.trim(),
            content = content.trim(),
            eventTimeMillis = eventTimeMillis,
            createdAtMillis = now,
            updatedAtMillis = now,
            initialScore = signedScore,
            currentScore = signedScore,
            isReleased = false,
            tags = tags.trim(),
            imagePath = imagePath,
            imageAssetId = imageAssetId,
            imageCaption = imageCaption,
            aiSyncStatus = if (settings.aiEnabled) SyncStatus.PENDING else SyncStatus.DISABLED,
            capsuleRemindAtMillis = capsuleRemindAtMillis
        )
        val newId = db.heartEventDao().insertEvent(entity)
        db.scoreHistoryDao().insert(
            ScoreHistoryEntity(
                eventId = newId,
                score = signedScore,
                source = ScoreSource.INITIAL,
                note = "初始记录",
                recordedAtMillis = now
            )
        )
        if (imageAssetId != null || imagePath != null) {
            onePhotoFetcher.markPhotoUsed(imageAssetId, imagePath)
        }
        if (sourceDraftId != null && sourceDraftId > 0L) {
            db.draftDao().deleteById(sourceDraftId)
        }
        syncEngine.enqueueEventSync(newId)
        return newId
    }

    suspend fun updateEvent(
        existing: HeartEventEntity,
        type: String,
        title: String,
        content: String,
        eventTimeMillis: Long,
        newSignedScore: Double,
        tags: String,
        imagePath: String?,
        imageAssetId: String?,
        imageCaption: String?,
        capsuleRemindAtMillis: Long?
    ) {
        val now = System.currentTimeMillis()
        val effectiveScore = if (existing.isReleased) 0.0 else newSignedScore
        val scoreChanged = effectiveScore != existing.currentScore
        val updated = existing.copy(
            type = type,
            title = title.trim(),
            content = content.trim(),
            eventTimeMillis = eventTimeMillis,
            updatedAtMillis = now,
            currentScore = effectiveScore,
            tags = tags.trim(),
            imagePath = imagePath,
            imageAssetId = imageAssetId,
            imageCaption = imageCaption,
            capsuleRemindAtMillis = capsuleRemindAtMillis
        )
        db.heartEventDao().updateEvent(updated)
        if (scoreChanged) {
            db.scoreHistoryDao().insert(
                ScoreHistoryEntity(
                    eventId = existing.id,
                    score = effectiveScore,
                    source = ScoreSource.USER_EDIT,
                    note = "编辑修改分值",
                    recordedAtMillis = now
                )
            )
        }
        if (imageAssetId != null || imagePath != null) {
            onePhotoFetcher.markPhotoUsed(imageAssetId, imagePath)
        }
        syncEngine.enqueueEventSync(existing.id)
    }

    suspend fun addReflection(
        event: HeartEventEntity,
        reflectionText: String,
        updatedSignedScore: Double?,
        reflectionTimeMillis: Long = System.currentTimeMillis()
    ) {
        val now = System.currentTimeMillis()
        val deltaNote = if (updatedSignedScore != null && !event.isReleased && updatedSignedScore != event.currentScore) {
            val label = if (event.type == EventType.KNOT) "心结值" else "开心值"
            "$label 调整为 ${Formatters.formatScore(updatedSignedScore)}"
        } else null

        db.reflectionDao().insert(
            ReflectionEntity(
                eventId = event.id,
                content = reflectionText.trim(),
                createdAtMillis = reflectionTimeMillis,
                scoreDeltaNote = deltaNote
            )
        )

        if (updatedSignedScore != null && !event.isReleased && updatedSignedScore != event.currentScore) {
            db.heartEventDao().updateEvent(
                event.copy(
                    currentScore = updatedSignedScore,
                    updatedAtMillis = now
                )
            )
            db.scoreHistoryDao().insert(
                ScoreHistoryEntity(
                    eventId = event.id,
                    score = updatedSignedScore,
                    source = ScoreSource.USER_EDIT,
                    note = "追加感想时调整分值",
                    recordedAtMillis = reflectionTimeMillis
                )
            )
        } else {
            db.heartEventDao().updateEvent(event.copy(updatedAtMillis = now))
        }

        // Re-analyze this event (also refreshes pre-generated release epilogue) and global mind state
        syncEngine.enqueueEventSync(event.id)
    }

    /**
     * Marks a knot as 「已释怀」:
     * - Automatically zeros currentScore to 0.0
     * - Records release milestone in score history
     * - Returns the pre-generated epilogue immediately (zero wait!)
     */
    suspend fun releaseKnot(event: HeartEventEntity): String {
        val now = System.currentTimeMillis()
        db.heartEventDao().markReleased(event.id, now)
        db.scoreHistoryDao().insert(
            ScoreHistoryEntity(
                eventId = event.id,
                score = 0.0,
                source = ScoreSource.RELEASE,
                note = "手动标记已释怀，分值归零",
                recordedAtMillis = now
            )
        )
        syncEngine.enqueueGlobalStateRefresh()
        return event.aiReleaseEpilogue?.takeIf { it.isNotBlank() }
            ?: "关于「${event.title}」的那个结，今天终于由你自己亲手松开了。愿从此清风徐来，心无挂碍。"
    }

    suspend fun deleteEvent(eventId: Long) {
        db.syncJobDao().deleteJobsForEvent(eventId)
        db.heartEventDao().deleteEventById(eventId)
        syncEngine.enqueueGlobalStateRefresh()
    }

    suspend fun pickRandomCachedPhoto(previousAssetId: String?, previousPath: String?): PickRandomPhotoResult {
        val autoEnabled = settingsRepo.getSettingsOnce().autoReplenishOnePhotos
        return onePhotoFetcher.pickRandomFromCacheAndTrackViewed(
            previousAssetId = previousAssetId,
            previousPath = previousPath,
            autoReplenishIfExhausted = autoEnabled
        )
    }

    /**
     * Automatically fetches a wide-span historical batch (2014–present) of ONE photos whenever:
     * 1) The app is opened on a new calendar day, OR
     * 2) Local unviewed photos are exhausted (or nearly exhausted, <= 1 left).
     * Respects settings.autoReplenishOnePhotos.
     */
    suspend fun maybeAutoReplenishOnePhotos(forceWhenLow: Boolean = true): Int {
        val settings = settingsRepo.getSettingsOnce()
        if (!settings.autoReplenishOnePhotos) return 0

        onePhotoFetcher.ensureStarterPhotosSeeded()
        val todayIso = Formatters.todayIsoDate()
        val unviewedCount = onePhotoFetcher.getUnviewedValidCount()
        val needsDaily = settings.lastPhotoReplenishDate != todayIso
        val needsRefill = forceWhenLow && unviewedCount <= 1

        if (!needsDaily && !needsRefill) return 0

        val targetCount = if (unviewedCount == 0) 6 else 5
        val added = onePhotoFetcher.replenishWideSpanBatch(targetNewCount = targetCount)
        if (added.isNotEmpty()) {
            settingsRepo.update { it.copy(lastPhotoReplenishDate = todayIso) }
        }
        return added.size
    }

    suspend fun replenishWideSpanNow(count: Int = 6): Int {
        val added = onePhotoFetcher.replenishWideSpanBatch(targetNewCount = count)
        if (added.isNotEmpty()) {
            settingsRepo.update { it.copy(lastPhotoReplenishDate = Formatters.todayIsoDate()) }
        }
        return added.size
    }

    suspend fun fetchLatestOneBatch(cursorId: Int = 0): OneFetchResult =
        onePhotoFetcher.fetchLatestBatch(cursorId = cursorId)

    suspend fun fetchOnePhotoForDate(date: LocalDate): OnePhotoEntity? =
        onePhotoFetcher.fetchPhotoForDate(date)

    suspend fun fetchRandomHistoricalOnePhoto(): OnePhotoEntity? =
        onePhotoFetcher.fetchRandomHistoricalPhoto()

    suspend fun importUserPhoto(uri: Uri): String? =
        onePhotoFetcher.importUserPhoto(uri)

    suspend fun toggleFavoritePhoto(photo: OnePhotoEntity) {
        db.onePhotoDao().setFavorite(photo.id, !photo.isFavorite)
    }

    suspend fun markPhotoViewed(photo: OnePhotoEntity) {
        db.onePhotoDao().markViewed(photo.id, System.currentTimeMillis())
    }

    suspend fun exportBackup(uri: Uri): BackupSummary = backupManager.exportFullBackup(uri)
    suspend fun restoreBackup(uri: Uri): BackupSummary = backupManager.restoreFullBackup(uri)

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) = settingsRepo.update(transform)
    suspend fun resetApiUsage() = settingsRepo.resetApiUsage()

    fun retryAllSync() = syncEngine.retryAllUnsynced()
    fun refreshGlobalAnalysis() = syncEngine.enqueueGlobalStateRefresh()
    fun runDailyFadeNow() = syncEngine.enqueueDailyFadeNow()
}
