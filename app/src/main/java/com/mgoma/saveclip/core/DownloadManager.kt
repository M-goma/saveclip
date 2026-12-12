package com.mgoma.saveclip.core

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mgoma.saveclip.App
import com.mgoma.saveclip.R
import com.mgoma.saveclip.service.DownloadService
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Owns the download queue. Survives screen changes; state is mirrored to disk so history is kept. */
object DownloadManager {
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val slots = Semaphore(2)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    const val WIFI_ONLY = "wifi_only"

    private val historyFile get() = File(app.filesDir, "history.json")
    private val speedRegex = Regex("""at\s+([\d.,]+\s?\S*/s)""")

    fun init(ctx: Context) {
        app = ctx.applicationContext
        val saved = runCatching { DownloadItem.listFromJson(historyFile.readText()) }.getOrDefault(emptyList())
        // Anything that was mid-flight when the app died cannot continue: show it as failed so it can be retried.
        _items.value = saved.map {
            if (it.isActive) it.copy(status = DownloadStatus.FAILED, error = "interrupted") else it
        }
    }

    fun enqueue(meta: VideoMeta, option: QualityOption): String {
        val id = UUID.randomUUID().toString()
        val item = DownloadItem(
            id = id, url = meta.url, title = meta.title, thumbnail = meta.thumbnail,
            platform = meta.platform, qualityId = option.id
        )
        _items.update { listOf(item) + it }
        persist()
        launch(id)
        return id
    }

    fun retry(id: String) {
        val item = _items.value.firstOrNull { it.id == id } ?: return
        if (item.isActive) return
        change(id) { it.copy(status = DownloadStatus.QUEUED, progress = 0f, error = null, processing = false, speed = null) }
        launch(id)
    }

    fun cancel(id: String) {
        val item = _items.value.firstOrNull { it.id == id } ?: return
        if (!item.isActive) return
        change(id) { it.copy(status = DownloadStatus.CANCELED) }
        runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
        jobs[id]?.cancel()
        persist()
    }

    fun remove(id: String) {
        cancel(id)
        _items.update { list -> list.filterNot { it.id == id } }
        persist()
    }

    private fun launch(id: String) {
        DownloadService.start(app)
        jobs[id] = scope.launch { run(id) }
    }

    private suspend fun run(id: String) {
        slots.withPermit {
            val item = get(id) ?: return
            if (item.status == DownloadStatus.CANCELED) return
            if (AppSettings.wifiOnly && app.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered) {
                change(id) { it.copy(status = DownloadStatus.FAILED, error = WIFI_ONLY) }
                jobs.remove(id)
                persist()
                return
            }
            change(id) { it.copy(status = DownloadStatus.RUNNING, progress = 0f, error = null) }
            val dir = File(app.getExternalFilesDir(null) ?: app.filesDir, "tmp/$id").apply { deleteRecursively(); mkdirs() }
            try {
                Engine.await()
                val req = YoutubeDLRequest(item.url).apply {
                    addOption("--no-playlist")
                    addOption("--no-mtime")
                    addOption("-N", 4)
                    addOption("-o", "${dir.absolutePath}/%(title).100B.%(ext)s")
                    addCommands(Quality.args(QualityOption.fromId(item.qualityId)))
                }
                YoutubeDL.getInstance().execute(req, id) { p, eta, line -> onProgress(id, p, eta, line) }

                val out = dir.listFiles()
                    ?.filter { it.isFile && it.extension !in setOf("part", "ytdl", "temp", "tmp") }
                    ?.maxByOrNull { it.length() }
                    ?: error("No output file produced")
                val uri = MediaSaver.saveFile(app, out)
                change(id) {
                    it.copy(
                        status = DownloadStatus.DONE, progress = 100f, fileUri = uri.toString(), processing = false, speed = null,
                        // Batch items start with the link as their title; use the real file name once known.
                        title = if (it.title == it.url) out.nameWithoutExtension else it.title
                    )
                }
                notifyDone(get(id) ?: item, uri, MediaSaver.mimeFor(out.name))
            } catch (e: CancellationException) {
                change(id) { it.copy(status = DownloadStatus.CANCELED) }
                throw e
            } catch (e: Throwable) {
                if (get(id)?.status != DownloadStatus.CANCELED) {
                    val msg = ErrorMapper.firstError(e.message ?: e.javaClass.simpleName)
                    change(id) { it.copy(status = DownloadStatus.FAILED, error = msg, processing = false, speed = null) }
                }
            } finally {
                dir.deleteRecursively()
                jobs.remove(id)
                persist()
            }
        }
    }

    private fun onProgress(id: String, progress: Float, eta: Long, line: String) {
        val processing = line.startsWith("[Merger]") || line.startsWith("[ExtractAudio]") || line.startsWith("[VideoConvertor]")
        val speed = speedRegex.find(line)?.groupValues?.get(1)
        change(id) {
            if (it.status != DownloadStatus.RUNNING) it
            else it.copy(
                progress = if (progress in 0f..100f) progress else it.progress,
                etaSec = eta,
                speed = speed ?: it.speed,
                processing = processing || it.processing && progress < 0f
            )
        }
    }

    private fun get(id: String) = _items.value.firstOrNull { it.id == id }

    private fun change(id: String, f: (DownloadItem) -> DownloadItem) {
        _items.update { list -> list.map { if (it.id == id) f(it) else it } }
    }

    private fun persist() {
        runCatching { historyFile.writeText(DownloadItem.listToJson(_items.value.take(200))) }
    }

    private fun notifyDone(item: DownloadItem, uri: Uri, mime: String) {
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val pi = PendingIntent.getActivity(app, item.id.hashCode(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(app, App.CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(app.getString(R.string.notif_done))
            .setContentText(item.title)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(app).notify(item.id.hashCode(), n) }
    }
}
