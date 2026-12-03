package com.pebbly.app.core.database

import com.pebbly.app.domain.routine.UserRoutineProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PebblyBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val petState: PetStateEntity?,
    val tasks: List<TaskEntity>,
    val routines: List<RoutineTemplateEntity>,
    val habitatItems: List<HabitatItemEntity>,
    val postcards: List<PostcardEntity>,
    val userProfile: UserRoutineProfile? = null,
    val userProfiles: List<UserRoutineProfile> = emptyList(),
    val activeProfileId: String? = null,
    val diaryEntries: List<DiaryEntryEntity> = emptyList()
)

class JsonBackupManager(
    private val db: PebblyDatabase,
    private val preferences: PreferencesRepository
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportJson(
        userProfile: UserRoutineProfile?,
        userProfiles: List<UserRoutineProfile>,
        activeProfileId: String?
    ): String {
        val payload = PebblyBackupPayload(
            petState = db.petStateDao().getPetStateOnce(),
            tasks = db.taskDao().getAllTasksOnce(),
            routines = db.routineDao().getAllOnce(),
            habitatItems = db.habitatItemDao().getAllOnce(),
            postcards = db.postcardDao().getAllOnce(),
            userProfile = userProfile,
            userProfiles = userProfiles,
            activeProfileId = activeProfileId,
            diaryEntries = db.diaryDao().getAllOnce()
        )
        return json.encodeToString(payload)
    }

    suspend fun importJson(rawJson: String): Result<Int> = runCatching {
        val payload = json.decodeFromString<PebblyBackupPayload>(rawJson)
        db.taskDao().deleteAll()
        db.routineDao().deleteAll()
        db.postcardDao().deleteAll()
        db.diaryDao().deleteAll()

        payload.petState?.let { db.petStateDao().upsert(it) }
        if (payload.tasks.isNotEmpty()) db.taskDao().insertAll(payload.tasks)
        if (payload.routines.isNotEmpty()) db.routineDao().insertAll(payload.routines)
        if (payload.habitatItems.isNotEmpty()) db.habitatItemDao().insertAll(payload.habitatItems)
        if (payload.postcards.isNotEmpty()) db.postcardDao().insertAll(payload.postcards)
        if (payload.diaryEntries.isNotEmpty()) db.diaryDao().insertAll(payload.diaryEntries)
        if (payload.userProfiles.isNotEmpty()) {
            preferences.saveUserProfiles(
                json.encodeToString(payload.userProfiles.take(3)),
                payload.activeProfileId ?: payload.userProfiles.first().id
            )
        } else {
            payload.userProfile?.let { preferences.saveUserProfileJson(json.encodeToString(it)) }
        }
        payload.tasks.size
    }
}
