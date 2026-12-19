package com.garajsaya.app.data

import com.garajsaya.app.util.t
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

data class BackupSummary(val vehicles: Int, val maintenance: Int, val fuel: Int, val reminders: Int) {
    override fun toString() = t("$vehicles kenderaan, $maintenance rekod servis, $fuel rekod minyak, $reminders peringatan", "$vehicles vehicles, $maintenance service records, $fuel fuel records, $reminders reminders")
}

class BackupException(message: String) : Exception(message)

/** JSON backup of the whole database. Restoring replaces everything. */
object Backup {
    private const val APP = "GarajSaya"
    private const val FORMAT = 1

    suspend fun export(db: AppDatabase): Pair<String, BackupSummary> {
        val v = db.vehicleDao().getAll()
        val m = db.maintenanceDao().getAll()
        val f = db.fuelDao().getAll()
        val r = db.reminderDao().getAll()
        val json = JSONObject()
            .put("app", APP)
            .put("format", FORMAT)
            .put("exportedAt", System.currentTimeMillis())
            .put("vehicles", JSONArray(v.map { it.toJson() }))
            .put("maintenance", JSONArray(m.map { it.toJson() }))
            .put("fuel", JSONArray(f.map { it.toJson() }))
            .put("reminders", JSONArray(r.map { it.toJson() }))
        return json.toString(2) to BackupSummary(v.size, m.size, f.size, r.size)
    }

    /** Parses everything first; the database is only touched if the whole file is valid.
     *  Restored records count as just edited and the replaced ones as deleted, so a restore also wins on synced devices. */
    suspend fun import(db: AppDatabase, text: String, now: Long = System.currentTimeMillis()): BackupSummary {
        val root = try { JSONObject(text) } catch (e: Exception) { throw BackupException(t("Fail ini bukan fail sandaran yang sah.", "This is not a valid backup file.")) }
        if (root.optString("app") != APP) throw BackupException(t("Fail ini bukan sandaran Garaj Saya.", "This is not a Garaj Saya backup."))
        if (root.optInt("format") > FORMAT) throw BackupException(t("Sandaran ini daripada versi app yang lebih baharu. Sila kemas kini app.", "This backup is from a newer app version. Please update the app."))
        val (vehicles, maintenance, fuel, reminders) = try {
            Parsed(
                root.objs("vehicles").map(::vehicle).map { it.copy(updatedAt = now) },
                root.objs("maintenance").map(::maintenance).map { it.copy(updatedAt = now) },
                root.objs("fuel").map(::fuel).map { it.copy(updatedAt = now) },
                root.objs("reminders").map(::reminder).map { it.copy(updatedAt = now) },
            )
        } catch (e: Exception) {
            throw BackupException(t("Fail sandaran rosak atau tidak lengkap.", "The backup file is damaged or incomplete."))
        }
        val ids = vehicles.map { it.id }.toSet()
        db.withTransaction {
            fun gone(kind: String, old: List<Long>, new: List<Long>) = (old - new.toSet()).map { Deletion(kind, it, now) }
            db.deletionDao().upsert(
                gone(Deletion.VEHICLES, db.vehicleDao().getAll().map { it.id }, vehicles.map { it.id }) +
                gone(Deletion.MAINTENANCE, db.maintenanceDao().getAll().map { it.id }, maintenance.map { it.id }) +
                gone(Deletion.FUEL, db.fuelDao().getAll().map { it.id }, fuel.map { it.id }) +
                gone(Deletion.REMINDERS, db.reminderDao().getAll().map { it.id }, reminders.map { it.id })
            )
            db.reminderDao().deleteAll(); db.fuelDao().deleteAll(); db.maintenanceDao().deleteAll(); db.vehicleDao().deleteAll()
            vehicles.forEach { db.vehicleDao().upsert(it) }
            maintenance.filter { it.vehicleId in ids }.forEach { db.maintenanceDao().upsert(it) }
            fuel.filter { it.vehicleId in ids }.forEach { db.fuelDao().upsert(it) }
            reminders.filter { it.vehicleId == null || it.vehicleId in ids }.forEach { db.reminderDao().upsert(it) }
        }
        return BackupSummary(vehicles.size, maintenance.size, fuel.size, reminders.size)
    }

    private data class Parsed(
        val v: List<Vehicle>, val m: List<MaintenanceRecord>, val f: List<FuelRecord>, val r: List<Reminder>
    )

    /* ---- encode ---- */
    private fun JSONObject.opt(key: String, value: Any?) = put(key, value ?: JSONObject.NULL)

    internal fun Vehicle.toJson() = JSONObject()
        .put("id", id).put("name", name).put("plateNumber", plateNumber).put("brand", brand).put("model", model)
        .opt("year", year).put("type", type).put("color", color).put("mileage", mileage)
        .opt("roadTaxExpiry", roadTaxExpiry?.let(::iso)).opt("insuranceExpiry", insuranceExpiry?.let(::iso))
        .put("insuranceCompany", insuranceCompany).opt("nextServiceDate", nextServiceDate?.let(::iso))
        .opt("nextServiceMileage", nextServiceMileage).put("notes", notes).put("accent", accent)

    internal fun MaintenanceRecord.toJson() = JSONObject()
        .put("id", id).put("vehicleId", vehicleId).put("date", iso(date)).put("category", category).put("title", title)
        .opt("mileage", mileage).put("cost", cost).put("workshop", workshop).put("notes", notes)

    internal fun FuelRecord.toJson() = JSONObject()
        .put("id", id).put("vehicleId", vehicleId).put("date", iso(date)).put("liters", liters).put("cost", cost)
        .opt("mileage", mileage).put("fullTank", fullTank)

    internal fun Reminder.toJson() = JSONObject()
        .put("id", id).opt("vehicleId", vehicleId).put("title", title).put("date", iso(date))
        .put("notes", notes).put("done", done)

    // Dates are stored as ISO strings (2026-12-19) so the file stays readable.
    internal fun iso(epochDay: Long) = java.time.LocalDate.ofEpochDay(epochDay).toString()

    /* ---- decode ---- */
    private fun JSONObject.objs(key: String): List<JSONObject> =
        optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList()
    private fun JSONObject.longOrNull(k: String) = if (isNull(k)) null else getLong(k)
    private fun JSONObject.intOrNull(k: String) = if (isNull(k)) null else getInt(k)
    private fun JSONObject.dateOrNull(k: String) = if (isNull(k)) null else java.time.LocalDate.parse(getString(k)).toEpochDay()
    private fun JSONObject.date(k: String) = java.time.LocalDate.parse(getString(k)).toEpochDay()

    internal fun vehicle(o: JSONObject) = Vehicle(
        id = o.getLong("id"), name = o.getString("name"), plateNumber = o.getString("plateNumber"),
        brand = o.optString("brand"), model = o.optString("model"), year = o.intOrNull("year"),
        type = o.optString("type", VehicleType.CAR.name), color = o.optString("color"), mileage = o.optInt("mileage"),
        roadTaxExpiry = o.dateOrNull("roadTaxExpiry"), insuranceExpiry = o.dateOrNull("insuranceExpiry"),
        insuranceCompany = o.optString("insuranceCompany"), nextServiceDate = o.dateOrNull("nextServiceDate"),
        nextServiceMileage = o.intOrNull("nextServiceMileage"), notes = o.optString("notes"), accent = o.optInt("accent"), updatedAt = o.optLong("updatedAt"),
    )

    internal fun maintenance(o: JSONObject) = MaintenanceRecord(
        id = o.getLong("id"), vehicleId = o.getLong("vehicleId"), date = o.date("date"),
        category = o.optString("category", MaintenanceCategory.OTHER.name), title = o.optString("title"),
        mileage = o.intOrNull("mileage"), cost = o.optDouble("cost", 0.0), workshop = o.optString("workshop"),
        notes = o.optString("notes"), updatedAt = o.optLong("updatedAt"),
    )

    internal fun fuel(o: JSONObject) = FuelRecord(
        id = o.getLong("id"), vehicleId = o.getLong("vehicleId"), date = o.date("date"),
        liters = o.getDouble("liters"), cost = o.getDouble("cost"), mileage = o.intOrNull("mileage"),
        fullTank = o.optBoolean("fullTank", true), updatedAt = o.optLong("updatedAt"),
    )

    internal fun reminder(o: JSONObject) = Reminder(
        id = o.getLong("id"), vehicleId = o.longOrNull("vehicleId"), title = o.getString("title"),
        date = o.date("date"), notes = o.optString("notes"), done = o.optBoolean("done"), updatedAt = o.optLong("updatedAt"),
    )
}
