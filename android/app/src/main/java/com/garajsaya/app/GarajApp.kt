package com.garajsaya.app

import com.garajsaya.app.util.t
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.garajsaya.app.data.AppDatabase
import com.garajsaya.app.data.Repository
import com.garajsaya.app.sync.GoogleAuth
import com.garajsaya.app.sync.HttpDrive
import com.garajsaya.app.sync.SyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.garajsaya.app.util.I18n
import com.garajsaya.app.worker.ReminderWorker
import java.util.concurrent.TimeUnit

class GarajApp : Application(), Configuration.Provider {
    override val workManagerConfiguration: Configuration get() = Configuration.Builder().build()

    val repository by lazy { Repository(AppDatabase.get(this)) }
    val drive by lazy { HttpDrive() }
    val auth by lazy { GoogleAuth(this) }
    /** Google Drive sync; every local change schedules an upload a few seconds later. */
    val sync by lazy {
        SyncManager(AppDatabase.get(this), getSharedPreferences("sync", MODE_PRIVATE), drive, auth, CoroutineScope(SupervisorJob() + Dispatchers.Default))
            .also { s -> repository.onChange = { s.schedule() } }
    }

    override fun onCreate() {
        super.onCreate()
        I18n.init(this)
        sync // connect repository changes to sync
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(ReminderWorker.CHANNEL, t("Peringatan tarikh luput", "Expiry reminders"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = t("Cukai jalan, insurans, servis dan peringatan lain", "Road tax, insurance, service and other reminders") }
        )
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "due_check",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS).build()
        )
    }
}
