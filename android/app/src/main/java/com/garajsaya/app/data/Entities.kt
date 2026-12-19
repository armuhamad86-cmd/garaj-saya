package com.garajsaya.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.garajsaya.app.util.t

@Entity(tableName = "vehicles")
data class Vehicle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val plateNumber: String,
    val brand: String = "",
    val model: String = "",
    val year: Int? = null,
    val type: String = VehicleType.CAR.name,
    val color: String = "",
    val mileage: Int = 0,
    val roadTaxExpiry: Long? = null,      // epoch day
    val insuranceExpiry: Long? = null,    // epoch day
    val insuranceCompany: String = "",
    val nextServiceDate: Long? = null,    // epoch day
    val nextServiceMileage: Int? = null,
    val notes: String = "",
    val accent: Int = 0,
    /** Last local change (epoch ms), used by sync: the newest edit of a record wins. */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
)

@Entity(
    tableName = "maintenance",
    foreignKeys = [ForeignKey(
        entity = Vehicle::class, parentColumns = ["id"], childColumns = ["vehicleId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("vehicleId")]
)
data class MaintenanceRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val date: Long,
    val category: String,
    val title: String,
    val mileage: Int? = null,
    val cost: Double = 0.0,
    val workshop: String = "",
    val notes: String = "",
    /** Last local change (epoch ms), used by sync: the newest edit of a record wins. */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
)

@Entity(
    tableName = "fuel",
    foreignKeys = [ForeignKey(
        entity = Vehicle::class, parentColumns = ["id"], childColumns = ["vehicleId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("vehicleId")]
)
data class FuelRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val date: Long,
    val liters: Double,
    val cost: Double,
    val mileage: Int? = null,
    val fullTank: Boolean = true,
    /** Last local change (epoch ms), used by sync: the newest edit of a record wins. */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
)

@Entity(
    tableName = "reminders",
    foreignKeys = [ForeignKey(
        entity = Vehicle::class, parentColumns = ["id"], childColumns = ["vehicleId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("vehicleId")]
)
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long? = null,
    val title: String,
    val date: Long,
    val notes: String = "",
    val done: Boolean = false,
    /** Last local change (epoch ms), used by sync: the newest edit of a record wins. */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
)

/** Remembers that a record was deleted, so the deletion reaches the other devices when syncing. */
@Entity(tableName = "deletions", primaryKeys = ["kind", "id"])
data class Deletion(val kind: String, val id: Long, val deletedAt: Long) {
    companion object {
        const val VEHICLES = "vehicles"; const val MAINTENANCE = "maintenance"; const val FUEL = "fuel"; const val REMINDERS = "reminders"
    }
}

/** New record ids are random (53 bits, safe in JavaScript), so phones never hand out the same id. */
object Ids {
    private val rnd = java.security.SecureRandom()
    fun new(): Long { while (true) { val id = rnd.nextLong() ushr 11; if (id > 0) return id } }
}

enum class VehicleType(private val ms: String, private val en: String) {
    CAR("Kereta", "Car"), SUV("SUV / MPV", "SUV / MPV"), MOTORCYCLE("Motosikal", "Motorcycle"), VAN("Van / Lori", "Van / Truck");

    val label: String get() = t(ms, en)

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: CAR
    }
}

enum class MaintenanceCategory(private val ms: String, private val en: String) {
    SERVICE("Servis Berkala", "Routine Service"),
    OIL("Minyak Hitam", "Engine Oil"),
    TYRE("Tayar", "Tyres"),
    BATTERY("Bateri", "Battery"),
    BRAKE("Brek", "Brakes"),
    AIRCOND("Aircond", "Air-cond"),
    ENGINE("Enjin", "Engine"),
    BODY("Badan / Cat", "Body / Paint"),
    OTHER("Lain-lain", "Others");

    val label: String get() = t(ms, en)

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: OTHER
    }
}
