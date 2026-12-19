package com.garajsaya.app.ui.screens

import com.garajsaya.app.util.t
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.garajsaya.app.AppViewModel
import com.garajsaya.app.data.MaintenanceCategory
import com.garajsaya.app.ui.components.AppCard
import com.garajsaya.app.ui.components.IconBadge
import com.garajsaya.app.ui.components.SectionHeader
import com.garajsaya.app.ui.components.VehicleAvatar
import com.garajsaya.app.ui.components.color
import com.garajsaya.app.ui.components.icon
import com.garajsaya.app.util.Dates
import com.garajsaya.app.util.rm
import java.time.LocalDate

private val months: List<String> get() = t("J F M A M J J O S O N D", "J F M A M J J A S O N D").split(" ")

@Composable
fun StatsScreen(vm: AppViewModel, outer: PaddingValues) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val maintAll by vm.maintenance.collectAsStateWithLifecycle()
    val fuelAll by vm.fuel.collectAsStateWithLifecycle()
    var year by rememberSaveable { mutableIntStateOf(LocalDate.now().year) }

    val maint = remember(maintAll, year) { maintAll.filter { Dates.date(it.date).year == year } }
    val fuel = remember(fuelAll, year) { fuelAll.filter { Dates.date(it.date).year == year } }
    val maintTotal = maint.sumOf { it.cost }
    val fuelTotal = fuel.sumOf { it.cost }
    val total = maintTotal + fuelTotal

    val monthly = remember(maint, fuel) {
        DoubleArray(12).also { arr ->
            maint.forEach { arr[Dates.date(it.date).monthValue - 1] += it.cost }
            fuel.forEach { arr[Dates.date(it.date).monthValue - 1] += it.cost }
        }
    }
    val byCategory = remember(maint) {
        maint.groupBy { MaintenanceCategory.of(it.category) }.mapValues { e -> e.value.sumOf { it.cost } }
            .toList().sortedByDescending { it.second }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, outer.calculateBottomPadding() + 24.dp)
    ) {
        item {
            Row(Modifier.statusBarsPadding().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t("Statistik", "Statistics"), style = MaterialTheme.typography.headlineLarge)
                    Text(t("Perbelanjaan kenderaan", "Vehicle spending"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { year-- }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, t("Tahun sebelum", "Previous year")) }
                Text("$year", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { year++ }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, t("Tahun seterusnya", "Next year")) }
            }
        }
        item {
            Spacer(Modifier.height(16.dp))
            AppCard {
                Column(Modifier.padding(18.dp)) {
                    Text(t("Jumlah perbelanjaan $year", "Total spending $year"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(total.rm(), style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(16.dp))
                    BarChart(monthly, Modifier.fillMaxWidth().height(150.dp))
                    Row(Modifier.fillMaxWidth()) {
                        months.forEach {
                            Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SmallStat(t("Servis & baiki", "Service & repairs"), maintTotal.rm(), Icons.Rounded.Payments, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                SmallStat(t("Minyak", "Fuel"), fuelTotal.rm(), Icons.Rounded.LocalGasStation, Color(0xFFF97316), Modifier.weight(1f))
            }
        }
        if (byCategory.isNotEmpty()) {
            item { SectionHeader(t("Mengikut Kategori", "By Category")) }
            item {
                AppCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        val max = byCategory.maxOf { it.second }.coerceAtLeast(1.0)
                        byCategory.forEach { (cat, amt) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(cat.icon(), cat.color(), 36.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row {
                                        Text(cat.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Text(amt.rm(), style = MaterialTheme.typography.labelLarge)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (amt / max).toFloat() }, color = cat.color(),
                                        trackColor = cat.color().copy(alpha = 0.12f), drawStopIndicator = {},
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(MaterialTheme.shapes.small)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (vehicles.isNotEmpty()) {
            item { SectionHeader(t("Mengikut Kenderaan", "By Vehicle")) }
            item {
                AppCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        vehicles.forEach { v ->
                            val m = maint.filter { it.vehicleId == v.id }.sumOf { it.cost }
                            val f = fuel.filter { it.vehicleId == v.id }
                            val eff = fuelEfficiency(fuelAll.filter { it.vehicleId == v.id })
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                VehicleAvatar(v, 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(v.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        t("Servis ${m.rm()} · Minyak ${f.sumOf { it.cost }.rm()}", "Service ${m.rm()} · Fuel ${f.sumOf { it.cost }.rm()}") + (eff?.let { " · %.1f km/L".format(it) } ?: ""),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text((m + f.sumOf { it.cost }).rm(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallStat(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier) {
    AppCard(modifier) {
        Column(Modifier.padding(16.dp)) {
            IconBadge(icon, tint, 36.dp)
            Spacer(Modifier.height(10.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun BarChart(values: DoubleArray, modifier: Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val currentMonth = LocalDate.now().monthValue - 1
    Canvas(modifier) {
        val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
        val slot = size.width / values.size
        val barW = slot * 0.5f
        values.forEachIndexed { i, v ->
            val x = i * slot + (slot - barW) / 2
            drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), CornerRadius(barW / 2))
            val h = (v / max * size.height).toFloat()
            if (h > 0f) drawRoundRect(
                if (i == currentMonth) primary else primary.copy(alpha = 0.55f),
                Offset(x, size.height - h), Size(barW, h), CornerRadius(barW / 2)
            )
        }
    }
    Spacer(Modifier.size(6.dp))
}
