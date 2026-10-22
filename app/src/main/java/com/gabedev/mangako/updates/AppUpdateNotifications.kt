package com.gabedev.mangako.updates

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import com.gabedev.mangako.MainActivity
import com.gabedev.mangako.R

object AppUpdateNotifications {
    const val REVIEW_ACTION = "com.gabedev.mangako.REVIEW_APP_UPDATE"
    private const val CHANNEL = "app_updates"
    private const val AVAILABLE_ID = 4201
    private const val DOWNLOAD_ID = 4202

    private fun manager(context: Context): NotificationManager {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.updates_title), NotificationManager.IMPORTANCE_DEFAULT))
        }
        return manager
    }

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 4201,
        Intent(context, MainActivity::class.java).setAction(REVIEW_ACTION)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun available(context: Context, release: AppRelease) {
        val manager = manager(context)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        manager.notify(AVAILABLE_ID, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.updates_available, release.tag))
            .setContentText(context.getString(R.string.updates_notification_review))
            .setContentIntent(openApp(context)).setAutoCancel(true).build())
    }

    fun dismissAvailable(context: Context) { manager(context).cancel(AVAILABLE_ID) }

    fun ready(context: Context, release: AppRelease) {
        val manager = manager(context)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        manager.notify(AVAILABLE_ID, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.updates_ready, release.tag))
            .setContentText(context.getString(R.string.updates_ready_description))
            .setContentIntent(openApp(context)).setAutoCancel(true).build())
    }

    fun downloading(context: Context, progress: Int): ForegroundInfo {
        manager(context)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(context.getString(R.string.updates_downloading))
            .setContentText("$progress%")
            .setProgress(100, progress, false)
            .setContentIntent(openApp(context)).setOngoing(true).setOnlyAlertOnce(true).build()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(DOWNLOAD_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(DOWNLOAD_ID, notification)
    }
}
