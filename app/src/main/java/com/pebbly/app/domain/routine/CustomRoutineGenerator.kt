package com.pebbly.app.domain.routine

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TimeSlot
import java.util.UUID

class CustomRoutineGenerator {

    companion object {
        private const val MINUTES_IN_DAY = 24 * 60
        private const val MAX_QUICK_WINS_PER_DAY = 4
        private const val MAX_BOSS_PER_DAY = 2
    }

    fun generateMondaySeed(profile: UserRoutineProfile): GeneratedRoutinePack {
        val result = buildDayBlocks(
            profile = profile,
            daySample = 1,
            targetDays = setOf(1),
            weekOfMonthFilter = emptySet(),
            isOffDay = false
        )
        return GeneratedRoutinePack(blocks = result.blocks, capacityNotes = result.notes)
    }

    fun generateSaturdayOffSeed(profile: UserRoutineProfile): GeneratedRoutinePack {
        if (profile.saturdayRule.offWeeksOfMonth.isEmpty()) {
            return GeneratedRoutinePack(emptyList(), emptyList())
        }
        val result = buildDayBlocks(
            profile = profile,
            daySample = 6,
            targetDays = setOf(6),
            weekOfMonthFilter = profile.saturdayRule.offWeeksOfMonth,
            isOffDay = true
        )
        return GeneratedRoutinePack(blocks = result.blocks, capacityNotes = result.notes)
    }

    fun generateSundaySeed(profile: UserRoutineProfile): GeneratedRoutinePack {
        val result = buildDayBlocks(
            profile = profile,
            daySample = 7,
            targetDays = setOf(7),
            weekOfMonthFilter = emptySet(),
            isOffDay = true
        )
        return GeneratedRoutinePack(blocks = result.blocks, capacityNotes = result.notes)
    }

    fun generate(profile: UserRoutineProfile): GeneratedRoutinePack {
        val weekdaySeed = buildDayBlocks(profile, daySample = 1, targetDays = setOf(1, 2, 3, 4, 5), weekOfMonthFilter = emptySet(), isOffDay = false)
        val workingSatBlocks = if (profile.saturdayRule.workingWeeksOfMonth.isNotEmpty()) {
            buildDayBlocks(profile, daySample = 6, targetDays = setOf(6), weekOfMonthFilter = profile.saturdayRule.workingWeeksOfMonth, isOffDay = false).blocks
        } else emptyList()
        val offSatBlocks = generateSaturdayOffSeed(profile)
        val sundaySeed = generateSundaySeed(profile)

        val merged = mergeIdenticalBlocks(
            weekdaySeed.blocks + workingSatBlocks + offSatBlocks.blocks + sundaySeed.blocks
        )
        val notes = (weekdaySeed.notes + offSatBlocks.capacityNotes + sundaySeed.capacityNotes).distinct()
        return GeneratedRoutinePack(blocks = merged, capacityNotes = notes)
    }

    private fun buildDayBlocks(
        profile: UserRoutineProfile,
        daySample: Int,
        targetDays: Set<Int>,
        weekOfMonthFilter: Set<Int>,
        isOffDay: Boolean
    ): DayPlanResult {
        val activeSpan = circularSpan(profile.wakeMinute, profile.bedMinute).coerceIn(180, 1320)
        val blockedIntervals = mutableListOf<IntRange>()

        profile.noRoutineWindows
            .filter { daySample in it.daysOfWeek }
            .forEach { win ->
                toRelativeRange(profile.wakeMinute, activeSpan, win.startMinute, win.endMinute)
                    ?.let { blockedIntervals += it }
            }

        val coreActiveToday = profile.hasCoreCommitment && !isOffDay && daySample in profile.coreDays
        val coreRelRange = if (coreActiveToday) {
            toRelativeRange(profile.wakeMinute, activeSpan, profile.coreStartMinute, profile.coreEndMinute)
        } else null
        coreRelRange?.let { blockedIntervals += it }

        val placed = mutableListOf<PlacedCandidate>()
        var quickCount = 0
        var bossCount = 0
        val notesList = mutableListOf<String>()
        val dayName = when (daySample) {
            1 -> "Monday"
            6 -> if (isOffDay) "Off-Saturday" else "Working Saturday"
            else -> "Sunday"
        }

        fun tryPlace(
            title: String,
            notes: String = "",
            preferredOffset: Int,
            duration: Int,
            tier: EffortTier,
            category: TaskCategory,
            isOutdoor: Boolean,
            alertsEnabled: Boolean,
            isLifestyleAnchor: Boolean,
            allowInCoreWindow: Boolean = false
        ): Boolean {
            if (placed.size >= profile.pacing.maxBlocksPerDay) return false
            if (tier == EffortTier.QUICK_WIN && quickCount >= MAX_QUICK_WINS_PER_DAY) return false
            if (tier == EffortTier.BOSS && bossCount >= MAX_BOSS_PER_DAY) return false

            val protectedForThis = if (allowInCoreWindow) {
                profile.noRoutineWindows
                    .filter { daySample in it.daysOfWeek }
                    .mapNotNull { toRelativeRange(profile.wakeMinute, activeSpan, it.startMinute, it.endMinute) }
            } else {
                blockedIntervals
            }

            val occupied = placed.map { it.offset until (it.offset + it.duration) } + protectedForThis
            val chosenOffset = findNearestFreeOffset(
                preferred = preferredOffset.coerceIn(0, (activeSpan - duration).coerceAtLeast(0)),
                duration = duration,
                maxSpan = activeSpan,
                occupied = occupied
            ) ?: return false

            placed += PlacedCandidate(
                offset = chosenOffset,
                duration = duration,
                title = title,
                notes = notes,
                tier = tier,
                category = category,
                isOutdoor = isOutdoor,
                alertsEnabled = alertsEnabled,
                isLifestyleAnchor = isLifestyleAnchor
            )
            if (tier == EffortTier.QUICK_WIN) quickCount++
            if (tier == EffortTier.BOSS) bossCount++
            return true
        }

        // 1. Morning anchor
        tryPlace(
            title = if (isOffDay) "Slow wake-up & relaxed breakfast" else "Wake up, hydrate & freshen up",
            preferredOffset = if (isOffDay) 30 else 0,
            duration = 30,
            tier = EffortTier.QUICK_WIN,
            category = TaskCategory.HEALTH,
            isOutdoor = false,
            alertsEnabled = false,
            isLifestyleAnchor = true
        )

        // 2. Core Commitment block
        if (coreRelRange != null) {
            val coreDuration = (coreRelRange.last - coreRelRange.first + 1).coerceIn(30, 360)
            val coreNotes = when (profile.role) {
                UserRole.STUDENT -> "• Attend classes & note key doubts"
                UserRole.PROFESSIONAL -> "• Morning standup & core deliverables\n• Clear priority inbox"
                else -> ""
            }
            val corePlaced = tryPlace(
                title = profile.coreLabel.ifBlank { if (profile.role == UserRole.STUDENT) "School / Classes" else "Work Block" },
                notes = coreNotes,
                preferredOffset = coreRelRange.first,
                duration = 60.coerceAtMost(coreDuration),
                tier = EffortTier.BOSS,
                category = TaskCategory.WORK_STUDY,
                isOutdoor = false,
                alertsEnabled = true,
                isLifestyleAnchor = false,
                allowInCoreWindow = true
            )
            if (!corePlaced) {
                notesList += "$dayName: Core commitment overlapped a No-Routine window, so it was skipped."
            }
        }

        // 3. Peak focus block
        val focusOffset = when (profile.peakFocusWindow) {
            TimeSlot.MORNING -> 60
            TimeSlot.AFTERNOON -> (activeSpan * 0.45).toInt()
            TimeSlot.EVENING -> (activeSpan * 0.72).toInt()
        }
        val (focusTitle, focusNotes) = primaryFocusTitleAndNotes(profile, isOffDay)
        val focusTier = if (profile.role == UserRole.RESET_MODE || profile.pacing == RoutinePacing.GENTLE) {
            EffortTier.STANDARD
        } else {
            EffortTier.BOSS
        }
        val focusPlaced = tryPlace(
            title = focusTitle,
            notes = focusNotes,
            preferredOffset = focusOffset,
            duration = 60,
            tier = focusTier,
            category = if (FocusPillar.CREATIVE_PROJECTS in profile.focusPillars && FocusPillar.STUDY_EXAMS !in profile.focusPillars) {
                TaskCategory.REST
            } else {
                TaskCategory.WORK_STUDY
            },
            isOutdoor = false,
            alertsEnabled = true,
            isLifestyleAnchor = false
        )

        // 4. Health / Movement pillar
        if (FocusPillar.HEALTH_MOVEMENT in profile.focusPillars || profile.pacing != RoutinePacing.GENTLE) {
            tryPlace(
                title = if (profile.role == UserRole.RESET_MODE) "10-min fresh air walk" else "Movement / outdoor walk (30m)",
                preferredOffset = (activeSpan * 0.58).toInt(),
                duration = 30,
                tier = if (profile.role == UserRole.RESET_MODE) EffortTier.QUICK_WIN else EffortTier.STANDARD,
                category = TaskCategory.HEALTH,
                isOutdoor = true,
                alertsEnabled = true,
                isLifestyleAnchor = false
            )
        }

        // 5. Secondary pillar
        if (profile.pacing != RoutinePacing.GENTLE) {
            val secondary = secondaryPillarTask(profile, isOffDay)
            if (secondary != null) {
                tryPlace(
                    title = secondary.first,
                    preferredOffset = (activeSpan * 0.80).toInt(),
                    duration = 45,
                    tier = secondary.second,
                    category = secondary.third,
                    isOutdoor = false,
                    alertsEnabled = false,
                    isLifestyleAnchor = false
                )
            }
        }

        // 6. Structured midday recharge / lunch
        if (profile.pacing == RoutinePacing.STRUCTURED || isOffDay) {
            tryPlace(
                title = if (isOffDay) "Guilt-free afternoon recharge (2h)" else "Midday reset & nourishing meal",
                preferredOffset = (activeSpan * 0.40).toInt(),
                duration = 30,
                tier = EffortTier.QUICK_WIN,
                category = TaskCategory.REST,
                isOutdoor = false,
                alertsEnabled = false,
                isLifestyleAnchor = true
            )
        }

        // 7. Evening / Bedtime wind-down anchor
        if (FocusPillar.SLEEP_WIND_DOWN in profile.focusPillars || profile.pacing != RoutinePacing.GENTLE) {
            tryPlace(
                title = if (profile.role == UserRole.STUDENT) "Books closed & pack tomorrow's bag" else "Twilight wind-down & screen off",
                preferredOffset = (activeSpan - 45).coerceAtLeast(0),
                duration = 30,
                tier = EffortTier.QUICK_WIN,
                category = TaskCategory.REST,
                isOutdoor = false,
                alertsEnabled = false,
                isLifestyleAnchor = true
            )
        }

        if (!focusPlaced) {
            notesList += "$dayName: Tight schedule outside protected No-Routine windows—only anchor blocks fit."
        } else if (placed.size < 2) {
            notesList += "$dayName: Limited free time outside No-Routine windows—placed ${placed.size} block."
        }

        val blocks = placed.sortedBy { it.offset }.map { p ->
            val absMinute = (profile.wakeMinute + p.offset) % MINUTES_IN_DAY
            val slot = when {
                absMinute < 12 * 60 -> TimeSlot.MORNING
                absMinute < 17 * 60 -> TimeSlot.AFTERNOON
                else -> TimeSlot.EVENING
            }
            val energy = when (p.tier) {
                EffortTier.QUICK_WIN -> EnergyLevel.LOW
                EffortTier.STANDARD -> EnergyLevel.MEDIUM
                EffortTier.BOSS -> EnergyLevel.DEEP_FOCUS
            }
            GeneratedRoutineBlock(
                id = UUID.randomUUID().toString(),
                title = p.title,
                notes = p.notes,
                effortTier = p.tier,
                category = p.category,
                requiredEnergy = energy,
                timeSlot = slot,
                dueMinuteOfDay = absMinute,
                durationMinutes = p.duration,
                isOutdoor = p.isOutdoor,
                alertsEnabled = p.alertsEnabled,
                daysOfWeek = targetDays,
                weekOfMonthFilter = weekOfMonthFilter,
                isLifestyleAnchor = p.isLifestyleAnchor
            )
        }

        return DayPlanResult(blocks = blocks, notes = notesList)
    }

    private fun primaryFocusTitleAndNotes(profile: UserRoutineProfile, isOffDay: Boolean): Pair<String, String> {
        return when {
            FocusPillar.STUDY_EXAMS in profile.focusPillars ->
                if (isOffDay) {
                    "Weekend revision & practice (1h)" to "• Review weekly tuition notes\n• Solve practice problems"
                } else {
                    "Focused self-study block" to "• Science (45m)\n• Maths practice (45m)"
                }
            FocusPillar.DEEP_WORK in profile.focusPillars ->
                if (isOffDay) {
                    "Personal growth / reading (45m)" to ""
                } else {
                    "Deep work sprint (top priority)" to "• Tackle highest-impact deliverable\n• Wrap up notes & next actions"
                }
            FocusPillar.CREATIVE_PROJECTS in profile.focusPillars ->
                "Creative project session" to "• Draft / build without notifications"
            FocusPillar.HOME_ADMIN in profile.focusPillars ->
                "Home reset & life admin" to "• Bills, errands & tidy up"
            else -> "Gentle 25m focus session" to ""
        }
    }

    private fun secondaryPillarTask(
        profile: UserRoutineProfile,
        isOffDay: Boolean
    ): Triple<String, EffortTier, TaskCategory>? {
        return when {
            FocusPillar.CREATIVE_PROJECTS in profile.focusPillars &&
                FocusPillar.STUDY_EXAMS in profile.focusPillars ->
                Triple("Creative hobby / reading break", EffortTier.STANDARD, TaskCategory.REST)
            FocusPillar.HOME_ADMIN in profile.focusPillars ->
                Triple(
                    if (isOffDay) "Weekly tidy & reset" else "15m desk & inbox reset",
                    EffortTier.QUICK_WIN,
                    TaskCategory.WORK_STUDY
                )
            FocusPillar.STUDY_EXAMS in profile.focusPillars && !isOffDay ->
                Triple("Light homework & revision", EffortTier.STANDARD, TaskCategory.WORK_STUDY)
            else -> null
        }
    }

    private fun mergeIdenticalBlocks(blocks: List<GeneratedRoutineBlock>): List<GeneratedRoutineBlock> {
        val grouped = linkedMapOf<String, MutableList<GeneratedRoutineBlock>>()
        for (block in blocks) {
            val key = "${block.title}_${block.notes}_${block.dueMinuteOfDay}_${block.weekOfMonthFilter}"
            grouped.getOrPut(key) { mutableListOf() }.add(block)
        }
        return grouped.values.map { group ->
            val combinedDays = group.flatMap { it.daysOfWeek }.toSet()
            group.first().copy(daysOfWeek = combinedDays)
        }.sortedWith(compareBy({ it.dueMinuteOfDay }, { it.title }))
    }

    private fun circularSpan(startMin: Int, endMin: Int): Int {
        val diff = (endMin - startMin + MINUTES_IN_DAY) % MINUTES_IN_DAY
        return if (diff == 0) 16 * 60 else diff
    }

    private fun toRelativeRange(
        wakeMin: Int,
        activeSpan: Int,
        startMin: Int,
        endMin: Int
    ): IntRange? {
        val relStart = (startMin - wakeMin + MINUTES_IN_DAY) % MINUTES_IN_DAY
        val duration = circularSpan(startMin, endMin)
        val relEnd = relStart + duration
        if (relStart >= activeSpan) return null
        val clampedEnd = relEnd.coerceAtMost(activeSpan)
        return if (clampedEnd > relStart) relStart until clampedEnd else null
    }

    private fun findNearestFreeOffset(
        preferred: Int,
        duration: Int,
        maxSpan: Int,
        occupied: List<IntRange>
    ): Int? {
        if (duration > maxSpan) return null
        var delta = 0
        while (delta <= maxSpan) {
            val candidates = if (delta == 0) listOf(preferred) else listOf(preferred + delta, preferred - delta)
            for (cand in candidates) {
                if (cand >= 0 && cand + duration <= maxSpan) {
                    val range = cand until (cand + duration)
                    if (occupied.none { rangesOverlap(it, range) }) {
                        return cand
                    }
                }
            }
            delta += 15
        }
        return null
    }

    private fun rangesOverlap(a: IntRange, b: IntRange): Boolean {
        return a.first <= b.last && b.first <= a.last
    }

    private data class PlacedCandidate(
        val offset: Int,
        val duration: Int,
        val title: String,
        val notes: String,
        val tier: EffortTier,
        val category: TaskCategory,
        val isOutdoor: Boolean,
        val alertsEnabled: Boolean,
        val isLifestyleAnchor: Boolean
    )

    private data class DayPlanResult(
        val blocks: List<GeneratedRoutineBlock>,
        val notes: List<String>
    )
}
