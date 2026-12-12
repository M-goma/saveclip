package com.mgoma.saveclip.ui

import android.app.Application
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mgoma.saveclip.BuildConfig
import com.mgoma.saveclip.R
import com.mgoma.saveclip.core.AppSettings
import com.mgoma.saveclip.core.AppUpdater
import com.mgoma.saveclip.core.DownloadManager
import com.mgoma.saveclip.core.Engine
import com.mgoma.saveclip.core.ErrorKind
import com.mgoma.saveclip.core.ErrorMapper
import com.mgoma.saveclip.core.LinkUtils
import com.mgoma.saveclip.core.Quality
import com.mgoma.saveclip.core.QualityOption
import com.mgoma.saveclip.core.UpdateCheck
import com.mgoma.saveclip.core.UpdateInfo
import com.mgoma.saveclip.core.VideoMeta
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface AnalyzeState {
    data object Idle : AnalyzeState
    data object Loading : AnalyzeState
    data class Ready(val meta: VideoMeta, val options: List<QualityOption>) : AnalyzeState
    data class Error(val kind: ErrorKind, val detail: String) : AnalyzeState
}

sealed interface UpdateUi {
    data object None : UpdateUi
    data class Available(val info: UpdateInfo) : UpdateUi
    data class Downloading(val percent: Int) : UpdateUi
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    var tab by mutableIntStateOf(0)
    var showSettings by mutableStateOf(false)
    var showAbout by mutableStateOf(false)

    var url by mutableStateOf("")
        private set
    var state by mutableStateOf<AnalyzeState>(AnalyzeState.Idle)
        private set
    var selected by mutableStateOf(QualityOption.BEST)
        private set

    // Batch mode
    var batchMode by mutableStateOf(false)
    var batchText by mutableStateOf("")
    var batchQuality by mutableStateOf(AppSettings.quality)

    // App update
    var update by mutableStateOf<UpdateUi>(UpdateUi.None)
        private set
    var message by mutableStateOf<Int?>(null)
        private set
    var installPending by mutableStateOf<java.io.File?>(null)
        private set

    private var job: Job? = null

    fun onUrlChange(value: String) {
        url = value
        if (state !is AnalyzeState.Loading) state = AnalyzeState.Idle
    }

    fun clear() {
        job?.cancel()
        url = ""
        state = AnalyzeState.Idle
    }

    /** Called when another app shares a link to us: fill it in and start analysing right away. */
    fun applySharedText(text: String?) {
        val link = LinkUtils.extractUrl(text) ?: return
        tab = 0
        showSettings = false
        batchMode = false
        url = link
        analyze()
    }

    fun select(option: QualityOption) { selected = option }

    fun analyze() {
        val link = LinkUtils.extractUrl(url) ?: url.trim()
        if (link.isEmpty()) return
        url = link
        job?.cancel()
        state = AnalyzeState.Loading
        job = viewModelScope.launch {
            try {
                val meta = Engine.fetchMeta(link)
                val options = Quality.buildOptions(meta.heights)
                selected = options.firstOrNull { it.id == AppSettings.quality } ?: QualityOption.BEST
                state = AnalyzeState.Ready(meta, options)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                val raw = (e.message ?: "") + (e.cause?.message?.let { "\n$it" } ?: "")
                state = AnalyzeState.Error(ErrorMapper.classify(raw), ErrorMapper.firstError(raw))
            }
        }
    }

    fun download() {
        val ready = state as? AnalyzeState.Ready ?: return
        DownloadManager.enqueue(ready.meta, selected)
    }

    /** Queues every link in the batch box without analysing each first; returns how many were queued. */
    fun downloadBatch(): Int {
        val links = LinkUtils.extractUrls(batchText)
        val option = QualityOption.fromId(batchQuality)
        links.forEach { link ->
            DownloadManager.enqueue(
                VideoMeta(link, link, null, 0, null, LinkUtils.platformOf(link), emptyList()), option
            )
        }
        if (links.isNotEmpty()) batchText = ""
        return links.size
    }

    // ---- app updates ----

    fun consumeMessage() { message = null }
    fun consumeInstall() { installPending = null }

    /** [manual] checks always report a result; automatic checks (once a day) stay silent unless an update exists. */
    fun checkUpdate(manual: Boolean) {
        if (!manual && System.currentTimeMillis() - AppSettings.lastUpdateCheck < 24 * 3600 * 1000L) return
        viewModelScope.launch {
            when (val r = AppUpdater.check(BuildConfig.VERSION_NAME, Build.SUPPORTED_ABIS.toList())) {
                is UpdateCheck.Available -> {
                    AppSettings.lastUpdateCheck = System.currentTimeMillis()
                    update = UpdateUi.Available(r.info)
                }
                UpdateCheck.UpToDate -> {
                    AppSettings.lastUpdateCheck = System.currentTimeMillis()
                    if (manual) message = R.string.upd_latest
                }
                UpdateCheck.Unavailable -> if (manual) message = R.string.upd_unavailable
            }
        }
    }

    fun dismissUpdate() { if (update is UpdateUi.Available) update = UpdateUi.None }

    fun startUpdate() {
        val info = (update as? UpdateUi.Available)?.info ?: return
        update = UpdateUi.Downloading(0)
        viewModelScope.launch {
            try {
                val file = AppUpdater.download(getApplication(), info) { update = UpdateUi.Downloading(it) }
                update = UpdateUi.None
                installPending = file
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                update = UpdateUi.None
                message = R.string.upd_failed
            }
        }
    }

    @StringRes
    fun installMessage(allowed: Boolean): Int? = if (allowed) null else R.string.upd_need_permission
}
