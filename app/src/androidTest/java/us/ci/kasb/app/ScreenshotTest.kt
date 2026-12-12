package us.ci.kasb.app

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import us.ci.kasb.app.data.DeleteAccountResult
import us.ci.kasb.app.ui.screens.DeleteAccountScreen
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.espresso.Espresso.pressBackUnconditionally
import us.ci.kasb.app.data.AppVersionDto
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import android.widget.DatePicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbTheme
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.StrAr
import us.ci.kasb.app.ui.Lang
import us.ci.kasb.app.ui.StrEn
import us.ci.kasb.app.ui.screens.ArticleScreen
import us.ci.kasb.app.ui.screens.DashboardScreen
import us.ci.kasb.app.ui.screens.FaqScreen
import us.ci.kasb.app.ui.screens.ForgotScreen
import us.ci.kasb.app.ui.screens.LearnScreen
import us.ci.kasb.app.ui.screens.LegalScreen
import us.ci.kasb.app.ui.screens.LedgerScreen
import us.ci.kasb.app.ui.screens.LoginScreen
import us.ci.kasb.app.ui.screens.OnboardingScreen
import us.ci.kasb.app.ui.screens.OffersScreen
import us.ci.kasb.app.ui.screens.ProfileScreen
import us.ci.kasb.app.ui.screens.ReferralScreen
import us.ci.kasb.app.ui.screens.SettingsScreen
import us.ci.kasb.app.ui.screens.SignupScreen
import us.ci.kasb.app.ui.screens.SplashScreen
import us.ci.kasb.app.ui.screens.VerifyScreen
import us.ci.kasb.app.ui.screens.WithdrawScreen
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class ScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    private fun vm(): AppViewModel =
        AppViewModel(InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application)

    private fun capture(name: String) {
        rule.waitForIdle()
        Thread.sleep(350)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap: Bitmap = instrumentation.uiAutomation.takeScreenshot()
        val context = instrumentation.targetContext
        // Public Pictures/Kasb first: the test run uninstalls the app afterwards, so a pull from the
        // app sandbox after that is impossible. Falls back to app storage on older devices.
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Kasb")
            }
            val uri = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                return
            }
        }
        val dir = File(context.filesDir, "screenshots")
        dir.mkdirs()
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun render(arabic: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(
                LocalStr provides if (arabic) StrAr else StrEn,
                LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                KasbTheme(arabic = arabic) { content() }
            }
        }
    }

    @Test
    fun splash() {
        render { SplashScreen() }
        capture("01_splash")
    }

    @Test
    fun onboarding() {
        val model = vm()
        render { OnboardingScreen(model) }
        capture("02_onboarding")
    }

    @Test
    fun login() {
        val model = vm()
        render { LoginScreen(model) }
        capture("03_login")
    }

    @Test
    fun signup() {
        val model = vm()
        render { SignupScreen(model) }
        capture("04_signup")
    }

    @Test
    fun verify() {
        val model = vm()
        render { VerifyScreen(model, "waleed@example.com") }
        capture("05_verify")
    }

    @Test
    fun dashboard() {
        val model = vm()
        model.applyPreviewState()
        render { DashboardScreen(model) }
        capture("06_dashboard")
    }

    @Test
    fun offers() {
        val model = vm()
        model.applyPreviewState()
        render { OffersScreen(model) }
        capture("07_offers")
    }

    @Test
    fun withdraw() {
        val model = vm()
        model.applyPreviewState()
        render { WithdrawScreen(model) }
        capture("08_withdraw")
    }

    @Test
    fun referral() {
        val model = vm()
        model.applyPreviewState()
        render { ReferralScreen(model) }
        capture("09_referral")
    }

    @Test
    fun profile() {
        val model = vm()
        model.applyPreviewState()
        render { ProfileScreen(model) }
        capture("10_profile")
    }

    @Test
    fun settings() {
        val model = vm()
        model.applyPreviewState()
        render { SettingsScreen(model) }
        capture("11_settings")
    }

    @Test
    fun ledger() {
        val model = vm()
        model.applyPreviewState()
        render { LedgerScreen(model) }
        capture("12_ledger")
    }

    @Test
    fun dashboardArabic() {
        val model = vm()
        model.applyPreviewState()
        render(arabic = true) { DashboardScreen(model) }
        capture("13_dashboard_ar")
    }

    @Test
    fun signupArabic() {
        val model = vm()
        render(arabic = true) { SignupScreen(model) }
        capture("14_signup_ar")
    }

    @Test
    fun learn() {
        val model = vm()
        model.chooseLang(Lang.EN)
        model.applyPreviewState()
        render { LearnScreen(model) }
        capture("15_learn")
    }

    @Test
    fun article() {
        val model = vm()
        model.chooseLang(Lang.EN)
        model.applyPreviewState()
        render { ArticleScreen(model, "how-points-work") }
        capture("16_article")
    }

    @Test
    fun faq() {
        val model = vm()
        model.chooseLang(Lang.EN)
        model.applyPreviewState()
        render { FaqScreen(model) }
        capture("17_faq")
    }

    @Test
    fun terms() {
        val model = vm()
        model.chooseLang(Lang.EN)
        model.applyPreviewState()
        render { LegalScreen(model, "terms") }
        capture("18_terms")
    }

    @Test
    fun articleArabic() {
        val model = vm()
        model.applyPreviewState()
        model.chooseLang(Lang.AR)
        render(arabic = true) { ArticleScreen(model, "how-points-work") }
        capture("19_article_ar")
    }
    @Test
    fun privacyArabic() {
        val model = vm()
        model.chooseLang(Lang.AR)
        render(arabic = true) { LegalScreen(model, "privacy") }
        capture("20_privacy_ar")
    }
    @Test
    fun forgot() {
        val model = vm()
        model.chooseLang(Lang.EN)
        render { ForgotScreen(model) }
        capture("21_forgot")
    }
    @Test
    fun forgotArabic() {
        val model = vm()
        model.chooseLang(Lang.AR)
        render(arabic = true) { ForgotScreen(model) }
        capture("22_forgot_ar")
    }
    @Test
    fun signupDatePickerRestoresSelection() {
        val model = vm()
        model.chooseLang(Lang.EN)
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            CompositionLocalProvider(LocalStr provides StrEn, LocalLayoutDirection provides LayoutDirection.Ltr) {
                KasbTheme(arabic = false) { SignupScreen(model) }
            }
        }
        rule.onNodeWithText("Choose date of birth").performClick()
        onView(isAssignableFrom(DatePicker::class.java)).check { view, exception ->
            if (exception != null) throw exception
            val picker = view as DatePicker
            val todayUtc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            assertEquals(todayUtc.get(java.util.Calendar.YEAR) - 25, picker.year)
            val maximum = java.util.Calendar.getInstance().apply { timeInMillis = picker.maxDate }
            todayUtc.add(java.util.Calendar.YEAR, -18)
            assertEquals(todayUtc.get(java.util.Calendar.YEAR), maximum.get(java.util.Calendar.YEAR))
            assertEquals(todayUtc.get(java.util.Calendar.MONTH), maximum.get(java.util.Calendar.MONTH))
            assertEquals(todayUtc.get(java.util.Calendar.DAY_OF_MONTH), maximum.get(java.util.Calendar.DAY_OF_MONTH))
            assertTrue(picker.isShown)
            picker.updateDate(2000, 1, 29)
        }
        capture("23_signup_date_picker")
        onView(withId(android.R.id.button1)).perform(click())
        rule.onNodeWithText("Date of birth: 29 Feb 2000").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("Date of birth: 29 Feb 2000").assertIsDisplayed()
        rule.onNodeWithText("Date of birth: 29 Feb 2000").performClick()
        onView(isAssignableFrom(DatePicker::class.java)).check { view, exception ->
            if (exception != null) throw exception
            val picker = view as DatePicker
            assertEquals(2000, picker.year)
            assertEquals(1, picker.month)
            assertEquals(29, picker.dayOfMonth)
        }
        onView(withId(android.R.id.button2)).perform(click())
    }
    @Test
    fun raisedMinimumBlocksAppAndBack() {
        val installed = BuildConfig.VERSION_CODE
        val required = checkNotNull(UpdatePolicy.validate(AppVersionDto("1.3.0", 10300, 10300, UpdatePolicy.APK_URL, 12000000)))
        assertEquals(installed, UpdatePolicy.versionCode(BuildConfig.VERSION_NAME))
        assertEquals(UpdateGate.Ready, UpdatePolicy.decide(installed, required.copy(minVersionCode = 0), 0, 0))
        val blocked = UpdatePolicy.decide(installed, required, 0, 0)
        assertTrue(blocked is UpdateGate.Required)
        assertEquals(blocked, UpdatePolicy.decide(installed, required, Long.MAX_VALUE, Long.MAX_VALUE))
        assertEquals(UpdateGate.Ready, UpdatePolicy.decide(required.versionCode, required, 0, 0))
        assertEquals(UpdateGate.Unavailable, UpdatePolicy.decide(required.versionCode, required, 901_000, 901_000))
        assertEquals(UpdateGate.Unavailable, UpdatePolicy.decide(installed, null, 0, 0))
        render {
            AppVersionGate(blocked, onRetry = { error("Required update cannot be skipped") }) {
                androidx.compose.material3.Text("Underlying account screen")
            }
        }
        rule.onNodeWithText("Underlying account screen").assertDoesNotExist()
        rule.onNodeWithText("Update required").assertIsDisplayed()
        pressBackUnconditionally()
        rule.onNodeWithText("Update required").assertIsDisplayed()
        rule.onNodeWithText("Underlying account screen").assertDoesNotExist()
        capture("24_required_update")
    }
    @Test
    fun deleteAccountDisclosures() {
        render { DeleteAccountScreen(false, {}, { error("No request on disclosure screen") }) }
        rule.onNodeWithText("Delete your account").assertIsDisplayed()
        capture("27_delete_account_disclosure")
    }

    @Test
    fun deleteAccountPasswordAndRefusal() {
        val pending = androidx.compose.runtime.mutableStateOf(false)
        render {
            DeleteAccountScreen(false, {}, {
                if (pending.value) DeleteAccountResult.Pending(1500, 1, "You have a withdrawal waiting to be reviewed. It will be paid or rejected first, then the account can be deleted.")
                else DeleteAccountResult.Failed("credentials_invalid")
            })
        }
        rule.onNodeWithText("I understand this cannot be undone.").performScrollTo().performClick()
        rule.onNodeWithText("Continue to password").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performTextInput("synthetic-test-password")
        rule.onNodeWithText("Delete my account").performClick()
        rule.onNodeWithText("Incorrect password.").assertIsDisplayed()
        capture("28_delete_wrong_password")
        rule.runOnIdle { pending.value = true }
        rule.onNode(hasSetTextAction()).performTextInput("synthetic-test-password")
        rule.onNodeWithText("Delete my account").performClick()
        rule.onNodeWithText("Pending amount: $15.00").assertIsDisplayed()
        rule.onNodeWithText("Delete my account").assertDoesNotExist()
        capture("29_delete_pending_withdrawal")
    }
}
