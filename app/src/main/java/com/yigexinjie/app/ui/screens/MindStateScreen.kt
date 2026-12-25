package com.yigexinjie.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.data.db.GlobalMindStateEntity
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.db.ScoreHistoryEntity
import com.yigexinjie.app.data.db.SyncStatus
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.data.prefs.TimeSpanFilter
import com.yigexinjie.app.data.sync.StrictSyncOverview
import com.yigexinjie.app.ui.components.StrictSyncStatusCapsule
import com.yigexinjie.app.ui.theme.AnimatedScoreText
import com.yigexinjie.app.ui.theme.LocalXinJieExtras
import com.yigexinjie.app.ui.theme.SlidingPillSelector
import com.yigexinjie.app.ui.theme.XinJieMotion
import com.yigexinjie.app.util.Formatters
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun MindStateScreen(
    allEvents: List<HeartEventEntity>,
    activeSpan: TimeSpanFilter,
    globalMindState: GlobalMindStateEntity?,
    scoreHistory: List<ScoreHistoryEntity>,
    syncOverview: StrictSyncOverview,
    settings: AppSettings,
    onSelectSpan: (TimeSpanFilter) -> Unit,
    onOpenSyncSheet: () -> Unit,
    onRefreshGlobalAnalysis: () -> Unit,
    onTriggerDailyFade: () -> Unit
) {
    val extras = LocalXinJieExtras.current
    val scopedEvents = remember(allEvents, activeSpan) {
        Formatters.filterEventsBySpan(allEvents, activeSpan)
    }
    val scopedTotal = remember(scopedEvents) { Formatters.computeMindScore(scopedEvents) }
    val activeKnots = scopedEvents.filter { it.type == EventType.KNOT && !it.isReleased }
    val releasedKnots = scopedEvents.filter { it.type == EventType.KNOT && it.isReleased }
    val joys = scopedEvents.filter { it.type == EventType.JOY }
    val knotSum = activeKnots.sumOf { it.currentScore }
    val joySum = joys.sumOf { it.currentScore }

    var showReasoning by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = extras.contentPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("当前心理状态", style = MaterialTheme.typography.headlineMedium)
                Text("心结与欢喜的实时平衡", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StrictSyncStatusCapsule(overview = syncOverview, onClick = onOpenSyncSheet)
        }

        // Main Hero Score Card
        val heroColor = when {
            scopedTotal < 0 -> extras.knotAccent
            scopedTotal > 0 -> extras.joyAccent
            else -> MaterialTheme.colorScheme.primary
        }
        Surface(
            shape = RoundedCornerShape(extras.cardCorner),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, extras.subtleDivider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                // Time Span selector with physics sliding pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SlidingPillSelector(
                        options = TimeSpanFilter.entries,
                        selectedOption = activeSpan,
                        labelOf = { it.label },
                        onSelect = onSelectSpan,
                        height = 32.dp,
                        modifier = Modifier.width(180.dp)
                    )
                    Text(
                        text = "${scopedEvents.size} 条记录",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(18.dp))
                if (settings.hideExactNumbers) {
                    Text(
                        text = Formatters.poeticMoodLabel(scopedTotal),
                        style = MaterialTheme.typography.displaySmall,
                        color = heroColor
                    )
                } else {
                    AnimatedScoreText(
                        targetScore = scopedTotal,
                        style = MaterialTheme.typography.displaySmall,
                        color = heroColor
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (settings.hideExactNumbers) "已开启温和隐藏数值模式" else Formatters.poeticMoodLabel(scopedTotal),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = extras.subtleDivider)
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatMiniBlock(
                        label = "未释怀心结 (${activeKnots.size})",
                        value = if (settings.hideExactNumbers) "默默安放" else Formatters.formatScore(knotSum),
                        color = extras.knotAccent
                    )
                    StatMiniBlock(
                        label = "开心瞬间 (${joys.size})",
                        value = if (settings.hideExactNumbers) "点点微光" else Formatters.formatScore(joySum),
                        color = extras.joyAccent
                    )
                    StatMiniBlock(
                        label = "已释怀",
                        value = "${releasedKnots.size} 结",
                        color = extras.releasedAccent
                    )
                }
            }
        }

        // DeepSeek Holistic Psychological Analysis & Suggestions
        Surface(
            shape = RoundedCornerShape(extras.cardCorner),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, extras.subtleDivider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .animateContentSize(animationSpec = XinJieMotion.spatialSpring())
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("DeepSeek 全局心境洞察", style = MaterialTheme.typography.titleMedium)
                    }
                    if (!globalMindState?.toneUsed.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "语气 · ${globalMindState?.toneUsed}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                when {
                    !settings.aiEnabled -> {
                        Text(
                            text = "当前已在设置中关闭大模型分析功能。开启后，DeepSeek 会综合你的全部心结与开心事给出贴合心境的温暖分析与建议。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    globalMindState == null || (globalMindState.analysisText.isBlank() && globalMindState.syncStatus != SyncStatus.FAILED) -> {
                        Text(
                            text = if (allEvents.isEmpty()) "写下你的第一条记录后，这里会呈现为你量身生成的心理状态洞察。"
                            else "DeepSeek 正在高思考模式下综合阅读你的全部心事，请稍候…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        if (globalMindState.syncStatus == SyncStatus.FAILED && !globalMindState.syncError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = extras.syncWarn.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = "上次刷新未成功：${globalMindState.syncError}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.syncWarn,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (globalMindState.analysisText.isNotBlank()) {
                            Text("情绪脉络", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(6.dp))
                            Text(globalMindState.analysisText, style = MaterialTheme.typography.bodyMedium)
                        }

                        if (globalMindState.suggestionText.isNotBlank()) {
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("此刻的温柔建议", style = MaterialTheme.typography.labelLarge, color = extras.joyAccent)
                                    Spacer(Modifier.height(6.dp))
                                    Text(globalMindState.suggestionText, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        if (globalMindState.updatedAtMillis > 0L) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "更新于 ${Formatters.formatDateTime(globalMindState.updatedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (settings.showReasoningProcess && !globalMindState.reasoningText.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = extras.subtleDivider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showReasoning = !showReasoning }
                                    .padding(top = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Psychology, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("展开 DeepSeek 深度思考过程", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                        text = globalMindState.reasoningText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (settings.aiEnabled) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRefreshGlobalAnalysis,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("重新分析心境", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onTriggerDailyFade,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(Icons.Rounded.WaterDrop, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("运行淡忘评估", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Mood Atlas Module (Toggleable in Feature Workshop)
        if (settings.featureMoodAtlas) {
            MoodAtlasSection(
                events = scopedEvents,
                allEvents = allEvents,
                hideNumbers = settings.hideExactNumbers
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StatMiniBlock(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun MoodAtlasSection(
    events: List<HeartEventEntity>,
    allEvents: List<HeartEventEntity>,
    hideNumbers: Boolean
) {
    val extras = LocalXinJieExtras.current
    val sorted = remember(events) { events.sortedBy { it.eventTimeMillis } }

    // 1. Initial vs AI-faded cumulative mood curve
    Surface(
        shape = RoundedCornerShape(extras.cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, extras.subtleDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("心绪图谱 · 情绪走势曲线", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "实线为经过 AI 淡忘与释怀后的实时心理曲线，虚线为初始原始分值累计走势",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))

            if (sorted.size < 2) {
                Text(
                    text = "记录满 2 条事件后，这里将自动绘出你的情绪起伏与淡忘对比曲线。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val initialCumulative = mutableListOf<Double>()
                val currentCumulative = mutableListOf<Double>()
                var sumInit = 0.0
                var sumCur = 0.0
                sorted.forEach { ev ->
                    sumInit += ev.initialScore
                    sumCur += if (ev.isReleased) 0.0 else ev.currentScore
                    initialCumulative.add(sumInit)
                    currentCumulative.add(sumCur)
                }

                val allVals = initialCumulative + currentCumulative + listOf(0.0)
                val maxV = allVals.maxOrNull() ?: 1.0
                val minV = allVals.minOrNull() ?: -1.0
                val spanV = (maxV - minV).takeIf { abs(it) > 1e-6 } ?: 2.0

                val curLineColor = MaterialTheme.colorScheme.primary
                val initLineColor = extras.knotAccent.copy(alpha = 0.55f)
                val zeroLineColor = extras.subtleDivider

                val drawProgress = remember(sorted.size, sumCur) { Animatable(0f) }
                LaunchedEffect(sorted.size, sumCur) {
                    drawProgress.snapTo(0f)
                    drawProgress.animateTo(1f, tween(920, easing = XinJieMotion.EmphasizedDecelerate))
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padY = 16f
                    val usableH = h - padY * 2
                    val reveal = drawProgress.value

                    fun yFor(v: Double): Float {
                        val norm = ((v - minV) / spanV).toFloat()
                        return padY + usableH * (1f - norm)
                    }

                    // Zero baseline
                    val zeroY = yFor(0.0)
                    drawLine(
                        color = zeroLineColor,
                        start = Offset(0f, zeroY),
                        end = Offset(w, zeroY),
                        strokeWidth = 2f
                    )

                    val stepX = w / (sorted.size - 1).coerceAtLeast(1)

                    // Initial dashed line (progressively revealed)
                    val initPath = Path()
                    initialCumulative.forEachIndexed { idx, v ->
                        val x = idx * stepX
                        val y = yFor(v)
                        if (idx == 0) initPath.moveTo(x, y) else initPath.lineTo(x, y)
                    }
                    val initMeasure = PathMeasure().apply { setPath(initPath, false) }
                    val initPartial = Path()
                    initMeasure.getSegment(0f, initMeasure.length * reveal, initPartial, true)
                    drawPath(
                        path = initPartial,
                        color = initLineColor,
                        style = Stroke(
                            width = 3.5f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                        )
                    )

                    // Current solid curve (progressively revealed with nonlinear easing)
                    val curPath = Path()
                    currentCumulative.forEachIndexed { idx, v ->
                        val x = idx * stepX
                        val y = yFor(v)
                        if (idx == 0) curPath.moveTo(x, y) else curPath.lineTo(x, y)
                    }
                    val curMeasure = PathMeasure().apply { setPath(curPath, false) }
                    val curPartial = Path()
                    curMeasure.getSegment(0f, curMeasure.length * reveal, curPartial, true)
                    drawPath(
                        path = curPartial,
                        color = curLineColor,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )

                    currentCumulative.forEachIndexed { idx, v ->
                        val fraction = idx.toFloat() / (sorted.size - 1).coerceAtLeast(1).toFloat()
                        if (fraction <= reveal + 0.02f) {
                            val dotAlpha = ((reveal - fraction + 0.08f) / 0.12f).coerceIn(0f, 1f)
                            val x = idx * stepX
                            val y = yFor(v)
                            drawCircle(color = curLineColor.copy(alpha = dotAlpha), radius = 6f, center = Offset(x, y))
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(Formatters.formatMonthDay(sorted.first().eventTimeMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!hideNumbers) {
                        Text(
                            text = "初始和 ${Formatters.formatScore(sumInit)} → 实时 ${Formatters.formatScore(sumCur)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(Formatters.formatMonthDay(sorted.last().eventTimeMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    // 2. Last 35-day Mood Calendar Heatmap
    Surface(
        shape = RoundedCornerShape(extras.cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, extras.subtleDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("近 35 天情绪日历热力图", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))

            val today = LocalDate.now()
            val byDate = remember(allEvents) {
                allEvents.groupBy { Formatters.millisToLocalDate(it.eventTimeMillis) }
            }
            val days = (34 downTo 0).map { today.minusDays(it.toLong()) }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                days.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        week.forEach { d ->
                            val dayEvents = byDate[d].orEmpty()
                            val dayScore = dayEvents.sumOf { if (it.isReleased) 0.0 else it.currentScore }
                            val cellColor = when {
                                dayEvents.isEmpty() -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                dayScore < 0 -> extras.knotAccent.copy(alpha = 0.72f)
                                dayScore > 0 -> extras.joyAccent.copy(alpha = 0.75f)
                                else -> extras.releasedAccent.copy(alpha = 0.55f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(cellColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${d.dayOfMonth}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (dayEvents.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                                    else Color.White
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendDot(extras.knotAccent, "心结偏重")
                LegendDot(extras.joyAccent, "欢喜明亮")
                LegendDot(extras.releasedAccent, "平静/已释怀")
            }
        }
    }

    // 3. Tag Distribution
    val tagCounts = remember(events) {
        events.flatMap { Formatters.parseTags(it.tags) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
    }
    if (tagCounts.isNotEmpty()) {
        Surface(
            shape = RoundedCornerShape(extras.cardCorner),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, extras.subtleDivider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("高频情绪主题标签", style = MaterialTheme.typography.titleMedium)
                val maxC = tagCounts.first().value.coerceAtLeast(1)
                tagCounts.forEach { (tag, count) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("#$tag", style = MaterialTheme.typography.bodySmall)
                            Text("${count} 次", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(count.toFloat() / maxC.toFloat())
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
