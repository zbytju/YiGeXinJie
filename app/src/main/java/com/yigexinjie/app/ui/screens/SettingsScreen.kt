package com.yigexinjie.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yigexinjie.app.BuildConfig
import com.yigexinjie.app.data.prefs.AiToneMode
import java.text.DecimalFormat
import java.util.Locale
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.data.prefs.CardViewMode
import com.yigexinjie.app.data.prefs.FontStyleOption
import com.yigexinjie.app.data.prefs.ImageRatioOption
import com.yigexinjie.app.data.prefs.LayoutDensity
import com.yigexinjie.app.data.prefs.ThemePreset
import com.yigexinjie.app.data.prefs.TimeSpanFilter
import com.yigexinjie.app.ui.theme.LocalXinJieExtras
import com.yigexinjie.app.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onResetApiUsage: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onRestoreBackup: (Uri) -> Unit
) {
    val extras = LocalXinJieExtras.current
    var apiBaseUrl by remember(settings.apiBaseUrl) { mutableStateOf(settings.apiBaseUrl) }
    var apiKey by remember(settings.apiKey) { mutableStateOf(settings.apiKey) }
    var modelName by remember(settings.modelName) { mutableStateOf(settings.modelName) }
    var customPrompt by remember(settings.customSystemPrompt) { mutableStateOf(settings.customSystemPrompt) }
    var showApiKey by remember { mutableStateOf(false) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showUsageDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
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
            Text("自定义与设置", style = MaterialTheme.typography.headlineMedium)
            Text("把界面的呼吸感、AI 策略与每一项功能的开关权交给你", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // 1. Appearance & Interaction
        SettingsSectionCard(icon = Icons.Rounded.Palette, title = "界面风格与卡片交互") {
            Text("默认主视图", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CardViewMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.defaultCardViewMode == mode,
                        onClick = { onUpdateSettings { it.copy(defaultCardViewMode = mode) } },
                        label = { Text(mode.label) }
                    )
                }
            }

            HorizontalDivider(color = extras.subtleDivider)
            Text("主题配色", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = settings.themePreset == preset,
                        onClick = { onUpdateSettings { it.copy(themePreset = preset) } },
                        label = { Text(preset.label) }
                    )
                }
            }
            Text(
                text = settings.themePreset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = extras.subtleDivider)
            Text("默认统计时间跨度", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeSpanFilter.entries.forEach { span ->
                    FilterChip(
                        selected = settings.defaultTimeSpan == span,
                        onClick = { onUpdateSettings { it.copy(defaultTimeSpan = span) } },
                        label = { Text(span.label) }
                    )
                }
            }

            HorizontalDivider(color = extras.subtleDivider)
            Text("排版字体与卡片细节", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FontStyleOption.entries.forEach { font ->
                    FilterChip(
                        selected = settings.fontStyle == font,
                        onClick = { onUpdateSettings { it.copy(fontStyle = font) } },
                        label = { Text(font.label) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LayoutDensity.entries.forEach { density ->
                    FilterChip(
                        selected = settings.layoutDensity == density,
                        onClick = { onUpdateSettings { it.copy(layoutDensity = density) } },
                        label = { Text(density.label) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ImageRatioOption.entries.forEach { ratio ->
                    FilterChip(
                        selected = settings.imageRatio == ratio,
                        onClick = { onUpdateSettings { it.copy(imageRatio = ratio) } },
                        label = { Text(ratio.label) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(12 to "微方 12dp", 20 to "温润 20dp", 28 to "圆融 28dp").forEach { (dpVal, lbl) ->
                    FilterChip(
                        selected = settings.cardCornerDp == dpVal,
                        onClick = { onUpdateSettings { it.copy(cardCornerDp = dpVal) } },
                        label = { Text(lbl) }
                    )
                }
            }

            SwitchRow(
                title = "温和隐藏具体分值数字",
                subtitle = "开启后以诗意意象词代替具体正负数显示，减少数值焦虑",
                checked = settings.hideExactNumbers,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(hideExactNumbers = checked) } }
            )

            SwitchRow(
                title = "自动补拉「一个」历年摄影图",
                subtitle = "每日首次打开或缓存图片全部阅完后，后台自动从 2014 至今跨年份拉取一批新图",
                checked = settings.autoReplenishOnePhotos,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(autoReplenishOnePhotos = checked) } }
            )
        }

        // 2. DeepSeek AI Engine Configuration
        SettingsSectionCard(icon = Icons.Rounded.AutoAwesome, title = "DeepSeek 大模型与淡忘引擎") {
            SwitchRow(
                title = "启用大模型深度分析",
                subtitle = "关闭后完全本地静默运行，不发起任何 AI 网络请求",
                checked = settings.aiEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(aiEnabled = checked) } }
            )

            AnimatedVisibility(visible = settings.aiEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SwitchRow(
                        title = "每日 AI 情绪淡忘评估",
                        subtitle = "跨天进入时由大模型评估时间对心结与开心的影响（开心逐步归零；已释怀仍由你亲自标记）",
                        checked = settings.dailyAiFadeEnabled,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(dailyAiFadeEnabled = checked) } }
                    )

                    SwitchRow(
                        title = "允许展开 DeepSeek 深度思考过程",
                        subtitle = "在分析卡片底部显示可折叠的思维链（reasoning_content）",
                        checked = settings.showReasoningProcess,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(showReasoningProcess = checked) } }
                    )

                    HorizontalDivider(color = extras.subtleDivider)

                    OutlinedTextField(
                        value = apiBaseUrl,
                        onValueChange = { apiBaseUrl = it },
                        label = { Text("API Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key（自行填写）") },
                        placeholder = { Text("sk-...") },
                        supportingText = { Text("正式版不内置任何密钥；留空时仅本地离线记录，密钥仅存于本机。") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "切换可见性"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text("模型名称（默认 deepseek-flash）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("deepseek-flash", "deepseek-reasoner", "deepseek-chat").forEach { m ->
                            FilterChip(
                                selected = modelName == m,
                                onClick = { modelName = m },
                                label = { Text(if (m == "deepseek-flash") "$m（推荐）" else m) }
                            )
                        }
                    }

                    Text("思考强度（DeepSeek Flash 官方 reasoning_effort）", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("high" to "High（推荐）", "max" to "Max（极致）", "low" to "Low（轻度）", "none" to "None（关闭思考）").forEach { (k, lbl) ->
                            FilterChip(
                                selected = settings.reasoningEffort == k,
                                onClick = { onUpdateSettings { it.copy(reasoningEffort = k) } },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    Text("回复语气与人设", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AiToneMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.toneMode == mode,
                                onClick = { onUpdateSettings { it.copy(toneMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Text(
                        text = settings.toneMode.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AnimatedVisibility(visible = settings.toneMode == AiToneMode.CUSTOM) {
                        OutlinedTextField(
                            value = customPrompt,
                            onValueChange = { customPrompt = it },
                            label = { Text("自定义系统语气 Prompt") },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = {
                            onUpdateSettings {
                                it.copy(
                                    apiBaseUrl = apiBaseUrl.trim().ifEmpty { AppSettings.DEFAULT_BASE_URL },
                                    apiKey = apiKey.trim(),
                                    modelName = modelName.trim().ifEmpty { AppSettings.DEFAULT_MODEL },
                                    customSystemPrompt = customPrompt.trim()
                                )
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("保存大模型配置")
                    }

                    // Quiet, understated entry for API token usage & estimated cost (downplayed by design)
                    HorizontalDivider(color = extras.subtleDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showUsageDialog = true }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.DataUsage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "API 用量与预计费用",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "好奇可看",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Feature Workshop (Individual Module Toggles)
        SettingsSectionCard(icon = Icons.Rounded.Extension, title = "功能工坊（按需开启或隐藏）") {
            SwitchRow(
                title = "解结仪式与「释怀标本馆」",
                subtitle = "标记已释怀时播放丝带解结动效并瞬时弹出 AI 预生成结语",
                checked = settings.featureReleaseRitual,
                onCheckedChange = { c -> onUpdateSettings { it.copy(featureReleaseRitual = c) } }
            )
            SwitchRow(
                title = "心绪图谱",
                subtitle = "在心理状态页展示情绪走势对比曲线、35天日历热力图与高频标签",
                checked = settings.featureMoodAtlas,
                onCheckedChange = { c -> onUpdateSettings { it.copy(featureMoodAtlas = c) } }
            )
            SwitchRow(
                title = "隐私守护",
                subtitle = "提供生物识别/PIN 隐私锁与后台切屏防窥模糊",
                checked = settings.featurePrivacyGuard,
                onCheckedChange = { c -> onUpdateSettings { it.copy(featurePrivacyGuard = c) } }
            )
            SwitchRow(
                title = "写给未来的回响（时间胶囊）",
                subtitle = "为心结设定未来某天回看提醒，到期温和问候",
                checked = settings.featureTimeCapsule,
                onCheckedChange = { c -> onUpdateSettings { it.copy(featureTimeCapsule = c) } }
            )
            SwitchRow(
                title = "情绪急救角",
                subtitle = "内置 4-7-8 呼吸引导动画与阅后即焚「树洞碎纸机」",
                checked = settings.featureEmergencyCorner,
                onCheckedChange = { c -> onUpdateSettings { it.copy(featureEmergencyCorner = c) } }
            )
            SwitchRow(
                title = "杂志感卡片海报导出",
                subtitle = "将精选卡片排版为「一个」风格长图，支持自动隐藏私密正文",
                checked = settings.featurePosterExport,
                onCheckedChange = { c -> onUpdateSettings { it.copy(featurePosterExport = c) } }
            )
        }

        // 4. Privacy Guard Detailed Controls
        if (settings.featurePrivacyGuard) {
            SettingsSectionCard(icon = Icons.Rounded.Lock, title = "隐私守护设置") {
                SwitchRow(
                    title = "开启启动隐私锁",
                    subtitle = "进入应用时需要验证指纹/面容或 4 位隐私 PIN 码",
                    checked = settings.privacyLockEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(privacyLockEnabled = c) } }
                )
                SwitchRow(
                    title = "优先使用指纹 / 面容解锁",
                    subtitle = "需系统已录入生物识别",
                    checked = settings.biometricEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(biometricEnabled = c) } }
                )
                SwitchRow(
                    title = "后台多任务缩略图防窥",
                    subtitle = "仅隐藏最近任务预览图，不限制正常截屏与录屏（Android 13+）",
                    checked = settings.blurInRecents,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(blurInRecents = c) } }
                )
                OutlinedButton(
                    onClick = { showPinDialog = true },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(if (settings.pinCode.isNotEmpty()) "修改 4 位隐私 PIN 码" else "设置 4 位隐私 PIN 码")
                }
            }
        }

        // 5. Full Backup & Restore (ZIP archive)
        SettingsSectionCard(icon = Icons.Rounded.Backup, title = "全量备份与恢复") {
            Text(
                text = "完整打包导出所有心结与开心事件、后续感想、分值历史、AI 分析与释怀结语、本地缓存与自选图片、「已阅画册」记录及全部个性化设置（单个 .zip 文件）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val stamp = Formatters.todayIsoDate().replace("-", "")
                        exportLauncher.launch("yigexinjie_backup_$stamp.zip")
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Rounded.Backup, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("备份全部内容")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Rounded.Restore, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("从备份恢复")
                }
            }
        }

        Text(
            text = "一个心结 · v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 24.dp)
        )
    }

    if (showUsageDialog) {
        val numFmt = remember { DecimalFormat("#,##0") }
        val costCny = settings.estimatedCostCny
        val costStr = when {
            costCny <= 0.0 -> "¥0.00"
            costCny < 0.01 -> String.format(Locale.CHINA, "¥%.4f", costCny)
            else -> String.format(Locale.CHINA, "¥%.2f", costCny)
        }
        AlertDialog(
            onDismissRequest = { showUsageDialog = false },
            title = { Text("API 用量与预计费用") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "累计预计花费（人民币）",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = costStr,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    UsageLine("累计请求次数", "${numFmt.format(settings.apiCallCount)} 次")
                    UsageLine("累计总 Token", numFmt.format(settings.totalTokens))
                    UsageLine("输入 · 缓存命中", numFmt.format(settings.apiPromptCacheHitTokens))
                    UsageLine("输入 · 缓存未命中", numFmt.format(settings.apiPromptCacheMissTokens))
                    UsageLine("输出（含思考链）", numFmt.format(settings.apiCompletionTokens))
                    if (settings.apiReasoningTokens > 0L) {
                        UsageLine("其中深度思考 Token", numFmt.format(settings.apiReasoningTokens))
                    }
                    HorizontalDivider(color = extras.subtleDivider)
                    Text(
                        text = "按 DeepSeek Flash 官网峰闲与上下文缓存公开单价实时估算（非峰值半价），仅供好奇参考，实际扣费以官方控制台为准。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showUsageDialog = false }) { Text("关闭") }
            },
            dismissButton = {
                if (settings.apiCallCount > 0L || settings.totalTokens > 0L) {
                    TextButton(onClick = {
                        onResetApiUsage()
                        showUsageDialog = false
                    }) { Text("清零统计") }
                }
            }
        )
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("设置 4 位隐私 PIN 码") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("输入 4 位数字（留空可清除 PIN）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val hash = if (pinInput.length == 4) Formatters.sha256(pinInput) else ""
                        onUpdateSettings { it.copy(pinCode = hash) }
                        showPinDialog = false
                    },
                    enabled = pinInput.isEmpty() || pinInput.length == 4
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("取消") } }
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("确认恢复全量备份？") },
            text = { Text("恢复将使用备份包中的事件、图片、已阅记录与设置覆盖当前本地数据。建议先做一次当前备份。") },
            confirmButton = {
                Button(onClick = {
                    val target = uri
                    pendingRestoreUri = null
                    onRestoreBackup(target)
                }) { Text("确认恢复") }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreUri = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    val extras = LocalXinJieExtras.current
    Surface(
        shape = RoundedCornerShape(extras.cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, extras.subtleDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun UsageLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
