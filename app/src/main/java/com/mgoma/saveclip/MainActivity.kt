package com.mgoma.saveclip

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.mgoma.saveclip.core.Engine
import com.mgoma.saveclip.ui.HomeScreen
import com.mgoma.saveclip.ui.LibraryScreen
import com.mgoma.saveclip.ui.MainViewModel
import com.mgoma.saveclip.ui.SaveClipTheme
import com.mgoma.saveclip.ui.StatusScreen
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val askNotifications = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, null) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.engine_update)) },
                            onClick = {
                                menu = false
                                scope.launch {
                                    val msg = when (Engine.update(ctx)) {
                                        Engine.UpdateResult.UPDATED -> R.string.engine_updated
                                        Engine.UpdateResult.UP_TO_DATE -> R.string.engine_uptodate
                                        Engine.UpdateResult.FAILED -> R.string.engine_update_failed
                                    }
                                    Toast.makeText(ctx, ctx.getString(msg), Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(vm.tab == 0, { vm.tab = 0 }, { Icon(Icons.Default.Download, null) }, label = { Text(stringResource(R.string.tab_download)) })
                NavigationBarItem(vm.tab == 1, { vm.tab = 1 }, { Icon(Icons.Default.VideoLibrary, null) }, label = { Text(stringResource(R.string.tab_library)) })
                NavigationBarItem(vm.tab == 2, { vm.tab = 2 }, { Icon(Icons.Default.PhotoLibrary, null) }, label = { Text(stringResource(R.string.tab_status)) })
            }
        }
    ) { pad ->
        val m = Modifier.padding(pad)
        when (vm.tab) {
            0 -> HomeScreen(vm, onDownload = askNotifications, modifier = m)
            1 -> LibraryScreen(m)
            else -> StatusScreen(m)
        }
    }
}
