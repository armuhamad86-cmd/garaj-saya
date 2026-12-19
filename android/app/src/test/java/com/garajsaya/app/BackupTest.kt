package com.garajsaya.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.garajsaya.app.data.AppDatabase
import com.garajsaya.app.data.Backup
import com.garajsaya.app.data.BackupException
import com.garajsaya.app.data.FuelRecord
import com.garajsaya.app.data.MaintenanceRecord
import com.garajsaya.app.data.Reminder
import com.garajsaya.app.data.Vehicle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BackupTest {
    private val db = AppDatabase.get(ApplicationProvider.getApplicationContext())

    @Before fun clear(): Unit = runBlocking { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { db.clearAllTables() } }

    @Test fun roundTripRestoresEverythingExactly(): Unit = runBlocking {
        val vid = db.vehicleDao().upsert(Vehicle(name = "Myvi", plateNumber = "VKA 1", year = null, roadTaxExpiry = 20800, nextServiceMileage = 50000, notes = "nota \"petik\" / ü"))
        db.vehicleDao().upsert(Vehicle(name = "Kosong", plateNumber = "X 1"))
        db.maintenanceDao().upsert(MaintenanceRecord(vehicleId = vid, date = 20700, category = "TYRE", title = "Tayar", mileage = null, cost = 760.5))
        db.fuelDao().upsert(FuelRecord(vehicleId = vid, date = 20701, liters = 30.25, cost = 62.01, mileage = 48000, fullTank = false))
        db.reminderDao().upsert(Reminder(vehicleId = null, title = "Lesen", date = 20900))
        db.reminderDao().upsert(Reminder(vehicleId = vid, title = "Puspakom", date = 20850, done = true))

        val before = listOf(db.vehicleDao().getAll(), db.maintenanceDao().getAll(), db.fuelDao().getAll(), db.reminderDao().getAll())
        val (json, summary) = Backup.export(db)
        assertEquals(2, summary.vehicles)

        // Wipe and change data, then restore
        db.vehicleDao().deleteAll()
        db.vehicleDao().upsert(Vehicle(name = "Lain", plateNumber = "Z 9"))
        val restored = Backup.import(db, json)
        assertEquals(summary, restored)

        val after = listOf(db.vehicleDao().getAll(), db.maintenanceDao().getAll(), db.fuelDao().getAll(), db.reminderDao().getAll())
        assertEquals(before.map { it.toSet() }, after.map { it.toSet() })
    }

    @Test fun invalidFileLeavesDataUntouched(): Unit = runBlocking {
        db.vehicleDao().upsert(Vehicle(name = "Kekal", plateNumber = "K 1"))
        assertThrows(BackupException::class.java) { runBlocking { Backup.import(db, "bukan json") } }
        assertThrows(BackupException::class.java) { runBlocking { Backup.import(db, """{"app":"Lain"}""") } }
        assertThrows(BackupException::class.java) {
            runBlocking { Backup.import(db, """{"app":"GarajSaya","format":1,"vehicles":[{"id":1}]}""") }
        }
        assertEquals(listOf("Kekal"), db.vehicleDao().getAll().map { it.name })
    }

    /** A backup made by the iPhone web app must restore on Android. */
    @Test fun importsBackupFromWebApp(): Unit = runBlocking {
        val f = java.io.File("../../web-tests/out/web-export.json")
        org.junit.Assume.assumeTrue("web export not generated yet", f.exists())
        val summary = Backup.import(db, f.readText())
        assertEquals(summary.vehicles, db.vehicleDao().getAll().size)
        org.junit.Assert.assertTrue(summary.vehicles >= 4 && summary.maintenance >= 6 && summary.fuel >= 3 && summary.reminders >= 1)
        val added = db.vehicleDao().getAll().first { it.name == "Axia Baru" }
        assertEquals("BKK 5566", added.plateNumber)
        assertEquals(java.time.LocalDate.now().plusYears(1).toEpochDay(), added.roadTaxExpiry)
    }
}
