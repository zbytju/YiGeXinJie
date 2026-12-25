package com.yigexinjie.app.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.yigexinjie.app.data.db.AppDatabase
import com.yigexinjie.app.data.db.GlobalMindStateEntity
import com.yigexinjie.app.data.db.ScoreHistoryEntity
import com.yigexinjie.app.data.db.ScoreSource
import com.yigexinjie.app.data.db.SyncJobEntity
import com.yigexinjie.app.data.db.SyncJobType
import com.yigexinjie.app.data.db.SyncStatus
import com.yigexinjie.app.data.network.DeepSeekClient
import com.yigexinjie.app.data.prefs.SettingsRepository
import com.yigexinjie.app.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import kotlin.math.abs

data class SyncItemDetail(
    val key: String,
    val title: String,
    val kindLabel: String,
    val status: String,
    val error: String?,
    val updatedAtMillis: Long
)

data class StrictSyncOverview(
    val aiEnabled: Boolean,
    val apiKeyConfigured: Boolean = true,
    val isAllSynced: Boolean,
    val isSyncingNow: Boolean,
    val pendingCount: Int,
    val failedCount: Int,
    val totalUnsynced: Int,
    val activeLabel: String?,
    val items: List<SyncItemDetail>
)

class AiSyncEngine(
    private val context: Context,
    private val db: AppDatabase,
    private val settingsRepo: SettingsRepository,
    private val deepSeekClient: DeepSeekClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val runMutex = Mutex()

    /**
     * Strict real-time aggregation of ALL sync items across the entire app:
     * If ANY single event analysis, daily fade job, or global mind state analysis is
     * PENDING, SYNCING, or FAILED, isAllSynced is FALSE.
     */
    val syncOverviewFlow: Flow<StrictSyncOverview> = combine(
        settingsRepo.settingsFlow,
        db.heartEventDao().observeAllEvents(),
        db.globalMindStateDao().observeState(),
        db.syncJobDao().observeAllJobs()
    ) { settings, events, globalState, jobs ->
        if (!settings.aiEnabled) {
            return@combine StrictSyncOverview(
                aiEnabled = false,
                apiKeyConfigured = settings.apiKey.isNotBlank(),
                isAllSynced = true,
                isSyncingNow = false,
                pendingCount = 0,
                failedCount = 0,
                totalUnsynced = 0,
                activeLabel = "AI 已关闭",
                items = emptyList()
            )
        }

        if (settings.apiKey.isBlank()) {
            return@combine StrictSyncOverview(
                aiEnabled = true,
                apiKeyConfigured = false,
                isAllSynced = true,
                isSyncingNow = false,
                pendingCount = 0,
                failedCount = 0,
                totalUnsynced = 0,
                activeLabel = "待配置 API Key",
                items = emptyList()
            )
        }

        val details = mutableListOf<SyncItemDetail>()
        val activeJobs = jobs.filter { it.status != SyncStatus.SYNCED }

        // 1. Check every single event's sync status
        events.forEach { ev ->
            if (ev.aiSyncStatus != SyncStatus.SYNCED) {
                details.add(
                    SyncItemDetail(
                        key = "event_${ev.id}",
                        title = ev.title,
                        kindLabel = "单事件分析与结语",
                        status = if (ev.aiSyncStatus == SyncStatus.DISABLED) SyncStatus.PENDING else ev.aiSyncStatus,
                        error = ev.aiSyncError,
                        updatedAtMillis = ev.updatedAtMillis
                    )
                )
            }
        }

        // 2. Check daily fade jobs in queue
        activeJobs.filter { it.jobType == SyncJobType.DAILY_FADE }.forEach { job ->
            details.add(
                SyncItemDetail(
                    key = "fade_${job.id}",
                    title = "每日 AI 情绪淡忘评估",
                    kindLabel = "淡忘模型",
                    status = job.status,
                    error = job.errorMessage,
                    updatedAtMillis = job.updatedAtMillis
                )
            )
        }

        // 3. Check global psychological state analysis
        val globalJobActive = activeJobs.firstOrNull { it.jobType == SyncJobType.GLOBAL_STATE }
        if (events.isNotEmpty()) {
            val gStatus = when {
                globalJobActive != null -> globalJobActive.status
                globalState == null -> SyncStatus.PENDING
                globalState.syncStatus != SyncStatus.SYNCED -> globalState.syncStatus
                else -> SyncStatus.SYNCED
            }
            if (gStatus != SyncStatus.SYNCED) {
                details.add(
                    SyncItemDetail(
                        key = "global_state",
                        title = "当前心理状态全局分析",
                        kindLabel = "全局洞察",
                        status = gStatus,
                        error = globalJobActive?.errorMessage ?: globalState?.syncError,
                        updatedAtMillis = globalJobActive?.updatedAtMillis ?: globalState?.updatedAtMillis ?: 0L
                    )
                )
            }
        }

        val syncingItems = details.filter { it.status == SyncStatus.SYNCING }
        val failedItems = details.filter { it.status == SyncStatus.FAILED }
        val pendingItems = details.filter { it.status == SyncStatus.PENDING }
        val totalUnsynced = details.size

        StrictSyncOverview(
            aiEnabled = true,
            apiKeyConfigured = true,
            isAllSynced = totalUnsynced == 0,
            isSyncingNow = syncingItems.isNotEmpty(),
            pendingCount = pendingItems.size + syncingItems.size,
            failedCount = failedItems.size,
            totalUnsynced = totalUnsynced,
            activeLabel = syncingItems.firstOrNull()?.title,
            items = details
        )
    }

    /**
     * Called on every app launch / resume:
     * 1. Recovers any interrupted jobs from unexpected exit
     * 2. Re-queues any event not yet SYNCED
     * 3. Checks if a new day requires Daily AI Fade evaluation
     * 4. Re-queues Global Mind State if missing or unsynced
     * 5. Runs queue immediately + schedules WorkManager fallback
     */
    fun onAppStartOrResume() {
        scope.launch {
            val settings = settingsRepo.getSettingsOnce()
            if (!settings.aiEnabled || settings.apiKey.isBlank()) return@launch

            val now = System.currentTimeMillis()
            db.syncJobDao().resetStuckRunningJobs(now)
            db.syncJobDao().retryAllFailedJobs(now)

            val allEvents = db.heartEventDao().getAllEventsOnce()

            // Re-enqueue any event that did not finish syncing
            allEvents.forEach { ev ->
                if (ev.aiSyncStatus != SyncStatus.SYNCED) {
                    db.heartEventDao().updateSyncStatus(ev.id, SyncStatus.PENDING, null, now)
                    enqueueJobUnique(SyncJobType.EVENT_ANALYSIS, ev.id)
                }
            }

            // Daily AI Fade check (once per calendar day when there are active events)
            val todayIso = Formatters.todayIsoDate()
            val hasFadeableEvents = allEvents.any { !it.isReleased && abs(it.currentScore) > 1e-9 && it.lastFadeDate != todayIso }
            if (settings.dailyAiFadeEnabled && settings.lastDailyFadeDate != todayIso && hasFadeableEvents) {
                enqueueJobUnique(SyncJobType.DAILY_FADE, null)
            }

            // Ensure global mind state is synced if events exist
            val globalState = db.globalMindStateDao().getStateOnce()
            if (allEvents.isNotEmpty() && (globalState == null || globalState.syncStatus != SyncStatus.SYNCED)) {
                enqueueJobUnique(SyncJobType.GLOBAL_STATE, null)
            }

            triggerExecution()
        }
    }

    fun enqueueEventSync(eventId: Long) {
        scope.launch {
            val settings = settingsRepo.getSettingsOnce()
            val now = System.currentTimeMillis()
            if (!settings.aiEnabled || settings.apiKey.isBlank()) {
                db.heartEventDao().updateSyncStatus(eventId, SyncStatus.DISABLED, null, now)
                return@launch
            }
            db.heartEventDao().updateSyncStatus(eventId, SyncStatus.PENDING, null, now)
            markGlobalStatePending()
            enqueueJobUnique(SyncJobType.EVENT_ANALYSIS, eventId)
            enqueueJobUnique(SyncJobType.GLOBAL_STATE, null)
            triggerExecution()
        }
    }

    fun enqueueGlobalStateRefresh() {
        scope.launch {
            val settings = settingsRepo.getSettingsOnce()
            if (!settings.aiEnabled || settings.apiKey.isBlank()) return@launch
            markGlobalStatePending()
            enqueueJobUnique(SyncJobType.GLOBAL_STATE, null)
            triggerExecution()
        }
    }

    fun enqueueDailyFadeNow() {
        scope.launch {
            val settings = settingsRepo.getSettingsOnce()
            if (!settings.aiEnabled || settings.apiKey.isBlank()) return@launch
            enqueueJobUnique(SyncJobType.DAILY_FADE, null)
            enqueueJobUnique(SyncJobType.GLOBAL_STATE, null)
            triggerExecution()
        }
    }

    fun retryAllUnsynced() {
        scope.launch {
            val settings = settingsRepo.getSettingsOnce()
            if (!settings.aiEnabled || settings.apiKey.isBlank()) return@launch
            val now = System.currentTimeMillis()
            db.syncJobDao().resetStuckRunningJobs(now)
            db.syncJobDao().retryAllFailedJobs(now)

            val allEvents = db.heartEventDao().getAllEventsOnce()
            allEvents.filter { it.aiSyncStatus != SyncStatus.SYNCED }.forEach { ev ->
                db.heartEventDao().updateSyncStatus(ev.id, SyncStatus.PENDING, null, now)
                enqueueJobUnique(SyncJobType.EVENT_ANALYSIS, ev.id)
            }
            val globalState = db.globalMindStateDao().getStateOnce()
            if (allEvents.isNotEmpty() && (globalState == null || globalState.syncStatus != SyncStatus.SYNCED)) {
                markGlobalStatePending()
                enqueueJobUnique(SyncJobType.GLOBAL_STATE, null)
            }
            triggerExecution()
        }
    }

    private suspend fun markGlobalStatePending() {
        val current = db.globalMindStateDao().getStateOnce()
        val now = System.currentTimeMillis()
        if (current != null) {
            db.globalMindStateDao().upsert(current.copy(syncStatus = SyncStatus.PENDING, syncError = null, updatedAtMillis = now))
        } else {
            db.globalMindStateDao().upsert(
                GlobalMindStateEntity(
                    id = 1L,
                    syncStatus = SyncStatus.PENDING,
                    updatedAtMillis = now
                )
            )
        }
    }

    private suspend fun enqueueJobUnique(jobType: String, targetEventId: Long?) {
        val now = System.currentTimeMillis()
        val existing = db.syncJobDao().findActiveDuplicate(jobType, targetEventId)
        if (existing != null) {
            if (existing.status == SyncStatus.FAILED) {
                db.syncJobDao().update(existing.copy(status = SyncStatus.PENDING, errorMessage = null, updatedAtMillis = now))
            }
            return
        }
        db.syncJobDao().insert(
            SyncJobEntity(
                jobType = jobType,
                targetEventId = targetEventId,
                status = SyncStatus.PENDING,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    private fun triggerExecution() {
        scheduleBackgroundWorker()
        scope.launch {
            processPendingQueue()
        }
    }

    private fun scheduleBackgroundWorker() {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<AiSyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "xinjie_ai_sync_work",
                ExistingWorkPolicy.KEEP,
                req
            )
        }
    }

    /**
     * Sequentially drains all PENDING jobs in priority order:
     * 1) EVENT_ANALYSIS  2) DAILY_FADE  3) GLOBAL_STATE
     * Returns true if no jobs failed.
     */
    suspend fun processPendingQueue(): Boolean = runMutex.withLock {
        val settings = settingsRepo.getSettingsOnce()
        if (!settings.aiEnabled || settings.apiKey.isBlank()) return@withLock true

        var hadFailure = false

        while (true) {
            val currentSettings = settingsRepo.getSettingsOnce()
            if (!currentSettings.aiEnabled || currentSettings.apiKey.isBlank()) break

            val incomplete = db.syncJobDao().getIncompleteJobs()
                .filter { it.status == SyncStatus.PENDING }
                .sortedWith(
                    compareBy<SyncJobEntity> { jobPriority(it.jobType) }
                        .thenBy { it.createdAtMillis }
                )

            val job = incomplete.firstOrNull() ?: break
            val now = System.currentTimeMillis()
            db.syncJobDao().update(
                job.copy(
                    status = SyncStatus.SYNCING,
                    attemptCount = job.attemptCount + 1,
                    errorMessage = null,
                    updatedAtMillis = now
                )
            )

            val result = runCatching {
                when (job.jobType) {
                    SyncJobType.EVENT_ANALYSIS -> executeEventAnalysisJob(job, currentSettings)
                    SyncJobType.DAILY_FADE -> executeDailyFadeJob(currentSettings)
                    SyncJobType.GLOBAL_STATE -> executeGlobalStateJob(currentSettings)
                }
            }

            val doneTime = System.currentTimeMillis()
            if (result.isSuccess) {
                db.syncJobDao().update(
                    job.copy(
                        status = SyncStatus.SYNCED,
                        errorMessage = null,
                        updatedAtMillis = doneTime
                    )
                )
            } else {
                hadFailure = true
                val errMsg = result.exceptionOrNull()?.message ?: "同步失败，请稍后重试"
                db.syncJobDao().update(
                    job.copy(
                        status = SyncStatus.FAILED,
                        errorMessage = errMsg,
                        updatedAtMillis = doneTime
                    )
                )
                if (job.jobType == SyncJobType.EVENT_ANALYSIS && job.targetEventId != null) {
                    db.heartEventDao().updateSyncStatus(job.targetEventId, SyncStatus.FAILED, errMsg, doneTime)
                }
                if (job.jobType == SyncJobType.GLOBAL_STATE) {
                    val prev = db.globalMindStateDao().getStateOnce() ?: GlobalMindStateEntity(id = 1L)
                    db.globalMindStateDao().upsert(
                        prev.copy(syncStatus = SyncStatus.FAILED, syncError = errMsg, updatedAtMillis = doneTime)
                    )
                }
            }
        }

        // Clean up synced job history older than 24h
        db.syncJobDao().pruneOldCompleted(System.currentTimeMillis() - 24 * 3600 * 1000L)
        !hadFailure
    }

    private suspend fun executeEventAnalysisJob(job: SyncJobEntity, settings: com.yigexinjie.app.data.prefs.AppSettings) {
        val eventId = job.targetEventId ?: return
        val event = db.heartEventDao().getEventById(eventId) ?: return
        val now = System.currentTimeMillis()
        db.heartEventDao().updateSyncStatus(eventId, SyncStatus.SYNCING, null, now)

        val reflections = db.reflectionDao().getForEventOnce(eventId)
        val aiRes = deepSeekClient.analyzeSingleEvent(event, reflections, settings)
        recordUsageIfPresent(aiRes.usage)
        db.heartEventDao().saveAiAnalysis(
            eventId = eventId,
            analysis = aiRes.analysis,
            reasoning = aiRes.reasoning,
            epilogue = aiRes.releaseEpilogue,
            status = SyncStatus.SYNCED,
            syncedAt = System.currentTimeMillis()
        )
    }

    private suspend fun executeDailyFadeJob(settings: com.yigexinjie.app.data.prefs.AppSettings) {
        val today = LocalDate.now()
        val todayIso = today.toString()
        val allEvents = db.heartEventDao().getAllEventsOnce()
        val activeEvents = allEvents.filter { !it.isReleased && abs(it.currentScore) > 1e-9 }
        if (activeEvents.isEmpty()) {
            settingsRepo.update { it.copy(lastDailyFadeDate = todayIso) }
            return
        }

        val reflectionsMap = db.reflectionDao().getAllOnce().groupBy { it.eventId }
        val fadeResult = deepSeekClient.evaluateDailyFade(activeEvents, reflectionsMap, today, settings)
        recordUsageIfPresent(fadeResult.usage)
        val now = System.currentTimeMillis()

        fadeResult.updates.forEach { upd ->
            db.heartEventDao().applyAiFade(
                eventId = upd.eventId,
                newScore = upd.newScore,
                fadeDate = todayIso,
                fadeNote = upd.note,
                updatedAt = now
            )
            db.scoreHistoryDao().insert(
                ScoreHistoryEntity(
                    eventId = upd.eventId,
                    score = upd.newScore,
                    source = ScoreSource.AI_FADE,
                    note = upd.note,
                    recordedAtMillis = now
                )
            )
        }
        settingsRepo.update { it.copy(lastDailyFadeDate = todayIso) }
        // Queue a global state refresh after daily fade updates scores
        markGlobalStatePending()
        enqueueJobUnique(SyncJobType.GLOBAL_STATE, null)
    }

    private suspend fun executeGlobalStateJob(settings: com.yigexinjie.app.data.prefs.AppSettings) {
        val allEvents = db.heartEventDao().getAllEventsOnce()
        val now = System.currentTimeMillis()
        if (allEvents.isEmpty()) {
            db.globalMindStateDao().upsert(
                GlobalMindStateEntity(
                    id = 1L,
                    scopeKey = settings.defaultTimeSpan.key,
                    totalScore = 0.0,
                    eventCount = 0,
                    toneUsed = "静候初遇",
                    analysisText = "这里还很安静。当你愿意写下第一个心结，或者藏进一件开心的小事时，我会认真读懂你的心情。",
                    suggestionText = "点击右下角「记录」，写下今天心里泛起的一点涟漪吧。",
                    reasoningText = null,
                    syncStatus = SyncStatus.SYNCED,
                    syncError = null,
                    updatedAtMillis = now
                )
            )
            return
        }

        val prev = db.globalMindStateDao().getStateOnce() ?: GlobalMindStateEntity(id = 1L)
        db.globalMindStateDao().upsert(prev.copy(syncStatus = SyncStatus.SYNCING, syncError = null, updatedAtMillis = now))

        val scopedEvents = Formatters.filterEventsBySpan(allEvents, settings.defaultTimeSpan)
        val scopedTotal = Formatters.computeMindScore(scopedEvents)
        val allTotal = Formatters.computeMindScore(allEvents)
        val reflectionsMap = db.reflectionDao().getAllOnce().groupBy { it.eventId }

        val res = deepSeekClient.analyzeGlobalMindState(
            allEvents = allEvents,
            reflectionsMap = reflectionsMap,
            scopeLabel = settings.defaultTimeSpan.label,
            scopedTotalScore = scopedTotal,
            allTotalScore = allTotal,
            settings = settings
        )
        recordUsageIfPresent(res.usage)

        db.globalMindStateDao().upsert(
            GlobalMindStateEntity(
                id = 1L,
                scopeKey = settings.defaultTimeSpan.key,
                totalScore = scopedTotal,
                eventCount = allEvents.size,
                toneUsed = res.toneUsed,
                analysisText = res.analysis,
                suggestionText = res.suggestion,
                reasoningText = res.reasoning,
                syncStatus = SyncStatus.SYNCED,
                syncError = null,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    private suspend fun recordUsageIfPresent(usage: com.yigexinjie.app.data.network.ApiTokenUsage) {
        if (usage.cacheHitTokens > 0L || usage.cacheMissTokens > 0L || usage.completionTokens > 0L) {
            settingsRepo.recordApiUsage(
                cacheHitTokens = usage.cacheHitTokens,
                cacheMissTokens = usage.cacheMissTokens,
                completionTokens = usage.completionTokens,
                reasoningTokens = usage.reasoningTokens,
                estimatedCostMicroCny = usage.estimatedCostMicroCny
            )
        }
    }

    private fun jobPriority(type: String): Int = when (type) {
        SyncJobType.EVENT_ANALYSIS -> 0
        SyncJobType.DAILY_FADE -> 1
        SyncJobType.GLOBAL_STATE -> 2
        else -> 3
    }
}
