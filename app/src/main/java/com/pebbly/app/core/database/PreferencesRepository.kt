package com.pebbly.app.core.database

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pebbly_prefs")

data class PebblyPreferences(
    val onboardingCompleted: Boolean = false,
    val preDueAlertEnabled: Boolean = true,
    val preDueLeadMinutes: Int = 15,
    val floatingBubbleEnabled: Boolean = true,
    val adventureAlertEnabled: Boolean = true,
    val respectDnd: Boolean = true,
    val deliveryMode: String = "SOUND_VIBRATE", // SOUND_VIBRATE, VIBRATE_ONLY, SILENT
    val bedtimeHour: Int = 22,
    val bedtimeMinute: Int = 0,
    val forceTwilightMode: Boolean = false,
    val weatherCity: String = "San Francisco",
    val weatherLat: Double = 37.7749,
    val weatherLon: Double = -122.4194,
    val cachedWeatherCode: Int = 0,
    val cachedTempCelsius: Double = 21.0,
    val cachedWeatherIsRainy: Boolean = false,
    val lastWeatherSyncMillis: Long = 0L,
    val dailyPromptText: String = "Small steps today still carry you forward.",
    val lastPromptEpochDay: Long = 0L,
    val isProUnlocked: Boolean = false,
    val userProfileJson: String? = null,
    val userProfilesJson: String? = null,
    val activeProfileId: String? = null,
    val focusShieldEnabled: Boolean = true,
    val focusAutoDndEnabled: Boolean = false,
    val disabledShieldPackagesCsv: String = "",
    val activeFocusTaskId: Long? = null,
    val activeFocusTaskTitle: String? = null,
    val activeFocusEndsAtMillis: Long? = null,
    val focusBreakUntilMillis: Long? = null,
    val updateRepoSlug: String = "",
    val experienceMode: AppExperienceMode = AppExperienceMode.COMPANION,
    val proDarkTheme: Boolean = true
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PRE_DUE_ENABLED = booleanPreferencesKey("pre_due_enabled")
        val PRE_DUE_LEAD_MIN = intPreferencesKey("pre_due_lead_min")
        val BUBBLE_ENABLED = booleanPreferencesKey("bubble_enabled")
        val ADVENTURE_ALERT_ENABLED = booleanPreferencesKey("adventure_alert_enabled")
        val RESPECT_DND = booleanPreferencesKey("respect_dnd")
        val DELIVERY_MODE = stringPreferencesKey("delivery_mode")
        val BEDTIME_HOUR = intPreferencesKey("bedtime_hour")
        val BEDTIME_MIN = intPreferencesKey("bedtime_min")
        val FORCE_TWILIGHT = booleanPreferencesKey("force_twilight")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val WEATHER_CODE = intPreferencesKey("weather_code")
        val WEATHER_TEMP = doublePreferencesKey("weather_temp")
        val WEATHER_RAINY = booleanPreferencesKey("weather_rainy")
        val WEATHER_SYNC_MS = longPreferencesKey("weather_sync_ms")
        val DAILY_PROMPT = stringPreferencesKey("daily_prompt")
        val PROMPT_EPOCH_DAY = longPreferencesKey("prompt_epoch_day")
        val PRO_UNLOCKED = booleanPreferencesKey("pro_unlocked")
        val USER_PROFILE_JSON = stringPreferencesKey("user_profile_json")
        val USER_PROFILES_JSON = stringPreferencesKey("user_profiles_json")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val FOCUS_SHIELD_ENABLED = booleanPreferencesKey("focus_shield_enabled")
        val FOCUS_AUTO_DND = booleanPreferencesKey("focus_auto_dnd")
        val DISABLED_SHIELD_PKGS = stringPreferencesKey("disabled_shield_pkgs")
        val ACTIVE_FOCUS_TASK_ID = longPreferencesKey("active_focus_task_id")
        val ACTIVE_FOCUS_TITLE = stringPreferencesKey("active_focus_title")
        val ACTIVE_FOCUS_ENDS_AT = longPreferencesKey("active_focus_ends_at")
        val FOCUS_BREAK_UNTIL = longPreferencesKey("focus_break_until")
        val UPDATE_REPO_SLUG = stringPreferencesKey("update_repo_slug")
        val EXPERIENCE_MODE = stringPreferencesKey("experience_mode")
        val PRO_DARK_THEME = booleanPreferencesKey("pro_dark_theme")
    }

    val preferences: Flow<PebblyPreferences> = context.dataStore.data.map { prefs ->
        PebblyPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            preDueAlertEnabled = prefs[Keys.PRE_DUE_ENABLED] ?: true,
            preDueLeadMinutes = prefs[Keys.PRE_DUE_LEAD_MIN] ?: 15,
            floatingBubbleEnabled = prefs[Keys.BUBBLE_ENABLED] ?: true,
            adventureAlertEnabled = prefs[Keys.ADVENTURE_ALERT_ENABLED] ?: true,
            respectDnd = prefs[Keys.RESPECT_DND] ?: true,
            deliveryMode = prefs[Keys.DELIVERY_MODE] ?: "SOUND_VIBRATE",
            bedtimeHour = prefs[Keys.BEDTIME_HOUR] ?: 22,
            bedtimeMinute = prefs[Keys.BEDTIME_MIN] ?: 0,
            forceTwilightMode = prefs[Keys.FORCE_TWILIGHT] ?: false,
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "San Francisco",
            weatherLat = prefs[Keys.WEATHER_LAT] ?: 37.7749,
            weatherLon = prefs[Keys.WEATHER_LON] ?: -122.4194,
            cachedWeatherCode = prefs[Keys.WEATHER_CODE] ?: 0,
            cachedTempCelsius = prefs[Keys.WEATHER_TEMP] ?: 21.0,
            cachedWeatherIsRainy = prefs[Keys.WEATHER_RAINY] ?: false,
            lastWeatherSyncMillis = prefs[Keys.WEATHER_SYNC_MS] ?: 0L,
            dailyPromptText = prefs[Keys.DAILY_PROMPT] ?: "Small steps today still carry you forward.",
            lastPromptEpochDay = prefs[Keys.PROMPT_EPOCH_DAY] ?: 0L,
            isProUnlocked = prefs[Keys.PRO_UNLOCKED] ?: false,
            userProfileJson = prefs[Keys.USER_PROFILE_JSON],
            userProfilesJson = prefs[Keys.USER_PROFILES_JSON],
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID],
            focusShieldEnabled = prefs[Keys.FOCUS_SHIELD_ENABLED] ?: true,
            focusAutoDndEnabled = prefs[Keys.FOCUS_AUTO_DND] ?: false,
            disabledShieldPackagesCsv = prefs[Keys.DISABLED_SHIELD_PKGS] ?: "",
            activeFocusTaskId = prefs[Keys.ACTIVE_FOCUS_TASK_ID],
            activeFocusTaskTitle = prefs[Keys.ACTIVE_FOCUS_TITLE],
            activeFocusEndsAtMillis = prefs[Keys.ACTIVE_FOCUS_ENDS_AT],
            focusBreakUntilMillis = prefs[Keys.FOCUS_BREAK_UNTIL],
            updateRepoSlug = prefs[Keys.UPDATE_REPO_SLUG] ?: "",
            experienceMode = runCatching {
                AppExperienceMode.valueOf(prefs[Keys.EXPERIENCE_MODE] ?: AppExperienceMode.COMPANION.name)
            }.getOrDefault(AppExperienceMode.COMPANION),
            proDarkTheme = prefs[Keys.PRO_DARK_THEME] ?: true
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun updateAlertSettings(
        preDueEnabled: Boolean,
        leadMinutes: Int,
        bubbleEnabled: Boolean,
        adventureEnabled: Boolean,
        respectDnd: Boolean,
        deliveryMode: String
    ) {
        context.dataStore.edit {
            it[Keys.PRE_DUE_ENABLED] = preDueEnabled
            it[Keys.PRE_DUE_LEAD_MIN] = leadMinutes
            it[Keys.BUBBLE_ENABLED] = bubbleEnabled
            it[Keys.ADVENTURE_ALERT_ENABLED] = adventureEnabled
            it[Keys.RESPECT_DND] = respectDnd
            it[Keys.DELIVERY_MODE] = deliveryMode
        }
    }

    suspend fun updateBedtime(hour: Int, minute: Int, forceTwilight: Boolean) {
        context.dataStore.edit {
            it[Keys.BEDTIME_HOUR] = hour
            it[Keys.BEDTIME_MIN] = minute
            it[Keys.FORCE_TWILIGHT] = forceTwilight
        }
    }

    suspend fun updateWeatherLocation(city: String, lat: Double, lon: Double) {
        context.dataStore.edit {
            it[Keys.WEATHER_CITY] = city
            it[Keys.WEATHER_LAT] = lat
            it[Keys.WEATHER_LON] = lon
        }
    }

    suspend fun updateCachedWeather(code: Int, tempCelsius: Double, isRainy: Boolean, syncedAtMillis: Long) {
        context.dataStore.edit {
            it[Keys.WEATHER_CODE] = code
            it[Keys.WEATHER_TEMP] = tempCelsius
            it[Keys.WEATHER_RAINY] = isRainy
            it[Keys.WEATHER_SYNC_MS] = syncedAtMillis
        }
    }

    suspend fun updateDailyPrompt(text: String, epochDay: Long) {
        context.dataStore.edit {
            it[Keys.DAILY_PROMPT] = text
            it[Keys.PROMPT_EPOCH_DAY] = epochDay
        }
    }

    suspend fun setProUnlocked(unlocked: Boolean) {
        context.dataStore.edit { it[Keys.PRO_UNLOCKED] = unlocked }
    }

    suspend fun saveUserProfileJson(profileJson: String) {
        context.dataStore.edit { it[Keys.USER_PROFILE_JSON] = profileJson }
    }

    suspend fun saveUserProfiles(profilesJson: String, activeProfileId: String?) {
        context.dataStore.edit {
            it[Keys.USER_PROFILES_JSON] = profilesJson
            if (activeProfileId != null) {
                it[Keys.ACTIVE_PROFILE_ID] = activeProfileId
            } else {
                it.remove(Keys.ACTIVE_PROFILE_ID)
            }
        }
    }

    suspend fun updateFocusShieldSettings(
        enabled: Boolean,
        autoDnd: Boolean,
        disabledPackagesCsv: String
    ) {
        context.dataStore.edit {
            it[Keys.FOCUS_SHIELD_ENABLED] = enabled
            it[Keys.FOCUS_AUTO_DND] = autoDnd
            it[Keys.DISABLED_SHIELD_PKGS] = disabledPackagesCsv
        }
    }

    suspend fun setActiveFocusSession(
        taskId: Long?,
        taskTitle: String?,
        endsAtMillis: Long?,
        breakUntilMillis: Long? = null
    ) {
        context.dataStore.edit {
            if (taskId != null && taskTitle != null && endsAtMillis != null) {
                it[Keys.ACTIVE_FOCUS_TASK_ID] = taskId
                it[Keys.ACTIVE_FOCUS_TITLE] = taskTitle
                it[Keys.ACTIVE_FOCUS_ENDS_AT] = endsAtMillis
            } else {
                it.remove(Keys.ACTIVE_FOCUS_TASK_ID)
                it.remove(Keys.ACTIVE_FOCUS_TITLE)
                it.remove(Keys.ACTIVE_FOCUS_ENDS_AT)
            }
            if (breakUntilMillis != null) {
                it[Keys.FOCUS_BREAK_UNTIL] = breakUntilMillis
            } else {
                it.remove(Keys.FOCUS_BREAK_UNTIL)
            }
        }
    }

    suspend fun setUpdateRepoSlug(repoSlug: String) {
        context.dataStore.edit { it[Keys.UPDATE_REPO_SLUG] = repoSlug.trim() }
    }

    suspend fun setExperienceMode(mode: AppExperienceMode) {
        context.dataStore.edit { it[Keys.EXPERIENCE_MODE] = mode.name }
    }

    suspend fun setProDarkTheme(dark: Boolean) {
        context.dataStore.edit { it[Keys.PRO_DARK_THEME] = dark }
    }
}
