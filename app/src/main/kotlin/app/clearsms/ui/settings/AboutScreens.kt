package app.clearsms.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearsms.R
import app.clearsms.release.ReleaseNotes
import app.clearsms.ui.components.GroupedRow
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar

@Composable
private fun StaticTextScreen(
    title: String,
    onBack: () -> Unit,
    paragraphs: List<Pair<String, String>>,
) {
    Scaffold(
        topBar = {
            DetailTopBar(title = { DetailTitle(title) }, onBack = onBack)
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            paragraphs.forEachIndexed { index, (heading, body) ->
                GroupedRow(index, paragraphs.size) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = heading, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Privacy policy: the on-device processing statement. */
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    StaticTextScreen(
        title = stringResource(R.string.settings_privacy_policy),
        onBack = onBack,
        paragraphs =
            listOf(
                stringResource(R.string.privacy_ondevice_title) to stringResource(R.string.privacy_ondevice_body),
                stringResource(R.string.privacy_no_network_title) to stringResource(R.string.privacy_no_network_body),
                stringResource(R.string.privacy_backups_title) to stringResource(R.string.privacy_backups_body),
                stringResource(R.string.privacy_rules_title) to stringResource(R.string.privacy_rules_body),
            ),
    )
}

/** What changed in every release, newest first. */
@Composable
fun WhatsNewScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    StaticTextScreen(
        title = stringResource(R.string.settings_whats_new),
        onBack = onBack,
        paragraphs = remember(context) { ReleaseNotes.all(context) },
    )
}

/** Static open-source license attributions. */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    StaticTextScreen(
        title = stringResource(R.string.settings_licenses),
        onBack = onBack,
        paragraphs =
            listOf(
                stringResource(R.string.app_name) to stringResource(R.string.licenses_app),
                "Clear SMS" to stringResource(R.string.licenses_origin),
                "AndroidX / Jetpack Compose" to stringResource(R.string.licenses_apache2),
                "Kotlin & kotlinx libraries" to stringResource(R.string.licenses_apache2),
                "Material Components for Android" to stringResource(R.string.licenses_apache2),
                "Dagger / Hilt" to stringResource(R.string.licenses_apache2),
                "Accompanist" to stringResource(R.string.licenses_apache2),
                "Coil" to stringResource(R.string.licenses_apache2),
                "Fraunces" to stringResource(R.string.licenses_ofl),
                "Hanken Grotesk" to stringResource(R.string.licenses_ofl),
                "Lora" to stringResource(R.string.licenses_ofl),
                "Bricolage Grotesque" to stringResource(R.string.licenses_ofl),
                "Inter" to stringResource(R.string.licenses_ofl),
            ),
    )
}

/** Explains why each permission is needed. */
@Composable
fun PermissionsInfoScreen(onBack: () -> Unit) {
    StaticTextScreen(
        title = stringResource(R.string.settings_permissions),
        onBack = onBack,
        paragraphs =
            listOf(
                "READ_SMS / RECEIVE_SMS / RECEIVE_MMS" to stringResource(R.string.perm_sms_body),
                "SEND_SMS" to stringResource(R.string.perm_send_body),
                "READ_CONTACTS" to stringResource(R.string.perm_contacts_body),
                "READ_PHONE_STATE" to stringResource(R.string.perm_phone_body),
                "POST_NOTIFICATIONS" to stringResource(R.string.perm_notifications_body),
                "SCHEDULE_EXACT_ALARM" to stringResource(R.string.perm_alarm_body),
                "RECEIVE_BOOT_COMPLETED" to stringResource(R.string.perm_boot_body),
                "CALL_PHONE" to stringResource(R.string.perm_call_body),
                "INTERNET" to stringResource(R.string.perm_internet_body),
            ),
    )
}
