package us.ci.kasb.app.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import us.ci.kasb.app.InstallResult
import us.ci.kasb.app.UpdateDownload
import us.ci.kasb.app.UpdateGate
import us.ci.kasb.app.UpdateInstaller
import us.ci.kasb.app.UpdatePolicy
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbScaffold
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.PrimaryButton

// The update is fetched by the app itself and then handed to the system installer. Android shows
// its own confirmation, so what is promised here is a ready file plus one tap. A failed download
// leaves the retry and a browser fallback on screen instead of a dead end.
@Composable
internal fun RequiredUpdateScreen(gate: UpdateGate, onRetry: () -> Unit) {
    val s = LocalStr.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val required = gate as? UpdateGate.Required
    var state by remember { mutableStateOf<UpdateDownload>(UpdateDownload.Idle) }
    var needsPermission by remember { mutableStateOf(false) }
    var noBrowser by remember { mutableStateOf(false) }

    KasbScaffold(title = if (required == null) s.updateCheckUnavailable else s.updateRequired) {
        Spacer(Modifier.height(12.dp))
        Text(
            if (required == null) s.updateReconnect else s.updateRequiredBody,
            style = MaterialTheme.typography.bodyLarge,
            color = Kasb.Text,
        )
        Spacer(Modifier.height(18.dp))
        if (required == null) {
            PrimaryButton(s.updateRetry, onRetry)
            return@KasbScaffold
        }
        val current = state
        when (current) {
            is UpdateDownload.Running -> {
                Text(s.updateDownloading, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = current.percent / 100f,
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp)),
                    color = Kasb.Violet,
                    trackColor = Kasb.Card2,
                )
                Spacer(Modifier.height(8.dp))
                Text("${current.percent}%", style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            }
            is UpdateDownload.Ready -> {
                PrimaryButton(s.updateInstallNow, {
                    needsPermission = when (UpdateInstaller.install(context, current.file)) {
                        InstallResult.NeedsPermission -> true
                        InstallResult.Failed -> {
                            state = UpdateDownload.Failed("install_failed")
                            false
                        }
                        InstallResult.Started -> false
                    }
                })
                if (needsPermission) {
                    Spacer(Modifier.height(12.dp))
                    ErrorNote(s.updateAllowInstall)
                }
            }
            else -> {
                PrimaryButton(s.updateNow, {
                    needsPermission = false
                    state = UpdateDownload.Running(0, 0, required.size)
                    scope.launch {
                        state = UpdateInstaller.download(
                            context = context,
                            url = required.url,
                            expectedSize = required.size,
                            version = required.version,
                        ) { progress -> state = progress }
                    }
                })
                if (current is UpdateDownload.Failed) {
                    Spacer(Modifier.height(12.dp))
                    ErrorNote(s.updateDownloadFailed)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        GhostButton(s.updateOpenBrowser, {
            noBrowser = !UpdateInstaller.openDownloadPage(context, required?.url ?: UpdatePolicy.APK_URL)
        })
        if (noBrowser) {
            Spacer(Modifier.height(12.dp))
            ErrorNote(s.updateBrowserMissing)
        }
    }
}
