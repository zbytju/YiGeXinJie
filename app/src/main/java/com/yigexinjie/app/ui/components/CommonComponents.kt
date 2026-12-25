package com.yigexinjie.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yigexinjie.app.data.db.SyncStatus
import com.yigexinjie.app.data.sync.StrictSyncOverview
import com.yigexinjie.app.ui.ReleaseRitualPayload
import com.yigexinjie.app.ui.theme.LocalXinJieExtras
import com.yigexinjie.app.ui.theme.XinJieMotion
import com.yigexinjie.app.ui.theme.springClickable
import com.yigexinjie.app.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Always-visible strict sync capsule:
 * Shows "已全部同步" ONLY when every single event, daily fade task, and global mind state is SYNCED.
 * Even 1 unsynced or failed item turns the pill into an explicit unsynced indicator.
 */
@Composable
fun StrictSyncStatusCapsule(
    overview: StrictSyncOverview,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalXinJieExtras.current
    val infinite = rememberInfiniteTransition(label = "syncPulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "alpha"
    )

    val (targetBg, targetFg, icon, text) = when {
        !overview.aiEnabled -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.CloudOff,
            "AI 已关闭"
        )
        !overview.apiKeyConfigured -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.CloudOff,
            "待配 API Key"
        )
        overview.isAllSynced -> Quad(
            extras.syncOk.copy(alpha = 0.13f),
            extras.syncOk,
            Icons.Rounded.CloudDone,
            "全部已同步"
        )
        overview.isSyncingNow -> Quad(
            extras.syncWorking.copy(alpha = 0.15f),
            extras.syncWorking,
            Icons.Rounded.CloudSync,
            "同步中 · 剩${overview.totalUnsynced}项"
        )
        else -> Quad(
            extras.syncWarn.copy(alpha = 0.15f),
            extras.syncWarn,
            Icons.Rounded.ErrorOutline,
            "未完全同步 (${overview.totalUnsynced})"
        )
    }

    val bg by animateColorAsState(targetBg, XinJieMotion.silkTween(320), label = "syncBg")
    val fg by animateColorAsState(targetFg, XinJieMotion.silkTween(320), label = "syncFg")

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .springClickable(pressedScale = 0.95f, onClick = onClick),
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(0.8.dp, fg.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier
                .animateContentSize(animationSpec = XinJieMotion.spatialSpring())
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = fg,
                modifier = Modifier
                    .size(14.dp)
                    .alpha(if (overview.isSyncingNow) pulseAlpha else 1f)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncQueueDetailSheet(
    overview: StrictSyncOverview,
    onDismiss: () -> Unit,
    onRetryAll: () -> Unit
) {
    val extras = LocalXinJieExtras.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "大模型实时同步状态",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            !overview.aiEnabled -> "当前在设置中关闭了大模型分析"
                            !overview.apiKeyConfigured -> "尚未填写 API Key，当前仅纯本地记录；前往「设置」填入你自己的 DeepSeek 或兼容 Key 即可启用"
                            overview.isAllSynced -> "所有事件分析、释怀结语与全局状态均已同步成功"
                            else -> "严格监控中：只要任意一项未完成，即记为未完全同步"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (overview.aiEnabled && overview.apiKeyConfigured && !overview.isAllSynced) {
                    OutlinedButton(onClick = onRetryAll) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("全部重试")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = extras.subtleDivider)
            Spacer(Modifier.height(12.dp))

            if (overview.items.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (overview.aiEnabled && overview.apiKeyConfigured) Icons.Rounded.CheckCircle else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (overview.aiEnabled && overview.apiKeyConfigured) extras.syncOk else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            !overview.aiEnabled -> "大模型功能处于关闭状态"
                            !overview.apiKeyConfigured -> "请前往「设置」填入你自己的 API Key 以开启 AI 分析"
                            else -> "当前无待同步项，全部同步完成"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(overview.items, key = { it.key }) { item ->
                        val statusColor = when (item.status) {
                            SyncStatus.SYNCING -> extras.syncWorking
                            SyncStatus.FAILED -> extras.syncWarn
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val statusLabel = when (item.status) {
                            SyncStatus.SYNCING -> "思考同步中"
                            SyncStatus.FAILED -> "同步失败"
                            else -> "排队待同步"
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = statusColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${item.kindLabel} · 更新于 ${Formatters.formatDateTime(item.updatedAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!item.error.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "原因：${item.error}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.syncWarn
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Instant Release Ritual dialog with custom knot-untying silk-ribbon Canvas animation
 * and immediate presentation of the pre-generated AI epilogue.
 */
@Composable
fun ReleaseRitualDialog(
    payload: ReleaseRitualPayload,
    onDismiss: () -> Unit
) {
    val extras = LocalXinJieExtras.current
    val dialogScale = remember { Animatable(0.95f) }
    val dialogAlpha = remember { Animatable(0f) }
    val untieProgress = remember { Animatable(0f) }
    val particleProgress = remember { Animatable(0f) }
    val epilogueReveal = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { dialogAlpha.animateTo(1f, tween(340, easing = XinJieMotion.EditorialSilk)) }
        launch { dialogScale.animateTo(1f, XinJieMotion.settleSpring()) }
        launch {
            delay(140L)
            untieProgress.animateTo(1f, tween(1750, easing = XinJieMotion.EditorialSilk))
        }
        launch {
            delay(520L)
            particleProgress.animateTo(1f, tween(1900, easing = XinJieMotion.EmphasizedDecelerate))
        }
        launch {
            delay(680L)
            epilogueReveal.animateTo(1f, tween(680, easing = XinJieMotion.EmphasizedDecelerate))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    scaleX = dialogScale.value
                    scaleY = dialogScale.value
                    alpha = dialogAlpha.value
                },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val p = untieProgress.value
                val dust = particleProgress.value
                // Multi-strand silk ribbon untying + rising luminous dust
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val midY = h * 0.56f
                    val tension = (1f - p) * (1f - p)
                    val loopAmp = tension * (h * 0.42f)

                    // Primary warm terracotta strand relaxing into sage green
                    val primaryStrand = Path().apply {
                        moveTo(w * 0.08f, midY)
                        cubicTo(
                            w * (0.28f + 0.06f * p), midY - loopAmp * 1.55f,
                            w * (0.42f + 0.04f * p), midY + loopAmp * 1.65f,
                            w * 0.5f, midY
                        )
                        cubicTo(
                            w * (0.58f - 0.04f * p), midY - loopAmp * 1.65f,
                            w * (0.72f - 0.06f * p), midY + loopAmp * 1.55f,
                            w * 0.92f, midY
                        )
                    }
                    // Secondary translucent harmonic ribbon
                    val secondaryStrand = Path().apply {
                        moveTo(w * 0.12f, midY + 4f * tension)
                        cubicTo(
                            w * 0.34f, midY + loopAmp * 1.25f,
                            w * 0.46f, midY - loopAmp * 1.35f,
                            w * 0.5f, midY
                        )
                        cubicTo(
                            w * 0.54f, midY + loopAmp * 1.35f,
                            w * 0.66f, midY - loopAmp * 1.25f,
                            w * 0.88f, midY - 4f * tension
                        )
                    }

                    val strandColor = androidx.compose.ui.graphics.lerp(extras.knotAccent, extras.joyAccent, p)
                    drawPath(
                        path = secondaryStrand,
                        color = strandColor.copy(alpha = 0.34f),
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = primaryStrand,
                        color = strandColor,
                        style = Stroke(width = 6.5f, cap = StrokeCap.Round)
                    )

                    // Rising glowing light particles released as the knot dissolves
                    if (dust > 0.01f) {
                        val particleAlpha = sin(dust * PI).toFloat().coerceIn(0f, 1f) * 0.75f
                        for (i in 0 until 9) {
                            val angle = -PI * 0.15 - (i / 8.0) * PI * 0.7
                            val dist = (18f + (i % 3) * 14f) + dust * (42f + (i % 4) * 12f)
                            val px = w * 0.5f + (cos(angle) * dist * 1.45).toFloat()
                            val py = midY + (sin(angle) * dist).toFloat()
                            drawCircle(
                                color = extras.joyAccent.copy(alpha = particleAlpha * (0.5f + 0.5f * (i % 2))),
                                radius = (2.5f + (i % 3) * 1.4f) * (1f - 0.35f * dust),
                                center = Offset(px, py)
                            )
                        }
                    }

                    // Breathing center halo
                    drawCircle(
                        color = extras.joyAccent.copy(alpha = 0.14f + 0.24f * p),
                        radius = 10f + 16f * p,
                        center = Offset(w * 0.5f, midY)
                    )
                    drawCircle(
                        color = strandColor,
                        radius = 5.5f,
                        center = Offset(w * 0.5f, midY)
                    )
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer {
                        alpha = (0.25f + 0.75f * p).coerceIn(0f, 1f)
                    }
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = extras.joyAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "心结已释怀 · 分值已归零",
                        style = MaterialTheme.typography.labelLarge,
                        color = extras.joyAccent
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "「${payload.eventTitle}」",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "曾重达 ${payload.originalScoreText} → 如今 0",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(18.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extras.joyContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = epilogueReveal.value
                            translationY = (1f - epilogueReveal.value) * 28f
                            scaleX = 0.97f + 0.03f * epilogueReveal.value
                            scaleY = 0.97f + 0.03f * epilogueReveal.value
                        }
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "给释怀时刻的结语",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.joyAccent
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = payload.epilogue,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = epilogueReveal.value }
                ) {
                    Text("收进释怀标本馆", modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}

@Composable
fun PrivacyLockOverlay(
    pinHash: String,
    biometricEnabled: Boolean,
    onRequestBiometric: () -> Unit,
    onUnlocked: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (biometricEnabled) {
            onRequestBiometric()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Text("一个心结 · 隐私守护", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = if (pinHash.isNotEmpty()) "请输入 4 位隐私密码或验证生物识别" else "请验证指纹 / 面容以进入",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (pinHash.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx < entered.length) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            row.forEach { key ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            errorMsg = null
                                            when (key) {
                                                "BIO" -> if (biometricEnabled) onRequestBiometric()
                                                "DEL" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                                else -> if (entered.length < 4) {
                                                    val next = entered + key
                                                    entered = next
                                                    if (next.length == 4) {
                                                        if (Formatters.sha256(next) == pinHash) {
                                                            onUnlocked()
                                                        } else {
                                                            errorMsg = "密码不正确，请重试"
                                                            entered = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when (key) {
                                            "BIO" -> if (biometricEnabled) {
                                                Icon(Icons.Rounded.Fingerprint, contentDescription = "生物识别")
                                            }
                                            "DEL" -> Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "删除")
                                            else -> Text(key, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Button(onClick = onRequestBiometric) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("生物识别解锁")
                }
                TextButton(onClick = onUnlocked) {
                    Text("暂未设置 PIN，直接进入")
                }
            }
        }
    }
}
