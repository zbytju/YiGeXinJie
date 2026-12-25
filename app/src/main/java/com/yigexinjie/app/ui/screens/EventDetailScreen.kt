package com.yigexinjie.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.db.ReflectionEntity
import com.yigexinjie.app.data.db.ScoreHistoryEntity
import com.yigexinjie.app.data.db.ScoreSource
import com.yigexinjie.app.data.db.SyncStatus
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.ui.theme.LocalXinJieExtras
import com.yigexinjie.app.ui.theme.XinJieMotion
import com.yigexinjie.app.util.Formatters
import java.io.File
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventDetailScreen(
    event: HeartEventEntity?,
    reflections: List<ReflectionEntity>,
    scoreHistory: List<ScoreHistoryEntity>,
    settings: AppSettings,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMarkReleased: (HeartEventEntity) -> Unit,
    onAddReflection: (HeartEventEntity, String, Double?, Long) -> Unit,
    onRetrySync: () -> Unit,
    onExportPoster: (HeartEventEntity, Boolean, Boolean) -> Unit
) {
    val extras = LocalXinJieExtras.current
    var reflectionInput by remember { mutableStateOf("") }
    var customReflectionTimeMillis by remember { mutableStateOf<Long?>(null) }
    var showRefDatePicker by remember { mutableStateOf(false) }
    var showRefTimePicker by remember { mutableStateOf(false) }
    var adjustScoreChecked by remember { mutableStateOf(false) }
    var adjustedScoreInput by remember(event?.currentScore) {
        mutableStateOf(event?.let { Formatters.formatRawEditableNumber(it.currentScore) } ?: "")
    }
    var showReasoning by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReleaseConfirm by remember { mutableStateOf(false) }
    var showPosterDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (event?.type == EventType.KNOT) "心结详情" else "开心记录") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (event != null) {
                        if (settings.featurePosterExport) {
                            IconButton(onClick = { showPosterDialog = true }) {
                                Icon(Icons.Rounded.Share, contentDescription = "生成杂志海报")
                            }
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Rounded.Edit, contentDescription = "编辑")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (event == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("记录不存在或已被删除", style = MaterialTheme.typography.bodyMedium)
            }
            return@Scaffold
        }

        val accent = when {
            event.isReleased -> extras.releasedAccent
            event.type == EventType.KNOT -> extras.knotAccent
            else -> extras.joyAccent
        }
        val container = when {
            event.isReleased -> extras.releasedContainer
            event.type == EventType.KNOT -> extras.knotContainer
            else -> extras.joyContainer
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = extras.contentPadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Photo Card
            if (!event.imagePath.isNullOrBlank() && File(event.imagePath).exists()) {
                Surface(
                    shape = RoundedCornerShape(extras.cardCorner),
                    border = BorderStroke(0.8.dp, extras.subtleDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        AsyncImage(
                            model = File(event.imagePath),
                            contentDescription = event.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.38f)
                        )
                        if (!event.imageCaption.isNullOrBlank()) {
                            Text(
                                text = event.imageCaption,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Editorial Title + Date + Score Evolution
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Formatters.formatDate(event.eventTimeMillis),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ScorePillOverlay(event = event, hideNumbers = settings.hideExactNumbers)
                }
                Spacer(Modifier.height(8.dp))
                Text(event.title, style = MaterialTheme.typography.headlineMedium)

                val tagList = Formatters.parseTags(event.tags)
                if (tagList.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tagList.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Score Trajectory Card (Initial vs Current + AI Fade Note)
            Surface(
                shape = RoundedCornerShape(extras.cardCorner),
                color = container.copy(alpha = 0.5f),
                border = BorderStroke(0.8.dp, accent.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("初始分值", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (settings.hideExactNumbers) "已温和隐藏" else Formatters.formatScore(event.initialScore),
                                style = MaterialTheme.typography.titleMedium,
                                color = accent
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("当前生效分值", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (event.isReleased) "0（已释怀）"
                                else if (settings.hideExactNumbers) Formatters.poeticEventIntensity(event)
                                else Formatters.formatScore(event.currentScore),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = accent
                            )
                        }
                    }
                    if (!event.fadeNote.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "AI 淡忘记录（${event.lastFadeDate ?: ""}）：${event.fadeNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (scoreHistory.size > 1 && !settings.hideExactNumbers) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "演变轨迹：" + scoreHistory.takeLast(5).joinToString(" → ") {
                                val src = when (it.source) {
                                    ScoreSource.INITIAL -> "初"
                                    ScoreSource.AI_FADE -> "淡"
                                    ScoreSource.RELEASE -> "释"
                                    else -> "改"
                                }
                                "$src(${Formatters.formatScore(it.score)})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Release Knot Action Banner (only for active KNOT!)
            if (event.type == EventType.KNOT && !event.isReleased) {
                Surface(
                    shape = RoundedCornerShape(extras.cardCorner),
                    color = extras.joyContainer.copy(alpha = 0.65f),
                    border = BorderStroke(0.9.dp, extras.joyAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "如果已经放下，可以亲手解开它",
                                style = MaterialTheme.typography.titleSmall,
                                color = extras.joyAccent
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (!event.aiReleaseEpilogue.isNullOrBlank())
                                    "专属释怀结语已提前写好，点击后分值归零并瞬间弹出"
                                else "标记已释怀后，心结值将自动归零",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { showReleaseConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = extras.joyAccent),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("已释怀")
                        }
                    }
                }
            }

            // Main Body Content
            Surface(
                shape = RoundedCornerShape(extras.cardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, extras.subtleDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = event.content,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(18.dp)
                )
            }

            // Released Epilogue Archive Banner (when already released!)
            if (event.isReleased && !event.aiReleaseEpilogue.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(extras.cardCorner),
                    color = extras.joyContainer.copy(alpha = 0.45f),
                    border = BorderStroke(0.8.dp, extras.joyAccent.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                    modifier = Modifier
                        .animateContentSize(animationSpec = XinJieMotion.spatialSpring())
                        .padding(16.dp)
                ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.FavoriteBorder, null, tint = extras.joyAccent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "释怀结语 · ${event.releasedAtMillis?.let { Formatters.formatDate(it) } ?: ""}",
                                style = MaterialTheme.typography.labelLarge,
                                color = extras.joyAccent
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(event.aiReleaseEpilogue, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Single-Event DeepSeek AI Analysis Card
            Surface(
                shape = RoundedCornerShape(extras.cardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, extras.subtleDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .animateContentSize(animationSpec = XinJieMotion.spatialSpring())
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("大模型单事件回响", style = MaterialTheme.typography.titleMedium)
                        }
                        val (statusText, statusColor) = when (event.aiSyncStatus) {
                            SyncStatus.SYNCED -> "已同步" to extras.syncOk
                            SyncStatus.SYNCING -> "深度思考中…" to extras.syncWorking
                            SyncStatus.FAILED -> "同步失败" to extras.syncWarn
                            SyncStatus.DISABLED -> "AI 已关闭" to MaterialTheme.colorScheme.onSurfaceVariant
                            else -> "排队待同步" to extras.syncWorking
                        }
                        Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor)
                    }

                    Spacer(Modifier.height(10.dp))

                    when {
                        !event.aiAnalysis.isNullOrBlank() -> {
                            Text(event.aiAnalysis, style = MaterialTheme.typography.bodyMedium)
                            if (event.type == EventType.KNOT && !event.isReleased && !event.aiReleaseEpilogue.isNullOrBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "✓ 已为此心结预生成专属「释怀结语」，待你释怀之日自动拆封",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.joyAccent
                                )
                            }
                        }
                        event.aiSyncStatus == SyncStatus.DISABLED -> {
                            Text(
                                text = "当前在设置中关闭了大模型分析。开启后会自动补齐分析与释怀结语。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        event.aiSyncStatus == SyncStatus.FAILED -> {
                            Text(
                                text = "本次同步未成功：${event.aiSyncError ?: "网络波动"}（下次进入软件也会自动重试）",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.syncWarn
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = onRetrySync) {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("立即重新分析")
                            }
                        }
                        else -> {
                            Text(
                                text = "正在由 DeepSeek 深度思考模式倾听并撰写分析与预备结语，你可以放心离开，稍后自动同步完成…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Collapsible DeepSeek reasoning_content
                    if (settings.showReasoningProcess && !event.aiReasoning.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = extras.subtleDivider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showReasoning = !showReasoning }
                                .padding(top = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Psychology, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "DeepSeek 深度思考过程",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                if (showReasoning) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = showReasoning) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            ) {
                                Text(
                                    text = event.aiReasoning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Follow-up Reflections Timeline
            Surface(
                shape = RoundedCornerShape(extras.cardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, extras.subtleDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .animateContentSize(animationSpec = XinJieMotion.spatialSpring())
                        .padding(16.dp)
                ) {
                    Text("后续感想时间线（${reflections.size}）", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))

                    if (reflections.isEmpty()) {
                        Text(
                            text = "随着日子推移，如果对这件事有了新的念头或松动，可以随时在这里续写感想。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            reflections.forEach { ref ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = Formatters.formatDateTime(ref.createdAtMillis),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (!ref.scoreDeltaNote.isNullOrBlank()) {
                                                Text(
                                                    text = ref.scoreDeltaNote,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accent
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(ref.content, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = extras.subtleDivider)
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = reflectionInput,
                        onValueChange = { reflectionInput = it },
                        label = { Text("添加后续感想…") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(8.dp))
                    // Custom reflection date & time selector (supports backdating reflections!)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = customReflectionTimeMillis?.let {
                                "感想时间：${Formatters.formatDateTime(it)}（自定义）"
                            } ?: "感想时间：此刻（自动记录当前时间）",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (customReflectionTimeMillis != null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AssistChip(
                                onClick = { showRefDatePicker = true },
                                label = { Text("自定义日期") },
                                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(15.dp)) }
                            )
                            AssistChip(
                                onClick = { showRefTimePicker = true },
                                label = { Text("自定义时刻") },
                                leadingIcon = { Icon(Icons.Rounded.Schedule, null, Modifier.size(15.dp)) }
                            )
                            if (customReflectionTimeMillis != null) {
                                AssistChip(
                                    onClick = { customReflectionTimeMillis = null },
                                    label = { Text("恢复此刻") }
                                )
                            }
                        }
                    }

                    if (!event.isReleased) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Checkbox(
                                checked = adjustScoreChecked,
                                onCheckedChange = { adjustScoreChecked = it }
                            )
                            Text("顺便调整当前分值", style = MaterialTheme.typography.bodySmall)
                        }
                        AnimatedVisibility(visible = adjustScoreChecked) {
                            OutlinedTextField(
                                value = adjustedScoreInput,
                                onValueChange = { raw ->
                                    if (raw.all { it.isDigit() || it == '.' || it == '-' || it == '+' }) {
                                        adjustedScoreInput = raw
                                    }
                                },
                                label = { Text("新的分值大小（不限刻度）") },
                                prefix = { Text(if (event.type == EventType.KNOT) "- " else "+ ") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (reflectionInput.isNotBlank()) {
                                val updatedScore = if (adjustScoreChecked && !event.isReleased) {
                                    Formatters.parseSignedScore(adjustedScoreInput, event.type)
                                } else null
                                val chosenTime = customReflectionTimeMillis ?: System.currentTimeMillis()
                                onAddReflection(event, reflectionInput, updatedScore, chosenTime)
                                reflectionInput = ""
                                customReflectionTimeMillis = null
                                adjustScoreChecked = false
                            }
                        },
                        enabled = reflectionInput.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("添入感想并同步分析")
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showReleaseConfirm && event != null) {
        AlertDialog(
            onDismissRequest = { showReleaseConfirm = false },
            title = { Text("确认将这个心结标记为「已释怀」？") },
            text = { Text("标记后该心结的当前分值将自动归零，并立刻为你展开提前写好的专属释怀结语。") },
            confirmButton = {
                Button(onClick = {
                    showReleaseConfirm = false
                    onMarkReleased(event)
                }) { Text("轻轻放下") }
            },
            dismissButton = {
                TextButton(onClick = { showReleaseConfirm = false }) { Text("再留一留") }
            }
        )
    }

    if (showDeleteConfirm && event != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这张卡片？") },
            text = { Text("删除后该记录及所有后续感想将不可恢复（若此前备份过 ZIP 可从备份还原）。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") } }
        )
    }

    if (showPosterDialog && event != null) {
        var maskBody by remember { mutableStateOf(true) }
        var hideScore by remember { mutableStateOf(settings.hideExactNumbers) }
        AlertDialog(
            onDismissRequest = { showPosterDialog = false },
            title = { Text("导出杂志感卡片海报") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("将以「一个」杂志排版生成高清长图，保存至手机相册并弹出分享。", style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = maskBody, onCheckedChange = { maskBody = it })
                        Text("折叠隐藏私密正文（只留标题、摄影图与结语）", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = hideScore, onCheckedChange = { hideScore = it })
                        Text("隐藏具体数值（改用诗意强度词）", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showPosterDialog = false
                    onExportPoster(event, maskBody, hideScore)
                }) { Text("生成并保存") }
            },
            dismissButton = { TextButton(onClick = { showPosterDialog = false }) { Text("取消") } }
        )
    }

    if (showRefDatePicker) {
        val baseMs = customReflectionTimeMillis ?: System.currentTimeMillis()
        val state = rememberDatePickerState(initialSelectedDateMillis = baseMs)
        DatePickerDialog(
            onDismissRequest = { showRefDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val pickedDateMs = state.selectedDateMillis
                    if (pickedDateMs != null) {
                        val zone = ZoneId.systemDefault()
                        val existingTime = Instant.ofEpochMilli(baseMs).atZone(zone).toLocalTime()
                        val newDate = Instant.ofEpochMilli(pickedDateMs).atZone(zone).toLocalDate()
                        customReflectionTimeMillis = ZonedDateTime.of(newDate, existingTime, zone)
                            .toInstant().toEpochMilli()
                    }
                    showRefDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showRefDatePicker = false }) { Text("取消") } }
        ) {
            DatePicker(state = state)
        }
    }

    if (showRefTimePicker) {
        val baseMs = customReflectionTimeMillis ?: System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val currentZdt = Instant.ofEpochMilli(baseMs).atZone(zone)
        val timeState = rememberTimePickerState(
            initialHour = currentZdt.hour,
            initialMinute = currentZdt.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showRefTimePicker = false },
            title = { Text("选择感想具体时刻") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val newZdt = ZonedDateTime.of(
                        currentZdt.toLocalDate(),
                        LocalTime.of(timeState.hour, timeState.minute),
                        zone
                    )
                    customReflectionTimeMillis = newZdt.toInstant().toEpochMilli()
                    showRefTimePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showRefTimePicker = false }) { Text("取消") } }
        )
    }
}
