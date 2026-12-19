package com.garajsaya.app.data

import com.garajsaya.app.util.Dates
import com.garajsaya.app.util.t

enum class DueType(private val ms: String, private val en: String) {
    ROAD_TAX("Cukai Jalan", "Road Tax"), INSURANCE("Insurans", "Insurance"),
    SERVICE("Servis Seterusnya", "Next Service"), REMINDER("Peringatan", "Reminder");

    val label: String get() = t(ms, en)
}

data class DueItem(
    val type: DueType,
    val vehicle: Vehicle?,
    val date: Long,
    val reminder: Reminder? = null,
) {
    val daysLeft: Long get() = Dates.daysLeft(date)
    val title: String get() = reminder?.title ?: type.label
}

fun computeDueItems(vehicles: List<Vehicle>, reminders: List<Reminder>): List<DueItem> {
    val byId = vehicles.associateBy { it.id }
    val items = mutableListOf<DueItem>()
    vehicles.forEach { v ->
        v.roadTaxExpiry?.let { items += DueItem(DueType.ROAD_TAX, v, it) }
        v.insuranceExpiry?.let { items += DueItem(DueType.INSURANCE, v, it) }
        v.nextServiceDate?.let { items += DueItem(DueType.SERVICE, v, it) }
    }
    reminders.filter { !it.done }.forEach { r ->
        items += DueItem(DueType.REMINDER, r.vehicleId?.let(byId::get), r.date, r)
    }
    return items.sortedBy { it.date }
}
