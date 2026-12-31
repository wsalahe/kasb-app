package us.ci.kasb.app

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import us.ci.kasb.app.data.Api
import us.ci.kasb.app.data.BannerSlot
import us.ci.kasb.app.data.ConfigResponse
import us.ci.kasb.app.data.EmailRequest
import us.ci.kasb.app.data.DeleteAccountResult
import us.ci.kasb.app.data.LedgerEntry
import us.ci.kasb.app.data.LocalData
import us.ci.kasb.app.data.LoginRequest
import us.ci.kasb.app.data.NetworkDto
import us.ci.kasb.app.data.ForgotRequest
import us.ci.kasb.app.data.PartnerDto
import us.ci.kasb.app.data.PartnersResponse
import us.ci.kasb.app.data.PasswordRequest
import us.ci.kasb.app.data.Prefs
import us.ci.kasb.app.data.ReferralResponse
import us.ci.kasb.app.data.RemoteConfig
import us.ci.kasb.app.data.SignupRequest
import us.ci.kasb.app.data.SurveysResponse
import us.ci.kasb.app.data.surveyRowsFrom
import us.ci.kasb.app.data.UserDto
import us.ci.kasb.app.data.VerifyRequest
import us.ci.kasb.app.data.WithdrawRequest
import us.ci.kasb.app.data.WithdrawalDto
import us.ci.kasb.app.ui.Lang
import us.ci.kasb.app.ui.screens.EmbedCache
import kotlin.math.roundToLong

// The three orders the site sorts the offers list in. The values are the site's parameter values.
const val OFFERS_SORT_NEWEST = "newest"
const val OFFERS_SORT_HIGHEST = "highest_reward"
const val OFFERS_SORT_RECOMMENDED = "recommended"

// The pages the app shows inside itself, in their embed form. A one-time code is appended at the
// moment of each open, and every one of them carries app=1 and the running version.
enum class EmbedPage { Games, Surveys, Learn, Faq, Terms, Privacy }

sealed class Screen {
    data object Splash : Screen()
    data object Onboarding : Screen()
    data object Login : Screen()
    data object Signup : Screen()
    data class Verify(val email: String) : Screen()
    data object Dashboard : Screen()
    data object Offers : Screen()
    // The networks Kasb carries, from the site's partners list. A screen of its own: the offers
    // inventory answers what is open today, this answers who we work with.
    data object Partners : Screen()
    // The survey network's terms keep its surveys away from every other incentivised offer, so they
    // get a screen of their own: survey cards, plainly, and nothing else on it.
    data object Surveys : Screen()
    // The survey network's own wall, in a WebView, signed with the logged-in account.
    data object SurveyWall : Screen()
    // A page from the site, shown inside the app on a session the server mints for each open.
    data class Embed(val page: EmbedPage) : Screen()
    // A notice's own link, opened as the site sent it, inside the app's web view.
    data object NoticeLink : Screen()
    // The in-app game. Only reachable while the site has it switched on.
    data object Game : Screen()
    data class Wall(val slug: String, val title: String) : Screen()
    data object Withdraw : Screen()
    data object Referral : Screen()
    data object Profile : Screen()
    data object Settings : Screen()
    data object DeleteAccount : Screen()
    data object Ledger : Screen()
    data object Forgot : Screen()
    // The details step the earning gate asks for: date of birth and country, posted to the site.
    data object Details : Screen()
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val api = Api(BuildConfig.API_BASE, prefs)

    var lang by mutableStateOf(Lang.from(prefs.lang)); private set
    var screen by mutableStateOf<Screen>(Screen.Splash); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var notice by mutableStateOf<String?>(null); private set
    // The site's earning gate: an account with no date of birth or country can browse and read its
    // balance, and earns nothing until it answers. The screens draw it as a state, with the site's
    // own sentence, and offer the details step. It is never shown as an error.
    var profileRequired by mutableStateOf(false); private set
    var gateNote by mutableStateOf(""); private set
    var gateNoteAr by mutableStateOf(""); private set
    // The code the site refused a details save with, so the screen can print the site's sentence
    // for it rather than a code.
    var detailsError by mutableStateOf<String?>(null); private set
    private var detailsFrom: Screen? = null
    var user by mutableStateOf<UserDto?>(null); private set
    var balanceCents by mutableStateOf(0L); private set
    var points by mutableStateOf(0L); private set
    // The split the site states: earnings are what can be withdrawn, the signup gift shows in the
    // total and never counts toward the minimum. Both numbers are the server's, never worked out here.
    var earnedCents by mutableStateOf(0L); private set
    var earnedPoints by mutableStateOf(0L); private set
    var giftPoints by mutableStateOf(0L); private set
    // The site's own minimum, and the number the app draws before the config lands: a first paint
    // that showed a different figure would be the app inventing a rule the site does not have.
    var minWithdrawCents by mutableStateOf(2000L); private set
    // Credits the site is still holding, and when the last of them releases itself. Both come from
    // the server; nothing here is worked out locally.
    var heldPoints by mutableStateOf(0L); private set
    // What the site has told this account that it has not seen yet, and the address a notice's link
    // opened. Both come from the server; the app never invents a notice.
    var notices by mutableStateOf<List<us.ci.kasb.app.data.NoticeDto>>(emptyList()); private set
    var noticeLinkUrl by mutableStateOf(""); private set
    // The round the server issued and the day's allowance. Both are the server's: the app plays the
    // board and reports the result, and never decides what it is worth.
    var gameRoundId by mutableStateOf(""); private set
    // The board the site dealt and its deck. Empty when the site deals no boards, and the app then
    // plays its own as it always did.
    var gameBoardId by mutableStateOf(""); private set
    var gameDeck by mutableStateOf<List<String>>(emptyList()); private set
    var gameMinSeconds by mutableStateOf(0); private set
    var gamePlayedToday by mutableStateOf(0); private set
    var gameCap by mutableStateOf(0); private set
    var gamePointsToday by mutableStateOf(0L); private set
    var gameLoading by mutableStateOf(false); private set
    var gameLastCredit by mutableStateOf<Long?>(null); private set
    // The site's own sentence when a board was refused, in the app's language.
    var gameRefusal by mutableStateOf<String?>(null); private set
    var heldUntil by mutableStateOf(0L); private set
    // The site's flat withdrawal fee, in cents, straight from the config. Zero means it stated
    // none, and the withdraw screen then says nothing about a fee.
    var withdrawFeeCents by mutableStateOf(0L); private set
    var ledger by mutableStateOf<List<LedgerEntry>>(emptyList()); private set
    var networks by mutableStateOf<List<NetworkDto>>(emptyList()); private set
    var withdrawals by mutableStateOf<List<WithdrawalDto>>(emptyList()); private set
    var referral by mutableStateOf<ReferralResponse?>(null); private set
    var wallUrl by mutableStateOf(""); private set
    // The in-app page: which one is open, the one-time URL from the server, whether minting it
    // failed, and whether the page did not land where it was sent, which is what a code the site
    // would not take looks like.
    var embedPage by mutableStateOf(EmbedPage.Games); private set
    var embedUrl by mutableStateOf(""); private set
    private var prefetchedUrl: String? = null
    private var prefetchedPage: EmbedPage? = null
    private var prefetchedAt = 0L
    var embedLoading by mutableStateOf(false); private set
    var embedFailed by mutableStateOf(false); private set
    var embedMissed by mutableStateOf(false); private set
    var pendingInvite by mutableStateOf(prefs.pendingInvite); private set
    var signedIn by mutableStateOf(false); private set
    // True while an invite link's token is waiting for an account to exist.
    val hasPendingReferral: Boolean get() = prefs.pendingReferralToken != null

    // The gift the site wants shown once, straight from its response. Null means nothing to show.
    var pendingGift by mutableStateOf<us.ci.kasb.app.data.PendingGift?>(null); private set
    // The net amount of the last withdrawal request, which is what he actually receives.
    var lastWithdrawNetCents by mutableStateOf(0L); private set
    internal var updateGate by mutableStateOf<UpdateGate>(UpdateGate.Checking); private set
    // Whether this account has a password at all. False for a Google account, which has none to
    // confirm before deleting.
    internal var hasPassword by mutableStateOf(true); private set
    internal var optionalUpdate by mutableStateOf<UpdatePolicy.Optional?>(null); private set
    // Everything the server controls about how the app looks. Refetched on every foreground and
    // on every screen that shows data; never cached in the build.
    var config by mutableStateOf(RemoteConfig.EMPTY); private set
    var syncing by mutableStateOf(false); private set
    // What the offers screen is asking the site for. The site does the sorting and the narrowing,
    // so the app only holds the choice and puts it in the request.
    var offersSort by mutableStateOf(OFFERS_SORT_RECOMMENDED); private set
    var offersType by mutableStateOf(""); private set
    var offersDevice by mutableStateOf(""); private set
    // Every kind and device the site has shown, kept so a filter's own choices do not disappear
    // from the row once it is applied.
    // The surveys payload as the server last sent it. Its wall links are signed and expire within
    // the hour, so this is refreshed at the moment of a tap rather than trusted from earlier.
    var surveys by mutableStateOf<SurveysResponse?>(null); private set
    var surveysLoading by mutableStateOf(false); private set
    private val SURVEYS_PER_PAGE = 10
    var surveyWallUrl by mutableStateOf("")
    // The row the open wall belongs to, and a counter the wall screen watches so a replaced address
    // is loaded without loading the wall twice for any other reason.
    private var surveyWallRowId: String = ""
    var wallReloadKey by mutableStateOf(0); private set
    private var wallRefreshing = false; private set
    // The paged list the surveys screen draws: surveys first, then the wall rows at the end.
    var surveyRows by mutableStateOf<List<us.ci.kasb.app.data.SurveyRowDto>>(emptyList()); private set
    var surveyPage by mutableStateOf(0); private set
    var surveyHasMore by mutableStateOf(false); private set
    // The server's own unlock sentence, shown in place of the rows when it is set. It is the only
    // signal that the list is locked: gate.unlocked false arrives on lists that are not locked.
    var surveyLockNote by mutableStateOf<us.ci.kasb.app.data.Localized?>(null); private set
    // The card whose tap is in flight, and the failure that belongs to the card that was tapped.
    // A message at the top of a long list is a message nobody sees.
    var openingSurveyKey by mutableStateOf(""); private set
    var surveyOpenErrorKey by mutableStateOf(""); private set
    var surveyOpenErrorCode by mutableStateOf(""); private set
    var partnersPage by mutableStateOf<PartnersResponse?>(null); private set
    var partnersLoading by mutableStateOf(false); private set
    var offersKinds by mutableStateOf<List<String>>(emptyList()); private set
    var offersDevices by mutableStateOf<List<String>>(emptyList()); private set
    // True only while the first load of account data is running, so a screen can tell "nothing
    // here yet" apart from "nothing here".
    var loading by mutableStateOf(false); private set
    var lastSyncAt by mutableStateOf(0L); private set
    private var lastSyncAttempt = 0L
    // Debug builds only: lets the screenshot harness exercise a filled slot and an empty one
    // without depending on what the ad network serves.
    internal var bannerSlotOverride by mutableStateOf<BannerSlot?>(null)
    // Debug builds only: true while the screenshot harness is showing sample screens, so the real
    // launch path never runs underneath it and never swaps the screen out from under a capture.
    internal var previewMode = false; private set
    private var checkingVersion = false
    private var started = false

    private fun start() {
        if (started || previewMode) return
        started = true
        viewModelScope.launch {
            delay(400)
            (api.config() as? Api.Res.Ok)?.let { applyConfig(it.value) }
            if (prefs.token != null) {
                // A stored token means a signed-in device. Go straight in and verify behind the
                // screen: a failed check is not a reason to throw the session away.
                signedIn = true
                screen = Screen.Dashboard
                loading = true
                // Extend the session first: a new 30-day token replaces the old one, and the old one
                // stays valid for an hour afterwards, so a failed save costs nothing.
                var tokenRejected = false
                when (val fresh = api.refresh()) {
                    is Api.Res.Ok -> if (fresh.value.token.isNotBlank()) prefs.token = fresh.value.token
                    is Api.Res.Err -> if (endsSession(fresh.code)) {
                        endSession(fresh.code)
                        tokenRejected = true
                    }
                }
                if (!tokenRejected) {
                    when (val me = api.me()) {
                        is Api.Res.Ok -> {
                            applyMe(me.value.user, me.value.balanceCents, me.value.points, me.value.heldPoints, me.value.heldUntil)
                            if (loadAll()) lastSyncAt = System.currentTimeMillis()
                        }
                        is Api.Res.Err -> if (endsSession(me.code)) endSession(me.code)
                    }
                }
                loading = false
            } else {
                screen = if (prefs.onboarded) Screen.Login else Screen.Onboarding
            }
        }
    }

    // The quiet refresh. It never clears what is on screen, never raises a full-screen spinner,
    // and only assigns values that actually changed. A failed refresh leaves the last good values
    // in place and says nothing.
    fun sync(force: Boolean = false) {
        if (syncing) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (!force && now - lastSyncAttempt < MIN_SYNC_GAP_MS) return
        lastSyncAttempt = now
        syncing = true
        viewModelScope.launch {
            var reached = false
            when (val cfg = api.config()) {
                is Api.Res.Ok -> {
                    applyConfig(cfg.value)
                    reached = true
                }
                is Api.Res.Err -> Unit
            }
            if (signedIn && loadAll()) reached = true
            if (reached) lastSyncAt = System.currentTimeMillis()
            syncing = false
        }
    }

    // Called when the app comes back to the foreground: check the version, then bring the data up
    // to date. Forced, so a resume always refetches: a value changed on the server while the app
    // was away is exactly what a resume is for, and the throttle exists for navigation, not this.
    fun onForeground() {
        checkForUpdate()
        if (signedIn) sync(force = true)
    }

    // Only the server actually rejecting the token ends a session. A timeout, a 5xx, a captive
    // portal or a rate limit is not a rejection, and treating it as one is what signed him out.
    internal fun endsSession(code: String): Boolean = code == "unauthorized"

    private fun endSession(code: String) {
        // A preview has no session to lose: the sample screens are on show and must stay on show,
        // even though the requests they make are unauthenticated and come back rejected.
        if (previewMode) return
        prefs.token = null
        signedIn = false
        user = null
        balanceCents = 0
        points = 0
        earnedCents = 0
        earnedPoints = 0
        giftPoints = 0
        ledger = emptyList()
        networks = emptyList()
        withdrawals = emptyList()
        referral = null
        error = if (code == "unauthorized") "unauthorized" else null
        screen = if (prefs.onboarded) Screen.Login else Screen.Onboarding
    }

    private fun applyConfig(cfg: ConfigResponse) {
        config = RemoteConfig.from(cfg)
        if (cfg.minWithdrawCents > 0) minWithdrawCents = cfg.minWithdrawCents
        withdrawFeeCents = cfg.withdrawFeeCents.coerceAtLeast(0)
    }

    // "Later" hides the card until the next launch. It never hides a required update: that one is
    // the gate, not this card.
    fun dismissOptionalUpdate() {
        optionalUpdate = null
    }

    fun checkForUpdate() {
        // The AppGallery build ships without the in-app updater: that store forbids updating the app
        // from our own server, so this build never asks the version endpoint and never blocks on it.
        if (!BuildConfig.UPDATER) {
            updateGate = UpdateGate.Ready
            checkingVersion = false
            start()
            return
        }
        if (checkingVersion) return
        checkingVersion = true
        // Only a first check shows the splash. A check made while the app is already open runs
        // behind whatever is on screen, so returning to the app never flickers.
        val wasReady = updateGate == UpdateGate.Ready
        if (!wasReady) updateGate = UpdateGate.Checking
        viewModelScope.launch {
            val installed = BuildConfig.VERSION_CODE
            val fresh = api.latestVersion()?.let(UpdatePolicy::validate)
            if (fresh != null) prefs.rememberMinimum(fresh, System.currentTimeMillis())
            val decided = if (fresh != null) {
                UpdatePolicy.decide(installed, fresh)
            } else {
                // No answer from the server: a validated older answer still enforces a floor the
                // server named, and its absence never blocks a working install.
                prefs.cachedUpdateGate(installed, System.currentTimeMillis())
            }
            // A version check that could not run never locks the app. Offline at launch, a captive
            // portal, a flaky network: none of that is a reason to refuse to open. A floor the
            // server actually named still enforces, and the screens behind the gate report their
            // own failures honestly.
            updateGate = if (decided == UpdateGate.Unavailable) UpdateGate.Ready else decided
            optionalUpdate = if (updateGate == UpdateGate.Ready) UpdatePolicy.optional(installed, fresh) else null
            checkingVersion = false
            if (updateGate == UpdateGate.Ready) start()
        }
    }

    fun finishOnboarding() {
        prefs.onboarded = true
        error = null
        screen = Screen.Login
    }

    fun go(next: Screen) {
        error = null
        notice = null
        screen = next
        val showsServerData = next is Screen.Dashboard || next is Screen.Offers || next is Screen.Ledger ||
            next is Screen.Withdraw || next is Screen.Referral || next is Screen.Profile
        if (signedIn && showsServerData) sync()
    }

    fun back() {
        error = null
        notice = null
        screen = if (signedIn) Screen.Dashboard else Screen.Login
    }

    fun openOffers() {
        go(Screen.Offers)
    }

    fun openPartners() {
        go(Screen.Partners)
        loadPartners()
    }

    // The network's own page, inside the app, at the address the partners list handed us. That
    // address is signed for this user and expires within the hour, so it is opened exactly as it
    // came and never rebuilt from the slug.
    fun openPartner(partner: PartnerDto) {
        error = null
        if (!partner.available || !partner.wallUrl.startsWith("https://")) {
            error = "offer_unavailable"
            return
        }
        wallUrl = partner.wallUrl
        screen = Screen.Wall(partner.slug, partner.name)
    }

    fun loadPartners() {
        // A preview shows the sample list; it must not be replaced by whatever the real call says.
        if (previewMode || !signedIn || partnersLoading) return
        partnersLoading = true
        viewModelScope.launch {
            when (val res = api.partners()) {
                is Api.Res.Ok -> partnersPage = res.value
                is Api.Res.Err -> when {
                    endsSession(res.code) -> endSession(res.code)
                    else -> fail(res.code, res.body)
                }
            }
            partnersLoading = false
        }
    }

    fun openSurveys() {
        go(Screen.Surveys)
        loadSurveys()
    }

    // A wall that will not be framed opens in the browser instead of leaving a broken page on
    // screen. True means the browser took it and the screen can close.
    fun openSurveyWallInBrowser(): Boolean {
        val url = surveyWallUrl
        if (url.isBlank()) return false
        val opened = openExternally(url)
        if (opened) {
            surveyWallUrl = ""
            go(Screen.Dashboard)
        }
        return opened
    }

    // Leaving the wall refreshes the balance, so points credited while it was open show up without
    // a restart. The site's postback is what credits them; this only reads the result.
    fun closeSurveyWall() {
        surveyWallUrl = ""
        sync(force = true)
        go(Screen.Dashboard)
    }

    // Every open and every retry mints a fresh code. A code is single use and lives for a minute,
    // so keeping one around would only ever hand the page a dead one.
    fun openGames() {
        openEmbed(EmbedPage.Games)
    }

    fun openSurveysPage() {
        openEmbed(EmbedPage.Surveys)
    }

    // The learn hub and the FAQ are the site's own words, so they are the site's own pages. No
    // copy lives in the app, which is what keeps the two from drifting apart.
    fun openLearn() {
        openEmbed(EmbedPage.Learn)
    }

    fun openFaq() {
        openEmbed(EmbedPage.Faq)
    }

    // Terms and privacy are the site's documents. The app keeps its own screen, the words are the
    // site's, so a change there is a change here with no build.
    fun openTerms() {
        openEmbed(EmbedPage.Terms)
    }

    fun openPrivacy() {
        openEmbed(EmbedPage.Privacy)
    }

    private fun openEmbed(page: EmbedPage) {
        embedPage = page
        // A code minted on tap-down is used here, so the page starts loading with the finger still
        // on the tile. It lives a minute, so anything older than forty seconds is thrown away
        // rather than handed to the page dead.
        val ready = prefetchedUrl
        val usable = ready != null && prefetchedPage == page &&
            android.os.SystemClock.elapsedRealtime() - prefetchedAt < 40_000
        prefetchedUrl = null
        prefetchedPage = null
        embedUrl = ""
        go(Screen.Embed(page))
        if (usable && ready != null) {
            embedFailed = false
            embedMissed = false
            embedUrl = ready
        } else {
            mintEmbedSession()
        }
    }

    // Warms a section before the tap lands: the mint is the one round trip the app controls, and
    // doing it on tap-down takes it off the critical path.
    fun prefetchEmbed(page: EmbedPage) {
        if (!signedIn || prefetchedUrl != null) return
        if (embedPage == page && embedUrl.isNotBlank()) return
        viewModelScope.launch {
            val res = api.webSession()
            if (res is Api.Res.Ok && res.value.code.isNotBlank()) {
                prefetchedUrl = embedBase(page, lang.arabic) + res.value.code
                prefetchedPage = page
                prefetchedAt = android.os.SystemClock.elapsedRealtime()
            }
        }
    }

    fun mintEmbedSession() {
        if (!signedIn || embedLoading) return
        val mintedAt = android.os.SystemClock.elapsedRealtime()
        embedLoading = true
        embedFailed = false
        embedMissed = false
        embedUrl = ""
        val publicPage = embedPage != EmbedPage.Games && embedPage != EmbedPage.Surveys
        viewModelScope.launch {
            when (val res = api.webSession()) {
                is Api.Res.Ok -> {
                    val code = res.value.code
                    if (code.isBlank()) {
                        embedFailed = true
                    } else {
                        embedUrl = embedBase(embedPage, lang.arabic) + code
                    }
                }
                is Api.Res.Err -> when {
                    endsSession(res.code) -> endSession(res.code)
                    // A public page does not need the code, so a refused mint is not a dead end.
                    publicPage -> embedUrl = embedBase(embedPage, lang.arabic)
                    else -> embedFailed = true
                }
            }
            embedLoading = false
            if (BuildConfig.DEBUG) {
                android.util.Log.i(
                    "KasbPerf",
                    "mint $embedPage ${android.os.SystemClock.elapsedRealtime() - mintedAt}ms",
                )
            }
        }
    }

    // The address of an embed page. Two things travel with every open:
    // - app=1, which is how the site knows the page is already inside the app. Without it the site
    //   shows its "install Kasb on your device" banner to someone who is holding the app.
    // - v, the running versionCode, so the site can offer an update instead of an install when a
    //   newer build is out.
    // The one-time code is appended by the caller, last, so it is always the wsc parameter.
    private fun embedBase(page: EmbedPage, arabic: Boolean): String {
        val path = when (page) {
            EmbedPage.Games -> "/games"
            EmbedPage.Surveys -> "/surveys"
            EmbedPage.Learn -> if (arabic) "/ar/learn" else "/learn"
            EmbedPage.Faq -> if (arabic) "/ar/faq" else "/faq"
            EmbedPage.Terms -> if (arabic) "/ar/terms" else "/terms"
            EmbedPage.Privacy -> if (arabic) "/ar/privacy" else "/privacy"
        }
        return "https://kasb.us.ci$path?embed=1&app=1&v=${BuildConfig.VERSION_CODE}&wsc="
    }

    // The page did not land where it was sent. The site answers a code it will not take with its
    // own sign-in page, or with the offers list, so the screen offers a fresh code rather than
    // showing the wrong page inside the app.
    fun embedMissedLanding() {
        embedMissed = true
    }

    // Page one of the list. Each page is ten rows, and the wall rows arrive last, so the screen can
    // draw surveys in the list and the walls as their own entries below it.
    fun loadSurveys() {
        surveysLoading = true
        viewModelScope.launch {
            when (val res = api.surveysPage(1, SURVEYS_PER_PAGE)) {
                is Api.Res.Ok -> {
                    surveyRows = surveyRowsFrom(res.value.items, res.value.networks)
                    surveyPage = 1
                    surveyHasMore = res.value.hasMore
                    surveyLockNote = res.value.lockNote
                }
                is Api.Res.Err -> if (endsSession(res.code)) endSession(res.code) else fail(res.code, res.body)
            }
            surveysLoading = false
        }
    }

    fun loadMoreSurveys() {
        if (surveysLoading || !surveyHasMore) return
        val next = surveyPage + 1
        surveysLoading = true
        viewModelScope.launch {
            when (val res = api.surveysPage(next, SURVEYS_PER_PAGE)) {
                is Api.Res.Ok -> {
                    // Appending by id keeps a row from appearing twice if the list shifted between
                    // pages, which a survey expiring mid-scroll would do.
                    val known = surveyRows.map { it.type + ":" + it.id }.toSet()
                    val fresh = surveyRowsFrom(res.value.items, res.value.networks)
                        .filter { it.type + ":" + it.id !in known }
                    surveyRows = surveyRows + fresh
                    surveyPage = next
                    surveyHasMore = res.value.hasMore
                }
                is Api.Res.Err -> if (endsSession(res.code)) endSession(res.code) else fail(res.code, res.body)
            }
            surveysLoading = false
        }
    }

    // The tile opens the list, not the wall: the list is where a person sees what is on offer, and
    // the wall is one row at the bottom of it.
    fun openSurveysEntry() {
        go(Screen.Surveys)
        loadSurveys()
    }

    // The lock note out of a refusal body: {"error":"locked","lock_note":{"ar":"…","en":"…"}}.
    private fun lockNoteFrom(body: String): us.ci.kasb.app.data.Localized? = runCatching {
        val root = kotlinx.serialization.json.Json.parseToJsonElement(body).jsonObject
        val note = root["lock_note"] ?: return null
        val obj = note.jsonObject
        us.ci.kasb.app.data.Localized(
            ar = obj["ar"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            en = obj["en"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    }.getOrNull()

    // A wall row, or any row that carries its own address, opens inside the app.
    fun openSurveyRow(row: us.ci.kasb.app.data.SurveyRowDto) {
        error = null
        // Kept so an expired wall address can be replaced with the fresh one for the same row.
        surveyWallRowId = row.id
        if (row.click && row.networkSlug.isNotBlank()) {
            viewModelScope.launch {
                when (val res = api.offerClick(row.networkSlug, row.offerId.ifBlank { row.id })) {
                    is Api.Res.Ok -> {
                        val url = res.value.url
                        if (url.startsWith("https://")) {
                            surveyWallUrl = url
                            go(Screen.SurveyWall)
                        } else error = "offer_unavailable"
                    }
                    is Api.Res.Err ->
                        if (endsSession(res.code)) endSession(res.code)
                        else if (res.status == 403 && res.code == "locked") {
                            // The refusal carries the site's own unlock sentence. Show it rather
                            // than a generic failure.
                            surveyLockNote = lockNoteFrom(res.body)
                            if (surveyLockNote == null) error = "locked"
                        } else error = if (res.status == 409) "offer_unavailable" else res.code
                }
            }
            return
        }
        if (row.wallUrl.startsWith("https://")) {
            surveyWallUrl = row.wallUrl
            go(Screen.SurveyWall)
            return
        }
        // A wall row with no address of its own is the network's wall, and the site's config names
        // it. Same address, same one load.
        val link = config.surveyWall(
            user?.id ?: 0L,
            user?.username.orEmpty(),
            java.util.UUID.randomUUID().toString(),
        )
        if (link != null) {
            surveyWallUrl = link.url
            go(Screen.SurveyWall)
        } else {
            error = "offer_unavailable"
        }
    }

    // The site answers 410 with x-kasb-link: expired once a wall address has aged out. The list the
    // address came from is stale too, so the app reloads it and opens the same row again with the
    // fresh address instead of leaving the person on the site's expiry page.
    fun onWallLinkExpired() {
        if (wallRefreshing) return
        val rowId = surveyWallRowId
        wallRefreshing = true
        viewModelScope.launch {
            when (val res = api.surveysPage(1, SURVEYS_PER_PAGE)) {
                is Api.Res.Ok -> {
                    surveyRows = surveyRowsFrom(res.value.items, res.value.networks)
                    surveyPage = 1
                    surveyHasMore = res.value.hasMore
                    surveyLockNote = res.value.lockNote
                    val fresh = surveyRows.firstOrNull { it.id == rowId && it.wallUrl.startsWith("https://") }
                    if (fresh != null) {
                        surveyWallUrl = fresh.wallUrl
                        wallReloadKey++
                    } else {
                        // The row is gone from the list, so there is nothing to reopen: go back to
                        // the list, which is now current.
                        closeSurveyWall()
                    }
                }
                is Api.Res.Err -> if (endsSession(res.code)) endSession(res.code) else fail(res.code, res.body)
            }
            wallRefreshing = false
        }
    }

    // Dismissing a notice marks it seen by the app and takes it off the screen at once. The site's
    // own seen state is its own business: the app only reports that it showed it.
    fun dismissNotice(notice: us.ci.kasb.app.data.NoticeDto) {
        notices = notices.filterNot { it.id == notice.id }
        viewModelScope.launch { api.markNoticeSeen(notice.id) }
    }

    // Following a notice's link does the same, then opens the site's path as sent, with the same
    // web session every other in-app page uses.
    fun openNotice(notice: us.ci.kasb.app.data.NoticeDto) {
        notices = notices.filterNot { it.id == notice.id }
        val path = notice.link(lang.arabic)
        viewModelScope.launch {
            api.markNoticeSeen(notice.id)
            if (path.isBlank()) return@launch
            val base = config.baseUrl.trim().ifBlank { "https://kasb.us.ci" }.trimEnd('/')
            val res = api.webSession()
            val code = (res as? Api.Res.Ok)?.value?.code.orEmpty()
            noticeLinkUrl = base + (if (path.startsWith("/")) path else "/" + path) + code
            go(Screen.NoticeLink)
        }
    }

    // Opens the game: the server issues the round that a claim is checked against, and states the
    // day's allowance. A payload without a round means there is nothing honest to play for yet.
    fun openGame() {
        go(Screen.Game)
        loadGameToday()
    }

    fun loadGameToday() {
        gameLoading = true
        viewModelScope.launch {
            when (val res = api.gameToday()) {
                is Api.Res.Ok -> {
                    gameRoundId = res.value.roundId
                    gameBoardId = res.value.board?.id.orEmpty()
                    gameDeck = res.value.board?.deck.orEmpty()
                    gameMinSeconds = res.value.board?.minSeconds ?: 0
                    // The shared count when the site sends one; the plain one when it does not.
                    gamePlayedToday = res.value.board?.usedToday ?: res.value.playedToday
                    gameCap = res.value.cap
                    gamePointsToday = res.value.pointsToday
                    gameLastCredit = null
                    gameRefusal = null
                }
                is Api.Res.Err -> if (endsSession(res.code)) endSession(res.code)
            }
            gameLoading = false
        }
    }

    // A finished board is reported with its moves and seconds. The server decides whether it counts
    // and what it pays; the app shows exactly what came back.
    fun claimGame(moves: Int, seconds: Int) {
        val round = gameRoundId
        val board = gameBoardId
        // A shared board is claimed by its own id; a site that deals no boards still takes the round.
        if ((board.isBlank() && round.isBlank()) || gameLoading) return
        gameLoading = true
        viewModelScope.launch {
            val res = api.claimGame(
                us.ci.kasb.app.data.GameClaimRequest(
                    game = "memory",
                    // A shared board is claimed by its id alone; the old path takes the round.
                    roundId = if (board.isBlank()) round else "",
                    boardId = board,
                    result = "won",
                    moves = moves,
                    seconds = seconds,
                ),
            )
            when (res) {
                is Api.Res.Ok -> {
                    gameLastCredit = res.value.credited
                    gameRefusal = res.value.run {
                        (if (lang.arabic) messageAr.ifBlank { message } else message.ifBlank { messageAr })
                            .takeIf { it.isNotBlank() }
                    }
                    gamePlayedToday = res.value.playedToday
                    gameCap = res.value.cap
                    gamePointsToday = res.value.pointsToday
                    if (res.value.credited > 0) sync(force = true)
                    // A new round for the next board, from the server as before.
                    loadGameToday()
                }
                is Api.Res.Err -> if (endsSession(res.code)) endSession(res.code)
                    // A refused claim can be the gate rather than a lost board: the site sends the
                    // same sentence it sends everywhere, so the board screen shows it the same way.
                    else noteGate(res.code, res.body)
            }
            gameLoading = false
        }
    }

    fun chooseSort(sort: String) {
        if (sort == offersSort) return
        offersSort = sort
        sync(force = true)
    }

    fun chooseType(type: String) {
        if (type == offersType) return
        offersType = type
        sync(force = true)
    }

    fun chooseDevice(device: String) {
        if (device == offersDevice) return
        offersDevice = device
        sync(force = true)
    }

    fun chooseLang(next: Lang) {
        lang = next
        prefs.lang = next.code
    }

    fun clearMessages() {
        error = null
        notice = null
    }

    fun setInvite(code: String) {
        pendingInvite = code
        prefs.pendingInvite = code
    }

    fun handleDeepLink(uri: Uri?) {
        if (uri == null) return
        val segment = uri.lastPathSegment ?: return
        if (uri.path?.startsWith("/install") != true) return
        // An invite code is a short alphanumeric token and nothing else. Anything with other
        // characters is ignored rather than stored, so a link cannot stuff a payload into the app.
        // The server validates the code again and ignores an unknown one.
        val cleaned = segment.trim().uppercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        if (cleaned.isEmpty() || cleaned.length > 40) return
        setInvite(cleaned)
    }

    fun signup(
        email: String,
        username: String,
        password: String,
        dob: String,
        country: String,
        phone: String,
        invite: String,
        ageConfirmed: Boolean,
    ) {
        if (!ageConfirmed) {
            error = "agree_required"
            return
        }
        viewModelScope.launch {
            busy = true
            error = null
            val request = SignupRequest(
                email = email.trim(),
                username = username.trim(),
                password = password,
                dob = dob.trim(),
                country = country.trim().uppercase().ifBlank { "EG" },
                phone = phone.trim(),
                invite = invite.trim().uppercase(),
                deviceToken = prefs.deviceToken,
                deviceFp = prefs.deviceFingerprint,
                lang = lang.code,
            )
            when (val result = api.signup(request)) {
                is Api.Res.Ok -> {
                    prefs.pendingInvite = ""
                    pendingInvite = ""
                    screen = Screen.Verify(request.email.lowercase())
                }
                is Api.Res.Err -> fail(result.code, result.body)
            }
            busy = false
        }
    }

    fun verify(code: String) {
        val email = (screen as? Screen.Verify)?.email ?: return
        viewModelScope.launch {
            busy = true
            error = null
            val request = VerifyRequest(email, code.trim(), prefs.deviceToken, prefs.deviceFingerprint)
            when (val result = api.verify(request)) {
                is Api.Res.Ok -> {
                    prefs.token = result.value.token
                    applyMe(result.value.user, result.value.balanceCents, result.value.points)
                    signedIn = true
                    screen = Screen.Dashboard
                    considerGift(result.value.pendingGift)
                    bindPendingReferral()
                    loadAll()
                }
                is Api.Res.Err -> fail(result.code, result.body)
            }
            busy = false
        }
    }

    fun resend() {
        val email = (screen as? Screen.Verify)?.email ?: return
        viewModelScope.launch {
            busy = true
            error = null
            when (val result = api.resend(EmailRequest(email, lang.code))) {
                is Api.Res.Ok -> notice = "resend_done"
                is Api.Res.Err -> fail(result.code, result.body)
            }
            busy = false
        }
    }

    fun login(identifier: String, password: String) {
        viewModelScope.launch {
            busy = true
            error = null
            val request = LoginRequest(identifier.trim(), password, prefs.deviceToken, prefs.deviceFingerprint)
            when (val result = api.login(request)) {
                is Api.Res.Ok -> {
                    prefs.token = result.value.token
                    applyMe(result.value.user, result.value.balanceCents, result.value.points)
                    signedIn = true
                    screen = Screen.Dashboard
                    loadAll()
                }
                is Api.Res.Err -> fail(result.code, result.body)
            }
            busy = false
        }
    }

    fun requestPasswordReset(email: String) {
        if (busy || screen != Screen.Forgot) return
        viewModelScope.launch {
            busy = true
            error = null
            notice = null
            val result = api.forgot(ForgotRequest(email.trim(), lang.code))
            busy = false
            if (screen != Screen.Forgot) return@launch
            when (result) {
                is Api.Res.Ok -> notice = "reset_requested"
                is Api.Res.Err -> fail(result.code, result.body)
            }
        }
    }

    internal suspend fun deleteAccount(password: String): DeleteAccountResult {
        val response = api.deleteAccount(password)
        val ended = response == DeleteAccountResult.Deleted || (response is DeleteAccountResult.Failed &&
            response.reason in setOf("unauthorized", "already_deleted"))
        if (ended) clearAccountAfterDeletion()
        return response
    }

    // Everything this account left on the phone, in one place: the session token and its Keystore
    // key, the WebViews the app keeps warm and all they stored, the image and update caches, and the
    // prefs file apart from the language and whether onboarding was seen.
    private suspend fun clearLocalAccountData() {
        prefs.token = null
        EmbedCache.clear()
        LocalData.clear(getApplication<Application>())
        prefs.wipe()
    }

    private suspend fun clearAccountAfterDeletion() {
        clearLocalAccountData()
        pendingInvite = ""
        signedIn = false
        user = null
        balanceCents = 0
        points = 0
        earnedCents = 0
        earnedPoints = 0
        giftPoints = 0
        ledger = emptyList()
        networks = emptyList()
        withdrawals = emptyList()
        referral = null
        wallUrl = ""
        error = null
        notice = null
        screen = Screen.Login
    }

    fun logout() {
        viewModelScope.launch {
            api.logout()
            clearLocalAccountData()
            signedIn = false
            user = null
            balanceCents = 0
            points = 0
            ledger = emptyList()
            networks = emptyList()
            withdrawals = emptyList()
            referral = null
            screen = Screen.Login
        }
    }

    fun refresh() = sync(force = true)

    // The dashboard slot: the payload's own gate, or the harness override in a debug build.
    // True only when the site's own config carries a surveys tab, so the panel never shows a
    // section the server has switched off.
    fun surveysOffered(): Boolean = config.tabs.any { tab ->
        tab.key == "surveys" || tab.filter?.includeKinds?.contains("surveys") == true
    }

    fun dashboardBannerSlot(): BannerSlot? {
        val override = if (BuildConfig.DEBUG) bannerSlotOverride else null
        return override ?: config.bannerFor("dashboard", "end_of_content")
    }

    // The site's own walls (CPAGrip, Mylead) are pages that need a session the app does not hold, so
    // they are opened with a one-time code inside the app's WebView. A /go/ link, or anything on
    // another host, still goes to the phone's own browser: those need its cookies and its redirects.
    private fun siteWall(url: String): Boolean {
        val parsed = Uri.parse(url)
        if (parsed.host != "kasb.us.ci") return false
        val path = parsed.path.orEmpty().trimEnd('/')
        return path == "/offers/wall" || (path.startsWith("/offers/") && path.endsWith("/wall"))
    }

    private fun openSiteWall(url: String, title: String) {
        wallUrl = ""
        screen = Screen.Wall("site", title)
        viewModelScope.launch {
            when (val res = api.webSession()) {
                is Api.Res.Ok -> {
                    val sep = if (url.contains("?")) "&" else "?"
                    wallUrl = url + sep + "wsc=" + res.value.code
                }
                is Api.Res.Err -> {
                    fail(res.code, res.body)
                    screen = Screen.Offers
                }
            }
        }
    }

    fun openWall(slug: String, title: String, external: Boolean = false, knownUrl: String = "") {
        error = null
        if (external && knownUrl.startsWith("https://") && siteWall(knownUrl)) {
            openSiteWall(knownUrl, title)
            return
        }
        if (external) {
            // The network needs the phone's own browser: it has to follow redirects and set cookies
            // that an in-app frame cannot carry. If the offers list already handed us the URL, use
            // it and make no second call, which removes a failure point for no loss.
            if (knownUrl.startsWith("https://")) {
                if (!openExternally(knownUrl)) error = "no_browser"
                return
            }
            viewModelScope.launch {
                when (val result = api.wall(slug)) {
                    is Api.Res.Ok -> {
                        val url = result.value.wallUrl
                        if (!url.startsWith("https://")) {
                            error = "offer_unavailable"
                        } else if (siteWall(url)) {
                            openSiteWall(url, title)
                        } else if (!openExternally(url)) {
                            error = "no_browser"
                        }
                    }
                    is Api.Res.Err -> fail(result.code, result.body)
                }
            }
            return
        }
        wallUrl = ""
        screen = Screen.Wall(slug, title)
        viewModelScope.launch {
            when (val result = api.wall(slug)) {
                is Api.Res.Ok -> wallUrl = result.value.wallUrl
                is Api.Res.Err -> fail(result.code, result.body)
            }
        }
    }

    private fun openExternally(url: String): Boolean = try {
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        getApplication<Application>().startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }

    // The gate's sentence in the language the app is in. The site sends both, and the app prints one
    // of them rather than writing its own.
    fun gateLine(): String? {
        if (!profileRequired) return null
        val line = if (lang.arabic) gateNoteAr.ifBlank { gateNote } else gateNote.ifBlank { gateNoteAr }
        return line.ifBlank { null }
    }

    private fun applyGate(required: Boolean, note: String, noteAr: String) {
        profileRequired = required
        gateNote = note
        gateNoteAr = noteAr
    }

    // A refusal that is the gate is not an error: it sets the state the screens already know how to
    // draw. Returns true when it was the gate, so the caller can stop before writing an error.
    private fun noteGate(code: String, body: String): Boolean {
        if (code != "profile_required") return false
        val gate = api.gateFrom(body)
        if (gate != null) applyGate(true, gate.first, gate.second) else profileRequired = true
        return true
    }

    // The one way an error reaches a screen: the gate becomes state, anything else becomes an error.
    private fun fail(code: String, body: String = "") {
        if (!noteGate(code, body)) error = code
    }

    fun openDetails() {
        detailsError = null
        error = null
        detailsFrom = screen
        go(Screen.Details)
    }

    // The details step posts the two fields the gate asks for and reads the answer, so the app never
    // assumes the gate cleared: the site says whether it did.
    fun saveDetails(dob: String, country: String) {
        if (busy) return
        detailsError = null
        busy = true
        viewModelScope.launch {
            when (val res = api.patchProfile(dob.trim(), country.trim().uppercase())) {
                is Api.Res.Ok -> {
                    applyMe(res.value.user, res.value.balanceCents, res.value.points, res.value.heldPoints, res.value.heldUntil)
                    applyGate(res.value.profileRequired, res.value.note, res.value.noteAr)
                    val back = detailsFrom ?: Screen.Offers
                    detailsFrom = null
                    screen = back
                    sync(force = true)
                }
                is Api.Res.Err -> detailsError = res.code
            }
            busy = false
        }
    }

    // The site's own code for asking for more than is withdrawable. The screen uses it for an amount
    // above earnings, so the refusal reads the same whether the app or the server caught it.
    fun refuseAmountOverEarnings() {
        error = "amount_over_balance"
    }

    fun requestWithdraw(amountDollars: String, method: String, details: Map<String, String>) {
        val cents = (amountDollars.trim().toDoubleOrNull() ?: 0.0).times(100).roundToLong()
        // The site states a minimum per method. Below it the request is refused here rather than
        // sent to fail, and the number used is the site's, not one the app made up.
        val methodMinimum = config.payoutOption(method)?.minCents ?: 0L
        if (cents <= 0 || cents < methodMinimum) {
            error = "amount_below_minimum"
            return
        }
        viewModelScope.launch {
            busy = true
            error = null
            when (val result = api.requestWithdrawal(WithdrawRequest(cents, method, details))) {
                is Api.Res.Ok -> {
                    lastWithdrawNetCents = result.value.netCents
                    notice = if (result.value.netCents > 0) "withdraw_sent_net" else "withdraw_requested"
                    balanceCents = result.value.balanceCents
                    points = result.value.points
                    (api.withdrawals() as? Api.Res.Ok)?.let { withdrawals = it.value.withdrawals }
                    (api.ledger() as? Api.Res.Ok)?.let { ledger = it.value.entries }
                }
                is Api.Res.Err -> fail(result.code, result.body)
            }
            busy = false
        }
    }

    fun changePassword(current: String, new: String, onDone: () -> Unit) {
        viewModelScope.launch {
            busy = true
            error = null
            when (val result = api.changePassword(PasswordRequest(current, new))) {
                is Api.Res.Ok -> {
                    // A password change ends the session on this device too: the token is dropped,
                    // every other device's token was revoked server side, and the user signs in
                    // again with the new password.
                    prefs.token = null
                    signedIn = false
                    user = null
                    balanceCents = 0
                    points = 0
                    onDone()
                    error = null
                    notice = "password_changed"
                    screen = Screen.Login
                }
                is Api.Res.Err -> fail(result.code, result.body)
            }
            busy = false
        }
    }

    fun updateUsername(next: String, onDone: () -> Unit) {
        viewModelScope.launch {
            busy = true
            error = null
            when (val me = api.me()) {
                is Api.Res.Ok -> {
                    user = me.value.user
                    onDone()
                }
                is Api.Res.Err -> fail(me.code, me.body)
            }
            busy = false
        }
    }

    private suspend fun loadAll(): Boolean {
        var reached = false
        val me = api.me()
        if (me is Api.Res.Err && endsSession(me.code)) {
            endSession(me.code)
            return false
        }
        if (me is Api.Res.Ok) {
            hasPassword = me.value.hasPassword
            applyGate(me.value.profileRequired, me.value.note, me.value.noteAr)
            applyMe(me.value.user, me.value.balanceCents, me.value.points, me.value.heldPoints, me.value.heldUntil)
            // No gift on a launch: the card belongs to the signup flow alone. A pending_gift the
            // site still reports is not shown again here, not after a login and not after a
            // reinstall; the report retry below only tells the site it was already shown.
            reportGiftShown()
            // Which account this phone is on, and the country the server holds for it: a surveys
            // page that shows nothing can be right about a country that has no inventory.
            if (us.ci.kasb.app.BuildConfig.DEBUG) {
                android.util.Log.i(
                    "KasbAccount",
                    "id=${me.value.user.id} country=${me.value.user.country}",
                )
            }
            reached = true
        }
        val balance = api.balance()
        if (balance is Api.Res.Ok) {
            balanceCents = balance.value.balanceCents
            points = balance.value.points
            // No split in the payload means the whole balance is earnings, which is what it was
            // before the site split it.
            earnedCents = balance.value.earnedCents ?: balance.value.balanceCents
            earnedPoints = balance.value.earnedPoints ?: balance.value.points
            giftPoints = balance.value.giftPoints ?: 0
            minWithdrawCents = balance.value.minWithdrawCents
            heldPoints = balance.value.heldPoints
            heldUntil = balance.value.heldUntil
            reached = true
        }
        val noticesRes = api.notices()
        if (noticesRes is Api.Res.Ok) {
            notices = noticesRes.value.notices.filter { it.id > 0L }
            reached = true
        }
        val entries = api.ledger()
        if (entries is Api.Res.Ok) {
            ledger = entries.value.entries
            reached = true
        }
        val offers = api.offers(offersSort, offersType, offersDevice)
        if (offers is Api.Res.Ok) {
            networks = offers.value.networks
            offersKinds = (offersKinds + networks.map { it.kind })
                .filter { it.isNotBlank() }.distinct()
            offersDevices = (offersDevices + networks.flatMap { it.devices })
                .filter { it.isNotBlank() }.distinct()
            reached = true
        }
        val ref = api.referral()
        if (ref is Api.Res.Ok) {
            referral = ref.value
            reached = true
        }
        val wds = api.withdrawals()
        if (wds is Api.Res.Ok) {
            withdrawals = wds.value.withdrawals
            reached = true
        }
        return reached
    }

    // Screenshot runs need every screen filled in without touching a live account. This is the
    // only place sample values enter the app, and it is never called from the normal flow.
    fun applyPreviewState(
        screenToShow: Screen = Screen.Dashboard,
        // Debug only: a sample held credit, so the line that says what the site is holding can be
        // seen in a capture instead of only in an assertion.
        sampleHeldPoints: Long = 0,
        sampleHeldUntil: Long = 0,
    ) {
        // Debug builds only. A release APK carries this function but it does nothing, so sample
        // data can never reach a real user's screen.
        if (!BuildConfig.DEBUG) return
        user = UserDto(
            id = 42,
            email = "sample@example.com",
            username = "sample",
            // An invented date of birth. The one this used to carry was the owner's real birthday.
            dob = "1990-01-01",
            country = "EG",
            // Masked, not a dialable number: this phone reaches the withdraw form and the profile in
            // debug captures, and a filled field in a store screenshot reads as somebody's real number.
            phone = "01xxxxxxxxx",
            referralCode = "SAMPLE01",
            verified = true,
            createdAt = 1797085000,
            avatarUrl = "",
        )
        // A small, obviously-sample account: the numbers here end up in debug captures, and a
        // capture that looks like somebody's real balance is a trap.
        balanceCents = 2550
        points = 25500
        earnedCents = 2500
        earnedPoints = 25000
        giftPoints = 500
        heldPoints = sampleHeldPoints
        heldUntil = sampleHeldUntil
        minWithdrawCents = 2000
        ledger = listOf(
            LedgerEntry(1, "offer_credit", 0, 25000, "Sample offer", 1797085000),
            // The site's referral credit: +1000 points when the invited person's first offer or
            // survey is confirmed, not at their signup. Here so a capture shows the name the site
            // gives it, not the raw type.
            LedgerEntry(2, "referral_credit", 0, 1000, "Sample invite", 1797088000),
            // A withdrawal, so the capture shows that kind named too rather than raw.
            LedgerEntry(3, "withdrawal", -2000, -20000, "Sample withdrawal", 1797092000),
        )
        // The same shape the API returns today: CPX is the only network in the table that is
        // enabled, and it has no wall URL until its publisher review clears, so nothing here is
        // presented as open. AdGem and Lootably are deliberately absent: neither is available.
        // Mirrors what /api/v1/offers returns now: the label is the server's own text and the wall
        // is marked external, so it opens in the phone's browser rather than the in-app frame.
        networks = listOf(
            NetworkDto(
                slug = "offer-1",
                name = "Shopper Survey",
                kind = "surveys",
                available = true,
                wallUrl = "https://kasb.us.ci/",
                external = true,
                rewardCents = 320,
                rewardPoints = 3200,
                bonusPercent = 0.0,
                estMinutes = 8,
                difficulty = "easy",
                devices = listOf("mobile", "desktop"),
                iconUrl = "",
            ),
            // A game offer, in the shape the networks send: the reward the server worked out, and
            // the network's own words for what the offer asks.
            NetworkDto(
                slug = "game-1",
                name = "Tile Match",
                kind = "games",
                available = true,
                wallUrl = "https://kasb.us.ci/",
                external = true,
                rewardCents = 85,
                rewardPoints = 850,
                bonusPercent = 25.0,
                estMinutes = 15,
                difficulty = "medium",
                devices = listOf("mobile"),
                iconUrl = "",
                steps = us.ci.kasb.app.data.Localized(
                    "Install and open the game, then reach level 5.",
                    "ثبّت اللعبة وافتحها، واوصل للمستوى ٥.",
                ),
            ),
            // An app-install offer, so the screenshot shows every kind tag the app can draw.
            NetworkDto(
                slug = "app-1",
                // No published name from the network: the card falls back to what it is.
                name = "",
                kind = "apps",
                available = false,
                wallUrl = "",
                external = true,
                rewardCents = 140,
                rewardPoints = 1400,
                bonusPercent = 0.0,
                estMinutes = 3,
                difficulty = "easy",
                devices = listOf("mobile"),
                iconUrl = "",
            ),
        )
        // No sample requests: a capture that shows a payout history would be showing invented
        // history, and a placeholder address on a store screenshot reads as careless.
        withdrawals = emptyList()
        referral = ReferralResponse(
            code = "SAMPLE01",
            username = "sample",
            link = "https://kasb.us.ci/sample",
            installLink = "https://kasb.us.ci/install/sample",
            invited = 6,
            qualified = 4,
            // No number in these sample sentences on purpose: the figure is the site's to send, and
            // a sample that printed one would read as a real reward.
            how = us.ci.kasb.app.data.ReferralHow(
                ar = us.ci.kasb.app.data.ReferralHowText(
                    invited = "اللي سجلوا بكودك.",
                    confirmed = "أول ما حد فيهم يخلّص عرض أو استبيان وتتأكد الشبكة، بتاخد النقاط.",
                ),
                en = us.ci.kasb.app.data.ReferralHowText(
                    invited = "The people who signed up with your code.",
                    confirmed = "Once one of them finishes an offer or a survey and the network confirms it, the points land in your balance.",
                ),
            ),
        )
        // The kinds and devices the site has shown, so the filter rows are drawn in the shots.
        offersKinds = listOf("surveys", "games", "apps")
        offersDevices = listOf("android", "ios")
        surveys = us.ci.kasb.app.data.SurveysResponse(
            surveys = emptyList(),
            count = 0,
            networks = listOf(
                us.ci.kasb.app.data.SurveyNetworkDto(
                    id = "1", slug = "survey-1", kind = "surveys", available = true, external = true,
                    name = "استبيان ١", nameEn = "Survey 1",
                    wallUrl = "https://kasb.us.ci/go/survey-1", expiresAt = 0,
                ),
            ),
            pointsPerDollar = 1000,
            gate = us.ci.kasb.app.data.SurveyGateDto(enabled = true, unlocked = true, hours = 24),
            note = "surveys_no_feed",
        )
        config = RemoteConfig.from(previewConfig())
        // No sample update card: a capture must not advertise a version that does not exist, and a
        // store screenshot with an update prompt in it is a promise about a build nobody will get.
        optionalUpdate = null
        signedIn = true
        // Nothing may run the real launch path on top of a preview: it would replace the screen.
        previewMode = true
        started = true
        updateGate = UpdateGate.Ready
        screen = screenToShow
    }

    // The site decides whether there is a gift and what it is worth. The card shows once per
    // account: the local record means a report that failed never brings it back.
    private fun considerGift(gift: us.ci.kasb.app.data.PendingGift?) {
        if (gift == null) return
        if (prefs.giftShownFor == giftKey(gift)) return
        pendingGift = gift
    }

    private fun giftKey(gift: us.ci.kasb.app.data.PendingGift): String = "${gift.points}:${gift.usd}"

    // A token from the invite page, held until an account exists.
    fun acceptReferralToken(token: String) {
        val clean = token.trim()
        if (clean.isNotEmpty()) prefs.pendingReferralToken = clean
    }

    // The token is spent once there is an account: bind once, then forget it whatever the answer,
    // because the site treats an unknown or already-used token as a no-op.
    private fun bindPendingReferral() {
        val token = prefs.pendingReferralToken ?: return
        prefs.pendingReferralToken = null
        viewModelScope.launch { api.bindReferral(token) }
    }

    fun dismissGift() {
        val gift = pendingGift ?: return
        pendingGift = null
        prefs.giftShownFor = giftKey(gift)
        prefs.giftReportPending = true
        reportGiftShown()
    }

    // Runs on every launch while a report is outstanding, so a request that failed on a bad
    // connection is not lost and the card is never shown again in the meantime.
    fun reportGiftShown() {
        if (!prefs.giftReportPending || !signedIn) return
        viewModelScope.launch {
            if (api.giftShown() is Api.Res.Ok) prefs.giftReportPending = false
        }
    }

    // Debug builds only: the card with the numbers the site sends him, for a capture.
    fun previewGift() {
        if (!BuildConfig.DEBUG) return
        applyPreviewState(Screen.Dashboard)
        pendingGift = us.ci.kasb.app.data.PendingGift(
            points = 1000,
            usd = "1.00",
            label = us.ci.kasb.app.data.GiftLabel(ar = "هدية تسجيل", en = "Signup gift"),
        )
    }

    // Debug builds only: the surveys screen drawn from a payload the site actually returned, so a
    // capture shows the row shapes rather than a shape invented here. A release build does nothing.
    // Debug builds only: the dashboard with the notices the site sent, so the banner can be looked
    // at in a capture rather than only asserted.
    // Debug builds only: the game screen with the site's own numbers, so the board can be captured
    // without a live round.
    fun previewGame(
        pointsPerBoard: Long = 10,
        cap: Int = 3,
        moveLimit: Int = 10,
        secondsLimit: Int = 75,
    ) {
        if (!BuildConfig.DEBUG) return
        config = config.copy(
            game = us.ci.kasb.app.data.AppGame(
                enabled = true,
                pointsPerBoard = pointsPerBoard,
                dailyCap = cap,
                moveLimit = moveLimit,
                secondsLimit = secondsLimit,
            ),
        )
        gameCap = cap
        gamePlayedToday = 1
        gamePointsToday = pointsPerBoard
        applyPreviewState(Screen.Game)
    }

    fun previewNotices(payload: String) {
        if (!BuildConfig.DEBUG) return
        applyPreviewState(Screen.Dashboard)
        val parsed = runCatching {
            kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                .decodeFromString(us.ci.kasb.app.data.NoticesResponse.serializer(), payload)
        }.getOrNull() ?: return
        notices = parsed.notices
    }

    fun previewSurveys(payload: String) {
        if (!BuildConfig.DEBUG) return
        applyPreviewState(Screen.Surveys)
        val parsed = runCatching {
            kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                .decodeFromString(us.ci.kasb.app.data.SurveyListResponse.serializer(), payload)
        }.getOrNull() ?: return
        surveyRows = surveyRowsFrom(parsed.items, parsed.networks)
        surveyPage = parsed.page
        surveyHasMore = parsed.hasMore
        surveyLockNote = parsed.lockNote
        surveysLoading = false
    }

    // Debug builds only: the survey wall in its frame, with a throwaway key, so a capture can show
    // the network's own page rendering inside the app. It is not a signed-in wall and never claims
    // to be. A release build does nothing here.
    fun previewSurveyWall(apiKey: String = "preview-key") {
        if (!BuildConfig.DEBUG) return
        applyPreviewState(Screen.SurveyWall)
        surveyWallUrl = "https://theoremreach.com/respondent_entry/direct" +
            "?api_key=" + android.net.Uri.encode(apiKey) +
            "&user_id=42&transaction_id=" + java.util.UUID.randomUUID().toString()
    }

    // Debug builds only: shows an embed page on its public URL, with no session and no mint, so a
    // capture can show the site's own page without a real account.
    // A capture run can open the gate without an account. The sentence is the site's own, copied
    // from the response the app reads in production, so a picture cannot claim something the gate
    // does not say.
    private fun previewGate() {
        if (!BuildConfig.DEBUG) return
        profileRequired = true
        gateNote = "Add your date of birth and country to start earning. Offers, surveys and the board stay locked until then."
        gateNoteAr = "ضيف تاريخ ميلادك وبلدك عشان تبدأ تكسب. العروض والاستبيانات واللعبة مقفولة لحد ساعتها."
    }

    fun previewDetails() {
        applyPreviewState(Screen.Details)
        previewGate()
    }

    fun previewGatedOffers() {
        applyPreviewState(Screen.Offers)
        previewGate()
    }

    fun previewEmbed(page: EmbedPage, arabic: Boolean = false) {
        if (!BuildConfig.DEBUG) return
        embedPage = page
        applyPreviewState(Screen.Embed(page))
        embedUrl = embedBase(page, arabic)
    }

    // Debug builds only: a marketing set. A generic account, no phone, no real balance, nothing
    // that points at a person. With withdrawForm the balance sits exactly on the minimum and the
    // window is open, so the fee block can be shown without showing anyone's money.
    fun previewMarketing(withdrawForm: Boolean = false) {
        if (!BuildConfig.DEBUG) return
        applyPreviewState(if (withdrawForm) Screen.Withdraw else Screen.Dashboard)
        user = UserDto(
            id = 0,
            email = "you@example.com",
            username = "kasb",
            dob = "",
            country = "EG",
            phone = "",
            referralCode = "KASB",
            verified = true,
            createdAt = 0,
            avatarUrl = "",
        )
        withdrawals = emptyList()
        ledger = emptyList()
        // No invite code on a marketing capture: the sample one could be mistaken for a real
        // account's, and a store listing has no business printing one.
        referral = null
        if (withdrawForm) {
            config = us.ci.kasb.app.data.RemoteConfig.from(previewConfig(windowOpen = true))
            // Above the $20 minimum, so the capture shows a withdrawal that can actually be sent,
            // and with a gift line beside it so no capture ever shows a single balance again.
            balanceCents = 2550
            points = 25500
            earnedCents = 2500
            earnedPoints = 25000
            giftPoints = 500
        } else {
            balanceCents = 0
            points = 0
            earnedCents = 0
            earnedPoints = 0
            giftPoints = 0
        }
    }

    // Debug builds only: the withdraw form with the window open, so the fee and what actually
    // arrives can be seen. The live window is shut until the 25th, which is why the ordinary
    // withdraw capture shows the locked state instead.
    fun previewWithdrawOpen() {
        if (!BuildConfig.DEBUG) return
        applyPreviewState(Screen.Withdraw)
        config = us.ci.kasb.app.data.RemoteConfig.from(previewConfig(windowOpen = true))
        balanceCents = 2550
        points = 25500
        earnedCents = 2500
        earnedPoints = 25000
        giftPoints = 500
    }

    // Debug builds only: the partners screen with the list the site serves today.
    fun previewPartners() {
        if (!BuildConfig.DEBUG) return
        partnersPage = us.ci.kasb.app.data.PartnersResponse(
            page = us.ci.kasb.app.data.PartnersPage(
                title = us.ci.kasb.app.data.Localized("Partners", "الشركاء"),
                subtitle = us.ci.kasb.app.data.Localized(
                    "The networks that have approved Kasb and actually pay out. This list updates itself as each new network goes live.",
                    "الشبكات اللي اتقبلت كسب وبتدفع فعلًا. القائمة بتتحدّث لوحدها مع كل شبكة جديدة.",
                ),
            ),
            count = 1,
            partners = listOf(
                us.ci.kasb.app.data.PartnerDto(
                    slug = "moonetix",
                    name = "Moonetix",
                    kind = "offerwall",
                    initial = "M",
                    kindLabel = us.ci.kasb.app.data.Localized("Offers", "عروض"),
                    description = us.ci.kasb.app.data.Localized("Offers", "عروض"),
                    logoUrl = "https://kasb.us.ci/static/net/moonetix.png",
                    available = true,
                ),
            ),
        )
        applyPreviewState(Screen.Partners)
    }

    // Debug builds only: lets the screenshot harness show the games tab with nothing in it.
    fun previewNoNetworks() {
        if (!BuildConfig.DEBUG) return
        networks = emptyList()
    }

    // The shape the live /api/v1/config returns today, used only for debug screenshots.
    private fun previewConfig(windowOpen: Boolean = false): ConfigResponse = ConfigResponse(
        pointsPerDollar = 1000,
        minWithdrawCents = 2000,
        // The site charges a flat dollar per withdrawal; the config field for it is not served yet,
        // so this sample is what the screen will draw once it is.
        withdrawFeeCents = 100,
        // The window as the site has it today: on, closed, opening on the 25th.
        withdrawWindow = us.ci.kasb.app.data.WithdrawWindowDto(
            on = true, open = windowOpen, start = 25, end = 30,
            nextOpen = "2026-12-25", nextLabel = "25 December 2026",
        ),
        // Mirrors /api/v1/config today: one method, because PayPal and bank transfer cannot pay.
        // A capture that shows three choices is the overpromise that got a listing rejected.
        payoutMethods = listOf(
            us.ci.kasb.app.data.PayoutMethodDto("vodafone_cash", 2000, 0.0, 100),
        ),
        app = us.ci.kasb.app.data.AppConfig(
            configVersion = 2,
            // Mirrors what /api/v1/config serves today: two tabs, Games with surveys excluded and
            // Surveys carrying only surveys, word for word from the site. A capture must not show a
            // section the app does not have, and must not describe one the site words differently.
            tabs = listOf(
                us.ci.kasb.app.data.AppTab(
                    key = "offers", type = "networks",
                    filter = us.ci.kasb.app.data.TabFilter(excludeKinds = listOf("surveys")),
                    label = us.ci.kasb.app.data.Localized("Games", "الألعاب"),
                    title = us.ci.kasb.app.data.Localized("Games", "الألعاب"),
                    subtitle = us.ci.kasb.app.data.Localized("Offers from the networks Kasb works with. Each one opens its own page inside the app.", "عروض من الشبكات اللي كسب بيشتغل معاها. كل عرض بيفتح صفحته جوه التطبيق."),
                    empty = us.ci.kasb.app.data.Localized("Nothing open right now. Check back soon.", "مفيش حاجة متاحة دلوقتي. جرّب تاني بعدين."),
                ),
                us.ci.kasb.app.data.AppTab(
                    key = "surveys", type = "networks",
                    filter = us.ci.kasb.app.data.TabFilter(includeKinds = listOf("surveys")),
                    label = us.ci.kasb.app.data.Localized("Surveys", "استبيانات"),
                    title = us.ci.kasb.app.data.Localized("Surveys", "استبيانات"),
                    subtitle = us.ci.kasb.app.data.Localized("Paid surveys. Finish one and the points land in your balance.", "استبيانات مدفوعة. لما تخلص واحد، النقاط تنزل في رصيدك."),
                    empty = us.ci.kasb.app.data.Localized("No survey is open right now. Check back soon.", "مفيش استبيان متاح دلوقتي. جرّب تاني بعدين."),
                ),
            ),
            payoutMethods = listOf(
                us.ci.kasb.app.data.AppPayoutMethod("vodafone_cash", us.ci.kasb.app.data.Localized("Vodafone Cash", "فودافون كاش")),
            ),
            labels = mapOf(
                "unavailable" to us.ci.kasb.app.data.Localized("Not available yet", "مش متاح دلوقتي"),
                "open" to us.ci.kasb.app.data.Localized("Open", "افتح"),
            ),
            // Mirrors the game object the site serves now: switched on, memory board, the same award
            // and the same limits. The Play tile only exists when this is here, so a capture without
            // it would show a home screen the real config never produces.
            game = us.ci.kasb.app.data.AppGame(
                enabled = true,
                pointsPerBoard = 10,
                dailyCap = 3,
                moveLimit = 10,
                secondsLimit = 75,
            ),
            ads = us.ci.kasb.app.data.AppAds(
                enabled = true,
                path = "/ads",
                label = us.ci.kasb.app.data.Localized("Ads", "إعلانات"),
                title = us.ci.kasb.app.data.Localized("Ads", "إعلانات"),
                subtitle = us.ci.kasb.app.data.Localized(
                    "Open an ad here whenever you want to. It is your choice, and it is separate from earning points.",
                    "افتح إعلان من هنا وقت ما تحب. الموضوع اختياري، ومنفصل عن كسب النقاط.",
                ),
                cta = us.ci.kasb.app.data.Localized("Open an ad", "افتح إعلان"),
                empty = us.ci.kasb.app.data.Localized("No ad is available right now.", "مفيش إعلان متاح دلوقتي."),
                reward = us.ci.kasb.app.data.AppAdReward(
                    enabled = false,
                    points = 0,
                    note = us.ci.kasb.app.data.Localized(
                        "Opening an ad does not earn points.",
                        "فتح الإعلان مش بيضيف نقاط.",
                    ),
                ),
                // Fixture only: the live payload carries enabled=false today.
                banner = us.ci.kasb.app.data.AppAdBanner(
                    enabled = true,
                    screens = listOf("learn", "article", "faq", "ads", "terms", "privacy"),
                    placements = listOf(
                        us.ci.kasb.app.data.AdPlacement("learn", "end_of_content"),
                        us.ci.kasb.app.data.AdPlacement("article", "after_paragraph_3"),
                        us.ci.kasb.app.data.AdPlacement("article", "end_of_content"),
                        us.ci.kasb.app.data.AdPlacement("faq", "end_of_content"),
                        us.ci.kasb.app.data.AdPlacement("ads", "end_of_content"),
                        us.ci.kasb.app.data.AdPlacement("terms", "end_of_content"),
                        us.ci.kasb.app.data.AdPlacement("privacy", "end_of_content"),
                    ),
                    url = "/ad-slot",
                    widthDp = 300,
                    heightDp = 250,
                    reserveHeightDp = 270,
                    neverOn = listOf("login", "signup", "verify", "forgot", "reset", "withdraw", "offers", "wall", "admin"),
                ),
            ),
        ),
        baseUrl = "https://kasb.us.ci",
    )

    private companion object {
        // Navigation between screens must not turn into a request storm.
        const val MIN_SYNC_GAP_MS = 10_000L
    }

    private fun applyMe(fresh: UserDto, cents: Long, pts: Long, held: Long? = null, until: Long? = null) {
        user = fresh
        balanceCents = cents
        points = pts
        // A response that does not carry the held fields leaves what the app already knows alone.
        if (held != null) heldPoints = held
        if (until != null) heldUntil = until
    }
}
