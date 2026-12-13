package us.ci.kasb.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.Screen
import us.ci.kasb.app.ui.AdBanner
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbScaffold
import us.ci.kasb.app.ui.KasbField
import us.ci.kasb.app.ui.PrimaryButton
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.NoticeNote
import us.ci.kasb.app.ui.errorFor
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.Panel

// Terms and privacy are still the app's own screens, drawn from bundled text, with a button to
// the live page on the site. Learn and the FAQ are the site's pages inside the app instead, so
// there is no copy of them here to fall behind.

private fun Modifier.clickableCard(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

@Composable
fun ForgotScreen(vm: AppViewModel) {
    val s = LocalStr.current
    var email by rememberSaveable { mutableStateOf("") }
    KasbScaffold(title = s.resetTitle, onBack = { vm.go(Screen.Login) }) {
        Text(s.resetInstructions, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        Spacer(Modifier.height(16.dp))
        if (vm.error != null) {
            ErrorNote(s.errorFor(vm.error))
            Spacer(Modifier.height(12.dp))
        }
        if (vm.notice == "reset_requested") {
            NoticeNote(s.resetRequested)
            Spacer(Modifier.height(12.dp))
        }
        KasbField(s.email, email, { email = it }, keyboard = KeyboardType.Email)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(s.sendResetLink, { vm.requestPasswordReset(email) }, enabled = email.isNotBlank(), busy = vm.busy)
    }
}
