package us.ci.kasb.app.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.InstallResult
import us.ci.kasb.app.UpdateDownload
import us.ci.kasb.app.UpdateInstaller
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.Panel
import us.ci.kasb.app.ui.PrimaryButton

// A newer build is out. This is an offer, not a wall: the version and what changed, one button that
// downloads the file in the app and hands it to the system installer, and a small way to say later.
// The blocking gate stays separate, for the case where the server raises the minimum version.
@Composable
internal fun OptionalUpdateCard(vm: AppViewModel) {
    val update = vm.optionalUpdate ?: return
    val s = LocalStr.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember(update.version) { mutableStateOf<UpdateDownload>(UpdateDownload.Idle) }
    var needsPermission by remember { mutableStateOf(false) }

    Panel(Modifier.padding(bottom = 12.dp)) {
        Text(
            s.updateCardTitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Kasb.Muted,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            update.version,
            style = MaterialTheme.typography.titleLarge,
            color = Kasb.Text,
        )
        update.notes?.takeIf { it.isNotBlank() }?.let { notes ->
            Spacer(Modifier.height(6.dp))
            Text(notes, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        }
        Spacer(Modifier.height(10.dp))
        when (val current = state) {
            is UpdateDownload.Running -> {
                Text(s.updateDownloading, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = current.percent / 100f,
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp)),
                    color = Kasb.Violet,
                    trackColor = Kasb.Card2,
                )
                Spacer(Modifier.height(6.dp))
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
            }
            is UpdateDownload.Failed -> {
                ErrorNote(s.updateDownloadFailed)
                Spacer(Modifier.height(8.dp))
                PrimaryButton(s.updateRetry, { state = UpdateDownload.Idle })
            }
            else -> PrimaryButton(s.updateNow, {
                state = UpdateDownload.Running(0, 0, update.size)
                scope.launch {
                    state = UpdateInstaller.download(
                        context,
                        update.url,
                        update.size,
                        update.version,
                    ) { progress -> state = progress }
                }
            })
        }
        if (needsPermission) {
            Spacer(Modifier.height(8.dp))
            Text(s.updateAllowInstall, style = MaterialTheme.typography.bodySmall, color = Kasb.Warn)
        }
        Spacer(Modifier.height(2.dp))
        TextButton(onClick = { vm.dismissOptionalUpdate() }) {
            Text(s.updateLater, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        }
    }
}
