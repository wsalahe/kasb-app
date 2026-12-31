package us.ci.kasb.app

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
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
import kotlinx.serialization.json.Json
import us.ci.kasb.app.data.NetworkDto
import us.ci.kasb.app.ui.screens.deviceName
import us.ci.kasb.app.ui.screens.difficultyLabel
import us.ci.kasb.app.ui.screens.feePercentText
import us.ci.kasb.app.ui.screens.heldText
import us.ci.kasb.app.ui.screens.localBoard
import us.ci.kasb.app.ui.screens.minimumLine
import us.ci.kasb.app.ui.screens.validDeck
import us.ci.kasb.app.ui.screens.GameScreen
import us.ci.kasb.app.ui.screens.GamePreview
import us.ci.kasb.app.ui.screens.offerName
import us.ci.kasb.app.ui.screens.pointsValue
import us.ci.kasb.app.ui.screens.ratingText
import us.ci.kasb.app.ui.screens.sortLabel
import us.ci.kasb.app.ui.screens.surveyName
import us.ci.kasb.app.ui.screens.SurveysScreen
import us.ci.kasb.app.ui.screens.kindLabel
import us.ci.kasb.app.data.Api
import us.ci.kasb.app.ui.screens.withdrawUnlocked
import org.junit.Assert.assertFalse
import us.ci.kasb.app.ui.screens.detailsErrorText
import us.ci.kasb.app.data.ConfigResponse
import us.ci.kasb.app.data.Prefs
import us.ci.kasb.app.ui.screens.SurveyWallScreen
import us.ci.kasb.app.data.AppSurveysWall
import us.ci.kasb.app.data.RemoteConfig
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import android.widget.DatePicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import us.ci.kasb.app.ui.AppUserAgent
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbTheme
import us.ci.kasb.app.ui.LocalArabic
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.StrAr
import us.ci.kasb.app.ui.Lang
import us.ci.kasb.app.ui.StrEn
import us.ci.kasb.app.ui.screens.DashboardScreen
import us.ci.kasb.app.ui.screens.ForgotScreen
import us.ci.kasb.app.ui.screens.LedgerScreen
import us.ci.kasb.app.ui.screens.LoginScreen
import us.ci.kasb.app.ui.screens.OnboardingScreen
import us.ci.kasb.app.ui.screens.OffersScreen
import us.ci.kasb.app.ui.screens.PartnersScreen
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

    // The screens take their language from the model, the way MainActivity hands it down, so each
    // capture pins it here instead of inheriting whatever an earlier test left in the preferences.
    // Without this an English capture could draw an Arabic row title or button because a previous
    // test switched the app to Arabic.
    private fun vm(arabic: Boolean = false): AppViewModel {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        us.ci.kasb.app.data.Prefs(context).lang = if (arabic) "ar" else "en"
        return AppViewModel(context)
    }

    // A live WebView keeps the test framework busy for as long as it is loading, so a capture of
    // one has to skip the idle wait and take the frame after a fixed pause instead.
    private fun capture(name: String, wait: Boolean = true, pauseMs: Long = 350) {
        if (wait) rule.waitForIdle()
        Thread.sleep(pauseMs)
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
                LocalArabic provides arabic,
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
        render { VerifyScreen(model, "you@example.com") }
        capture("05_verify")
    }

    // The game board, with the site's limits and award on it.
    @Test
    fun gameBoard() {
        val model = vm()
        model.previewGame()
        render { GameScreen(model) }
        capture("68_game_board")
    }

    // A cleared board: every pair matched, inside both limits, with the credit the server returned.
    @Test
    fun gameWon() {
        val model = vm()
        model.previewGame()
        render { GameScreen(model, GamePreview(outcome = "won", moves = 9, secondsLeft = 41, credit = 10L)) }
        capture("69_game_won")
    }

    // A board that ran out of moves: it does not count, and the screen says so.
    @Test
    fun gameLost() {
        val model = vm()
        model.previewGame()
        render { GameScreen(model, GamePreview(outcome = "lost_moves", moves = 10, secondsLeft = 22, matchedPairs = 3, credit = null)) }
        capture("70_game_lost")
    }

    // The dashboard with a notice the site sent: the credit that landed, as the site words it.
    @Test
    fun dashboardNotice() {
        val model = vm()
        model.previewNotices(NOTICES_CREDIT)
        render { DashboardScreen(model) }
        capture("67_dashboard_notice")
    }

    // The balance with a credit the site is holding: the line under it says what is held and when
    // it clears, and the balance itself does not count it.
    @Test
    fun dashboardHeldCredit() {
        val model = vm()
        val now = System.currentTimeMillis() / 1000L
        model.applyPreviewState(sampleHeldPoints = 1_200, sampleHeldUntil = now + 6 * 3600)
        render { DashboardScreen(model) }
        capture("66_dashboard_held")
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
    fun marketingDashboard() {
        val model = vm()
        model.previewMarketing()
        render { DashboardScreen(model) }
        capture("51_dashboard")
    }

    @Test
    fun marketingDashboardArabic() {
        val model = vm()
        model.previewMarketing()
        model.chooseLang(Lang.AR)
        render(arabic = true) { DashboardScreen(model) }
        capture("52_dashboard_ar")
    }

    @Test
    fun marketingGames() {
        val model = vm()
        model.previewMarketing()
        render { OffersScreen(model) }
        capture("53_games")
    }

    @Test
    fun marketingSurveys() {
        val model = vm()
        model.previewMarketing()
        render { SurveysScreen(model) }
        capture("54_surveys")
    }

    @Test
    fun marketingWithdraw() {
        val model = vm()
        model.previewMarketing(withdrawForm = true)
        render { WithdrawScreen(model) }
        capture("55_withdraw")
    }

    @Test
    fun withdrawFee() {
        val model = vm()
        model.previewWithdrawOpen()
        render { WithdrawScreen(model) }
        capture("43_withdraw_fee")
    }

    @Test
    fun withdrawFeeArabic() {
        val model = vm()
        model.previewWithdrawOpen()
        model.chooseLang(Lang.AR)
        render(arabic = true) { WithdrawScreen(model) }
        capture("44_withdraw_fee_ar")
    }

    @Test
    fun partners() {
        val model = vm()
        model.previewPartners()
        render { PartnersScreen(model) }
        capture("41_partners")
    }

    @Test
    fun partnersArabic() {
        val model = vm()
        model.previewPartners()
        // The screen reads its language from the model, the way MainActivity hands it down; the
        // render flag alone only moves the layout direction.
        model.chooseLang(Lang.AR)
        render(arabic = true) { PartnersScreen(model) }
        capture("42_partners_ar")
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
        // Scrolled to the explanation lines so the joined and qualified counters, which are sample
        // numbers in a preview, are not in the picture at all.
        rule.onNodeWithText("Once one of them finishes an offer or a survey and the network confirms it, the points land in your balance.")
            .performScrollTo()
        capture("09_referral")
    }

    @Test
    fun profile() {
        val model = vm()
        model.applyPreviewState()
        render { ProfileScreen(model) }
        capture("10_profile")
    }

    private fun fixtureSlot(url: String) = us.ci.kasb.app.data.BannerSlot(
        url = url,
        host = "kasb.us.ci",
        path = "/ad-slot",
        widthDp = 300,
        heightDp = 250,
        reserveDp = 270,
    )

    // Fixture creative: a local image, not a real ad. It exists so the filled layout can be seen
    // without depending on what the network serves during a test run.
    private fun filledFixture(): String =
        "data:text/html,<html><body style='margin:0'>" +
            "<img src=\"data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' width='300' height='250'>" +
            "<rect width='300' height='250' fill='black'/>" +
            "<text x='150' y='130' fill='white' font-family='sans-serif' font-size='16' text-anchor='middle'>Test creative</text>" +
            "</svg>\" width='300' height='250'></body></html>"

    @Test
    fun dashboardBannerFilled() {
        val model = vm()
        model.applyPreviewState()
        model.bannerSlotOverride = fixtureSlot(filledFixture())
        render { DashboardScreen(model) }
        Thread.sleep(5000)
        // The banner fills its slot and there is no link under it: the ads page is gone.
        rule.onNodeWithText("All ads").assertDoesNotExist()
        capture("34_dashboard_banner_filled")
    }

    @Test
    fun dashboardBannerFallsBackWhenTheSlotStaysEmpty() {
        val model = vm()
        model.applyPreviewState()
        model.bannerSlotOverride = fixtureSlot("data:text/html,<html><body></body></html>")
        render { DashboardScreen(model) }
        Thread.sleep(6000)
        // With the ads page gone there is no fallback row and no link either: an empty slot draws
        // nothing at all rather than an empty box.
        rule.onNodeWithText("Ads").assertDoesNotExist()
        rule.onNodeWithText("All ads").assertDoesNotExist()
        capture("35_dashboard_banner_fallback")
    }

    @Test
    fun settingsArabicWithoutRateRow() {
        val model = vm()
        model.chooseLang(Lang.AR)
        model.applyPreviewState()
        render(arabic = true) { SettingsScreen(model) }
        capture("31_settings_ar")
    }

    @Test
    fun settings() {
        val model = vm()
        model.applyPreviewState()
        render { SettingsScreen(model) }
        capture("11_settings")
    }

    // The site added a second spelling of every game field (snake_case and camelCase) because it could
    // not tell which one the app reads. This feeds the app's own decoder the payload the site actually
    // served at 21:58 on 21 Dec, so an extra key that broke parsing would fail here and not on a phone.
    @Test
    fun liveConfigDecodes() {
        val body = InstrumentationRegistry.getInstrumentation().context.assets
            .open("config-2026-12-21T2158.json").bufferedReader().use { it.readText() }
        val config = us.ci.kasb.app.data.Api.decodeConfig(body)
        val game = config.app?.game
        assertNotNull("the live config carries no game object", game)
        assertEquals(true, game?.enabled)
        assertEquals(10L, game?.pointsPerBoard)
        assertEquals(3, game?.dailyCap)
        assertEquals(10, game?.moveLimit)
        assertEquals(75, game?.secondsLimit)
    }

    // The claim the site actually answered at 23:00 on 21 Dec: 10 credited, and reason, message and
    // message_ar all null. A null in a field that is a plain String with a default used to fail the
    // whole decode, which turned a credited board into nothing on screen. This is the regression test.
    @Test
    fun liveClaimDecodes() {
        val body = InstrumentationRegistry.getInstrumentation().context.assets
            .open("claim-2026-12-21T2300.json").bufferedReader().use { it.readText() }
        val claim = us.ci.kasb.app.data.Api.decodeClaim(body)
        assertEquals(10L, claim.credited)
        assertEquals(1, claim.playedToday)
        assertEquals(3, claim.cap)
        assertEquals(10L, claim.pointsToday)
        assertEquals("", claim.reason)
        assertEquals("", claim.message)
        assertEquals("", claim.messageAr)
    }

    @Test
    fun ledger() {
        val model = vm()
        model.applyPreviewState()
        render { LedgerScreen(model) }
        capture("12_ledger")
    }

    @Test
    fun ledgerArabic() {
        val model = vm()
        model.applyPreviewState()
        render(arabic = true) { LedgerScreen(model) }
        capture("12b_ledger_ar")
    }

    @Test
    fun giftPointsNeverUnlockAWithdrawal() {
        // Twenty dollars of earnings opens the form; a total that only reaches twenty because of
        // gift points does not.
        assertTrue(withdrawUnlocked(earnedCents = 2000, minCents = 2000))
        assertFalse(withdrawUnlocked(earnedCents = 1900, minCents = 2000))
        assertFalse(withdrawUnlocked(earnedCents = 0, minCents = 2000))
    }

    @Test
    fun withdrawArabic() {
        val model = vm()
        model.previewWithdrawOpen()
        render(arabic = true) { WithdrawScreen(model) }
        capture("46_withdraw_ar")
    }

    @Test
    fun referralArabic() {
        val model = vm()
        model.applyPreviewState()
        render(arabic = true) { ReferralScreen(model) }
        capture("47_referral_ar")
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

    // The consent line sits under the create-account button, below the fold of the two signup
    // captures above, so it gets its own look in both languages.
    // There is no capture of the live survey wall here on purpose. A WebView that is loading the
    // network's page never lets the test framework settle, and this harness kills the whole suite
    // when one test does not finish (twice, at 49 of 58 tests). The wall itself is judged on a
    // phone; what the harness can check without a network page is the address it builds, below.

    // The address is built from the site's key, our account's id and a fresh transaction id on every
    // open, and leaving the wall goes back to the dashboard where the balance is read again.
    @Test
    fun surveyWallLinkIsSigned() {
        val wall = AppSurveysWall(enabled = true, apiKey = "k-123", mode = "webview")
        val cfg = RemoteConfig(surveysWall = wall)
        val first = checkNotNull(cfg.surveyWall(42L, "sample", "tx-1"))
        val second = checkNotNull(cfg.surveyWall(42L, "sample", "tx-2"))
        assertEquals("webview", first.mode)
        assertTrue(first.url.startsWith("https://theoremreach.com/respondent_entry/direct?api_key=k-123"))
        assertTrue(first.url.contains("user_id=42"))
        assertTrue(first.url.contains("transaction_id=tx-1"))
        assertTrue(second.url.contains("transaction_id=tx-2"))
        // The address the site actually publishes carries both placeholders; neither may survive
        // into the request as literal braces.
        val live = AppSurveysWall(
            enabled = true,
            apiKey = "k-123",
            mode = "framed",
            url = "https://theoremreach.com/respondent_entry/direct?api_key=k-123&user_id={user_id}" +
                "&external_id={user_id}&transaction_id={transaction_id}&exchange_rate=399",
        )
        val framed = checkNotNull(RemoteConfig(surveysWall = live).surveyWall(42L, "sample", "tx-9"))
        assertEquals("webview", framed.mode)
        assertTrue(framed.url.contains("user_id=42&external_id=42"))
        assertTrue(framed.url.contains("transaction_id=tx-9"))
        // The rate parameter is the site's to set and the network reads it from its own panel, so the
        // test only checks that whatever the config carries is passed through untouched.
        assertTrue(framed.url.contains("exchange_rate="))
        assertTrue(!framed.url.contains("{"))
        assertTrue(first.url != second.url)
        // No key, no wall: the app never invents one.
        assertNull(RemoteConfig(surveysWall = wall.copy(apiKey = "")).surveyWall(42L, "sample", "tx-1"))
        assertNull(RemoteConfig(surveysWall = wall.copy(enabled = false)).surveyWall(42L, "sample", "tx-1"))
        val browser = checkNotNull(RemoteConfig(surveysWall = wall.copy(mode = "browser")).surveyWall(42L, "sample", "tx-1"))
        assertEquals("browser", browser.mode)
        val model = vm()
        model.applyPreviewState(Screen.SurveyWall)
        model.closeSurveyWall()
        assertEquals(Screen.Dashboard, model.screen)
    }

    // The lock note, drawn from a payload carrying one: the site's own sentence replaces the rows.
    @Test
    fun surveysLockedNote() {
        val model = vm()
        model.previewSurveys(SURVEYS_LOCKED)
        render { SurveysScreen(model) }
        capture("62_surveys_locked")
    }

    // The surveys screen drawn from payloads the site actually returns, with the ids and the bearer
    // stripped before they reach this file. Three shapes: the one wall row Egypt gets today, two
    // rows, and the empty list.
    @Test
    fun surveysOneWallRow() {
        val model = vm()
        model.previewSurveys(SURVEYS_ONE_ITEM)
        render { SurveysScreen(model) }
        capture("59_surveys_one_wall")
    }

    @Test
    fun surveysTwoItems() {
        val model = vm()
        model.previewSurveys(SURVEYS_TWO_ITEMS)
        render { SurveysScreen(model) }
        capture("60_surveys_two")
    }

    // The payload the site serves today, list row plus network entry: the card is the network's
    // name with the site's description under it.
    @Test
    fun surveysLive() {
        val model = vm()
        model.previewSurveys(SURVEYS_LIVE_122)
        render { SurveysScreen(model) }
        capture("64_surveys_live")
    }

    // A logo that answers 404: the card keeps its name and leaves nothing where the image was.
    @Test
    fun surveysLogoFails() {
        val model = vm()
        model.previewSurveys(SURVEYS_LOGO_404)
        render { SurveysScreen(model) }
        capture("65_surveys_logo_404", wait = true, pauseMs = 1200)
    }

    // The network array on its own: the tab has to draw the row from `networks` and not fall
    // through to the empty sentence.
    @Test
    fun surveysNetworksOnly() {
        val model = vm()
        model.previewSurveys(SURVEYS_NETWORKS_ONLY)
        render { SurveysScreen(model) }
        capture("63_surveys_networks_only")
    }

    @Test
    fun surveysEmpty() {
        val model = vm()
        model.previewSurveys(SURVEYS_EMPTY)
        render { SurveysScreen(model) }
        capture("61_surveys_empty")
    }

    @Test
    fun signupConsentEnglish() {
        val model = vm()
        render { SignupScreen(model) }
        rule.onNodeWithTag("signup_signin").performScrollTo()
        capture("56_signup_legal")
    }

    @Test
    fun signupConsentArabic() {
        val model = vm()
        render(arabic = true) { SignupScreen(model) }
        rule.onNodeWithTag("signup_signin").performScrollTo()
        capture("57_signup_legal_ar")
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
    fun serverConfigDrivesTabsNoticesAndPayoutOrder() {
        val payload = """
            {
              "base_url": "https://kasb.us.ci",
              "points_per_dollar": 1000,
              "min_withdraw_cents": 2000,
              "payout_methods": ["vodafone_cash", "paypal", "bank_transfer"],
              "app": {
                "config_version": 3,
                "tabs": [
                  {"key": "offers", "type": "networks", "filter": {"exclude_kinds": ["surveys"]},
                   "label": {"en": "Deals", "ar": "عروض"}, "title": {"en": "Deals", "ar": "عروض"},
                   "subtitle": {"en": "Server subtitle", "ar": "وصف من السيرفر"},
                   "empty": {"en": "Nothing yet", "ar": "مفيش حاجة"}},
                  {"key": "surveys", "type": "networks", "filter": {"include_kinds": ["surveys"]},
                   "label": {"en": "Surveys", "ar": "استبيانات"}, "title": {"en": "Surveys", "ar": "استبيانات"},
                   "subtitle": {"en": "s", "ar": "س"}, "empty": {"en": "e", "ar": "ي"}}
                ],
                "payout_methods": [
                  {"key": "paypal", "label": {"en": "PayPal fast", "ar": "باي بال"}},
                  {"key": "vodafone_cash", "label": {"en": "Vodafone Cash", "ar": "فودافون كاش"}},
                  {"key": "usdt_wallet", "label": {"en": "USDT", "ar": "يو اس دي تي"}}
                ],
                "notices": [
                  {"id": "n1", "level": "warn", "placement": "home", "text": {"en": "Payouts move on Sunday", "ar": "التحويلات يوم الحد"}, "ends_at": 0}
                ],
                "labels": {"open": {"en": "Start", "ar": "ابدأ"}, "unavailable": {"en": "Soon", "ar": "قريب"}}
              }
            }
        """.trimIndent()
        val parsed = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString(us.ci.kasb.app.data.ConfigResponse.serializer(), payload)
        val config = us.ci.kasb.app.data.RemoteConfig.from(parsed)
        assertEquals(3, config.configVersion)
        assertEquals(listOf("offers", "surveys"), config.tabs.map { it.key })
        assertEquals("Deals", config.tabTitle(config.tabs[0], false, "Offers"))
        assertEquals("عروض", config.tabTitle(config.tabs[0], true, "Offers"))
        assertEquals("Server subtitle", config.tabSubtitle(config.tabs[0], false, "compiled"))
        assertEquals("Start", config.label("open", false, "Open"))
        assertEquals("قريب", config.label("unavailable", true, "مش متاح دلوقتي"))
        assertEquals("Soon", config.label("unavailable", false, "Not available"))
        // Server order is kept for methods this build can collect details for, and a method it
        // cannot collect for is not offered.
        // The methods now arrive with their own minimum and fee, so the site's order is kept in full
        // and the labels still come from the app object.
        assertEquals(
            listOf("vodafone_cash", "paypal", "bank_transfer"),
            config.payoutOrder(listOf("vodafone_cash", "paypal", "bank_transfer")),
        )
        assertEquals("PayPal fast", config.payoutLabel("paypal", false, "PayPal"))
        val notice = checkNotNull(config.activeNotice("home", false, 1_800_000_000))
        assertEquals("Payouts move on Sunday", notice.text.text(false))
        assertEquals("التحويلات يوم الحد", notice.text.text(true))
        assertEquals(null, config.activeNotice("withdraw", false, 1_800_000_000))
        // A payload with no app object changes nothing visible.
        val bare = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString(us.ci.kasb.app.data.ConfigResponse.serializer(), """{"points_per_dollar":1000}""")
        val empty = us.ci.kasb.app.data.RemoteConfig.from(bare)
        assertTrue(empty.tabs.isEmpty())
        assertEquals("Open", empty.label("open", false, "Open"))
        assertEquals(listOf("vodafone_cash", "paypal", "bank_transfer"), empty.payoutOrder(listOf("vodafone_cash", "paypal", "bank_transfer")))
        assertEquals("1,000 points = $1", empty.rateLabel(false, "1,000 points = $1"))
        // The Settings rate row is hidden unless the payload carries a points_rate label.
        assertEquals(null, empty.rateRowLabel(false))
        assertEquals(null, config.rateRowLabel(false))
        val withRate = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString(
                us.ci.kasb.app.data.ConfigResponse.serializer(),
                """{"app":{"labels":{"points_rate":{"en":"1,000 points = $1","ar":"١٠٠٠ نقطة = ١ دولار"}}}}""",
            )
        val shown = us.ci.kasb.app.data.RemoteConfig.from(withRate)
        assertEquals("1,000 points = $1", shown.rateRowLabel(false))
        assertEquals("١٠٠٠ نقطة = ١ دولار", shown.rateRowLabel(true))

        // The ads section is opt-in, points-free, and only ever opens our own host.
        val withAds = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(
            us.ci.kasb.app.data.ConfigResponse.serializer(),
            """{"base_url":"https://kasb.us.ci","app":{"config_version":2,"ads":{"enabled":true,"path":"/ads",
               "title":{"en":"Ads","ar":"إعلانات"},"cta":{"en":"Open an ad","ar":"افتح إعلان"},
               "reward":{"enabled":false,"points":0,"note":{"en":"No points","ar":"مفيش نقاط"}}}}}""",
        )
        val adsConfig = us.ci.kasb.app.data.RemoteConfig.from(withAds)
        assertEquals("https://kasb.us.ci/ads", adsConfig.adsUrl())
        assertEquals(false, adsConfig.ads?.reward?.enabled)
        assertEquals(0L, adsConfig.ads?.reward?.points)
        assertEquals("Open an ad", adsConfig.ads?.cta?.text(false))
        // A payload cannot point the ads page anywhere but our host.
        val offHost = us.ci.kasb.app.data.RemoteConfig.from(
            withAds.copy(baseUrl = "https://example.com"),
        )
        assertEquals(null, offHost.adsUrl())
        val disabled = us.ci.kasb.app.data.RemoteConfig.from(
            withAds.copy(app = withAds.app?.copy(ads = withAds.app?.ads?.copy(enabled = false))),
        )
        assertEquals(null, disabled.adsUrl())

        // The banner renders only where the payload allows it, and never on the screens it lists
        // as never_on.
        val bannerPayload = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(
            us.ci.kasb.app.data.ConfigResponse.serializer(),
            """{"base_url":"https://kasb.us.ci","app":{"ads":{"banner":{"enabled":true,"url":"/ad-slot",
               "screens":["learn","article","faq","ads","terms","privacy"],
               "placements":[{"screen":"article","position":"after_paragraph_3"},{"screen":"article","position":"end_of_content"},{"screen":"learn","position":"end_of_content"}],
               "width_dp":300,"height_dp":250,"reserve_height_dp":270,
               "never_on":["login","signup","verify","forgot","reset","withdraw","offers","wall","admin"]}}}}""",
        )
        val withBanner = us.ci.kasb.app.data.RemoteConfig.from(bannerPayload)
        val learnSlot = checkNotNull(withBanner.bannerFor("learn", "end_of_content"))
        assertEquals("https://kasb.us.ci/ad-slot", learnSlot.url)
        assertEquals(300, learnSlot.widthDp)
        assertEquals(250, learnSlot.heightDp)
        assertEquals(270, learnSlot.reserveDp)
        assertEquals(null, withBanner.bannerFor("learn", "after_paragraph_3"))
        assertTrue(withBanner.bannerFor("article", "end_of_content") != null)
        assertTrue(withBanner.bannerFor("article", "after_paragraph_3") != null)
        assertEquals(null, withBanner.bannerFor("offers", "end_of_content"))
        assertEquals(null, withBanner.bannerFor("withdraw", "end_of_content"))
        val bannerOff = us.ci.kasb.app.data.RemoteConfig.from(
            bannerPayload.copy(app = bannerPayload.app?.copy(ads = bannerPayload.app?.ads?.copy(banner = bannerPayload.app?.ads?.banner?.copy(enabled = false)))),
        )
        assertEquals(null, bannerOff.bannerFor("learn", "end_of_content"))
        // The dashboard slot needs its own permission from the payload: a dashboard placement or
        // the dashboard flag. Without either, the dashboard keeps its plain row.
        assertEquals(null, withBanner.bannerFor("dashboard", "end_of_content"))
        val dashboardBanner = us.ci.kasb.app.data.RemoteConfig.from(
            bannerPayload.copy(
                app = bannerPayload.app?.copy(
                    ads = bannerPayload.app?.ads?.copy(
                        banner = bannerPayload.app?.ads?.banner?.copy(dashboard = true),
                    ),
                ),
            ),
        )
        assertTrue(dashboardBanner.bannerFor("dashboard", "end_of_content") != null)
    }

    @Test
    fun offersCarryTheExternalFlagAndTheServerLabel() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val network = json.decodeFromString(
            us.ci.kasb.app.data.NetworkDto.serializer(),
            """{"slug":"offer-1","name":"Shopper Survey","kind":"surveys","available":true,"wall_url":"https://example.net/wall","external":true}""",
        )
        assertTrue(network.external)
        assertEquals("Shopper Survey", network.name)
        assertEquals("https://example.net/wall", network.wallUrl)
        // A payload without the flag keeps the in-app frame.
        val framed = json.decodeFromString(
            us.ci.kasb.app.data.NetworkDto.serializer(),
            """{"slug":"offer-2","name":"عرض ٢","kind":"surveys","available":true,"wall_url":"https://example.net/wall"}""",
        )
        assertEquals(false, framed.external)

        // The reward is the server's cents figure and nothing else: printed through the app's own
        // points formatter, absent when it is missing or zero, and only an https icon is drawn.
        val withReward = json.decodeFromString(
            us.ci.kasb.app.data.NetworkDto.serializer(),
            """{"slug":"offer-1","name":"Shopper Survey","kind":"surveys","available":true,"wall_url":"https://example.net/w",
               "external":true,"reward_cents":320,"icon_url":"https://cdn.example.net/i.png"}""",
        )
        assertEquals(320L, withReward.rewardCents)
        assertEquals("3,200", us.ci.kasb.app.ui.pointsText(withReward.rewardCents))
        assertEquals("https://cdn.example.net/i.png", withReward.iconUrl)
        val noReward = json.decodeFromString(
            us.ci.kasb.app.data.NetworkDto.serializer(),
            """{"slug":"offer-2","name":"عرض ٢","kind":"surveys","available":true,"wall_url":"https://example.net/w"}""",
        )
        assertEquals(0L, noReward.rewardCents)
        assertEquals("", noReward.iconUrl)
        val zeroReward = json.decodeFromString(
            us.ci.kasb.app.data.NetworkDto.serializer(),
            """{"slug":"offer-3","name":"عرض ٣","kind":"surveys","available":true,"wall_url":"https://example.net/w","reward_cents":0,"icon_url":"http://cdn.example.net/i.png"}""",
        )
        assertEquals(0L, zeroReward.rewardCents)
        // Plain http icons are not drawn; the app only takes an https icon the network supplied.
        assertEquals(false, zeroReward.iconUrl.startsWith("https://"))
    }

    @Test
    fun stepsReadAsAPlainStringOrAsEnglishAndArabic() {
        val one = Json.decodeFromString(
            NetworkDto.serializer(),
            """{"slug":"g","kind":"games","steps":"Install and open for 3 days"}""",
        )
        assertEquals("Install and open for 3 days", one.steps.en)
        assertEquals("Install and open for 3 days", one.steps.text(arabic = true))
        val two = Json.decodeFromString(
            NetworkDto.serializer(),
            """{"slug":"g","kind":"games","target":{"en":"Reach level 5","ar":"اوصل للمستوى ٥"}}""",
        )
        assertEquals("Reach level 5", two.target.en)
        assertEquals("اوصل للمستوى ٥", two.target.text(arabic = true))
        assertEquals("", two.steps.text(arabic = false))
    }

    @Test
    fun theCardReadsTheServersOwnPointsBonusAndEffort() {
        val net = Json.decodeFromString(
            NetworkDto.serializer(),
            """{"slug":"g","kind":"games","name":"Tile Match","reward_points":850,"reward_cents":85,
               "bonus_percent":25,"est_minutes":15,"difficulty":"medium","devices":["mobile","desktop"]}""",
        )
        assertEquals(850L, net.rewardPoints)
        assertEquals(85L, net.rewardCents)
        assertEquals(25.0, net.bonusPercent, 0.001)
        assertEquals(15, net.estMinutes)
        assertEquals("Medium", difficultyLabel(net.difficulty, StrEn))
        assertEquals("Mobile, Desktop", net.devices.joinToString(", ") { deviceName(it, StrEn) })
        assertEquals("850", pointsValue(850L))
        val named = Json.decodeFromString(NetworkDto.serializer(), """{"slug":"o","kind":"surveys","name":"Shopper Survey"}""")
        assertEquals("Shopper Survey", offerName(named, StrEn))
        val nameless = Json.decodeFromString(NetworkDto.serializer(), """{"slug":"o","kind":"games","name":"  "}""")
        assertEquals("Game", offerName(nameless, StrEn))
        assertEquals("لعبة", offerName(nameless, StrAr))
        assertEquals("Recommended for you", sortLabel(OFFERS_SORT_RECOMMENDED, StrEn))
        assertEquals("Highest reward", sortLabel(OFFERS_SORT_HIGHEST, StrEn))
        assertEquals("Newest", sortLabel(OFFERS_SORT_NEWEST, StrEn))
        assertEquals("3,200", pointsValue(3200L))
        // Held credits: the points, then when they clear, and never a zero-length sentence.
        val now = 1_000_000L
        assertEquals("1,200 points on hold · clears in 6 hours", heldText(1200, now + 6 * 3600, now, StrEn))
        assertEquals("1,200 points on hold · clears in 1 hour", heldText(1200, now + 3600, now, StrEn))
        assertEquals("1,200 points on hold · clears within the hour", heldText(1200, now + 60, now, StrEn))
        assertEquals("1,200 points on hold", heldText(1200, 0, now, StrEn))
        // Nothing says "unlock" any more: the only threshold is the site's minimum.
        assertEquals("100% of the $20.00 minimum", minimumLine(100, 0, 2000, StrEn))
        assertEquals("$4.00 to the $20.00 minimum", minimumLine(80, 400, 2000, StrEn))
        // A memory board is twelve cards, six of them pairs, whatever the shuffle.
        val board = localBoard(StrEn.game.cardMarks, kotlin.random.Random(7))
        assertEquals(12, board.size)
        assertEquals(6, board.groupingBy { it }.eachCount().size)
        assertEquals(listOf(2, 2, 2, 2, 2, 2), board.groupingBy { it }.eachCount().values.sorted())
        // The site's deck is played exactly as it arrives, and a malformed one is refused rather than
        // reshuffled, so the phone can never deal a board the site did not.
        val dealt = listOf("A", "C", "B", "F", "F", "E", "E", "D", "A", "D", "C", "B")
        assertEquals(dealt, validDeck(dealt))
        assertEquals(null, validDeck(dealt.drop(1)))
        assertEquals(null, validDeck(List(12) { "A" }))
    }

    @Test
    fun theSurveysPayloadReadsItsNumbersAndNeverInventsOne() {
        val payload = Json.decodeFromString(
            us.ci.kasb.app.data.SurveysResponse.serializer(),
            """{"surveys":[],"count":0,"networks":[{"id":"1","slug":"s1","kind":"surveys",
               "available":true,"external":true,"name":"استبيان ١","name_en":"Survey 1",
               "wall_url":"https://kasb.us.ci/go/s1?u=27","expires_at":1800000000,
               "points":null,"reward_cents":null,"minutes":null,"rating":null,
               "locked":false,"click":false}],
               "points_per_dollar":1000,
               "gate":{"enabled":true,"unlocked":true,"hours":24,"unlocked_until":1800000000,"seconds_left":83411},
               "lock_note":null,"note":"surveys_no_feed"}""",
        )
        assertEquals(0, payload.surveys.size)
        assertEquals(1, payload.networks.size)
        val entry = payload.networks[0]
        // The server states no number for this entry, so the app must show none.
        assertEquals(null, entry.points)
        assertEquals(null, entry.rewardCents)
        assertEquals(null, entry.minutes)
        assertEquals(null, entry.rating)
        // The list row carries the label and the address; the network entry carries the site's
        // description. One row has to come out of the two, with both.
        val live = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString(us.ci.kasb.app.data.SurveyListResponse.serializer(), SURVEYS_LIVE_122)
        val merged = us.ci.kasb.app.data.surveyRowsFrom(live.items, live.networks)
        assertEquals(1, merged.size)
        assertEquals("TheoremReach", merged[0].networkName)
        assertEquals("Rewarded surveys · 700 points per $1", merged[0].description?.text(arabic = false))
        assertEquals("استبيانات مدفوعة · 700 نقطة لكل دولار", merged[0].description?.text(arabic = true))
        // And the same entry served only under networks still becomes a row.
        val only = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString(us.ci.kasb.app.data.SurveyListResponse.serializer(), SURVEYS_NETWORKS_ONLY)
        val fromNetworks = us.ci.kasb.app.data.surveyRowsFrom(only.items, only.networks)
        assertEquals(1, fromNetworks.size)
        assertEquals("network", fromNetworks[0].type)
        assertEquals("TheoremReach", fromNetworks[0].networkName)
        assertEquals("Survey 1", surveyName(entry.name, entry.nameEn, arabic = false, s = StrEn))
        assertEquals("استبيان ١", surveyName(entry.name, entry.nameEn, arabic = true, s = StrEn))
        assertEquals(true, payload.gate?.unlocked)
        assertEquals("4.5 / 5", ratingText(4.5))
    }

    @Test
    fun theSurveysScreenShowsTheServersEntry() {
        val model = vm()
        model.applyPreviewState(Screen.Surveys)
        render { SurveysScreen(model) }
        capture("07_surveys")
    }

    @Test
    fun theOffersSortStartsAtRecommendedAndFollowsTheChoice() {
        val model = vm()
        model.applyPreviewState()
        assertEquals(OFFERS_SORT_RECOMMENDED, model.offersSort)
        model.chooseSort(OFFERS_SORT_NEWEST)
        assertEquals(OFFERS_SORT_NEWEST, model.offersSort)
        model.chooseSort(OFFERS_SORT_HIGHEST)
        assertEquals(OFFERS_SORT_HIGHEST, model.offersSort)
        assertEquals("highest_reward", OFFERS_SORT_HIGHEST)
    }

    @Test
    fun theOffersScreenIsOneListAndTheFiltersAskTheSiteForTheRest() {
        val model = vm()
        model.applyPreviewState()
        render { OffersScreen(model) }
        // Every kind is in the same list, together.
        rule.onNodeWithText("Shopper Survey").assertIsDisplayed()
        // The list is one list: every kind is in it, whether or not it fits on the first screen.
        rule.onNodeWithText("Tile Match").assertExists()
        // A nameless offer says what it is instead of showing a number, in the same words as its
        // kind tag, so it appears twice on that card rather than once.
        assertTrue(rule.onAllNodesWithText("App").fetchSemanticsNodes().size >= 2)
        // The controls sit behind one collapsed row until it is opened.
        rule.onNodeWithTag("kind-Game").assertDoesNotExist()
        rule.onNodeWithTag("filters-toggle").performClick()
        rule.waitForIdle()
        // The kind and the device are requests to the site, held by the view model, not a local
        // re-sort of the list: that is what keeps the app and the site showing the same thing.
        rule.onNodeWithTag("kind-Game").performClick()
        rule.waitForIdle()
        assertEquals("games", model.offersType)
        rule.onNodeWithTag("kind-Mobile").performClick()
        rule.waitForIdle()
        assertEquals("mobile", model.offersDevice)
    }

    @Test
    fun eachKindGetsItsOwnWordAndAnythingElseIsAnOffer() {
        assertEquals("Survey", kindLabel("surveys", StrEn))
        assertEquals("Game", kindLabel("games", StrEn))
        assertEquals("App", kindLabel("apps", StrEn))
        assertEquals("Offer", kindLabel("cpm", StrEn))
        assertEquals("استبيان", kindLabel("surveys", StrAr))
    }

    @Test
    fun payoutMethodsReadAsObjectsAndAsBareStrings() {
        val objects = Json.decodeFromString(
            ConfigResponse.serializer(),
            """{"payout_methods":[{"key":"paypal","min_cents":1500,"fee_percent":2.5}]}""",
        )
        assertEquals(1, objects.payoutMethods.size)
        assertEquals("paypal", objects.payoutMethods[0].key)
        assertEquals(1500L, objects.payoutMethods[0].minCents)
        assertEquals(2.5, objects.payoutMethods[0].feePercent, 0.001)

        val strings = Json.decodeFromString(
            ConfigResponse.serializer(),
            """{"payout_methods":["vodafone_cash","paypal"]}""",
        )
        assertEquals(listOf("vodafone_cash", "paypal"), strings.payoutMethods.map { it.key })
        assertEquals(0L, strings.payoutMethods[0].minCents)
    }

    @Test
    fun theSiteMinimumAndFeeReachTheMethodWithoutAnyClientArithmetic() {
        val cfg = Json.decodeFromString(
            ConfigResponse.serializer(),
            """{"payout_methods":[{"key":"bank_transfer","min_cents":2000,"fee_percent":2.5}],
               "app":{"payout_methods":[{"key":"bank_transfer","label":{"en":"Bank transfer","ar":"تحويل بنكي"}}]}}""",
        )
        val config = RemoteConfig.from(cfg)
        val option = config.payoutOption("bank_transfer")
        assertEquals(2000L, option?.minCents)
        assertEquals(2.5, option?.feePercent ?: 0.0, 0.001)
        assertEquals("Bank transfer", config.payoutLabel("bank_transfer", arabic = false, fallback = "x"))
        assertEquals("2.5%", feePercentText(option?.feePercent ?: 0.0))
        assertEquals("0%", feePercentText(0.0))
    }

    @Test
    fun aWithdrawalBelowTheMethodsMinimumIsRefusedBeforeItIsSent() {
        val model = vm()
        model.applyPreviewState()
        // The one method the config carries asks for $20 and the request below is $1.
        model.requestWithdraw("1", "vodafone_cash", mapOf("phone" to "01000000000"))
        assertEquals("amount_below_minimum", model.error)
    }

    @Test
    fun offersListShowsEveryKindTogether() {
        val model = vm()
        model.applyPreviewState()
        render { OffersScreen(model) }
        capture("37_offers_one_list")
    }

    @Test
    fun offersFiltersOpenFromTheCollapsedRow() {
        val model = vm()
        model.applyPreviewState()
        render { OffersScreen(model) }
        rule.onNodeWithTag("filters-toggle").performClick()
        rule.waitForIdle()
        capture("38_offers_filters_open")
    }

    @Test
    fun offersListWithTheGamesTypeAsked() {
        val model = vm()
        model.applyPreviewState()
        model.chooseType("games")
        render { OffersScreen(model) }
        capture("39_offers_type_games")
    }

    @Test
    fun offersListWithNothingInItSaysSoInArabic() {
        val model = vm()
        model.applyPreviewState()
        model.previewNoNetworks()
        render(arabic = true) { OffersScreen(model) }
        capture("40_offers_empty_ar")
    }

    @Test
    fun refreshResponseCarriesTheNewToken() {
        val parsed = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString(
                us.ci.kasb.app.data.RefreshResponse.serializer(),
                """{"status":"refreshed","token":"0123456789abcdef0123456789abcdef","expires_at":1800000000,"previous_token_expires_at":1799996400}""",
            )
        assertEquals("refreshed", parsed.status)
        assertEquals("0123456789abcdef0123456789abcdef", parsed.token)
        assertEquals(1800000000L, parsed.expiresAt)
    }

    @Test
    fun onlyARejectedTokenEndsTheSession() {
        val model = vm()
        assertTrue(model.endsSession("unauthorized"))
        // Everything else is a bad moment, not a rejection: none of these may sign him out.
        listOf("network", "http_500", "http_502", "http_503", "parse", "rate_limited", "offer_unavailable")
            .forEach { assertEquals(it, false, model.endsSession(it)) }
    }

    @Test
    fun sessionTokenSurvivesANewPrefsInstance() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val first = us.ci.kasb.app.data.Prefs(context)
        first.token = "0123456789abcdef0123456789abcdef"
        // A new instance is what a restart looks like to the app.
        assertEquals("0123456789abcdef0123456789abcdef", us.ci.kasb.app.data.Prefs(context).token)
        us.ci.kasb.app.data.Prefs(context).token = null
        assertEquals(null, us.ci.kasb.app.data.Prefs(context).token)
    }

    @Test
    fun tabsAreOrderedSurveysVideosOffers() {
        val tabs = listOf(
            us.ci.kasb.app.data.AppTab(key = "offers"),
            us.ci.kasb.app.data.AppTab(key = "surveys"),
            us.ci.kasb.app.data.AppTab(key = "videos"),
        )
        val ordered = us.ci.kasb.app.data.RemoteConfig.EMPTY.orderedTabs(tabs)
        assertEquals(listOf("surveys", "videos", "offers"), ordered.map { it.key })
        // A tab the app does not know keeps its place after the known ones instead of vanishing.
        val withExtra = tabs + us.ci.kasb.app.data.AppTab(key = "games")
        assertEquals(
            listOf("surveys", "games", "videos", "offers"),
            us.ci.kasb.app.data.RemoteConfig.EMPTY.orderedTabs(withExtra).map { it.key },
        )
    }

    @Test
    fun offersCardShowsTheServerReward() {
        val model = vm()
        model.applyPreviewState(Screen.Offers)
        render { OffersScreen(model) }
        // Surveys is the first tab now, so the screen opens on it and no click is needed.
        // The card now prints the points and the cash the server stated, in one line.
        rule.onNodeWithText("3,200 points", substring = true).assertIsDisplayed()
        capture("36_offers_reward")
    }

    @Test
    fun raisedMinimumBlocksAppAndBack() {
        val installed = BuildConfig.VERSION_CODE
        val required = checkNotNull(UpdatePolicy.validate(AppVersionDto("1.3.0", 10300, 10300, UpdatePolicy.APK_URL, 12000000)))
        assertEquals(installed, UpdatePolicy.versionCode(BuildConfig.VERSION_NAME))
        assertEquals(UpdateGate.Ready, UpdatePolicy.decide(installed, required.copy(minVersionCode = 0)))
        val blocked = UpdatePolicy.decide(installed, required)
        assertTrue(blocked is UpdateGate.Required)
        // A positive answer blocks the same way whenever it is read: no time decay.
        assertEquals(blocked, UpdatePolicy.decide(installed, required))
        assertEquals(UpdateGate.Ready, UpdatePolicy.decide(required.versionCode, required))
        // A check that could not be made never locks a working install out.
        assertEquals(UpdateGate.Unavailable, UpdatePolicy.decide(installed, null))
        // Three hosts are ours and nothing else is: the site URL every earlier build was pinned to
        // and which now redirects, the release asset, and the host that redirect lands on.
        assertTrue(UpdatePolicy.validate(required.copy(downloadUrl = "https://github.com/wsalahe/kasb-app/releases/download/v1.3.0/kasb-1.3.0.apk")) != null)
        assertTrue(UpdatePolicy.validate(required.copy(downloadUrl = "https://objects.githubusercontent.com/github-production-release-asset-2e65be/123/456")) != null)
        assertEquals(null, UpdatePolicy.validate(required.copy(downloadUrl = "https://api.github.com/repos/wsalahe/kasb-app/releases/latest")))
        assertEquals(null, UpdatePolicy.validate(required.copy(downloadUrl = "https://github.com/someone-else/kasb-app/releases/download/v1.3.0/kasb-1.3.0.apk")))
        assertEquals(null, UpdatePolicy.validate(required.copy(downloadUrl = "http://kasb.us.ci/download/apk")))
        assertTrue(UpdatePolicy.APK_URL == "https://kasb.us.ci/download/apk")
        assertTrue(BuildConfig.API_BASE.startsWith("https://kasb.us.ci/"))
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
    fun theUserAgentKeepsChromeAndCarriesTheAppToken() {
        val chrome = "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120.0.0.0 Mobile Safari/537.36"
        val ua = AppUserAgent.withSuffix(chrome, "1.2.63")
        assertEquals(chrome + " KasbApp/1.2.63", ua)
        assertTrue(ua.startsWith("Mozilla/5.0 (Linux; Android 14; Pixel 7)"))
        assertTrue(ua.contains("Chrome/120.0.0.0 Mobile Safari/537.36"))
        // A base that already ends with a separator does not grow a second one.
        assertEquals("Chrome/120 KasbApp/1.2.63", AppUserAgent.withSuffix("Chrome/120; ", "1.2.63"))
    }

    @Test
    fun signingOutLeavesOnlyTheLanguageAndOnboardingBehind() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = Prefs(context)
        prefs.lang = "ar"
        prefs.onboarded = true
        prefs.pendingInvite = "INVITE1"
        prefs.token = "session-token"
        val firstDeviceToken = prefs.deviceToken
        assertEquals("session-token", prefs.token)
        prefs.wipe()
        assertNull(prefs.token)
        assertEquals("ar", prefs.lang)
        assertTrue(prefs.onboarded)
        assertEquals("", prefs.pendingInvite)
        // The device token is account state too, so the next sign-in makes a fresh one.
        assertTrue(prefs.deviceToken != firstDeviceToken)
        // Leave the device the way the capture run expects to find it.
        prefs.wipe()
        prefs.lang = "en"
        prefs.onboarded = false
    }

    @Test
    fun theGateIsReadFromBothRefusalsTheSiteSends() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val api = Api("https://kasb.us.ci", Prefs(context))
        // A click refusal and a claim refusal say the same thing in two shapes; both are the gate.
        val click = "{\"ok\":false,\"note\":\"Add your date of birth and country to start earning.\"," +
            "\"note_ar\":\"ضيف تاريخ ميلادك وبلدك.\",\"profile_required\":true}"
        val claim = "{\"credited\":0,\"reason\":\"profile_required\",\"profile_required\":true," +
            "\"message\":\"Add your date of birth and country to start earning.\"," +
            "\"message_ar\":\"ضيف تاريخ ميلادك وبلدك.\"}"
        val expected = "Add your date of birth and country to start earning." to "ضيف تاريخ ميلادك وبلدك."
        assertEquals(expected, api.gateFrom(click))
        assertEquals(expected, api.gateFrom(claim))
        // A refusal that is not the gate stays an error, and a body that is not JSON does not throw.
        assertNull(api.gateFrom("{\"error\":\"locked\"}"))
        assertNull(api.gateFrom(""))
    }

    @Test
    fun theDetailsStepPrintsTheSitesOwnReason() {
        assertEquals(StrEn.errDob, detailsErrorText(StrEn, "dob_underage"))
        assertEquals(StrEn.errDob, detailsErrorText(StrEn, "dob_invalid"))
        assertEquals(StrAr.errCountry, detailsErrorText(StrAr, "country_invalid"))
        assertEquals(StrEn.errGeneric, detailsErrorText(StrEn, "a_code_from_the_future"))
    }
    @Test
    fun deleteAccountDisclosures() {
        render { DeleteAccountScreen(arabic = false, hasPassword = true, onKeep = {}, onDelete = { error("No request on disclosure screen") }) }
        rule.onNodeWithText("Delete your account").assertIsDisplayed()
        capture("27_delete_account_disclosure")
    }

    @Test
    fun deleteAccountWithoutPassword() {
        render {
            DeleteAccountScreen(arabic = false, hasPassword = false, onKeep = {}, onDelete = {
                DeleteAccountResult.NoPassword("https://kasb.us.ci/delete")
            }, onOpenPage = { })
        }
        rule.onNodeWithText("I understand this cannot be undone.").performScrollTo().performClick()
        rule.onNodeWithText("Delete my account").performScrollTo().performClick()
        rule.onNodeWithText("Open the delete page").assertIsDisplayed()
        capture("28b_delete_no_password")
    }

    @Test
    fun deleteAccountPasswordAndRefusal() {
        val pending = androidx.compose.runtime.mutableStateOf(false)
        render {
            DeleteAccountScreen(arabic = false, hasPassword = true, onKeep = {}, onDelete = {
                if (pending.value) DeleteAccountResult.Pending(2000, 1, "You have a withdrawal waiting to be reviewed. It will be paid or rejected first, then the account can be deleted.")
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
        rule.onNodeWithText("Pending amount: $20.00").assertIsDisplayed()
        rule.onNodeWithText("Delete my account").assertDoesNotExist()
        capture("29_delete_pending_withdrawal")
    }
}

// GET /api/v1/notices?client=app, in the shape the site serves: the app's own seen state, the site's
// own seen state, and the link as a site path.
private val NOTICES_CREDIT = """
{"ok":true,"count":1,"notices":[{"id":4,"kind":"credit_landed","title":"Your points landed","title_ar":"نزلت نقاطك","body":"7,000 points landed in your balance.","body_ar":"نزلت 7,000 نقطة في رصيدك.","link":"/offers","link_ar":"/ar/offers","created_at":1797827857,"seen_at":null,"seen_here":false,"seen_site":false,"seen_app":false}]}
"""

// Payloads captured from GET /api/v1/surveys on 16 December 2026 and sanitised by the site lane:
// ids are net-1 and survey-2, every URL is on example.invalid, and the field names, types and nulls
// are exactly what the server sends. The app's own parser reads them, so anything extra is ignored
// the way it would be on a real response.
private val SURVEYS_ONE_ITEM = """
{
  "surveys": [],
  "count": 0,
  "networks": [],
  "items": [
    {"type":"network","id":"net-1","title":"استبيان","title_en":"Survey","name":"استبيان","name_en":"Survey","network_name":"TheoremReach","network_slug":"theoremreach","logo_url":"https://example.invalid/static/net/theoremreach.png","points":null,"minutes":null,"wall_url":"https://example.invalid/go/net-1","locked":false,"click":false}
  ],
  "page": 1, "per_page": 10, "total": 1, "has_more": false, "points_per_dollar": 1000,
  "gate": {"enabled": true, "unlocked": false, "hours": 24, "unlocked_until": 0, "seconds_left": 0},
  "lock_note": null,
  "note": "surveys_no_feed"
}
"""

private val SURVEYS_TWO_ITEMS = """
{
  "surveys": [{"id":"survey-2","title":"Brand awareness study","points":120,"minutes":8}],
  "count": 1,
  "networks": [],
  "items": [
    {"type":"network","id":"net-1","title":"استبيان","title_en":"Survey","name":"استبيان","name_en":"Survey","network_name":"TheoremReach","network_slug":"theoremreach","logo_url":"https://example.invalid/static/net/theoremreach.png","points":null,"minutes":null,"wall_url":"https://example.invalid/go/net-1","locked":false,"click":false},
    {"type":"survey","id":"survey-2","title":"Brand awareness study","title_en":"Brand awareness study","name":"Brand awareness study","name_en":"Brand awareness study","network_name":"ExamplePanel","network_slug":"examplepanel","logo_url":"https://example.invalid/static/net/examplepanel.png","points":120,"minutes":8,"wall_url":"https://example.invalid/go/survey-2","locked":false,"click":false}
  ],
  "page": 1, "per_page": 10, "total": 2, "has_more": false, "points_per_dollar": 1000,
  "gate": {"enabled": true, "unlocked": false, "hours": 24, "unlocked_until": 0, "seconds_left": 0},
  "lock_note": null,
  "note": "surveys_no_feed"
}
"""

private val SURVEYS_EMPTY = """
{
  "surveys": [], "count": 0, "networks": [], "items": [],
  "page": 1, "per_page": 10, "total": 0, "has_more": false, "points_per_dollar": 1000,
  "gate": {"enabled": true, "unlocked": false, "hours": 24, "unlocked_until": 0, "seconds_left": 0},
  "lock_note": null,
  "note": "surveys_no_feed"
}
"""

// The payload the site actually served on 19 December 2026, sanitised by the site lane: the user id
// is 12345 and the link signature is redacted, everything else is as served. The list row carries the
// label and the address; the network entry carries the site's own one-line description, which is
// what the card shows under the network's name.
private val SURVEYS_LIVE_122 = """
{
  "surveys": [], "count": 0,
  "networks": [
    {"id":"815ad1c3f2","slug":"815ad1c3f2","kind":"surveys","available":true,"external":true,
     "name":"استبيان","name_en":"Survey","offer_name":"",
     "network_name":"TheoremReach","network_slug":"theoremreach",
     "logo_url":"https://kasb.us.ci/static/net/theoremreach.png",
     "description":{"en":"Rewarded surveys · 700 points per $1","ar":"استبيانات مدفوعة · 700 نقطة لكل دولار"},
     "wall_url":"https://kasb.us.ci/go/815ad1c3f2?u=12345&e=1797752069&s=redacted",
     "expires_at":1797752069,"points":null,"reward_cents":null,"minutes":null,"rating":null,
     "locked":false,"click":false}
  ],
  "items": [
    {"type":"network","id":"815ad1c3f2","title":"استبيان","title_en":"Survey","name":"استبيان","name_en":"Survey",
     "network_name":"TheoremReach","network_slug":"theoremreach",
     "logo_url":"https://kasb.us.ci/static/net/theoremreach.png","points":null,"minutes":null,
     "wall_url":"https://kasb.us.ci/go/815ad1c3f2?u=12345&e=1797752069&s=redacted","locked":false,"click":false}
  ],
  "page": 1, "per_page": 10, "total": 1, "has_more": false, "points_per_dollar": 1000,
  "gate": {"enabled": true, "unlocked": false, "hours": 24, "unlocked_until": 0, "seconds_left": 0},
  "lock_note": null,
  "note": "surveys_no_feed"
}
"""

// The same entry with `items` empty, which the endpoint is also free to serve: the row has to come
// from the network array alone rather than falling through to the empty sentence.
private val SURVEYS_NETWORKS_ONLY = """
{
  "surveys": [], "count": 0,
  "networks": [
    {"id":"815ad1c3f2","slug":"815ad1c3f2","kind":"surveys","available":true,"external":true,
     "name":"استبيان","name_en":"Survey","offer_name":"",
     "network_name":"TheoremReach","network_slug":"theoremreach",
     "logo_url":"https://kasb.us.ci/static/net/theoremreach.png",
     "description":{"en":"Rewarded surveys · 700 points per $1","ar":"استبيانات مدفوعة · 700 نقطة لكل دولار"},
     "wall_url":"https://kasb.us.ci/go/815ad1c3f2?u=12345&e=1797752069&s=redacted",
     "points":null,"minutes":null,"locked":false,"click":false}
  ],
  "items": [],
  "page": 1, "per_page": 10, "total": 0, "has_more": false, "points_per_dollar": 1000,
  "gate": {"enabled": true, "unlocked": false, "hours": 24, "unlocked_until": 0, "seconds_left": 0},
  "lock_note": null,
  "note": "surveys_no_feed"
}
"""

// The live payload with the logo pointing at a path the site does not serve, so the capture shows
// what a person sees when the image request fails: the name alone, with no glyph and no gap.
private val SURVEYS_LOGO_404 = """
{
  "surveys": [], "count": 0,
  "networks": [
    {"id":"815ad1c3f2","slug":"815ad1c3f2","kind":"surveys","available":true,"external":true,
     "name":"استبيان","name_en":"Survey","offer_name":"",
     "network_name":"TheoremReach","network_slug":"theoremreach",
     "logo_url":"https://kasb.us.ci/static/net/theoremreach-missing.png",
     "description":{"en":"Rewarded surveys · 700 points per $1","ar":"استبيانات مدفوعة · 700 نقطة لكل دولار"},
     "wall_url":"https://kasb.us.ci/go/815ad1c3f2?u=12345&e=1797752069&s=redacted",
     "points":null,"minutes":null,"locked":false,"click":false}
  ],
  "items": [
    {"type":"network","id":"815ad1c3f2","title":"استبيان","title_en":"Survey","name":"استبيان","name_en":"Survey",
     "network_name":"TheoremReach","network_slug":"theoremreach",
     "logo_url":"https://kasb.us.ci/static/net/theoremreach-missing.png","points":null,"minutes":null,
     "wall_url":"https://kasb.us.ci/go/815ad1c3f2?u=12345&e=1797752069&s=redacted","locked":false,"click":false}
  ],
  "page": 1, "per_page": 10, "total": 1, "has_more": false, "points_per_dollar": 1000,
  "gate": {"enabled": true, "unlocked": false, "hours": 24, "unlocked_until": 0, "seconds_left": 0},
  "lock_note": null,
  "note": "surveys_no_feed"
}
"""

// Not a captured payload: the one-item sample with the site's own unlock sentence added, which is
// the shape the endpoint sends when the list is actually locked.
private val SURVEYS_LOCKED = """
{
  "surveys": [], "count": 0, "networks": [],
  "items": [
    {"type":"network","id":"net-1","title":"استبيان","title_en":"Survey","name":"استبيان","name_en":"Survey","network_name":"TheoremReach","network_slug":"theoremreach","logo_url":"https://example.invalid/static/net/theoremreach.png","points":null,"minutes":null,"wall_url":"https://example.invalid/go/net-1","locked":true,"click":false}
  ],
  "page": 1, "per_page": 10, "total": 1, "has_more": false, "points_per_dollar": 1000,
  "gate": {"enabled": true, "unlocked": false, "hours": 24, "unlocked_until": 0, "seconds_left": 0},
  "lock_note": {"ar": "كمّل عرض واحد عشان تفتح كل العروض والاستبيانات لمدة 24 ساعة.", "en": "Complete one offer to unlock all offers and surveys for 24 hours."},
  "note": "surveys_no_feed"
}
"""
