package com.mgoma.saveclip.core

import org.json.JSONArray
import org.json.JSONObject

data class VideoMeta(
    val url: String,
    val title: String,
    val uploader: String?,
    val durationSec: Int,
    val thumbnail: String?,
    val platform: Platform,
    val heights: List<Int>
)

enum class DownloadStatus { QUEUED, RUNNING, DONE, FAILED, CANCELED }

data class DownloadItem(
    val id: String,
    val url: String,
    val title: String,
    val thumbnail: String?,
    val platform: Platform,
    val qualityId: String,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val speed: String? = null,
    val etaSec: Long = -1,
    val processing: Boolean = false,
    val fileUri: String? = null,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isActive get() = status == DownloadStatus.QUEUED || status == DownloadStatus.RUNNING

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("url", url); put("title", title); put("thumb", thumbnail ?: JSONObject.NULL)
        put("platform", platform.name); put("q", qualityId); put("status", status.name)
        put("file", fileUri ?: JSONObject.NULL); put("error", error ?: JSONObject.NULL)
        put("created", createdAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = DownloadItem(
            id = o.getString("id"),
            url = o.getString("url"),
            title = o.optString("title"),
            thumbnail = o.optString("thumb").takeIf { it.isNotEmpty() && it != "null" },
            platform = runCatching { Platform.valueOf(o.optString("platform")) }.getOrDefault(Platform.OTHER),
            qualityId = o.optString("q", "best"),
            status = runCatching { DownloadStatus.valueOf(o.optString("status")) }.getOrDefault(DownloadStatus.FAILED),
            fileUri = o.optString("file").takeIf { it.isNotEmpty() && it != "null" },
            error = o.optString("error").takeIf { it.isNotEmpty() && it != "null" },
            createdAt = o.optLong("created", 0L)
        )

        fun listToJson(items: List<DownloadItem>): String =
            JSONArray().also { arr -> items.forEach { arr.put(it.toJson()) } }.toString()

        fun listFromJson(text: String): List<DownloadItem> = runCatching {
            val arr = JSONArray(text)
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }
}
