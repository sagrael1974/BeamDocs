package com.rafaelpaula.beamdocs.documents.data.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DocumentReminderWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val remindersRepository: DocumentRemindersRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getString(KEY_REMINDER_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.failure()
        val reminder = remindersRepository.getReminder(reminderId) ?: return Result.success()
        if (reminder.isPending) return Result.success()
        if (!context.canPostNotifications()) return Result.success()

        ensureChannel()
        val privateText = context.getString(R.string.reminder_notification_private_body)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.reminder_notification_title))
            .setContentText(privateText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(privateText))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(context.launchPendingIntent())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(reminder.notificationId(), notification)
        return Result.success()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    private fun Context.launchPendingIntent(): PendingIntent? {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun Context.canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder.notificationId(): Int =
        reminderId.hashCode()

    companion object {
        const val KEY_REMINDER_ID = "reminder_id"
        private const val CHANNEL_ID = "document_reminders"
        private const val WORK_NAME_PREFIX = "document_reminder_"

        fun getWorkName(reminderId: String) = "$WORK_NAME_PREFIX$reminderId"
    }
}
