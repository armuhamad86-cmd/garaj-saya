package com.garajsaya.app.data

import androidx.room.withTransaction

/** Every save stamps updatedAt and gives new records a random id; every delete leaves a tombstone. */
class Repository(private val db: AppDatabase, private val now: () -> Long = System::currentTimeMillis) {
    private val vehicleDao = db.vehicleDao()
    private val maintenanceDao = db.maintenanceDao()
    private val fuelDao = db.fuelDao()
    private val reminderDao = db.reminderDao()
    private val deletionDao = db.deletionDao()

    /** Called after every local change (sync uses it to upload a few seconds later). */
    @Volatile var onChange: () -> Unit = {}

    val vehicles = vehicleDao.observeAll()
    val maintenance = maintenanceDao.observeAll()
    val fuel = fuelDao.observeAll()
    val reminders = reminderDao.observeAll()

    private fun idOf(id: Long) = if (id == 0L) Ids.new() else id
    private suspend fun <T> change(block: suspend (Long) -> T): T = db.withTransaction { block(now()) }.also { onChange() }

    /** Returns the vehicle's id (a new random one for a new vehicle). */
    suspend fun saveVehicle(v: Vehicle): Long = change { t -> idOf(v.id).also { vehicleDao.upsert(v.copy(id = it, updatedAt = t)) } }

    suspend fun deleteVehicle(v: Vehicle) = change { t ->
        val gone = listOf(Deletion(Deletion.VEHICLES, v.id, t)) +
            maintenanceDao.idsFor(v.id).map { Deletion(Deletion.MAINTENANCE, it, t) } +
            fuelDao.idsFor(v.id).map { Deletion(Deletion.FUEL, it, t) } +
            reminderDao.idsFor(v.id).map { Deletion(Deletion.REMINDERS, it, t) }
        deletionDao.upsert(gone)
        vehicleDao.delete(v) // children go with it (ON DELETE CASCADE)
    }

    suspend fun saveMaintenance(r: MaintenanceRecord): Long = change { t ->
        idOf(r.id).also { id ->
            maintenanceDao.upsert(r.copy(id = id, updatedAt = t))
            r.mileage?.let { vehicleDao.bumpMileage(r.vehicleId, it, t) }
        }
    }
    suspend fun deleteMaintenance(r: MaintenanceRecord) = change { t ->
        deletionDao.upsert(listOf(Deletion(Deletion.MAINTENANCE, r.id, t))); maintenanceDao.delete(r)
    }

    suspend fun saveFuel(r: FuelRecord): Long = change { t ->
        idOf(r.id).also { id ->
            fuelDao.upsert(r.copy(id = id, updatedAt = t))
            r.mileage?.let { vehicleDao.bumpMileage(r.vehicleId, it, t) }
        }
    }
    suspend fun deleteFuel(r: FuelRecord) = change { t ->
        deletionDao.upsert(listOf(Deletion(Deletion.FUEL, r.id, t))); fuelDao.delete(r)
    }

    suspend fun saveReminder(r: Reminder): Long = change { t -> idOf(r.id).also { reminderDao.upsert(r.copy(id = it, updatedAt = t)) } }
    suspend fun deleteReminder(r: Reminder) = change { t ->
        deletionDao.upsert(listOf(Deletion(Deletion.REMINDERS, r.id, t))); reminderDao.delete(r)
    }
}
