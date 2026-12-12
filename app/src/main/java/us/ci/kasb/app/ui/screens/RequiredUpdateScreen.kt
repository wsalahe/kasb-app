package us.ci.kasb.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import us.ci.kasb.app.UpdateGate
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbScaffold
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.PrimaryButton

private const val APK_URL = "https://github.com/wsalahe/kasb-app/releases/latest/download/app-release.apk"

@Composable
internal fun RequiredUpdateScreen(gate: UpdateGate, onRetry: () -> Unit) {
    val s = LocalStr.current
    val context = LocalContext.current
    var couldNotOpen by remember { mutableStateOf(false) }
    val required = gate as? UpdateGate.Required
    KasbScaffold(title = if (required == null) s.updateCheckUnavailable else s.updateRequired) {
        Spacer(Modifier.height(12.dp))
        Text(if (required == null) s.updateReconnect else s.updateRequiredBody,
            style = MaterialTheme.typography.bodyLarge, color = Kasb.Text)
        Spacer(Modifier.height(18.dp))
        if (required != null) {
            PrimaryButton(s.updateNow, {
                couldNotOpen = try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APK_URL)))
                    false
                } catch (_: ActivityNotFoundException) {
                    true
                }
            })
            if (couldNotOpen) {
                Spacer(Modifier.height(12.dp))
                ErrorNote(s.updateBrowserMissing)
            }
        } else {
            PrimaryButton(s.updateRetry, onRetry)
        }
    }
}
