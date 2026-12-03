package com.pebbly.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class PebblyConverters {
    @TypeConverter fun fromEffortTier(value: EffortTier): String = value.name
    @TypeConverter fun toEffortTier(value: String): EffortTier = EffortTier.valueOf(value)

    @TypeConverter fun fromTaskCategory(value: TaskCategory): String = value.name
    @TypeConverter fun toTaskCategory(value: String): TaskCategory = TaskCategory.valueOf(value)

    @TypeConverter fun fromEnergyLevel(value: EnergyLevel): String = value.name
    @TypeConverter fun toEnergyLevel(value: String): EnergyLevel = EnergyLevel.valueOf(value)

    @TypeConverter fun fromTimeSlot(value: TimeSlot): String = value.name
    @TypeConverter fun toTimeSlot(value: String): TimeSlot = TimeSlot.valueOf(value)

    @TypeConverter fun fromPetSpecies(value: PetSpecies): String = value.name
    @TypeConverter fun toPetSpecies(value: String): PetSpecies = when (value) {
        "CAPYBARA" -> PetSpecies.PUPPY
        "FOX" -> PetSpecies.CAT
        "SPROUT" -> PetSpecies.PENGUIN
        else -> runCatching { PetSpecies.valueOf(value) }.getOrDefault(PetSpecies.PUPPY)
    }

    @TypeConverter fun fromRecurrenceType(value: RecurrenceType): String = value.name
    @TypeConverter fun toRecurrenceType(value: String): RecurrenceType = RecurrenceType.valueOf(value)
}

@Database(
    entities = [
        TaskEntity::class,
        RoutineTemplateEntity::class,
        PetStateEntity::class,
        HabitatItemEntity::class,
        PostcardEntity::class,
        PebbleLedgerEntity::class,
        DiaryEntryEntity::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(PebblyConverters::class)
abstract class PebblyDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun routineDao(): RoutineTemplateDao
    abstract fun petStateDao(): PetStateDao
    abstract fun habitatItemDao(): HabitatItemDao
    abstract fun postcardDao(): PostcardDao
    abstract fun pebbleLedgerDao(): PebbleLedgerDao
    abstract fun diaryDao(): DiaryDao

    companion object {
        @Volatile
        private var INSTANCE: PebblyDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE routine_templates ADD COLUMN daysOfWeekCsv TEXT NOT NULL DEFAULT '1,2,3,4,5,6,7'"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE routine_templates ADD COLUMN source TEXT NOT NULL DEFAULT 'MANUAL'"
                )
                db.execSQL(
                    "ALTER TABLE routine_templates ADD COLUMN alertsEnabled INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE tasks ADD COLUMN isRoutineAnchor INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE routine_templates ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE routine_templates ADD COLUMN recurrenceType TEXT NOT NULL DEFAULT 'WEEKLY'")
                db.execSQL("ALTER TABLE routine_templates ADD COLUMN anchorEpochDay INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE routine_templates ADD COLUMN weekOfMonthCsv TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `diary_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entryDateEpochDay` INTEGER NOT NULL,
                        `tag` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `updatedAtEpochMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): PebblyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PebblyDatabase::class.java,
                    "pebbly.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build().also { db ->
                    INSTANCE = db
                    CoroutineScope(Dispatchers.IO).launch {
                        seedDefaultsIfNeeded(db)
                    }
                }
            }
        }

        suspend fun seedDefaultsIfNeeded(db: PebblyDatabase) {
            if (db.petStateDao().getPetStateOnce() == null) {
                db.petStateDao().upsert(
                    PetStateEntity(
                        id = 1,
                        lastActiveEpochDay = LocalDate.now().toEpochDay()
                    )
                )
            }
            if (db.habitatItemDao().getAllOnce().isEmpty()) {
                db.habitatItemDao().insertAll(defaultShopItems())
            }
        }

        fun defaultShopItems(): List<HabitatItemEntity> = listOf(
            HabitatItemEntity(
                id = "plant_monstera",
                name = "Potted Monstera",
                description = "Adds leafy warmth to the corner.",
                slot = "DECOR",
                pebbleCost = 6,
                iconGlyph = "🪴",
                unlocked = true,
                equipped = true
            ),
            HabitatItemEntity(
                id = "fairy_lights",
                name = "Fairy Lights",
                description = "Warm golden glow across your nest.",
                slot = "DECOR",
                pebbleCost = 10,
                iconGlyph = "✨"
            ),
            HabitatItemEntity(
                id = "cozy_rug",
                name = "Woven Oat Rug",
                description = "Soft circular rug for afternoon naps.",
                slot = "DECOR",
                pebbleCost = 8,
                iconGlyph = "🧶"
            ),
            HabitatItemEntity(
                id = "bookshelf",
                name = "Mini Bookshelf",
                description = "Tiny oak shelf for field notes.",
                slot = "DECOR",
                pebbleCost = 14,
                sparkCost = 1,
                iconGlyph = "📚"
            ),
            HabitatItemEntity(
                id = "round_glasses",
                name = "Round Glasses",
                description = "Scholarly Work & Study accessory.",
                slot = "GEAR",
                pebbleCost = 8,
                iconGlyph = "👓"
            ),
            HabitatItemEntity(
                id = "sage_bandana",
                name = "Sage Bandana",
                description = "Outdoorsy Health & Movement gear.",
                slot = "GEAR",
                pebbleCost = 8,
                iconGlyph = "🧣"
            ),
            HabitatItemEntity(
                id = "cozy_beret",
                name = "Cozy Beret",
                description = "Creative Rest & Personal headwear.",
                slot = "GEAR",
                pebbleCost = 12,
                sparkCost = 1,
                iconGlyph = "🎨"
            )
        )
    }
}
