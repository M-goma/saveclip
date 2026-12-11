package com.mgoma.saveclip.core

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File
import java.io.InputStream

/** Copies finished files into the shared gallery/music/downloads folders (no storage permission needed on Android 10+). */
object MediaSaver {
    fun mimeFor(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus", "ogg" -> "audio/ogg"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    fun saveFile(ctx: Context, file: File, subFolder: String = "SaveClip"): Uri =
        file.inputStream().use { saveStream(ctx, it, file.name, mimeFor(file.name), subFolder) }

    fun saveStream(ctx: Context, input: InputStream, displayName: String, mime: String, subFolder: String = "SaveClip"): Uri {
        val vol = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val (collection, base) = when {
            mime.startsWith("video/") -> MediaStore.Video.Media.getContentUri(vol) to Environment.DIRECTORY_MOVIES
            mime.startsWith("audio/") -> MediaStore.Audio.Media.getContentUri(vol) to Environment.DIRECTORY_MUSIC
            mime.startsWith("image/") -> MediaStore.Images.Media.getContentUri(vol) to Environment.DIRECTORY_PICTURES
            else -> MediaStore.Downloads.getContentUri(vol) to Environment.DIRECTORY_DOWNLOADS
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$base/$subFolder")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(collection, values) ?: error("MediaStore insert failed")
        try {
            resolver.openOutputStream(uri)?.use { out -> input.copyTo(out) } ?: error("Cannot open output stream")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        return uri
    }
}
