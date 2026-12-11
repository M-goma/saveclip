package com.mgoma.saveclip.core

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

data class StatusFile(val uri: Uri, val name: String, val mime: String, val size: Long, val modified: Long) {
    val isVideo get() = mime.startsWith("video/")
    val key get() = "$name|$size"
}

/** Reads WhatsApp's hidden ".Statuses" folder through a folder permission the user grants (Storage Access Framework). */
object StatusRepo {
    const val KIND_WA = "wa"
    const val KIND_BIZ = "biz"

    private const val BASE = "content://com.android.externalstorage.documents/document/primary%3A"

    /** Where the folder picker should start, so the user only needs to confirm. */
    fun initialUri(kind: String): Uri = Uri.parse(
        if (kind == KIND_BIZ) BASE + "Android%2Fmedia%2Fcom.whatsapp.w4b%2FWhatsApp%20Business%2FMedia%2F.Statuses"
        else BASE + "Android%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia%2F.Statuses"
    )

    /** Accepts the chosen folder itself, or any parent of it (searches a few levels down). */
    fun findStatusesDir(ctx: Context, tree: Uri): DocumentFile? {
        val root = DocumentFile.fromTreeUri(ctx, tree) ?: return null
        if (root.name == ".Statuses") return root
        var level = listOf(root)
        repeat(5) {
            val next = mutableListOf<DocumentFile>()
            for (dir in level) {
                for (child in dir.listFiles()) {
                    if (!child.isDirectory) continue
                    if (child.name == ".Statuses") return child
                    next += child
                }
            }
            level = next
        }
        return null
    }

    /** Returns null when the statuses folder can't be found, otherwise the photos and videos newest first. */
    fun list(ctx: Context, tree: Uri): List<StatusFile>? {
        val dir = findStatusesDir(ctx, tree) ?: return null
        return dir.listFiles()
            .filter { it.isFile && it.name != ".nomedia" }
            .mapNotNull {
                val mime = it.type ?: return@mapNotNull null
                if (!mime.startsWith("image/") && !mime.startsWith("video/")) return@mapNotNull null
                StatusFile(it.uri, it.name ?: "status", mime, it.length(), it.lastModified())
            }
            .sortedByDescending { it.modified }
    }
}
