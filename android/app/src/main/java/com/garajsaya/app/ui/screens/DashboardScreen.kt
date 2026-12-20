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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.garajsaya.app.AppViewModel
import com.garajsaya.app.data.DueItem
import com.garajsaya.app.data.DueType
import com.garajsaya.app.data.MaintenanceCategory
import com.garajsaya.app.data.Vehicle
import com.garajsaya.app.ui.Nav
import com.garajsaya.app.ui.Routes
import com.garajsaya.app.ui.components.AppCard
import com.garajsaya.app.ui.components.EmptyState
import com.garajsaya.app.ui.components.IconBadge
import com.garajsaya.app.ui.components.ListRow
import com.garajsaya.app.ui.components.Plate
import com.garajsaya.app.ui.components.SectionHeader
import com.garajsaya.app.ui.components.StatusChip
import com.garajsaya.app.ui.components.VehicleAvatar
import com.garajsaya.app.ui.components.color
import com.garajsaya.app.ui.components.icon
import com.garajsaya.app.ui.theme.StatusColors
import com.garajsaya.app.ui.theme.accentBrush
import com.garajsaya.app.ui.theme.onAccent
import com.garajsaya.app.ui.theme.accentIsLight
import com.garajsaya.app.util.Dates
import com.garajsaya.app.util.km
import com.garajsaya.app.util.rm
import java.time.LocalTime

@Composable
fun DashboardScreen(vm: AppViewModel, nav: Nav, outer: PaddingValues) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val due by vm.dueItems.collectAsStateWithLifecycle()
    val maintenance by vm.maintenance.collectAsStateWithLifecycle()
    val fuel by vm.fuel.collectAsStateWithLifecycle()
    val lastBackup by vm.lastBackup.collectAsStateWithLifecycle()
    val syncState by vm.syncState.collectAsStateWithLifecycle()
    val byId = remember(vehicles) { vehicles.associateBy { it.id } }

    val today = Dates.date(Dates.today())
    val monthSpend = remember(maintenance, fuel) {
        maintenance.filter { Dates.date(it.date).let { d -> d.year == today.year && d.month == today.month } }.sumOf { it.cost } +
            fuel.filter { Dates.date(it.date).let { d -> d.year == today.year && d.month == today.month } }.sumOf { it.cost }
    }
    val attention = due.filter { it.daysLeft <= 60 }
    val urgent = due.count { it.daysLeft <= 7 }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = outer.calculateBottomPadding() + 24.dp)
    ) {
        item {
            Row(Modifier.statusBarsPadding().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
              Column(Modifier.weight(1f)) {
                val hour = LocalTime.now().hour
                val greet = when (hour) { in 5..11 -> t("Selamat pagi", "Good morning"); in 12..13 -> t("Selamat tengah hari", "Good afternoon"); in 14..18 -> t("Selamat petang", "Good afternoon"); else -> t("Selamat malam", "Good evening") }
                Text("$greet 👋", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Garaj Saya", style = MaterialTheme.typography.headlineLarge)
              }
              FilledTonalIconButton(onClick = { nav.go(Routes.SETTINGS) }) { Icon(Icons.Rounded.Settings, t("Tetapan", "Settings")) }
            }
        }

        item {
            Spacer(Modifier.height(16.dp))
            HeroSummary(vehicles.size, monthSpend, urgent)
        }

        item {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickAction(t("Servis", "Service"), Icons.Rounded.Build, MaterialTheme.colorScheme.primary, Modifier.weight(1f)) {
                    nav.go(if (vehicles.isEmpty()) Routes.editVehicle() else Routes.editMaintenance(vehicles.first().id))
                }
                QuickAction(t("Minyak", "Fuel"), Icons.Rounded.LocalGasStation, Color(0xFFF97316), Modifier.weight(1f)) {
                    nav.go(if (vehicles.isEmpty()) Routes.editVehicle() else Routes.editFuel(vehicles.first().id))
                }
                QuickAction(t("Ingatan", "Reminder"), Icons.Rounded.NotificationsActive, Color(0xFF10B981), Modifier.weight(1f)) {
                    nav.go(Routes.editReminder(vehicles.firstOrNull()?.id ?: 0))
                }
                QuickAction(t("Kenderaan", "Vehicles"), Icons.Rounded.Add, Color(0xFF8B5CF6), Modifier.weight(1f)) {
                    nav.go(Routes.editVehicle())
                }
            }
        }

        if (vehicles.isEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                AppCard(onClick = { nav.go(Routes.editVehicle()) }) {
                    EmptyState(
                        Icons.Rounded.DirectionsCar, t("Belum ada kenderaan", "No vehicles yet"),
                        t("Tambah kenderaan pertama anda untuk mula menjejak servis, cukai jalan & insurans.", "Add your first vehicle to start tracking service, road tax & insurance.")
                    )
                }
            }
            return@LazyColumn
        }

        val age = backupAge(lastBackup)
        if (syncState.needsSignIn) item {
            Spacer(Modifier.height(12.dp))
            AppCard(onClick = { nav.go(Routes.SETTINGS) }) {
                ListRow(
                    icon = { IconBadge(Icons.Rounded.CloudOff, StatusColors.Warning) },
                    title = t("Sync Google Drive dijeda", "Google Drive sync paused"),
                    subtitle = t("Log masuk semula untuk sync dengan peranti lain.", "Sign in again to sync with your other devices.")
                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (!syncState.connected && (age == null || age > 30)) item {
            Spacer(Modifier.height(12.dp))
            AppCard(onClick = { nav.go(Routes.SETTINGS) }) {
                ListRow(
                    icon = { IconBadge(Icons.Rounded.CloudUpload, StatusColors.Warning) },
                    title = t("Sandarkan data anda", "Back up your data"),
                    subtitle = if (age == null) t("Belum ada sandaran. Lindungi rekod anda jika telefon hilang atau ditukar.", "No backup yet. Protect your records in case you lose or change your phone.")
                    else t("Sandaran terakhir $age hari lalu.", "Last backup was $age days ago.")
                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }

        item { SectionHeader(t("Perlu Perhatian", "Needs Attention")) }
        if (attention.isEmpty()) {
            item {
                AppCard {
                    ListRow(
                        icon = { IconBadge(Icons.Rounded.CheckCircle, StatusColors.Ok) },
                        title = t("Semuanya terkini!", "All up to date!"),
                        subtitle = t("Tiada dokumen atau servis yang tamat dalam masa 60 hari.", "Nothing expires or is due within 60 days.")
                    )
                }
            }
        } else {
            items(attention.take(8), key = { "${it.type}-${it.vehicle?.id}-${it.reminder?.id}" }) { d ->
                DueRow(d, onClick = {
                    when {
                        d.reminder != null -> nav.go(Routes.editReminder(d.reminder.vehicleId ?: 0, d.reminder.id))
                        d.vehicle != null -> nav.go(Routes.vehicle(d.vehicle.id))
                    }
                })
                Spacer(Modifier.height(8.dp))
            }
        }

        item { SectionHeader(t("Kenderaan Saya", "My Vehicles"), t("Lihat semua", "See all")) { nav.tab(Routes.VEHICLES) } }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(vehicles, key = { it.id }) { v -> MiniVehicleCard(v) { nav.go(Routes.vehicle(v.id)) } }
            }
        }

        if (maintenance.isNotEmpty()) {
            item { SectionHeader(t("Rekod Terkini", "Recent Records"), t("Semua", "All")) { nav.tab(Routes.RECORDS) } }
            item {
                AppCard {
                    Column {
                        maintenance.take(4).forEach { r ->
                            val cat = MaintenanceCategory.of(r.category)
                            ListRow(
                                icon = { IconBadge(cat.icon(), cat.color(), 40.dp) },
                                title = r.title.ifBlank { cat.label },
                                subtitle = "${byId[r.vehicleId]?.name ?: "-"} · ${Dates.format(r.date)}",
                                modifier = Modifier.padding(vertical = 0.dp)
                            ) { Text(r.cost.rm(), style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSummary(count: Int, monthSpend: Double, urgent: Int) {
    Box(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFF0EA5E9))))
            .padding(22.dp)
    ) {
        Column {
            Text(t("Perbelanjaan bulan ini", "Spending this month"), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
            Text(monthSpend.rm(), color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(18.dp))
            Row {
                HeroStat("$count", t("Kenderaan", "Vehicles"), Modifier.weight(1f))
                HeroStat("$urgent", t("Segera (≤7 hari)", "Urgent (≤7 days)"), Modifier.weight(1f))
            }
        }
        Icon(
            Icons.Rounded.DirectionsCar, null, tint = Color.White.copy(alpha = 0.12f),
            modifier = Modifier.size(120.dp).align(Alignment.TopEnd).padding(start = 20.dp)
        )
    }
}

@Composable
private fun HeroStat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    AppCard(modifier = modifier, onClick = onClick) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconBadge(icon, tint, 40.dp)
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
fun DueRow(d: DueItem, onClick: () -> Unit) {
    val color = StatusColors.forDays(d.daysLeft)
    AppCard(onClick = onClick) {
        ListRow(
            icon = { IconBadge(d.type.icon(), color) },
            title = d.title,
            subtitle = listOfNotNull(
                d.vehicle?.let { "${it.name} · ${it.plateNumber}" },
                Dates.format(d.date)
            ).joinToString(" · "),
        ) { StatusChip(d.daysLeft) }
    }
}

@Composable
private fun MiniVehicleCard(v: Vehicle, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier.width(220.dp)
    ) {
        Column(Modifier.background(accentBrush(v.accent)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    v.name, color = onAccent(v.accent), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Plate(v.plateNumber, light = !accentIsLight(v.accent))
            }
            Spacer(Modifier.height(18.dp))
            Text("Odometer", color = onAccent(v.accent).copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
            Text(v.mileage.km(), color = onAccent(v.accent), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val days = v.roadTaxExpiry?.let { Dates.daysLeft(it) }
                Box(Modifier.size(8.dp).clip(CircleShape).background(StatusColors.forDays(days)))
                Spacer(Modifier.width(6.dp))
                Text(
                    t("Cukai jalan: ", "Road tax: ") + (days?.let { Dates.relative(it) } ?: "—"),
                    color = onAccent(v.accent), style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Suppress("unused")
private val dueTypeOrder = DueType.entries
