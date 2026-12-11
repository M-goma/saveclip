package com.mgoma.saveclip.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mgoma.saveclip.core.DownloadManager
import com.mgoma.saveclip.core.Engine
import com.mgoma.saveclip.core.ErrorKind
import com.mgoma.saveclip.core.ErrorMapper
import com.mgoma.saveclip.core.LinkUtils
import com.mgoma.saveclip.core.Quality
import com.mgoma.saveclip.core.QualityOption
import com.mgoma.saveclip.core.VideoMeta
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface AnalyzeState {
    data object Idle : AnalyzeState
    data object Loading : AnalyzeState
    data class Ready(val meta: VideoMeta, val options: List<QualityOption>) : AnalyzeState
    data class Error(val kind: ErrorKind, val detail: String) : AnalyzeState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    var tab by mutableIntStateOf(0)
    var url by mutableStateOf("")
        private set
    var state by mutableStateOf<AnalyzeState>(AnalyzeState.Idle)
        private set
    var selected by mutableStateOf(QualityOption.BEST)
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
                selected = QualityOption.BEST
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
}
