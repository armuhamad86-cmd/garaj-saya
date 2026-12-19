package com.garajsaya.app.worker

import com.garajsaya.app.util.t
import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.garajsaya.app.MainActivity
import com.garajsaya.app.R
import com.garajsaya.app.data.AppDatabase
import com.garajsaya.app.data.computeDueItems
import com.garajsaya.app.util.Dates

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.get(applicationContext)
        val due = computeDueItems(db.vehicleDao().getAll(), db.reminderDao().getAll())
            .filter { it.daysLeft <= 14 }
        if (due.isEmpty()) return Result.success()

        val granted = ContextCompat.checkSelfPermission(
            applicationContext, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted && android.os.Build.VERSION.SDK_INT >= 33) return Result.success()

        val lines = due.take(6).map { d ->
            val who = d.vehicle?.let { "${it.plateNumber} · " } ?: ""
            "$who${d.title}: ${Dates.relative(d.daysLeft)}"
        }
        val overdue = due.count { it.daysLeft < 0 }
        val title = if (overdue > 0) t("$overdue perkara telah tamat tempoh!", "$overdue " + (if (overdue == 1) "item has" else "items have") + " expired!") else t("${due.size} perkara hampir tamat tempoh", "${due.size} " + (if (due.size == 1) "item is" else "items are") + " expiring soon")

        val intent = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE
        )
        val style = NotificationCompat.InboxStyle().also { s -> lines.forEach { s.addLine(it) } }
        val n = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(style)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(applicationContext).notify(1001, n)
        } catch (_: SecurityException) { }
        return Result.success()
    }

    companion object { const val CHANNEL = "due" }
}
