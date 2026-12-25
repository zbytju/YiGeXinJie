package com.yigexinjie.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.yigexinjie.app.data.db.AppDatabase
import com.yigexinjie.app.data.db.DraftEntity
import com.yigexinjie.app.data.db.GlobalMindStateEntity
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.db.OnePhotoEntity
import com.yigexinjie.app.data.db.ReflectionEntity
import com.yigexinjie.app.data.db.ScoreHistoryEntity
import com.yigexinjie.app.data.prefs.AiToneMode
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.data.prefs.CardViewMode
import com.yigexinjie.app.data.prefs.FontStyleOption
import com.yigexinjie.app.data.prefs.ImageRatioOption
import com.yigexinjie.app.data.prefs.LayoutDensity
import com.yigexinjie.app.data.prefs.SettingsRepository
import com.yigexinjie.app.data.prefs.ThemePreset
import com.yigexinjie.app.data.prefs.TimeSpanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(
    val success: Boolean,
    val message: String
)

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val settingsRepo: SettingsRepository
) {
    /**
     * Exports all Room database tables, settings, ONE cached images (including viewed collection),
     * and user-selected photos into one self-contained ZIP archive.
     */
    suspend fun exportFullBackup(destinationUri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        runCatching {
            val events = db.heartEventDao().getAllEventsOnce()
            val reflections = db.reflectionDao().getAllOnce()
            val scoreHistory = db.scoreHistoryDao().getAllOnce()
            val globalState = db.globalMindStateDao().getStateOnce()
            val onePhotos = db.onePhotoDao().getAllOnce()
            val drafts = db.draftDao().getAllOnce()
            val settings = settingsRepo.getSettingsOnce()

            val rootJson = JSONObject().apply {
                put("backupVersion", 2)
                put("exportedAtMillis", System.currentTimeMillis())
                put("events", JSONArray().apply {
                    events.forEach { e ->
                        put(JSONObject().apply {
                            put("id", e.id)
                            put("type", e.type)
                            put("title", e.title)
                            put("content", e.content)
                            put("eventTimeMillis", e.eventTimeMillis)
                            put("createdAtMillis", e.createdAtMillis)
                            put("updatedAtMillis", e.updatedAtMillis)
                            put("initialScore", e.initialScore)
                            put("currentScore", e.currentScore)
                            put("isReleased", e.isReleased)
                            put("releasedAtMillis", e.releasedAtMillis ?: JSONObject.NULL)
                            put("tags", e.tags)
                            put("imageRelPath", toRelativeImagePath(e.imagePath) ?: JSONObject.NULL)
                            put("imageAssetId", e.imageAssetId ?: JSONObject.NULL)
                            put("imageCaption", e.imageCaption ?: JSONObject.NULL)
                            put("aiAnalysis", e.aiAnalysis ?: JSONObject.NULL)
                            put("aiReasoning", e.aiReasoning ?: JSONObject.NULL)
                            put("aiReleaseEpilogue", e.aiReleaseEpilogue ?: JSONObject.NULL)
                            put("aiSyncStatus", e.aiSyncStatus)
                            put("aiSyncError", e.aiSyncError ?: JSONObject.NULL)
                            put("aiSyncedAtMillis", e.aiSyncedAtMillis ?: JSONObject.NULL)
                            put("lastFadeDate", e.lastFadeDate ?: JSONObject.NULL)
                            put("fadeNote", e.fadeNote ?: JSONObject.NULL)
                            put("capsuleRemindAtMillis", e.capsuleRemindAtMillis ?: JSONObject.NULL)
                            put("capsuleNotified", e.capsuleNotified)
                        })
                    }
                })
                put("reflections", JSONArray().apply {
                    reflections.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id)
                            put("eventId", r.eventId)
                            put("content", r.content)
                            put("createdAtMillis", r.createdAtMillis)
                            put("scoreDeltaNote", r.scoreDeltaNote ?: JSONObject.NULL)
                        })
                    }
                })
                put("scoreHistory", JSONArray().apply {
                    scoreHistory.forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id)
                            put("eventId", s.eventId)
                            put("score", s.score)
                            put("source", s.source)
                            put("note", s.note ?: JSONObject.NULL)
                            put("recordedAtMillis", s.recordedAtMillis)
                        })
                    }
                })
                if (globalState != null) {
                    put("globalState", JSONObject().apply {
                        put("scopeKey", globalState.scopeKey)
                        put("totalScore", globalState.totalScore)
                        put("eventCount", globalState.eventCount)
                        put("toneUsed", globalState.toneUsed)
                        put("analysisText", globalState.analysisText)
                        put("suggestionText", globalState.suggestionText)
                        put("reasoningText", globalState.reasoningText ?: JSONObject.NULL)
                        put("syncStatus", globalState.syncStatus)
                        put("syncError", globalState.syncError ?: JSONObject.NULL)
                        put("updatedAtMillis", globalState.updatedAtMillis)
                    })
                }
                put("onePhotos", JSONArray().apply {
                    onePhotos.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("issueNumber", p.issueNumber)
                            put("issueDate", p.issueDate)
                            put("remoteUrl", p.remoteUrl)
                            put("localRelPath", toRelativeImagePath(p.localPath) ?: "")
                            put("pictureAuthor", p.pictureAuthor)
                            put("quote", p.quote)
                            put("quoteAuthor", p.quoteAuthor)
                            put("fetchedAtMillis", p.fetchedAtMillis)
                            put("isViewed", p.isViewed)
                            put("viewedAtMillis", p.viewedAtMillis ?: JSONObject.NULL)
                            put("isFavorite", p.isFavorite)
                        })
                    }
                })
                put("drafts", JSONArray().apply {
                    drafts.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id)
                            put("type", d.type)
                            put("title", d.title)
                            put("content", d.content)
                            put("eventTimeMillis", d.eventTimeMillis)
                            put("scoreText", d.scoreText)
                            put("tags", d.tags)
                            put("imageRelPath", toRelativeImagePath(d.imagePath) ?: JSONObject.NULL)
                            put("imageAssetId", d.imageAssetId ?: JSONObject.NULL)
                            put("imageCaption", d.imageCaption ?: JSONObject.NULL)
                            put("capsuleRemindAtMillis", d.capsuleRemindAtMillis ?: JSONObject.NULL)
                            put("createdAtMillis", d.createdAtMillis)
                            put("updatedAtMillis", d.updatedAtMillis)
                        })
                    }
                })
                put("settings", serializeSettings(settings))
            }

            var photoCount = 0
            context.contentResolver.openOutputStream(destinationUri)?.use { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
                    // 1. Write backup.json
                    zos.putNextEntry(ZipEntry("backup.json"))
                    zos.write(rootJson.toString(2).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    // 2. Write all cached ONE images and user photos
                    listOf("one_cache", "user_photos").forEach { folderName ->
                        val dir = File(context.filesDir, folderName)
                        if (dir.exists() && dir.isDirectory) {
                            dir.listFiles()?.forEach { file ->
                                if (file.isFile) {
                                    zos.putNextEntry(ZipEntry("images/$folderName/${file.name}"))
                                    FileInputStream(file).use { fis -> fis.copyTo(zos) }
                                    zos.closeEntry()
                                    photoCount++
                                }
                            }
                        }
                    }
                }
            } ?: error("无法打开目标文件写入流")

            BackupSummary(
                success = true,
                message = "备份成功：已导出 ${events.size} 条记录、${drafts.size} 篇草稿、${reflections.size} 条感想、$photoCount 张本地图片及全部设置"
            )
        }.getOrElse { e ->
            BackupSummary(false, "备份失败：${e.message ?: "未知错误"}")
        }
    }

    /**
     * Restores a previously exported ZIP archive, replacing local images, Room data, and settings.
     */
    suspend fun restoreFullBackup(sourceUri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        runCatching {
            var jsonString: String? = null
            var restoredImages = 0

            val oneDir = File(context.filesDir, "one_cache").apply { mkdirs() }
            val userDir = File(context.filesDir, "user_photos").apply { mkdirs() }

            context.contentResolver.openInputStream(sourceUri)?.use { rawIn ->
                ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!entry.isDirectory && !name.contains("..")) {
                            when {
                                name == "backup.json" -> {
                                    jsonString = zis.readBytes().toString(Charsets.UTF_8)
                                }
                                name.startsWith("images/one_cache/") -> {
                                    val fileName = name.removePrefix("images/one_cache/")
                                    if (fileName.isNotEmpty() && !fileName.contains("/")) {
                                        FileOutputStream(File(oneDir, fileName)).use { out -> zis.copyTo(out) }
                                        restoredImages++
                                    }
                                }
                                name.startsWith("images/user_photos/") -> {
                                    val fileName = name.removePrefix("images/user_photos/")
                                    if (fileName.isNotEmpty() && !fileName.contains("/")) {
                                        FileOutputStream(File(userDir, fileName)).use { out -> zis.copyTo(out) }
                                        restoredImages++
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: error("无法读取备份文件")

            val root = JSONObject(jsonString ?: error("备份包中缺少 backup.json"))

            val events = mutableListOf<HeartEventEntity>()
            val evArr = root.optJSONArray("events") ?: JSONArray()
            for (i in 0 until evArr.length()) {
                val o = evArr.getJSONObject(i)
                val imgRel = o.optNullableString("imageRelPath")
                events.add(
                    HeartEventEntity(
                        id = o.getLong("id"),
                        type = o.getString("type"),
                        title = o.getString("title"),
                        content = o.getString("content"),
                        eventTimeMillis = o.getLong("eventTimeMillis"),
                        createdAtMillis = o.getLong("createdAtMillis"),
                        updatedAtMillis = o.getLong("updatedAtMillis"),
                        initialScore = o.getDouble("initialScore"),
                        currentScore = o.getDouble("currentScore"),
                        isReleased = o.optBoolean("isReleased", false),
                        releasedAtMillis = o.optNullableLong("releasedAtMillis"),
                        tags = o.optString("tags", ""),
                        imagePath = fromRelativeImagePath(imgRel),
                        imageAssetId = o.optNullableString("imageAssetId"),
                        imageCaption = o.optNullableString("imageCaption"),
                        aiAnalysis = o.optNullableString("aiAnalysis"),
                        aiReasoning = o.optNullableString("aiReasoning"),
                        aiReleaseEpilogue = o.optNullableString("aiReleaseEpilogue"),
                        aiSyncStatus = o.optString("aiSyncStatus", "PENDING"),
                        aiSyncError = o.optNullableString("aiSyncError"),
                        aiSyncedAtMillis = o.optNullableLong("aiSyncedAtMillis"),
                        lastFadeDate = o.optNullableString("lastFadeDate"),
                        fadeNote = o.optNullableString("fadeNote"),
                        capsuleRemindAtMillis = o.optNullableLong("capsuleRemindAtMillis"),
                        capsuleNotified = o.optBoolean("capsuleNotified", false)
                    )
                )
            }

            val reflections = mutableListOf<ReflectionEntity>()
            val refArr = root.optJSONArray("reflections") ?: JSONArray()
            for (i in 0 until refArr.length()) {
                val o = refArr.getJSONObject(i)
                reflections.add(
                    ReflectionEntity(
                        id = o.getLong("id"),
                        eventId = o.getLong("eventId"),
                        content = o.getString("content"),
                        createdAtMillis = o.getLong("createdAtMillis"),
                        scoreDeltaNote = o.optNullableString("scoreDeltaNote")
                    )
                )
            }

            val scoreHistory = mutableListOf<ScoreHistoryEntity>()
            val histArr = root.optJSONArray("scoreHistory") ?: JSONArray()
            for (i in 0 until histArr.length()) {
                val o = histArr.getJSONObject(i)
                scoreHistory.add(
                    ScoreHistoryEntity(
                        id = o.getLong("id"),
                        eventId = o.getLong("eventId"),
                        score = o.getDouble("score"),
                        source = o.getString("source"),
                        note = o.optNullableString("note"),
                        recordedAtMillis = o.getLong("recordedAtMillis")
                    )
                )
            }

            val globalObj = root.optJSONObject("globalState")
            val globalState = globalObj?.let { o ->
                GlobalMindStateEntity(
                    id = 1L,
                    scopeKey = o.optString("scopeKey", "ALL"),
                    totalScore = o.optDouble("totalScore", 0.0),
                    eventCount = o.optInt("eventCount", 0),
                    toneUsed = o.optString("toneUsed", ""),
                    analysisText = o.optString("analysisText", ""),
                    suggestionText = o.optString("suggestionText", ""),
                    reasoningText = o.optNullableString("reasoningText"),
                    syncStatus = o.optString("syncStatus", "PENDING"),
                    syncError = o.optNullableString("syncError"),
                    updatedAtMillis = o.optLong("updatedAtMillis", 0L)
                )
            }

            val onePhotos = mutableListOf<OnePhotoEntity>()
            val photoArr = root.optJSONArray("onePhotos") ?: JSONArray()
            for (i in 0 until photoArr.length()) {
                val o = photoArr.getJSONObject(i)
                val absPath = fromRelativeImagePath(o.optNullableString("localRelPath")) ?: ""
                onePhotos.add(
                    OnePhotoEntity(
                        id = o.getString("id"),
                        issueNumber = o.optString("issueNumber", ""),
                        issueDate = o.optString("issueDate", ""),
                        remoteUrl = o.optString("remoteUrl", ""),
                        localPath = absPath,
                        pictureAuthor = o.optString("pictureAuthor", ""),
                        quote = o.optString("quote", ""),
                        quoteAuthor = o.optString("quoteAuthor", ""),
                        fetchedAtMillis = o.optLong("fetchedAtMillis", System.currentTimeMillis()),
                        isViewed = o.optBoolean("isViewed", false),
                        viewedAtMillis = o.optNullableLong("viewedAtMillis"),
                        isFavorite = o.optBoolean("isFavorite", false)
                    )
                )
            }

            val drafts = mutableListOf<DraftEntity>()
            val draftArr = root.optJSONArray("drafts") ?: JSONArray()
            for (i in 0 until draftArr.length()) {
                val o = draftArr.getJSONObject(i)
                drafts.add(
                    DraftEntity(
                        id = o.getLong("id"),
                        type = o.optString("type", "KNOT"),
                        title = o.optString("title", ""),
                        content = o.optString("content", ""),
                        eventTimeMillis = o.optLong("eventTimeMillis", System.currentTimeMillis()),
                        scoreText = o.optString("scoreText", "50"),
                        tags = o.optString("tags", ""),
                        imagePath = fromRelativeImagePath(o.optNullableString("imageRelPath")),
                        imageAssetId = o.optNullableString("imageAssetId"),
                        imageCaption = o.optNullableString("imageCaption"),
                        capsuleRemindAtMillis = o.optNullableLong("capsuleRemindAtMillis"),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                    )
                )
            }

            db.withTransaction {
                db.syncJobDao().clearAll()
                db.reflectionDao().clearAll()
                db.scoreHistoryDao().clearAll()
                db.heartEventDao().clearAll()
                db.globalMindStateDao().clearAll()
                db.onePhotoDao().clearAll()
                db.draftDao().clearAll()

                if (events.isNotEmpty()) db.heartEventDao().insertEvents(events)
                if (reflections.isNotEmpty()) db.reflectionDao().insertAll(reflections)
                if (scoreHistory.isNotEmpty()) db.scoreHistoryDao().insertAll(scoreHistory)
                if (globalState != null) db.globalMindStateDao().upsert(globalState)
                if (onePhotos.isNotEmpty()) db.onePhotoDao().upsertAll(onePhotos)
                if (drafts.isNotEmpty()) db.draftDao().insertAll(drafts)
            }

            root.optJSONObject("settings")?.let { sObj ->
                settingsRepo.saveAll(deserializeSettings(sObj))
            }

            BackupSummary(
                success = true,
                message = "恢复成功：已还原 ${events.size} 条记录、${drafts.size} 篇草稿、${reflections.size} 条感想、$restoredImages 张图片及全部设置"
            )
        }.getOrElse { e ->
            BackupSummary(false, "恢复失败：${e.message ?: "备份文件无效"}")
        }
    }

    private fun toRelativeImagePath(absPath: String?): String? {
        if (absPath.isNullOrBlank()) return null
        val file = File(absPath)
        val parent = file.parentFile?.name ?: return null
        return if (parent == "one_cache" || parent == "user_photos") {
            "$parent/${file.name}"
        } else null
    }

    private fun fromRelativeImagePath(rel: String?): String? {
        if (rel.isNullOrBlank()) return null
        return File(context.filesDir, rel).absolutePath
    }

    private fun serializeSettings(s: AppSettings): JSONObject = JSONObject().apply {
        put("aiEnabled", s.aiEnabled)
        put("apiBaseUrl", s.apiBaseUrl)
        put("apiKey", s.apiKey)
        put("modelName", s.modelName)
        put("reasoningEffort", s.reasoningEffort)
        put("showReasoningProcess", s.showReasoningProcess)
        put("dailyAiFadeEnabled", s.dailyAiFadeEnabled)
        put("toneMode", s.toneMode.key)
        put("customSystemPrompt", s.customSystemPrompt)
        put("lastDailyFadeDate", s.lastDailyFadeDate)
        put("defaultTimeSpan", s.defaultTimeSpan.key)
        put("defaultCardViewMode", s.defaultCardViewMode.key)
        put("themePreset", s.themePreset.key)
        put("fontStyle", s.fontStyle.key)
        put("cardCornerDp", s.cardCornerDp)
        put("layoutDensity", s.layoutDensity.key)
        put("imageRatio", s.imageRatio.key)
        put("hideExactNumbers", s.hideExactNumbers)
        put("autoReplenishOnePhotos", s.autoReplenishOnePhotos)
        put("lastPhotoReplenishDate", s.lastPhotoReplenishDate)
        put("privacyLockEnabled", s.privacyLockEnabled)
        put("biometricEnabled", s.biometricEnabled)
        put("pinCode", s.pinCode)
        put("blurInRecents", s.blurInRecents)
        put("featureReleaseRitual", s.featureReleaseRitual)
        put("featureMoodAtlas", s.featureMoodAtlas)
        put("featurePrivacyGuard", s.featurePrivacyGuard)
        put("featureTimeCapsule", s.featureTimeCapsule)
        put("featureEmergencyCorner", s.featureEmergencyCorner)
        put("featurePosterExport", s.featurePosterExport)
        put("apiCallCount", s.apiCallCount)
        put("apiPromptCacheHitTokens", s.apiPromptCacheHitTokens)
        put("apiPromptCacheMissTokens", s.apiPromptCacheMissTokens)
        put("apiCompletionTokens", s.apiCompletionTokens)
        put("apiReasoningTokens", s.apiReasoningTokens)
        put("apiEstimatedCostMicroCny", s.apiEstimatedCostMicroCny)
    }

    private fun deserializeSettings(o: JSONObject): AppSettings = AppSettings(
        aiEnabled = o.optBoolean("aiEnabled", true),
        apiBaseUrl = o.optString("apiBaseUrl", AppSettings.DEFAULT_BASE_URL),
        apiKey = o.optString("apiKey", AppSettings.DEFAULT_API_KEY),
        modelName = o.optString("modelName", AppSettings.DEFAULT_MODEL),
        reasoningEffort = o.optString("reasoningEffort", "high"),
        showReasoningProcess = o.optBoolean("showReasoningProcess", true),
        dailyAiFadeEnabled = o.optBoolean("dailyAiFadeEnabled", true),
        toneMode = AiToneMode.fromKey(o.optString("toneMode")),
        customSystemPrompt = o.optString("customSystemPrompt", ""),
        lastDailyFadeDate = o.optString("lastDailyFadeDate", ""),
        defaultTimeSpan = TimeSpanFilter.fromKey(o.optString("defaultTimeSpan")),
        defaultCardViewMode = CardViewMode.fromKey(o.optString("defaultCardViewMode")),
        themePreset = ThemePreset.fromKey(o.optString("themePreset")),
        fontStyle = FontStyleOption.fromKey(o.optString("fontStyle")),
        cardCornerDp = o.optInt("cardCornerDp", 20),
        layoutDensity = LayoutDensity.fromKey(o.optString("layoutDensity")),
        imageRatio = ImageRatioOption.fromKey(o.optString("imageRatio")),
        hideExactNumbers = o.optBoolean("hideExactNumbers", false),
        autoReplenishOnePhotos = o.optBoolean("autoReplenishOnePhotos", true),
        lastPhotoReplenishDate = o.optString("lastPhotoReplenishDate", ""),
        privacyLockEnabled = o.optBoolean("privacyLockEnabled", false),
        biometricEnabled = o.optBoolean("biometricEnabled", true),
        pinCode = o.optString("pinCode", ""),
        blurInRecents = o.optBoolean("blurInRecents", true),
        featureReleaseRitual = o.optBoolean("featureReleaseRitual", true),
        featureMoodAtlas = o.optBoolean("featureMoodAtlas", true),
        featurePrivacyGuard = o.optBoolean("featurePrivacyGuard", true),
        featureTimeCapsule = o.optBoolean("featureTimeCapsule", true),
        featureEmergencyCorner = o.optBoolean("featureEmergencyCorner", true),
        featurePosterExport = o.optBoolean("featurePosterExport", true),
        apiCallCount = o.optLong("apiCallCount", 0L),
        apiPromptCacheHitTokens = o.optLong("apiPromptCacheHitTokens", 0L),
        apiPromptCacheMissTokens = o.optLong("apiPromptCacheMissTokens", 0L),
        apiCompletionTokens = o.optLong("apiCompletionTokens", 0L),
        apiReasoningTokens = o.optLong("apiReasoningTokens", 0L),
        apiEstimatedCostMicroCny = o.optLong("apiEstimatedCostMicroCny", 0L)
    )

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key)

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else optLong(key)
}
