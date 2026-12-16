package com.personal.moneybook

import android.app.*
import android.app.job.*
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.room.Room
import com.personal.moneybook.data.*
import java.time.LocalDateTime
import kotlinx.coroutines.*

internal fun Context.billSettings() = getSharedPreferences("appearance_and_notifications", Context.MODE_PRIVATE)

internal suspend fun Context.processBills(store: RecurringStore) {
    val jobs = getSystemService(JobScheduler::class.java) ?: return
    if (!store.hasActiveRules()) {
        jobs.cancel(513)
        return
    }
    if (jobs.getPendingJob(513) == null) {
        check(jobs.schedule(JobInfo.Builder(513, ComponentName(this, RecurringService::class.java))
            .setPeriodic(15 * 60_000L).setPersisted(true).build()) == JobScheduler.RESULT_SUCCESS) {
            "无法安排后台记账"
        }
    }
    val count = store.post(LocalDateTime.now())
    if (count == 0 || !billSettings().getBoolean("notify", false)) return
    if (Build.VERSION.SDK_INT >= 33 &&
        checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val manager = getSystemService(NotificationManager::class.java) ?: return
    manager.createNotificationChannel(NotificationChannel("bills", "周期账单", NotificationManager.IMPORTANCE_DEFAULT))
    manager.notify(513, Notification.Builder(this, "bills")
        .setSmallIcon(android.R.drawable.ic_popup_reminder)
        .setContentTitle("周期账单").setContentText("已自动记账 ${count} 笔")
        .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build())
}

class RecurringService : JobService() {
    private var task: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        task = CoroutineScope(Dispatchers.IO).launch {
            val db = Room.databaseBuilder(applicationContext, MoneyBookDatabase::class.java, "moneybook.db")
                .addMigrations(MoneyBookDatabase.MIGRATION_1_2, MoneyBookDatabase.MIGRATION_2_3,
                    MoneyBookDatabase.MIGRATION_3_4, MoneyBookDatabase.MIGRATION_4_5, MoneyBookDatabase.MIGRATION_5_6)
                .enableMultiInstanceInvalidation().build()
            try {
                processBills(RecurringStore(db))
            } catch (_: Exception) {
                // 事务回滚，下一轮或重新打开应用时重试。
            } finally {
                db.close()
                if (isActive) jobFinished(params, false)
            }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        task?.cancel()
        return true
    }
}
