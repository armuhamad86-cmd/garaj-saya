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
import com.garajsaya.app.util.I18n
import com.garajsaya.app.worker.ReminderWorker
import java.util.concurrent.TimeUnit

class GarajApp : Application(), Configuration.Provider {
    override val workManagerConfiguration: Configuration get() = Configuration.Builder().build()

    val repository by lazy { Repository(AppDatabase.get(this)) }

    override fun onCreate() {
        super.onCreate()
        I18n.init(this)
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
