package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubjectEntity::class,
        StudySessionEntity::class,
        PlannedBlockEntity::class,
        StudyTaskEntity::class,
        SubtaskEntity::class,
        BlockedAppRuleEntity::class,
        BlockingScheduleEntity::class,
        EmergencyUnlockLogEntity::class,
        FriendEntity::class,
        StudyRoomEntity::class,
        RoomParticipantEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CadenceDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun plannedBlockDao(): PlannedBlockDao
    abstract fun taskDao(): TaskDao
    abstract fun blockingDao(): BlockingDao
    abstract fun socialDao(): SocialDao

    companion object {
        @Volatile
        private var INSTANCE: CadenceDatabase? = null

        // Structured migration registry for safe schema evolution in future releases
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reserved for future schema migrations without destructive resets
            }
        }

        fun getInstance(context: Context): CadenceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CadenceDatabase::class.java,
                    "cadence_study.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
