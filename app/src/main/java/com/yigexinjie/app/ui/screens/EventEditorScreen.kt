package com.yigexinjie.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.yigexinjie.app.data.db.DraftEntity
import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.db.OnePhotoEntity
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.ui.theme.LocalXinJieExtras
import com.yigexinjie.app.ui.theme.XinJieMotion
import com.yigexinjie.app.ui.theme.springClickable
import com.yigexinjie.app.util.Formatters
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventEditorScreen(
    existingEvent: HeartEventEntity?,
    initialDraft: DraftEntity? = null,
    settings: AppSettings,
    isFetchingPhoto: Boolean,
    onPickRandomCachedPhoto: (prevId: String?, prevPath: String?, onPicked: (OnePhotoEntity) -> Unit) -> Unit,
    onFetchOneByDate: (LocalDate, (OnePhotoEntity) -> Unit) -> Unit,
    onFetchRandomHistoricalOne: ((OnePhotoEntity) -> Unit) -> Unit,
    onImportUserPhoto: (Uri, (String) -> Unit) -> Unit,
    onAutoSaveDraft: suspend (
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
    ) -> Long,
    onManualSaveDraft: (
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
        showToast: Boolean
    ) -> Unit,
    onSave: (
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
        sourceDraftId: Long?
    ) -> Unit,
    onBack: () -> Unit
) {
    val extras = LocalXinJieExtras.current
    val isDraftMode = existingEvent == null

    var activeDraftId by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(initialDraft?.id)
    }
    var eventType by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(existingEvent?.type ?: initialDraft?.type ?: EventType.KNOT)
    }
    var title by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(existingEvent?.title ?: initialDraft?.title ?: "")
    }
    var content by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(existingEvent?.content ?: initialDraft?.content ?: "")
    }
    var scoreInput by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(
            existingEvent?.let { Formatters.formatRawEditableNumber(it.currentScore) }
                ?: initialDraft?.scoreText
                ?: "50"
        )
    }
    var tags by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(existingEvent?.tags ?: initialDraft?.tags ?: "")
    }
    var eventTimeMillis by remember(existingEvent?.id, initialDraft?.id) {
        mutableLongStateOf(
            existingEvent?.eventTimeMillis
                ?: initialDraft?.eventTimeMillis
                ?: System.currentTimeMillis()
        )
    }
    var imagePath by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(existingEvent?.imagePath ?: initialDraft?.imagePath)
    }
    var imageAssetId by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(existingEvent?.imageAssetId ?: initialDraft?.imageAssetId)
    }
    var imageCaption by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(existingEvent?.imageCaption ?: initialDraft?.imageCaption)
    }
    var capsuleRemindAt by remember(existingEvent?.id, initialDraft?.id) {
        mutableStateOf(existingEvent?.capsuleRemindAtMillis ?: initialDraft?.capsuleRemindAtMillis)
    }

    var autoSaveLabel by remember {
        mutableStateOf(
            if (initialDraft != null) "草稿已自动保存 · 仅存本机"
            else "自动保存草稿 · 不会上传大模型"
        )
    }
    var hasPublished by remember { mutableStateOf(false) }

    var showEventDatePicker by remember { mutableStateOf(false) }
    var showOneDatePicker by remember { mutableStateOf(false) }
    var showCapsuleDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.CHINA) }

    // Auto-pick a fresh cached ONE photo when creating a brand-new card (not resuming a draft)
    LaunchedEffect(existingEvent?.id, initialDraft?.id) {
        if (existingEvent == null && initialDraft == null && imagePath == null) {
            onPickRandomCachedPhoto(null, null) { picked ->
                imagePath = picked.localPath
                imageAssetId = picked.id
                imageCaption = picked.quote.ifBlank { picked.pictureAuthor }
            }
        }
    }

    // Real-time continuous debounced auto-save to 草稿箱 (NEVER uploads to DeepSeek!)
    LaunchedEffect(
        isDraftMode, hasPublished, eventType, title, content, scoreInput,
        tags, eventTimeMillis, imagePath, imageAssetId, imageCaption, capsuleRemindAt
    ) {
        if (!isDraftMode || hasPublished) return@LaunchedEffect
        val hasMeaningfulInput = title.isNotBlank() || content.isNotBlank() || tags.isNotBlank() || activeDraftId != null
        if (!hasMeaningfulInput) return@LaunchedEffect

        autoSaveLabel = "正在自动保存草稿…"
        delay(450L)
        if (!hasPublished) {
            val savedId = onAutoSaveDraft(
                activeDraftId, eventType, title, content, eventTimeMillis,
                scoreInput, tags, imagePath, imageAssetId, imageCaption, capsuleRemindAt
            )
            activeDraftId = savedId
            autoSaveLabel = "已自动存草稿 ${timeFmt.format(Date())} · 未上传 AI"
        }
    }

    // Immediate safety flush if user navigates away before debounce completes
    val latestFlush by rememberUpdatedState {
        if (isDraftMode && !hasPublished) {
            val hasMeaningfulInput = title.isNotBlank() || content.isNotBlank() || tags.isNotBlank() || activeDraftId != null
            if (hasMeaningfulInput) {
                onManualSaveDraft(
                    activeDraftId, eventType, title, content, eventTimeMillis,
                    scoreInput, tags, imagePath, imageAssetId, imageCaption, capsuleRemindAt,
                    false
                )
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { latestFlush() }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportUserPhoto(uri) { savedPath ->
                imagePath = savedPath
                imageAssetId = null
                imageCaption = "手机相册自选"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when {
                                existingEvent != null -> "编辑这张卡片"
                                initialDraft != null -> "续写草稿"
                                else -> "写一张新卡片"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (isDraftMode) {
                            Text(
                                text = autoSaveLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        latestFlush()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (isDraftMode) {
                        TextButton(
                            onClick = {
                                hasPublished = true // prevent duplicate dispose flush
                                onManualSaveDraft(
                                    activeDraftId, eventType, title, content, eventTimeMillis,
                                    scoreInput, tags, imagePath, imageAssetId, imageCaption, capsuleRemindAt,
                                    true
                                )
                                onBack()
                            }
                        ) {
                            Icon(Icons.Rounded.Drafts, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("存草稿")
                        }
                    }
                    TextButton(
                        onClick = {
                            val parsedScore = Formatters.parseSignedScore(scoreInput, eventType)
                            when {
                                title.isBlank() -> validationError = "请先给这件事起一个标题（若暂未想好可点「存草稿」）"
                                content.isBlank() -> validationError = "写下一点正文感受吧（若暂未写完可点「存草稿」）"
                                parsedScore == null -> validationError = "请输入有效数字作为分值（不限大小）"
                                else -> {
                                    validationError = null
                                    hasPublished = true
                                    onSave(
                                        eventType, title, content, eventTimeMillis,
                                        parsedScore, tags, imagePath, imageAssetId, imageCaption,
                                        capsuleRemindAt, activeDraftId
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isDraftMode) "发布" else "保存", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = extras.contentPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (validationError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Type Selector: KNOT vs JOY with tactile spring press & smooth color morph
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val isKnot = eventType == EventType.KNOT
                val knotBg by animateColorAsState(
                    if (isKnot) extras.knotContainer else MaterialTheme.colorScheme.surface,
                    XinJieMotion.silkTween(280),
                    label = "knotBg"
                )
                val knotBorder by animateColorAsState(
                    if (isKnot) extras.knotAccent else extras.subtleDivider,
                    XinJieMotion.silkTween(280),
                    label = "knotBorder"
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .springClickable(pressedScale = 0.965f) { eventType = EventType.KNOT },
                    shape = RoundedCornerShape(16.dp),
                    color = knotBg,
                    border = BorderStroke(if (isKnot) 1.5.dp else 0.8.dp, knotBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "一个心结（负值）",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isKnot) extras.knotAccent else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "记录困扰、遗憾或刺痛",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val isJoy = eventType == EventType.JOY
                val joyBg by animateColorAsState(
                    if (isJoy) extras.joyContainer else MaterialTheme.colorScheme.surface,
                    XinJieMotion.silkTween(280),
                    label = "joyBg"
                )
                val joyBorder by animateColorAsState(
                    if (isJoy) extras.joyAccent else extras.subtleDivider,
                    XinJieMotion.silkTween(280),
                    label = "joyBorder"
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .springClickable(pressedScale = 0.965f) { eventType = EventType.JOY },
                    shape = RoundedCornerShape(16.dp),
                    color = joyBg,
                    border = BorderStroke(if (isJoy) 1.5.dp else 0.8.dp, joyBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "开心瞬间（正值）",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isJoy) extras.joyAccent else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "记录微光、欢喜与慰藉",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Cover Photography Section
            Surface(
                shape = RoundedCornerShape(extras.cardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, extras.subtleDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("卡片摄影配图", style = MaterialTheme.typography.titleSmall)
                        if (isFetchingPhoto) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Text("正在从「一个」拉取…", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    AnimatedContent(
                        targetState = imagePath,
                        transitionSpec = { XinJieMotion.photoDevelopTransition() },
                        label = "editorPhotoDevelop"
                    ) { currentPath ->
                        if (!currentPath.isNullOrBlank() && File(currentPath).exists()) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.45f)
                                        .clip(RoundedCornerShape(14.dp))
                                ) {
                                    AsyncImage(
                                        model = File(currentPath),
                                        contentDescription = "配图预览",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (!imageCaption.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = imageCaption!!,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "当前为纯文字留白样式",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                onPickRandomCachedPhoto(imageAssetId, imagePath) { picked ->
                                    imagePath = picked.localPath
                                    imageAssetId = picked.id
                                    imageCaption = picked.quote.ifBlank { picked.pictureAuthor }
                                }
                            },
                            label = { Text("随机更换图片") },
                            leadingIcon = { Icon(Icons.Rounded.Shuffle, null, Modifier.size(16.dp)) }
                        )
                        AssistChip(
                            onClick = { showOneDatePicker = true },
                            label = { Text("按日期拉取 ONE") },
                            leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp)) }
                        )
                        AssistChip(
                            onClick = {
                                onFetchRandomHistoricalOne { picked ->
                                    imagePath = picked.localPath
                                    imageAssetId = picked.id
                                    imageCaption = picked.quote.ifBlank { picked.pictureAuthor }
                                }
                            },
                            label = { Text("偶遇往期 ONE") },
                            leadingIcon = { Icon(Icons.Rounded.Casino, null, Modifier.size(16.dp)) }
                        )
                        AssistChip(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            label = { Text("手机相册自选") },
                            leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(16.dp)) }
                        )
                        if (imagePath != null) {
                            AssistChip(
                                onClick = {
                                    imagePath = null
                                    imageAssetId = null
                                    imageCaption = null
                                },
                                label = { Text("纯文字无图") },
                                leadingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(16.dp)) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "提示：点击「随机更换图片」时，换下的图与新选用的图都会自动记入「已阅画册」并标注翻阅时间。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Free-form unlimited numeric score
            Surface(
                shape = RoundedCornerShape(extras.cardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, extras.subtleDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val isKnot = eventType == EventType.KNOT
                    Text(
                        text = if (isKnot) "心结值（不限刻度，按真实感受随意填）" else "开心值（不限刻度，按真实感受随意填）",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isKnot) extras.knotAccent else extras.joyAccent
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = scoreInput,
                        onValueChange = { raw ->
                            // Allow digits, decimal point, optional leading sign
                            if (raw.all { it.isDigit() || it == '.' || it == '-' || it == '+' }) {
                                scoreInput = raw
                            }
                        },
                        label = { Text(if (isKnot) "例如 10、500、100000（自动记为负值）" else "例如 10、500、100000（自动记为正值）") },
                        prefix = {
                            Text(
                                text = if (isKnot) "- " else "+ ",
                                fontWeight = FontWeight.Bold,
                                color = if (isKnot) extras.knotAccent else extras.joyAccent
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("10", "50", "100", "1000", "10000").forEach { preset ->
                            FilterChip(
                                selected = scoreInput == preset,
                                onClick = { scoreInput = preset },
                                label = { Text(if (isKnot) "-$preset" else "+$preset") }
                            )
                        }
                    }
                    if (existingEvent?.isReleased == true) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "该心结已标记为「已释怀」，当前分值锁定为 0。",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.releasedAccent
                        )
                    }
                }
            }

            // Title & Date
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("标题") },
                placeholder = { Text(if (eventType == EventType.KNOT) "给这段心事起个名字…" else "记下这份开心的瞬间…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, extras.subtleDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showEventDatePicker = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary)
                        Text("发生日期", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = Formatters.formatDate(eventTimeMillis),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Body content
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("正文记录") },
                placeholder = { Text("慢慢写下发生了什么、当时的念头与感受……") },
                minLines = 6,
                maxLines = 14,
                modifier = Modifier.fillMaxWidth()
            )

            // Tags
            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("情绪标签（可选，逗号或空格分隔）") },
                placeholder = { Text("例如：亲密关系 工作 自我接纳 晚风") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Time Capsule Reminder (if enabled in Workshop)
            if (settings.featureTimeCapsule) {
                Surface(
                    shape = RoundedCornerShape(extras.cardCorner),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, extras.subtleDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.HourglassTop, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("写给未来的回响（时间胶囊）", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = capsuleRemindAt?.let { "约定在 ${Formatters.formatDate(it)} 回看这件事" }
                                ?: "可约定未来某天回头看看，问问自己现在感受如何",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val now = System.currentTimeMillis()
                            FilterChip(
                                selected = capsuleRemindAt == null,
                                onClick = { capsuleRemindAt = null },
                                label = { Text("不约定") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { capsuleRemindAt = now + TimeUnit.DAYS.toMillis(7) },
                                label = { Text("7天后") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { capsuleRemindAt = now + TimeUnit.DAYS.toMillis(30) },
                                label = { Text("30天后") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { capsuleRemindAt = now + TimeUnit.DAYS.toMillis(180) },
                                label = { Text("半年后") }
                            )
                            AssistChip(
                                onClick = { showCapsuleDatePicker = true },
                                label = { Text("自选日期") }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    if (showEventDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = eventTimeMillis)
        DatePickerDialog(
            onDismissRequest = { showEventDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { eventTimeMillis = it }
                    showEventDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showEventDatePicker = false }) { Text("取消") } }
        ) {
            DatePicker(state = state)
        }
    }

    if (showOneDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showOneDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val ms = state.selectedDateMillis
                    showOneDatePicker = false
                    if (ms != null) {
                        val date = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
                        onFetchOneByDate(date) { picked ->
                            imagePath = picked.localPath
                            imageAssetId = picked.id
                            imageCaption = picked.quote.ifBlank { picked.pictureAuthor }
                        }
                    }
                }) { Text("拉取并缓存") }
            },
            dismissButton = { TextButton(onClick = { showOneDatePicker = false }) { Text("取消") } }
        ) {
            DatePicker(state = state)
        }
    }

    if (showCapsuleDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = capsuleRemindAt ?: (System.currentTimeMillis() + TimeUnit.DAYS.toMillis(30))
        )
        DatePickerDialog(
            onDismissRequest = { showCapsuleDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { capsuleRemindAt = it }
                    showCapsuleDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showCapsuleDatePicker = false }) { Text("取消") } }
        ) {
            DatePicker(state = state)
        }
    }
}
