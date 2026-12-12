package com.mgoma.saveclip.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mgoma.saveclip.BuildConfig
import com.mgoma.saveclip.R
import com.mgoma.saveclip.core.AppSettings
import com.mgoma.saveclip.core.Engine
import com.mgoma.saveclip.core.FolderOpener
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val qualityChoices = listOf("best", "h1080", "h720", "h480", "audio")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var engineVersion by remember { mutableStateOf("…") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        engineVersion = withContext(Dispatchers.IO) {
            runCatching { Engine.await(); YoutubeDL.versionName(ctx) }.getOrNull() ?: "?"
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Section(stringResource(R.string.set_downloads)) {
            Text(stringResource(R.string.set_default_quality), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                qualityChoices.forEach { id ->
                    FilterChip(AppSettings.quality == id, { AppSettings.updateQuality(id) }, { Text(qualityLabel(id)) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.set_wifi_only), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.set_wifi_only_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(AppSettings.wifiOnly, { AppSettings.updateWifiOnly(it) })
            }
            Text(
                stringResource(R.string.downloads_folder_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = {
                if (!FolderOpener.open(ctx, "Movies/SaveClip")) {
                    Toast.makeText(ctx, ctx.getString(R.string.cannot_open_folder), Toast.LENGTH_SHORT).show()
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.open_folder)) }
        }

        Section(stringResource(R.string.set_appearance)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    AppSettings.THEME_SYSTEM to R.string.theme_system,
                    AppSettings.THEME_LIGHT to R.string.theme_light,
                    AppSettings.THEME_DARK to R.string.theme_dark
                ).forEach { (v, label) ->
                    FilterChip(AppSettings.theme == v, { AppSettings.updateTheme(v) }, { Text(stringResource(label)) })
                }
            }
        }

        Section(stringResource(R.string.set_updates)) {
            Text(stringResource(R.string.app_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.engine_version, engineVersion), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { vm.checkUpdate(manual = true) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.check_app_update))
            }
            OutlinedButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        val msg = when (Engine.update(ctx)) {
                            Engine.UpdateResult.UPDATED -> R.string.engine_updated
                            Engine.UpdateResult.UP_TO_DATE -> R.string.engine_uptodate
                            Engine.UpdateResult.FAILED -> R.string.engine_update_failed
                        }
                        busy = false
                        Toast.makeText(ctx, ctx.getString(msg), Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.engine_update)) }
        }

        OutlinedButton(onClick = { vm.showAbout = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.about_open))
        }

        Text(
            stringResource(R.string.legal_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        }
    }
}
