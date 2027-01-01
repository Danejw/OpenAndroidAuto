package net.prototux.aare.mirror

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.prototux.aare.DiagLog
import net.prototux.aare.R
import net.prototux.aare.host.CarRuntime
import net.prototux.aare.service.ProjectionService
import net.prototux.aare.ui.launchableApps

internal data class PhoneAppItem(val pkg: String, val label: String, val icon: Bitmap?)

/** Independent of privileged helpers, and denied if the actual driving report is unknown. */
internal fun phoneAppUseAllowed(
    live: Boolean, known: Boolean, driving: Boolean, moving: Boolean,
    restricted: Boolean, ignoreDriving: Boolean,
): Boolean = live && known && !driving && !moving && !restricted && !ignoreDriving

private fun openPhoneApp(context: Context, pkg: String): Boolean {
    val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
    // An ordinary Android activity launch. Android may deny a background start; do not
    // elevate privileges or treat returning from startActivity as proof of success.
    return runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}

@Composable
internal fun PhoneAppPicker(runtime: CarRuntime, onSelect: (PhoneAppItem) -> Unit, onMirror: () -> Unit) {
    val context = LocalContext.current
    val consent = ProjectionService.state.collectAsState().value.audioCapture
    val foreground by MirrorTouchService.foregroundApp.collectAsState()
    val apps by produceState<List<PhoneAppItem>?>(null) {
        value = withContext(Dispatchers.IO) { launchableApps(context).map { PhoneAppItem(it.pkg, it.label, it.icon) } }
    }
    var search by remember { mutableStateOf("") }
    val canSelect = consent && MirrorTouchService.instance != null && runtime.phoneAppLaunchAllowed
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.phone_apps_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Button(onClick = onMirror) { Text(stringResource(R.string.phone_apps_current_screen)) }
        }
        if (!consent) Text(stringResource(R.string.mirror_need_screen_capture))
        else if (MirrorTouchService.instance == null) Text(stringResource(R.string.mirror_need_accessibility))
        OutlinedTextField(
            value = search, onValueChange = { search = it }, singleLine = true,
            label = { Text(stringResource(R.string.phone_apps_search)) },
            modifier = Modifier.fillMaxWidth(),
        )
        val list = apps
        if (list == null) Text(stringResource(R.string.setup_app_list_loading))
        else LazyColumn {
            items(list.filter { it.label.contains(search, ignoreCase = true) }, key = { it.pkg }) { app ->
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = canSelect) {
                        if (!runtime.phoneAppLaunchAllowed || !consent || MirrorTouchService.instance == null) return@clickable
                        val locked = context.getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
                        if (locked) return@clickable
                        val alreadyShown = foreground == app.pkg
                        val requested = alreadyShown || openPhoneApp(context, app.pkg)
                        DiagLog.add("phone apps: ${app.pkg} launch ${if (requested) "requested" else "unavailable"}")
                        // Wait for the selected app to be in the foreground before showing its pixels.
                        onSelect(app)
                    }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    app.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(40.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Text(app.label, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
