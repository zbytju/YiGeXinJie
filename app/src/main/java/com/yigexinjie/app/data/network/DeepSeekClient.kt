package com.yigexinjie.app.data.network

import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.db.ReflectionEntity
import com.yigexinjie.app.data.prefs.AiToneMode
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToLong

data class ApiTokenUsage(
    val cacheHitTokens: Long = 0L,
    val cacheMissTokens: Long = 0L,
    val completionTokens: Long = 0L,
    val reasoningTokens: Long = 0L,
    val estimatedCostMicroCny: Long = 0L
)

data class SingleEventAiResult(
    val analysis: String,
    val releaseEpilogue: String,
    val reasoning: String?,
    val usage: ApiTokenUsage = ApiTokenUsage()
)

data class FadeUpdateItem(
    val eventId: Long,
    val newScore: Double,
    val note: String
)

data class DailyFadeAiResult(
    val updates: List<FadeUpdateItem>,
    val reasoning: String?,
    val usage: ApiTokenUsage = ApiTokenUsage()
)

data class GlobalMindAiResult(
    val toneUsed: String,
    val analysis: String,
    val suggestion: String,
    val reasoning: String?,
    val usage: ApiTokenUsage = ApiTokenUsage()
)

class DeepSeekClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .callTimeout(210, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun analyzeSingleEvent(
        event: HeartEventEntity,
        reflections: List<ReflectionEntity>,
        settings: AppSettings
    ): SingleEventAiResult = withContext(Dispatchers.IO) {
        val toneInstruction = buildToneInstruction(settings, event.currentScore)
        val kindName = if (event.type == EventType.KNOT) "心结（负面困扰）" else "开心事（积极美好）"

        val systemPrompt = """
            你是心理陪伴应用「一个心结」的内心倾听者与温和洞察者。
            $toneInstruction
            你的任务是对用户记录的这一件具体事件（及其所有后续感想）进行深入、真诚、不敷衍的单独分析，同时提前为这件事情写好一段专属的「释怀结语」（当用户在未来某一天将这个心结标记为“已释怀”时，软件会立刻弹出这段结语作为解结纪念；如果是开心事，则写一段温柔的珍藏寄语）。
            请严格返回合法的 JSON 对象（不要包含多余解释），格式如下：
            {
              "analysis": "对该事件的共情分析、情绪脉络解读与温和陪伴（150-350字，自然分段，不空洞说教）",
              "release_epilogue": "一段极具温度与诗意的专属释怀结语（60-140字，面向未来释怀那一刻的自己，紧扣这件事的细节）"
            }
        """.trimIndent()

        val reflectionsText = if (reflections.isEmpty()) {
            "暂无后续感想"
        } else {
            reflections.joinToString("\n") { r ->
                "- [${Formatters.formatDateTime(r.createdAtMillis)}] ${r.content}" +
                    (r.scoreDeltaNote?.let { "（$it）" } ?: "")
            }
        }

        val userPrompt = """
            事件类型：$kindName
            标题：${event.title}
            发生时间：${Formatters.formatDateTime(event.eventTimeMillis)}
            初始分值：${Formatters.formatScore(event.initialScore)}
            当前分值：${Formatters.formatScore(event.currentScore)}
            是否已释怀：${if (event.isReleased) "是" else "否"}
            标签：${event.tags.ifBlank { "无" }}
            正文内容：
            ${event.content}

            后续感想时间线：
            $reflectionsText
        """.trimIndent()

        val raw = callChatCompletion(settings, systemPrompt, userPrompt)
        val parsed = extractJsonObject(raw.content)
        val analysis = parsed?.optString("analysis")?.takeIf { it.isNotBlank() }
            ?: raw.content.trim().ifBlank { "已经安静收下了你的这份心事，无论当下是沉重还是轻盈，你都值得被温柔以待。" }
        val epilogue = parsed?.optString("release_epilogue")?.takeIf { it.isNotBlank() }
            ?: defaultEpilogue(event)

        SingleEventAiResult(
            analysis = analysis,
            releaseEpilogue = epilogue,
            reasoning = raw.reasoning,
            usage = raw.usage
        )
    }

    suspend fun evaluateDailyFade(
        activeEvents: List<HeartEventEntity>,
        reflectionsMap: Map<Long, List<ReflectionEntity>>,
        today: LocalDate,
        settings: AppSettings
    ): DailyFadeAiResult = withContext(Dispatchers.IO) {
        if (activeEvents.isEmpty()) {
            return@withContext DailyFadeAiResult(emptyList(), null)
        }

        val systemPrompt = """
            你是「一个心结」的情绪淡忘模型评估器。
            请根据心理学中的情绪自然衰减规律（艾宾浩斯情绪淡忘与时间疗愈效应），结合每件事的严重程度、发生距今天数、最新感想与当前分值，估算今天（$today）每件活跃事件对用户当下的影响分值：
            规则（务必严格遵守）：
            1. 开心事（JOY，当前分值 > 0）：快乐的峰值会随时间自然平缓消退，最终慢慢归零（0）。新分值必须 >= 0 且 <= 当前分值。如果已经很小或过去很久，可以衰减到 0。
            2. 心结（KNOT，当前分值 < 0）：时间与反思会慢慢软化刺痛，但「彻底释怀（归零）」只能由用户亲自标记！因此心结的新分值必须保持负数（< 0），幅度一般略小于或等于当前绝对值（除非最新感想显示痛苦明显加深）。绝对不要把心结归零。
            3. 用户自定义的分值量级不限（可能是 -10 也可能是 -100000），请按与原数值匹配的比例平滑调整，保持合理精度。
            4. 严格返回 JSON 对象：
            {
              "updates": [
                {"eventId": 1, "newScore": -85, "note": "一句话说明今天为何如此淡化或保持"}
              ]
            }
        """.trimIndent()

        val itemsText = activeEvents.joinToString("\n\n") { ev ->
            val evDate = Formatters.millisToLocalDate(ev.eventTimeMillis)
            val daysAgo = ChronoUnit.DAYS.between(evDate, today).coerceAtLeast(0)
            val refs = reflectionsMap[ev.id].orEmpty().takeLast(3)
            val refStr = if (refs.isEmpty()) "无" else refs.joinToString("；") { it.content.take(80) }
            """
            - eventId: ${ev.id}
              类型: ${ev.type}
              标题: ${ev.title}
              发生距今: ${daysAgo}天（上次淡化日期：${ev.lastFadeDate ?: "从未"}）
              初始分值: ${Formatters.formatRawEditableNumber(ev.initialScore)} (${if (ev.type == EventType.KNOT) "负" else "正"})
              当前分值: ${ev.currentScore}
              内容摘要: ${ev.content.take(180)}
              近期感想: $refStr
            """.trimIndent()
        }

        val raw = callChatCompletion(settings, systemPrompt, "请评估以下活跃事件在今日（$today）的影响分值：\n\n$itemsText")
        val parsed = extractJsonObject(raw.content)
        val arr = parsed?.optJSONArray("updates") ?: JSONArray()
        val eventMap = activeEvents.associateBy { it.id }
        val updates = mutableListOf<FadeUpdateItem>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val eventId = obj.optLong("eventId", -1L)
            val ev = eventMap[eventId] ?: continue
            val proposed = obj.optDouble("newScore", Double.NaN)
            if (!proposed.isFinite()) continue
            val safeScore = sanitizeFadedScore(ev, proposed)
            val note = obj.optString("note", "随时间流逝自然平缓").ifBlank { "随时间流逝自然平缓" }
            updates.add(FadeUpdateItem(eventId = eventId, newScore = safeScore, note = note))
        }

        DailyFadeAiResult(updates = updates, reasoning = raw.reasoning, usage = raw.usage)
    }

    suspend fun analyzeGlobalMindState(
        allEvents: List<HeartEventEntity>,
        reflectionsMap: Map<Long, List<ReflectionEntity>>,
        scopeLabel: String,
        scopedTotalScore: Double,
        allTotalScore: Double,
        settings: AppSettings
    ): GlobalMindAiResult = withContext(Dispatchers.IO) {
        val autoTone = resolveMoodToneLabel(scopedTotalScore, allEvents)
        val toneLabel = if (settings.toneMode == AiToneMode.AUTO) autoTone else settings.toneMode.label
        val toneInstruction = buildToneInstruction(settings, scopedTotalScore)

        val systemPrompt = """
            你是心理陪伴应用「一个心结」的全局心理状态分析顾问。
            $toneInstruction
            用户已将自己记录的全部心结与开心事件交付给你。请综合全局事件、分值变化、已释怀历程与后续感想，站在「当前心理状态」的高度给出真正触动人心、贴合当下情绪温度的整体分析与温和建议。
            请严格返回合法 JSON 对象：
            {
              "tone_used": "$toneLabel",
              "analysis": "整体心理状态剖析：看见用户的核心牵挂、情绪底色、快乐来源与成长变化（200-400字，分段清晰）",
              "suggestion": "贴合当下心境的 2-4 条温和、可落地的小建议（150-300字，不要说教，不要泛泛而谈）"
            }
        """.trimIndent()

        val activeKnots = allEvents.count { it.type == EventType.KNOT && !it.isReleased }
        val releasedKnots = allEvents.count { it.type == EventType.KNOT && it.isReleased }
        val joys = allEvents.count { it.type == EventType.JOY }

        val eventsBlock = if (allEvents.isEmpty()) {
            "用户目前尚未记录任何事件。"
        } else {
            allEvents.joinToString("\n\n") { ev ->
                val refs = reflectionsMap[ev.id].orEmpty()
                val refText = if (refs.isEmpty()) "" else "\n  后续感想：" + refs.joinToString(" | ") {
                    "[${Formatters.formatDate(it.createdAtMillis)}] ${it.content}"
                }
                val statusTag = when {
                    ev.isReleased -> "已释怀(当前0)"
                    ev.type == EventType.KNOT -> "未释怀心结"
                    else -> "开心事"
                }
                """
                【$statusTag】${ev.title} (${Formatters.formatDate(ev.eventTimeMillis)})
                  初始分值: ${Formatters.formatScore(ev.initialScore)} -> 当前分值: ${Formatters.formatScore(ev.currentScore)}
                  标签: ${ev.tags.ifBlank { "无" }}
                  正文: ${ev.content}$refText
                """.trimIndent()
            }
        }

        val userPrompt = """
            当前选定统计跨度：$scopeLabel（该跨度当前总分：${Formatters.formatScore(scopedTotalScore)}）
            全历史当前总分：${Formatters.formatScore(allTotalScore)}
            事件概览：未释怀心结 $activeKnots 件、已释怀心结 $releasedKnots 件、开心事 $joys 件。
            请结合以下全部记录进行全局分析：

            $eventsBlock
        """.trimIndent()

        val raw = callChatCompletion(settings, systemPrompt, userPrompt)
        val parsed = extractJsonObject(raw.content)
        val analysis = parsed?.optString("analysis")?.takeIf { it.isNotBlank() }
            ?: raw.content.trim().ifBlank { "你的每一次记录，都是向内安顿自己的开始。" }
        val suggestion = parsed?.optString("suggestion")?.takeIf { it.isNotBlank() }
            ?: "1. 允许情绪自然流动，不必急着把所有心结立刻解开。\n2. 回头翻翻那些让你笑过的瞬间，它们也是生活给你的温柔底色。"
        val finalTone = parsed?.optString("tone_used")?.takeIf { it.isNotBlank() } ?: toneLabel

        GlobalMindAiResult(
            toneUsed = finalTone,
            analysis = analysis,
            suggestion = suggestion,
            reasoning = raw.reasoning,
            usage = raw.usage
        )
    }

    private data class RawCompletion(
        val content: String,
        val reasoning: String?,
        val usage: ApiTokenUsage
    )

    private fun callChatCompletion(
        settings: AppSettings,
        systemPrompt: String,
        userPrompt: String
    ): RawCompletion {
        val apiKey = settings.apiKey.trim()
        require(apiKey.isNotEmpty()) { "未配置 API Key，请在设置中填写" }

        val endpoint = buildEndpoint(settings.apiBaseUrl)
        val model = settings.modelName.trim().ifEmpty { AppSettings.DEFAULT_MODEL }
        val effort = settings.reasoningEffort.trim()

        // Try with reasoning_effort first if configured; gracefully retry without it on HTTP 400
        val firstAttempt = executeCompletionHttp(
            endpoint = endpoint,
            apiKey = apiKey,
            model = model,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            includeReasoningEffort = effort.isNotEmpty(),
            reasoningEffort = effort
        )

        if (firstAttempt.isSuccess) {
            return firstAttempt.getOrThrow()
        }

        val firstError = firstAttempt.exceptionOrNull()
        if (effort.isNotEmpty() && firstError is Http400Exception) {
            return executeCompletionHttp(
                endpoint = endpoint,
                apiKey = apiKey,
                model = model,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                includeReasoningEffort = false,
                reasoningEffort = ""
            ).getOrThrow()
        }

        throw firstError ?: IllegalStateException("大模型请求失败")
    }

    private class Http400Exception(message: String) : Exception(message)

    internal fun buildRequestPayload(
        model: String,
        systemPrompt: String,
        userPrompt: String,
        includeThinkingParams: Boolean,
        reasoningEffort: String
    ): JSONObject {
        return JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userPrompt)
                })
            })
            if (includeThinkingParams) {
                val effort = reasoningEffort.trim().lowercase()
                if (effort == "none") {
                    put("reasoning_effort", "none")
                    put("thinking", JSONObject().apply { put("type", "disabled") })
                } else {
                    val effectiveEffort = effort.ifEmpty { "high" }
                    put("reasoning_effort", effectiveEffort)
                    put("thinking", JSONObject().apply { put("type", "enabled") })
                }
            }
        }
    }

    private fun executeCompletionHttp(
        endpoint: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        includeReasoningEffort: Boolean,
        reasoningEffort: String
    ): Result<RawCompletion> {
        return runCatching {
            val payload = buildRequestPayload(
                model = model,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                includeThinkingParams = includeReasoningEffort,
                reasoningEffort = reasoningEffort
            )

            val req = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (resp.code == 400) {
                    throw Http400Exception("HTTP 400: ${extractApiError(respBody)}")
                }
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code}: ${extractApiError(respBody)}")
                }
                val json = JSONObject(respBody)
                val choice = json.optJSONArray("choices")?.optJSONObject(0)
                    ?: throw IllegalStateException("响应缺少 choices 字段")
                val msg = choice.optJSONObject("message")
                    ?: throw IllegalStateException("响应缺少 message 字段")
                val content = msg.optString("content", "")
                val reasoning = msg.optString("reasoning_content", "").takeIf { it.isNotBlank() }
                val usage = parseUsageAndEstimateCost(json.optJSONObject("usage"), model)
                RawCompletion(content = content, reasoning = reasoning, usage = usage)
            }
        }
    }

    internal fun parseUsageAndEstimateCost(
        usageObj: JSONObject?,
        model: String,
        nowUtc: ZonedDateTime = ZonedDateTime.now(ZoneOffset.UTC)
    ): ApiTokenUsage {
        if (usageObj == null) return ApiTokenUsage()
        val promptTotal = usageObj.optLong("prompt_tokens", 0L).coerceAtLeast(0L)
        val cachedFromTop = usageObj.optLong("prompt_cache_hit_tokens", -1L)
        val cachedFromDetails = usageObj.optJSONObject("prompt_tokens_details")?.optLong("cached_tokens", -1L) ?: -1L
        val cacheHit = when {
            cachedFromTop >= 0L -> cachedFromTop
            cachedFromDetails >= 0L -> cachedFromDetails
            else -> 0L
        }.coerceIn(0L, promptTotal)
        val missFromTop = usageObj.optLong("prompt_cache_miss_tokens", -1L)
        val cacheMiss = if (missFromTop >= 0L) missFromTop else (promptTotal - cacheHit).coerceAtLeast(0L)
        val completion = usageObj.optLong("completion_tokens", 0L).coerceAtLeast(0L)
        val reasoning = usageObj.optJSONObject("completion_tokens_details")
            ?.optLong("reasoning_tokens", 0L)?.coerceAtLeast(0L) ?: 0L

        val costMicroCny = estimateCostMicroCny(model, cacheHit, cacheMiss, completion, nowUtc)
        return ApiTokenUsage(
            cacheHitTokens = cacheHit,
            cacheMissTokens = cacheMiss,
            completionTokens = completion,
            reasoningTokens = reasoning,
            estimatedCostMicroCny = costMicroCny
        )
    }

    /**
     * Estimates DeepSeek official RMB cost in micro-CNY (1 CNY = 1,000,000 micro-CNY).
     * DeepSeek Flash official RMB rates per 1M tokens:
     * - Off-peak: Cache Hit ¥0.02, Cache Miss ¥1.00, Output ¥4.00
     * - Peak (Mon-Fri UTC 01:00-04:00 & 06:00-10:00): Cache Hit ¥0.04, Cache Miss ¥2.00, Output ¥8.00
     */
    internal fun estimateCostMicroCny(
        model: String,
        cacheHitTokens: Long,
        cacheMissTokens: Long,
        completionTokens: Long,
        nowUtc: ZonedDateTime = ZonedDateTime.now(ZoneOffset.UTC)
    ): Long {
        val isWeekday = nowUtc.dayOfWeek != DayOfWeek.SATURDAY && nowUtc.dayOfWeek != DayOfWeek.SUNDAY
        val h = nowUtc.hour
        val isPeak = isWeekday && ((h in 1 until 4) || (h in 6 until 10))
        val m = model.lowercase()

        val (hitPerM, missPerM, outPerM) = when {
            m.contains("reasoner") -> if (isPeak) Triple(1.0, 4.0, 16.0) else Triple(0.25, 1.0, 4.0)
            m.contains("chat") -> if (isPeak) Triple(0.5, 2.0, 8.0) else Triple(0.25, 1.0, 4.0)
            else -> { // deepseek-flash (default)
                if (isPeak) Triple(0.04, 2.0, 8.0) else Triple(0.02, 1.0, 4.0)
            }
        }
        // Since rate is CNY per 1,000,000 tokens, CNY * 1,000,000 = tokens * rate!
        val microCny = cacheHitTokens * hitPerM + cacheMissTokens * missPerM + completionTokens * outPerM
        return microCny.roundToLong().coerceAtLeast(0L)
    }

    internal fun buildEndpoint(rawBaseUrl: String): String {
        val base = rawBaseUrl.trim().trimEnd('/').ifEmpty { AppSettings.DEFAULT_BASE_URL }
        return when {
            base.endsWith("/chat/completions") -> base
            base.endsWith("/v1") -> "$base/chat/completions"
            else -> "$base/v1/chat/completions"
        }
    }

    internal fun sanitizeFadedScore(event: HeartEventEntity, proposed: Double): Double {
        return if (event.type == EventType.JOY) {
            // Joy gradually fades toward 0, never negative, never explodes above currentScore
            val clamped = proposed.coerceIn(0.0, abs(event.currentScore))
            if (clamped < 0.05 && abs(event.currentScore) <= 5.0) 0.0 else roundSensibly(clamped)
        } else {
            // Knot MUST stay strictly negative until user manually marks 「已释怀」
            val neg = if (proposed < 0.0) proposed else -abs(proposed)
            val floorMin = -0.01 * abs(event.initialScore).coerceAtLeast(1.0)
            val preserved = if (neg > floorMin) minOf(floorMin, -1.0.coerceAtMost(abs(event.currentScore))) else neg
            roundSensibly(if (preserved >= 0.0) -1.0 else preserved)
        }
    }

    private fun roundSensibly(v: Double): Double {
        return if (abs(v) >= 100.0) {
            kotlin.math.round(v)
        } else {
            kotlin.math.round(v * 10.0) / 10.0
        }
    }

    private fun buildToneInstruction(settings: AppSettings, currentScore: Double): String {
        return when (settings.toneMode) {
            AiToneMode.AUTO -> when {
                currentScore <= -500 -> "当前用户情绪处在较深的低谷，请使用「极其轻柔、慢节奏、无条件接纳与静静陪伴」的语气，切忌说教或催促振作。"
                currentScore < 0 -> "当前用户带着些许未散的心结，请使用「温和共情、细腻克制、娓娓道来」的语气，给予安全感与一点点轻盈的视角。"
                abs(currentScore) < 1e-9 -> "当前用户内心相对平静，请使用「清澈平和、富有洞察与留白感」的语气交流。"
                else -> "当前用户心情偏明朗愉悦，请使用「轻快温暖、真诚同频、一同珍藏好时光」的语气，同时温柔照看偶尔残留的小心事。"
            }
            AiToneMode.GENTLE -> "请始终采用「温柔共情、柔软包容、轻声安抚」的语气。"
            AiToneMode.RATIONAL -> "请始终采用「理性温和、条理清晰、克制有洞察力」的语气。"
            AiToneMode.POETIC -> "请始终采用「诗意克制、文艺留白、如『一个』文字般有余韵」的语气。"
            AiToneMode.FRIEND -> "请始终采用「松弛自然、真诚直率、像懂你的老朋友一样」的语气。"
            AiToneMode.CUSTOM -> settings.customSystemPrompt.ifBlank {
                "请使用温和、真诚、有共情力的语气。"
            }
        }
    }

    private fun resolveMoodToneLabel(score: Double, allEvents: List<HeartEventEntity>): String {
        return when {
            allEvents.isEmpty() -> "静候初遇"
            score <= -500 -> "温柔轻抚"
            score < 0 -> "细语陪伴"
            abs(score) < 1e-9 -> "清澈平和"
            else -> "晴朗同频"
        }
    }

    private fun defaultEpilogue(event: HeartEventEntity): String {
        return if (event.type == EventType.KNOT) {
            "关于「${event.title}」的那段纠结，终于在今天轻轻松开了手。曾经的重量并不是白费，它让你更懂得珍惜如今的轻盈。轻舟已过万重山，祝你此后步履从容。"
        } else {
            "谢谢「${event.title}」曾点亮过你的这一天。哪怕欢喜会随风淡成余温，记忆里的光亮永远属于你。"
        }
    }

    internal fun extractJsonObject(raw: String): JSONObject? {
        val trimmed = raw.trim()
        runCatching { return JSONObject(trimmed) }
        val fenceRegex = Regex("""```(?:json)?\s*([\s\S]*?)\s*```""")
        fenceRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { inner ->
            runCatching { return JSONObject(inner.trim()) }
        }
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            runCatching { return JSONObject(trimmed.substring(firstBrace, lastBrace + 1)) }
        }
        return null
    }

    private fun extractApiError(body: String): String {
        return runCatching {
            val obj = JSONObject(body)
            obj.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: body.take(180)
        }.getOrElse { body.take(180).ifBlank { "未知网络错误" } }
    }
}
