package com.garajsaya.app

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import com.garajsaya.app.data.AppDatabase
import com.garajsaya.app.data.FuelRecord
import com.garajsaya.app.data.MaintenanceRecord
import com.garajsaya.app.data.Reminder
import com.garajsaya.app.data.Repository
import com.garajsaya.app.data.Vehicle
import com.garajsaya.app.sync.AuthException
import com.garajsaya.app.sync.DriveApi
import com.garajsaya.app.sync.SyncCodec
import com.garajsaya.app.sync.SyncData
import com.garajsaya.app.sync.SyncManager
import com.garajsaya.app.sync.SyncMerge
import com.garajsaya.app.sync.TokenProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** In-memory Google Drive shared by the "phones" in a test. */
class FakeDrive : DriveApi {
    var content: String? = null
    var uploads = 0
    var reject = false
    val validTokens = mutableSetOf("t1")
    private fun check(token: String) { if (reject || token !in validTokens) throw AuthException("401") }
    override suspend fun email(token: String) = "saya@gmail.com".also { check(token) }
    override suspend fun find(token: String): String? { check(token); return if (content != null) "f1" else null }
    override suspend fun download(token: String, id: String): String { check(token); return content!! }
    override suspend fun upload(token: String, id: String?, body: String): String { check(token); JSONObject(body); content = body; uploads++; return "f1" }
}

class FakeTokens(var token: String? = "t1") : TokenProvider {
    val invalidated = mutableListOf<String>()
    override suspend fun token(email: String?) = token
    override suspend fun invalidate(token: String) { invalidated += token }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SyncTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val repoRoot = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "sync-tests/vectors.json").exists() }

    private class Phone(ctx: Context, name: String, drive: FakeDrive, val tokens: FakeTokens = FakeTokens()) {
        val db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        val repo = Repository(db)
        val prefs = ctx.getSharedPreferences("sync-$name", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
        val sync = SyncManager(db, prefs, drive, tokens, CoroutineScope(SupervisorJob() + Dispatchers.IO))
        suspend fun names() = db.vehicleDao().getAll().map { it.name }.sorted()
    }

    /* ---------- the shared merge cases (same file the web app is tested with) ---------- */
    @Test fun sharedVectors() {
        val root = JSONObject(File(repoRoot, "sync-tests/vectors.json").readText())
        val cases = root.getJSONArray("cases")
        fun data(o: JSONObject) = SyncData.fromJson(o)
        fun compact(d: SyncData, names: Boolean): JSONObject = JSONObject().apply {
            for (k in SyncData.KINDS) put(k, JSONArray(d[k].map { r ->
                JSONArray().put(r.getLong("id")).put(r.optLong("updatedAt")).apply { if (names && k == "vehicles") put(r.getString("name")) }
            }))
            put("deletions", JSONArray(d.deletions.map { JSONArray().put(it.kind).put(it.id).put(it.deletedAt) }))
        }
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val merged = SyncMerge.merge(data(c.getJSONObject("local")), data(c.getJSONObject("remote")))
            val got = compact(merged, c.optBoolean("expectNames"))
            val want = c.getJSONObject("expected")
            for (k in SyncData.KINDS + "deletions")
                assertEquals(c.getString("name") + " / " + k, want.getJSONArray(k).toString(), got.getJSONArray(k).toString())
            assertTrue("idempotent: " + c.getString("name"), SyncMerge.merge(merged, merged).sameAs(merged))
        }
        println("sharedVectors: ${cases.length()} cases passed")
    }

    /* ---------- upgrading from v1.2 keeps all data ---------- */
    @Test fun migrationFromV1KeepsData(): Unit = runBlocking {
        val name = "migrate-test.db"
        ctx.deleteDatabase(name)
        SQLiteDatabase.openOrCreateDatabase(ctx.getDatabasePath(name).apply { parentFile?.mkdirs() }, null).use { d ->
            d.execSQL("CREATE TABLE IF NOT EXISTS `vehicles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `plateNumber` TEXT NOT NULL, `brand` TEXT NOT NULL, `model` TEXT NOT NULL, `year` INTEGER, `type` TEXT NOT NULL, `color` TEXT NOT NULL, `mileage` INTEGER NOT NULL, `roadTaxExpiry` INTEGER, `insuranceExpiry` INTEGER, `insuranceCompany` TEXT NOT NULL, `nextServiceDate` INTEGER, `nextServiceMileage` INTEGER, `notes` TEXT NOT NULL, `accent` INTEGER NOT NULL)")
            d.execSQL("CREATE TABLE IF NOT EXISTS `maintenance` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `vehicleId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `category` TEXT NOT NULL, `title` TEXT NOT NULL, `mileage` INTEGER, `cost` REAL NOT NULL, `workshop` TEXT NOT NULL, `notes` TEXT NOT NULL, FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            d.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_vehicleId` ON `maintenance` (`vehicleId`)")
            d.execSQL("CREATE TABLE IF NOT EXISTS `fuel` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `vehicleId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `liters` REAL NOT NULL, `cost` REAL NOT NULL, `mileage` INTEGER, `fullTank` INTEGER NOT NULL, FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            d.execSQL("CREATE INDEX IF NOT EXISTS `index_fuel_vehicleId` ON `fuel` (`vehicleId`)")
            d.execSQL("CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `vehicleId` INTEGER, `title` TEXT NOT NULL, `date` INTEGER NOT NULL, `notes` TEXT NOT NULL, `done` INTEGER NOT NULL, FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            d.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_vehicleId` ON `reminders` (`vehicleId`)")
            d.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            d.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '28f707d789d8ea90f5492790cbf457ed')")
            d.execSQL("INSERT INTO vehicles VALUES (1,'Myvi Lama','ABC 1','Perodua','Myvi',2015,'CAR','Merah',90000,20800,NULL,'Etiqa',NULL,100000,'',2)")
            d.execSQL("INSERT INTO maintenance VALUES (1,1,20700,'SERVICE','Servis',89000,180.5,'Bengkel','')")
            d.execSQL("INSERT INTO fuel VALUES (1,1,20710,30.0,62.0,89500,1)")
            d.execSQL("INSERT INTO reminders VALUES (1,NULL,'Lesen',20900,'',0)")
            d.version = 1
        }
        val db = Room.databaseBuilder(ctx, AppDatabase::class.java, name).addMigrations(AppDatabase.MIGRATION_1_2).allowMainThreadQueries().build()
        val v = db.vehicleDao().getAll().single()
        assertEquals(listOf("Myvi Lama", "ABC 1", 90000, 0L), listOf(v.name, v.plateNumber, v.mileage, v.updatedAt))
        assertEquals(180.5, db.maintenanceDao().getAll().single().cost, 0.0)
        assertEquals(1, db.fuelDao().getAll().size); assertEquals("Lesen", db.reminderDao().getAll().single().title)
        assertTrue(db.deletionDao().getAll().isEmpty())
        // new records after the upgrade get random ids and a change time
        val repo = Repository(db)
        val id = repo.saveVehicle(Vehicle(name = "Baru", plateNumber = "N 1"))
        assertTrue(id > 1_000_000 && id < (1L shl 53))
        repo.deleteVehicle(v)
        assertEquals(setOf("vehicles:1", "maintenance:1", "fuel:1"), db.deletionDao().getAll().map { "${it.kind}:${it.id}" }.toSet())
        db.close()
    }

    /* ---------- two phones, one Drive ---------- */
    @Test fun twoPhonesStayInSync(): Unit = runBlocking {
        val drive = FakeDrive()
        val a = Phone(ctx, "a", drive); val b = Phone(ctx, "b", drive)
        // Data typed before sync existed, with colliding ids (both counted from 1)
        a.db.vehicleDao().upsert(Vehicle(id = 1, name = "Myvi", plateNumber = "ABC 1234"))
        a.db.maintenanceDao().upsert(MaintenanceRecord(id = 1, vehicleId = 1, date = 20700, category = "SERVICE", title = "Servis", cost = 180.0))
        b.db.vehicleDao().upsert(Vehicle(id = 1, name = "Axia", plateNumber = "XYZ 9"))
        b.db.fuelDao().upsert(FuelRecord(id = 1, vehicleId = 1, date = 20710, liters = 30.0, cost = 60.0))

        assertTrue(a.sync.connect("saya@gmail.com"))
        assertEquals(1, drive.uploads)
        assertTrue(b.sync.connect("saya@gmail.com"))
        assertEquals(listOf("Axia", "Myvi"), b.names())
        val axia = b.db.vehicleDao().getAll().first { it.name == "Axia" }
        assertNotEquals(1L, axia.id)
        assertEquals(axia.id, b.db.fuelDao().getAll().single().vehicleId)
        assertTrue(a.sync.syncNow())
        assertEquals(listOf("Axia", "Myvi"), a.names())
        assertEquals(1, a.db.maintenanceDao().getAll().size); assertEquals(1, a.db.fuelDao().getAll().size)

        // nothing changed -> no upload
        val n = drive.uploads; assertTrue(a.sync.syncNow()); assertEquals(n, drive.uploads)

        // edit on B wins on A
        Thread.sleep(5)
        b.repo.saveVehicle(b.db.vehicleDao().getAll().first { it.name == "Myvi" }.copy(name = "Myvi Ayah"))
        b.sync.syncNow(); a.sync.syncNow()
        assertEquals(listOf("Axia", "Myvi Ayah"), a.names())

        // delete on A removes the car and its fuel on B
        a.repo.deleteVehicle(a.db.vehicleDao().get(axia.id)!!)
        a.sync.syncNow(); b.sync.syncNow()
        assertEquals(listOf("Myvi Ayah"), b.names()); assertTrue(b.db.fuelDao().getAll().isEmpty())

        // different records changed on both phones before syncing: both kept
        val myvi = a.db.vehicleDao().getAll().single().id
        a.repo.saveReminder(Reminder(vehicleId = null, title = "Lesen", date = 20900))
        b.repo.saveFuel(FuelRecord(vehicleId = myvi, date = 20720, liters = 25.0, cost = 50.0, mileage = 91000))
        a.sync.syncNow(); b.sync.syncNow(); a.sync.syncNow()
        for (p in listOf(a, b)) {
            assertEquals(1, p.db.reminderDao().getAll().size); assertEquals(1, p.db.fuelDao().getAll().size)
            assertEquals(91000, p.db.vehicleDao().getAll().single().mileage) // odometer bump travels too
        }
        File(repoRoot, "web-tests/out").mkdirs()
        File(repoRoot, "web-tests/out/android-sync.json").writeText(drive.content!!)
    }

    @Test fun expiredTokenIsRefreshedThenAsksToSignIn(): Unit = runBlocking {
        val drive = FakeDrive(); val tokens = FakeTokens("old")
        val a = Phone(ctx, "c", drive, tokens)
        a.db.vehicleDao().upsert(Vehicle(id = 5, name = "Kancil", plateNumber = "K 1"))
        assertFalse(a.sync.connect("saya@gmail.com"))           // "old" is rejected, provider still hands out "old"
        assertTrue(a.sync.state.value.needsSignIn); assertEquals(listOf("old", "old"), tokens.invalidated)
        assertEquals(1, a.db.vehicleDao().getAll().size)          // data untouched
        tokens.token = "t1"
        assertTrue(a.sync.syncNow()); assertFalse(a.sync.state.value.needsSignIn)
        tokens.token = null
        assertFalse(a.sync.syncNow()); assertTrue(a.sync.state.value.needsSignIn)
        a.sync.disconnect(); assertFalse(a.sync.state.value.connected)
    }

    /** The Drive file written by the web app (web-tests/sync-e2e.test.js) is read correctly. */
    @Test fun readsWebAppSyncFile(): Unit = runBlocking {
        val f = File(repoRoot, "web-tests/out/web-sync.json")
        assumeTrue("run node web-tests/sync-e2e.test.js first", f.exists())
        val drive = FakeDrive().apply { content = f.readText() }
        val p = Phone(ctx, "w", drive)
        assertTrue(p.sync.connect("saya@gmail.com"))
        assertEquals(listOf("Myvi Ayah"), p.names())
        assertEquals("Tukar tayar", p.db.reminderDao().getAll().single().title)
        assertEquals(1, p.db.maintenanceDao().getAll().size); assertEquals(1, p.db.fuelDao().getAll().size)
        assertTrue(p.db.deletionDao().getAll().any { it.kind == "vehicles" })
        // round trip: reading the data back gives the same records as the web wrote
        val web = SyncCodec.decodeFile(f.readText())
        assertTrue(SyncMerge.merge(SyncCodec.read(p.db), web).sameAs(SyncMerge.merge(web, web)))
        assertEquals(drive.uploads, 0) // nothing new on this phone: no upload
    }
}
