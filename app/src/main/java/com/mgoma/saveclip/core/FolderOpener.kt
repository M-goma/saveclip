package com.mgoma.saveclip.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract

object FolderOpener {
    private const val AUTHORITY = "com.android.externalstorage.documents"

    /** Opens a folder of the phone's main storage (e.g. "Movies/SaveClip") in the file manager. Returns false if nothing could open it. */
    fun open(ctx: Context, relativePath: String): Boolean {
        val uri = DocumentsContract.buildDocumentUri(AUTHORITY, "primary:$relativePath")
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(view)
            return true
        } catch (e: ActivityNotFoundException) {
            // fall through to the system folder picker, starting inside the same folder
        }
        return try {
            ctx.startActivity(
                Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                    .putExtra(DocumentsContract.EXTRA_INITIAL_URI, uri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
