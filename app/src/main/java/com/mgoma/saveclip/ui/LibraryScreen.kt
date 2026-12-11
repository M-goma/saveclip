package com.mgoma.saveclip.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mgoma.saveclip.R
import com.mgoma.saveclip.core.DownloadItem
import com.mgoma.saveclip.core.DownloadManager
import com.mgoma.saveclip.core.DownloadStatus

@Composable
fun LibraryScreen(modifier: Modifier = Modifier) {
    val items by DownloadManager.items.collectAsState()
    if (items.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.library_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.id }) { DownloadRow(it) }
    }
}

@Composable
private fun DownloadRow(item: DownloadItem) {
    val ctx = LocalContext.current
    val audio = item.qualityId == "audio"
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 96.dp, height = 60.dp).clip(RoundedCornerShape(10.dp))) {
                    AsyncImage(item.thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    if (audio) Icon(Icons.Default.MusicNote, null, Modifier.align(Alignment.Center))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    val meta = listOfNotNull(item.platform.label.takeIf { it.isNotEmpty() }, qualityLabel(item.qualityId)).joinToString(" · ")
                    Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            when (item.status) {
                DownloadStatus.QUEUED, DownloadStatus.RUNNING -> {
                    if (item.status == DownloadStatus.RUNNING && !item.processing && item.progress > 0f) {
                        LinearProgressIndicator(progress = { item.progress / 100f }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val label = when {
                            item.status == DownloadStatus.QUEUED -> stringResource(R.string.status_queued)
                            item.processing -> stringResource(R.string.status_merging)
                            else -> stringResource(R.string.status_running) + " " + item.progress.toInt() + "%" +
                                (item.speed?.let { " · $it" } ?: "")
                        }
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { DownloadManager.cancel(item.id) }) {
                            Icon(Icons.Default.Close, stringResource(R.string.cancel))
                        }
                    }
                }
                DownloadStatus.DONE -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.status_done), Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = { open(ctx, item) }) { Icon(Icons.Default.PlayArrow, stringResource(R.string.open)) }
                    IconButton(onClick = { share(ctx, item) }) { Icon(Icons.Default.Share, stringResource(R.string.share)) }
                    IconButton(onClick = { DownloadManager.remove(item.id) }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
                }
                DownloadStatus.FAILED, DownloadStatus.CANCELED -> Row(verticalAlignment = Alignment.CenterVertically) {
                    val failed = item.status == DownloadStatus.FAILED
                    Text(
                        if (failed) stringResource(R.string.status_failed) + (item.error?.takeIf { it != "interrupted" }?.let { ": $it" } ?: "")
                        else stringResource(R.string.status_canceled),
                        Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    IconButton(onClick = { DownloadManager.retry(item.id) }) { Icon(Icons.Default.Refresh, stringResource(R.string.retry)) }
                    IconButton(onClick = { DownloadManager.remove(item.id) }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
                }
            }
        }
    }
}

private fun mimeOf(item: DownloadItem) = if (item.qualityId == "audio") "audio/*" else "video/*"

private fun open(ctx: android.content.Context, item: DownloadItem) {
    val uri = item.fileUri?.let(Uri::parse) ?: return
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeOf(item)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try { ctx.startActivity(i) } catch (e: Exception) {
        Toast.makeText(ctx, ctx.getString(R.string.cannot_open), Toast.LENGTH_SHORT).show()
    }
}

private fun share(ctx: android.content.Context, item: DownloadItem) {
    val uri = item.fileUri?.let(Uri::parse) ?: return
    val send = Intent(Intent.ACTION_SEND).setType(mimeOf(item)).putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(send, null))
}
