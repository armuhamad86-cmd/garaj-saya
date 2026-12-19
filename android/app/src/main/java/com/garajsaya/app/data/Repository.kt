package com.garajsaya.app.data

import androidx.room.withTransaction

class Repository(private val db: AppDatabase) {
    private val vehicleDao = db.vehicleDao()
    private val maintenanceDao = db.maintenanceDao()
    private val fuelDao = db.fuelDao()
    private val reminderDao = db.reminderDao()

    val vehicles = vehicleDao.observeAll()
    val maintenance = maintenanceDao.observeAll()
    val fuel = fuelDao.observeAll()
    val reminders = reminderDao.observeAll()

    suspend fun saveVehicle(v: Vehicle) = vehicleDao.upsert(v)
    suspend fun deleteVehicle(v: Vehicle) = vehicleDao.delete(v)

    suspend fun saveMaintenance(r: MaintenanceRecord) = db.withTransaction {
        maintenanceDao.upsert(r)
        r.mileage?.let { vehicleDao.bumpMileage(r.vehicleId, it) }
    }
    suspend fun deleteMaintenance(r: MaintenanceRecord) = maintenanceDao.delete(r)

    suspend fun saveFuel(r: FuelRecord) = db.withTransaction {
        fuelDao.upsert(r)
        r.mileage?.let { vehicleDao.bumpMileage(r.vehicleId, it) }
    }
    suspend fun deleteFuel(r: FuelRecord) = fuelDao.delete(r)

    suspend fun saveReminder(r: Reminder) = reminderDao.upsert(r)
    suspend fun deleteReminder(r: Reminder) = reminderDao.delete(r)
}
