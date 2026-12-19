package com.garajsaya.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Vehicle::class, MaintenanceRecord::class, FuelRecord::class, Reminder::class, Deletion::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vehicleDao(): VehicleDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun fuelDao(): FuelDao
    abstract fun reminderDao(): ReminderDao
    abstract fun deletionDao(): DeletionDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        /** v1.3.0: sync needs a change time on every record and a list of deletions. Existing data is kept. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (table in listOf("vehicles", "maintenance", "fuel", "reminders"))
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS `deletions` (`kind` TEXT NOT NULL, `id` INTEGER NOT NULL, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`kind`, `id`))")
            }
        }

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "garaj.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { instance = it }
        }
    }
}
