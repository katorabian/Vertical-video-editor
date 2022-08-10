package com.katorabian.editor.helper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.job.JobService
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.katorabian.editor.base.ZERO
import com.katorabian.editor.R

internal class NotificationHelper(context: Context) {

    private var notificationBuilder: NotificationCompat.Builder? = null
    private var notificationManager: NotificationManager? = null

    internal fun createNotificationChannel(context: Context) {
        notificationManager = context.getSystemService(JobService.NOTIFICATION_SERVICE) as NotificationManager

        val notificationChannel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        )
        notificationManager?.createNotificationChannel(notificationChannel)
    }

    internal fun createNotification(context: Context): Notification {
        notificationBuilder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setOngoing(true)
            .setContentTitle(context.getString(R.string.video_manufacturing_process))
            .setSmallIcon(R.drawable.ic_notification_push_general)
            .setColor(ContextCompat.getColor(context, R.color.ic_notification_general))

        return notificationBuilder!!.build()
    }

    internal fun updateProgress(
        context: Context,
        partNumber: Int, partsCount: Int,
        progress: Int, max: Int = 100
    ) {
        val text =
            if (partsCount == SINGLE_PART) null
            else context.getString(
                R.string.part_n_of_m,
                partNumber,
                partsCount
            )

        notificationBuilder?.let {
            it.setProgress(max, progress, false).setContentText(text)

            notificationBuilder?.build()?.let { notification ->
                notificationManager?.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    internal fun notifyProcessEnded(context: Context, purpose: Purpose) {
        notificationBuilder?.let {
            it.setOngoing(false)
            it.setProgress(ZERO, ZERO, false)

            notificationBuilder
                ?.setContentText(
                    when (purpose) {
                        Purpose.COMPLETE -> context.getString(R.string.completed)
                        Purpose.CANCEL -> context.getString(R.string.cancelled)
                    }
                )
                ?.build()
                ?.let { notification ->
                    notificationManager?.notify(NOTIFICATION_ID, notification)
                }
        }
    }

    companion object {
        private const val CHANNEL_ID = "video_editor_channel_id"
        private const val CHANNEL_NAME = "Video editor"

        internal const val NOTIFICATION_ID = 0x3aebca
    }

    enum class Purpose {
        CANCEL, COMPLETE
    }
}