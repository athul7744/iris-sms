package app.clearsms.ui.common

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import app.clearsms.R

/**
 * Runs a send, asking first for the permission it needs. The default SMS app
 * already has it, so most people never see the question. The phone permission
 * comes along because a send names its SIM.
 *
 * Refused, nothing is sent and the text stays in the box.
 */
@Composable
fun rememberSendGate(): (send: () -> Unit) -> Unit {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            val send = waiting
            waiting = null
            if (granted[Manifest.permission.SEND_SMS] == true) {
                send?.invoke()
            } else {
                Toast.makeText(context, R.string.send_needs_permission, Toast.LENGTH_LONG).show()
            }
        }
    return remember(context, launcher) {
        { send ->
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                send()
            } else {
                waiting = send
                launcher.launch(arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE))
            }
        }
    }
}
