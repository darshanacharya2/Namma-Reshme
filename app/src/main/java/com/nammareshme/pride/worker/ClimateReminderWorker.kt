package com.nammareshme.pride.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.nammareshme.pride.R
import com.nammareshme.pride.data.local.ReshmeDatabase
import com.nammareshme.pride.data.repository.ClimateLogRepository
import java.util.concurrent.TimeUnit

/**
 * ClimateReminderWorker — periodic reminder to log climate data.
 *
 * Mirrors the Push Notification Logic in App.tsx:
 *  - Checks if it's been ≥ 4 hours since the last climate log
 *  - If so, fires a notification "Time to log climate data"
 *  - Runs every 3 hours (WorkManager periodic task)
 *
 * Input data keys:
 *  - KEY_BATCH_ID  : ID of the active batch to check
 *  - KEY_USER_NAME : Farmer's name for personalised message
 */
class ClimateReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_BATCH_ID  = "batch_id"
        const val KEY_USER_NAME = "user_name"
        const val WORK_NAME     = "climate_reminder_work"
        const val CHANNEL_ID    = "climate_reminder_channel"
        const val NOTIFICATION_ID = 1001

        /**
         * Schedule (or reschedule) the periodic reminder.
         * Call this from MainActivity whenever the active batch changes
         * or notifications are toggled in Settings.
         */
        fun schedule(context: Context, batchId: String, userName: String) {
            val data = workDataOf(
                KEY_BATCH_ID  to batchId,
                KEY_USER_NAME to userName
            )
            val request = PeriodicWorkRequestBuilder<ClimateReminderWorker>(
                3, TimeUnit.HOURS             // Check every 3 hours (mirrors web app)
            )
                .setInputData(data)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                        .build()
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        /** Cancel reminder (called when notifications disabled or user logs out). */
        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }

    override suspend fun doWork(): Result {
        val batchId  = inputData.getString(KEY_BATCH_ID)  ?: return Result.failure()
        val userName = inputData.getString(KEY_USER_NAME) ?: "Farmer"

        val db = ReshmeDatabase.getInstance(applicationContext)
        val logRepo = ClimateLogRepository(db.climateLogDao())
        val latestLog = logRepo.getLatestLog(batchId)

        val shouldNotify = if (latestLog != null) {
            val lastTime = parseTimestamp(latestLog.timestamp)
            val diffHrs = (System.currentTimeMillis() - lastTime) / (1000 * 60 * 60)
            diffHrs >= 4
        } else {
            true  // No logs at all — definitely remind
        }

        if (shouldNotify) {
            sendNotification(userName)
        }

        return Result.success()
    }

    private fun sendNotification(userName: String) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager

        // Create channel for Android 8+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Climate Logging Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminds you to log rearing house climate 3 times daily"
            }
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sprout)
            .setContentTitle("Climate Logging Reminder")
            .setContentText("Hi $userName! It's time to log climate data for your silkworm batch.")
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("Your silkworm batch needs monitoring. Please check the temperature and humidity in your rearing house and log the readings."))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun parseTimestamp(iso: String): Long {
        return try {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.getDefault())
            sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
            sdf.parse(iso.take(19))?.time ?: 0L
        } catch (e: Exception) { 0L }
    }
}
