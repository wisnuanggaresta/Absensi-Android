package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SchoolConfigEntity::class,
        AccountEntity::class,
        AttendanceEntity::class,
        G7kaihLogEntity::class,
        LeaveRequestEntity::class,
        NameCorrectionEntity::class,
        LibraryBookEntity::class,
        LibraryLoanEntity::class,
        LibraryVisitEntity::class,
        SchoolMessageEntity::class,
        DeviceScanEventEntity::class,
        PendingSyncEntity::class,
        LocalSessionEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun schoolDao(): SchoolDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE school_config ADD COLUMN subuhEndTime TEXT NOT NULL DEFAULT '05:30'")
                db.execSQL("ALTER TABLE school_config ADD COLUMN dzuhurEndTime TEXT NOT NULL DEFAULT '14:55'")
                db.execSQL("ALTER TABLE school_config ADD COLUMN asharEndTime TEXT NOT NULL DEFAULT '17:40'")
                db.execSQL("ALTER TABLE school_config ADD COLUMN maghribEndTime TEXT NOT NULL DEFAULT '18:55'")
                db.execSQL("ALTER TABLE school_config ADD COLUMN isyaEndTime TEXT NOT NULL DEFAULT '23:59'")
                db.execSQL("ALTER TABLE school_config ADD COLUMN ibadahTimeLockEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE school_config ADD COLUMN makanSehatStart TEXT NOT NULL DEFAULT '06:00'")
                db.execSQL("ALTER TABLE school_config ADD COLUMN makanSehatEnd TEXT NOT NULL DEFAULT '20:00'")
                db.execSQL("ALTER TABLE school_config ADD COLUMN makanSehatTimeLockEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS school_config_new (
                        id TEXT NOT NULL PRIMARY KEY,
                        bootstrapAdminEmail TEXT NOT NULL,
                        schoolName TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        geofenceRadiusMeters REAL NOT NULL,
                        checkInStart TEXT NOT NULL,
                        checkInEnd TEXT NOT NULL,
                        checkOutStart TEXT NOT NULL,
                        checkOutEnd TEXT NOT NULL,
                        dzuhurAttendanceEnabled INTEGER NOT NULL,
                        prayerRegion TEXT NOT NULL,
                        subuhTime TEXT NOT NULL,
                        dzuhurTime TEXT NOT NULL,
                        asharTime TEXT NOT NULL,
                        maghribTime TEXT NOT NULL,
                        isyaTime TEXT NOT NULL,
                        subuhEndTime TEXT NOT NULL,
                        dzuhurEndTime TEXT NOT NULL,
                        asharEndTime TEXT NOT NULL,
                        maghribEndTime TEXT NOT NULL,
                        isyaEndTime TEXT NOT NULL,
                        ibadahTimeLockEnabled INTEGER NOT NULL,
                        bangunPagiStart TEXT NOT NULL,
                        bangunPagiEnd TEXT NOT NULL,
                        makanPagiStart TEXT NOT NULL DEFAULT '05:30',
                        makanPagiEnd TEXT NOT NULL DEFAULT '08:30',
                        makanPagiTimeLockEnabled INTEGER NOT NULL DEFAULT 1,
                        makanSiangStart TEXT NOT NULL DEFAULT '11:30',
                        makanSiangEnd TEXT NOT NULL DEFAULT '14:00',
                        makanSiangTimeLockEnabled INTEGER NOT NULL DEFAULT 1,
                        makanMalamStart TEXT NOT NULL DEFAULT '18:00',
                        makanMalamEnd TEXT NOT NULL DEFAULT '20:30',
                        makanMalamTimeLockEnabled INTEGER NOT NULL DEFAULT 1,
                        tidurCepatStart TEXT NOT NULL,
                        tidurCepatEnd TEXT NOT NULL,
                        g7kaihTimeLockEnabled INTEGER NOT NULL,
                        g7kaihReminderEnabled INTEGER NOT NULL,
                        g7kaihMorningAlarmTime TEXT NOT NULL,
                        g7kaihNightAlarmTime TEXT NOT NULL,
                        driveBridgeUrl TEXT NOT NULL,
                        driveBridgeSecret TEXT NOT NULL,
                        healthyMenuJson TEXT NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO school_config_new (
                        id, bootstrapAdminEmail, schoolName, latitude, longitude, geofenceRadiusMeters,
                        checkInStart, checkInEnd, checkOutStart, checkOutEnd, dzuhurAttendanceEnabled,
                        prayerRegion, subuhTime, dzuhurTime, asharTime, maghribTime, isyaTime,
                        subuhEndTime, dzuhurEndTime, asharEndTime, maghribEndTime, isyaEndTime,
                        ibadahTimeLockEnabled, bangunPagiStart, bangunPagiEnd,
                        tidurCepatStart, tidurCepatEnd, g7kaihTimeLockEnabled, g7kaihReminderEnabled,
                        g7kaihMorningAlarmTime, g7kaihNightAlarmTime, driveBridgeUrl, driveBridgeSecret,
                        healthyMenuJson, updatedAtMillis
                    )
                    SELECT
                        id, bootstrapAdminEmail, schoolName, latitude, longitude, geofenceRadiusMeters,
                        checkInStart, checkInEnd, checkOutStart, checkOutEnd, dzuhurAttendanceEnabled,
                        prayerRegion, subuhTime, dzuhurTime, asharTime, maghribTime, isyaTime,
                        subuhEndTime, dzuhurEndTime, asharEndTime, maghribEndTime, isyaEndTime,
                        ibadahTimeLockEnabled, bangunPagiStart, bangunPagiEnd,
                        tidurCepatStart, tidurCepatEnd, g7kaihTimeLockEnabled, g7kaihReminderEnabled,
                        g7kaihMorningAlarmTime, g7kaihNightAlarmTime, driveBridgeUrl, driveBridgeSecret,
                        healthyMenuJson, updatedAtMillis
                    FROM school_config
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE school_config")
                db.execSQL("ALTER TABLE school_config_new RENAME TO school_config")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE school_config ADD COLUMN nonIslamIbadahStart TEXT NOT NULL DEFAULT '05:00'")
                db.execSQL("ALTER TABLE school_config ADD COLUMN nonIslamIbadahEnd TEXT NOT NULL DEFAULT '21:00'")
                db.execSQL("ALTER TABLE school_config ADD COLUMN nonIslamTimeLockEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "upt_smpn3_ponggok.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
