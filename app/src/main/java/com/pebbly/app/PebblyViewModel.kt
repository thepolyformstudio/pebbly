package com.pebbly.app

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.pebbly.app.core.database.AppExperienceMode
import com.pebbly.app.core.database.DiaryEntryEntity
import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.HabitatItemEntity
import com.pebbly.app.core.database.PebbleLedgerEntity
import com.pebbly.app.core.database.PebblyPreferences
import com.pebbly.app.core.database.PetSpecies
import com.pebbly.app.core.database.PetStateEntity
import com.pebbly.app.core.database.PostcardEntity
import com.pebbly.app.core.database.RecurrenceType
import com.pebbly.app.core.database.RoutineTemplateEntity
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.core.database.TimeSlot
import com.pebbly.app.domain.habit.DailyStoryChapter
import com.pebbly.app.domain.habit.EvolutionMilestone
import com.pebbly.app.domain.habit.PetTrick
import com.pebbly.app.domain.habit.TrickMotionType
import com.pebbly.app.domain.routine.GeneratedRoutineBlock
import com.pebbly.app.domain.routine.GeneratedRoutinePack
import com.pebbly.app.domain.routine.UserRoutineProfile
import com.pebbly.app.domain.scheduleparser.OcrTextElement
import com.pebbly.app.domain.scheduleparser.ParsedScheduleItem
import com.pebbly.app.domain.scheduleparser.RamblerParsedTask
import com.pebbly.app.domain.scoring.ScoredTask
import com.pebbly.app.domain.scoring.TaskFilterMode
import com.pebbly.app.feature.focusshield.FocusShieldService
import com.pebbly.app.feature.widget.PebblyGlanceWidget
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import kotlin.coroutines.resume

enum class RepeatPattern(val label: String) {
    ONCE("Once"),
    DAILY("Daily"),
    WEEKDAYS("Weekdays"),
    WEEKLY("Weekly"),
    FORTNIGHTLY("Fortnightly"),
    MONTHLY("Monthly");

    fun next(): RepeatPattern = entries[(ordinal + 1) % entries.size]

    fun toRecurrence(scheduledDate: LocalDate): Pair<RecurrenceType, String>? = when (this) {
        ONCE -> null
        DAILY -> RecurrenceType.DAILY to "1,2,3,4,5,6,7"
        WEEKDAYS -> RecurrenceType.WEEKLY to "1,2,3,4,5"
        WEEKLY -> RecurrenceType.WEEKLY to scheduledDate.dayOfWeek.value.toString()
        FORTNIGHTLY -> RecurrenceType.FORTNIGHTLY to scheduledDate.dayOfWeek.value.toString()
        MONTHLY -> RecurrenceType.MONTHLY to "1,2,3,4,5,6,7"
    }
}

data class RoutineBuilderDraft(
    val dayBlocks: Map<Int, List<GeneratedRoutineBlock>>, // 1=Mon..6=WorkingSat, 7=Sun, 0=OffSat
    val capacityNotes: List<String>
)

data class PetTrickFeedback(
    val message: String = "",
    val needsTasksToEnergize: Boolean = false,
    val motionType: TrickMotionType? = null,
    val eventNonce: Long = 0L
)

data class HomeUiState(
    val petState: PetStateEntity = PetStateEntity(),
    val preferences: PebblyPreferences = PebblyPreferences(),
    val selectedEpochDay: Long = LocalDate.now().toEpochDay(),
    val selectedFilter: TaskFilterMode = TaskFilterMode.DAY,
    val rankedTasks: List<ScoredTask> = emptyList(),
    val allTasks: List<TaskEntity> = emptyList(),
    val routines: List<RoutineTemplateEntity> = emptyList(),
    val habitatItems: List<HabitatItemEntity> = emptyList(),
    val postcards: List<PostcardEntity> = emptyList(),
    val evolutionMilestones: List<EvolutionMilestone> = emptyList(),
    val activeCompletedDays: Set<Long> = emptySet(),
    val scheduledDays: Set<Long> = emptySet(),
    val snoozeCandidate: TaskEntity? = null,
    val statusBanner: String? = null,
    val parsedImportItems: List<ParsedScheduleItem> = emptyList(),
    val importInProgress: Boolean = false,
    val userProfile: UserRoutineProfile? = null,
    val userProfiles: List<UserRoutineProfile> = emptyList(),
    val activeProfileId: String? = null,
    val builderDraft: RoutineBuilderDraft? = null,
    val todayChapter: DailyStoryChapter? = null,
    val weeklyStoryline: List<DailyStoryChapter> = emptyList(),
    val availableTricks: List<PetTrick> = emptyList(),
    val trickFeedback: PetTrickFeedback? = null,
    val diaryEntries: List<DiaryEntryEntity> = emptyList()
) {
    val isTwilightActive: Boolean
        get() {
            if (preferences.forceTwilightMode) return true
            val now = LocalTime.now()
            val nowMin = now.hour * 60 + now.minute
            val wakeMin = userProfile?.wakeMinute ?: (6 * 60)
            val bedMin = preferences.bedtimeHour * 60 + preferences.bedtimeMinute
            val activeSpan = (bedMin - wakeMin + 24 * 60) % (24 * 60)
            val relNow = (nowMin - wakeMin + 24 * 60) % (24 * 60)
            return relNow >= activeSpan
        }
}

class PebblyViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    private val selectedDayFlow = MutableStateFlow(LocalDate.now().toEpochDay())
    private val selectedFilterFlow = MutableStateFlow(TaskFilterMode.DAY)
    private val bannerFlow = MutableStateFlow<String?>(null)
    private val parsedImportFlow = MutableStateFlow<List<ParsedScheduleItem>>(emptyList())
    private val importLoadingFlow = MutableStateFlow(false)
    private val builderDraftFlow = MutableStateFlow<RoutineBuilderDraft?>(null)
    private val trickFeedbackFlow = MutableStateFlow(PetTrickFeedback())
    private val profileJsonCodec = Json { ignoreUnknownKeys = true }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dayTasksFlow = selectedDayFlow.flatMapLatest { day ->
        container.database.taskDao().observeTasksForDay(day)
    }

    val billingStatus: StateFlow<String> = container.billingManager.billingStatus

    val uiState: StateFlow<HomeUiState> = combine(
        container.database.petStateDao().observePetState(),
        container.preferences.preferences,
        selectedDayFlow,
        selectedFilterFlow,
        dayTasksFlow,
        container.database.taskDao().observeAllTasks(),
        container.database.routineDao().observeActiveRoutines(),
        container.database.habitatItemDao().observeItems(),
        container.database.postcardDao().observePostcards(),
        container.database.taskDao().observeActiveCompletedDays(),
        container.database.taskDao().observeScheduledDays(),
        bannerFlow,
        parsedImportFlow,
        importLoadingFlow,
        builderDraftFlow,
        trickFeedbackFlow,
        container.database.diaryDao().observeAllEntries()
    ) { values ->
        val pet = (values[0] as? PetStateEntity) ?: PetStateEntity()
        val prefs = values[1] as PebblyPreferences
        val day = values[2] as Long
        val filter = values[3] as TaskFilterMode
        @Suppress("UNCHECKED_CAST")
        val dayTasks = values[4] as List<TaskEntity>
        @Suppress("UNCHECKED_CAST")
        val allTasks = values[5] as List<TaskEntity>
        @Suppress("UNCHECKED_CAST")
        val routines = values[6] as List<RoutineTemplateEntity>
        @Suppress("UNCHECKED_CAST")
        val items = values[7] as List<HabitatItemEntity>
        @Suppress("UNCHECKED_CAST")
        val postcards = values[8] as List<PostcardEntity>
        @Suppress("UNCHECKED_CAST")
        val completedDays = (values[9] as List<Long>).toSet()
        @Suppress("UNCHECKED_CAST")
        val scheduledDays = (values[10] as List<Long>).toSet()
        val banner = values[11] as String?
        @Suppress("UNCHECKED_CAST")
        val parsedImport = values[12] as List<ParsedScheduleItem>
        val importLoading = values[13] as Boolean
        val draft = values[14] as RoutineBuilderDraft?
        val trickState = values[15] as PetTrickFeedback
        @Suppress("UNCHECKED_CAST")
        val diaryEntries = values[16] as List<DiaryEntryEntity>

        val decodedProfiles = decodeProfiles(prefs)
        val activeId = prefs.activeProfileId ?: decodedProfiles.firstOrNull()?.id
        val decodedProfile = decodedProfiles.firstOrNull { it.id == activeId } ?: decodedProfiles.firstOrNull()

        val nowTime = LocalTime.now()
        val energyLevel = filter.toEnergyLevel()
        val ranked = if (energyLevel == null) {
            container.scoringEngine.rankChronologically(
                tasks = dayTasks,
                isWeatherRainy = prefs.cachedWeatherIsRainy
            )
        } else {
            container.scoringEngine.rankTasks(
                tasks = dayTasks,
                selectedEnergy = energyLevel,
                currentHourOfDay = nowTime.hour,
                currentMinuteOfDay = nowTime.hour * 60 + nowTime.minute,
                isWeatherRainy = prefs.cachedWeatherIsRainy
            )
        }

        val isTwilight = HomeUiState(preferences = prefs, userProfile = decodedProfile).isTwilightActive
        val focusActive = prefs.activeFocusEndsAtMillis != null && prefs.activeFocusEndsAtMillis > System.currentTimeMillis()
        val todayStory = container.petStorylineEngine.buildTodayChapter(
            species = pet.species,
            petName = pet.name,
            energyPercent = pet.adventureEnergy,
            isTwilight = isTwilight,
            isOnAdventure = pet.adventureEndsAtEpochMillis != null,
            isDeepFocusActive = focusActive,
            activeFocusTitle = prefs.activeFocusTaskTitle,
            date = LocalDate.ofEpochDay(day),
            dayTasks = dayTasks,
            userProfile = decodedProfile
        )
        val weekStory = container.petStorylineEngine.getFullWeekStoryline(pet.species, pet.name)

        HomeUiState(
            petState = pet,
            preferences = prefs,
            selectedEpochDay = day,
            selectedFilter = filter,
            rankedTasks = ranked,
            allTasks = allTasks,
            routines = routines,
            habitatItems = items,
            postcards = postcards,
            evolutionMilestones = container.evolutionEngine.evaluateMilestones(pet),
            activeCompletedDays = completedDays,
            scheduledDays = scheduledDays,
            snoozeCandidate = container.snoozeDetector.findFirstHeavyTask(dayTasks),
            statusBanner = banner,
            parsedImportItems = parsedImport,
            importInProgress = importLoading,
            userProfile = decodedProfile,
            userProfiles = decodedProfiles,
            activeProfileId = activeId,
            builderDraft = draft,
            todayChapter = todayStory,
            weeklyStoryline = weekStory,
            availableTricks = container.petTrickEngine.tricksFor(pet.species),
            trickFeedback = trickState.takeIf { it.message.isNotBlank() },
            diaryEntries = diaryEntries
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    init {
        refreshDailyContext()
    }

    private fun refreshDailyContext() {
        viewModelScope.launch {
            val today = LocalDate.now()
            val pet = container.database.petStateDao().getPetStateOnce()
            if (pet != null) {
                var updated = container.rewardCalculator.rolloverNewDay(pet, today.toEpochDay())
                if (container.adventureManager.isAdventureComplete(updated, System.currentTimeMillis())) {
                    val count = container.database.postcardDao().getAllOnce().size
                    val (returnedPet, postcard) = container.adventureManager.completeAdventure(
                        updated, count, System.currentTimeMillis()
                    )
                    updated = returnedPet
                    container.database.postcardDao().insert(postcard)
                    bannerFlow.value = "${returnedPet.name} returned with a postcard: ${postcard.title}!"
                }
                container.database.petStateDao().upsert(updated)
            }

            // Materialize recurring routines for today & sync alarms for all upcoming tasks/routines
            val routines = container.database.routineDao().getActiveRoutinesOnce()
            val existing = container.database.taskDao().getTasksForDayOnce(today.toEpochDay())
            val materialized = container.routineMaterializer.materializeForDate(routines, existing, today)
            if (materialized.isNotEmpty()) {
                container.database.taskDao().insertAll(materialized)
            }

            // Sync weather & prompt if stale
            val prefs = container.preferences.preferences.first()
            syncUpcomingTaskAlarms(prefs, today.toEpochDay())
            val threeHoursAgo = System.currentTimeMillis() - 3 * 60 * 60 * 1000L
            if (prefs.lastWeatherSyncMillis < threeHoursAgo) {
                container.weatherClient.fetchCurrentWeather(prefs.weatherLat, prefs.weatherLon)
                    .onSuccess { snap ->
                        container.preferences.updateCachedWeather(
                            snap.weatherCode, snap.temperatureCelsius, snap.isRainy, System.currentTimeMillis()
                        )
                    }
            }
            if (prefs.lastPromptEpochDay != today.toEpochDay()) {
                val prompt = container.dailyPromptClient.fetchDailyPrompt()
                container.preferences.updateDailyPrompt(prompt, today.toEpochDay())
            }
        }
    }

    fun selectDay(epochDay: Long) {
        selectedDayFlow.value = epochDay
    }

    fun selectFilter(mode: TaskFilterMode) {
        selectedFilterFlow.value = mode
    }

    fun clearBanner() {
        bannerFlow.value = null
    }

    fun completeOnboarding(species: PetSpecies, name: String, firstTaskTitle: String) {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val cleanName = name.trim().ifBlank { "Mochi" }
            val starterPet = PetStateEntity(
                id = 1,
                species = species,
                name = cleanName,
                adventureEnergy = 15,
                pebbles = 12,
                quickWinsClaimedToday = 1,
                lastActiveEpochDay = today,
                healthCompletedCount = 1
            )
            container.database.petStateDao().upsert(starterPet)
            container.database.taskDao().insert(
                TaskEntity(
                    title = firstTaskTitle.ifBlank { "Drink a glass of water" },
                    effortTier = EffortTier.QUICK_WIN,
                    category = TaskCategory.HEALTH,
                    requiredEnergy = EnergyLevel.LOW,
                    timeSlot = TimeSlot.MORNING,
                    scheduledDateEpochDay = today,
                    isCompleted = true,
                    completedAtEpochMillis = System.currentTimeMillis(),
                    grantedEnergy = 15,
                    grantedPebbles = 2
                )
            )
            container.preferences.setOnboardingCompleted(true)
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun completeProOnboarding(firstTaskTitle: String) {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            container.preferences.setExperienceMode(AppExperienceMode.PROFESSIONAL)
            if (firstTaskTitle.isNotBlank()) {
                container.database.taskDao().insert(
                    TaskEntity(
                        title = firstTaskTitle.trim(),
                        effortTier = EffortTier.STANDARD,
                        category = TaskCategory.WORK_STUDY,
                        requiredEnergy = EnergyLevel.MEDIUM,
                        timeSlot = inferCurrentSlot(),
                        scheduledDateEpochDay = today
                    )
                )
            }
            container.preferences.setOnboardingCompleted(true)
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun setExperienceMode(mode: AppExperienceMode) {
        viewModelScope.launch {
            container.preferences.setExperienceMode(mode)
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun setProDarkTheme(dark: Boolean) {
        viewModelScope.launch {
            container.preferences.setProDarkTheme(dark)
        }
    }

    fun saveDiaryEntry(entryDateEpochDay: Long, tag: String, content: String, existingId: Long = 0L) {
        val clean = content.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            container.database.diaryDao().upsert(
                DiaryEntryEntity(
                    id = existingId,
                    entryDateEpochDay = entryDateEpochDay,
                    tag = tag.trim().ifBlank { "Deep Work" },
                    content = clean,
                    updatedAtEpochMillis = System.currentTimeMillis()
                )
            )
            bannerFlow.value = "Diary entry saved."
        }
    }

    fun deleteDiaryEntry(entryId: Long) {
        viewModelScope.launch {
            container.database.diaryDao().deleteById(entryId)
        }
    }

    fun addTask(
        title: String,
        tier: EffortTier,
        category: TaskCategory = TaskCategory.WORK_STUDY,
        scheduledDateEpochDay: Long = selectedDayFlow.value,
        dueMinuteOfDay: Int? = null,
        isOutdoor: Boolean = false,
        repeatPattern: RepeatPattern = RepeatPattern.ONCE,
        notes: String = ""
    ) {
        val clean = title.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val prefs = container.preferences.preferences.first()
            val requiredEnergy = when (tier) {
                EffortTier.QUICK_WIN -> EnergyLevel.LOW
                EffortTier.STANDARD -> EnergyLevel.MEDIUM
                EffortTier.BOSS -> EnergyLevel.DEEP_FOCUS
            }
            val slot = when {
                dueMinuteOfDay != null && dueMinuteOfDay < 12 * 60 -> TimeSlot.MORNING
                dueMinuteOfDay != null && dueMinuteOfDay < 17 * 60 -> TimeSlot.AFTERNOON
                dueMinuteOfDay != null -> TimeSlot.EVENING
                else -> inferCurrentSlot()
            }
            val outdoor = isOutdoor || clean.lowercase().let { it.contains("walk") || it.contains("park") }
            val scheduledDate = LocalDate.ofEpochDay(scheduledDateEpochDay)
            val recurrenceInfo = repeatPattern.toRecurrence(scheduledDate)
            var templateId: Long? = null
            if (recurrenceInfo != null) {
                templateId = container.database.routineDao().insert(
                    RoutineTemplateEntity(
                        title = clean,
                        notes = notes.trim(),
                        effortTier = tier,
                        category = category,
                        requiredEnergy = requiredEnergy,
                        timeSlot = slot,
                        dueMinuteOfDay = dueMinuteOfDay,
                        isOutdoor = outdoor,
                        weekdaysOnly = repeatPattern == RepeatPattern.WEEKDAYS,
                        daysOfWeekCsv = recurrenceInfo.second,
                        recurrenceType = recurrenceInfo.first,
                        anchorEpochDay = scheduledDateEpochDay,
                        source = "MANUAL",
                        alertsEnabled = dueMinuteOfDay != null
                    )
                )
            }
            val newTask = TaskEntity(
                title = clean,
                notes = notes.trim(),
                effortTier = tier,
                category = category,
                requiredEnergy = requiredEnergy,
                timeSlot = slot,
                scheduledDateEpochDay = scheduledDateEpochDay,
                dueMinuteOfDay = dueMinuteOfDay,
                isOutdoor = outdoor,
                routineTemplateId = templateId
            )
            val id = container.database.taskDao().insert(newTask)
            container.alarmScheduler.scheduleTaskAlerts(
                newTask.copy(id = id),
                prefs.preDueAlertEnabled,
                prefs.preDueLeadMinutes,
                prefs.floatingBubbleEnabled
            )
            if (templateId != null) {
                val activeRoutines = container.database.routineDao().getActiveRoutinesOnce()
                for (offset in 1L..6L) {
                    val futureDate = scheduledDate.plusDays(offset)
                    val existing = container.database.taskDao().getTasksForDayOnce(futureDate.toEpochDay())
                    val generated = container.routineMaterializer.materializeForDate(activeRoutines, existing, futureDate)
                    if (generated.isNotEmpty()) container.database.taskDao().insertAll(generated)
                }
                syncUpcomingTaskAlarms(prefs)
            }
            if (scheduledDateEpochDay != selectedDayFlow.value) {
                selectedDayFlow.value = scheduledDateEpochDay
            }
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun addRamblerTasks(ramblerTasks: List<RamblerParsedTask>, scheduledDateEpochDay: Long) {
        if (ramblerTasks.isEmpty()) return
        viewModelScope.launch {
            val prefs = container.preferences.preferences.first()
            val entities = ramblerTasks.map { item ->
                val requiredEnergy = when (item.effortTier) {
                    EffortTier.QUICK_WIN -> EnergyLevel.LOW
                    EffortTier.STANDARD -> EnergyLevel.MEDIUM
                    EffortTier.BOSS -> EnergyLevel.DEEP_FOCUS
                }
                TaskEntity(
                    title = item.title,
                    effortTier = item.effortTier,
                    category = TaskCategory.WORK_STUDY,
                    requiredEnergy = requiredEnergy,
                    timeSlot = item.timeSlot,
                    scheduledDateEpochDay = scheduledDateEpochDay,
                    dueMinuteOfDay = item.dueMinuteOfDay
                )
            }
            container.database.taskDao().insertAll(entities)
            syncUpcomingTaskAlarms(prefs)
            if (scheduledDateEpochDay != selectedDayFlow.value) {
                selectedDayFlow.value = scheduledDateEpochDay
            }
            bannerFlow.value = "Added ${entities.size} task${if (entities.size == 1) "" else "s"} from Voice Rambler!"
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun generateCustomPack(profile: UserRoutineProfile) {
        val mon = container.customRoutineGenerator.generateMondaySeed(profile)
        val offSat = container.customRoutineGenerator.generateSaturdayOffSeed(profile)
        val sun = container.customRoutineGenerator.generateSundaySeed(profile)
        val workingSat = if (profile.saturdayRule.workingWeeksOfMonth.isNotEmpty()) {
            mon.blocks.map { it.copy(daysOfWeek = setOf(6), weekOfMonthFilter = profile.saturdayRule.workingWeeksOfMonth) }
        } else emptyList()

        val map = mutableMapOf<Int, List<GeneratedRoutineBlock>>()
        map[1] = mon.blocks
        for (d in 2..5) {
            map[d] = mon.blocks.map { it.copy(daysOfWeek = setOf(d)) }
        }
        map[6] = workingSat
        map[0] = offSat.blocks
        map[7] = sun.blocks
        builderDraftFlow.value = RoutineBuilderDraft(
            dayBlocks = map,
            capacityNotes = (mon.capacityNotes + offSat.capacityNotes + sun.capacityNotes).distinct()
        )
    }

    fun clearGeneratedPack() {
        builderDraftFlow.value = null
    }

    fun applyCustomRoutinePack(
        profile: UserRoutineProfile,
        blocks: List<GeneratedRoutineBlock>,
        replaceExistingProfile: Boolean
    ) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val prefs = container.preferences.preferences.first()
            val currentProfiles = decodeProfiles(prefs).toMutableList()
            val cleanName = profile.profileName.trim().ifBlank { "Profile ${currentProfiles.size + 1}" }
            val normalizedProfile = profile.copy(profileName = cleanName)

            val existingIdx = currentProfiles.indexOfFirst { it.id == normalizedProfile.id }
            if (existingIdx >= 0) {
                currentProfiles[existingIdx] = normalizedProfile
            } else if (currentProfiles.size < MAX_PROFILES) {
                currentProfiles += normalizedProfile
            } else {
                bannerFlow.value = "Maximum $MAX_PROFILES profiles reached. Delete or edit an existing profile."
                return@launch
            }

            container.preferences.saveUserProfiles(
                profileJsonCodec.encodeToString(currentProfiles),
                normalizedProfile.id
            )
            container.preferences.saveUserProfileJson(profileJsonCodec.encodeToString(normalizedProfile))
            container.preferences.updateBedtime(
                hour = (normalizedProfile.bedMinute / 60) % 24,
                minute = normalizedProfile.bedMinute % 60,
                forceTwilight = prefs.forceTwilightMode
            )

            applyTemplatesForProfile(blocks, today, replaceExistingProfile)
            builderDraftFlow.value = null
            bannerFlow.value = "Profile \"${normalizedProfile.profileName}\" applied!"
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun switchProfile(profileId: String) {
        viewModelScope.launch {
            val prefs = container.preferences.preferences.first()
            val profiles = decodeProfiles(prefs)
            val target = profiles.firstOrNull { it.id == profileId } ?: return@launch
            val today = LocalDate.now()

            container.preferences.saveUserProfiles(profileJsonCodec.encodeToString(profiles), target.id)
            container.preferences.saveUserProfileJson(profileJsonCodec.encodeToString(target))
            container.preferences.updateBedtime(
                hour = (target.bedMinute / 60) % 24,
                minute = target.bedMinute % 60,
                forceTwilight = prefs.forceTwilightMode
            )

            val pack = container.customRoutineGenerator.generate(target)
            applyTemplatesForProfile(pack.blocks, today, replaceExistingProfile = true)
            bannerFlow.value = "Switched to profile \"${target.profileName}\""
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            val prefs = container.preferences.preferences.first()
            val remaining = decodeProfiles(prefs).filterNot { it.id == profileId }
            val nextActive = if (prefs.activeProfileId == profileId) remaining.firstOrNull()?.id else prefs.activeProfileId
            container.preferences.saveUserProfiles(profileJsonCodec.encodeToString(remaining), nextActive)
            if (prefs.activeProfileId == profileId) {
                container.database.taskDao().deleteFutureUncompletedByRoutineSource("PROFILE", LocalDate.now().toEpochDay())
                container.database.routineDao().deleteBySource("PROFILE")
                nextActive?.let { nextId ->
                    remaining.firstOrNull { it.id == nextId }?.let { nextProfile ->
                        val pack = container.customRoutineGenerator.generate(nextProfile)
                        applyTemplatesForProfile(pack.blocks, LocalDate.now(), replaceExistingProfile = true)
                    }
                }
            }
            bannerFlow.value = "Profile deleted (${remaining.size}/$MAX_PROFILES remaining)."
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun clearAllRoutines() {
        viewModelScope.launch {
            val uncompletedRoutineTasks = container.database.taskDao().getUncompletedRoutineTasksOnce()
            uncompletedRoutineTasks.forEach { container.alarmScheduler.cancelTaskAlerts(it.id) }
            container.database.taskDao().deleteAllUncompletedRoutineTasks()
            container.database.routineDao().deleteAll()
            bannerFlow.value = "Routine cleared. Manual and completed tasks were kept."
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun startFocusSession(task: TaskEntity, durationMinutes: Int) {
        viewModelScope.launch {
            val endsAt = System.currentTimeMillis() + durationMinutes * 60_000L
            container.preferences.setActiveFocusSession(
                taskId = task.id,
                taskTitle = task.title,
                endsAtMillis = endsAt,
                breakUntilMillis = null
            )
            FocusShieldService.startSession(appContext, task.title, endsAt)
            bannerFlow.value = "Deep Focus started (${durationMinutes}m) for \"${task.title}\"."
        }
    }

    fun takeFocusBreak() {
        FocusShieldService.takeBreak(appContext)
        bannerFlow.value = "5-minute break started — zero guilt!"
    }

    fun stopFocusSession() {
        FocusShieldService.stopSession(appContext)
        bannerFlow.value = "Deep Focus session ended."
    }

    fun updateFocusShieldSettings(enabled: Boolean, autoDnd: Boolean, disabledCsv: String) {
        viewModelScope.launch {
            container.preferences.updateFocusShieldSettings(enabled, autoDnd, disabledCsv)
        }
    }

    fun updateUpdateRepoSlug(repoSlug: String) {
        viewModelScope.launch {
            container.preferences.setUpdateRepoSlug(repoSlug)
        }
    }

    private suspend fun applyTemplatesForProfile(
        blocks: List<GeneratedRoutineBlock>,
        today: LocalDate,
        replaceExistingProfile: Boolean
    ) {
        if (replaceExistingProfile) {
            container.database.taskDao().deleteFutureUncompletedByRoutineSource("PROFILE", today.toEpochDay())
            container.database.routineDao().deleteBySource("PROFILE")
        }

        val templates = blocks.map { block ->
            RoutineTemplateEntity(
                title = block.title,
                notes = block.notes,
                effortTier = block.effortTier,
                category = block.category,
                requiredEnergy = block.requiredEnergy,
                timeSlot = block.timeSlot,
                dueMinuteOfDay = block.dueMinuteOfDay,
                isOutdoor = block.isOutdoor,
                weekdaysOnly = block.daysOfWeek.none { it == 6 || it == 7 },
                daysOfWeekCsv = block.daysOfWeek.sorted().joinToString(","),
                recurrenceType = RecurrenceType.WEEKLY,
                weekOfMonthCsv = block.weekOfMonthFilter.sorted().joinToString(","),
                source = "PROFILE",
                alertsEnabled = block.alertsEnabled
            )
        }
        container.database.routineDao().insertAll(templates)

        val activeRoutines = container.database.routineDao().getActiveRoutinesOnce()
        for (offset in 0L..6L) {
            val date = today.plusDays(offset)
            val existing = container.database.taskDao().getTasksForDayOnce(date.toEpochDay())
            val generated = container.routineMaterializer.materializeForDate(activeRoutines, existing, date)
            if (generated.isNotEmpty()) {
                container.database.taskDao().insertAll(generated)
            }
        }
        val prefs = container.preferences.preferences.first()
        syncUpcomingTaskAlarms(prefs, today.toEpochDay())
    }

    private fun decodeProfiles(prefs: PebblyPreferences): List<UserRoutineProfile> {
        val list = prefs.userProfilesJson?.let { raw ->
            runCatching { profileJsonCodec.decodeFromString<List<UserRoutineProfile>>(raw) }.getOrNull()
        }
        if (!list.isNullOrEmpty()) return list.take(MAX_PROFILES)
        val legacy = prefs.userProfileJson?.let { raw ->
            runCatching { profileJsonCodec.decodeFromString<UserRoutineProfile>(raw) }.getOrNull()
        }
        return if (legacy != null) listOf(legacy) else emptyList()
    }

    companion object {
        const val MAX_PROFILES = 3
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch {
            val prefs = container.preferences.preferences.first()
            container.database.taskDao().update(task)
            container.alarmScheduler.scheduleTaskAlerts(
                task,
                prefs.preDueAlertEnabled,
                prefs.preDueLeadMinutes,
                prefs.floatingBubbleEnabled
            )
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            container.alarmScheduler.cancelTaskAlerts(taskId)
            container.database.taskDao().deleteById(taskId)
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch {
            val pet = container.database.petStateDao().getPetStateOnce() ?: PetStateEntity()
            val now = System.currentTimeMillis()
            val transition = container.rewardCalculator.toggleTaskCompletion(
                task = task,
                petState = pet,
                nowEpochMillis = now,
                todayEpochDay = LocalDate.now().toEpochDay()
            )
            val prefsNow = container.preferences.preferences.first()
            val isProMode = prefsNow.experienceMode == AppExperienceMode.PROFESSIONAL
            var finalPet = transition.updatedPetState
            if (!isProMode && transition.triggeredAdventure) {
                finalPet = container.adventureManager.startAdventure(finalPet, now)
                container.alarmScheduler.scheduleAdventureReturn()
                bannerFlow.value = "100% Energy! ${finalPet.name} headed out on a 2-hour adventure!"
            } else if (isProMode && transition.updatedTask.isCompleted) {
                bannerFlow.value = "Completed: ${task.title}"
            } else if (transition.reward.cappedByDailyLimit) {
                bannerFlow.value = "Daily tier cap reached—task checked off with zero pressure!"
            } else if (transition.updatedTask.isCompleted) {
                bannerFlow.value = "+${transition.reward.energyDelta}% Energy & +${transition.reward.pebbleDelta} Pebbles!"
            }

            if (transition.updatedTask.isCompleted && finalPet.adventureEnergy >= 20) {
                trickFeedbackFlow.value = PetTrickFeedback()
            }

            finalPet = container.evolutionEngine.syncUnlockedTraitsCsv(finalPet)
            container.database.taskDao().update(transition.updatedTask)
            container.database.petStateDao().upsert(finalPet)

            if (transition.reward.pebbleDelta != 0 || transition.reward.sparkDelta != 0) {
                container.database.pebbleLedgerDao().insert(
                    PebbleLedgerEntity(
                        deltaPebbles = transition.reward.pebbleDelta,
                        deltaSparks = transition.reward.sparkDelta,
                        reason = if (transition.updatedTask.isCompleted) "Completed: ${task.title}" else "Unchecked: ${task.title}"
                    )
                )
            }
            if (transition.updatedTask.isCompleted) {
                container.alarmScheduler.cancelTaskAlerts(task.id)
                if (prefsNow.activeFocusTaskId == task.id) {
                    FocusShieldService.stopSession(appContext)
                }
            } else {
                container.alarmScheduler.scheduleTaskAlerts(
                    transition.updatedTask,
                    prefsNow.preDueAlertEnabled,
                    prefsNow.preDueLeadMinutes,
                    prefsNow.floatingBubbleEnabled
                )
            }
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun deferTaskPenaltyFree(task: TaskEntity) {
        viewModelScope.launch {
            val prefs = container.preferences.preferences.first()
            val deferred = task.copy(
                scheduledDateEpochDay = task.scheduledDateEpochDay + 1,
                deferredDaysCount = task.deferredDaysCount + 1,
                snoozePromptDismissed = true
            )
            container.database.taskDao().update(deferred)
            container.alarmScheduler.scheduleTaskAlerts(
                deferred,
                prefs.preDueAlertEnabled,
                prefs.preDueLeadMinutes,
                prefs.floatingBubbleEnabled
            )
            bannerFlow.value = "Moved gently to tomorrow — zero penalty."
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun splitHeavyTask(task: TaskEntity, firstPart: String, secondPart: String) {
        viewModelScope.launch {
            val splitTasks = container.snoozeDetector.splitIntoTwoQuickWins(task, firstPart, secondPart)
            container.database.taskDao().deleteById(task.id)
            container.database.taskDao().insertAll(splitTasks)
            bannerFlow.value = "Split into 2 approachable Quick Wins!"
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun switchCompanion(species: PetSpecies, customName: String) {
        viewModelScope.launch {
            val pet = container.database.petStateDao().getPetStateOnce() ?: PetStateEntity()
            val cleanName = customName.trim().ifBlank { species.defaultName }
            container.database.petStateDao().upsert(
                pet.copy(species = species, name = cleanName)
            )
            trickFeedbackFlow.value = PetTrickFeedback()
            bannerFlow.value = "${species.emoji} $cleanName joined your habitat!"
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun performPetTrick(trickIndex: Int) {
        viewModelScope.launch {
            val pet = container.database.petStateDao().getPetStateOnce() ?: PetStateEntity()
            val result = container.petTrickEngine.performTrick(pet, trickIndex)
            if (result.performed) {
                container.database.petStateDao().upsert(result.updatedPet)
                PebblyGlanceWidget.refreshAll(appContext)
            }
            trickFeedbackFlow.value = PetTrickFeedback(
                message = result.message,
                needsTasksToEnergize = result.needsTasksToEnergize,
                motionType = if (result.performed) result.trick.motionType else null,
                eventNonce = trickFeedbackFlow.value.eventNonce + 1L
            )
        }
    }

    fun feedPetSnack() {
        viewModelScope.launch {
            val pet = container.database.petStateDao().getPetStateOnce() ?: PetStateEntity()
            val result = container.petTrickEngine.feedBerrySnack(pet)
            if (result.fed) {
                container.database.petStateDao().upsert(result.updatedPet)
                container.database.pebbleLedgerDao().insert(
                    PebbleLedgerEntity(
                        deltaPebbles = -com.pebbly.app.domain.habit.PetTrickEngine.SNACK_PEBBLE_COST,
                        reason = "Fed ${pet.name} a Berry Snack"
                    )
                )
                PebblyGlanceWidget.refreshAll(appContext)
            }
            trickFeedbackFlow.value = PetTrickFeedback(
                message = result.message,
                needsTasksToEnergize = !result.fed && pet.adventureEnergy < 20,
                motionType = if (result.fed) TrickMotionType.HIGH_LEAP else null,
                eventNonce = trickFeedbackFlow.value.eventNonce + 1L
            )
        }
    }

    fun clearTrickFeedback() {
        trickFeedbackFlow.value = PetTrickFeedback()
    }

    fun buyOrEquipHabitatItem(item: HabitatItemEntity) {
        viewModelScope.launch {
            val pet = container.database.petStateDao().getPetStateOnce() ?: return@launch
            if (!item.unlocked) {
                if (pet.pebbles < item.pebbleCost || pet.evolutionSparks < item.sparkCost) {
                    bannerFlow.value = "Need ${item.pebbleCost} Pebbles" +
                        if (item.sparkCost > 0) " & ${item.sparkCost} Spark" else ""
                    return@launch
                }
                container.database.petStateDao().upsert(
                    pet.copy(
                        pebbles = pet.pebbles - item.pebbleCost,
                        evolutionSparks = pet.evolutionSparks - item.sparkCost
                    )
                )
                container.database.pebbleLedgerDao().insert(
                    PebbleLedgerEntity(
                        deltaPebbles = -item.pebbleCost,
                        deltaSparks = -item.sparkCost,
                        reason = "Unlocked: ${item.name}"
                    )
                )
            }

            if (item.slot == "GEAR" && !item.equipped) {
                container.database.habitatItemDao().unequipSlot("GEAR")
            }
            container.database.habitatItemDao().update(
                item.copy(unlocked = true, equipped = !item.equipped)
            )
        }
    }

    fun parseScheduleFromUri(uri: Uri, isPdf: Boolean) {
        viewModelScope.launch {
            importLoadingFlow.value = true
            val pages = withContext(Dispatchers.IO) {
                if (isPdf) extractOcrPagesFromPdf(uri) else listOf(extractOcrFromImageUri(uri))
            }
            parsedImportFlow.value = container.scheduleTextParser.parsePages(pages)
            importLoadingFlow.value = false
        }
    }

    fun parseScheduleFromText(rawText: String) {
        parsedImportFlow.value = container.scheduleTextParser.parse(rawText)
    }

    fun clearParsedImport() {
        parsedImportFlow.value = emptyList()
    }

    fun confirmImportedItems(items: List<ParsedScheduleItem>, saveAsRecurring: Boolean) {
        viewModelScope.launch {
            val selectedDay = LocalDate.ofEpochDay(selectedDayFlow.value)
            if (saveAsRecurring) {
                val routines = items.map { item ->
                    val csv = item.daysOfWeek.sorted().joinToString(",")
                    RoutineTemplateEntity(
                        title = item.title,
                        effortTier = item.effortTier,
                        category = item.category,
                        requiredEnergy = item.requiredEnergy,
                        timeSlot = item.timeSlot,
                        dueMinuteOfDay = item.dueMinuteOfDay,
                        isOutdoor = item.isOutdoor,
                        weekdaysOnly = item.daysOfWeek.none { it == 6 || it == 7 },
                        daysOfWeekCsv = csv
                    )
                }
                container.database.routineDao().insertAll(routines)
                val allRoutines = container.database.routineDao().getActiveRoutinesOnce()
                var totalAdded = 0
                for (offset in 0L..6L) {
                    val date = selectedDay.plusDays(offset)
                    val existing = container.database.taskDao().getTasksForDayOnce(date.toEpochDay())
                    val generated = container.routineMaterializer.materializeForDate(allRoutines, existing, date)
                    if (generated.isNotEmpty()) {
                        container.database.taskDao().insertAll(generated)
                        totalAdded += generated.size
                    }
                }
                bannerFlow.value = "Saved ${routines.size} weekly routines ($totalAdded tasks scheduled this week)!"
            } else {
                val tasks = items.map {
                    TaskEntity(
                        title = it.title,
                        effortTier = it.effortTier,
                        category = it.category,
                        requiredEnergy = it.requiredEnergy,
                        timeSlot = it.timeSlot,
                        scheduledDateEpochDay = selectedDayFlow.value,
                        dueMinuteOfDay = it.dueMinuteOfDay,
                        isOutdoor = it.isOutdoor
                    )
                }
                container.database.taskDao().insertAll(tasks)
                bannerFlow.value = "Imported ${tasks.size} tasks for ${selectedDay.dayOfWeek.name.lowercase().replaceFirstChar { c -> c.uppercase() }}!"
            }
            parsedImportFlow.value = emptyList()
            val prefs = container.preferences.preferences.first()
            syncUpcomingTaskAlarms(prefs)
            PebblyGlanceWidget.refreshAll(appContext)
        }
    }

    fun updateAlertSettings(
        preDueEnabled: Boolean,
        leadMinutes: Int,
        bubbleEnabled: Boolean,
        adventureEnabled: Boolean,
        respectDnd: Boolean,
        deliveryMode: String
    ) {
        viewModelScope.launch {
            container.preferences.updateAlertSettings(
                preDueEnabled, leadMinutes, bubbleEnabled, adventureEnabled, respectDnd, deliveryMode
            )
            val updatedPrefs = container.preferences.preferences.first()
            syncUpcomingTaskAlarms(updatedPrefs)
        }
    }

    private suspend fun syncUpcomingTaskAlarms(
        prefs: PebblyPreferences,
        fromEpochDay: Long = LocalDate.now().toEpochDay()
    ) {
        val upcoming = container.database.taskDao().getUpcomingAlertableTasksOnce(fromEpochDay)
        container.alarmScheduler.scheduleUpcomingTasks(
            tasks = upcoming,
            preDueEnabled = prefs.preDueAlertEnabled,
            leadMinutes = prefs.preDueLeadMinutes,
            bubbleEnabled = prefs.floatingBubbleEnabled
        )
    }

    fun updateBedtime(hour: Int, minute: Int, forceTwilight: Boolean) {
        viewModelScope.launch {
            container.preferences.updateBedtime(hour, minute, forceTwilight)
        }
    }

    fun updateWeatherCity(cityQuery: String) {
        if (cityQuery.isBlank()) return
        viewModelScope.launch {
            container.weatherClient.geocodeCity(cityQuery)
                .onSuccess { coords ->
                    container.preferences.updateWeatherLocation(coords.name, coords.latitude, coords.longitude)
                    container.weatherClient.fetchCurrentWeather(coords.latitude, coords.longitude)
                        .onSuccess { snap ->
                            container.preferences.updateCachedWeather(
                                snap.weatherCode, snap.temperatureCelsius, snap.isRainy, System.currentTimeMillis()
                            )
                        }
                    bannerFlow.value = "Weather updated for ${coords.name}"
                }
                .onFailure {
                    bannerFlow.value = "Could not find city \"$cityQuery\"."
                }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val state = uiState.value
            val json = container.backupManager.exportJson(
                userProfile = state.userProfile,
                userProfiles = state.userProfiles,
                activeProfileId = state.activeProfileId
            )
            withContext(Dispatchers.IO) {
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray())
                }
            }
            bannerFlow.value = "JSON backup exported safely."
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.orEmpty()
            container.backupManager.importJson(raw)
                .onSuccess { count -> bannerFlow.value = "Restored $count tasks from JSON backup." }
                .onFailure { bannerFlow.value = "Invalid JSON backup file." }
        }
    }

    fun upgradePro(activity: Activity) = container.billingManager.launchProPurchase(activity)
    fun restorePro() = container.billingManager.queryAndRestorePurchases()

    private suspend fun extractOcrFromImageUri(uri: Uri): List<OcrTextElement> {
        val image = runCatching { InputImage.fromFilePath(appContext, uri) }.getOrNull() ?: return emptyList()
        return recognizeElements(image)
    }

    private suspend fun extractOcrPagesFromPdf(uri: Uri): List<List<OcrTextElement>> {
        val pfd: ParcelFileDescriptor = appContext.contentResolver.openFileDescriptor(uri, "r") ?: return emptyList()
        val pages = mutableListOf<List<OcrTextElement>>()
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val pageCount = renderer.pageCount.coerceAtMost(4)
                for (i in 0 until pageCount) {
                    renderer.openPage(i).use { page ->
                        val targetW = (page.width * 3).coerceAtMost(3200)
                        val targetH = (page.height * 3).coerceAtMost(3200)
                        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        pages += recognizeElements(InputImage.fromBitmap(bitmap, 0))
                        bitmap.recycle()
                    }
                }
            }
        }
        return pages
    }

    private suspend fun recognizeElements(image: InputImage): List<OcrTextElement> =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    val elements = mutableListOf<OcrTextElement>()
                    for (block in result.textBlocks) {
                        for (line in block.lines) {
                            val lineBox = line.boundingBox ?: continue
                            val lineHeight = (lineBox.bottom - lineBox.top).coerceAtLeast(16)
                            val words = line.elements
                            if (words.isEmpty()) {
                                elements += OcrTextElement(line.text, lineBox.left, lineBox.top, lineBox.right, lineBox.bottom)
                                continue
                            }
                            var segWords = mutableListOf<String>()
                            var segLeft = Int.MAX_VALUE
                            var segTop = Int.MAX_VALUE
                            var segRight = Int.MIN_VALUE
                            var segBottom = Int.MIN_VALUE

                            for (word in words) {
                                val box = word.boundingBox ?: continue
                                val gap = if (segWords.isEmpty()) 0 else box.left - segRight
                                if (segWords.isNotEmpty() && gap > lineHeight * 1.35f) {
                                    elements += OcrTextElement(
                                        text = segWords.joinToString(" "),
                                        left = segLeft,
                                        top = segTop,
                                        right = segRight,
                                        bottom = segBottom
                                    )
                                    segWords = mutableListOf()
                                    segLeft = Int.MAX_VALUE
                                    segTop = Int.MAX_VALUE
                                    segRight = Int.MIN_VALUE
                                    segBottom = Int.MIN_VALUE
                                }
                                segWords += word.text
                                segLeft = minOf(segLeft, box.left)
                                segTop = minOf(segTop, box.top)
                                segRight = maxOf(segRight, box.right)
                                segBottom = maxOf(segBottom, box.bottom)
                            }
                            if (segWords.isNotEmpty()) {
                                elements += OcrTextElement(
                                    text = segWords.joinToString(" "),
                                    left = segLeft,
                                    top = segTop,
                                    right = segRight,
                                    bottom = segBottom
                                )
                            }
                        }
                    }
                    if (cont.isActive) cont.resume(elements)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    private fun inferCurrentSlot(): TimeSlot = when (LocalTime.now().hour) {
        in 5..11 -> TimeSlot.MORNING
        in 12..17 -> TimeSlot.AFTERNOON
        else -> TimeSlot.EVENING
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PebblyViewModel(context.applicationContext, container) as T
        }
    }
}
