package net.prototux.aare.ui

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import net.prototux.aare.R
import net.prototux.aare.Settings
import net.prototux.aare.permissions.Capability
import net.prototux.aare.permissions.SetupChecklist
import net.prototux.aare.service.ProjectionService
import net.prototux.aare.setup.SetupPermissions

@Composable
internal fun Setup(state: ProjectionService.State, refresh: Int, recheck: () -> Unit, open: (Page) -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? android.app.Activity
    val settings = remember { Settings(ctx) }
    fun rationale(p: String) = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, p)
    // The rationale of each permission just before the request, and the ones asked for in an earlier one.
    var rationaleBefore by remember { mutableStateOf(emptySet<String>()) }
    var askedBefore by remember { mutableStateOf(emptySet<String>()) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        recheck()
        // Denied twice, a permission is no longer asked for: the request answers at once and the row
        // would seem dead, so open OpenAndroidAuto's system settings to grant it there.
        val blocked = activity != null && result.filterValues { !it }.keys.any {
            permissionBlocked(it in rationaleBefore, rationale(it), it in askedBefore)
        }
        if (blocked) ctx.startSafely(appDetails(ctx))
    }
    val runtimePerms = SetupPermissions.forSdk(Build.VERSION.SDK_INT)
    @Suppress("UNUSED_EXPRESSION") refresh
    val privileged = rememberPrivileged()
    // The consent from the collected service state, so the card follows it.
    val rows = SetupChecklist.rows(privileged) { if (it == Capability.SCREEN_CAPTURE) state.audioCapture else it.granted(ctx) }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            ProjectionService.giveAudioConsent(ctx, result.resultCode, data)
        }
        recheck()
    }
    if (rows.isEmpty()) return

    Section(stringResource(R.string.setup_finish_title)) {
        for (row in rows) when (row.item) {
            SetupChecklist.Item.PERMISSIONS ->
                Check(stringResource(R.string.setup_check_permissions_title), stringResource(R.string.setup_check_permissions_subtitle), row.done) {
                    rationaleBefore = runtimePerms.filter(::rationale).toSet()
                    askedBefore = settings.requestedPermissions
                    settings.requestedPermissions = askedBefore + runtimePerms
                    permissions.launch(runtimePerms.toTypedArray())
                }
            SetupChecklist.Item.NOTIFICATION_ACCESS -> Check(stringResource(R.string.setup_check_notification_access_title),
                stringResource(R.string.setup_check_notification_access_subtitle), row.done) { ctx.openFix(Capability.NOTIFICATION_LISTENER) }
            SetupChecklist.Item.AUDIO ->
                Check(stringResource(R.string.audio_settings_title), stringResource(R.string.setup_check_audio_subtitle), row.done) {
                    if (row.done) open(Page.AUDIO)
                    else {
                        if (Build.VERSION.SDK_INT >= 34 && settings.keepNotificationsWhileCapturing) {
                            Toast.makeText(ctx, R.string.audio_capture_pick_any_app, Toast.LENGTH_LONG).show()
                        }
                        Capability.SCREEN_CAPTURE.fixIntent(ctx)?.let(consent::launch) ?: open(Page.AUDIO)
                    }
                }
        }
    }
}

/**
 * Whether a permission the request just denied can no longer be asked for (main setup row). Since Android 11,
 * backing out of the dialog also denies with no rationale, as before any request: so it counts as refused for
 * good only if the rationale went from shown to gone (refused a second time), or it was asked for in an earlier
 * request and still has none (blocked back then).
 */
internal fun permissionBlocked(rationaleBefore: Boolean, rationaleAfter: Boolean, askedBefore: Boolean): Boolean =
    !rationaleAfter && (rationaleBefore || askedBefore)

/** OpenAndroidAuto's page in the system settings, where every permission and access can be granted by hand. */
internal fun appDetails(ctx: Context) = Capability.appDetails(ctx)

/** Opens the screen that grants [capability] ([Capability.fixIntent]), else OpenAndroidAuto's app settings. */
internal fun Context.openFix(capability: Capability) {
    val details = appDetails(this)
    val screen = capability.fixIntent(this) ?: details
    startSafely(screen, details.takeUnless { screen.action == it.action })
}

internal const val SHIZUKU_REQUEST = 42
