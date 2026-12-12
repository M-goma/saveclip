package com.mgoma.saveclip.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.compose.AsyncImage
import com.mgoma.saveclip.R
import com.mgoma.saveclip.core.FolderOpener
import com.mgoma.saveclip.core.MediaSaver
import com.mgoma.saveclip.core.StatusFile
import com.mgoma.saveclip.core.StatusRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREFS = "saveclip"
private fun treeKey(kind: String) = "status_tree_$kind"

@Composable
fun StatusScreen(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var kind by rememberSaveable { mutableStateOf(StatusRepo.KIND_WA) }
    var connected by remember { mutableStateOf(connectedKinds(ctx)) }

    // Open on whichever app is already connected.
    LaunchedEffect(connected) {
        if (kind !in connected && connected.isNotEmpty()) kind = connected.first()
    }

    if (connected.isEmpty()) {
        ConnectPane(ctx, modifier) { connected = connectedKinds(ctx); kind = it }
    } else {
        StatusGrid(ctx, kind, connected, modifier,
            onKind = { kind = it },
            onConnectMore = { connected = connectedKinds(ctx); kind = it },
            onDisconnect = {
                ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(treeKey(kind)).apply()
                connected = connectedKinds(ctx)
            })
    }
}

private fun connectedKinds(ctx: Context): List<String> {
    val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    return listOf(StatusRepo.KIND_WA, StatusRepo.KIND_BIZ).filter { p.getString(treeKey(it), null) != null }
}

private fun treeUri(ctx: Context, kind: String): Uri? =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(treeKey(kind), null)?.let(Uri::parse)

/** Folder picker that remembers permission. [onPicked] gets the kind that was just connected. */
@Composable
private fun rememberFolderPicker(ctx: Context, onPicked: (String) -> Unit): (String) -> Unit {
    var pendingKind by remember { mutableStateOf(StatusRepo.KIND_WA) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(treeKey(pendingKind), uri.toString()).apply()
            onPicked(pendingKind)
        }
    }
    return { k -> pendingKind = k; launcher.launch(StatusRepo.initialUri(k)) }
}

@Composable
private fun ConnectPane(ctx: Context, modifier: Modifier, onConnected: (String) -> Unit) {
    val pick = rememberFolderPicker(ctx, onConnected)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.wa_intro), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.wa_howto), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { pick(StatusRepo.KIND_WA) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.wa_connect_wa)) }
        OutlinedButton(onClick = { pick(StatusRepo.KIND_BIZ) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.wa_connect_biz)) }
    }
}

@Composable
private fun StatusGrid(
    ctx: Context, kind: String, connected: List<String>, modifier: Modifier,
    onKind: (String) -> Unit, onConnectMore: (String) -> Unit, onDisconnect: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pick = rememberFolderPicker(ctx, onConnectMore)
    var files by remember { mutableStateOf<List<StatusFile>?>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    var showVideos by rememberSaveable { mutableStateOf(false) }
    var savedKeys by remember { mutableStateOf(loadSaved(ctx)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    LaunchedEffect(kind, refresh) {
        val tree = treeUri(ctx, kind)
        files = if (tree == null) emptyList() else withContext(Dispatchers.IO) { runCatching { StatusRepo.list(ctx, tree) }.getOrNull() }
    }

    var preview by remember { mutableStateOf<PreviewTarget?>(null) }

    Column(modifier.fillMaxSize()) {
        preview?.let { PreviewDialog(it) { preview = null } }
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (connected.size > 1) {
                FilterChip(kind == StatusRepo.KIND_WA, { onKind(StatusRepo.KIND_WA) }, { Text("WhatsApp") })
                FilterChip(kind == StatusRepo.KIND_BIZ, { onKind(StatusRepo.KIND_BIZ) }, { Text("Business") })
            }
            FilterChip(!showVideos, { showVideos = false }, { Text(stringResource(R.string.wa_images)) })
            FilterChip(showVideos, { showVideos = true }, { Text(stringResource(R.string.wa_videos)) })
            Box(Modifier.weight(1f))
            IconButton(onClick = { refresh++ }) { Icon(Icons.Default.Refresh, stringResource(R.string.wa_refresh)) }
        }

        val list = files
        when {
            list == null -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.wa_wrong_folder), color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pick(kind) }) { Text(if (kind == StatusRepo.KIND_BIZ) stringResource(R.string.wa_connect_biz) else stringResource(R.string.wa_connect_wa)) }
                    TextButton(onClick = onDisconnect) { Text(stringResource(R.string.wa_disconnect)) }
                }
            }
            else -> {
                val shown = list.filter { it.isVideo == showVideos }
                if (shown.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.wa_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(onClick = {
                            scope.launch {
                                val toSave = shown.filter { it.key !in savedKeys }
                                val ok = withContext(Dispatchers.IO) { toSave.count { saveStatus(ctx, it) } }
                                savedKeys = loadSaved(ctx)
                                Toast.makeText(ctx, ctx.getString(R.string.saved_n, ok), Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.Download, null, Modifier.size(18.dp))
                            Text(" " + stringResource(R.string.save_all))
                        }
                        Box(Modifier.weight(1f))
                        TextButton(onClick = onDisconnect) { Text(stringResource(R.string.wa_disconnect)) }
                    }
                    val savePath = if (showVideos) "Movies/SaveClip/WhatsApp" else "Pictures/SaveClip/WhatsApp"
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.saved_in, savePath),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = {
                            if (!FolderOpener.open(ctx, savePath)) {
                                Toast.makeText(ctx, ctx.getString(R.string.cannot_open_folder), Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.FolderOpen, null, Modifier.size(18.dp))
                            Text(" " + stringResource(R.string.open_folder))
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(shown, key = { it.uri.toString() }) { f ->
                            StatusCell(f, f.key in savedKeys,
                                onOpen = { preview = PreviewTarget(f.uri, f.mime) },
                                onSave = {
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) { saveStatus(ctx, f) }
                                        savedKeys = loadSaved(ctx)
                                        Toast.makeText(ctx, ctx.getString(if (ok) R.string.saved else R.string.save_failed), Toast.LENGTH_SHORT).show()
                                    }
                                })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCell(f: StatusFile, saved: Boolean, onOpen: () -> Unit, onSave: () -> Unit) {
    Box(Modifier.aspectRatio(0.75f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpen)) {
        AsyncImage(f.uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (f.isVideo) {
            Icon(Icons.Default.PlayArrow, null, Modifier.align(Alignment.Center).size(34.dp), tint = MaterialTheme.colorScheme.inverseOnSurface)
        }
        Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(34.dp),
            shape = CircleShape,
            color = if (saved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            onClick = { if (!saved) onSave() }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (saved) Icons.Default.Check else Icons.Default.Download,
                    stringResource(if (saved) R.string.saved else R.string.save),
                    Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

private fun loadSaved(ctx: Context): Set<String> =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet("saved_status", emptySet()) ?: emptySet()

private fun saveStatus(ctx: Context, f: StatusFile): Boolean = try {
    ctx.contentResolver.openInputStream(f.uri)!!.use { input ->
        MediaSaver.saveStream(ctx, input, f.name, f.mime, "SaveClip/WhatsApp")
    }
    val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    p.edit().putStringSet("saved_status", loadSaved(ctx) + f.key).apply()
    true
} catch (e: Throwable) {
    false
}
