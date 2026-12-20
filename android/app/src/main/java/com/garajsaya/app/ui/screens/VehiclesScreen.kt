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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.garajsaya.app.AppViewModel
import com.garajsaya.app.data.Vehicle
import com.garajsaya.app.data.VehicleType
import com.garajsaya.app.ui.Nav
import com.garajsaya.app.ui.Routes
import com.garajsaya.app.ui.components.AppCard
import com.garajsaya.app.ui.components.EmptyState
import com.garajsaya.app.ui.components.Plate
import com.garajsaya.app.ui.components.StatusChip
import com.garajsaya.app.ui.components.icon
import com.garajsaya.app.ui.theme.accentBrush
import com.garajsaya.app.ui.theme.onAccent
import com.garajsaya.app.ui.theme.accentIsLight
import com.garajsaya.app.util.Dates
import com.garajsaya.app.util.km

@Composable
fun VehiclesScreen(vm: AppViewModel, nav: Nav, outer: PaddingValues) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, outer.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(top = 16.dp, bottom = 4.dp)) {
                    Text(t("Kenderaan", "Vehicles"), style = MaterialTheme.typography.headlineLarge)
                    Text(
                        t("${vehicles.size} kenderaan berdaftar", "${vehicles.size} registered " + (if (vehicles.size == 1) "vehicle" else "vehicles")), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (vehicles.isEmpty()) item {
                AppCard(onClick = { nav.go(Routes.editVehicle()) }) {
                    EmptyState(Icons.Rounded.DirectionsCar, t("Garaj masih kosong", "Your garage is empty"), t("Tekan butang + untuk menambah kenderaan.", "Tap the + button to add a vehicle."))
                }
            }
            items(vehicles, key = { it.id }) { v -> VehicleCard(v) { nav.go(Routes.vehicle(v.id)) } }
        }
        ExtendedFloatingActionButton(
            onClick = { nav.go(Routes.editVehicle()) },
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text(t("Tambah", "Add")) },
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = outer.calculateBottomPadding() + 20.dp)
        )
    }
}

@Composable
private fun VehicleCard(v: Vehicle, onClick: () -> Unit) {
    Card(
        onClick = onClick, shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Box(Modifier.fillMaxWidth().background(accentBrush(v.accent)).padding(18.dp)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(v.name, color = onAccent(v.accent), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(v.brand, v.model, v.year?.toString() ?: "").filter { it.isNotBlank() }.joinToString(" "),
                            color = onAccent(v.accent).copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Plate(v.plateNumber, light = !accentIsLight(v.accent))
                }
                Spacer(Modifier.height(16.dp))
                Text("Odometer", color = onAccent(v.accent).copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                Text(v.mileage.km(), color = onAccent(v.accent), style = MaterialTheme.typography.titleMedium)
            }
            Icon(
                VehicleType.of(v.type).icon(), null, tint = onAccent(v.accent).copy(alpha = 0.18f),
                modifier = Modifier.size(84.dp).align(Alignment.BottomEnd)
            )
        }
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniStatus(t("Cukai Jalan", "Road Tax"), v.roadTaxExpiry, Modifier.weight(1f))
            MiniStatus(t("Insurans", "Insurance"), v.insuranceExpiry, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MiniStatus(label: String, date: Long?, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        StatusChip(date?.let { Dates.daysLeft(it) })
        Spacer(Modifier.width(1.dp))
    }
}
