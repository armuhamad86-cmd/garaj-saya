package com.garajsaya.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Vehicle>>

    @Query("SELECT * FROM vehicles")
    suspend fun getAll(): List<Vehicle>

    @Query("SELECT * FROM vehicles WHERE id = :id")
    suspend fun get(id: Long): Vehicle?

    @Upsert
    suspend fun upsert(v: Vehicle): Long

    @Delete
    suspend fun delete(v: Vehicle)

    @Query("DELETE FROM vehicles")
    suspend fun deleteAll()

    @Query("UPDATE vehicles SET mileage = :mileage WHERE id = :id AND mileage < :mileage")
    suspend fun bumpMileage(id: Long, mileage: Int)
}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance")
    suspend fun getAll(): List<MaintenanceRecord>

    @Query("DELETE FROM maintenance")
    suspend fun deleteAll()

    @Query("SELECT * FROM maintenance ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<MaintenanceRecord>>

    @Upsert
    suspend fun upsert(r: MaintenanceRecord): Long

    @Delete
    suspend fun delete(r: MaintenanceRecord)
}

@Dao
interface FuelDao {
    @Query("SELECT * FROM fuel")
    suspend fun getAll(): List<FuelRecord>

    @Query("DELETE FROM fuel")
    suspend fun deleteAll()

    @Query("SELECT * FROM fuel ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<FuelRecord>>

    @Upsert
    suspend fun upsert(r: FuelRecord): Long

    @Delete
    suspend fun delete(r: FuelRecord)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY done, date")
    fun observeAll(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<Reminder>

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()

    @Upsert
    suspend fun upsert(r: Reminder): Long

    @Delete
    suspend fun delete(r: Reminder)
}
