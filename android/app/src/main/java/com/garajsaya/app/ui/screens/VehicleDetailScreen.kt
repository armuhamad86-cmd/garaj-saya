package com.garajsaya.app.ui.screens

import com.garajsaya.app.util.t
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.garajsaya.app.AppViewModel
import com.garajsaya.app.data.DueType
import com.garajsaya.app.data.FuelRecord
import com.garajsaya.app.data.MaintenanceCategory
import com.garajsaya.app.data.Vehicle
import com.garajsaya.app.data.VehicleType
import com.garajsaya.app.ui.Nav
import com.garajsaya.app.ui.Routes
import com.garajsaya.app.ui.components.AppCard
import com.garajsaya.app.ui.components.DateField
import com.garajsaya.app.ui.components.EmptyState
import com.garajsaya.app.ui.components.IconBadge
import com.garajsaya.app.ui.components.ListRow
import com.garajsaya.app.ui.components.Plate
import com.garajsaya.app.ui.components.StatusChip
import com.garajsaya.app.ui.components.color
import com.garajsaya.app.ui.components.icon
import com.garajsaya.app.ui.theme.StatusColors
import com.garajsaya.app.ui.theme.accentBrush
import com.garajsaya.app.ui.theme.onAccent
import com.garajsaya.app.ui.theme.accentIsLight
import com.garajsaya.app.util.Dates
import com.garajsaya.app.util.grouped
import com.garajsaya.app.util.km
import com.garajsaya.app.util.rm

/** Average km per litre from odometer readings across fill-ups. */
fun fuelEfficiency(records: List<FuelRecord>): Double? {
    val withKm = records.filter { it.mileage != null }.sortedBy { it.mileage }
    if (withKm.size < 2) return null
    val distance = withKm.last().mileage!! - withKm.first().mileage!!
    val liters = withKm.drop(1).sumOf { it.liters }
    return if (distance > 0 && liters > 0) distance / liters else null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleDetailScreen(vm: AppViewModel, nav: Nav, id: Long) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val allMaint by vm.maintenance.collectAsStateWithLifecycle()
    val allFuel by vm.fuel.collectAsStateWithLifecycle()
    val allRem by vm.reminders.collectAsStateWithLifecycle()
    val v = vehicles.firstOrNull { it.id == id }
    if (v == null) { Box(Modifier.fillMaxSize()); return }

    val maint = remember(allMaint, id) { allMaint.filter { it.vehicleId == id } }
    val fuel = remember(allFuel, id) { allFuel.filter { it.vehicleId == id } }
    val rem = remember(allRem, id) { allRem.filter { it.vehicleId == id } }

    var tab by rememberSaveable { mutableStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    var renew by remember { mutableStateOf<DueType?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(v.name) },
                navigationIcon = { IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Kembali", "Back")) } },
                actions = {
                    IconButton(onClick = { nav.go(Routes.editVehicle(v.id)) }) { Icon(Icons.Rounded.Edit, "Edit") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, t("Padam", "Delete")) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            val (label, route) = when (tab) {
                0 -> t("Rekod Servis", "Service Record") to Routes.editMaintenance(v.id)
                1 -> t("Isi Minyak", "Refuel") to Routes.editFuel(v.id)
                else -> t("Peringatan", "Reminder") to Routes.editReminder(v.id)
            }
            ExtendedFloatingActionButton(
                onClick = { nav.go(route) },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text(label) }
            )
        }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding(), bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Hero(v) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpiryTile(t("Cukai Jalan", "Road Tax"), DueType.ROAD_TAX.icon(), v.roadTaxExpiry, Modifier.weight(1f)) { renew = DueType.ROAD_TAX }
                    ExpiryTile(t("Insurans", "Insurance"), DueType.INSURANCE.icon(), v.insuranceExpiry, Modifier.weight(1f)) { renew = DueType.INSURANCE }
                }
            }
            item { ServiceCard(v) }
            item {
                val maintTotal = maint.sumOf { it.cost }
                val fuelTotal = fuel.sumOf { it.cost }
                AppCard {
                    Row(Modifier.padding(16.dp)) {
                        Stat(t("Servis", "Service"), maintTotal.rm(), Modifier.weight(1f))
                        Stat(t("Minyak", "Fuel"), fuelTotal.rm(), Modifier.weight(1f))
                        Stat(t("Purata", "Average"), fuelEfficiency(fuel)?.let { "%.1f km/L".format(it) } ?: "—", Modifier.weight(1f))
                    }
                }
            }
            item {
                SecondaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                    listOf(t("Servis (${maint.size})", "Service (${maint.size})"), t("Minyak (${fuel.size})", "Fuel (${fuel.size})"), t("Ingatan (${rem.size})", "Alerts (${rem.size})")).forEachIndexed { i, t ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                    }
                }
            }
            when (tab) {
                0 -> if (maint.isEmpty()) item {
                    EmptyState(Icons.Rounded.Build, t("Tiada rekod servis", "No service records"), t("Rekod setiap servis untuk sejarah penyelenggaraan yang lengkap.", "Log every service for a complete maintenance history."))
                } else items(maint, key = { "m${it.id}" }) { r ->
                    val cat = MaintenanceCategory.of(r.category)
                    AppCard(onClick = { nav.go(Routes.editMaintenance(v.id, r.id)) }) {
                        ListRow(
                            icon = { IconBadge(cat.icon(), cat.color()) },
                            title = r.title.ifBlank { cat.label },
                            subtitle = listOfNotNull(Dates.format(r.date), r.mileage?.km(), r.workshop.ifBlank { null }).joinToString(" · ")
                        ) { Text(r.cost.rm(), style = MaterialTheme.typography.labelLarge) }
                    }
                }
                1 -> if (fuel.isEmpty()) item {
                    EmptyState(Icons.Rounded.LocalGasStation, t("Tiada rekod minyak", "No fuel records"), t("Rekod isian minyak untuk kira penggunaan km/L.", "Log your fill-ups to track km/L."))
                } else items(fuel, key = { "f${it.id}" }) { r ->
                    AppCard(onClick = { nav.go(Routes.editFuel(v.id, r.id)) }) {
                        ListRow(
                            icon = { IconBadge(Icons.Rounded.LocalGasStation, Color(0xFFF97316)) },
                            title = "%.2f L".format(r.liters) + if (r.liters > 0) " · RM %.2f/L".format(r.cost / r.liters) else "",
                            subtitle = listOfNotNull(Dates.format(r.date), r.mileage?.km()).joinToString(" · ")
                        ) { Text(r.cost.rm(), style = MaterialTheme.typography.labelLarge) }
                    }
                }
                else -> if (rem.isEmpty()) item {
                    EmptyState(Icons.Rounded.NotificationsActive, t("Tiada peringatan", "No reminders"), t("Contoh: Puspakom, bayaran ansuran, tukar tayar.", "E.g. Puspakom inspection, loan instalment, tyre change."))
                } else items(rem, key = { "r${it.id}" }) { r ->
                    AppCard(onClick = { nav.go(Routes.editReminder(v.id, r.id)) }) {
                        ListRow(
                            icon = {
                                IconButton(onClick = { vm.saveReminder(r.copy(done = !r.done)) }) {
                                    Icon(
                                        if (r.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, t("Selesai", "Done"),
                                        tint = if (r.done) StatusColors.Ok else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            title = r.title,
                            subtitle = Dates.format(r.date) + if (r.notes.isNotBlank()) " · ${r.notes}" else ""
                        ) { if (!r.done) StatusChip(Dates.daysLeft(r.date)) }
                    }
                }
            }
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(t("Padam kenderaan?", "Delete vehicle?")) },
        text = { Text(t("Semua rekod servis, minyak dan peringatan untuk ${v.name} akan turut dipadam.", "All service, fuel and reminder records for ${v.name} will also be deleted.")) },
        confirmButton = {
            TextButton(onClick = { confirmDelete = false; vm.deleteVehicle(v); nav.back() }) {
                Text(t("Padam", "Delete"), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(t("Batal", "Cancel")) } }
    )

    renew?.let { type ->
        val current = if (type == DueType.ROAD_TAX) v.roadTaxExpiry else v.insuranceExpiry
        var newDate by remember(type) {
            mutableStateOf<Long?>(Dates.plusYears(maxOf(current ?: Dates.today(), Dates.today()), 1))
        }
        AlertDialog(
            onDismissRequest = { renew = null },
            icon = { Icon(Icons.Rounded.Autorenew, null) },
            title = { Text(t("Perbaharui ${type.label}", "Renew ${type.label}")) },
            text = {
                Column {
                    Text(t("Tarikh luput semasa: ${Dates.format(current)}", "Current expiry date: ${Dates.format(current)}"), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    DateField(t("Tarikh luput baharu", "New expiry date"), newDate, { newDate = it }, clearable = false)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveVehicle(if (type == DueType.ROAD_TAX) v.copy(roadTaxExpiry = newDate) else v.copy(insuranceExpiry = newDate))
                    renew = null
                }) { Text(t("Simpan", "Save")) }
            },
            dismissButton = { TextButton(onClick = { renew = null }) { Text(t("Batal", "Cancel")) } }
        )
    }
}

@Composable
private fun Hero(v: Vehicle) {
    Box(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(accentBrush(v.accent)).padding(20.dp)
    ) {
        Column {
            Plate(v.plateNumber, light = !accentIsLight(v.accent))
            Spacer(Modifier.height(12.dp))
            Text(
                listOf(v.brand, v.model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { v.name },
                color = onAccent(v.accent), style = MaterialTheme.typography.headlineSmall
            )
            Text(
                listOfNotNull(VehicleType.of(v.type).label, v.year?.toString(), v.color.ifBlank { null }).joinToString(" · "),
                color = onAccent(v.accent).copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(16.dp))
            Text("Odometer", color = onAccent(v.accent).copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
            Text(v.mileage.km(), color = onAccent(v.accent), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Icon(
            VehicleType.of(v.type).icon(), null, tint = onAccent(v.accent).copy(alpha = 0.16f),
            modifier = Modifier.size(110.dp).align(Alignment.BottomEnd)
        )
    }
}

@Composable
private fun ExpiryTile(label: String, icon: ImageVector, date: Long?, modifier: Modifier, onRenew: () -> Unit) {
    val days = date?.let { Dates.daysLeft(it) }
    AppCard(modifier = modifier) {
        Column(Modifier.padding(14.dp)) {
            IconBadge(icon, StatusColors.forDays(days), 38.dp)
            Spacer(Modifier.height(10.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Dates.format(date), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            StatusChip(days)
            TextButton(onClick = onRenew, contentPadding = PaddingValues(0.dp)) {
                Icon(Icons.Rounded.Autorenew, null, Modifier.size(16.dp)); Spacer(Modifier.size(4.dp)); Text(t("Perbaharui", "Renew"))
            }
        }
    }
}

@Composable
private fun ServiceCard(v: Vehicle) {
    AppCard {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Build, MaterialTheme.colorScheme.primary, 38.dp)
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t("Servis Seterusnya", "Next Service"), style = MaterialTheme.typography.titleSmall)
                    Text(
                        listOfNotNull(
                            v.nextServiceDate?.let { Dates.format(it) },
                            v.nextServiceMileage?.km()
                        ).joinToString(t(" atau ", " or ")).ifBlank { t("Belum ditetapkan — edit kenderaan untuk tetapkan", "Not set — edit the vehicle to set it") },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                v.nextServiceDate?.let { StatusChip(Dates.daysLeft(it)) }
            }
            v.nextServiceMileage?.let { target ->
                val remaining = target - v.mileage
                val progress = (1f - remaining / 10_000f).coerceIn(0f, 1f)
                val c = when { remaining < 0 -> StatusColors.Overdue; remaining <= 1000 -> StatusColors.Critical; else -> StatusColors.Ok }
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { progress }, color = c, trackColor = c.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(MaterialTheme.shapes.small)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (remaining >= 0) t("${remaining.grouped()} km lagi", "${remaining.grouped()} km to go") else t("Lewat ${(-remaining).grouped()} km", "Overdue by ${(-remaining).grouped()} km"),
                    style = MaterialTheme.typography.labelMedium, color = c
                )
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
