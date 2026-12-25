package com.yigexinjie.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.yigexinjie.app.ui.XinJieViewModel
import com.yigexinjie.app.ui.components.PrivacyLockOverlay
import com.yigexinjie.app.ui.components.ReleaseRitualDialog
import com.yigexinjie.app.ui.components.SyncQueueDetailSheet
import com.yigexinjie.app.ui.screens.DraftBoxScreen
import com.yigexinjie.app.ui.screens.EventDetailScreen
import com.yigexinjie.app.ui.screens.EventEditorScreen
import com.yigexinjie.app.ui.screens.HomeScreen
import com.yigexinjie.app.ui.screens.MindStateScreen
import com.yigexinjie.app.ui.screens.SettingsScreen
import com.yigexinjie.app.ui.screens.ViewedGalleryScreen
import com.yigexinjie.app.ui.screens.WorkshopScreen
import com.yigexinjie.app.ui.theme.XinJieMotion
import com.yigexinjie.app.ui.theme.XinJieTheme

private sealed interface SubRoute {
    data object None : SubRoute
    data object DraftBox : SubRoute
    data class Detail(val eventId: Long) : SubRoute
    data class Editor(
        val eventId: Long? = null,
        val draftId: Long? = null,
        val returnToDraftBox: Boolean = false
    ) : SubRoute
}

class MainActivity : FragmentActivity() {
    private val viewModel: XinJieViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsState()
            val scopedMindScore by viewModel.scopedMindScore.collectAsState()

            // Never block user screenshots (no FLAG_SECURE).
            // On Android 13+, optionally hide only the Recents task switcher thumbnail.
            LaunchedEffect(settings.blurInRecents, settings.featurePrivacyGuard) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    setRecentsScreenshotEnabled(!(settings.blurInRecents && settings.featurePrivacyGuard))
                }
            }

            XinJieTheme(settings = settings, currentMindScore = scopedMindScore) {
                YiGeXinJieRoot(
                    viewModel = viewModel,
                    onRequestBiometric = { triggerBiometricUnlock() },
                    onSharePosterUri = { uri -> shareImageUri(uri) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Automatically resume unsynced AI jobs, daily fade, and daily/exhausted ONE photo replenish
        viewModel.onAppResumed()
    }

    private fun triggerBiometricUnlock() {
        val manager = BiometricManager.from(this)
        val canAuth = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.unlockApp()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("验证身份以进入「一个心结」")
            .setSubtitle("守护你的私密心事")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    private fun shareImageUri(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "分享杂志感卡片海报"))
    }
}

@Composable
private fun YiGeXinJieRoot(
    viewModel: XinJieViewModel,
    onRequestBiometric: () -> Unit,
    onSharePosterUri: (Uri) -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val allEvents by viewModel.allEvents.collectAsState()
    val filteredEvents by viewModel.filteredEvents.collectAsState()
    val scopedMindScore by viewModel.scopedMindScore.collectAsState()
    val activeSpan by viewModel.effectiveTimeSpan.collectAsState()
    val activeViewMode by viewModel.effectiveViewMode.collectAsState()
    val typeFilter by viewModel.typeFilter.collectAsState()
    val globalMindState by viewModel.globalMindState.collectAsState()
    val syncOverview by viewModel.syncOverview.collectAsState()
    val allPhotos by viewModel.allPhotos.collectAsState()
    val viewedPhotos by viewModel.viewedPhotos.collectAsState()
    val scoreHistory by viewModel.scoreHistory.collectAsState()
    val drafts by viewModel.drafts.collectAsState()
    val isFetchingPhoto by viewModel.isFetchingPhoto.collectAsState()
    val releaseRitual by viewModel.releaseRitual.collectAsState()
    val isUnlocked by viewModel.isUnlocked.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var subRoute by remember { mutableStateOf<SubRoute>(SubRoute.None) }
    var showSyncSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (settings.privacyLockEnabled && settings.featurePrivacyGuard && !isUnlocked) {
        PrivacyLockOverlay(
            pinHash = settings.pinCode,
            biometricEnabled = settings.biometricEnabled,
            onRequestBiometric = onRequestBiometric,
            onUnlocked = { viewModel.unlockApp() }
        )
        return
    }

    val showWorkshopTab = settings.featureReleaseRitual || settings.featureTimeCapsule || settings.featureEmergencyCorner
    val navItems = remember(showWorkshopTab) {
        buildList {
            add(Triple(0, "心结", Icons.Rounded.Style))
            add(Triple(1, "心境", Icons.Rounded.AutoAwesome))
            add(Triple(2, "画册", Icons.Rounded.PhotoLibrary))
            if (showWorkshopTab) add(Triple(3, "工坊", Icons.Rounded.SelfImprovement))
            add(Triple(4, "设置", Icons.Rounded.Settings))
        }
    }

    BackHandler(enabled = subRoute != SubRoute.None) {
        subRoute = when (val cur = subRoute) {
            is SubRoute.Editor -> when {
                cur.eventId != null -> SubRoute.Detail(cur.eventId)
                cur.returnToDraftBox -> SubRoute.DraftBox
                else -> SubRoute.None
            }
            is SubRoute.Detail -> SubRoute.None
            SubRoute.DraftBox -> SubRoute.None
            SubRoute.None -> SubRoute.None
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AnimatedVisibility(
                visible = subRoute == SubRoute.None,
                enter = slideInVertically(XinJieMotion.enterTween(340)) { it },
                exit = slideOutVertically(XinJieMotion.exitTween(180)) { it }
            ) {
                NavigationBar {
                    navItems.forEach { (tabId, label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == tabId,
                            onClick = { selectedTab = tabId },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = subRoute,
                transitionSpec = {
                    val isForward = initialState == SubRoute.None ||
                        (initialState is SubRoute.Detail && targetState is SubRoute.Editor) ||
                        (initialState is SubRoute.DraftBox && targetState is SubRoute.Editor) ||
                        (initialState is SubRoute.DraftBox && targetState is SubRoute.Detail)
                    if (isForward) XinJieMotion.screenForwardTransition()
                    else XinJieMotion.screenBackwardTransition()
                },
                label = "subRouteMotion"
            ) { route ->
                when (route) {
                    SubRoute.None -> {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = { XinJieMotion.tabTransition(forward = targetState >= initialState) },
                            label = "tabMotion"
                        ) { tab ->
                            when (tab) {
                                0 -> HomeScreen(
                                    events = filteredEvents,
                                    allEventsCount = allEvents.size,
                                    draftCount = drafts.size,
                                    scopedMindScore = scopedMindScore,
                                    activeSpan = activeSpan,
                                    activeViewMode = activeViewMode,
                                    typeFilter = typeFilter,
                                    globalMindState = globalMindState,
                                    syncOverview = syncOverview,
                                    settings = settings,
                                    onSelectSpan = viewModel::setActiveSpan,
                                    onSelectViewMode = viewModel::setActiveViewMode,
                                    onSelectTypeFilter = viewModel::setTypeFilter,
                                    onOpenSyncSheet = { showSyncSheet = true },
                                    onOpenDraftBox = { subRoute = SubRoute.DraftBox },
                                    onOpenMindState = { selectedTab = 1 },
                                    onOpenEventDetail = { id -> subRoute = SubRoute.Detail(id) },
                                    onCreateEvent = { subRoute = SubRoute.Editor() }
                                )
                                1 -> MindStateScreen(
                                    allEvents = allEvents,
                                    activeSpan = activeSpan,
                                    globalMindState = globalMindState,
                                    scoreHistory = scoreHistory,
                                    syncOverview = syncOverview,
                                    settings = settings,
                                    onSelectSpan = viewModel::setActiveSpan,
                                    onOpenSyncSheet = { showSyncSheet = true },
                                    onRefreshGlobalAnalysis = viewModel::refreshGlobalMindState,
                                    onTriggerDailyFade = viewModel::triggerDailyFadeNow
                                )
                                2 -> ViewedGalleryScreen(
                                    viewedPhotos = viewedPhotos,
                                    allCachedPhotos = allPhotos,
                                    isFetching = isFetchingPhoto,
                                    autoReplenishEnabled = settings.autoReplenishOnePhotos,
                                    onFetchLatestBatch = { viewModel.fetchLatestOnePhotos(0) },
                                    onFetchByDate = { date -> viewModel.fetchOnePhotoByDate(date) },
                                    onFetchWideSpanBatch = { viewModel.replenishWideSpanBatchManually() },
                                    onToggleFavorite = viewModel::togglePhotoFavorite,
                                    onMarkViewed = viewModel::markPhotoViewed
                                )
                                3 -> WorkshopScreen(
                                    allEvents = allEvents,
                                    settings = settings,
                                    onOpenEvent = { id -> subRoute = SubRoute.Detail(id) }
                                )
                                4 -> SettingsScreen(
                                    settings = settings,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onResetApiUsage = viewModel::resetApiUsageStats,
                                    onExportBackup = viewModel::exportBackup,
                                    onRestoreBackup = viewModel::restoreBackup
                                )
                            }
                        }
                    }

                    SubRoute.DraftBox -> {
                        DraftBoxScreen(
                            drafts = drafts,
                            onBack = { subRoute = SubRoute.None },
                            onCreateNewDraft = { subRoute = SubRoute.Editor(returnToDraftBox = true) },
                            onOpenDraft = { id -> subRoute = SubRoute.Editor(draftId = id, returnToDraftBox = true) },
                            onPublishDraft = { draft ->
                                viewModel.publishDraftDirectly(draft) { newEventId ->
                                    subRoute = SubRoute.Detail(newEventId)
                                }
                            },
                            onDeleteDraft = viewModel::deleteDraft
                        )
                    }

                    is SubRoute.Detail -> {
                        val event by viewModel.observeEvent(route.eventId).collectAsState(initial = null)
                        val reflections by viewModel.observeReflections(route.eventId).collectAsState(initial = emptyList())
                        val eventScoreHistory by viewModel.observeEventScoreHistory(route.eventId).collectAsState(initial = emptyList())
                        EventDetailScreen(
                            event = event,
                            reflections = reflections,
                            scoreHistory = eventScoreHistory,
                            settings = settings,
                            onBack = { subRoute = SubRoute.None },
                            onEdit = { subRoute = SubRoute.Editor(eventId = route.eventId) },
                            onDelete = {
                                viewModel.deleteEvent(route.eventId) { subRoute = SubRoute.None }
                            },
                            onMarkReleased = viewModel::markEventReleased,
                            onAddReflection = viewModel::addReflection,
                            onRetrySync = viewModel::retryAllSync,
                            onExportPoster = { ev, mask, hideScore ->
                                viewModel.exportPoster(ev, mask, hideScore, onSharePosterUri)
                            }
                        )
                    }

                    is SubRoute.Editor -> {
                        val existing = route.eventId?.let { id -> allEvents.firstOrNull { it.id == id } }
                        val initialDraft = route.draftId?.let { id -> drafts.firstOrNull { it.id == id } }
                        EventEditorScreen(
                            existingEvent = existing,
                            initialDraft = initialDraft,
                            settings = settings,
                            isFetchingPhoto = isFetchingPhoto,
                            onPickRandomCachedPhoto = viewModel::pickRandomCachedPhoto,
                            onFetchOneByDate = { date, cb -> viewModel.fetchOnePhotoByDate(date, cb) },
                            onFetchRandomHistoricalOne = { cb -> viewModel.fetchRandomHistoricalOnePhoto(cb) },
                            onImportUserPhoto = viewModel::importUserPhoto,
                            onAutoSaveDraft = { dId, type, title, content, time, scoreTxt, tags, path, assetId, caption, capsule ->
                                viewModel.autoSaveDraft(
                                    dId, type, title, content, time, scoreTxt,
                                    tags, path, assetId, caption, capsule
                                )
                            },
                            onManualSaveDraft = { dId, type, title, content, time, scoreTxt, tags, path, assetId, caption, capsule, showToast ->
                                viewModel.saveDraftNowAndNotify(
                                    dId, type, title, content, time, scoreTxt,
                                    tags, path, assetId, caption, capsule, showToast
                                )
                            },
                            onSave = { type, title, content, time, score, tags, path, assetId, caption, capsule, sourceDraftId ->
                                viewModel.saveEvent(
                                    existing, type, title, content, time, score,
                                    tags, path, assetId, caption, capsule,
                                    sourceDraftId = sourceDraftId
                                ) { savedId ->
                                    subRoute = SubRoute.Detail(savedId)
                                }
                            },
                            onBack = {
                                subRoute = when {
                                    route.eventId != null -> SubRoute.Detail(route.eventId)
                                    route.returnToDraftBox -> SubRoute.DraftBox
                                    else -> SubRoute.None
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showSyncSheet) {
        SyncQueueDetailSheet(
            overview = syncOverview,
            onDismiss = { showSyncSheet = false },
            onRetryAll = { viewModel.retryAllSync() }
        )
    }

    releaseRitual?.let { payload ->
        ReleaseRitualDialog(
            payload = payload,
            onDismiss = { viewModel.dismissReleaseRitual() }
        )
    }
}
