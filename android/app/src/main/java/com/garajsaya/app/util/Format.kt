package com.garajsaya.app.util

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Dates {
    private val full get() = DateTimeFormatter.ofPattern("d MMM yyyy", I18n.locale)
    private val monthYear get() = DateTimeFormatter.ofPattern("MMMM yyyy", I18n.locale)

    fun today(): Long = LocalDate.now().toEpochDay()
    fun format(epochDay: Long?): String = epochDay?.let { LocalDate.ofEpochDay(it).format(full) } ?: "—"
    fun monthYear(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(monthYear).replaceFirstChar { it.uppercase() }
    fun daysLeft(epochDay: Long): Long = epochDay - today()
    fun toMillis(epochDay: Long): Long = epochDay * 86_400_000L
    fun fromMillis(millis: Long): Long = Math.floorDiv(millis, 86_400_000L)
    fun plusYears(epochDay: Long, years: Long) = LocalDate.ofEpochDay(epochDay).plusYears(years).toEpochDay()
    fun date(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun relative(days: Long): String = when {
        days < 0 -> t("Tamat ${-days} hari lalu", "Expired ${-days} " + (if (days == -1L) "day" else "days") + " ago")
        days == 0L -> t("Tamat hari ini", "Expires today")
        days == 1L -> t("Esok", "Tomorrow")
        days < 60 -> t("$days hari lagi", "$days days left")
        days < 365 -> t("${days / 30} bulan lagi", "${days / 30} " + (if (days / 30 == 1L) "month" else "months") + " left")
        else -> t("${days / 365} tahun lagi", "${days / 365} " + (if (days / 365 == 1L) "year" else "years") + " left")
    }
}

private val rm = NumberFormat.getNumberInstance(Locale("ms", "MY")).apply {
    minimumFractionDigits = 2; maximumFractionDigits = 2
}
private val num = NumberFormat.getIntegerInstance(Locale("ms", "MY"))

fun Double.rm(): String = "RM " + rm.format(this)
fun Int.km(): String = num.format(this) + " km"
fun Int.grouped(): String = num.format(this)
