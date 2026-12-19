package com.garajsaya.app

import com.garajsaya.app.util.t
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.garajsaya.app.data.DueItem
import com.garajsaya.app.data.FuelRecord
import com.garajsaya.app.data.MaintenanceRecord
import com.garajsaya.app.data.Reminder
import com.garajsaya.app.data.Vehicle
import com.garajsaya.app.data.computeDueItems
import android.net.Uri
import com.garajsaya.app.data.AppDatabase
import com.garajsaya.app.data.Backup
import com.garajsaya.app.data.BackupException
import com.garajsaya.app.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as GarajApp).repository
    private val db = AppDatabase.get(app)
    private val prefs = app.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)

    /** Epoch day of the last successful backup, or null. */
    val lastBackup = MutableStateFlow(prefs.getLong("last_backup", -1L).takeIf { it >= 0 })
    val busy = MutableStateFlow(false)

    fun exportTo(uri: Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        busy.value = true
        val msg = try {
            val (json, summary) = Backup.export(db)
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
            }
            val today = Dates.today()
            prefs.edit().putLong("last_backup", today).apply()
            lastBackup.value = today
            t("Sandaran berjaya: $summary", "Backup saved: $summary")
        } catch (e: Exception) {
            t("Gagal menyimpan sandaran: ", "Could not save backup: ") + (e.message ?: t("ralat tidak diketahui", "unknown error"))
        }
        busy.value = false
        onDone(msg)
    }

    fun importFrom(uri: Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        busy.value = true
        val msg = try {
            val text = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            }
            t("Data dipulihkan: ${Backup.import(db, text)}", "Data restored: ${Backup.import(db, text)}")
        } catch (e: BackupException) {
            e.message!!
        } catch (e: Exception) {
            t("Gagal membaca fail: ", "Could not read file: ") + (e.message ?: t("ralat tidak diketahui", "unknown error"))
        }
        busy.value = false
        onDone(msg)
    }
    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    val vehicles = repo.vehicles.state(emptyList())
    val maintenance = repo.maintenance.state(emptyList())
    val fuel = repo.fuel.state(emptyList())
    val reminders = repo.reminders.state(emptyList())
    val loaded = repo.vehicles.combine(repo.reminders) { _, _ -> true }.state(false)
    val dueItems: StateFlow<List<DueItem>> =
        combine(repo.vehicles, repo.reminders) { v, r -> computeDueItems(v, r) }.state(emptyList())

    fun saveVehicle(v: Vehicle) = viewModelScope.launch { repo.saveVehicle(v) }
    fun deleteVehicle(v: Vehicle) = viewModelScope.launch { repo.deleteVehicle(v) }
    fun saveMaintenance(r: MaintenanceRecord) = viewModelScope.launch { repo.saveMaintenance(r) }
    fun deleteMaintenance(r: MaintenanceRecord) = viewModelScope.launch { repo.deleteMaintenance(r) }
    fun saveFuel(r: FuelRecord) = viewModelScope.launch { repo.saveFuel(r) }
    fun deleteFuel(r: FuelRecord) = viewModelScope.launch { repo.deleteFuel(r) }
    fun saveReminder(r: Reminder) = viewModelScope.launch { repo.saveReminder(r) }
    fun deleteReminder(r: Reminder) = viewModelScope.launch { repo.deleteReminder(r) }
}
