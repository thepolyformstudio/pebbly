package com.pebbly.app.domain.scheduleparser

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.TimeSlot
import java.util.Locale

data class RamblerParsedTask(
    val title: String,
    val dueMinuteOfDay: Int? = null,
    val timeSlot: TimeSlot = TimeSlot.MORNING,
    val effortTier: EffortTier = EffortTier.QUICK_WIN
)

object RamblerTextSplitter {

    private val splitRegex = Regex("""\s*(?:\n|;|(?:\.\s+)|(?:,\s+(?:and\s+)?)|(?:\s+\band\s+then\b\s+)|(?:\s+\balso\b\s+)|(?:\s+\band\b\s+))\s*""", RegexOption.IGNORE_CASE)

    private val fillerPrefixRegex = Regex(
        """^(?:um+|uh+|so|like|okay|ok|hey|well|and|then|also|first|next|plus|basically)\b[\s,]*""" +
            """(?:(?:i\s+)?(?:need\s+to|have\s+to|gotta|want\s+to|should|must)|remember\s+to|don'?t\s+forget\s+to|make\s+sure\s+to)?\s*""",
        RegexOption.IGNORE_CASE
    )

    private val leadingActionFillerRegex = Regex(
        """^(?:(?:i\s+)?(?:need\s+to|have\s+to|gotta|want\s+to|should|must)|remember\s+to|don'?t\s+forget\s+to|make\s+sure\s+to)\s+""",
        RegexOption.IGNORE_CASE
    )

    private val inlineTimeRegex = Regex(
        """\b(?:at|by|around|before)?\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?\b""",
        RegexOption.IGNORE_CASE
    )

    fun extractTasks(rawTranscript: String, defaultSlot: TimeSlot = TimeSlot.MORNING): List<RamblerParsedTask> {
        if (rawTranscript.isBlank()) return emptyList()

        val rawChunks = rawTranscript
            .replace("•", "\n")
            .split(splitRegex)
            .map { it.trim() }
            .filter { it.length >= 2 }

        val results = mutableListOf<RamblerParsedTask>()
        for (chunk in rawChunks) {
            var cleaned = chunk
            // Strip up to 2 rounds of filler words cleanly ("um i need to ...")
            repeat(2) {
                cleaned = cleaned.replace(fillerPrefixRegex, "").replace(leadingActionFillerRegex, "").trim()
            }
            cleaned = cleaned.trimEnd('.', ',', ';', ' ')
            if (cleaned.length < 2) continue

            val (titleWithoutTime, dueMinute) = extractInlineTime(cleaned)
            val finalTitle = titleWithoutTime.ifBlank { cleaned }
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

            val slot = when {
                dueMinute != null && dueMinute < 12 * 60 -> TimeSlot.MORNING
                dueMinute != null && dueMinute < 17 * 60 -> TimeSlot.AFTERNOON
                dueMinute != null -> TimeSlot.EVENING
                cleaned.contains("morning", ignoreCase = true) -> TimeSlot.MORNING
                cleaned.contains("afternoon", ignoreCase = true) -> TimeSlot.AFTERNOON
                cleaned.contains("evening", ignoreCase = true) || cleaned.contains("night", ignoreCase = true) -> TimeSlot.EVENING
                else -> defaultSlot
            }

            val tier = when {
                cleaned.split(Regex("\\s+")).size >= 7 ||
                    cleaned.contains("study", ignoreCase = true) ||
                    cleaned.contains("project", ignoreCase = true) ||
                    cleaned.contains("chapter", ignoreCase = true) -> EffortTier.STANDARD
                else -> EffortTier.QUICK_WIN
            }

            results += RamblerParsedTask(
                title = finalTitle,
                dueMinuteOfDay = dueMinute,
                timeSlot = slot,
                effortTier = tier
            )
        }
        return results
    }

    private fun extractInlineTime(text: String): Pair<String, Int?> {
        for (match in inlineTimeRegex.findAll(text)) {
            val rawHour = match.groupValues[1].toIntOrNull() ?: continue
            val rawMin = match.groupValues[2].toIntOrNull() ?: 0
            val amPmRaw = match.groupValues[3].lowercase(Locale.US).replace(".", "")
            val hasColon = match.groupValues[2].isNotEmpty()
            val hasPreposition = match.value.trim().lowercase(Locale.US).let {
                it.startsWith("at ") || it.startsWith("by ") || it.startsWith("around ") || it.startsWith("before ")
            }
            // Require either AM/PM, HH:MM format, or time preposition to avoid mistaking counts ("2 chapters") for 2:00
            if (amPmRaw.isEmpty() && !hasColon && !hasPreposition) continue
            if (rawMin !in 0..59) continue

            val hour24 = when {
                amPmRaw == "pm" && rawHour in 1..11 -> rawHour + 12
                amPmRaw == "pm" && rawHour == 12 -> 12
                amPmRaw == "am" && rawHour == 12 -> 0
                amPmRaw == "am" && rawHour in 1..11 -> rawHour
                !amPmRaw.isNotEmpty() && rawHour in 0..23 -> rawHour
                else -> continue
            }

            val stripped = (text.removeRange(match.range))
                .replace(Regex("""\s{2,}"""), " ")
                .trim(' ', ',', '-', ':')
            return stripped to (hour24 * 60 + rawMin)
        }
        return text to null
    }
}
