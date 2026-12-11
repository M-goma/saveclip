package com.mgoma.saveclip.core

/** A quality the user can pick. [id] is "best", "audio" or "h<height>" (e.g. "h1080"). */
data class QualityOption(val id: String, val audioOnly: Boolean, val maxHeight: Int?) {
    companion object {
        val BEST = QualityOption("best", false, null)
        val AUDIO = QualityOption("audio", true, null)

        fun height(h: Int) = QualityOption("h$h", false, h)

        fun fromId(id: String): QualityOption = when {
            id == "audio" -> AUDIO
            id.startsWith("h") -> id.drop(1).toIntOrNull()?.let { height(it) } ?: BEST
            else -> BEST
        }
    }
}

object Quality {
    private val tiers = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144)

    /** Snaps a real video height (e.g. 1088) to the tier the user sees (e.g. 1080). */
    fun tierOf(height: Int): Int = tiers.firstOrNull { height >= it - 8 } ?: height

    /**
     * Builds the list shown to the user: best, each available tier (high to low), then audio.
     * With no height info (some sites hide it) only best + audio are offered.
     */
    fun buildOptions(availableHeights: Collection<Int>): List<QualityOption> {
        val distinctTiers = availableHeights.filter { it > 0 }.map(::tierOf).distinct().sortedDescending()
        return buildList {
            add(QualityOption.BEST)
            distinctTiers.forEach { add(QualityOption.height(it)) }
            add(QualityOption.AUDIO)
        }
    }

    /** yt-dlp arguments for the chosen quality (no shell quoting needed: ProcessBuilder). */
    fun args(option: QualityOption): List<String> {
        if (option.audioOnly) {
            return listOf("-f", "bestaudio/best", "-x", "--audio-format", "mp3", "--audio-quality", "0")
        }
        val h = option.maxHeight
        val selector = if (h == null) {
            "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/b"
        } else {
            "bv*[height<=$h][ext=mp4]+ba[ext=m4a]/b[height<=$h][ext=mp4]/bv*[height<=$h]+ba/b[height<=$h]/b"
        }
        return listOf("-f", selector, "--merge-output-format", "mp4")
    }
}
