package us.ci.kasb.app.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.LocalStr

private const val MINIMUM_AGE = 18

private data class BirthDate(val year: Int, val month: Int, val day: Int) {
    fun apiValue() = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, day)

    fun localCalendar() = GregorianCalendar().apply {
        clear()
        isLenient = false
        set(year, month, day, 12, 0, 0)
    }

    companion object {
        fun from(calendar: Calendar) = BirthDate(
            calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH),
        )

        fun fromApi(value: String): BirthDate? {
            val parts = value.split('-').mapNotNull(String::toIntOrNull)
            if (parts.size != 3) return null
            return BirthDate(parts[0], parts[1] - 1, parts[2])
        }
    }
}

@Composable
internal fun BirthDateField(value: String, onSelected: (String) -> Unit, arabic: Boolean) {
    val s = LocalStr.current
    val context = LocalContext.current
    val locale = Locale.forLanguageTag(if (arabic) "ar-EG" else "en-GB")
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val activeDialog = remember { arrayOfNulls<DatePickerDialog>(1) }
    DisposableEffect(Unit) {
        onDispose { activeDialog[0]?.dismiss() }
    }
    Text(s.dateOfBirth, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
    Spacer(Modifier.height(6.dp))
    val date = BirthDate.fromApi(value)
    val display = date?.let { DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(it.localCalendar().time) }
    val buttonText = if (display == null) s.dateOfBirthHint else "${s.dateOfBirth}: $display"
    GhostButton(buttonText, {
        focus.clearFocus(force = true)
        keyboard?.hide()
        if (activeDialog[0]?.isShowing != true) {
            activeDialog[0] = showBirthDatePicker(context, locale, s.dateOfBirth, date, onSelected)
        }
    })
}

private fun showBirthDatePicker(
    context: Context,
    locale: Locale,
    title: String,
    selected: BirthDate?,
    onSelected: (String) -> Unit,
): DatePickerDialog {
    val configuration = Configuration(context.resources.configuration).apply {
        setLocale(locale)
        setLayoutDirection(locale)
    }
    // Keep the activity as the base context so the dialog has a real window token.
    val localized = android.view.ContextThemeWrapper(context, android.R.style.Theme_Material_Dialog_Alert)
    localized.applyOverrideConfiguration(configuration)
    // Use the same UTC calendar day as the server's age calculation. DatePicker bounds
    // are then set in the phone's local timezone, preserving that calendar date.
    val todayUtc = GregorianCalendar(TimeZone.getTimeZone("UTC"))
    val max = BirthDate.from(todayUtc.clone().let { (it as Calendar).apply { add(Calendar.YEAR, -MINIMUM_AGE) } })
    val fallback = BirthDate.from(todayUtc.apply { add(Calendar.YEAR, -25) })
    val start = selected?.takeIf { it.apiValue() <= max.apiValue() } ?: fallback
    val dialog = DatePickerDialog(localized, { _, year, month, day ->
        val chosen = BirthDate(year, month, day)
        if (chosen.apiValue() <= max.apiValue()) onSelected(chosen.apiValue())
    }, start.year, start.month, start.day)
    dialog.datePicker.maxDate = max.localCalendar().timeInMillis
    dialog.setTitle(title)
    dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
    dialog.show()
    return dialog
}
