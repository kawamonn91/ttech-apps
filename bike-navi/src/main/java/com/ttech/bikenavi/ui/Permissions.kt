package com.ttech.bikenavi.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ttech.track.ui.TrackPermissions

/** ナビに必要な権限・設定の状況 */
data class PermState(
    val location: Boolean,
    val notifications: Boolean,
    /** 端末の位置情報(GPS)がオンか */
    val gpsOn: Boolean,
) {
    val canNavigate: Boolean get() = location && gpsOn
}

fun readPermState(context: Context): PermState {
    val base = TrackPermissions.readBaseState(context)
    return PermState(location = base.location, notifications = base.notifications, gpsOn = base.gpsOn)
}

/** 権限の状況。設定画面から戻ってきたとき(画面が再表示されたとき)にも読み直す */
@Composable
fun rememberPermState(): State<PermState> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(readPermState(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state.value = readPermState(context) }
    return state
}

class PermissionActions(
    val requestLocation: () -> Unit,
    val openAppSettings: () -> Unit,
    val openLocationSettings: () -> Unit,
)

@Composable
fun rememberPermissionActions(onResult: () -> Unit = {}): PermissionActions {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onResult() }
    return PermissionActions(
        requestLocation = { launcher.launch(TrackPermissions.locationRequestPermissions()) },
        openAppSettings = { TrackPermissions.openAppSettings(context) },
        openLocationSettings = { TrackPermissions.openLocationSettings(context) },
    )
}
