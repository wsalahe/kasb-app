package us.ci.kasb.app

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import us.ci.kasb.app.data.LedgerEntry
import us.ci.kasb.app.data.Prefs
import us.ci.kasb.app.ui.screens.ReconnectScreen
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
    fun offlineColdStartKeepsSessionAndShowsReadOnlySnapshot() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        val prefs = Prefs(app)
        val token = "fictional-instrumentation-token-not-a-credential"
        try {
            prefs.token = token
            prefs.cacheSnapshot(640, listOf(LedgerEntry(1, "offer_credit", 640, 6400, "discard this", 1797085000)))
            val snapshot = prefs.readSnapshot()
            assertNotNull(snapshot)
            assertEquals("", snapshot!!.entries.single().note)
            val model = AppViewModel(app, "https://offline-kasb-test.invalid")
            model.chooseLang(Lang.EN)
            render {
                androidx.compose.runtime.LaunchedEffect(Unit) { model.start() }
                if (model.screen == Screen.Reconnect) ReconnectScreen(model)
            }
            rule.waitUntil(35_000) { model.screen == Screen.Reconnect }
            rule.onNodeWithText("Saved balance and activity").assertIsDisplayed()
            rule.onNodeWithText("Last updated:", substring = true).assertIsDisplayed()
            assertEquals(token, prefs.token)
            capture("23_offline_snapshot")
            prefs.token = "different-fictional-instrumentation-token"
            assertNull(prefs.readSnapshot())
        } finally {
            prefs.token = null
        }
        assertNull(prefs.readSnapshot())
    }
}
