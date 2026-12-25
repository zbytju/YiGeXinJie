package com.yigexinjie.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "xinjie_settings")

enum class TimeSpanFilter(val key: String, val label: String) {
    ALL("ALL", "全部"),
    YEAR("YEAR", "本年"),
    MONTH("MONTH", "本月");

    companion object {
        fun fromKey(key: String?): TimeSpanFilter = entries.firstOrNull { it.key == key } ?: ALL
    }
}

enum class CardViewMode(val key: String, val label: String) {
    MAGAZINE("MAGAZINE", "杂志翻页"),
    IMMERSIVE("IMMERSIVE", "沉浸单卡"),
    GRID("GRID", "双列画廊"),
    TIMELINE("TIMELINE", "静谧时间轴");

    companion object {
        fun fromKey(key: String?): CardViewMode = entries.firstOrNull { it.key == key } ?: MAGAZINE
    }
}

enum class ThemePreset(val key: String, val label: String, val subtitle: String) {
    FRESH("FRESH", "清新素雅", "青岚雾白，轻盈舒展"),
    RESTRAINED("RESTRAINED", "收敛静谧", "宣纸墨韵，极简留白"),
    WARM_PAPER("WARM_PAPER", "暖纸手账", "温润米杏，柔光纸感"),
    NIGHT("NIGHT", "暗夜独白", "深岩幽蓝，静夜陪伴"),
    MOOD_ADAPTIVE("MOOD_ADAPTIVE", "随心境微调", "根据当前心理状态柔和变色");

    companion object {
        fun fromKey(key: String?): ThemePreset = entries.firstOrNull { it.key == key } ?: FRESH
    }
}

enum class FontStyleOption(val key: String, val label: String) {
    SERIF("SERIF", "文艺衬线"),
    SANS("SANS", "清简无衬线");

    companion object {
        fun fromKey(key: String?): FontStyleOption = entries.firstOrNull { it.key == key } ?: SERIF
    }
}

enum class LayoutDensity(val key: String, val label: String) {
    AIRY("AIRY", "舒朗留白"),
    BALANCED("BALANCED", "均衡适中"),
    COMPACT("COMPACT", "紧凑高效");

    companion object {
        fun fromKey(key: String?): LayoutDensity = entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

enum class ImageRatioOption(val key: String, val label: String, val ratio: Float) {
    TALL("TALL", "竖幅画报 (4:5)", 0.8f),
    CLASSIC("CLASSIC", "经典比例 (4:3)", 1.33f),
    WIDE("WIDE", "宽银幕 (16:9)", 1.77f);

    companion object {
        fun fromKey(key: String?): ImageRatioOption = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

enum class AiToneMode(val key: String, val label: String, val description: String) {
    AUTO("AUTO", "随心境自适应", "低谷温柔接纳、平稳理性陪伴、愉悦轻快共鸣"),
    GENTLE("GENTLE", "温柔共情", "始终柔软包容，细语宽慰"),
    RATIONAL("RATIONAL", "理性温和", "抽丝剥茧，克制客观且有建设性"),
    POETIC("POETIC", "诗意留白", "如「一个」般的文字质感，克制而有余韵"),
    FRIEND("FRIEND", "挚友畅谈", "自然松弛，像懂你的老友聊天"),
    CUSTOM("CUSTOM", "自定义 Prompt", "完全按你书写的系统指令回应");

    companion object {
        fun fromKey(key: String?): AiToneMode = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

data class AppSettings(
    // AI settings
    val aiEnabled: Boolean = true,
    val apiBaseUrl: String = DEFAULT_BASE_URL,
    val apiKey: String = DEFAULT_API_KEY,
    val modelName: String = DEFAULT_MODEL,
    val reasoningEffort: String = "high",
    val showReasoningProcess: Boolean = true,
    val dailyAiFadeEnabled: Boolean = true,
    val toneMode: AiToneMode = AiToneMode.AUTO,
    val customSystemPrompt: String = "",
    val lastDailyFadeDate: String = "",

    // Time span
    val defaultTimeSpan: TimeSpanFilter = TimeSpanFilter.ALL,

    // Visual & interaction customization
    val defaultCardViewMode: CardViewMode = CardViewMode.MAGAZINE,
    val themePreset: ThemePreset = ThemePreset.FRESH,
    val fontStyle: FontStyleOption = FontStyleOption.SERIF,
    val cardCornerDp: Int = 20,
    val layoutDensity: LayoutDensity = LayoutDensity.BALANCED,
    val imageRatio: ImageRatioOption = ImageRatioOption.CLASSIC,
    val hideExactNumbers: Boolean = false,
    val autoReplenishOnePhotos: Boolean = true,
    val lastPhotoReplenishDate: String = "",

    // Privacy guard
    val privacyLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val pinCode: String = "",
    val blurInRecents: Boolean = true,

    // Feature workshop (individually toggleable)
    val featureReleaseRitual: Boolean = true,
    val featureMoodAtlas: Boolean = true,
    val featurePrivacyGuard: Boolean = true,
    val featureTimeCapsule: Boolean = true,
    val featureEmergencyCorner: Boolean = true,
    val featurePosterExport: Boolean = true,

    // Discreet API token usage & estimated cost telemetry (1 CNY = 1_000_000 microCny)
    val apiCallCount: Long = 0L,
    val apiPromptCacheHitTokens: Long = 0L,
    val apiPromptCacheMissTokens: Long = 0L,
    val apiCompletionTokens: Long = 0L,
    val apiReasoningTokens: Long = 0L,
    val apiEstimatedCostMicroCny: Long = 0L
) {
    val totalTokens: Long
        get() = apiPromptCacheHitTokens + apiPromptCacheMissTokens + apiCompletionTokens

    val estimatedCostCny: Double
        get() = apiEstimatedCostMicroCny / 1_000_000.0

    companion object {
        const val DEFAULT_BASE_URL = "https://api.deepseek.com"
        const val DEFAULT_API_KEY = ""
        const val DEFAULT_MODEL = "deepseek-flash"
    }
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val API_KEY = stringPreferencesKey("api_key")
        val MODEL_NAME = stringPreferencesKey("model_name")
        val FLASH_DEFAULT_MIGRATED = booleanPreferencesKey("flash_default_migrated_v2")
        val REASONING_EFFORT = stringPreferencesKey("reasoning_effort")
        val SHOW_REASONING = booleanPreferencesKey("show_reasoning")
        val DAILY_AI_FADE = booleanPreferencesKey("daily_ai_fade")
        val TONE_MODE = stringPreferencesKey("tone_mode")
        val CUSTOM_PROMPT = stringPreferencesKey("custom_prompt")
        val LAST_FADE_DATE = stringPreferencesKey("last_fade_date")

        val DEFAULT_TIME_SPAN = stringPreferencesKey("default_time_span")
        val DEFAULT_VIEW_MODE = stringPreferencesKey("default_view_mode")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val CARD_CORNER_DP = intPreferencesKey("card_corner_dp")
        val LAYOUT_DENSITY = stringPreferencesKey("layout_density")
        val IMAGE_RATIO = stringPreferencesKey("image_ratio")
        val HIDE_EXACT_NUMBERS = booleanPreferencesKey("hide_exact_numbers")
        val AUTO_REPLENISH_PHOTOS = booleanPreferencesKey("auto_replenish_photos")
        val LAST_PHOTO_REPLENISH_DATE = stringPreferencesKey("last_photo_replenish_date")

        val PRIVACY_LOCK = booleanPreferencesKey("privacy_lock")
        val BIOMETRIC = booleanPreferencesKey("biometric")
        val PIN_CODE = stringPreferencesKey("pin_code")
        val BLUR_RECENTS = booleanPreferencesKey("blur_recents")

        val FEAT_RELEASE_RITUAL = booleanPreferencesKey("feat_release_ritual")
        val FEAT_MOOD_ATLAS = booleanPreferencesKey("feat_mood_atlas")
        val FEAT_PRIVACY_GUARD = booleanPreferencesKey("feat_privacy_guard")
        val FEAT_TIME_CAPSULE = booleanPreferencesKey("feat_time_capsule")
        val FEAT_EMERGENCY = booleanPreferencesKey("feat_emergency")
        val FEAT_POSTER = booleanPreferencesKey("feat_poster")

        val API_CALL_COUNT = longPreferencesKey("api_call_count")
        val API_CACHE_HIT_TOKENS = longPreferencesKey("api_cache_hit_tokens")
        val API_CACHE_MISS_TOKENS = longPreferencesKey("api_cache_miss_tokens")
        val API_COMPLETION_TOKENS = longPreferencesKey("api_completion_tokens")
        val API_REASONING_TOKENS = longPreferencesKey("api_reasoning_tokens")
        val API_COST_MICRO_CNY = longPreferencesKey("api_cost_micro_cny")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { p ->
        val rawModel = p[Keys.MODEL_NAME]
        val migrated = p[Keys.FLASH_DEFAULT_MIGRATED] ?: false
        val effectiveModel = when {
            rawModel.isNullOrBlank() -> AppSettings.DEFAULT_MODEL
            !migrated && rawModel == "deepseek-reasoner" -> AppSettings.DEFAULT_MODEL
            else -> rawModel
        }
        AppSettings(
            aiEnabled = p[Keys.AI_ENABLED] ?: true,
            apiBaseUrl = p[Keys.API_BASE_URL] ?: AppSettings.DEFAULT_BASE_URL,
            apiKey = p[Keys.API_KEY] ?: AppSettings.DEFAULT_API_KEY,
            modelName = effectiveModel,
            reasoningEffort = p[Keys.REASONING_EFFORT] ?: "high",
            showReasoningProcess = p[Keys.SHOW_REASONING] ?: true,
            dailyAiFadeEnabled = p[Keys.DAILY_AI_FADE] ?: true,
            toneMode = AiToneMode.fromKey(p[Keys.TONE_MODE]),
            customSystemPrompt = p[Keys.CUSTOM_PROMPT] ?: "",
            lastDailyFadeDate = p[Keys.LAST_FADE_DATE] ?: "",
            defaultTimeSpan = TimeSpanFilter.fromKey(p[Keys.DEFAULT_TIME_SPAN]),
            defaultCardViewMode = CardViewMode.fromKey(p[Keys.DEFAULT_VIEW_MODE]),
            themePreset = ThemePreset.fromKey(p[Keys.THEME_PRESET]),
            fontStyle = FontStyleOption.fromKey(p[Keys.FONT_STYLE]),
            cardCornerDp = p[Keys.CARD_CORNER_DP] ?: 20,
            layoutDensity = LayoutDensity.fromKey(p[Keys.LAYOUT_DENSITY]),
            imageRatio = ImageRatioOption.fromKey(p[Keys.IMAGE_RATIO]),
            hideExactNumbers = p[Keys.HIDE_EXACT_NUMBERS] ?: false,
            autoReplenishOnePhotos = p[Keys.AUTO_REPLENISH_PHOTOS] ?: true,
            lastPhotoReplenishDate = p[Keys.LAST_PHOTO_REPLENISH_DATE] ?: "",
            privacyLockEnabled = p[Keys.PRIVACY_LOCK] ?: false,
            biometricEnabled = p[Keys.BIOMETRIC] ?: true,
            pinCode = p[Keys.PIN_CODE] ?: "",
            blurInRecents = p[Keys.BLUR_RECENTS] ?: true,
            featureReleaseRitual = p[Keys.FEAT_RELEASE_RITUAL] ?: true,
            featureMoodAtlas = p[Keys.FEAT_MOOD_ATLAS] ?: true,
            featurePrivacyGuard = p[Keys.FEAT_PRIVACY_GUARD] ?: true,
            featureTimeCapsule = p[Keys.FEAT_TIME_CAPSULE] ?: true,
            featureEmergencyCorner = p[Keys.FEAT_EMERGENCY] ?: true,
            featurePosterExport = p[Keys.FEAT_POSTER] ?: true,
            apiCallCount = p[Keys.API_CALL_COUNT] ?: 0L,
            apiPromptCacheHitTokens = p[Keys.API_CACHE_HIT_TOKENS] ?: 0L,
            apiPromptCacheMissTokens = p[Keys.API_CACHE_MISS_TOKENS] ?: 0L,
            apiCompletionTokens = p[Keys.API_COMPLETION_TOKENS] ?: 0L,
            apiReasoningTokens = p[Keys.API_REASONING_TOKENS] ?: 0L,
            apiEstimatedCostMicroCny = p[Keys.API_COST_MICRO_CNY] ?: 0L
        )
    }

    suspend fun recordApiUsage(
        cacheHitTokens: Long,
        cacheMissTokens: Long,
        completionTokens: Long,
        reasoningTokens: Long,
        estimatedCostMicroCny: Long
    ) {
        context.settingsDataStore.edit { p ->
            p[Keys.API_CALL_COUNT] = (p[Keys.API_CALL_COUNT] ?: 0L) + 1L
            p[Keys.API_CACHE_HIT_TOKENS] = (p[Keys.API_CACHE_HIT_TOKENS] ?: 0L) + cacheHitTokens.coerceAtLeast(0L)
            p[Keys.API_CACHE_MISS_TOKENS] = (p[Keys.API_CACHE_MISS_TOKENS] ?: 0L) + cacheMissTokens.coerceAtLeast(0L)
            p[Keys.API_COMPLETION_TOKENS] = (p[Keys.API_COMPLETION_TOKENS] ?: 0L) + completionTokens.coerceAtLeast(0L)
            p[Keys.API_REASONING_TOKENS] = (p[Keys.API_REASONING_TOKENS] ?: 0L) + reasoningTokens.coerceAtLeast(0L)
            p[Keys.API_COST_MICRO_CNY] = (p[Keys.API_COST_MICRO_CNY] ?: 0L) + estimatedCostMicroCny.coerceAtLeast(0L)
        }
    }

    suspend fun resetApiUsage() {
        context.settingsDataStore.edit { p ->
            p[Keys.API_CALL_COUNT] = 0L
            p[Keys.API_CACHE_HIT_TOKENS] = 0L
            p[Keys.API_CACHE_MISS_TOKENS] = 0L
            p[Keys.API_COMPLETION_TOKENS] = 0L
            p[Keys.API_REASONING_TOKENS] = 0L
            p[Keys.API_COST_MICRO_CNY] = 0L
        }
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        val current = getSettingsOnce()
        val updated = transform(current)
        saveAll(updated)
    }

    suspend fun saveAll(s: AppSettings) {
        context.settingsDataStore.edit { p ->
            p[Keys.AI_ENABLED] = s.aiEnabled
            p[Keys.API_BASE_URL] = s.apiBaseUrl
            p[Keys.API_KEY] = s.apiKey
            p[Keys.MODEL_NAME] = s.modelName
            p[Keys.FLASH_DEFAULT_MIGRATED] = true
            p[Keys.REASONING_EFFORT] = s.reasoningEffort
            p[Keys.SHOW_REASONING] = s.showReasoningProcess
            p[Keys.DAILY_AI_FADE] = s.dailyAiFadeEnabled
            p[Keys.TONE_MODE] = s.toneMode.key
            p[Keys.CUSTOM_PROMPT] = s.customSystemPrompt
            p[Keys.LAST_FADE_DATE] = s.lastDailyFadeDate

            p[Keys.DEFAULT_TIME_SPAN] = s.defaultTimeSpan.key
            p[Keys.DEFAULT_VIEW_MODE] = s.defaultCardViewMode.key
            p[Keys.THEME_PRESET] = s.themePreset.key
            p[Keys.FONT_STYLE] = s.fontStyle.key
            p[Keys.CARD_CORNER_DP] = s.cardCornerDp
            p[Keys.LAYOUT_DENSITY] = s.layoutDensity.key
            p[Keys.IMAGE_RATIO] = s.imageRatio.key
            p[Keys.HIDE_EXACT_NUMBERS] = s.hideExactNumbers
            p[Keys.AUTO_REPLENISH_PHOTOS] = s.autoReplenishOnePhotos
            p[Keys.LAST_PHOTO_REPLENISH_DATE] = s.lastPhotoReplenishDate

            p[Keys.PRIVACY_LOCK] = s.privacyLockEnabled
            p[Keys.BIOMETRIC] = s.biometricEnabled
            p[Keys.PIN_CODE] = s.pinCode
            p[Keys.BLUR_RECENTS] = s.blurInRecents

            p[Keys.FEAT_RELEASE_RITUAL] = s.featureReleaseRitual
            p[Keys.FEAT_MOOD_ATLAS] = s.featureMoodAtlas
            p[Keys.FEAT_PRIVACY_GUARD] = s.featurePrivacyGuard
            p[Keys.FEAT_TIME_CAPSULE] = s.featureTimeCapsule
            p[Keys.FEAT_EMERGENCY] = s.featureEmergencyCorner
            p[Keys.FEAT_POSTER] = s.featurePosterExport

            p[Keys.API_CALL_COUNT] = s.apiCallCount
            p[Keys.API_CACHE_HIT_TOKENS] = s.apiPromptCacheHitTokens
            p[Keys.API_CACHE_MISS_TOKENS] = s.apiPromptCacheMissTokens
            p[Keys.API_COMPLETION_TOKENS] = s.apiCompletionTokens
            p[Keys.API_REASONING_TOKENS] = s.apiReasoningTokens
            p[Keys.API_COST_MICRO_CNY] = s.apiEstimatedCostMicroCny
        }
    }
}
