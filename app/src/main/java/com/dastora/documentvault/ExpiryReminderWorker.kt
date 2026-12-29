// یہ Worker دستاویز کی میعاد ختم ہونے سے پہلے موبائل پر اطلاع دکھاتا ہے۔
package com.dastora.documentvault

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class ExpiryReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val documentName = inputData.getString("documentName")
            ?: return Result.failure()

        val expiryDate = inputData.getLong("expiryDate", 0L)
        if (expiryDate == 0L) return Result.failure()

        val channelId = "document_expiry_reminders"
        val notificationManager =
            applicationContext.getSystemService(
                Context.NOTIFICATION_SERVICE
            ) as NotificationManager

        // موبائل میں یاددہانی کے لیے نوٹیفکیشن چینل بنائیں۔
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Document Expiry Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            notificationManager.createNotificationChannel(channel)
        }

        // Android 13 یا نئے ورژن میں نوٹیفکیشن کی اجازت چیک کریں۔
        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }

        val notification = NotificationCompat.Builder(
            applicationContext,
            channelId
        )
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Document Expiry Reminder")
            .setContentText(
                "$documentName is expiring soon. Expiry date: " +
                        java.text.SimpleDateFormat(
                            "dd-MM-yyyy",
                            java.util.Locale.getDefault()
                        ).format(java.util.Date(expiryDate))
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext)
            .notify(documentName.hashCode(), notification)

        return Result.success()
    }
}