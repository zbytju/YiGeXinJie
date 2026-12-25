package com.yigexinjie.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yigexinjie.app.XinJieApplication
import com.yigexinjie.app.data.db.DraftEntity
import com.yigexinjie.app.data.db.GlobalMindStateEntity
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.db.OnePhotoEntity
import com.yigexinjie.app.data.db.ReflectionEntity
import com.yigexinjie.app.data.db.ScoreHistoryEntity
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.data.prefs.CardViewMode
import com.yigexinjie.app.data.prefs.TimeSpanFilter
import com.yigexinjie.app.data.sync.StrictSyncOverview
import com.yigexinjie.app.export.PosterExporter
import com.yigexinjie.app.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ReleaseRitualPayload(
    val eventTitle: String,
    val epilogue: String,
    val originalScoreText: String
)

class XinJieViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as XinJieApplication
    val repo = app.repository

    val settings: StateFlow<AppSettings> = repo.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppSettings()
    )

    val allEvents: StateFlow<List<HeartEventEntity>> = repo.eventsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val globalMindState: StateFlow<GlobalMindStateEntity?> = repo.globalStateFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val allPhotos: StateFlow<List<OnePhotoEntity>> = repo.allPhotosFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val viewedPhotos: StateFlow<List<OnePhotoEntity>> = repo.viewedPhotosFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val scoreHistory: StateFlow<List<ScoreHistoryEntity>> = repo.scoreHistoryFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val drafts: StateFlow<List<DraftEntity>> = repo.draftsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val syncOverview: StateFlow<StrictSyncOverview> = repo.syncOverviewFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        StrictSyncOverview(
            aiEnabled = true,
            isAllSynced = true,
            isSyncingNow = false,
            pendingCount = 0,
            failedCount = 0,
            totalUnsynced = 0,
            activeLabel = null,
            items = emptyList()
        )
    )

    private val _activeSpan = MutableStateFlow<TimeSpanFilter?>(null)
    val effectiveTimeSpan: StateFlow<TimeSpanFilter> = combine(_activeSpan, settings) { manual, s ->
        manual ?: s.defaultTimeSpan
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TimeSpanFilter.ALL)

    private val _activeViewMode = MutableStateFlow<CardViewMode?>(null)
    val effectiveViewMode: StateFlow<CardViewMode> = combine(_activeViewMode, settings) { manual, s ->
        manual ?: s.defaultCardViewMode
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CardViewMode.MAGAZINE)

    private val _typeFilter = MutableStateFlow("ALL") // ALL, KNOT, JOY, RELEASED
    val typeFilter: StateFlow<String> = _typeFilter.asStateFlow()

    val filteredEvents: StateFlow<List<HeartEventEntity>> = combine(
        allEvents,
        effectiveTimeSpan,
        _typeFilter
    ) { events, span, tf ->
        val bySpan = Formatters.filterEventsBySpan(events, span)
        when (tf) {
            "KNOT" -> bySpan.filter { it.type == "KNOT" && !it.isReleased }
            "JOY" -> bySpan.filter { it.type == "JOY" }
            "RELEASED" -> bySpan.filter { it.isReleased }
            else -> bySpan
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scopedMindScore: StateFlow<Double> = combine(allEvents, effectiveTimeSpan) { events, span ->
        val bySpan = Formatters.filterEventsBySpan(events, span)
        Formatters.computeMindScore(bySpan)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    private val _isFetchingPhoto = MutableStateFlow(false)
    val isFetchingPhoto: StateFlow<Boolean> = _isFetchingPhoto.asStateFlow()

    private val _releaseRitual = MutableStateFlow<ReleaseRitualPayload?>(null)
    val releaseRitual: StateFlow<ReleaseRitualPayload?> = _releaseRitual.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages = _toastMessages.asSharedFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    init {
        viewModelScope.launch {
            val s = repo.settingsFlow.first()
            if (!s.privacyLockEnabled || !s.featurePrivacyGuard) {
                _isUnlocked.value = true
            }
            repo.initializeApp()
            triggerBackgroundAutoReplenish(notifyIfAdded = false)
        }
    }

    fun onAppResumed() {
        repo.syncEngine.onAppStartOrResume()
        triggerBackgroundAutoReplenish(notifyIfAdded = false)
    }

    private fun triggerBackgroundAutoReplenish(notifyIfAdded: Boolean) {
        viewModelScope.launch {
            _isFetchingPhoto.value = true
            val addedCount = runCatching { repo.maybeAutoReplenishOnePhotos(forceWhenLow = true) }.getOrDefault(0)
            _isFetchingPhoto.value = false
            if (notifyIfAdded && addedCount > 0) {
                _toastMessages.tryEmit("已自动从历年「一个」补拉 $addedCount 张新摄影图到本地缓存")
            }
        }
    }

    fun unlockApp() {
        _isUnlocked.value = true
    }

    fun lockAppIfEnabled() {
        val s = settings.value
        if (s.privacyLockEnabled && s.featurePrivacyGuard) {
            _isUnlocked.value = false
        }
    }

    fun setActiveSpan(span: TimeSpanFilter) {
        _activeSpan.value = span
    }

    fun setActiveViewMode(mode: CardViewMode) {
        _activeViewMode.value = mode
    }

    fun setTypeFilter(filter: String) {
        _typeFilter.value = filter
    }

    fun observeEvent(id: Long): Flow<HeartEventEntity?> = repo.observeEvent(id)
    fun observeReflections(id: Long): Flow<List<ReflectionEntity>> = repo.observeReflections(id)
    fun observeEventScoreHistory(id: Long): Flow<List<ScoreHistoryEntity>> = repo.observeEventScoreHistory(id)

    fun saveEvent(
        existing: HeartEventEntity?,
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
        sourceDraftId: Long? = null,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val id = if (existing == null) {
                repo.createEvent(
                    type, title, content, eventTimeMillis, signedScore,
                    tags, imagePath, imageAssetId, imageCaption, capsuleRemindAtMillis,
                    sourceDraftId = sourceDraftId
                )
            } else {
                repo.updateEvent(
                    existing, type, title, content, eventTimeMillis, signedScore,
                    tags, imagePath, imageAssetId, imageCaption, capsuleRemindAtMillis
                )
                existing.id
            }
            _toastMessages.tryEmit(if (existing == null) "已正式发布，正在同步 DeepSeek 分析" else "已更新，正在重新分析")
            onSaved(id)
        }
    }

    suspend fun autoSaveDraft(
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
        return repo.upsertDraft(
            draftId = draftId,
            type = type,
            title = title,
            content = content,
            eventTimeMillis = eventTimeMillis,
            scoreText = scoreText,
            tags = tags,
            imagePath = imagePath,
            imageAssetId = imageAssetId,
            imageCaption = imageCaption,
            capsuleRemindAtMillis = capsuleRemindAtMillis
        )
    }

    fun saveDraftNowAndNotify(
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
        capsuleRemindAtMillis: Long?,
        showToast: Boolean = true,
        onDone: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repo.upsertDraft(
                draftId, type, title, content, eventTimeMillis, scoreText,
                tags, imagePath, imageAssetId, imageCaption, capsuleRemindAtMillis
            )
            if (showToast) {
                _toastMessages.tryEmit("已存入草稿箱（仅存本机，未上传大模型）")
            }
            onDone(id)
        }
    }

    fun deleteDraft(draftId: Long) {
        viewModelScope.launch {
            repo.deleteDraft(draftId)
            _toastMessages.tryEmit("草稿已删除")
        }
    }

    fun publishDraftDirectly(draft: DraftEntity, onPublished: (Long) -> Unit) {
        val score = Formatters.parseSignedScore(draft.scoreText, draft.type)
        if (draft.title.isBlank() || draft.content.isBlank() || score == null) {
            _toastMessages.tryEmit("请先点开草稿补全标题、正文与分值后再发布")
            return
        }
        viewModelScope.launch {
            val id = repo.createEvent(
                type = draft.type,
                title = draft.title,
                content = draft.content,
                eventTimeMillis = draft.eventTimeMillis,
                signedScore = score,
                tags = draft.tags,
                imagePath = draft.imagePath,
                imageAssetId = draft.imageAssetId,
                imageCaption = draft.imageCaption,
                capsuleRemindAtMillis = draft.capsuleRemindAtMillis,
                sourceDraftId = draft.id
            )
            _toastMessages.tryEmit("草稿已正式发布，正在同步 DeepSeek 分析")
            onPublished(id)
        }
    }

    fun addReflection(
        event: HeartEventEntity,
        content: String,
        newSignedScore: Double?,
        reflectionTimeMillis: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            repo.addReflection(event, content, newSignedScore, reflectionTimeMillis)
            _toastMessages.tryEmit("感想已添入时间线，正在同步更新分析与结语")
        }
    }

    fun markEventReleased(event: HeartEventEntity) {
        viewModelScope.launch {
            val epilogue = repo.releaseKnot(event)
            if (settings.value.featureReleaseRitual) {
                _releaseRitual.value = ReleaseRitualPayload(
                    eventTitle = event.title,
                    epilogue = epilogue,
                    originalScoreText = Formatters.formatScore(event.initialScore)
                )
            } else {
                _toastMessages.tryEmit("已标记为「已释怀」，心结值已归零")
            }
        }
    }

    fun dismissReleaseRitual() {
        _releaseRitual.value = null
    }

    fun deleteEvent(eventId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repo.deleteEvent(eventId)
            _toastMessages.tryEmit("记录已删除")
            onDeleted()
        }
    }

    fun pickRandomCachedPhoto(
        previousAssetId: String?,
        previousPath: String?,
        onPicked: (OnePhotoEntity) -> Unit
    ) {
        viewModelScope.launch {
            val result = repo.pickRandomCachedPhoto(previousAssetId, previousPath)
            val picked = result.selected
            if (picked != null) {
                onPicked(picked)
                // If cache just ran out or only <= 1 unviewed photo remains, silently replenish in background
                if (settings.value.autoReplenishOnePhotos &&
                    (result.wasExhaustedBeforePick || result.remainingUnviewedCount <= 1)
                ) {
                    if (result.wasExhaustedBeforePick) {
                        _toastMessages.tryEmit("缓存照片已阅完一轮，正在后台自动补拉历年「一个」新图…")
                    }
                    triggerBackgroundAutoReplenish(notifyIfAdded = true)
                }
            } else {
                _toastMessages.tryEmit("本地图库暂无可用图片，正在尝试联网拉取「一个」摄影图…")
                triggerBackgroundAutoReplenish(notifyIfAdded = true)
            }
        }
    }

    fun replenishWideSpanBatchManually() {
        viewModelScope.launch {
            _isFetchingPhoto.value = true
            val count = runCatching { repo.replenishWideSpanNow(6) }.getOrDefault(0)
            _isFetchingPhoto.value = false
            if (count > 0) {
                _toastMessages.tryEmit("已跨年份（2014至今）拉取并缓存 $count 张「一个」摄影图")
            } else {
                _toastMessages.tryEmit("未能拉取新图，请检查网络连接")
            }
        }
    }

    fun fetchLatestOnePhotos(cursorId: Int = 0) {
        viewModelScope.launch {
            _isFetchingPhoto.value = true
            val res = repo.fetchLatestOneBatch(cursorId)
            _isFetchingPhoto.value = false
            _toastMessages.tryEmit(res.message)
        }
    }

    fun fetchOnePhotoByDate(date: LocalDate, onFetched: ((OnePhotoEntity) -> Unit)? = null) {
        viewModelScope.launch {
            _isFetchingPhoto.value = true
            val photo = repo.fetchOnePhotoForDate(date)
            _isFetchingPhoto.value = false
            if (photo != null) {
                _toastMessages.tryEmit("已缓存 ${photo.issueDate}（${photo.issueNumber}）")
                onFetched?.invoke(photo)
            } else {
                _toastMessages.tryEmit("未拉取到该日期图文，请检查网络或换个日期试试")
            }
        }
    }

    fun fetchRandomHistoricalOnePhoto(onFetched: ((OnePhotoEntity) -> Unit)? = null) {
        viewModelScope.launch {
            _isFetchingPhoto.value = true
            val photo = repo.fetchRandomHistoricalOnePhoto()
            _isFetchingPhoto.value = false
            if (photo != null) {
                _toastMessages.tryEmit("偶遇 ${photo.issueDate} 的摄影图并已缓存")
                onFetched?.invoke(photo)
            } else {
                _toastMessages.tryEmit("拉取往期图片失败，请检查网络连接")
            }
        }
    }

    fun importUserPhoto(uri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            val path = repo.importUserPhoto(uri)
            if (path != null) {
                onImported(path)
            } else {
                _toastMessages.tryEmit("读取相册图片失败")
            }
        }
    }

    fun togglePhotoFavorite(photo: OnePhotoEntity) {
        viewModelScope.launch { repo.toggleFavoritePhoto(photo) }
    }

    fun markPhotoViewed(photo: OnePhotoEntity) {
        viewModelScope.launch { repo.markPhotoViewed(photo) }
    }

    fun exportPoster(
        event: HeartEventEntity,
        maskPrivate: Boolean,
        hideScore: Boolean,
        onReadyToShare: (Uri) -> Unit
    ) {
        viewModelScope.launch {
            val res = PosterExporter.generateAndSavePoster(app, event, maskPrivate, hideScore)
            _toastMessages.tryEmit(res.message)
            if (res.success && res.shareUri != null) {
                onReadyToShare(res.shareUri)
            }
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            _toastMessages.tryEmit("正在打包全量备份（含图片与设置）…")
            val res = repo.exportBackup(uri)
            _toastMessages.tryEmit(res.message)
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            _toastMessages.tryEmit("正在恢复全量备份…")
            val res = repo.restoreBackup(uri)
            _toastMessages.tryEmit(res.message)
            if (res.success) {
                repo.syncEngine.onAppStartOrResume()
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            val prev = settings.value
            repo.updateSettings(transform)
            val updated = repo.settingsRepo.getSettingsOnce()
            val becameReady = updated.aiEnabled && updated.apiKey.isNotBlank() &&
                (!prev.aiEnabled || prev.apiKey.isBlank())
            if (becameReady) {
                repo.syncEngine.onAppStartOrResume()
            }
        }
    }

    fun resetApiUsageStats() {
        viewModelScope.launch {
            repo.resetApiUsage()
            _toastMessages.tryEmit("已清零本地 API 用量统计")
        }
    }

    fun retryAllSync() {
        repo.retryAllSync()
        _toastMessages.tryEmit("已发起全部未同步项重试")
    }

    fun refreshGlobalMindState() {
        repo.refreshGlobalAnalysis()
        _toastMessages.tryEmit("已将全局心理状态加入深度分析队列")
    }

    fun triggerDailyFadeNow() {
        repo.runDailyFadeNow()
        _toastMessages.tryEmit("已启动今日 AI 淡忘模型评估")
    }
}
