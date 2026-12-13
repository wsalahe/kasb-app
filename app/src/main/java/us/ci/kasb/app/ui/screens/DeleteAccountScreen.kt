package us.ci.kasb.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import android.content.Intent
import android.net.Uri
import us.ci.kasb.app.data.DeleteAccountResult
import us.ci.kasb.app.ui.*

internal fun deleteAccountLabel(arabic: Boolean) = if (arabic) "حذف حسابك" else "Delete your account"

private fun disclosures(arabic: Boolean) = if (arabic) listOf(
    "ده بيحذف حسابك على كسب. بياناتك، وجلسات الدخول على الموقع والتطبيق، ورقم موبايلك، وصورتك، وبيانات الدفع بتتشال، وأي شريك يحاول يضيف نقاط للحساب ده بعد كده بيترفض.",
    "اللي بنحتفظ بيه وليه: مبالغ الفلوس اللي اتحركت بالفعل، لأن عمليات الدفع لازم تتطابق؛ وبصمة مشفّرة لرقم موبايلك، عشان نفس الرقم ميتستخدمش في فتح حساب جديد للتلاعب؛ وسجل أمني لعملية الحذف نفسها.",
    "النسخ الاحتياطية بتتحفظ لمدة أقصاها 30 يوم، يعني ممكن بيانات محذوفة تفضل جوه نسخة احتياطية للمدة دي قبل ما تتمسح. الحذف مش قابل للرجوع: مفيش طريقة نرجّع الحساب بعد كده.",
    "لو عندك طلب سحب مستني المراجعة، الحساب ميتحذفش دلوقتي. بيتدفع أو بيترفض الأول، وبعدها تقدر تحذف. إحنا مش بنلغي فلوس كسبتها من غير ما نقولك.",
) else listOf(
    "This deletes your Kasb account. Your profile, your sign-in sessions on the web and in the app, your phone number, your photo and your payout details are removed, and any partner that tries to credit a completion to this account afterwards is refused.",
    "What we keep, and why: the amounts of money that already moved, because payouts have to reconcile; a scrambled hash of your phone number, so the same number cannot be used to farm a new account; and security records of the deletion itself.",
    "Backups are kept for up to 30 days, so a deleted record can still exist inside a backup for that long before it ages out. Deletion is not reversible: there is no way to restore the account afterwards.",
    "If you have a withdrawal waiting to be reviewed, the account cannot be deleted yet. It is paid or rejected first, and then you can delete. We do not silently cancel money you have earned.",
)

@Composable
internal fun DeleteAccountScreen(
    arabic: Boolean,
    // False for an account created with Google: there is no password to confirm, so the password
    // step is not shown at all and the deletion happens on the site's own page.
    hasPassword: Boolean,
    onKeep: () -> Unit,
    onDelete: suspend (String) -> DeleteAccountResult,
    // Only tests pass this: it keeps the browser out of the instrumentation run, where a real
    // ACTION_VIEW would take the app off screen and the capture would be of another app.
    onOpenPage: ((String) -> Unit)? = null,
) {
    var reauthenticate by remember { mutableStateOf(false) }
    var confirmed by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<DeleteAccountResult?>(null) }
    val scope = rememberCoroutineScope()
    val s = LocalStr.current
    val context = LocalContext.current
    val openPage: (String) -> Unit = onOpenPage ?: { url ->
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: Exception) {
            // No browser: nothing here pretends the account was deleted.
        }
    }
    // The address comes from the server's own answer, never from a constant here.
    LaunchedEffect(result) {
        val r = result
        if (r is DeleteAccountResult.NoPassword && r.deleteUrl.isNotBlank()) openPage(r.deleteUrl)
    }
    val keep = if (arabic) "سيب حسابي" else "Keep my account"
    BackHandler { if (!busy) onKeep() }
    KasbScaffold(title = deleteAccountLabel(arabic), onBack = if (busy) null else onKeep) {
        Spacer(Modifier.height(10.dp))
        when (val response = result) {
            is DeleteAccountResult.Pending -> {
                val explanation = if (arabic) "طلب السحب مستني المراجعة. لازم يتدفع أو يترفض الأول، وبعدها تقدر تحذف حسابك."
                    else response.message.ifBlank { "You have a withdrawal waiting to be reviewed. It will be paid or rejected first, then the account can be deleted." }
                ErrorNote(explanation)
                Spacer(Modifier.height(8.dp))
                Text((if (arabic) "المبلغ المعلّق: " else "Pending amount: ") + money(response.cents), color = Kasb.Text)
            }
            is DeleteAccountResult.NoPassword -> {
                ErrorNote(
                    if (arabic) "الحساب ده اتعمل بحساب جوجل، فمفيش كلمة سر. الحذف بيتم من صفحة الحذف، وهي بتبعتلك لينك صالح ساعة."
                    else "This account was made with Google, so it has no password. The delete page handles it and emails a link that lasts an hour.",
                )
                if (response.deleteUrl.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        if (arabic) "افتح صفحة الحذف" else "Open the delete page",
                        { openPage(response.deleteUrl) },
                        enabled = !busy,
                    )
                }
            }
            is DeleteAccountResult.Failed -> ErrorNote(when (response.reason) {
                "credentials_invalid" -> if (arabic) "كلمة السر غلط." else "Incorrect password."
                "password_required" -> if (arabic) "اكتب كلمة السر." else "Enter your password."
                else -> s.errorFor(response.reason)
            })
            else -> Unit
        }
        Spacer(Modifier.height(8.dp))
        if (result !is DeleteAccountResult.Pending) {
            if (reauthenticate) {
                Text(if (arabic) "بنطلبها تاني لأن حذف الحساب مينفعش يحصل من جلسة حد تاني وصلها."
                    else "We ask again because deleting an account should not be possible from a session someone else got hold of.",
                    style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
                Spacer(Modifier.height(12.dp))
                KasbField(if (arabic) "كلمة السر" else "Your password", password,
                    { password = it }, password = true, enabled = !busy)
                Spacer(Modifier.height(12.dp))
                PrimaryButton(if (arabic) "احذف حسابي" else "Delete my account", {
                    if (busy) return@PrimaryButton
                    busy = true
                    val provided = password
                    password = ""
                    result = null
                    scope.launch { result = onDelete(provided); busy = false }
                }, enabled = password.isNotEmpty() && confirmed, busy = busy)
            } else {
                Panel {
                    disclosures(arabic).forEach {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
                        Spacer(Modifier.height(12.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().toggleable(value = confirmed, role = Role.Checkbox,
                    onValueChange = { confirmed = it }).padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(confirmed, onCheckedChange = null)
                    Text(if (arabic) "فاهم إن ده مش قابل للرجوع." else "I understand this cannot be undone.", color = Kasb.Text)
                }
                if (hasPassword) {
                    PrimaryButton(if (arabic) "كمّل بكلمة السر" else "Continue to password", { reauthenticate = true }, enabled = confirmed)
                } else {
                    PrimaryButton(
                        if (arabic) "احذف حسابي" else "Delete my account",
                        {
                            if (busy) return@PrimaryButton
                            busy = true
                            result = null
                            scope.launch { result = onDelete(""); busy = false }
                        },
                        enabled = confirmed,
                        busy = busy,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GhostButton(keep, onKeep, enabled = !busy)
    }
}
