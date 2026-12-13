package us.ci.kasb.app

import android.content.Intent
import com.google.android.gms.ads.MobileAds
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbTheme
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.StrAr
import us.ci.kasb.app.ui.StrEn
import us.ci.kasb.app.ui.screens.DashboardScreen
import us.ci.kasb.app.ui.screens.ForgotScreen
import us.ci.kasb.app.ui.screens.EmbedScreen
import us.ci.kasb.app.ui.screens.LedgerScreen
import us.ci.kasb.app.ui.screens.LoginScreen
import us.ci.kasb.app.ui.screens.OffersScreen
import us.ci.kasb.app.ui.screens.OnboardingScreen
import us.ci.kasb.app.ui.screens.ProfileScreen
import us.ci.kasb.app.ui.screens.ReferralScreen
import us.ci.kasb.app.ui.screens.SettingsScreen
import us.ci.kasb.app.ui.screens.SignupGift
import us.ci.kasb.app.ui.screens.SignupGiftDialog
import us.ci.kasb.app.ui.screens.SurveysScreen
import us.ci.kasb.app.ui.screens.SignupScreen
import us.ci.kasb.app.ui.screens.SplashScreen
import us.ci.kasb.app.ui.screens.VerifyScreen
import us.ci.kasb.app.ui.screens.WallScreen
import us.ci.kasb.app.ui.screens.WithdrawScreen

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The SDK is initialised once, off the main thread's critical path. No ad request happens
        // here: a unit loads where it is shown.
        MobileAds.initialize(this) {}
        enableEdgeToEdge()
        vm.handleDeepLink(intent?.data)
        // Debug builds only, and only when asked: a capture run can open one screen filled with
        // sample data, so the pictures need no sign-in and no test framework. A release build has
        // no preview state to show, so this extra does nothing there.
        if (BuildConfig.DEBUG) {
            // Two ways in, because an intent extra is easy to lose between a shell and an activity:
            // the extra, or a marker file the capture script writes with run-as.
            val asked = intent?.getStringExtra("preview")
                ?: runCatching {
                    java.io.File(filesDir, "preview").takeIf { it.isFile }?.readText()?.trim()
                }.getOrNull()
            android.util.Log.i("KasbPreview", "asked=" + asked + " debug=" + BuildConfig.DEBUG)
            when (asked) {
                "dashboard" -> vm.applyPreviewState(Screen.Dashboard)
                "offers" -> vm.applyPreviewState(Screen.Offers)
                "surveys" -> vm.applyPreviewState(Screen.Surveys)
                "withdraw" -> vm.applyPreviewState(Screen.Withdraw)
                "login" -> vm.applyPreviewState(Screen.Login)
                "learn" -> vm.previewEmbed(EmbedPage.Learn)
                "learnar" -> vm.previewEmbed(EmbedPage.Learn, arabic = true)
                "gift" -> vm.previewGift()
                "terms" -> vm.previewEmbed(EmbedPage.Terms)
                "termsar" -> vm.previewEmbed(EmbedPage.Terms, arabic = true)
                "privacyar" -> vm.previewEmbed(EmbedPage.Privacy, arabic = true)
            }
        }
        takeReferral(intent)
        setContent {
            val arabic = vm.lang.arabic
            CompositionLocalProvider(
                LocalStr provides if (arabic) StrAr else StrEn,
                LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                KasbTheme(arabic = arabic) {
                    Surface(Modifier.fillMaxSize(), color = Kasb.Ink) {
                        // Google sign-in leaves the app for the phone's browser and comes back
                        // through an App Link, so the browser is opened once per request, from
                        // here, and a recomposition cannot open it twice.
                        androidx.compose.runtime.LaunchedEffect(vm) {
                            vm.consumeGoogleStart()?.let { url ->
                                try {
                                    val tab = androidx.browser.customtabs.CustomTabsIntent.Builder().build()
                                    tab.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    tab.launchUrl(this@MainActivity, android.net.Uri.parse(url))
                                } catch (e: Exception) {
                                    // No browser that takes a Custom Tab: any browser will do,
                                    // the App Link still comes back to us.
                                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                                }
                            }
                        }
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                            AppVersionGate(vm.updateGate, onRetry = vm::checkForUpdate) { KasbApp(vm) }
                            // The welcome gift, once per account. The numbers and the words come
                            // from the site's own response; with no gift there is no card.
                            vm.pendingGift?.let { gift ->
                                SignupGiftDialog(
                                    gift = SignupGift(
                                        points = String.format("%,d", gift.points),
                                        dollars = "$" + gift.usd,
                                        title = if (arabic) gift.label.ar else gift.label.en,
                                    ),
                                    onClose = { vm.dismissGift() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // The invite page hands over a referral token, as kasb://ref?t=<token> or through the site's
    // https redirect. The app holds it and never asks the user to type a code.
    private fun takeReferral(intent: Intent?) {
        val data = intent?.data
        if (data == null) {
            if (us.ci.kasb.app.BuildConfig.DEBUG) {
                android.util.Log.i("KasbRef", "no data on the intent")
            }
            return
        }
        val path = data.path.orEmpty()
        // The Google callback is its own path on our own domain. It is checked first and kept
        // apart from the invite token, so a code can never be stored as an invite and an invite
        // can never be spent as a code.
        if (data.scheme == "https" && data.host == "kasb.us.ci" && path.trimEnd('/') == "/app/google") {
            val code = data.getQueryParameter("code")
            if (BuildConfig.DEBUG) {
                android.util.Log.i("KasbGoogle", "callback code length=${code?.length ?: 0}")
            }
            if (!code.isNullOrBlank()) vm.acceptGoogleCode(code)
            return
        }
        val token = when {
            data.scheme == "kasb" && data.host == "ref" -> data.getQueryParameter("t")
            data.scheme == "https" && data.host == "kasb.us.ci" && path.startsWith("/ref/") ->
                path.removePrefix("/ref/").trimEnd('/')
            else -> null
        }
        if (us.ci.kasb.app.BuildConfig.DEBUG) {
            android.util.Log.i("KasbRef", "intent data=$data token=$token")
        }
        if (!token.isNullOrBlank()) vm.acceptReferralToken(token)
    }

    override fun onResume() {
        super.onResume()
        // Every return to the app: check the version, then quietly refresh the data behind it.
        vm.onForeground()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeReferral(intent)
        vm.handleDeepLink(intent.data)
    }
}

@Composable
fun KasbApp(vm: AppViewModel) {
    val screen = vm.screen
    BackHandler(enabled = screen !is Screen.Splash && screen !is Screen.Onboarding) { vm.back() }
    // Screens fade into each other instead of cutting. Short enough that it reads as a transition,
    // not as waiting.
    Crossfade(targetState = screen, animationSpec = tween(durationMillis = 160), label = "screen") { current ->
        when (current) {
            is Screen.Splash -> SplashScreen()
            is Screen.Onboarding -> OnboardingScreen(vm)
            is Screen.Login -> LoginScreen(vm)
            is Screen.Signup -> SignupScreen(vm)
            is Screen.Verify -> VerifyScreen(vm, current.email)
            is Screen.Dashboard -> DashboardScreen(vm)
            is Screen.Offers -> OffersScreen(vm)
            is Screen.Surveys -> SurveysScreen(vm)
            is Screen.Embed -> EmbedScreen(vm, current.page)
            is Screen.Wall -> WallScreen(vm, current.slug, current.title)
            is Screen.Withdraw -> WithdrawScreen(vm)
            is Screen.Referral -> ReferralScreen(vm)
            is Screen.Profile -> ProfileScreen(vm)
            is Screen.Settings -> SettingsScreen(vm)
            is Screen.DeleteAccount -> us.ci.kasb.app.ui.screens.DeleteAccountScreen(
                arabic = vm.lang.arabic,
                onKeep = { vm.go(Screen.Settings) },
                onDelete = vm::deleteAccount,
            )
            is Screen.Ledger -> LedgerScreen(vm)
            is Screen.Forgot -> ForgotScreen(vm)
        }
    }
}

@Composable
internal fun AppVersionGate(gate: UpdateGate, onRetry: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSaveableStateHolder()
    BackHandler(enabled = gate != UpdateGate.Ready) { }
    when (gate) {
        UpdateGate.Ready -> state.SaveableStateProvider("app") { content() }
        UpdateGate.Checking -> SplashScreen()
        else -> us.ci.kasb.app.ui.screens.RequiredUpdateScreen(gate, onRetry)
    }
}
