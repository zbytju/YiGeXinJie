package com.yigexinjie.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.ui.theme.LocalXinJieExtras
import com.yigexinjie.app.ui.theme.XinJieMotion
import com.yigexinjie.app.util.Formatters
import kotlinx.coroutines.delay

@Composable
fun WorkshopScreen(
    allEvents: List<HeartEventEntity>,
    settings: AppSettings,
    onOpenEvent: (Long) -> Unit
) {
    val extras = LocalXinJieExtras.current
    val releasedKnots = remember(allEvents) { allEvents.filter { it.isReleased }.sortedByDescending { it.releasedAtMillis ?: 0L } }
    val capsules = remember(allEvents) {
        allEvents.filter { it.capsuleRemindAtMillis != null }.sortedBy { it.capsuleRemindAtMillis }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = extras.contentPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("情感工坊", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "所有模块均可在「设置 → 功能工坊」中自由开启或隐藏",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. 情绪急救角：4-7-8 呼吸 + 树洞碎纸机
        if (settings.featureEmergencyCorner) {
            BreathingEmergencyCard()
            WorryShredderCard()
        }

        // 2. 写给未来的回响（时间胶囊）
        if (settings.featureTimeCapsule) {
            Surface(
                shape = RoundedCornerShape(extras.cardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, extras.subtleDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.HourglassTop, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("写给未来的回响（时间胶囊 · ${capsules.size}）", style = MaterialTheme.typography.titleMedium)
                    }
                    if (capsules.isEmpty()) {
                        Text(
                            text = "在新建或编辑卡片时，可以为某件心事约定 7 天、30 天或任意日期的回看提醒。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val now = System.currentTimeMillis()
                        capsules.forEach { ev ->
                            val remindAt = ev.capsuleRemindAtMillis ?: now
                            val isDue = remindAt <= now
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDue) extras.joyContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenEvent(ev.id) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(ev.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = if (isDue) "已到期 · 问问自己还痛吗？" else Formatters.formatDate(remindAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDue) extras.joyAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (ev.isReleased) "已释怀" else "当前分值 ${Formatters.formatScore(ev.currentScore)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. 释怀标本馆
        if (settings.featureReleaseRitual) {
            Surface(
                shape = RoundedCornerShape(extras.cardCorner),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.8.dp, extras.subtleDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.LocalFlorist, null, tint = extras.joyAccent, modifier = Modifier.size(18.dp))
                        Text("释怀标本馆（${releasedKnots.size}）", style = MaterialTheme.typography.titleMedium)
                    }
                    if (releasedKnots.isEmpty()) {
                        Text(
                            text = "当你亲手把一个心结标记为「已释怀」，它会归零并带着专属结语安静陈列在这里，成为你走过风雨的纪念。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        releasedKnots.forEach { ev ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = extras.joyContainer.copy(alpha = 0.42f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenEvent(ev.id) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("「${ev.title}」", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = ev.releasedAtMillis?.let { Formatters.formatDate(it) } ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extras.joyAccent
                                        )
                                    }
                                    if (!settings.hideExactNumbers) {
                                        Text(
                                            text = "曾重达 ${Formatters.formatScore(ev.initialScore)} → 归零释怀",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!ev.aiReleaseEpilogue.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(ev.aiReleaseEpilogue, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!settings.featureEmergencyCorner && !settings.featureTimeCapsule && !settings.featureReleaseRitual) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "你已将工坊模块全部隐藏，随时可在「设置 → 功能工坊」重新开启。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BreathingEmergencyCard() {
    val extras = LocalXinJieExtras.current
    var running by remember { mutableStateOf(false) }
    var phaseIndex by remember { mutableIntStateOf(0) } // 0: Inhale 4s, 1: Hold 7s, 2: Exhale 8s
    var secondsLeft by remember { mutableIntStateOf(4) }

    LaunchedEffect(running) {
        if (!running) {
            phaseIndex = 0
            secondsLeft = 4
            return@LaunchedEffect
        }
        val durations = listOf(4, 7, 8)
        while (running) {
            for (p in 0..2) {
                if (!running) break
                phaseIndex = p
                for (sec in durations[p] downTo 1) {
                    if (!running) break
                    secondsLeft = sec
                    delay(1000L)
                }
            }
        }
    }

    val targetScale = when {
        !running -> 0.55f
        phaseIndex == 0 -> 1.0f
        phaseIndex == 1 -> 1.0f
        else -> 0.45f
    }
    val animDuration = when {
        !running -> 400
        phaseIndex == 0 -> 4000
        phaseIndex == 1 -> 500
        else -> 8000
    }
    val circleScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(animDuration, easing = XinJieMotion.OrganicBreath),
        label = "breathScale"
    )
    // Secondary trailing harmonic ring for organic liquid-like lag
    val outerHaloScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween((animDuration * 1.18f).toInt(), easing = XinJieMotion.EditorialSilk),
        label = "breathHalo"
    )
    val phaseText = when {
        !running -> "准备好了，就深吸一口气"
        phaseIndex == 0 -> "缓缓吸气（$secondsLeft 秒）"
        phaseIndex == 1 -> "轻轻屏息（$secondsLeft 秒）"
        else -> "慢慢呼出心事（$secondsLeft 秒）"
    }

    Surface(
        shape = RoundedCornerShape(extras.cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, extras.subtleDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Air, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("情绪急救 · 4-7-8 呼吸引导", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(14.dp))

            val primary = MaterialTheme.colorScheme.primary
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val maxR = size.minDimension * 0.49f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.20f), primary.copy(alpha = 0f)),
                            center = center,
                            radius = (maxR * outerHaloScale).coerceAtLeast(1f)
                        ),
                        radius = maxR * outerHaloScale,
                        center = center
                    )
                    drawCircle(color = primary.copy(alpha = 0.14f), radius = maxR * outerHaloScale * 0.86f, center = center)
                    drawCircle(color = primary.copy(alpha = 0.26f), radius = maxR * circleScale * 0.68f, center = center)
                    drawCircle(color = primary.copy(alpha = 0.48f), radius = maxR * circleScale * 0.44f, center = center)
                }
                Text(
                    text = if (running) "${secondsLeft}s" else "4·7·8",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(phaseText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { running = !running },
                shape = RoundedCornerShape(50)
            ) {
                Text(if (running) "暂停呼吸" else "开始 4-7-8 平复呼吸")
            }
        }
    }
}

@Composable
private fun WorryShredderCard() {
    val extras = LocalXinJieExtras.current
    var draft by remember { mutableStateOf("") }
    var shredding by remember { mutableStateOf(false) }
    var shreddedCount by remember { mutableIntStateOf(0) }
    val shredProgress = remember { Animatable(0f) }

    LaunchedEffect(shredding) {
        if (shredding) {
            shredProgress.snapTo(0f)
            shredProgress.animateTo(1f, tween(1150, easing = XinJieMotion.EmphasizedAccelerate))
            draft = ""
            shreddedCount++
            shredding = false
            shredProgress.snapTo(0f)
        }
    }

    Surface(
        shape = RoundedCornerShape(extras.cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, extras.subtleDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.DeleteSweep, null, tint = extras.knotAccent, modifier = Modifier.size(18.dp))
                Text("树洞碎纸机（阅后即焚）", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "写下不想留在数据库里的瞬间委屈或气话，点击撕碎后会彻底消散，不上传也不保存。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (!shredding) draft = it },
                    placeholder = { Text("把此刻堵在胸口的话倒在这里……") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha((1f - shredProgress.value * 1.4f).coerceIn(0f, 1f))
                )
                if (shredding) {
                    val p = shredProgress.value
                    val stripColor = extras.knotAccent
                    Canvas(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(horizontal = 8.dp)
                    ) {
                        val strips = 7
                        val gap = 10f
                        val stripW = (size.width - gap * (strips - 1)) / strips
                        for (i in 0 until strips) {
                            val stagger = ((p - i * 0.045f) / 0.72f).coerceIn(0f, 1f)
                            val easedDrop = stagger * stagger
                            val dropY = easedDrop * size.height * 1.35f
                            val tilt = ((i - strips / 2) * 5.5f) * easedDrop
                            val stripAlpha = (1f - easedDrop).coerceIn(0f, 1f) * 0.52f
                            val left = i * (stripW + gap)
                            rotate(degrees = tilt, pivot = Offset(left + stripW / 2f, dropY + size.height * 0.4f)) {
                                drawRoundRect(
                                    color = stripColor.copy(alpha = stripAlpha),
                                    topLeft = Offset(left, dropY),
                                    size = Size(stripW, size.height * 0.85f),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (shreddedCount > 0) "本次已撕碎消散 $shreddedCount 团烦绪" else "彻底本地即焚",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { if (draft.isNotBlank()) shredding = true },
                    enabled = draft.isNotBlank() && !shredding,
                    colors = ButtonDefaults.buttonColors(containerColor = extras.knotAccent),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (shredding) "正在化风消散…" else "撕碎并消散")
                }
            }
        }
    }
}
