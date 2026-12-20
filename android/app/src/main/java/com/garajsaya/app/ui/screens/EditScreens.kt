package com.garajsaya.app.ui.screens

import com.garajsaya.app.util.t
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.garajsaya.app.AppViewModel
import com.garajsaya.app.data.FuelRecord
import com.garajsaya.app.data.MaintenanceCategory
import com.garajsaya.app.data.MaintenanceRecord
import com.garajsaya.app.data.Reminder
import com.garajsaya.app.data.Vehicle
import com.garajsaya.app.data.VehicleType
import com.garajsaya.app.ui.Nav
import com.garajsaya.app.ui.components.AppCard
import com.garajsaya.app.ui.components.ChipSelector
import com.garajsaya.app.ui.components.DateField
import com.garajsaya.app.ui.components.FieldLabel
import com.garajsaya.app.ui.components.FormField
import com.garajsaya.app.ui.components.icon
import com.garajsaya.app.ui.theme.Accents
import com.garajsaya.app.ui.theme.accentBrush
import com.garajsaya.app.ui.theme.onAccent
import com.garajsaya.app.ui.theme.accentIsLight
import com.garajsaya.app.util.Dates
import java.time.LocalDate

private fun String.toIntOrNullClean() = filter { it.isDigit() }.toIntOrNull()
private fun String.toDoubleOrNullClean() = replace(',', '.').toDoubleOrNull()
private fun Double.plain() = if (this == 0.0) "" else if (this % 1.0 == 0.0) toLong().toString() else "%.2f".format(this)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormScaffold(
    title: String,
    nav: Nav,
    canSave: Boolean,
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = nav::back) { Icon(Icons.Rounded.Close, t("Tutup", "Close")) } },
                actions = { if (onDelete != null) IconButton(onClick = { confirm = true }) { Icon(Icons.Rounded.Delete, t("Padam", "Delete")) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).navigationBarsPadding().imePadding().padding(16.dp)) {
                Button(
                    onClick = { onSave(); nav.back() }, enabled = canSave,
                    modifier = Modifier.fillMaxWidth().height(54.dp), shape = MaterialTheme.shapes.medium
                ) { Icon(Icons.Rounded.Check, null); Spacer(Modifier.size(8.dp)); Text(t("Simpan", "Save")) }
            }
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
    if (confirm && onDelete != null) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(t("Padam rekod ini?", "Delete this record?")) },
        text = { Text(t("Tindakan ini tidak boleh dibatalkan.", "This cannot be undone.")) },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete(); nav.back() }) { Text(t("Padam", "Delete"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(t("Batal", "Cancel")) } }
    )
}

@Composable
private fun FormSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SwitchRow(label: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun VehiclePicker(vehicles: List<Vehicle>, selected: Long, onSelect: (Long) -> Unit, allowNone: Boolean = false) {
    val ids = (if (allowNone) listOf(0L) else emptyList()) + vehicles.map { it.id }
    val byId = vehicles.associateBy { it.id }
    ChipSelector(ids, selected, { if (it == 0L) t("Umum", "General") else byId[it]?.let { v -> "${v.name} · ${v.plateNumber}" } ?: "" }, onSelect)
}

/* ------------------------------ Vehicle ------------------------------ */

@Composable
fun VehicleEditScreen(vm: AppViewModel, nav: Nav, id: Long) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val existing = vehicles.firstOrNull { it.id == id }

    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var plate by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(VehicleType.CAR.name) }
    var brand by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableStateOf("") }
    var color by rememberSaveable { mutableStateOf("") }
    var mileage by rememberSaveable { mutableStateOf("") }
    var roadTax by rememberSaveable { mutableStateOf<Long?>(null) }
    var insurance by rememberSaveable { mutableStateOf<Long?>(null) }
    var insurer by rememberSaveable { mutableStateOf("") }
    var nextDate by rememberSaveable { mutableStateOf<Long?>(null) }
    var nextKm by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var accent by rememberSaveable { mutableStateOf(vehicles.size % Accents.size) }

    LaunchedEffect(existing) {
        if (!loaded && existing != null) existing.run {
            name = this.name; plate = plateNumber; type = this.type; brand = this.brand; model = this.model
            year = this.year?.toString() ?: ""; color = this.color; mileage = this.mileage.toString()
            roadTax = roadTaxExpiry; insurance = insuranceExpiry; insurer = insuranceCompany
            nextDate = nextServiceDate; nextKm = nextServiceMileage?.toString() ?: ""; notes = this.notes
            accent = this.accent; loaded = true
        }
    }

    FormScaffold(
        title = if (id == 0L) t("Tambah Kenderaan", "Add Vehicle") else t("Edit Kenderaan", "Edit Vehicle"),
        nav = nav,
        canSave = name.isNotBlank() && plate.isNotBlank(),
        onSave = {
            val v = (existing ?: Vehicle(name = "", plateNumber = "")).copy(
                name = name.trim(), plateNumber = plate.trim().uppercase(), type = type,
                brand = brand.trim(), model = model.trim(), year = year.toIntOrNullClean(), color = color.trim(),
                mileage = mileage.toIntOrNullClean() ?: 0, roadTaxExpiry = roadTax, insuranceExpiry = insurance,
                insuranceCompany = insurer.trim(), nextServiceDate = nextDate, nextServiceMileage = nextKm.toIntOrNullClean(),
                notes = notes.trim(), accent = accent
            )
            vm.saveVehicle(v)
        }
    ) {
        // Live preview
        Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(accentBrush(accent)).padding(20.dp)) {
            Column {
                Text(name.ifBlank { t("Nama kenderaan", "Vehicle name") }, color = onAccent(accent), style = MaterialTheme.typography.titleLarge)
                Text(plate.uppercase().ifBlank { "ABC 1234" }, color = onAccent(accent).copy(alpha = 0.85f), style = MaterialTheme.typography.titleSmall)
            }
            Icon(VehicleType.of(type).icon(), null, tint = onAccent(accent).copy(alpha = 0.25f), modifier = Modifier.size(56.dp).align(Alignment.CenterEnd))
        }
        Accents.indices.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { i ->
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(accentBrush(i))
                            .then(
                                if (i == accent) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                else if (accentIsLight(i)) Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape) else Modifier
                            )
                            .clickable { accent = i }
                            .testTag("accent_$i")
                    )
                }
            }
        }

        FormSection(t("Maklumat Asas", "Basic Info")) {
            FormField(name, { name = it }, t("Nama panggilan (cth: Myvi Ayah) *", "Nickname (e.g. Dad's Myvi) *"))
            FormField(plate, { plate = it.uppercase() }, t("No. pendaftaran *", "Registration no. *"))
            FieldLabel(t("Jenis", "Type"))
            ChipSelector(VehicleType.entries, VehicleType.of(type), { it.label }, { type = it.name }, icon = { it.icon() })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FormField(brand, { brand = it }, t("Jenama", "Brand"), Modifier.weight(1f))
                FormField(model, { model = it }, "Model", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FormField(year, { year = it.take(4) }, t("Tahun", "Year"), Modifier.weight(1f), KeyboardType.Number)
                FormField(color, { color = it }, t("Warna", "Colour"), Modifier.weight(1f))
            }
            FormField(mileage, { mileage = it }, t("Bacaan odometer", "Odometer reading"), keyboard = KeyboardType.Number, suffix = "km")
        }
        FormSection(t("Cukai Jalan & Insurans", "Road Tax & Insurance")) {
            DateField(t("Tarikh luput cukai jalan", "Road tax expiry date"), roadTax, { roadTax = it })
            DateField(t("Tarikh luput insurans", "Insurance expiry date"), insurance, { insurance = it })
            FormField(insurer, { insurer = it }, t("Syarikat insurans", "Insurance company"))
        }
        FormSection(t("Servis Seterusnya", "Next Service")) {
            DateField(t("Tarikh servis", "Service date"), nextDate, { nextDate = it })
            FormField(nextKm, { nextKm = it }, t("Atau pada bacaan", "Or at odometer"), keyboard = KeyboardType.Number, suffix = "km")
        }
        FormSection(t("Nota", "Notes")) {
            FormField(notes, { notes = it }, t("No. casis, no. enjin, dll.", "Chassis no., engine no., etc."), singleLine = false)
        }
        Spacer(Modifier.height(8.dp))
    }
}

/* ---------------------------- Maintenance ---------------------------- */

@Composable
fun MaintenanceEditScreen(vm: AppViewModel, nav: Nav, vehicleId: Long, id: Long) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val records by vm.maintenance.collectAsStateWithLifecycle()
    val existing = records.firstOrNull { it.id == id }

    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var vid by rememberSaveable { mutableStateOf(vehicleId) }
    var category by rememberSaveable { mutableStateOf(MaintenanceCategory.SERVICE.name) }
    var title by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf<Long?>(Dates.today()) }
    var mileage by rememberSaveable { mutableStateOf("") }
    var cost by rememberSaveable { mutableStateOf("") }
    var workshop by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var setNext by rememberSaveable { mutableStateOf(id == 0L) }
    var nextDate by rememberSaveable { mutableStateOf<Long?>(LocalDate.now().plusMonths(6).toEpochDay()) }
    var nextKm by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(existing) {
        if (!loaded && existing != null) existing.run {
            vid = vehicleId; category = this.category; title = this.title; date = this.date
            mileage = this.mileage?.toString() ?: ""; cost = this.cost.plain(); workshop = this.workshop; notes = this.notes
            loaded = true
        }
    }
    val vehicle = vehicles.firstOrNull { it.id == vid }
    LaunchedEffect(vehicle?.id) {
        if (id == 0L && vehicle != null && mileage.isEmpty() && vehicle.mileage > 0) {
            mileage = vehicle.mileage.toString()
            nextKm = (vehicle.mileage + 10_000).toString()
        }
    }
    val cat = MaintenanceCategory.of(category)

    FormScaffold(
        title = if (id == 0L) t("Rekod Servis", "Service Record") else t("Edit Rekod", "Edit Record"),
        nav = nav,
        canSave = vehicle != null && date != null,
        onSave = {
            val km = mileage.toIntOrNullClean()
            vm.saveMaintenance(
                (existing ?: MaintenanceRecord(vehicleId = vid, date = 0, category = "", title = "")).copy(
                    vehicleId = vid, date = date!!, category = category, title = title.trim(), mileage = km,
                    cost = cost.toDoubleOrNullClean() ?: 0.0, workshop = workshop.trim(), notes = notes.trim()
                )
            )
            if (setNext && (cat == MaintenanceCategory.SERVICE || cat == MaintenanceCategory.OIL) && vehicle != null) {
                vm.saveVehicle(
                    vehicle.copy(
                        nextServiceDate = nextDate, nextServiceMileage = nextKm.toIntOrNullClean(),
                        mileage = maxOf(vehicle.mileage, km ?: 0)
                    )
                )
            }
        },
        onDelete = existing?.let { { vm.deleteMaintenance(it) } }
    ) {
        FormSection(t("Kenderaan", "Vehicles")) { VehiclePicker(vehicles, vid, { vid = it }) }
        FormSection(t("Butiran", "Details")) {
            FieldLabel(t("Kategori", "Category"))
            ChipSelector(MaintenanceCategory.entries, cat, { it.label }, { category = it.name }, icon = { it.icon() })
            FormField(title, { title = it }, t("Keterangan (cth: Servis 40,000 km)", "Description (e.g. 40,000 km service)"))
            DateField(t("Tarikh", "Date"), date, { date = it }, clearable = false)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FormField(mileage, { mileage = it }, "Odometer", Modifier.weight(1f), KeyboardType.Number, suffix = "km")
                FormField(cost, { cost = it }, t("Kos", "Cost"), Modifier.weight(1f), KeyboardType.Decimal, prefix = "RM ")
            }
            FormField(workshop, { workshop = it }, t("Bengkel / pusat servis", "Workshop / service centre"))
            FormField(notes, { notes = it }, t("Nota (alat ganti ditukar, dll.)", "Notes (parts replaced, etc.)"), singleLine = false)
        }
        if (id == 0L && (cat == MaintenanceCategory.SERVICE || cat == MaintenanceCategory.OIL)) {
            FormSection(t("Servis Seterusnya", "Next Service")) {
                SwitchRow(t("Tetapkan servis seterusnya", "Set next service"), t("Dapatkan peringatan sebelum tiba masa servis", "Get reminded before the service is due"), setNext) { setNext = it }
                if (setNext) {
                    DateField(t("Tarikh servis seterusnya", "Next service date"), nextDate, { nextDate = it })
                    FormField(nextKm, { nextKm = it }, t("Atau pada bacaan", "Or at odometer"), keyboard = KeyboardType.Number, suffix = "km")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/* ------------------------------- Fuel -------------------------------- */

@Composable
fun FuelEditScreen(vm: AppViewModel, nav: Nav, vehicleId: Long, id: Long) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val records by vm.fuel.collectAsStateWithLifecycle()
    val existing = records.firstOrNull { it.id == id }

    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var vid by rememberSaveable { mutableStateOf(vehicleId) }
    var date by rememberSaveable { mutableStateOf<Long?>(Dates.today()) }
    var liters by rememberSaveable { mutableStateOf("") }
    var cost by rememberSaveable { mutableStateOf("") }
    var mileage by rememberSaveable { mutableStateOf("") }
    var full by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(existing) {
        if (!loaded && existing != null) existing.run {
            vid = vehicleId; date = this.date; liters = this.liters.plain(); cost = this.cost.plain()
            mileage = this.mileage?.toString() ?: ""; full = fullTank; loaded = true
        }
    }
    val l = liters.toDoubleOrNullClean()
    val c = cost.toDoubleOrNullClean()

    FormScaffold(
        title = if (id == 0L) t("Isi Minyak", "Refuel") else t("Edit Isian", "Edit Refuel"),
        nav = nav,
        canSave = vehicles.any { it.id == vid } && date != null && (l ?: 0.0) > 0 && c != null,
        onSave = {
            vm.saveFuel(
                (existing ?: FuelRecord(vehicleId = vid, date = 0, liters = 0.0, cost = 0.0)).copy(
                    vehicleId = vid, date = date!!, liters = l!!, cost = c!!, mileage = mileage.toIntOrNullClean(), fullTank = full
                )
            )
        },
        onDelete = existing?.let { { vm.deleteFuel(it) } }
    ) {
        FormSection(t("Kenderaan", "Vehicles")) { VehiclePicker(vehicles, vid, { vid = it }) }
        FormSection(t("Butiran Isian", "Refuel Details")) {
            DateField(t("Tarikh", "Date"), date, { date = it }, clearable = false)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FormField(cost, { cost = it }, t("Jumlah", "Total"), Modifier.weight(1f), KeyboardType.Decimal, prefix = "RM ")
                FormField(liters, { liters = it }, t("Liter", "Litres"), Modifier.weight(1f), KeyboardType.Decimal, suffix = "L")
            }
            if (l != null && c != null && l > 0) Text(
                t("Harga seliter: RM %.2f", "Price per litre: RM %.2f").format(c / l),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary
            )
            FormField(mileage, { mileage = it }, "Odometer", keyboard = KeyboardType.Number, suffix = "km")
            SwitchRow(t("Tangki penuh", "Full tank"), t("Untuk pengiraan km/L yang tepat", "For accurate km/L calculation"), full) { full = it }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/* ----------------------------- Reminder ------------------------------ */

private val reminderSuggestions: List<String> get() = listOf(
    t("Pemeriksaan Puspakom", "Puspakom inspection"), t("Bayaran ansuran", "Loan instalment"), t("Lesen memandu", "Driving licence"), t("Tukar tayar", "Change tyres"), t("Alignment & balancing", "Alignment & balancing"), t("Tukar bateri", "Replace battery"), t("Cuci kereta", "Car wash")
)

@Composable
fun ReminderEditScreen(vm: AppViewModel, nav: Nav, vehicleId: Long, id: Long) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val existing = reminders.firstOrNull { it.id == id }

    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var vid by rememberSaveable { mutableStateOf(vehicleId) }
    var title by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf<Long?>(LocalDate.now().plusMonths(1).toEpochDay()) }
    var notes by rememberSaveable { mutableStateOf("") }
    var done by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(existing) {
        if (!loaded && existing != null) existing.run {
            vid = vehicleId ?: 0L; title = this.title; date = this.date; notes = this.notes; done = this.done; loaded = true
        }
    }

    FormScaffold(
        title = if (id == 0L) t("Peringatan Baharu", "New Reminder") else t("Edit Peringatan", "Edit Reminder"),
        nav = nav,
        canSave = title.isNotBlank() && date != null,
        onSave = {
            vm.saveReminder(
                (existing ?: Reminder(title = "", date = 0)).copy(
                    vehicleId = vid.takeIf { it != 0L }, title = title.trim(), date = date!!, notes = notes.trim(), done = done
                )
            )
        },
        onDelete = existing?.let { { vm.deleteReminder(it) } }
    ) {
        FormSection(t("Untuk", "For")) { VehiclePicker(vehicles, vid, { vid = it }, allowNone = true) }
        FormSection(t("Peringatan", "Reminder")) {
            FormField(title, { title = it }, t("Tajuk *", "Title *"))
            ChipSelector(reminderSuggestions, title, { it }, { title = it })
            DateField(t("Tarikh", "Date"), date, { date = it }, clearable = false)
            FormField(notes, { notes = it }, t("Nota", "Notes"), singleLine = false)
            if (id != 0L) SwitchRow(t("Selesai", "Done"), null, done) { done = it }
        }
        Spacer(Modifier.height(8.dp))
    }
}
