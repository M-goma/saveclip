package com.mgoma.saveclip.core

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface EngineState {
    data object Loading : EngineState
    data object Ready : EngineState
    data class Failed(val message: String) : EngineState
}

/** Wraps yt-dlp (Python + ffmpeg bundled in the APK). First start unpacks them, so it is async. */
object Engine {
    private val _state = MutableStateFlow<EngineState>(EngineState.Loading)
    val state: StateFlow<EngineState> = _state.asStateFlow()
    private val mutex = Mutex()

    suspend fun start(ctx: Context) = mutex.withLock {
        if (_state.value is EngineState.Ready) return
        _state.value = EngineState.Loading
        withContext(Dispatchers.IO) {
            try {
                YoutubeDL.getInstance().init(ctx.applicationContext)
                FFmpeg.getInstance().init(ctx.applicationContext)
                _state.value = EngineState.Ready
            } catch (e: Throwable) {
                _state.value = EngineState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    /** Suspends until the engine is usable; throws if initialisation failed. */
    suspend fun await() {
        val s = _state.first { it !is EngineState.Loading }
        if (s is EngineState.Failed) throw IllegalStateException(s.message)
    }

    suspend fun fetchMeta(url: String): VideoMeta = withContext(Dispatchers.IO) {
        await()
        val req = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--no-warnings")
        }
        val info = YoutubeDL.getInstance().getInfo(req)
        val heights = info.formats.orEmpty()
            .filter { (it.vcodec ?: "none") != "none" && it.height > 0 }
            .map { it.height }
            .ifEmpty { listOfNotNull(info.height.takeIf { it > 0 }) }
            .distinct()
        VideoMeta(
            url = url,
            title = info.title ?: info.fulltitle ?: url,
            uploader = info.uploader,
            durationSec = info.duration,
            thumbnail = info.thumbnail,
            platform = LinkUtils.platformOf(url),
            heights = heights
        )
    }

    enum class UpdateResult { UPDATED, UP_TO_DATE, FAILED }

    /** yt-dlp breaks when sites change; updating it is the usual fix. */
    suspend fun update(ctx: Context): UpdateResult = withContext(Dispatchers.IO) {
        try {
            await()
            when (YoutubeDL.getInstance().updateYoutubeDL(ctx.applicationContext)) {
                YoutubeDL.UpdateStatus.DONE -> UpdateResult.UPDATED
                else -> UpdateResult.UP_TO_DATE
            }
        } catch (e: Throwable) {
            UpdateResult.FAILED
        }
    }
}
