package us.ci.kasb.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import us.ci.kasb.app.data.AccountSnapshot
import us.ci.kasb.app.data.Api
import us.ci.kasb.app.data.EmailRequest
import us.ci.kasb.app.data.LedgerEntry
import us.ci.kasb.app.data.LoginRequest
import us.ci.kasb.app.data.NetworkDto
import us.ci.kasb.app.data.ForgotRequest
import us.ci.kasb.app.data.PasswordRequest
import us.ci.kasb.app.data.Prefs
import us.ci.kasb.app.data.ReferralResponse
import us.ci.kasb.app.data.SignupRequest
import us.ci.kasb.app.data.UserDto
import us.ci.kasb.app.data.VerifyRequest
import us.ci.kasb.app.data.WithdrawRequest
import us.ci.kasb.app.data.WithdrawalDto
import us.ci.kasb.app.ui.Lang
import kotlin.math.roundToLong

sealed class Screen {
    data object Splash : Screen()
    data object Onboarding : Screen()
    data object Login : Screen()
    data object Signup : Screen()
    data class Verify(val email: String) : Screen()
    data object Dashboard : Screen()
    data object Offers : Screen()
    data class Wall(val slug: String, val title: String) : Screen()
    data object Withdraw : Screen()
    data object Referral : Screen()
    data object Profile : Screen()
    data object Settings : Screen()
    data object Ledger : Screen()
    data object Learn : Screen()
    data class Article(val slug: String) : Screen()
    data object Faq : Screen()
    data object Forgot : Screen()
    data object Reconnect : Screen()
    data class Legal(val kind: String) : Screen()
}

class AppViewModel internal constructor(app: Application, apiBase: String) : AndroidViewModel(app) {
    constructor(app: Application) : this(app, BuildConfig.API_BASE)
    private val prefs = Prefs(app)
    private val api = Api(apiBase, prefs)

    var lang by mutableStateOf(Lang.from(prefs.lang)); private set
    var screen by mutableStateOf<Screen>(Screen.Splash); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var notice by mutableStateOf<String?>(null); private set
    var user by mutableStateOf<UserDto?>(null); private set
    var balanceCents by mutableStateOf(0L); private set
    var points by mutableStateOf(0L); private set
    var minWithdrawCents by mutableStateOf(1500L); private set
    var ledger by mutableStateOf<List<LedgerEntry>>(emptyList()); private set
    var networks by mutableStateOf<List<NetworkDto>>(emptyList()); private set
    var withdrawals by mutableStateOf<List<WithdrawalDto>>(emptyList()); private set
    var referral by mutableStateOf<ReferralResponse?>(null); private set
    var wallUrl by mutableStateOf(""); private set
    var pendingInvite by mutableStateOf(prefs.pendingInvite); private set
    var signedIn by mutableStateOf(false); private set
    var snapshot by mutableStateOf<AccountSnapshot?>(null); private set
    var updateTag by mutableStateOf(""); private set
    var updateUrl by mutableStateOf(""); private set

    fun start() {
        checkForUpdate()
        viewModelScope.launch {
            delay(700)
            if (prefs.token != null) {
                when (val me = api.me()) {
                    is Api.Res.Ok -> {
                        applyMe(me.value.user, me.value.balanceCents, me.value.points)
                        signedIn = true
                        screen = Screen.Dashboard
                        loadAll()
                    }
                    is Api.Res.Err -> {
                        if (me.status == 401) {
                            prefs.token = null
                            snapshot = null
                            screen = Screen.Login
                        } else {
                            snapshot = prefs.readSnapshot()
                            screen = Screen.Reconnect
                        }
                    }
                }
            } else {
                screen = if (prefs.onboarded) Screen.Login else Screen.Onboarding
                val cfg = api.config()
                if (cfg is Api.Res.Ok) minWithdrawCents = cfg.value.minWithdrawCents
            }
        }
    }

    // The update check compares dotted numeric versions, not strings: "1.10.0" beats "1.9.0", a
    // leading "v" is ignored, and anything unparseable counts as zero. It offers an update only
    // when the release is newer, carries an APK asset, is not a prerelease, and has not already
    // been offered for this same tag on this install. A failed check is silent, so no loop.
    fun checkForUpdate() {
        viewModelScope.launch {
            val result = api.latestRelease()
            if (result !is Api.Res.Ok) return@launch
            val release = result.value
            if (release.prerelease) return@launch
            val apk = release.assets.firstOrNull { it.name.endsWith(".apk") } ?: return@launch
            val remote = versionCode(release.tagName)
            val installed = versionCode(BuildConfig.VERSION_NAME)
            if (remote <= installed) return@launch
            if (prefs.lastUpdatePrompt == release.tagName) return@launch
            prefs.lastUpdatePrompt = release.tagName
            updateTag = release.tagName
            updateUrl = apk.downloadUrl.ifBlank { release.htmlUrl }
        }
    }

    private fun versionCode(version: String): Int {
        val parts = version.trim().removePrefix("v").split(".", "-", "+", " ")
        var code = 0
        for (i in 0..2) {
            val piece = parts.getOrNull(i)?.takeWhile { it.isDigit() } ?: ""
            val number = piece.toIntOrNull() ?: 0
            code = code * 1000 + number.coerceIn(0, 999)
        }
        return code
    }

    fun retrySession() {
        if (busy || screen != Screen.Reconnect) return
        viewModelScope.launch {
            busy = true
            val token = prefs.token
            when (val me = api.me()) {
                is Api.Res.Ok -> {
                    if (screen != Screen.Reconnect || token != prefs.token) return@launch
                    applyMe(me.value.user, me.value.balanceCents, me.value.points)
                    signedIn = true
                    screen = Screen.Dashboard
                    loadAll()
                }
                is Api.Res.Err -> if (me.status == 401 && screen == Screen.Reconnect && token == prefs.token) {
                    prefs.token = null
                    snapshot = null
                    screen = Screen.Login
                }
            }
            busy = false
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
    }

    fun back() {
        error = null
        notice = null
        if (screen != Screen.Reconnect) screen = if (signedIn) Screen.Dashboard else Screen.Login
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
                is Api.Res.Err -> error = result.code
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
                    loadAll()
                }
                is Api.Res.Err -> error = result.code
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
                is Api.Res.Err -> error = result.code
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
                is Api.Res.Err -> error = result.code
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
                is Api.Res.Err -> error = result.code
            }
        }
    }

    fun logout() {
        val token = prefs.token
        prefs.token = null
        snapshot = null
        signedIn = false
        user = null
        balanceCents = 0
        points = 0
        ledger = emptyList()
        networks = emptyList()
        withdrawals = emptyList()
        referral = null
        busy = false
        screen = Screen.Login
        if (token != null) viewModelScope.launch { api.logout(token) }
    }

    fun refresh() {
        viewModelScope.launch {
            busy = true
            loadAll()
            busy = false
        }
    }

    fun openWall(slug: String, title: String) {
        wallUrl = ""
        error = null
        screen = Screen.Wall(slug, title)
        viewModelScope.launch {
            when (val result = api.wall(slug)) {
                is Api.Res.Ok -> wallUrl = result.value.wallUrl
                is Api.Res.Err -> error = result.code
            }
        }
    }

    fun requestWithdraw(amountDollars: String, method: String, details: Map<String, String>) {
        val cents = (amountDollars.trim().toDoubleOrNull() ?: 0.0).times(100).roundToLong()
        if (cents <= 0) {
            error = "amount_below_minimum"
            return
        }
        viewModelScope.launch {
            busy = true
            error = null
            when (val result = api.requestWithdrawal(WithdrawRequest(cents, method, details))) {
                is Api.Res.Ok -> {
                    notice = "withdraw_requested"
                    balanceCents = result.value.balanceCents
                    points = result.value.points
                    (api.withdrawals() as? Api.Res.Ok)?.let { withdrawals = it.value.withdrawals }
                    (api.ledger() as? Api.Res.Ok)?.let { ledger = it.value.entries }
                }
                is Api.Res.Err -> error = result.code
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
                    snapshot = null
                    signedIn = false
                    user = null
                    balanceCents = 0
                    points = 0
                    onDone()
                    error = null
                    notice = "password_changed"
                    screen = Screen.Login
                }
                is Api.Res.Err -> error = result.code
            }
            busy = false
        }
    }

    fun updateUsername(next: String, onDone: () -> Unit) {
        viewModelScope.launch {
            busy = true
            error = null
            when (val me = api.updateUsername(next.trim())) {
                is Api.Res.Ok -> {
                    user = me.value.user
                    referral = null
                    val fresh = api.referral()
                    if (fresh is Api.Res.Ok) referral = fresh.value
                    onDone()
                }
                is Api.Res.Err -> error = me.code
            }
            busy = false
        }
    }

    private suspend fun loadAll() {
        val token = prefs.token ?: return
        val me = api.me()
        if (token != prefs.token || !signedIn) return
        if (me is Api.Res.Err) {
            if (me.status == 401) logout()
            else error = me.code
            return
        }
        if (me is Api.Res.Ok) applyMe(me.value.user, me.value.balanceCents, me.value.points)
        coroutineScope {
            val a = async { api.balance() }
            val b = async { api.ledger() }
            val c = async { api.offers() }
            val d = async { api.referral() }
            val e = async { api.withdrawals() }
            val balance = a.await()
            val entries = b.await()
            if (token != prefs.token || !signedIn) return@coroutineScope
            if (balance is Api.Res.Ok) {
                balanceCents = balance.value.balanceCents
                points = balance.value.points
                minWithdrawCents = balance.value.minWithdrawCents
            }
            if (entries is Api.Res.Ok) ledger = entries.value.entries
            if (balance is Api.Res.Ok && entries is Api.Res.Ok && user != null) {
                prefs.cacheSnapshot(balance.value.balanceCents, entries.value.entries)
                snapshot = prefs.readSnapshot()
            } else {
                error = "network"
            }
            val offers = c.await()
            val ref = d.await()
            val wds = e.await()
            if (token != prefs.token || !signedIn) return@coroutineScope
            if (offers is Api.Res.Ok) networks = offers.value.networks
            if (ref is Api.Res.Ok) referral = ref.value
            if (wds is Api.Res.Ok) withdrawals = wds.value.withdrawals
        }
    }

    // Screenshot runs need every screen filled in without touching a live account. This is the
    // only place sample values enter the app, and it is never called from the normal flow.
    fun applyPreviewState(screenToShow: Screen = Screen.Dashboard) {
        // Debug builds only. A release APK carries this function but it does nothing, so sample
        // data can never reach a real user's screen.
        if (!BuildConfig.DEBUG) return
        user = UserDto(
            id = 42,
            email = "waleed@example.com",
            username = "waleed",
            dob = "1998-06-04",
            country = "EG",
            phone = "01012345678",
            referralCode = "K7Q2M9XZ",
            verified = true,
            createdAt = 1797085000,
            avatarUrl = "",
        )
        balanceCents = 1840
        points = 18400
        minWithdrawCents = 1500
        ledger = listOf(
            LedgerEntry(1, "offer_credit", 320, 3200, "CPX Research", 1797085000),
            LedgerEntry(2, "offer_credit", 150, 1500, "AdGem", 1797070000),
            LedgerEntry(3, "withdrawal_hold", -1500, -15000, "paypal", 1797060000),
        )
        // The same shape the API returns today: CPX is the only network in the table that is
        // enabled, and it has no wall URL until its publisher review clears, so nothing here is
        // presented as open. AdGem and Lootably are deliberately absent: neither is available.
        networks = listOf(
            NetworkDto("cpx", "CPX Research", "surveys", false, ""),
        )
        withdrawals = listOf(
            WithdrawalDto(1, 1500, 15000, "paypal", "PayPal waleed@example.com", "pending", "", 1797060000, 0),
        )
        referral = ReferralResponse(
            code = "K7Q2M9XZ",
            username = "waleed",
            link = "https://kasb.us.ci/waleed",
            installLink = "https://kasb.us.ci/install/waleed",
            invited = 6,
            qualified = 4,
        )
        signedIn = true
        screen = screenToShow
    }

    private fun applyMe(fresh: UserDto, cents: Long, pts: Long) {
        user = fresh
        balanceCents = cents
        points = pts
    }
}
