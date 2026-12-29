// یہ فائل دستاویز کی میعاد سے 7 دن پہلے یاددہانی شیڈول کرتی ہے۔
package com.dastora.documentvault

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object ExpiryReminderScheduler {

    // دستاویز کے لیے یاددہانی مقرر کریں۔
    fun schedule(
        context: Context,
        documentName: String,
        fileName: String,
        expiryDate: Long
    ) {
        val now = System.currentTimeMillis()

        // میعاد گزر چکی ہو تو اس دستاویز کی یاددہانی منسوخ کریں۔
        if (expiryDate <= now) {
            cancel(context, fileName)
            return
        }

        val sevenDays = TimeUnit.DAYS.toMillis(7)
        val reminderTime = expiryDate - sevenDays
        val delay = (reminderTime - now).coerceAtLeast(0L)

        val inputData = Data.Builder()
            .putString("documentName", documentName)
            .putLong("expiryDate", expiryDate)
            .build()

        val request = OneTimeWorkRequestBuilder<ExpiryReminderWorker>()
            .setInputData(inputData)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "expiry_reminder_$fileName",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    // دستاویز حذف یا اس کی میعاد ختم ہونے پر یاددہانی منسوخ کریں۔
    fun cancel(context: Context, fileName: String) {
        WorkManager.getInstance(context)
            .cancelUniqueWork("expiry_reminder_$fileName")
    }
}

