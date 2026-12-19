package com.garajsaya.app.ui.screens

import com.garajsaya.app.util.t
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.garajsaya.app.AppViewModel
import com.garajsaya.app.data.MaintenanceCategory
import com.garajsaya.app.ui.Nav
import com.garajsaya.app.ui.Routes
import com.garajsaya.app.ui.components.AppCard
import com.garajsaya.app.ui.components.ChipSelector
import com.garajsaya.app.ui.components.EmptyState
import com.garajsaya.app.ui.components.IconBadge
import com.garajsaya.app.ui.components.ListRow
import com.garajsaya.app.ui.components.color
import com.garajsaya.app.ui.components.icon
import com.garajsaya.app.util.Dates
import com.garajsaya.app.util.km
import com.garajsaya.app.util.rm
import java.time.YearMonth

private sealed interface Entry {
    val date: Long; val vehicleId: Long; val cost: Double
    data class M(val r: com.garajsaya.app.data.MaintenanceRecord) : Entry {
        override val date get() = r.date; override val vehicleId get() = r.vehicleId; override val cost get() = r.cost
    }
    data class F(val r: com.garajsaya.app.data.FuelRecord) : Entry {
        override val date get() = r.date; override val vehicleId get() = r.vehicleId; override val cost get() = r.cost
    }
}

@Composable
fun RecordsScreen(vm: AppViewModel, nav: Nav, outer: PaddingValues) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val maint by vm.maintenance.collectAsStateWithLifecycle()
    val fuel by vm.fuel.collectAsStateWithLifecycle()
    val byId = remember(vehicles) { vehicles.associateBy { it.id } }

    var query by rememberSaveable { mutableStateOf("") }
    var vehicleFilter by rememberSaveable { mutableStateOf(0L) }
    var kind by rememberSaveable { mutableStateOf("all") }

    val entries = remember(maint, fuel, query, vehicleFilter, kind, byId) {
        val q = query.trim().lowercase()
        val list = buildList<Entry> {
            if (kind != "fuel") maint.forEach { add(Entry.M(it)) }
            if (kind != "service") fuel.forEach { add(Entry.F(it)) }
        }
        list.filter { vehicleFilter == 0L || it.vehicleId == vehicleFilter }
            .filter { e ->
                if (q.isEmpty()) true else {
                    val v = byId[e.vehicleId]
                    val text = when (e) {
                        is Entry.M -> "${e.r.title} ${MaintenanceCategory.of(e.r.category).label} ${e.r.workshop} ${e.r.notes}"
                        is Entry.F -> "minyak petrol fuel isi refuel"
                    } + " ${v?.name} ${v?.plateNumber}"
                    text.lowercase().contains(q)
                }
            }
            .sortedByDescending { it.date }
    }
    val grouped = remember(entries) { entries.groupBy { YearMonth.from(Dates.date(it.date)) } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, outer.calculateBottomPadding() + 96.dp)
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(top = 16.dp)) {
                    Text(t("Rekod", "Records"), style = MaterialTheme.typography.headlineLarge)
                    Text(
                        t("Sejarah servis & isian minyak", "Service & fuel history"), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        placeholder = { Text(t("Cari rekod, bengkel, nota…", "Search records, workshops, notes…")) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, null) } }
                        } else null,
                        singleLine = true, shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    ChipSelector(listOf("all", "service", "fuel"), kind, { when (it) { "service" -> t("Servis", "Service"); "fuel" -> t("Minyak", "Fuel"); else -> t("Semua", "All") } }, { kind = it })
                    if (vehicles.size > 1) {
                        Spacer(Modifier.height(4.dp))
                        ChipSelector(listOf(0L) + vehicles.map { it.id }, vehicleFilter,
                            { if (it == 0L) t("Semua kenderaan", "All vehicles") else byId[it]?.name ?: "" }, { vehicleFilter = it })
                    }
                }
            }
            if (entries.isEmpty()) item {
                EmptyState(Icons.Rounded.History, t("Tiada rekod", "No records"), if (query.isNotEmpty()) t("Tiada padanan untuk carian anda.", "No records match your search.") else t("Rekod servis dan minyak akan dipaparkan di sini.", "Service and fuel records will appear here."))
            }
            grouped.forEach { (ym, list) ->
                item(key = "h$ym") {
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(Dates.monthYear(ym.atDay(1).toEpochDay()), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(list.sumOf { it.cost }.rm(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
                items(list, key = { e -> if (e is Entry.M) "m${e.r.id}" else "f${(e as Entry.F).r.id}" }) { e ->
                    val v = byId[e.vehicleId]
                    when (e) {
                        is Entry.M -> {
                            val cat = MaintenanceCategory.of(e.r.category)
                            AppCard(onClick = { nav.go(Routes.editMaintenance(e.r.vehicleId, e.r.id)) }) {
                                ListRow(
                                    icon = { IconBadge(cat.icon(), cat.color()) },
                                    title = e.r.title.ifBlank { cat.label },
                                    subtitle = listOfNotNull(v?.name, Dates.format(e.r.date), e.r.mileage?.km()).joinToString(" · ")
                                ) { Text(e.r.cost.rm(), style = MaterialTheme.typography.labelLarge) }
                            }
                        }
                        is Entry.F -> AppCard(onClick = { nav.go(Routes.editFuel(e.r.vehicleId, e.r.id)) }) {
                            ListRow(
                                icon = { IconBadge(Icons.Rounded.LocalGasStation, Color(0xFFF97316)) },
                                title = t("Isi minyak · %.2f L", "Refuel · %.2f L").format(e.r.liters),
                                subtitle = listOfNotNull(v?.name, Dates.format(e.r.date), e.r.mileage?.km()).joinToString(" · ")
                            ) { Text(e.r.cost.rm(), style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        if (vehicles.isNotEmpty()) ExtendedFloatingActionButton(
            onClick = { nav.go(Routes.editMaintenance(if (vehicleFilter != 0L) vehicleFilter else vehicles.first().id)) },
            icon = { Icon(Icons.Rounded.Add, null) }, text = { Text(t("Rekod", "Add")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = outer.calculateBottomPadding() + 20.dp)
        )
    }
}
