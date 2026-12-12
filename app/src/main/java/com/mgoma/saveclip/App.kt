package com.mgoma.saveclip

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.mgoma.saveclip.core.AppSettings
import com.mgoma.saveclip.core.DownloadManager
import com.mgoma.saveclip.core.Engine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application(), ImageLoaderFactory {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        createChannels()
        AppSettings.init(this)
        DownloadManager.init(this)
        appScope.launch {
            Engine.start(this@App)
            autoUpdateIfStale()
        }
    }

    /** Sites change often; refresh yt-dlp at most once a day, silently. */
    private suspend fun autoUpdateIfStale() {
        val prefs = getSharedPreferences("saveclip", MODE_PRIVATE)
        val last = prefs.getLong("last_update", 0L)
        if (System.currentTimeMillis() - last < 24 * 3600 * 1000L) return
        val r = Engine.update(this)
        if (r != Engine.UpdateResult.FAILED) prefs.edit().putLong("last_update", System.currentTimeMillis()).apply()
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PROGRESS, getString(R.string.notif_channel_progress), NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, getString(R.string.notif_channel_done), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this).components { add(VideoFrameDecoder.Factory()) }.crossfade(true).build()

    companion object {
        const val CHANNEL_PROGRESS = "progress"
        const val CHANNEL_DONE = "done"
    }
}
