package com.mgoma.saveclip.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.compose.AsyncImage
import com.mgoma.saveclip.R
import com.mgoma.saveclip.core.EngineState
import com.mgoma.saveclip.core.Engine
import com.mgoma.saveclip.core.ErrorKind
import com.mgoma.saveclip.core.LinkUtils
import com.mgoma.saveclip.core.Platform
import com.mgoma.saveclip.core.QualityOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun qualityLabel(id: String): String = when {
    id == "best" -> stringResource(R.string.q_best)
    id == "audio" -> stringResource(R.string.q_audio)
    id.startsWith("h") -> id.drop(1) + "p"
    else -> id
}

fun formatDuration(sec: Int): String {
    if (sec <= 0) return ""
    val h = sec / 3600
    val m = sec % 3600 / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainViewModel, onDownload: () -> Unit, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val engine by Engine.state.collectAsState()
    var clipLink by remember { mutableStateOf<String?>(null) }

    // Android only lets a focused app read the clipboard, so wait a beat after resume.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            delay(350)
            clipLink = LinkUtils.extractUrl(clipboard.getText()?.text)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.home_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (engine is EngineState.Loading) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text(stringResource(R.string.engine_loading), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        (engine as? EngineState.Failed)?.let {
            Text(stringResource(R.string.engine_failed, it.message), color = MaterialTheme.colorScheme.error)
        }

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !vm.batchMode, onClick = { vm.batchMode = false },
                shape = SegmentedButtonDefaults.itemShape(0, 2)
            ) { Text(stringResource(R.string.mode_single)) }
            SegmentedButton(
                selected = vm.batchMode, onClick = { vm.batchMode = true },
                shape = SegmentedButtonDefaults.itemShape(1, 2)
            ) { Text(stringResource(R.string.mode_batch)) }
        }

        if (vm.batchMode) {
        BatchCard(vm, onDownload)
        } else {
        OutlinedTextField(
            value = vm.url,
            onValueChange = vm::onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.hint_link)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { vm.analyze() }),
            trailingIcon = {
                if (vm.url.isNotEmpty()) {
                    IconButton(onClick = vm::clear) { Icon(Icons.Default.Close, stringResource(R.string.clear)) }
                } else {
                    IconButton(onClick = {
                        val t = clipboard.getText()?.text
                        if (!t.isNullOrBlank()) vm.onUrlChange(LinkUtils.extractUrl(t) ?: t.trim())
                    }) { Icon(Icons.Default.ContentPaste, stringResource(R.string.paste)) }
                }
            }
        )

        val link = clipLink
        if (link != null && vm.url.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.clipboard_found), style = MaterialTheme.typography.labelMedium)
                        Text(link, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { vm.onUrlChange(link); vm.analyze(); clipLink = null }) {
                        Text(stringResource(R.string.use_it))
                    }
                }
            }
        }

        val platform = LinkUtils.platformOf(vm.url)
        Button(
            onClick = vm::analyze,
            enabled = vm.url.isNotBlank() && vm.state !is AnalyzeState.Loading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (vm.state is AnalyzeState.Loading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.analyzing))
            } else {
                Icon(Icons.Default.Search, null)
                Spacer(Modifier.size(8.dp))
                Text(
                    if (platform != Platform.OTHER) stringResource(R.string.analyze) + " · " + platform.label
                    else stringResource(R.string.analyze)
                )
            }
        }

        when (val s = vm.state) {
            is AnalyzeState.Error -> ErrorCard(s)
            is AnalyzeState.Ready -> ResultCard(vm, s, onDownload)
            else -> Unit
        }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            listOf("YouTube", "Facebook", "LinkedIn", "Instagram", "TikTok", "X").forEach {
                AssistChip(onClick = {}, label = { Text(it) }, enabled = false)
            }
        }
        Text(
            stringResource(R.string.legal_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ErrorCard(e: AnalyzeState.Error) {
    val text = when (e.kind) {
        ErrorKind.PRIVATE -> stringResource(R.string.err_private)
        ErrorKind.UNSUPPORTED -> stringResource(R.string.err_unsupported)
        ErrorKind.NETWORK -> stringResource(R.string.err_network)
        ErrorKind.BLOCKED -> stringResource(R.string.err_blocked)
        ErrorKind.UNKNOWN -> stringResource(R.string.err_unknown, e.detail)
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                if (e.detail.isNotBlank() && e.kind != ErrorKind.UNKNOWN) {
                    SelectionContainer {
                        Text(
                            e.detail,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultCard(vm: MainViewModel, s: AnalyzeState.Ready, onDownload: () -> Unit) {
    val ctx = LocalContext.current
    Card(shape = RoundedCornerShape(20.dp)) {
        Column {
            Box {
                AsyncImage(
                    model = s.meta.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                )
                val dur = formatDuration(s.meta.durationSec)
                if (dur.isNotEmpty()) {
                    Text(
                        dur,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(s.meta.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                s.meta.uploader?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.choose_quality), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    s.options.forEach { opt ->
                        FilterChip(
                            selected = vm.selected.id == opt.id,
                            onClick = { vm.select(opt) },
                            label = { Text(qualityLabel(opt.id)) }
                        )
                    }
                }
                Button(
                    onClick = {
                        onDownload()
                        vm.download()
                        Toast.makeText(ctx, ctx.getString(R.string.started), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Download, null)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.download) + " · " + qualityLabel(vm.selected.id))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchCard(vm: MainViewModel, onDownload: () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val count = LinkUtils.extractUrls(vm.batchText).size
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = vm.batchText,
                onValueChange = { vm.batchText = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 5,
                maxLines = 10,
                placeholder = { Text(stringResource(R.string.batch_hint)) },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    val t = clipboard.getText()?.text
                    if (!t.isNullOrBlank()) vm.batchText = if (vm.batchText.isBlank()) t else vm.batchText.trimEnd() + "\n" + t
                }) {
                    Icon(Icons.Default.ContentPaste, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.paste))
                }
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.batch_count, count), style = MaterialTheme.typography.labelLarge)
            }
            Text(stringResource(R.string.choose_quality), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("best", "h1080", "h720", "h480", "audio").forEach { id ->
                    FilterChip(selected = vm.batchQuality == id, onClick = { vm.batchQuality = id }, label = { Text(qualityLabel(id)) })
                }
            }
            Button(
                enabled = count > 0,
                onClick = {
                    onDownload()
                    val n = vm.downloadBatch()
                    Toast.makeText(
                        ctx,
                        ctx.getString(if (n > 0) R.string.batch_started else R.string.batch_none, n),
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Download, null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.batch_start) + if (count > 0) " · $count" else "")
            }
        }
    }
}
