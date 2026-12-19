package com.garajsaya.app.sync

import org.json.JSONArray
import org.json.JSONObject

/**
 * The data that is synced, as JSON records (the same shape the web app uses).
 * Kept generic on purpose: the merge only looks at id, updatedAt, vehicleId (and a few identity fields).
 */
data class SyncData(
    val vehicles: List<JSONObject> = emptyList(),
    val maintenance: List<JSONObject> = emptyList(),
    val fuel: List<JSONObject> = emptyList(),
    val reminders: List<JSONObject> = emptyList(),
    val deletions: List<Tombstone> = emptyList(),
) {
    data class Tombstone(val kind: String, val id: Long, val deletedAt: Long)

    operator fun get(kind: String) = when (kind) {
        VEHICLES -> vehicles; MAINTENANCE -> maintenance; FUEL -> fuel; REMINDERS -> reminders
        else -> error(kind)
    }

    /** Same records and deletions (compares the JSON text of every record). */
    fun sameAs(o: SyncData) = KINDS.all { k -> this[k].map { it.toString() } == o[k].map { it.toString() } } && deletions == o.deletions

    fun toJson(): JSONObject = JSONObject().apply {
        for (k in KINDS) put(k, JSONArray(this@SyncData[k]))
        put("deletions", JSONArray(deletions.map { JSONObject().put("kind", it.kind).put("id", it.id).put("deletedAt", it.deletedAt) }))
    }

    companion object {
        const val VEHICLES = "vehicles"; const val MAINTENANCE = "maintenance"; const val FUEL = "fuel"; const val REMINDERS = "reminders"
        val KINDS = listOf(VEHICLES, MAINTENANCE, FUEL, REMINDERS)

        fun fromJson(o: JSONObject): SyncData {
            fun list(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList()
            return SyncData(list(VEHICLES), list(MAINTENANCE), list(FUEL), list(REMINDERS),
                list("deletions").map { Tombstone(it.getString("kind"), it.getLong("id"), it.getLong("deletedAt")) })
        }
    }
}

/** Mirror of docs/sync.js — both must pass sync-tests/vectors.json. */
object SyncMerge {
    private val JSONObject.id get() = getLong("id")
    private val JSONObject.upd get() = optLong("updatedAt", 0)
    private fun JSONObject.vehicleIdOrNull(): Long? = if (!has("vehicleId") || isNull("vehicleId")) null else getLong("vehicleId")

    /** Per record the newest updatedAt wins (a tie goes to [remote]); a tombstone removes any copy not edited after it;
     *  service, fuel and vehicle reminders whose vehicle is gone are dropped. */
    fun merge(local: SyncData, remote: SyncData): SyncData {
        val del = LinkedHashMap<String, SyncData.Tombstone>()
        for (d in local.deletions + remote.deletions) {
            val k = "${d.kind}:${d.id}"; val e = del[k]
            if (e == null || d.deletedAt > e.deletedAt) del[k] = d
        }
        val out = SyncData.KINDS.associateWith { kind ->
            val m = LinkedHashMap<Long, JSONObject>()
            for (r in local[kind]) m[r.id] = r
            for (r in remote[kind]) { val l = m[r.id]; if (l == null || r.upd >= l.upd) m[r.id] = r }
            m.values.filter { r -> del["$kind:${r.id}"].let { it == null || r.upd > it.deletedAt } }.sortedBy { it.id }
        }
        val vids = out.getValue(SyncData.VEHICLES).map { it.id }.toSet()
        return SyncData(
            vehicles = out.getValue(SyncData.VEHICLES),
            maintenance = out.getValue(SyncData.MAINTENANCE).filter { it.vehicleIdOrNull() in vids },
            fuel = out.getValue(SyncData.FUEL).filter { it.vehicleIdOrNull() in vids },
            reminders = out.getValue(SyncData.REMINDERS).filter { r -> r.vehicleIdOrNull().let { it == null || it in vids } },
            deletions = del.values.sortedWith(compareBy({ it.kind }, { it.id })),
        )
    }

    /** Before a phone's first sync: a local record whose id is already used in Drive by a *different* record
     *  (both phones counted from 1 before v1.3) gets a new id, so nothing is overwritten. */
    fun reconcileIds(local: SyncData, remote: SyncData, newId: () -> Long): SyncData {
        fun byId(l: List<JSONObject>) = l.associateBy { it.id }
        fun norm(s: String) = s.replace(Regex("\\s+"), "").uppercase()
        val rv = byId(remote.vehicles)
        val vmap = HashMap<Long, Long>()
        val vehicles = local.vehicles.map { v ->
            val r = rv[v.id]
            if (r != null && norm(r.optString("plateNumber")) != norm(v.optString("plateNumber"))) {
                val n = newId(); vmap[v.id] = n; JSONObject(v.toString()).put("id", n)
            } else v
        }
        fun fixV(r: JSONObject) = r.vehicleIdOrNull()?.let { vmap[it] }?.let { JSONObject(r.toString()).put("vehicleId", it) } ?: r
        fun same(a: JSONObject, b: JSONObject, keys: List<String>) = keys.all { a.opt(it)?.toString() == b.opt(it)?.toString() }
        fun rekey(list: List<JSONObject>, remoteList: List<JSONObject>, keys: List<String>): List<JSONObject> {
            val rm = byId(remoteList)
            return list.map(::fixV).map { r -> rm[r.id]?.takeIf { !same(r, it, keys) }?.let { JSONObject(r.toString()).put("id", newId()) } ?: r }
        }
        return SyncData(
            vehicles = vehicles,
            maintenance = rekey(local.maintenance, remote.maintenance, listOf("vehicleId", "date", "category", "cost")),
            fuel = rekey(local.fuel, remote.fuel, listOf("vehicleId", "date", "liters", "cost")),
            reminders = rekey(local.reminders, remote.reminders, listOf("title", "date")),
            deletions = local.deletions.filterNot { it.kind == SyncData.VEHICLES && it.id in vmap },
        )
    }
}
