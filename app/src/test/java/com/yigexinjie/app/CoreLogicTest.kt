package com.yigexinjie.app

import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.network.DeepSeekClient
import com.yigexinjie.app.data.network.OnePhotoFetcher
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.data.prefs.TimeSpanFilter
import com.yigexinjie.app.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.json.JSONObject

class CoreLogicTest {

    @Test
    fun unlimitedScoresParseAndFormatCleanly() {
        assertEquals(-100000.0, Formatters.parseSignedScore("100000", EventType.KNOT)!!, 1e-6)
        assertEquals(-100000.0, Formatters.parseSignedScore("-100000", EventType.KNOT)!!, 1e-6)
        assertEquals(999999.0, Formatters.parseSignedScore("999999", EventType.JOY)!!, 1e-6)
        assertEquals(999999.0, Formatters.parseSignedScore("-999999", EventType.JOY)!!, 1e-6)

        assertEquals("-100,000", Formatters.formatScore(-100000.0))
        assertEquals("+999,999", Formatters.formatScore(999999.0))
        assertEquals("0", Formatters.formatScore(0.0))
        assertEquals("-12.5", Formatters.formatScore(-12.5))
    }

    @Test
    fun mindScoreZerosReleasedKnotsAndRespectsTimeSpan() {
        val zone = ZoneId.systemDefault()
        val nowDate = LocalDate.of(2026, 12, 19)
        val sameMonthMs = nowDate.minusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val sameYearMs = LocalDate.of(2026, 5, 10).atStartOfDay(zone).toInstant().toEpochMilli()
        val lastYearMs = LocalDate.of(2025, 11, 1).atStartOfDay(zone).toInstant().toEpochMilli()

        val events = listOf(
            sampleEvent(1, EventType.KNOT, -1000.0, false, sameMonthMs),
            sampleEvent(2, EventType.JOY, 300.0, false, sameMonthMs),
            sampleEvent(3, EventType.KNOT, -5000.0, true, sameYearMs), // released -> must count as 0!
            sampleEvent(4, EventType.JOY, 800.0, false, sameYearMs),
            sampleEvent(5, EventType.KNOT, -200.0, false, lastYearMs)
        )

        assertEquals(-100.0, Formatters.computeMindScore(Formatters.filterEventsBySpan(events, TimeSpanFilter.ALL, nowDate)), 1e-6)
        assertEquals(100.0, Formatters.computeMindScore(Formatters.filterEventsBySpan(events, TimeSpanFilter.YEAR, nowDate)), 1e-6)
        assertEquals(-700.0, Formatters.computeMindScore(Formatters.filterEventsBySpan(events, TimeSpanFilter.MONTH, nowDate)), 1e-6)
    }

    @Test
    fun dailyFadeSanitizerNeverAutoReleasesKnotsAndFadesJoyToZero() {
        val client = DeepSeekClient()
        val knot = sampleEvent(1, EventType.KNOT, -1000.0, false, 0L)
        // Even if AI proposes 0 or positive, knot MUST stay strictly negative until user marks released
        val fadedKnot = client.sanitizeFadedScore(knot, 0.0)
        assertTrue("Knot must remain negative", fadedKnot < 0.0)

        val joy = sampleEvent(2, EventType.JOY, 100.0, false, 0L)
        // Joy can fade down to 0 and never go negative or exceed currentScore
        assertEquals(0.0, client.sanitizeFadedScore(joy, -5.0), 1e-6)
        assertEquals(42.5, client.sanitizeFadedScore(joy, 42.5), 1e-6)
        assertEquals(100.0, client.sanitizeFadedScore(joy, 500.0), 1e-6)
    }

    @Test
    fun deepSeekEndpointAndJsonExtractionWork() {
        val client = DeepSeekClient()
        assertEquals("https://api.deepseek.com/v1/chat/completions", client.buildEndpoint("https://api.deepseek.com"))
        assertEquals("https://api.deepseek.com/v1/chat/completions", client.buildEndpoint("https://api.deepseek.com/v1/"))
        assertEquals("https://relay.example.com/v1/chat/completions", client.buildEndpoint("https://relay.example.com/v1/chat/completions"))

        val fenced = """
            ```json
            {"analysis": "温柔共情", "release_epilogue": "轻舟已过万重山"}
            ```
        """.trimIndent()
        val parsed = client.extractJsonObject(fenced)
        assertNotNull(parsed)
        assertEquals("轻舟已过万重山", parsed!!.getString("release_epilogue"))

        val flashPayload = client.buildRequestPayload(
            model = "deepseek-flash",
            systemPrompt = "sys",
            userPrompt = "usr",
            includeThinkingParams = true,
            reasoningEffort = "high"
        )
        assertEquals("deepseek-flash", flashPayload.getString("model"))
        assertEquals("high", flashPayload.getString("reasoning_effort"))
        assertEquals("enabled", flashPayload.getJSONObject("thinking").getString("type"))

        val offPayload = client.buildRequestPayload(
            model = "deepseek-flash",
            systemPrompt = "sys",
            userPrompt = "usr",
            includeThinkingParams = true,
            reasoningEffort = "none"
        )
        assertEquals("none", offPayload.getString("reasoning_effort"))
        assertEquals("disabled", offPayload.getJSONObject("thinking").getString("type"))
    }

    @Test
    fun deepSeekFlashTokenUsageAndPeakOffPeakCostEstimateIsAccurate() {
        val client = DeepSeekClient()
        val usageJson = JSONObject(
            """
            {
              "prompt_tokens": 1500000,
              "prompt_cache_hit_tokens": 1000000,
              "prompt_cache_miss_tokens": 500000,
              "completion_tokens": 250000,
              "completion_tokens_details": {"reasoning_tokens": 180000}
            }
            """.trimIndent()
        )
        // Saturday (Off-Peak): 1M hit * ¥0.02 + 0.5M miss * ¥1.00 + 0.25M out * ¥4.00 = ¥1.52
        val offPeakUtc = ZonedDateTime.of(2026, 12, 19, 12, 0, 0, 0, ZoneOffset.UTC)
        val offPeakUsage = client.parseUsageAndEstimateCost(usageJson, "deepseek-flash", offPeakUtc)
        assertEquals(1_000_000L, offPeakUsage.cacheHitTokens)
        assertEquals(500_000L, offPeakUsage.cacheMissTokens)
        assertEquals(250_000L, offPeakUsage.completionTokens)
        assertEquals(180_000L, offPeakUsage.reasoningTokens)
        assertEquals(1_520_000L, offPeakUsage.estimatedCostMicroCny)

        // Monday 02:00 UTC (Peak): 2x Off-Peak = ¥3.04
        val peakUtc = ZonedDateTime.of(2026, 12, 21, 2, 0, 0, 0, ZoneOffset.UTC)
        val peakUsage = client.parseUsageAndEstimateCost(usageJson, "deepseek-flash", peakUtc)
        assertEquals(3_040_000L, peakUsage.estimatedCostMicroCny)
    }

    @Test
    fun publicReleaseShipsWithoutHardcodedApiKey() {
        assertEquals("", AppSettings.DEFAULT_API_KEY)
        assertEquals("", AppSettings().apiKey)
    }

    @Test
    fun oneHistoricalDateSpanInterpolationIsMonotonicAcrossTwelveYears() {
        val id2014 = OnePhotoFetcher.estimateIdForDate(LocalDate.of(2014, 2, 4))
        val id2016 = OnePhotoFetcher.estimateIdForDate(LocalDate.of(2016, 6, 15))
        val id2018 = OnePhotoFetcher.estimateIdForDate(LocalDate.of(2018, 2, 27))
        val id2021 = OnePhotoFetcher.estimateIdForDate(LocalDate.of(2021, 8, 20))
        val id2023 = OnePhotoFetcher.estimateIdForDate(LocalDate.of(2023, 6, 7))
        val id2026 = OnePhotoFetcher.estimateIdForDate(LocalDate.of(2026, 12, 18))

        assertEquals(500, id2014)
        assertEquals(2000, id2018)
        assertEquals(4000, id2023)
        assertEquals(5351, id2026)
        assertTrue(id2014 < id2016 && id2016 < id2018 && id2018 < id2021 && id2021 < id2023 && id2023 < id2026)
    }

    private fun sampleEvent(
        id: Long,
        type: String,
        score: Double,
        released: Boolean,
        timeMs: Long
    ) = HeartEventEntity(
        id = id,
        type = type,
        title = "Event $id",
        content = "Body",
        eventTimeMillis = timeMs,
        createdAtMillis = timeMs,
        updatedAtMillis = timeMs,
        initialScore = score,
        currentScore = if (released) 0.0 else score,
        isReleased = released
    )
}
