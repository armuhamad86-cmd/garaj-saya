package com.garajsaya.app.sync

import com.garajsaya.app.data.AppDatabase
import com.garajsaya.app.data.Backup
import com.garajsaya.app.data.Deletion
import org.json.JSONObject

class SyncException(message: String) : Exception(message)

/** Database <-> sync JSON. Records use the backup field names plus updatedAt; the file adds a small header. */
object SyncCodec {
    const val FORMAT = 2

    suspend fun read(db: AppDatabase): SyncData = with(Backup) {
        SyncData(
            vehicles = db.vehicleDao().getAll().map { it.toJson().put("updatedAt", it.updatedAt) },
            maintenance = db.maintenanceDao().getAll().map { it.toJson().put("updatedAt", it.updatedAt) },
            fuel = db.fuelDao().getAll().map { it.toJson().put("updatedAt", it.updatedAt) },
            reminders = db.reminderDao().getAll().map { it.toJson().put("updatedAt", it.updatedAt) },
            deletions = db.deletionDao().getAll().map { SyncData.Tombstone(it.kind, it.id, it.deletedAt) },
        )
    }

    /** Replaces the database contents. Call inside a transaction. Bad records are skipped, never fatal. */
    suspend fun write(db: AppDatabase, d: SyncData) = with(Backup) {
        db.reminderDao().deleteAll(); db.fuelDao().deleteAll(); db.maintenanceDao().deleteAll(); db.vehicleDao().deleteAll()
        db.deletionDao().deleteAll()
        fun <T> parse(list: List<JSONObject>, f: (JSONObject) -> T) = list.mapNotNull { runCatching { f(it) }.getOrNull() }
        val vehicles = parse(d.vehicles, ::vehicle)
        val ids = vehicles.map { it.id }.toSet()
        vehicles.forEach { db.vehicleDao().upsert(it) }
        parse(d.maintenance, ::maintenance).filter { it.vehicleId in ids }.forEach { db.maintenanceDao().upsert(it) }
        parse(d.fuel, ::fuel).filter { it.vehicleId in ids }.forEach { db.fuelDao().upsert(it) }
        parse(d.reminders, ::reminder).filter { it.vehicleId == null || it.vehicleId in ids }.forEach { db.reminderDao().upsert(it) }
        db.deletionDao().upsert(d.deletions.map { Deletion(it.kind, it.id, it.deletedAt) })
    }

    fun encodeFile(d: SyncData, now: Long = System.currentTimeMillis()): String {
        val o = JSONObject().put("app", "GarajSaya").put("format", FORMAT).put("kind", "sync").put("updatedAt", now)
        val body = d.toJson()
        for (k in body.keys()) o.put(k, body.get(k))
        return o.toString()
    }

    fun decodeFile(text: String): SyncData {
        val o = try { JSONObject(text) } catch (e: Exception) { throw SyncException("Drive file is not valid JSON") }
        if (o.optString("app") != "GarajSaya") throw SyncException("Drive file is not Garaj Saya data")
        if (o.optInt("format") > FORMAT) throw SyncException(com.garajsaya.app.util.t("Data sync daripada versi app yang lebih baharu. Sila kemas kini.", "Sync data is from a newer app version. Please update."))
        return SyncData.fromJson(o)
    }
}
