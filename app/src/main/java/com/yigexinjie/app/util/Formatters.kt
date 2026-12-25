package com.yigexinjie.app.util

import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.prefs.TimeSpanFilter
import java.math.BigDecimal
import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val dateTimeFmt = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.CHINA)
    private val dateOnlyFmt = SimpleDateFormat("yyyy.MM.dd", Locale.CHINA)
    private val monthDayFmt = SimpleDateFormat("MM月dd日", Locale.CHINA)
    private val dayNumFmt = SimpleDateFormat("dd", Locale.CHINA)
    private val monthYearEnFmt = SimpleDateFormat("MMM. yyyy", Locale.ENGLISH)
    private val isoDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun formatDateTime(millis: Long): String = dateTimeFmt.format(Date(millis))
    fun formatDate(millis: Long): String = dateOnlyFmt.format(Date(millis))
    fun formatMonthDay(millis: Long): String = monthDayFmt.format(Date(millis))
    fun formatDayNumber(millis: Long): String = dayNumFmt.format(Date(millis))
    fun formatMonthYearEn(millis: Long): String = monthYearEnFmt.format(Date(millis))
    fun todayIsoDate(): String = LocalDate.now().format(isoDateFormatter)

    fun millisToLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    /**
     * Formats arbitrary unlimited numeric scores cleanly without scientific notation
     * or unnecessary trailing ".0".
     */
    fun formatScore(value: Double, withPlusSign: Boolean = true): String {
        if (value == 0.0 || abs(value) < 1e-9) return "0"
        val bd = BigDecimal.valueOf(value).stripTrailingZeros()
        val absBd = bd.abs()
        val numberStr = if (absBd.scale() <= 0) {
            DecimalFormat("#,##0").format(absBd.toBigInteger())
        } else {
            val scaled = absBd.setScale(minOf(2, absBd.scale()), java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros()
            DecimalFormat("#,##0.##").format(scaled)
        }
        return when {
            value > 0 -> if (withPlusSign) "+$numberStr" else numberStr
            else -> "-$numberStr"
        }
    }

    fun formatRawEditableNumber(value: Double): String {
        val absVal = abs(value)
        if (absVal < 1e-9) return "0"
        val bd = BigDecimal.valueOf(absVal).stripTrailingZeros()
        return bd.toPlainString()
    }

    /**
     * Parses user-entered arbitrary score string and enforces sign according to EventType:
     * KNOT -> negative, JOY -> positive.
     */
    fun parseSignedScore(rawInput: String, eventType: String): Double? {
        val cleaned = rawInput.trim().replace(",", "").replace("，", "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (!parsed.isFinite()) return null
        val magnitude = abs(parsed)
        if (magnitude == 0.0) return 0.0
        return if (eventType == EventType.KNOT) -magnitude else magnitude
    }

    fun poeticMoodLabel(totalScore: Double): String {
        return when {
            totalScore <= -1000 -> "深海沉潜 · 慢慢透气"
            totalScore <= -100 -> "微雨缠枝 · 轻声安放"
            totalScore < 0 -> "薄雾未散 · 温柔待己"
            abs(totalScore) < 1e-9 -> "风平镜明 · 心无挂碍"
            totalScore < 100 -> "微风拂面 · 清朗如初"
            totalScore < 1000 -> "晴空万里 · 满怀欢喜"
            else -> "繁星满天 · 炽热明媚"
        }
    }

    fun poeticEventIntensity(event: HeartEventEntity): String {
        if (event.isReleased) return "已释怀 · 轻舟已过"
        val mag = abs(event.currentScore)
        return if (event.type == EventType.KNOT) {
            when {
                mag < 1e-9 -> "轻如尘埃"
                mag < 20 -> "轻微涟漪"
                mag < 200 -> "隐隐萦怀"
                mag < 2000 -> "沉沉心事"
                else -> "刻骨心结"
            }
        } else {
            when {
                mag < 1e-9 -> "淡淡余温"
                mag < 20 -> "一缕微甜"
                mag < 200 -> "满心欢喜"
                mag < 2000 -> "明媚雀跃"
                else -> "熠熠生辉"
            }
        }
    }

    fun filterEventsBySpan(
        events: List<HeartEventEntity>,
        span: TimeSpanFilter,
        now: LocalDate = LocalDate.now()
    ): List<HeartEventEntity> {
        return when (span) {
            TimeSpanFilter.ALL -> events
            TimeSpanFilter.YEAR -> events.filter {
                val d = millisToLocalDate(it.eventTimeMillis)
                d.year == now.year
            }
            TimeSpanFilter.MONTH -> events.filter {
                val d = millisToLocalDate(it.eventTimeMillis)
                d.year == now.year && d.month == now.month
            }
        }
    }

    fun computeMindScore(events: List<HeartEventEntity>): Double {
        return events.sumOf { if (it.isReleased) 0.0 else it.currentScore }
    }

    fun sha256(text: String): String {
        if (text.isEmpty()) return ""
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun parseTags(raw: String): List<String> =
        raw.split(",", "，", " ", "#", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
}
