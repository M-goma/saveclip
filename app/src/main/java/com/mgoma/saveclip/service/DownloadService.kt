package com.mgoma.saveclip.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.mgoma.saveclip.App
import com.mgoma.saveclip.MainActivity
import com.mgoma.saveclip.R
import com.mgoma.saveclip.core.DownloadItem
import com.mgoma.saveclip.core.DownloadManager
import android.app.PendingIntent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Keeps the process alive (and shows a notification) while downloads are running. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this, NOTIF_ID, build(emptyList()), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
        if (watcher == null) {
            watcher = scope.launch {
                DownloadManager.items.collect { list ->
                    val active = list.filter { it.isActive }
                    if (active.isEmpty()) {
                        ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        runCatching { NotificationManagerCompat.from(this@DownloadService).notify(NOTIF_ID, build(active)) }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun build(active: List<DownloadItem>): Notification {
        val first = active.firstOrNull()
        val title = if (active.size > 1) getString(R.string.notif_running_n, active.size) else getString(R.string.notif_running)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = NotificationCompat.Builder(this, App.CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (first != null) {
            b.setContentText(first.title)
            if (!first.processing && first.progress > 0f) b.setProgress(100, first.progress.toInt(), false)
            else b.setProgress(0, 0, true)
        }
        return b.build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIF_ID = 1001

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, DownloadService::class.java))
        }
    }
}
