package com.yigexinjie.app.data.network

import android.content.Context
import android.net.Uri
import com.yigexinjie.app.data.db.OnePhotoDao
import com.yigexinjie.app.data.db.OnePhotoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

data class OneFetchResult(
    val photos: List<OnePhotoEntity>,
    val message: String
)

data class PickRandomPhotoResult(
    val selected: OnePhotoEntity?,
    val remainingUnviewedCount: Int,
    val wasExhaustedBeforePick: Boolean
)

class OnePhotoFetcher(
    private val context: Context,
    private val onePhotoDao: OnePhotoDao
) {
    private val replenishMutex = Mutex()
    private val cacheDir: File by lazy {
        File(context.filesDir, "one_cache").apply { mkdirs() }
    }
    private val userPhotoDir: File by lazy {
        File(context.filesDir, "user_photos").apply { mkdirs() }
    }

    private val cookieStore = mutableMapOf<String, MutableList<Cookie>>()
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .cookieJar(object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                val list = cookieStore.getOrPut(url.host) { mutableListOf() }
                cookies.forEach { newC ->
                    list.removeAll { it.name == newC.name }
                    list.add(newC)
                }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                return cookieStore[url.host]?.toList() ?: emptyList()
            }
        })
        .build()

    private val ua = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"

    /**
     * Copies bundled starter ONE photos from assets into local persistent cache on first run
     * so offline launch immediately has authentic photography.
     */
    suspend fun ensureStarterPhotosSeeded() = withContext(Dispatchers.IO) {
        val existing = onePhotoDao.getAllOnce()
        if (existing.isNotEmpty()) return@withContext
        runCatching {
            val manifestText = context.assets.open("starter_one/manifest.json")
                .bufferedReader().use { it.readText() }
            val arr = JSONArray(manifestText)
            val now = System.currentTimeMillis()
            val seeded = mutableListOf<OnePhotoEntity>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val assetFile = obj.getString("assetFile")
                val outFile = File(cacheDir, assetFile)
                if (!outFile.exists()) {
                    context.assets.open("starter_one/$assetFile").use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    }
                }
                seeded.add(
                    OnePhotoEntity(
                        id = obj.getString("id"),
                        issueNumber = obj.optString("issueNumber", ""),
                        issueDate = obj.optString("issueDate", ""),
                        remoteUrl = obj.optString("remoteUrl", ""),
                        localPath = outFile.absolutePath,
                        pictureAuthor = obj.optString("pictureAuthor", ""),
                        quote = obj.optString("quote", ""),
                        quoteAuthor = obj.optString("quoteAuthor", ""),
                        fetchedAtMillis = now - i * 1000L,
                        isViewed = false,
                        viewedAtMillis = null
                    )
                )
            }
            if (seeded.isNotEmpty()) {
                onePhotoDao.upsertAll(seeded)
            }
        }
    }

    /**
     * Fetches the latest batch (or older page starting from cursorId) from m.wufazhuce.com/one
     * and caches all JPEGs locally.
     */
    suspend fun fetchLatestBatch(cursorId: Int = 0, limit: Int = 8): OneFetchResult = withContext(Dispatchers.IO) {
        runCatching {
            val token = obtainOneToken()
            val url = "https://m.wufazhuce.com/one/ajaxlist/$cursorId?_token=$token"
            val req = Request.Builder().url(url).header("User-Agent", ua).build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            val json = JSONObject(body)
            val arr = json.optJSONArray("data") ?: JSONArray()
            val saved = mutableListOf<OnePhotoEntity>()
            val count = minOf(arr.length(), limit)
            for (i in 0 until count) {
                val item = arr.getJSONObject(i)
                val idRaw = item.optString("id").trim()
                if (idRaw.isEmpty()) continue
                val entityId = "one_$idRaw"
                val existing = onePhotoDao.getById(entityId)
                if (existing != null && File(existing.localPath).exists()) {
                    saved.add(existing)
                    continue
                }
                val imgUrl = item.optString("img_url").replace("http://", "https://").trim()
                if (imgUrl.isEmpty()) continue
                val localFile = downloadImage(imgUrl, "$entityId.jpg") ?: continue
                val dateNorm = normalizeOneDate(item.optString("date"))
                val entity = OnePhotoEntity(
                    id = entityId,
                    issueNumber = item.optString("title"),
                    issueDate = dateNorm,
                    remoteUrl = imgUrl,
                    localPath = localFile.absolutePath,
                    pictureAuthor = item.optString("picture_author"),
                    quote = item.optString("content"),
                    quoteAuthor = item.optString("text_authors"),
                    fetchedAtMillis = System.currentTimeMillis(),
                    isViewed = false,
                    viewedAtMillis = null
                )
                onePhotoDao.upsert(entity)
                saved.add(entity)
            }
            OneFetchResult(saved, "成功拉取并缓存 ${saved.size} 张「一个」摄影图")
        }.getOrElse { err ->
            OneFetchResult(emptyList(), "拉取失败：${err.message ?: "请检查网络"}")
        }
    }

    /**
     * Fetches a ONE photograph for ANY user-chosen historical date (YYYY-MM-DD)
     * by probing m.wufazhuce.com/one/<id> with linear interpolation + guided binary search,
     * then persists the image locally.
     */
    suspend fun fetchPhotoForDate(targetDate: LocalDate): OnePhotoEntity? = withContext(Dispatchers.IO) {
        val targetIso = targetDate.toString()
        val cachedExact = onePhotoDao.getByDate(targetIso)
        if (cachedExact != null && File(cachedExact.localPath).exists()) {
            return@withContext cachedExact
        }

        // Multi-anchor piecewise linear estimation across 12+ years of ONE issues (2014–2026+)
        val maxKnownId = estimateIdForDate(LocalDate.now()) + 120
        var guessId = estimateIdForDate(targetDate).coerceIn(100, maxKnownId)

        var bestCandidate: ParsedOneIssue? = null
        var bestDayGap = Long.MAX_VALUE
        val visited = mutableSetOf<Int>()

        for (step in 0 until 8) {
            if (!visited.add(guessId)) {
                guessId += if (step % 2 == 0) 1 else -1
                if (!visited.add(guessId)) break
            }
            val parsed = fetchIssueById(guessId)
            if (parsed == null) {
                guessId = (guessId - 5).coerceAtLeast(100)
                continue
            }
            val parsedDate = runCatching { LocalDate.parse(parsed.issueDate) }.getOrNull()
            if (parsedDate != null) {
                val gap = ChronoUnit.DAYS.between(parsedDate, targetDate)
                if (abs(gap) < bestDayGap) {
                    bestDayGap = abs(gap)
                    bestCandidate = parsed
                }
                if (gap == 0L) break
                val delta = (gap * 1.03).roundToInt().let { d ->
                    when {
                        d == 0 && gap > 0 -> 1
                        d == 0 && gap < 0 -> -1
                        else -> d
                    }
                }
                guessId = (guessId + delta).coerceIn(100, maxKnownId)
            } else {
                guessId = (guessId - 2).coerceAtLeast(100)
            }
        }

        val chosen = bestCandidate ?: return@withContext null
        persistParsedIssue(chosen)
    }

    /**
     * Fetches a random historical issue across the full 2014–present ONE archive and caches it.
     */
    suspend fun fetchRandomHistoricalPhoto(): OnePhotoEntity? = withContext(Dispatchers.IO) {
        val existingIds = onePhotoDao.getAllOnce().map { it.id }.toSet()
        val maxId = estimateIdForDate(LocalDate.now()).coerceAtLeast(5351)
        val minId = 480 // ~early 2014
        repeat(6) {
            val candidateId = Random.nextInt(minId, maxId + 1)
            val entityId = "one_$candidateId"
            if (entityId in existingIds) return@repeat
            val parsed = fetchIssueById(candidateId) ?: return@repeat
            val saved = persistParsedIssue(parsed)
            if (saved != null) return@withContext saved
        }
        // Fallback by wide-span date
        val start = LocalDate.of(2014, 2, 4)
        val end = LocalDate.now()
        val totalDays = ChronoUnit.DAYS.between(start, end).coerceAtLeast(1)
        fetchPhotoForDate(start.plusDays(Random.nextLong(totalDays)))
    }

    /**
     * Automatically replenishes the local cache pool with a diverse batch of ONE photos spanning
     * multiple years (2014 through present), skipping already-cached issues.
     * Safe to invoke concurrently (protected by replenishMutex).
     */
    suspend fun replenishWideSpanBatch(targetNewCount: Int = 6): List<OnePhotoEntity> = withContext(Dispatchers.IO) {
        if (!replenishMutex.tryLock()) return@withContext emptyList()
        try {
            ensureStarterPhotosSeeded()
            val existingIds = onePhotoDao.getAllOnce().map { it.id }.toMutableSet()
            val maxId = estimateIdForDate(LocalDate.now()).coerceAtLeast(5351)
            val minId = 480 // Feb 2014

            // Partition the 12+ year archive into balanced time bands so every auto-replenish batch
            // brings photography from multiple different years (not just the latest week).
            val bandCount = targetNewCount.coerceIn(1, 10)
            val bandSpan = ((maxId - minId) / bandCount).coerceAtLeast(100)
            val bands = (0 until bandCount).map { idx ->
                val bandStart = minId + idx * bandSpan
                val bandEnd = if (idx == bandCount - 1) maxId else (bandStart + bandSpan - 1).coerceAtMost(maxId)
                bandStart..bandEnd
            }.shuffled()

            val added = mutableListOf<OnePhotoEntity>()
            for (band in bands) {
                if (added.size >= targetNewCount) break
                // Try up to 3 candidate IDs in this historical era band
                for (attempt in 0 until 3) {
                    val candidateId = Random.nextInt(band.first, band.last + 1)
                    val entityId = "one_$candidateId"
                    if (entityId in existingIds) continue
                    val parsed = fetchIssueById(candidateId) ?: continue
                    val saved = persistParsedIssue(parsed)
                    if (saved != null) {
                        existingIds.add(saved.id)
                        added.add(saved)
                        break
                    }
                }
            }
            added
        } finally {
            replenishMutex.unlock()
        }
    }

    suspend fun getUnviewedValidCount(): Int = withContext(Dispatchers.IO) {
        onePhotoDao.getAllOnce().count { !it.isViewed && File(it.localPath).exists() }
    }

    /**
     * Picks a random image from local cache for 「随机更换图片」.
     * - Prioritizes unviewed cached photos; if all local cached photos are already viewed and
     *   autoReplenishIfExhausted is true, tries fetching 1 fresh historical photo right away
     *   before falling back to existing cache (offline-safe).
     * - Marks both the previously displayed/replaced photo and the newly selected photo as 「已阅」
     *   with current timestamp so they appear in 「已阅画册」.
     */
    suspend fun pickRandomFromCacheAndTrackViewed(
        previousAssetId: String?,
        previousPath: String?,
        autoReplenishIfExhausted: Boolean = true
    ): PickRandomPhotoResult = withContext(Dispatchers.IO) {
        ensureStarterPhotosSeeded()
        val now = System.currentTimeMillis()
        val prevId = previousAssetId ?: previousPath?.let { onePhotoDao.getByLocalPath(it)?.id }
        if (prevId != null) {
            onePhotoDao.markViewed(prevId, now)
        }

        val allValid = onePhotoDao.getAllOnce().filter { File(it.localPath).exists() }
        val unviewed = allValid.filter { !it.isViewed && it.id != prevId }
        val wasExhausted = unviewed.isEmpty()

        // If every cached photo has been viewed once, immediately try fetching 1 fresh historical photo
        if (wasExhausted && autoReplenishIfExhausted) {
            val fresh = fetchRandomHistoricalPhoto()
            if (fresh != null) {
                onePhotoDao.markViewed(fresh.id, now + 1L)
                return@withContext PickRandomPhotoResult(
                    selected = fresh.copy(isViewed = true, viewedAtMillis = now + 1L),
                    remainingUnviewedCount = 0,
                    wasExhaustedBeforePick = true
                )
            }
        }

        if (allValid.isEmpty()) {
            return@withContext PickRandomPhotoResult(null, 0, true)
        }

        val candidates = when {
            unviewed.isNotEmpty() -> unviewed
            allValid.size > 1 -> allValid.filter { it.id != prevId }
            else -> allValid
        }
        val selected = candidates.random()
        onePhotoDao.markViewed(selected.id, now + 1L)
        val remainingUnviewed = (unviewed.size - if (!selected.isViewed) 1 else 0).coerceAtLeast(0)
        PickRandomPhotoResult(
            selected = selected.copy(isViewed = true, viewedAtMillis = now + 1L),
            remainingUnviewedCount = remainingUnviewed,
            wasExhaustedBeforePick = wasExhausted
        )
    }

    private suspend fun persistParsedIssue(chosen: ParsedOneIssue): OnePhotoEntity? {
        val entityId = "one_${chosen.numericId}"
        val existing = onePhotoDao.getById(entityId)
        if (existing != null && File(existing.localPath).exists()) {
            return existing
        }
        val file = downloadImage(chosen.imgUrl, "$entityId.jpg") ?: return null
        val entity = OnePhotoEntity(
            id = entityId,
            issueNumber = chosen.issueNumber,
            issueDate = chosen.issueDate,
            remoteUrl = chosen.imgUrl,
            localPath = file.absolutePath,
            pictureAuthor = chosen.pictureAuthor,
            quote = chosen.quote,
            quoteAuthor = chosen.quoteAuthor,
            fetchedAtMillis = System.currentTimeMillis(),
            isViewed = false,
            viewedAtMillis = null
        )
        onePhotoDao.upsert(entity)
        return entity
    }

    companion object {
        internal fun estimateIdForDate(targetDate: LocalDate): Int {
            // Empirically verified (date, id) anchors on m.wufazhuce.com/one/<id>
            val anchors = listOf(
                LocalDate.of(2014, 2, 4) to 500,
                LocalDate.of(2015, 12, 30) to 1200,
                LocalDate.of(2018, 2, 27) to 2000,
                LocalDate.of(2020, 11, 11) to 3000,
                LocalDate.of(2023, 6, 7) to 4000,
                LocalDate.of(2024, 9, 1) to 4500,
                LocalDate.of(2026, 12, 18) to 5351
            )
            if (targetDate <= anchors.first().first) {
                val days = ChronoUnit.DAYS.between(anchors.first().first, targetDate)
                return (anchors.first().second + (days * 1.0).roundToInt()).coerceAtLeast(100)
            }
            if (targetDate >= anchors.last().first) {
                val days = ChronoUnit.DAYS.between(anchors.last().first, targetDate)
                return (anchors.last().second + (days * 1.04).roundToInt()).coerceAtLeast(100)
            }
            for (i in 0 until anchors.lastIndex) {
                val (d1, id1) = anchors[i]
                val (d2, id2) = anchors[i + 1]
                if (targetDate in d1..d2) {
                    val totalDays = ChronoUnit.DAYS.between(d1, d2).coerceAtLeast(1)
                    val offsetDays = ChronoUnit.DAYS.between(d1, targetDate)
                    val ratio = offsetDays.toDouble() / totalDays.toDouble()
                    return (id1 + (id2 - id1) * ratio).roundToInt()
                }
            }
            return 4000
        }
    }

    suspend fun markPhotoUsed(assetId: String?, path: String?) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val resolvedId = assetId ?: path?.let { onePhotoDao.getByLocalPath(it)?.id }
        if (resolvedId != null) {
            onePhotoDao.markViewed(resolvedId, now)
        }
    }

    /**
     * Copies a user-selected photo URI into app-private storage so it survives restarts & ZIP backups.
     */
    suspend fun importUserPhoto(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(userPhotoDir, "user_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            outFile.absolutePath
        }.getOrNull()
    }

    private fun obtainOneToken(): String {
        val req = Request.Builder()
            .url("https://m.wufazhuce.com/one")
            .header("User-Agent", ua)
            .build()
        val html = client.newCall(req).execute().use { resp ->
            resp.body?.string().orEmpty()
        }
        val regex = Regex("""One\.token\s*=\s*'([^']+)'""")
        return regex.find(html)?.groupValues?.getOrNull(1) ?: ""
    }

    private data class ParsedOneIssue(
        val numericId: Int,
        val issueNumber: String,
        val issueDate: String,
        val imgUrl: String,
        val pictureAuthor: String,
        val quote: String,
        val quoteAuthor: String
    )

    private fun fetchIssueById(id: Int): ParsedOneIssue? {
        return runCatching {
            val req = Request.Builder()
                .url("https://m.wufazhuce.com/one/$id")
                .header("User-Agent", ua)
                .build()
            val html = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body?.string().orEmpty()
            }
            val imgMatch = Regex("""<img[^>]*class="[^"]*item-picture-img[^"]*"[^>]*src="([^"]+)"""").find(html)
                ?: Regex("""<img[^>]*src="(https?://image\.wufazhuce\.com/[^"]+)"[^>]*alt="首页图"""").find(html)
                ?: return@runCatching null
            val imgUrl = imgMatch.groupValues[1].replace("http://", "https://").trim()

            val dayStr = Regex("""class="day"[^>]*>\s*(\d{1,2})\s*<""").find(html)?.groupValues?.get(1)
            val monthStr = Regex("""class="month"[^>]*>\s*([^<]+?)\s*<""").find(html)?.groupValues?.get(1)
            val issueDate = parseDayMonthToIso(dayStr, monthStr)
            val vol = Regex("""(VOL\.\d+)""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1) ?: "ONE #$id"
            val quote = Regex("""class="text-content"[^>]*>([\s\S]*?)<""").find(html)?.groupValues?.get(1)
                ?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            val author = Regex("""class="text-author"[^>]*>([\s\S]*?)<""").find(html)?.groupValues?.get(1)
                ?.trim().orEmpty()
            val picAuthor = Regex("""class="picture-author"[^>]*>([\s\S]*?)<""").find(html)?.groupValues?.get(1)
                ?.replace(Regex("\\s+"), " ")?.trim().orEmpty()

            ParsedOneIssue(
                numericId = id,
                issueNumber = vol,
                issueDate = issueDate,
                imgUrl = imgUrl,
                pictureAuthor = picAuthor,
                quote = quote,
                quoteAuthor = author
            )
        }.getOrNull()
    }

    private fun parseDayMonthToIso(dayStr: String?, monthYearStr: String?): String {
        val day = dayStr?.toIntOrNull() ?: return LocalDate.now().toString()
        val cleaned = monthYearStr?.trim().orEmpty()
        val parts = Regex("""([A-Za-z]{3})\.?\s+(\d{4})""").find(cleaned)
        if (parts != null) {
            val monAbbr = parts.groupValues[1].lowercase()
            val year = parts.groupValues[2].toIntOrNull() ?: LocalDate.now().year
            val month = when (monAbbr) {
                "jan" -> Month.JANUARY
                "feb" -> Month.FEBRUARY
                "mar" -> Month.MARCH
                "apr" -> Month.APRIL
                "may" -> Month.MAY
                "jun" -> Month.JUNE
                "jul" -> Month.JULY
                "aug" -> Month.AUGUST
                "sep" -> Month.SEPTEMBER
                "oct" -> Month.OCTOBER
                "nov" -> Month.NOVEMBER
                "dec" -> Month.DECEMBER
                else -> Month.JANUARY
            }
            return runCatching { LocalDate.of(year, month, day).toString() }
                .getOrElse { "$year-${"%02d".format(month.value)}-${"%02d".format(day)}" }
        }
        return LocalDate.now().toString()
    }

    private fun normalizeOneDate(raw: String): String {
        val digits = Regex("""(\d{4})\D+(\d{1,2})\D+(\d{1,2})""").find(raw)
        if (digits != null) {
            val y = digits.groupValues[1]
            val m = digits.groupValues[2].padStart(2, '0')
            val d = digits.groupValues[3].padStart(2, '0')
            return "$y-$m-$d"
        }
        return raw.trim()
    }

    private fun downloadImage(url: String, fileName: String): File? {
        return runCatching {
            val target = File(cacheDir, fileName)
            val req = Request.Builder().url(url).header("User-Agent", ua).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val bytes = resp.body?.bytes() ?: return@runCatching null
                if (bytes.size < 2048) return@runCatching null
                FileOutputStream(target).use { it.write(bytes) }
            }
            target
        }.getOrNull()
    }
}
