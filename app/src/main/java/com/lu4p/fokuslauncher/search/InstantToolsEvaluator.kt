package com.lu4p.fokuslauncher.search

import com.lu4p.fokuslauncher.search.tools.CalculatorUtils
import com.lu4p.fokuslauncher.search.tools.UnitConverterUtils
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object InstantToolsEvaluator {

    private val hexColorRegex = Regex("""^#([0-9a-fA-F]{6})$""")
    private val rgbColorRegex =
        Regex("""^rgb\s*\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})\s*\)$""", RegexOption.IGNORE_CASE)

    private val alarmRegex =
        Regex("""^(?:alarm|set alarm)\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm)?$""", RegexOption.IGNORE_CASE)
    private val timerRegex =
        Regex("""^(?:timer|set timer)\s+(\d+)\s*(s|sec|secs|second|seconds|m|min|mins|minute|minutes|h|hr|hrs|hour|hours)$""", RegexOption.IGNORE_CASE)

    private val daysFromTodayRegex =
        Regex("""^(\d+)\s+days?\s+(from\s+today|ago)$""", RegexOption.IGNORE_CASE)
    private val todayOffsetRegex =
        Regex("""^today\s*([+-])\s*(\d+)\s*(day|days|week|weeks|month|months|year|years)$""", RegexOption.IGNORE_CASE)

    private val urlDomainRegex =
        Regex("""^(?:https?://)?(?:[a-zA-Z0-9-]+\.)+[a-zA-Z]{2,}(?:/[^\s]*)?$""")

    fun evaluate(query: String): InstantToolResult? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null

        // 1. Color visualizer (#RRGGBB or rgb(r,g,b))
        parseColor(trimmed)?.let { return it }

        // 2. Alarm / Timer
        parseAlarm(trimmed)?.let { return it }
        parseTimer(trimmed)?.let { return it }

        // 3. Date / Time
        parseDateTool(trimmed)?.let { return it }

        // 4. Unit Converter
        UnitConverterUtils.convertQuery(trimmed)?.let { converted ->
            return InstantToolResult.UnitConversion(
                title = converted,
                subtitle = "Unit Converter · $trimmed",
            )
        }

        // 5. Calculator
        if (CalculatorUtils.isMathExpression(trimmed)) {
            CalculatorUtils.evaluateExpression(trimmed)?.let { result ->
                return InstantToolResult.Calculator(
                    expression = trimmed,
                    title = result,
                )
            }
        }

        return null
    }

    fun detectWebsiteUrl(query: String): String? {
        val trimmed = query.trim()
        if (trimmed.contains(' ') || trimmed.length < 4) return null
        if (!urlDomainRegex.matches(trimmed)) return null
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun parseColor(trimmed: String): InstantToolResult.ColorPreview? {
        hexColorRegex.matchEntire(trimmed)?.let { match ->
            val hex = match.groupValues[1].uppercase(Locale.ROOT)
            val rgb = hex.toIntOrNull(16) ?: return null
            val argb = 0xFF000000.toInt() or rgb
            val r = (rgb shr 16) and 0xFF
            val g = (rgb shr 8) and 0xFF
            val b = rgb and 0xFF
            return InstantToolResult.ColorPreview(
                argb = argb,
                title = "#$hex",
                subtitle = "rgb($r, $g, $b)",
            )
        }
        rgbColorRegex.matchEntire(trimmed)?.let { match ->
            val r = match.groupValues[1].toIntOrNull() ?: return null
            val g = match.groupValues[2].toIntOrNull() ?: return null
            val b = match.groupValues[3].toIntOrNull() ?: return null
            if (r !in 0..255 || g !in 0..255 || b !in 0..255) return null
            val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            val hex = "#%02X%02X%02X".format(Locale.ROOT, r, g, b)
            return InstantToolResult.ColorPreview(
                argb = argb,
                title = hex,
                subtitle = "rgb($r, $g, $b)",
            )
        }
        return null
    }

    private fun parseAlarm(trimmed: String): InstantToolResult.AlarmAction? {
        val match = alarmRegex.matchEntire(trimmed) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val amPm = match.groupValues[3].lowercase(Locale.ROOT)
        if (minute !in 0..59) return null
        when (amPm) {
            "am" -> {
                if (hour !in 1..12) return null
                if (hour == 12) hour = 0
            }
            "pm" -> {
                if (hour !in 1..12) return null
                if (hour != 12) hour += 12
            }
            else -> if (hour !in 0..23) return null
        }
        val formatted = LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern("h:mm a"))
        return InstantToolResult.AlarmAction(
            hour = hour,
            minute = minute,
            title = "Set alarm for $formatted",
        )
    }

    private fun parseTimer(trimmed: String): InstantToolResult.TimerAction? {
        val match = timerRegex.matchEntire(trimmed) ?: return null
        val amount = match.groupValues[1].toIntOrNull() ?: return null
        if (amount <= 0) return null
        val unit = match.groupValues[2].lowercase(Locale.ROOT)
        val seconds =
            when {
                unit.startsWith("s") -> amount
                unit.startsWith("m") -> amount * 60
                unit.startsWith("h") -> amount * 3600
                else -> return null
            }
        return InstantToolResult.TimerAction(
            durationSeconds = seconds,
            title = "Start $amount $unit timer",
        )
    }

    private fun parseDateTool(trimmed: String): InstantToolResult.DateTime? {
        val lower = trimmed.lowercase(Locale.ROOT)
        val dateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")
        if (lower == "today" || lower == "date") {
            return InstantToolResult.DateTime(
                title = LocalDate.now().format(dateFormatter),
                subtitle = "Today's date",
            )
        }
        if (lower == "now" || lower == "time") {
            val now = LocalDateTime.now()
            return InstantToolResult.DateTime(
                title = now.format(DateTimeFormatter.ofPattern("h:mm a")),
                subtitle = now.toLocalDate().format(dateFormatter),
            )
        }
        daysFromTodayRegex.matchEntire(trimmed)?.let { match ->
            val days = match.groupValues[1].toLongOrNull() ?: return null
            val isAgo = match.groupValues[2].equals("ago", ignoreCase = true)
            val target = if (isAgo) LocalDate.now().minusDays(days) else LocalDate.now().plusDays(days)
            return InstantToolResult.DateTime(
                title = target.format(dateFormatter),
                subtitle = if (isAgo) "$days days ago" else "$days days from today",
            )
        }
        todayOffsetRegex.matchEntire(trimmed)?.let { match ->
            val sign = if (match.groupValues[1] == "-") -1L else 1L
            val amount = (match.groupValues[2].toLongOrNull() ?: return null) * sign
            val unit = match.groupValues[3].lowercase(Locale.ROOT)
            val today = LocalDate.now()
            val target =
                when {
                    unit.startsWith("day") -> today.plusDays(amount)
                    unit.startsWith("week") -> today.plusWeeks(amount)
                    unit.startsWith("month") -> today.plusMonths(amount)
                    unit.startsWith("year") -> today.plusYears(amount)
                    else -> return null
                }
            val diff = ChronoUnit.DAYS.between(today, target)
            return InstantToolResult.DateTime(
                title = target.format(dateFormatter),
                subtitle = "$diff days from today",
            )
        }
        return null
    }
}
