package com.pebbly.app.domain.scheduleparser

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TimeSlot
import kotlin.math.abs

data class OcrTextElement(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
}

data class ParsedScheduleItem(
    val title: String,
    val effortTier: EffortTier,
    val category: TaskCategory,
    val requiredEnergy: EnergyLevel,
    val timeSlot: TimeSlot,
    val dueMinuteOfDay: Int?,
    val isOutdoor: Boolean,
    val dayLabel: String = "Daily",
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
)

class ScheduleTextParser {

    private val rangeTimeRegex = Regex(
        """(\d{1,2})(?::(\d{2}))?\s*(AM|PM|am|pm)?\s*[–—\-/]\s*(\d{1,2})(?::(\d{2}))?\s*(AM|PM|am|pm)?"""
    )
    private val singleTimeRegex = Regex("""\b(\d{1,2}):(\d{2})\s*(AM|PM|am|pm)?\b|\b(\d{1,2})\s*(AM|PM|am|pm)\b""")

    private val dayMap = listOf(
        "Monday" to 1,
        "Tuesday" to 2,
        "Wednesday" to 3,
        "Thursday" to 4,
        "Friday" to 5,
        "Saturday" to 6,
        "Sunday" to 7
    )

    fun parsePages(pages: List<List<OcrTextElement>>): List<ParsedScheduleItem> {
        val allResults = mutableListOf<ParsedScheduleItem>()
        for (elements in pages) {
            if (elements.size < 3) continue
            val tableParsed = tryParseWeeklyTable(elements)
            if (tableParsed.isNotEmpty()) {
                allResults += tableParsed
            } else {
                val fallbackText = elements.sortedWith(compareBy({ it.top }, { it.left }))
                    .joinToString("\n") { it.text }
                allResults += parse(fallbackText)
            }
        }
        return deduplicateItems(allResults)
    }

    fun parse(rawOcrText: String): List<ParsedScheduleItem> {
        val items = rawOcrText
            .lineSequence()
            .map { it.trim() }
            .filter { it.length >= 3 }
            .filterNot { isHeaderNoise(it) }
            .map { line ->
                parseLine(
                    line = line,
                    dayLabel = "Daily",
                    daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                    inheritedDueMinute = null
                )
            }
            .filter { it.title.length >= 3 }
            .toList()
        return deduplicateItems(items)
    }

    private fun tryParseWeeklyTable(elements: List<OcrTextElement>): List<ParsedScheduleItem> {
        val dayHeaders = dayMap.mapNotNull { (dayName, dayNum) ->
            val match = elements.firstOrNull { el ->
                el.text.trim().equals(dayName, ignoreCase = true)
            }
            match?.let { Triple(dayName, dayNum, it) }
        }
        if (dayHeaders.size < 2) return emptyList()

        val sortedHeaders = dayHeaders.sortedBy { it.third.centerX }
        val headerBottom = sortedHeaders.maxOf { it.third.bottom }
        val firstDayLeft = sortedHeaders.first().third.left

        // Merge pure time-slot fragments on the same Y-line (ignoring wide cell text like "School (7:00 - 11:30 AM)")
        val rawTimeFragments = elements.filter { el ->
            el.top >= headerBottom - 10 &&
                el.centerX < firstDayLeft - 8 &&
                isPureTimeFragment(el.text)
        }.sortedWith(compareBy({ it.centerY }, { it.left }))

        val mergedTimeRows = mutableListOf<OcrTextElement>()
        for (frag in rawTimeFragments) {
            val last = mergedTimeRows.lastOrNull()
            if (last != null && abs(frag.centerY - last.centerY) <= ((last.bottom - last.top).coerceAtLeast(16) * 1.4)) {
                mergedTimeRows[mergedTimeRows.lastIndex] = OcrTextElement(
                    text = "${last.text} ${frag.text}".replace(Regex("""\s+"""), " ").trim(),
                    left = minOf(last.left, frag.left),
                    top = minOf(last.top, frag.top),
                    right = maxOf(last.right, frag.right),
                    bottom = maxOf(last.bottom, frag.bottom)
                )
            } else {
                mergedTimeRows += frag
            }
        }

        val timeElements = mergedTimeRows.filter { extractStartMinute(it.text, requireMeridiem = false) != null }
        if (timeElements.isEmpty()) return emptyList()

        val timeColumnRight = timeElements.maxOf { it.right } + 2
        val columnBounds = sortedHeaders.mapIndexed { index, (dayName, dayNum, headerEl) ->
            val minX = if (index == 0) {
                timeColumnRight
            } else {
                (sortedHeaders[index - 1].third.centerX + headerEl.centerX) / 2
            }
            val maxX = if (index == sortedHeaders.lastIndex) {
                Int.MAX_VALUE
            } else {
                (headerEl.centerX + sortedHeaders[index + 1].third.centerX) / 2
            }
            ColumnBound(dayName, dayNum, minX, maxX)
        }

        val rowBands = timeElements.mapIndexed { idx, timeEl ->
            val minY = if (idx == 0) headerBottom - 4 else (timeElements[idx - 1].bottom + timeEl.top) / 2
            val maxY = if (idx == timeElements.lastIndex) Int.MAX_VALUE else (timeEl.bottom + timeElements[idx + 1].top) / 2
            val startMin = extractStartMinute(timeEl.text, requireMeridiem = false)
            Triple(startMin, minY, maxY)
        }

        val results = mutableListOf<ParsedScheduleItem>()
        for ((rowStartMinute, minY, maxY) in rowBands) {
            for (col in columnBounds) {
                val cellLines = elements.filter { el ->
                    el.centerY in minY until maxY &&
                        el.centerX in col.minX until col.maxX &&
                        !isHeaderNoise(el.text.trim())
                }.sortedWith(compareBy({ it.top }, { it.left }))

                if (cellLines.isEmpty()) continue
                val cellText = cellLines.joinToString(" ") { it.text.trim() }
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                if (cellText.length < 3) continue
                if (cellText.contains("included in self-study", ignoreCase = true)) continue

                val explicitCellTime = extractStartMinute(cellText, requireMeridiem = true)
                val effectiveTime = explicitCellTime ?: rowStartMinute
                results += parseLine(
                    line = cellText,
                    dayLabel = col.dayName.take(3),
                    daysOfWeek = setOf(col.dayNum),
                    inheritedDueMinute = effectiveTime
                )
            }
        }
        return results
    }

    private fun parseLine(
        line: String,
        dayLabel: String,
        daysOfWeek: Set<Int>,
        inheritedDueMinute: Int?
    ): ParsedScheduleItem {
        val effectiveTime = inheritedDueMinute ?: extractStartMinute(line, requireMeridiem = false)
        val stripped = stripLeadingTime(line)
            .replace(Regex("""^[•\-*–—:|]+\s*"""), "")
            .trim()
            .ifBlank { line.trim() }

        val lower = stripped.lowercase()
        val category = inferCategory(lower)
        val tier = inferEffortTier(lower)
        val energy = when (tier) {
            EffortTier.QUICK_WIN -> EnergyLevel.LOW
            EffortTier.STANDARD -> EnergyLevel.MEDIUM
            EffortTier.BOSS -> EnergyLevel.DEEP_FOCUS
        }
        val slot = inferTimeSlot(effectiveTime, lower)
        val outdoor = listOf("walk", "run", "jog", "park", "outdoor", "bike", "garden", "errand", "sports")
            .any { lower.contains(it) }

        return ParsedScheduleItem(
            title = stripped,
            effortTier = tier,
            category = category,
            requiredEnergy = energy,
            timeSlot = slot,
            dueMinuteOfDay = effectiveTime,
            isOutdoor = outdoor,
            dayLabel = dayLabel,
            daysOfWeek = daysOfWeek
        )
    }

    internal fun extractStartMinute(text: String, requireMeridiem: Boolean = false): Int? {
        val rangeMatch = rangeTimeRegex.find(text)
        if (rangeMatch != null) {
            val h1 = rangeMatch.groupValues[1].toIntOrNull() ?: return null
            val m1 = rangeMatch.groupValues[2].toIntOrNull() ?: 0
            val mer1 = rangeMatch.groupValues[3].uppercase()
            val h2 = rangeMatch.groupValues[4].toIntOrNull()
            val mer2 = rangeMatch.groupValues[6].uppercase()

            val effectiveMer = when {
                mer1.isNotEmpty() -> mer1
                mer2 == "PM" && h1 == 12 -> "PM"
                mer2 == "PM" && h2 != null && h1 <= h2 -> "PM"
                mer2 == "PM" && h2 != null && h1 > h2 && h1 in 6..11 -> "AM"
                mer2 == "AM" -> "AM"
                else -> ""
            }
            if (requireMeridiem && effectiveMer.isEmpty()) return null
            return toMinutes(h1, m1, effectiveMer)
        }

        val single = singleTimeRegex.find(text) ?: return null
        val hour = (single.groupValues[1].ifEmpty { single.groupValues[4] }).toIntOrNull() ?: return null
        val minute = single.groupValues[2].toIntOrNull() ?: 0
        val mer = (single.groupValues[3].ifEmpty { single.groupValues[5] }).uppercase()
        if (requireMeridiem && mer.isEmpty()) return null
        if (mer.isEmpty() && !text.contains(":")) return null
        return toMinutes(hour, minute, mer)
    }

    private fun toMinutes(hourRaw: Int, minute: Int, meridiem: String): Int? {
        if (minute !in 0..59) return null
        val hour24 = when {
            meridiem == "PM" && hourRaw in 1..11 -> hourRaw + 12
            meridiem == "AM" && hourRaw == 12 -> 0
            meridiem == "AM" && hourRaw in 1..11 -> hourRaw
            meridiem == "PM" && hourRaw == 12 -> 12
            meridiem.isEmpty() && hourRaw in 0..23 -> hourRaw
            else -> return null
        }
        return hour24 * 60 + minute
    }

    private fun stripLeadingTime(text: String): String {
        val trimmed = text.trim()
        val rangeMatch = rangeTimeRegex.find(trimmed)
        if (rangeMatch != null && rangeMatch.range.first <= 2) {
            return trimmed.removeRange(rangeMatch.range).trim()
        }
        val singleMatch = singleTimeRegex.find(trimmed)
        if (singleMatch != null && singleMatch.range.first <= 2) {
            return trimmed.removeRange(singleMatch.range).trim()
        }
        return trimmed
    }

    private fun deduplicateItems(items: List<ParsedScheduleItem>): List<ParsedScheduleItem> {
        val grouped = linkedMapOf<String, MutableList<ParsedScheduleItem>>()
        for (item in items) {
            val key = "${item.title.lowercase()}_${item.dueMinuteOfDay}"
            grouped.getOrPut(key) { mutableListOf() }.add(item)
        }
        return grouped.values.map { group ->
            val mergedDays = group.flatMap { it.daysOfWeek }.toSet()
            val label = when {
                mergedDays == setOf(1, 2, 3, 4, 5) -> "Mon–Fri"
                mergedDays == setOf(6, 7) -> "Sat–Sun"
                mergedDays == setOf(1, 2, 3, 4, 5, 6, 7) -> "Daily"
                else -> group.map { it.dayLabel }.distinct().joinToString(", ")
            }
            group.first().copy(dayLabel = label, daysOfWeek = mergedDays)
        }
    }

    private fun inferCategory(lower: String): TaskCategory = when {
        listOf("gym", "yoga", "walk", "run", "jog", "workout", "stretch", "water", "meds", "cardio", "wake up", "breakfast", "sports")
            .any { lower.contains(it) } -> TaskCategory.HEALTH
        listOf("read", "nap", "tea", "journal", "rest", "relax", "sleep", "movie", "dinner", "lunch", "recharge", "wind down", "books closed", "snack")
            .any { lower.contains(it) } -> TaskCategory.REST
        else -> TaskCategory.WORK_STUDY
    }

    private fun inferEffortTier(lower: String): EffortTier = when {
        listOf("project", "exam", "lab", "presentation", "deck", "essay", "deep", "school", "tuition", "self-study", "problem-solving", "practical")
            .any { lower.contains(it) } -> EffortTier.BOSS
        listOf("water", "email", "stretch", "meds", "vitamins", "quick", "tea", "wake up", "snack", "wind down", "pack", "sleep", "breakfast", "lunch", "dinner")
            .any { lower.contains(it) } -> EffortTier.QUICK_WIN
        else -> EffortTier.STANDARD
    }

    private fun inferTimeSlot(dueMinute: Int?, lower: String): TimeSlot {
        if (dueMinute != null) {
            return when {
                dueMinute < 12 * 60 -> TimeSlot.MORNING
                dueMinute < 17 * 60 -> TimeSlot.AFTERNOON
                else -> TimeSlot.EVENING
            }
        }
        return when {
            lower.contains("morning") -> TimeSlot.MORNING
            lower.contains("evening") || lower.contains("night") -> TimeSlot.EVENING
            else -> TimeSlot.AFTERNOON
        }
    }

    private fun isPureTimeFragment(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || !trimmed.any { it.isDigit() }) return false
        return trimmed.matches(Regex("""^[\d:\s/\-–—AMPamp.]+$"""))
    }

    private fun isHeaderNoise(line: String): Boolean {
        val lower = line.lowercase()
        return lower in setOf(
            "schedule", "timetable", "time slot",
            "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"
        ) || lower.contains("master weekly") ||
            lower.startsWith("1. weekday schedule") ||
            lower.startsWith("2. weekend schedule")
    }

    private data class ColumnBound(
        val dayName: String,
        val dayNum: Int,
        val minX: Int,
        val maxX: Int
    )
}
