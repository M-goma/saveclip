package com.mgoma.saveclip.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mgoma.saveclip.BuildConfig
import com.mgoma.saveclip.R
import com.mgoma.saveclip.core.DeveloperInfo

private val Purple = Color(0xFF534AB7)
private val PurpleLight = Color(0xFF7F77DD)
private val WhatsAppGreen = Color(0xFF1D9E75)

@Composable
fun AboutScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    fun open(intent: Intent) {
        try { ctx.startActivity(intent) } catch (e: Exception) {
            Toast.makeText(ctx, ctx.getString(R.string.dev_cannot_open), Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(Modifier.size(88.dp).clip(RoundedCornerShape(20.dp)).background(Purple), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
        }
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium)
        Text(
            stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.horizontalGradient(listOf(Purple, PurpleLight)))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(76.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Text(DeveloperInfo.INITIALS, color = Purple, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            Text(stringResource(R.string.dev_label), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
            Text(DeveloperInfo.NAME, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.dev_pitch),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Text(DeveloperInfo.PHONE_DISPLAY, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { open(Intent(Intent.ACTION_VIEW, Uri.parse(DeveloperInfo.whatsappUrl()))) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White)
                ) { Text(stringResource(R.string.dev_whatsapp)) }
                Button(
                    onClick = { open(Intent(Intent.ACTION_DIAL, Uri.parse(DeveloperInfo.dialUri()))) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Purple)
                ) { Text(stringResource(R.string.dev_call)) }
            }
        }

        Button(onClick = { vm.checkUpdate(manual = true) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.check_app_update))
        }
    }
}
