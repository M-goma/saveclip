package com.mgoma.saveclip

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.mgoma.saveclip.core.AppSettings
import com.mgoma.saveclip.core.AppUpdater
import com.mgoma.saveclip.ui.AboutScreen
import com.mgoma.saveclip.ui.HomeScreen
import com.mgoma.saveclip.ui.LibraryScreen
import com.mgoma.saveclip.ui.MainViewModel
import com.mgoma.saveclip.ui.OnboardingScreen
import com.mgoma.saveclip.ui.SaveClipTheme
import com.mgoma.saveclip.ui.SettingsScreen
import com.mgoma.saveclip.ui.StatusScreen
import com.mgoma.saveclip.ui.UpdateUi

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent { SaveClipTheme { AppRoot(vm) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) vm.applySharedText(i.getStringExtra(Intent.EXTRA_TEXT))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot(vm: MainViewModel) {
    val ctx = LocalContext.current

    if (!AppSettings.onboarded) {
        OnboardingScreen(onFinish = { AppSettings.finishOnboarding() })
        return
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val askNotifications = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // Quiet once-a-day check for a new app version.
    LaunchedEffect(Unit) { vm.checkUpdate(manual = false) }

    LaunchedEffect(vm.message) {
        vm.message?.let { Toast.makeText(ctx, ctx.getString(it), Toast.LENGTH_SHORT).show(); vm.consumeMessage() }
    }
    LaunchedEffect(vm.installPending) {
        val apk = vm.installPending ?: return@LaunchedEffect
        if (!AppUpdater.install(ctx, apk)) {
            Toast.makeText(ctx, ctx.getString(R.string.upd_need_permission), Toast.LENGTH_LONG).show()
        }
        vm.consumeInstall()
    }

    val inSub = vm.showSettings || vm.showAbout
    BackHandler(enabled = inSub) { if (vm.showAbout) vm.showAbout = false else vm.showSettings = false }

    when (val u = vm.update) {
        is UpdateUi.Available -> AlertDialog(
            onDismissRequest = vm::dismissUpdate,
            title = { Text(stringResource(R.string.upd_available_title, u.info.version)) },
            text = {
                Text(stringResource(R.string.upd_available_body, android.text.format.Formatter.formatShortFileSize(ctx, u.info.sizeBytes), BuildConfig.VERSION_NAME))
            },
            confirmButton = { TextButton(onClick = vm::startUpdate) { Text(stringResource(R.string.upd_download)) } },
            dismissButton = { TextButton(onClick = vm::dismissUpdate) { Text(stringResource(R.string.upd_later)) } }
        )
        is UpdateUi.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.upd_downloading, u.percent)) },
            text = { LinearProgressIndicator(progress = { u.percent / 100f }, modifier = Modifier.padding(top = 8.dp)) },
            confirmButton = {}
        )
        UpdateUi.None -> Unit
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(when { vm.showAbout -> R.string.about_title; vm.showSettings -> R.string.settings; else -> R.string.app_name })) },
                navigationIcon = {
                    if (inSub) {
                        IconButton(onClick = { if (vm.showAbout) vm.showAbout = false else vm.showSettings = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    if (!inSub) {
                        IconButton(onClick = { vm.showSettings = true }) {
                            Icon(Icons.Default.Settings, stringResource(R.string.settings))
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!inSub) {
                NavigationBar {
                    NavigationBarItem(vm.tab == 0, { vm.tab = 0 }, { Icon(Icons.Default.Download, null) }, label = { Text(stringResource(R.string.tab_download)) })
                    NavigationBarItem(vm.tab == 1, { vm.tab = 1 }, { Icon(Icons.Default.VideoLibrary, null) }, label = { Text(stringResource(R.string.tab_library)) })
                    NavigationBarItem(vm.tab == 2, { vm.tab = 2 }, { Icon(Icons.Default.PhotoLibrary, null) }, label = { Text(stringResource(R.string.tab_status)) })
                }
            }
        }
    ) { pad ->
        val m = Modifier.padding(pad)
        when {
            vm.showAbout -> AboutScreen(vm, m)
            vm.showSettings -> SettingsScreen(vm, m)
            vm.tab == 0 -> HomeScreen(vm, onDownload = askNotifications, modifier = m)
            vm.tab == 1 -> LibraryScreen(m)
            else -> StatusScreen(m)
        }
    }
}
