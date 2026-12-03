package com.pebbly.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE scheduledDateEpochDay = :epochDay ORDER BY isCompleted ASC, id DESC")
    fun observeTasksForDay(epochDay: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY scheduledDateEpochDay ASC, isCompleted ASC, id DESC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE scheduledDateEpochDay = :epochDay")
    suspend fun getTasksForDayOnce(epochDay: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND dueMinuteOfDay IS NOT NULL AND scheduledDateEpochDay >= :fromEpochDay")
    suspend fun getUpcomingAlertableTasksOnce(fromEpochDay: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TaskEntity?

    @Query("SELECT DISTINCT scheduledDateEpochDay FROM tasks WHERE isCompleted = 1")
    fun observeActiveCompletedDays(): Flow<List<Long>>

    @Query("SELECT DISTINCT scheduledDateEpochDay FROM tasks WHERE isCompleted = 0")
    fun observeScheduledDays(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<TaskEntity>)

    @Update
    suspend fun update(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM tasks WHERE routineTemplateId IS NOT NULL AND isCompleted = 0")
    suspend fun getUncompletedRoutineTasksOnce(): List<TaskEntity>

    @Query("DELETE FROM tasks WHERE isRoutineAnchor = 1 AND isCompleted = 0 AND routineTemplateId IN (SELECT id FROM routine_templates WHERE source = :source) AND scheduledDateEpochDay >= :fromEpochDay")
    suspend fun deleteFutureUncompletedByRoutineSource(source: String, fromEpochDay: Long)

    @Query("DELETE FROM tasks WHERE routineTemplateId IS NOT NULL AND isCompleted = 0")
    suspend fun deleteAllUncompletedRoutineTasks()

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}

@Dao
interface RoutineTemplateDao {
    @Query("SELECT * FROM routine_templates WHERE active = 1")
    fun observeActiveRoutines(): Flow<List<RoutineTemplateEntity>>

    @Query("SELECT * FROM routine_templates WHERE active = 1")
    suspend fun getActiveRoutinesOnce(): List<RoutineTemplateEntity>

    @Query("SELECT * FROM routine_templates")
    suspend fun getAllOnce(): List<RoutineTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(routine: RoutineTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(routines: List<RoutineTemplateEntity>)

    @Query("DELETE FROM routine_templates WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM routine_templates WHERE source = :source")
    suspend fun deleteBySource(source: String)

    @Query("DELETE FROM routine_templates")
    suspend fun deleteAll()
}

@Dao
interface PetStateDao {
    @Query("SELECT * FROM pet_state WHERE id = 1")
    fun observePetState(): Flow<PetStateEntity?>

    @Query("SELECT * FROM pet_state WHERE id = 1")
    suspend fun getPetStateOnce(): PetStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(petState: PetStateEntity)
}

@Dao
interface HabitatItemDao {
    @Query("SELECT * FROM habitat_items ORDER BY pebbleCost ASC")
    fun observeItems(): Flow<List<HabitatItemEntity>>

    @Query("SELECT * FROM habitat_items")
    suspend fun getAllOnce(): List<HabitatItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<HabitatItemEntity>)

    @Update
    suspend fun update(item: HabitatItemEntity)

    @Query("UPDATE habitat_items SET equipped = 0 WHERE slot = :slot")
    suspend fun unequipSlot(slot: String)
}

@Dao
interface PostcardDao {
    @Query("SELECT * FROM postcards ORDER BY discoveredAtEpochMillis DESC")
    fun observePostcards(): Flow<List<PostcardEntity>>

    @Query("SELECT * FROM postcards")
    suspend fun getAllOnce(): List<PostcardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(postcard: PostcardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(postcards: List<PostcardEntity>)

    @Query("DELETE FROM postcards")
    suspend fun deleteAll()
}

@Dao
interface PebbleLedgerDao {
    @Query("SELECT * FROM pebble_ledger ORDER BY createdAtEpochMillis DESC LIMIT 50")
    fun observeRecent(): Flow<List<PebbleLedgerEntity>>

    @Insert
    suspend fun insert(entry: PebbleLedgerEntity)
}

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diary_entries ORDER BY entryDateEpochDay DESC, updatedAtEpochMillis DESC")
    fun observeAllEntries(): Flow<List<DiaryEntryEntity>>

    @Query("SELECT * FROM diary_entries")
    suspend fun getAllOnce(): List<DiaryEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DiaryEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<DiaryEntryEntity>)

    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM diary_entries")
    suspend fun deleteAll()
}
