package com.garajsaya.app.ui.screens

import com.garajsaya.app.util.t
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Check
import com.garajsaya.app.util.I18n
import com.garajsaya.app.util.Lang
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.garajsaya.app.AppViewModel
import com.garajsaya.app.BuildConfig
import com.garajsaya.app.ui.Nav
import com.garajsaya.app.ui.components.AppCard
import com.garajsaya.app.ui.components.IconBadge
import com.garajsaya.app.ui.components.ListRow
import com.garajsaya.app.ui.theme.StatusColors
import com.garajsaya.app.util.Dates
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Days since the last backup, or null if never backed up. */
fun backupAge(lastBackup: Long?): Long? = lastBackup?.let { Dates.today() - it }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AppViewModel, nav: Nav) {
    val lastBackup by vm.lastBackup.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val show: (String) -> Unit = { scope.launch { snackbar.showSnackbar(it) } }
    var pendingRestore by remember { mutableStateOf<android.net.Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { vm.exportTo(it, show) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { pendingRestore = it }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(t("Tetapan", "Settings")) },
                navigationIcon = { IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Kembali", "Back")) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Bahasa / Language", style = MaterialTheme.typography.titleMedium)
            AppCard {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Translate, MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.size(14.dp))
                        Text(
                            t("Pilih bahasa paparan app", "Choose the app display language"),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Lang.entries.forEach { l ->
                            val selected = I18n.lang == l
                            val onClick = { I18n.set(context, l) }
                            val label: @Composable () -> Unit = {
                                if (selected) { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)) }
                                Text(l.display)
                            }
                            if (selected) Button(onClick, Modifier.weight(1f).height(48.dp), shape = MaterialTheme.shapes.medium) { label() }
                            else OutlinedButton(onClick, Modifier.weight(1f).height(48.dp), shape = MaterialTheme.shapes.medium) { label() }
                        }
                    }
                }
            }

            Text(modifier = Modifier.padding(top = 8.dp), text = t("Sandaran Data", "Data Backup"), style = MaterialTheme.typography.titleMedium)
            AppCard {
                Column(Modifier.padding(16.dp)) {
                    val age = backupAge(lastBackup)
                    val color = when {
                        age == null -> StatusColors.Overdue
                        age > 30 -> StatusColors.Warning
                        else -> StatusColors.Ok
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.CloudUpload, color)
                        Spacer(Modifier.size(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t("Sandaran terakhir", "Last backup"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                when (age) {
                                    null -> t("Belum pernah dibuat", "Never")
                                    0L -> t("Hari ini", "Today")
                                    else -> t("${Dates.format(lastBackup)} ($age hari lalu)", "${Dates.format(lastBackup)} ($age days ago)")
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        t("Simpan semua kenderaan, rekod servis, rekod minyak dan peringatan ke dalam satu fail. ", "Save all vehicles, service records, fuel records and reminders into a single file. ") +
                            t("Simpan fail itu di Google Drive atau hantar kepada diri sendiri supaya data selamat jika telefon hilang atau ditukar.", "Keep the file in Google Drive or send it to yourself so your data is safe if you lose or change your phone."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { exportLauncher.launch("garajsaya-sandaran-${LocalDate.now()}.json") },
                        enabled = !busy, modifier = Modifier.fillMaxWidth().height(50.dp), shape = MaterialTheme.shapes.medium
                    ) { Icon(Icons.Rounded.CloudUpload, null); Spacer(Modifier.size(8.dp)); Text(t("Sandarkan sekarang", "Back up now")) }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                        enabled = !busy, modifier = Modifier.fillMaxWidth().height(50.dp), shape = MaterialTheme.shapes.medium
                    ) { Icon(Icons.Rounded.Restore, null); Spacer(Modifier.size(8.dp)); Text(t("Pulihkan daripada fail", "Restore from file")) }
                }
            }

            Text(t("Tentang", "About"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            AppCard {
                ListRow(
                    icon = { IconBadge(Icons.Rounded.Info, MaterialTheme.colorScheme.primary) },
                    title = "Garaj Saya ${BuildConfig.VERSION_NAME}",
                    subtitle = t("Data disimpan dalam telefon ini sahaja · ${vehicles.size} kenderaan", "Data is stored on this phone only · ${vehicles.size} vehicles")
                )
            }
        }
    }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            icon = { Icon(Icons.Rounded.Warning, null, tint = StatusColors.Critical) },
            title = { Text(t("Pulihkan data?", "Restore data?")) },
            text = { Text(t("Semua data sedia ada dalam app ini akan diganti dengan data daripada fail sandaran. Tindakan ini tidak boleh dibatalkan.", "All existing data in this app will be replaced with the data from the backup file. This cannot be undone.")) },
            confirmButton = {
                TextButton(onClick = { pendingRestore = null; vm.importFrom(uri, show) }) { Text(t("Pulihkan", "Restore"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(t("Batal", "Cancel")) } }
        )
    }
}
