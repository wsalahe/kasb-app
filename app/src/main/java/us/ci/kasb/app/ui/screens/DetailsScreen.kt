package us.ci.kasb.app.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbField
import us.ci.kasb.app.ui.KasbScaffold
import us.ci.kasb.app.ui.LocalArabic
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.PrimaryButton
import us.ci.kasb.app.ui.Str
import us.ci.kasb.app.ui.errorFor

// The details step the earning gate asks for: the same two fields the site's own page asks for, in
// the app's own form, posted to the same endpoint. The sentence at the top is the site's, and the
// app writes nothing of its own about what the gate means.
@Composable
fun DetailsScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val arabic = LocalArabic.current
    var dob by rememberSaveable { mutableStateOf(vm.user?.dob.orEmpty()) }
    var country by rememberSaveable { mutableStateOf(vm.user?.country?.ifBlank { "EG" } ?: "EG") }
    KasbScaffold(title = s.confirmAgeTitle, onBack = { vm.back() }) {
        Text(s.confirmAgeSub, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        Spacer(Modifier.height(16.dp))
        vm.detailsError?.let { code ->
            ErrorNote(detailsErrorText(s, code))
            Spacer(Modifier.height(12.dp))
        }
        BirthDateField(dob, { dob = it }, arabic = arabic)
        Spacer(Modifier.height(14.dp))
        KasbField(s.country, country, { country = it })
        Spacer(Modifier.height(18.dp))
        PrimaryButton(
            text = s.save,
            onClick = { vm.saveDetails(dob, country) },
            enabled = dob.isNotBlank(),
            busy = vm.busy,
        )
    }
}

// The site's own reasons, mapped to the sentence the app already prints for them on signup. A code
// the app does not know falls through to the generic sentence rather than to the raw code.
internal fun detailsErrorText(s: Str, code: String): String = when (code) {
    "dob_invalid", "dob_underage" -> s.errDob
    "country_invalid" -> s.errCountry
    else -> s.errorFor(code)
}
