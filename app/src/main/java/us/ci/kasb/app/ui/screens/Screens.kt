package us.ci.kasb.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.EmbedPage
import us.ci.kasb.app.OFFERS_SORT_HIGHEST
import us.ci.kasb.app.OFFERS_SORT_NEWEST
import us.ci.kasb.app.OFFERS_SORT_RECOMMENDED
import us.ci.kasb.app.Screen
import us.ci.kasb.app.data.LedgerEntry
import kotlin.math.roundToLong
import us.ci.kasb.app.data.NetworkDto
import us.ci.kasb.app.data.PartnerDto
import us.ci.kasb.app.data.WithdrawalDto
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.AppUserAgent
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbField
import us.ci.kasb.app.ui.KasbMark
import us.ci.kasb.app.ui.KasbScaffold
import us.ci.kasb.app.ui.KeyValue
import us.ci.kasb.app.ui.LocalArabic
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.AdBanner
import us.ci.kasb.app.ui.NoticeNote
import us.ci.kasb.app.ui.Str
import us.ci.kasb.app.ui.Panel
import us.ci.kasb.app.ui.PrimaryButton
import us.ci.kasb.app.ui.QrImage
import us.ci.kasb.app.ui.SectionTitle
import us.ci.kasb.app.ui.Tile
import us.ci.kasb.app.ui.errorFor
import us.ci.kasb.app.ui.formatDate
import us.ci.kasb.app.ui.money
import us.ci.kasb.app.ui.pointsText
import us.ci.kasb.app.ads.DashboardBanner

@Composable
private fun Messages(vm: AppViewModel) {
    val s = LocalStr.current
    val err = vm.error
    val note = vm.notice
    if (err != null) {
        ErrorNote(if (err == "resend_done") s.resendDone else s.errorFor(err))
        Spacer(Modifier.height(10.dp))
    }
    if (note != null) {
        NoticeNote(
            when (note) {
                "withdraw_requested" -> s.withdrawSent
                // The figure he actually receives, never the fee.
                "withdraw_sent_net" -> s.withdrawSentNet.replace("{amount}", money(vm.lastWithdrawNetCents))
                "password_changed" -> s.passwordChanged
                else -> s.resendDone
            },
        )
        Spacer(Modifier.height(10.dp))
    }
}

// The site's earning gate, drawn the same way on every screen that earns: one sentence in the
// reader's language, and one button that opens the details step. The sentence is the site's; the app
// never explains the gate in its own words.
@Composable
fun GateNotice(vm: AppViewModel) {
    val s = LocalStr.current
    val line = vm.gateLine() ?: return
    Column(Modifier.fillMaxWidth()) {
        NoticeNote(line.ifBlank { s.confirmAgeSub })
        Spacer(Modifier.height(10.dp))
        PrimaryButton(s.addDetails, { vm.openDetails() })
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
fun SplashScreen() {
    val s = LocalStr.current
    Column(
        Modifier.fillMaxSize().background(Kasb.Ink),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        KasbMark(76.dp)
        Spacer(Modifier.height(20.dp))
        Text("Kasb", style = MaterialTheme.typography.displayMedium, color = Kasb.Text)
        Spacer(Modifier.height(8.dp))
        Text(s.tagline, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(30.dp))
        CircularProgressIndicator(color = Kasb.Violet, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun OnboardingScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val titles = listOf(s.onboardTitle1, s.onboardTitle2, s.onboardTitle3)
    val bodies = listOf(s.onboardBody1, s.onboardBody2, s.onboardBody3)
    val accents = listOf(Kasb.Violet, Kasb.Good, Kasb.Warn)
    var index by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Kasb.Ink).padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                s.skip,
                style = MaterialTheme.typography.bodyMedium,
                color = Kasb.Muted,
                modifier = Modifier.clickable { vm.finishOnboarding() }.padding(8.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(120.dp).clip(CircleShape).background(accents[index]),
            contentAlignment = Alignment.Center,
        ) { KasbMark(64.dp) }
        Spacer(Modifier.height(28.dp))
        Text(titles[index], style = MaterialTheme.typography.displayMedium, color = Kasb.Text)
        Spacer(Modifier.height(12.dp))
        Text(bodies[index], style = MaterialTheme.typography.bodyLarge, color = Kasb.Muted)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            titles.indices.forEach { i ->
                Box(
                    Modifier.padding(4.dp).height(8.dp).width(if (i == index) 22.dp else 8.dp)
                        .clip(CircleShape).background(if (i == index) Kasb.Text else Kasb.Line),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        if (index < titles.lastIndex) {
            PrimaryButton(s.next, { index += 1 })
            Spacer(Modifier.height(10.dp))
            GhostButton(s.getStarted, { vm.finishOnboarding() })
        } else {
            PrimaryButton(s.getStarted, { vm.finishOnboarding() })
        }
    }
}

@Composable
fun LoginScreen(vm: AppViewModel) {
    val s = LocalStr.current
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    KasbScaffold(title = s.loginTitle, subtitle = s.loginSub) {
        Spacer(Modifier.height(10.dp))
        KasbMark(56.dp)
        Spacer(Modifier.height(18.dp))
        Messages(vm)
        KasbField(s.email, identifier, { identifier = it }, keyboard = KeyboardType.Email)
        Spacer(Modifier.height(14.dp))
        KasbField(s.password, password, { password = it }, password = true, imeAction = androidx.compose.ui.text.input.ImeAction.Done)
        Spacer(Modifier.height(22.dp))
        PrimaryButton(s.signIn, { vm.login(identifier, password) }, busy = vm.busy)
        Spacer(Modifier.height(8.dp))
        GhostButton(s.forgotPassword, { vm.go(Screen.Forgot) })
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text(s.noAccount, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
            Spacer(Modifier.width(6.dp))
            Text(
                s.signUp,
                style = MaterialTheme.typography.bodyMedium,
                color = Kasb.Text,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { vm.go(Screen.Signup) },
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text(
                if (LocalStr.current === us.ci.kasb.app.ui.StrAr) "English" else "العربية",
                style = MaterialTheme.typography.bodyMedium,
                color = Kasb.Muted,
                modifier = Modifier.clickable {
                    vm.chooseLang(if (vm.lang.arabic) us.ci.kasb.app.ui.Lang.EN else us.ci.kasb.app.ui.Lang.AR)
                }.padding(8.dp),
            )
        }
    }
}

@Composable
fun SignupScreen(vm: AppViewModel) {
    val s = LocalStr.current
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var dob by rememberSaveable { mutableStateOf("") }
    var country by remember { mutableStateOf("EG") }
    var phone by remember { mutableStateOf("") }
    var invite by remember { mutableStateOf(vm.pendingInvite) }
    var ageOk by remember { mutableStateOf(false) }
    KasbScaffold(title = s.signupTitle, subtitle = s.signupSub, onBack = { vm.go(Screen.Login) }) {
        Spacer(Modifier.height(8.dp))
        Messages(vm)
        KasbField(s.email, email, { email = it }, keyboard = KeyboardType.Email)
        Spacer(Modifier.height(14.dp))
        KasbField(s.username, username, { username = it })
        Spacer(Modifier.height(14.dp))
        KasbField(s.password, password, { password = it }, password = true, hint = s.passwordHint)
        Spacer(Modifier.height(14.dp))
        BirthDateField(dob, { dob = it }, arabic = s === us.ci.kasb.app.ui.StrAr)
        Spacer(Modifier.height(14.dp))
        KasbField(s.country, country, { country = it })
        Spacer(Modifier.height(14.dp))
        KasbField(s.phone, phone, { phone = it }, keyboard = KeyboardType.Phone, placeholder = s.phoneHint)
        Spacer(Modifier.height(14.dp))
        // With a token from an invite link there is nothing to type: the code is applied when the
        // account is created, so the field stays away entirely.
        if (!vm.hasPendingReferral) {
            KasbField(s.inviteCode + " (" + s.optional + ")", invite, { invite = it })
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = ageOk, onCheckedChange = { ageOk = it })
            Text(s.ageConfirm, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        }
        Spacer(Modifier.height(18.dp))
        PrimaryButton(s.signUp, { vm.signup(email, username, password, dob, country, phone, invite, ageOk) }, enabled = dob.isNotBlank(), busy = vm.busy)
        Spacer(Modifier.height(10.dp))
        // The two links open the site's own pages inside the app, in the language the app is in,
        // so the app and the site cannot drift apart on what a person agreed to.
        val legal = buildAnnotatedString {
            append(s.legalLead)
            pushStringAnnotation("legal", "terms")
            // Colour, not an underline: at this size an underline in Arabic cuts through the
            // glyphs and reads as a strikethrough.
            withStyle(SpanStyle(color = Kasb.Text, fontWeight = FontWeight.Bold)) {
                append(s.termsOfService)
            }
            pop()
            append(s.legalAnd)
            pushStringAnnotation("legal", "privacy")
            withStyle(SpanStyle(color = Kasb.Text, fontWeight = FontWeight.Bold)) {
                append(s.privacyPolicy)
            }
            pop()
            append(s.legalEnd)
        }
        ClickableText(
            text = legal,
            modifier = Modifier.fillMaxWidth().testTag("signup_legal"),
            style = MaterialTheme.typography.bodySmall.copy(color = Kasb.Muted, textAlign = TextAlign.Center),
            onClick = { offset ->
                val hit = legal.getStringAnnotations("legal", offset, offset).firstOrNull()
                if (hit?.item == "terms") vm.openTerms() else if (hit?.item == "privacy") vm.openPrivacy()
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text(s.haveAccount, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
            Spacer(Modifier.width(6.dp))
            Text(
                s.signIn,
                style = MaterialTheme.typography.bodyMedium,
                color = Kasb.Text,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("signup_signin").clickable { vm.go(Screen.Login) },
            )
        }
    }
}

@Composable
fun VerifyScreen(vm: AppViewModel, email: String) {
    val s = LocalStr.current
    var code by remember { mutableStateOf("") }
    KasbScaffold(title = s.verifyTitle, onBack = { vm.go(Screen.Login) }) {
        Spacer(Modifier.height(8.dp))
        Messages(vm)
        Text(s.verifySubPrefix + " " + email, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        Spacer(Modifier.height(18.dp))
        KasbField(s.code, code, { code = it }, keyboard = KeyboardType.Number, imeAction = androidx.compose.ui.text.input.ImeAction.Done)
        Spacer(Modifier.height(20.dp))
        PrimaryButton(s.verify, { vm.verify(code) }, busy = vm.busy)
        Spacer(Modifier.height(10.dp))
        GhostButton(s.resend, { vm.resend() })
    }
}

// The history names each kind of entry instead of printing the server's raw type. The two names the
// site states itself are offer credit and the referral credit (Invite reward / مكافأة دعوة); the rest
// are the app's own plain words for the same rows. A type the app has not been taught keeps its raw
// reading rather than being guessed at.
private fun ledgerLabel(type: String, arabic: Boolean): String = when (type) {
    "offer_credit" -> if (arabic) "مكافأة عرض" else "Offer reward"
    "survey_credit" -> if (arabic) "مكافأة استبيان" else "Survey reward"
    "game_credit" -> if (arabic) "مكافأة لعبة" else "Game reward"
    "referral_credit" -> if (arabic) "مكافأة دعوة" else "Invite reward"
    "withdrawal" -> if (arabic) "سحب" else "Withdrawal"
    "withdrawal_reversal" -> if (arabic) "إرجاع سحب" else "Withdrawal returned"
    "hold" -> if (arabic) "نقاط معلقة" else "Points on hold"
    "hold_release" -> if (arabic) "تحرير نقاط" else "Points released"
    "bonus" -> if (arabic) "مكافأة إضافية" else "Bonus"
    "adjustment" -> if (arabic) "تسوية" else "Adjustment"
    else -> type.replace('_', ' ')
}

@Composable
private fun LedgerLine(entry: LedgerEntry) {
    val arabic = LocalArabic.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                ledgerLabel(entry.type, arabic),
                style = MaterialTheme.typography.bodyMedium,
                color = Kasb.Text,
            )
            Text(formatDate(entry.createdAt), style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        }
        // The server sends the entry's own points. Falling back to the cents keeps an older
        // payload readable instead of showing zero.
        val entryPoints = if (entry.points != 0L) entry.points else entry.amountCents * 10
        Text(
            (if (entryPoints >= 0) "+" else "") + pointsValue(entryPoints) + " ",
            style = MaterialTheme.typography.bodyMedium,
            color = if (entry.amountCents >= 0) Kasb.Good else Kasb.Bad,
            fontWeight = FontWeight.Bold,
        )
    }
}

// One tile on the home panel. Held in a list so the layout cannot put two tiles in the same place.
private class HomeTile(
    val title: String,
    val subtitle: String,
    val colors: List<Color>,
    val onClick: () -> Unit,
    val onPress: (() -> Unit)? = null,
)

@Composable
fun DashboardScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val context = LocalContext.current
    KasbScaffold(
        title = "Kasb",
        subtitle = s.tagline,
        branded = true,
        onRefresh = { vm.sync(force = true) },
        refreshing = vm.syncing,
        actions = {
            IconButton(onClick = { vm.go(Screen.Settings) }) {
                Icon(Icons.Filled.Settings, contentDescription = s.settings, tint = Kasb.Text)
            }
        },
    ) {
        OptionalUpdateCard(vm)
        val now = System.currentTimeMillis() / 1000
        vm.config.activeNotice("home", vm.lang.arabic, now)?.let { notice ->
            NoticePanel(notice.text.text(vm.lang.arabic), notice.level)
        }
        // The site's own notices about this account: a credit that landed, a withdrawal that was
        // decided. The words are the site's, in the app's language, and each one can be dismissed.
        vm.notices.take(3).forEach { notice ->
            NoticeBanner(
                title = notice.title(vm.lang.arabic),
                body = notice.body(vm.lang.arabic),
                openLabel = s.open,
                closeLabel = s.close,
                onOpen = { vm.openNotice(notice) },
                onDismiss = { vm.dismissNotice(notice) },
            )
        }
        Messages(vm)
        Panel {
            // Two numbers, never one: what was earned is what can be withdrawn, and the gift is its
            // own line that counts toward nothing. Both are the server's.
            Text(s.yourEarnings, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(4.dp))
            Text(
                pointsValue(vm.earnedPoints) + " " + s.points,
                style = MaterialTheme.typography.displayMedium,
                color = Kasb.Text,
            )
            Text(
                money(vm.earnedCents) + " · " + vm.config.rateLabel(vm.lang.arabic, s.pointsRate),
                style = MaterialTheme.typography.bodySmall,
                color = Kasb.Muted,
            )
            if (vm.giftPoints > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    s.giftPoints + ": " + pointsValue(vm.giftPoints) + " " + s.points,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Kasb.Text,
                )
                Text(
                    s.giftNotWithdrawable,
                    style = MaterialTheme.typography.bodySmall,
                    color = Kasb.Muted,
                )
            }
            // A credit the site is still holding is not spendable yet, so it is said here rather
            // than added to the balance. Both numbers are the server's.
            if (vm.heldPoints > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    heldText(vm.heldPoints, vm.heldUntil, System.currentTimeMillis() / 1000L, s),
                    style = MaterialTheme.typography.bodySmall,
                    color = Kasb.Muted,
                )
            }
            // The same cash-out progress the site shows, from the server's minimum and the balance
            // the app already receives. Nothing here is worked out from anything else.
            if (vm.minWithdrawCents > 0) {
                // The minimum applies to earnings alone, so the progress bar is earnings alone.
                val progress = (vm.earnedCents.toFloat() / vm.minWithdrawCents.toFloat()).coerceIn(0f, 1f)
                val percent = (progress * 100).toInt()
                val remaining = (vm.minWithdrawCents - vm.earnedCents).coerceAtLeast(0)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp)),
                    color = if (progress >= 1f) Kasb.Good else Kasb.Violet,
                    trackColor = Kasb.Card2,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    minimumLine(percent, remaining, vm.minWithdrawCents, s),
                    style = MaterialTheme.typography.bodySmall,
                    color = Kasb.Muted,
                )
            }
            Spacer(Modifier.height(8.dp))
            KeyValue(s.minWithdrawal, money(vm.minWithdrawCents))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                PrimaryButton(s.offers, { vm.openPartners() }, Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                GhostButton(s.withdraw, { vm.go(Screen.Withdraw) }, Modifier.weight(1f))
            }
        }
        SectionTitle(s.earn)
        // The tiles in one list, laid out two to a row. They used to be hand-placed rows, and the game
        // tile was stacked inside the same Box as Withdraw, which draws children on top of each other:
        // the Play tile existed and was completely covered by the Withdraw tile. A list cannot do that.
        val homeTiles = buildList {
            // Both of these open a page from the site inside the app, on a one-time session of its own,
            // so a tap never leaves for a browser.
            add(HomeTile(s.games, s.gamesSub, listOf(Color(0xFF5B21B6), Color(0xFF2E1065)), { vm.openGames() }, { vm.prefetchEmbed(EmbedPage.Games) }))
            // The Surveys tile exists only while the site serves a surveys tab. It used to be drawn
            // always, which put a section on the panel that the server had switched off.
            if (vm.surveysOffered()) {
                add(HomeTile(s.surveys, s.surveysTileSub, listOf(Color(0xFF065F46), Color(0xFF022C22)), { vm.openSurveysEntry() }, { vm.prefetchEmbed(EmbedPage.Surveys) }))
            }
            // The tile states what can actually be taken out, which is earnings, not the total.
            add(HomeTile(s.withdraw, money(vm.earnedCents), listOf(Color(0xFF92400E), Color(0xFF451A03)), { vm.go(Screen.Withdraw) }))
            // The in-app game appears only while the site has it switched on, and it comes after the
            // earning routes because it pays far less per minute than any of them. It sits above the
            // profile and history tiles so it is on the first screen instead of under the fold.
            if (vm.config.game?.enabled == true) {
                add(HomeTile(s.game.play, s.game.title, listOf(Color(0xFF0F766E), Color(0xFF042F2E)), { vm.openGame() }))
            }
            add(HomeTile(s.referral, vm.referral?.code ?: "", listOf(Color(0xFF9D174D), Color(0xFF500724)), { vm.go(Screen.Referral) }))
            add(HomeTile(s.profile, vm.user?.username ?: "", listOf(Color(0xFF991B1B), Color(0xFF450A0A)), { vm.go(Screen.Profile) }))
            add(HomeTile(s.history, "", listOf(Color(0xFF334155), Color(0xFF0F172A)), { vm.go(Screen.Ledger) }))
        }
        Column(Modifier.fillMaxWidth()) {
            homeTiles.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEachIndexed { index, tile ->
                        if (index > 0) Spacer(Modifier.width(12.dp))
                        Box(if (row.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f)) {
                            Tile(tile.title, tile.subtitle, tile.colors, onPress = tile.onPress, onClick = tile.onClick)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        // Below the tiles, above everything else: an ad the user can scroll past, never in the way
        // of a tap that earns.
        DashboardBanner(Modifier.padding(top = 12.dp))
        // The site's own banner, when it fills a slot. There is no way into an ads page any more,
        // and when nothing fills the slot this draws nothing rather than an empty box.
        val adsConfig = vm.config.ads?.takeIf { it.enabled }
        if (adsConfig != null) {
            val slot = vm.dashboardBannerSlot()
            var filled by remember(slot?.url) { mutableStateOf<Boolean?>(null) }
            if (slot != null && filled != false) {
                Spacer(Modifier.height(12.dp))
                AdBanner(slot) { value -> filled = value }
            }
        }
        Spacer(Modifier.height(4.dp))
        GhostButton(s.learn, { vm.openLearn() })
    }
}

@Composable
fun LedgerScreen(vm: AppViewModel) {
    val s = LocalStr.current
    KasbScaffold(
        title = s.history,
        onBack = { vm.back() },
        onRefresh = { vm.sync(force = true) },
        refreshing = vm.syncing,
    ) {
        Panel {
            if (vm.ledger.isEmpty()) {
                Text(s.noActivity, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
            } else {
                vm.ledger.forEach { LedgerLine(it) }
            }
        }
    }
}

@Composable
private fun NetworkCard(
    net: NetworkDto,
    kindLabel: String,
    openLabel: String,
    unavailableLabel: String,
    pointsLabel: String,
    bonusLabel: String,
    minutesShort: String,
    s: Str,
    arabic: Boolean,
    onOpen: () -> Unit,
) {
    Panel(Modifier.padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Only an https icon the network supplied is drawn. No icon, no placeholder: an empty
            // space is more honest than a logo the app made up.
            if (net.iconUrl.startsWith("https://")) {
                coil.compose.AsyncImage(
                    model = net.iconUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                // The name gets the full width of the card beside the button; the kind and the
                // bonus sit on their own line under it, so a long published name is never squeezed
                // to a few characters by the tags.
                Text(
                    offerName(net, s),
                    style = MaterialTheme.typography.titleMedium,
                    color = Kasb.Text,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KindTag(kindLabel)
                    if (net.bonusPercent > 0) {
                        Spacer(Modifier.width(6.dp))
                        KindTag("+" + feePercentText(net.bonusPercent) + " " + bonusLabel)
                    }
                }
                // What the offer asks for: how long, how hard, on which devices. Only the parts the
                // site actually sent are shown.
                val effort = buildList {
                    if (net.estMinutes > 0) add(net.estMinutes.toString() + " " + minutesShort)
                    if (net.difficulty.isNotBlank()) add(difficultyLabel(net.difficulty, s))
                    if (net.devices.isNotEmpty()) add(net.devices.joinToString(", ") { deviceName(it, s) })
                }
                if (effort.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(effort.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                }
                // The network's own words for what the offer asks, when it gave any.
                val steps = net.steps.text(arabic).ifBlank { net.target.text(arabic) }
                if (steps.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(steps, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                }
                if (net.rewardPoints > 0 || net.rewardCents > 0) {
                    // Both numbers are the server's own: the points it says this offer pays and the
                    // cash those points are worth. The app never converts one into the other.
                    val parts = buildList {
                        if (net.rewardPoints > 0) add(pointsValue(net.rewardPoints) + " " + pointsLabel)
                        if (net.rewardCents > 0) add(money(net.rewardCents))
                    }
                    Text(
                        parts.joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Kasb.Good,
                    )
                }
                // No reward figure means the server did not compute one for this offer. The card
                // says nothing rather than inventing a number.
            }
            if (net.available) {
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White)
                        .clickable(onClick = onOpen).padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(openLabel, style = MaterialTheme.typography.labelLarge, color = Kasb.Ink)
                }
            } else {
                Text(unavailableLabel, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            }
        }
    }
}

// One notice from the site about this account. Its title and body are drawn exactly as sent, and
// the row of actions is the app's: follow it, or dismiss it.
@Composable
private fun NoticeBanner(
    title: String,
    body: String,
    openLabel: String,
    closeLabel: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    Panel(Modifier.padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                if (title.isNotBlank()) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = Kasb.Text, fontWeight = FontWeight.Bold)
                }
                if (body.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = Kasb.Text)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = closeLabel, tint = Kasb.Muted)
            }
        }
        if (body.isNotBlank() || title.isNotBlank()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onOpen) {
                    Text(openLabel, color = Kasb.Text, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NoticePanel(text: String, level: String) {
    Panel(Modifier.padding(bottom = 12.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (level == "warn") Kasb.Warn else Kasb.Text,
        )
    }
}

// The networks Kasb actually carries: one card per network, straight from the site's partners
// list. It is not the offers inventory and never fills itself from it: a network with nothing open
// today still belongs here, and a network we do not carry never appears. The heading, the line
// under it and every word on a card come from the site, so the app and the page cannot drift.
@Composable
fun PartnersScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val arabic = vm.lang.arabic
    LaunchedEffect(Unit) { vm.loadPartners() }
    val payload = vm.partnersPage
    val list = payload?.partners.orEmpty()
    KasbScaffold(
        title = payload?.page?.title?.text(arabic)?.ifBlank { null } ?: s.partnersTitle,
        subtitle = payload?.page?.subtitle?.text(arabic)?.ifBlank { null } ?: s.partnersSub,
        onBack = { vm.back() },
        onRefresh = { vm.loadPartners() },
        refreshing = vm.partnersLoading,
    ) {
        Messages(vm)
        if (list.isEmpty()) {
            Panel {
                Text(
                    if (vm.partnersLoading) s.loading else s.partnersEmpty,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Kasb.Muted,
                )
            }
        } else {
            list.forEach { partner ->
                PartnerCard(
                    partner = partner,
                    arabic = arabic,
                    unavailableLabel = vm.config.label("unavailable", arabic, s.unavailable),
                ) { vm.openPartner(partner) }
            }
        }
    }
}

@Composable
private fun PartnerCard(
    partner: PartnerDto,
    arabic: Boolean,
    unavailableLabel: String,
    onOpen: () -> Unit,
) {
    val name = partner.name.trim().ifBlank { partner.slug }
    // The line the site puts under the name; its kind words stand in when it sends none.
    val line = partner.description.text(arabic).ifBlank { partner.kindLabel.text(arabic) }
    Panel(
        Modifier
            .padding(bottom = 12.dp)
            .testTag("partner-" + partner.slug)
            .clickable(enabled = partner.available, onClick = onOpen),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Kasb.Card2),
                contentAlignment = Alignment.Center,
            ) {
                // The letter the site sends, drawn under the logo: if the logo does not load the
                // card still shows something the site chose rather than an empty square.
                Text(
                    partner.initial.ifBlank { name.take(1) }.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = Kasb.Text,
                    fontWeight = FontWeight.Bold,
                )
                if (partner.logoUrl.startsWith("https://")) {
                    coil.compose.AsyncImage(
                        model = partner.logoUrl,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Kasb.Text,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (line.isNotBlank()) {
                    Text(line, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                }
                if (!partner.available && unavailableLabel.isNotBlank()) {
                    Text(unavailableLabel, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                }
            }
        }
    }
}

@Composable
fun OffersScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val arabic = vm.lang.arabic
    // One list, in the order the site sent it. The site does the sorting and the narrowing; the app
    // asks for the choice he made and draws exactly what comes back, so the two can never drift.
    val list = vm.networks
    var expanded by remember { mutableStateOf(false) }
    // The server still owns the words on this screen when it sends them.
    val copy = vm.config.tabs.firstOrNull { it.key == "offers" }
    KasbScaffold(
        title = copy?.title?.text(arabic)?.ifBlank { null } ?: s.offersTitle,
        onBack = { vm.back() },
        onRefresh = { vm.sync(force = true) },
        refreshing = vm.syncing,
    ) {
        Text(
            copy?.subtitle?.text(arabic)?.ifBlank { null } ?: s.offersSub,
            style = MaterialTheme.typography.bodyMedium,
            color = Kasb.Muted,
        )
        Spacer(Modifier.height(14.dp))
        Messages(vm)
        GateNotice(vm)
        val now = System.currentTimeMillis() / 1000
        vm.config.activeNotice("offers", arabic, now)?.let { notice ->
            NoticePanel(notice.text.text(arabic), notice.level)
        }
        // One collapsed disclosure: "Filters and sorting" with the applied order beside it. It
        // opens downward to Kind, Device and Sort, and the list always opens on All kinds.
        Row(
            Modifier
                .fillMaxWidth()
                .testTag("filters-toggle")
                .clip(RoundedCornerShape(14.dp))
                .background(Kasb.Card2)
                .clickable { expanded = !expanded }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                s.filtersSorting,
                style = MaterialTheme.typography.labelLarge,
                color = Kasb.Text,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = Kasb.Muted,
            )
        }
        if (expanded) {
            Spacer(Modifier.height(12.dp))
            Text(s.filterKind, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(6.dp))
            ChipRow {
                KindChip(s.allOffers, vm.offersType.isBlank()) { vm.chooseType("") }
                vm.offersKinds.forEach { kind ->
                    KindChip(kindLabel(kind, s), vm.offersType == kind) { vm.chooseType(kind) }
                }
            }
            // Device: the tokens the site takes. An offer with no devices is served under both.
            Text(s.filterDevice, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(6.dp))
            ChipRow {
                KindChip(s.allDevices, vm.offersDevice.isBlank()) { vm.chooseDevice("") }
                listOf(DEVICE_MOBILE, DEVICE_DESKTOP).forEach { device ->
                    KindChip(deviceName(device, s), vm.offersDevice == device) { vm.chooseDevice(device) }
                }
            }
            Text(s.filterSort, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(6.dp))
            ChipRow {
                KindChip(s.sortRecommended, vm.offersSort == OFFERS_SORT_RECOMMENDED) {
                    vm.chooseSort(OFFERS_SORT_RECOMMENDED)
                }
                KindChip(s.sortHighest, vm.offersSort == OFFERS_SORT_HIGHEST) {
                    vm.chooseSort(OFFERS_SORT_HIGHEST)
                }
                KindChip(s.sortNewest, vm.offersSort == OFFERS_SORT_NEWEST) {
                    vm.chooseSort(OFFERS_SORT_NEWEST)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (list.isEmpty() && vm.loading) {
            Panel { Text(s.loading, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted) }
        } else if (list.isEmpty()) {
            Panel {
                Text(
                    copy?.empty?.text(arabic)?.ifBlank { null } ?: s.noOffers,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Kasb.Muted,
                )
            }
        } else {
            list.forEach { net ->
                NetworkCard(
                    net = net,
                    kindLabel = kindLabel(net.kind, s),
                    openLabel = vm.config.label("open", arabic, s.open),
                    unavailableLabel = vm.config.label("unavailable", arabic, s.unavailable),
                    pointsLabel = s.points,
                    bonusLabel = s.bonusLabel,
                    minutesShort = s.minutesShort,
                    s = s,
                    arabic = arabic,
                ) { vm.openWall(net.slug, net.name, net.external, net.wallUrl) }
            }
        }
    }
}

// What kind of offer this is, in the app's language. The server's kind words are machine words,
// so anything the app does not know is shown as a plain offer.
internal fun kindLabel(kind: String, s: Str): String = when (kind) {
    "surveys" -> s.kindSurvey
    "games" -> s.kindGame
    "apps", "app", "app_install", "installs" -> s.kindApp
    else -> s.kindOffer
}

// The name the network publishes for the offer. The network's company name is never shown, and a
// nameless offer gets a plain description of what it is rather than a number.
internal fun offerName(net: NetworkDto, s: Str): String =
    net.name.trim().ifBlank { kindLabel(net.kind, s) }

// The order the list is in, as one word for the collapsed row.
internal fun sortLabel(sort: String, s: Str): String = when (sort) {
    OFFERS_SORT_HIGHEST -> s.sortHighest
    OFFERS_SORT_NEWEST -> s.sortNewest
    else -> s.sortRecommended
}

// What the site is holding, in one line: the points, and when they release themselves. Nothing is
// said when the server stated no release time.
internal fun heldText(points: Long, until: Long, now: Long, s: Str): String {
    val base = pointsValue(points) + " " + s.points + " " + s.pointsHeld
    if (until <= 0L) return base
    val seconds = until - now
    if (seconds <= 0L) return base
    if (seconds < 3600L) return base + " · " + s.clearsWithinHour
    val hours = ((seconds + 3599L) / 3600L).toInt()
    return base + " · " + s.clearsIn + " " + hours + " " + if (hours == 1) s.hourSingular else s.hourShort
}

// How far the balance is from the site's withdrawal minimum, said in the site's terms: the share
// when it is reached, the money still missing when it is not. Nothing about unlocking.
internal fun minimumLine(percent: Int, remainingCents: Long, minCents: Long, s: Str): String {
    val min = money(minCents)
    return if (remainingCents > 0L) {
        String.format(java.util.Locale.US, s.minimumShort, money(remainingCents), min)
    } else {
        String.format(java.util.Locale.US, s.minimumMet, percent, min)
    }
}

// A whole number of points with thousands separators, as the server stated it.
internal fun pointsValue(points: Long): String = String.format(java.util.Locale.US, "%,d", points)

// The site's difficulty word, in the app's language. Anything unknown is shown as sent.
internal fun difficultyLabel(difficulty: String, s: Str): String = when (difficulty.lowercase()) {
    "easy" -> s.diffEasy
    "medium" -> s.diffMedium
    "hard" -> s.diffHard
    else -> difficulty
}

// The device tokens the site accepts, and their words in the app.
internal const val DEVICE_MOBILE = "mobile"
internal const val DEVICE_DESKTOP = "desktop"

internal fun deviceName(device: String, s: Str): String = when (device.lowercase()) {
    DEVICE_MOBILE -> s.deviceMobile
    DEVICE_DESKTOP -> s.deviceDesktop
    // The site's own device word, capitalised, when the app does not have a word for it.
    else -> device.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.US) else it.toString() }
}

// The site's fee percentage, shown as the site stated it. The app never turns it into money.
internal fun feePercentText(percent: Double): String {
    val whole = percent == percent.toLong().toDouble()
    val number = if (whole) {
        percent.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", percent).trimEnd('0').trimEnd('.')
    }
    return number + "%"
}

// Surveys, on their own. The network's terms forbid mixing its surveys with other incentivised
// offers, so this screen shows survey entries and nothing else: no filters, no other networks, no ad
// slot. The list is paged ten at a time, each row carries the logo of the network that supplied it
// when the site has one and its name as text when it does not, and the wall entries sit at the
// bottom as rows of their own rather than being mixed in as surveys with no points.
@Composable
fun SurveysScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val arabic = vm.lang.arabic
    LaunchedEffect(Unit) { if (!vm.previewMode && vm.surveyRows.isEmpty()) vm.loadSurveys() }
    val rows = vm.surveyRows
    val surveys = rows.filter { it.type != "network" }
    val walls = rows.filter { it.type == "network" }
    KasbScaffold(
        title = s.surveysTitle,
        onBack = { vm.back() },
        onRefresh = { vm.loadSurveys() },
        refreshing = vm.surveysLoading,
    ) {
        Text(s.surveysSub, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        Spacer(Modifier.height(14.dp))
        Messages(vm)
        GateNotice(vm)
        val lockNote = vm.surveyLockNote
        if (lockNote != null) {
            // The site's own sentence, in the app's language, in place of the rows it locks.
            Panel(Modifier.padding(bottom = 12.dp)) {
                Text(
                    lockNote.text(arabic).ifBlank { lockNote.text(!arabic) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Kasb.Text,
                )
            }
            return@KasbScaffold
        }
        if (rows.isEmpty()) {
            Panel {
                Text(
                    if (vm.surveysLoading) s.loading else s.surveysEmpty,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Kasb.Muted,
                )
            }
        } else {
            surveys.forEach { row ->
                SurveyListRow(row, arabic, s, vm.config.label("open", arabic, s.open)) { vm.openSurveyRow(row) }
            }
            if (vm.surveyHasMore) {
                Spacer(Modifier.height(4.dp))
                GhostButton(s.loadMore, { vm.loadMoreSurveys() })
                Spacer(Modifier.height(10.dp))
            }
            // The walls last, each as its own labelled row: a wall is where the surveys of a network
            // that publishes no per-survey feed actually run.
            walls.forEach { row ->
                SurveyListRow(row, arabic, s, vm.config.label("open", arabic, s.open)) { vm.openSurveyRow(row) }
            }
        }
    }
}

// One row of the surveys list. The logo comes from the site as an absolute URL; a null logo prints
// the network name as text, which is the same rule the site follows. A number is drawn only when the
// server stated one.
@Composable
private fun SurveyListRow(
    row: us.ci.kasb.app.data.SurveyRowDto,
    arabic: Boolean,
    s: Str,
    openLabel: String,
    onOpen: () -> Unit,
) {
    // A wall row is the network itself, so the network's own name is what the card is called; the
    // name the server gave the entry ("Survey", "Survey 2") would tell nobody which network they are
    // opening. A survey row keeps the server's name and carries the network underneath it.
    val isWall = row.type == "network"
    val title = if (isWall) {
        row.networkName.ifBlank {
            surveyName(row.title.ifBlank { row.name }, row.titleEn.ifBlank { row.nameEn }, arabic, s)
        }
    } else {
        surveyName(row.title.ifBlank { row.name }, row.titleEn.ifBlank { row.nameEn }, arabic, s)
    }
    // The site's own one-line description, shown as sent. The app never writes this line itself.
    val description = row.description?.text(arabic)?.trim().orEmpty()
    val facts = listOfNotNull(
        row.networkName.takeIf { it.isNotBlank() && !isWall },
        row.points?.let { pointsValue(it) + " " + s.pointsShort },
        row.minutes?.takeIf { it > 0 }?.let { it.toString() + " " + s.minShort },
    ).joinToString(" · ")
    Panel(Modifier.padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // No logo in this list, on either kind of row. The networks' marks arrive as wordmarks
            // (theoremreach.png is 190 by 40), and a wordmark squeezed into an icon box reads as a
            // smudge beside a name that already says the same word. The row names its network in
            // text instead, which is what the site's own card does. A square icon at the right size
            // would be a deliberate addition, not an accident of whatever asset a network ships.
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = Kasb.Text, fontWeight = FontWeight.Bold)
                val sub = listOfNotNull(
                    description.takeIf { it.isNotBlank() },
                    facts.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (sub.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                }
            }
            Spacer(Modifier.width(10.dp))
            if (row.locked) {
                Text(s.unavailable, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            } else {
                TextButton(onClick = onOpen) {
                    Text(openLabel, style = MaterialTheme.typography.bodyMedium, color = Kasb.Text, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// The server's own label for a survey: its English name in English, its Arabic name in Arabic, and
// never a network company name. A numbered label is the server's choice and is shown as sent.
internal fun surveyName(ar: String, en: String, arabic: Boolean, s: Str): String {
    val chosen = if (arabic) ar.ifBlank { en } else en.ifBlank { ar }
    return chosen.ifBlank { s.surveysTitle }
}

@Composable
private fun SurveyCard(
    title: String,
    points: Long?,
    rewardCents: Long?,
    minutes: Int?,
    rating: Double?,
    openLabel: String,
    enabled: Boolean,
    onOpen: () -> Unit,
    s: Str,
    opening: Boolean = false,
    openError: String? = null,
) {
    Panel(Modifier.padding(bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Kasb.Text)
        val facts = buildList {
            if (minutes != null && minutes > 0) add(minutes.toString() + " " + s.minutesShort)
            if (rating != null && rating > 0) add(ratingText(rating))
        }
        if (facts.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(facts.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        }
        val figures = buildList {
            if (points != null && points > 0) add(pointsValue(points) + " " + s.points)
            if (rewardCents != null && rewardCents > 0) add(money(rewardCents))
        }
        if (figures.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(figures.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = Kasb.Good)
        }
        Spacer(Modifier.height(10.dp))
        if (enabled) {
            PrimaryButton(openLabel, onOpen, busy = opening)
        } else {
            Text(s.unavailable, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        }
        // The failure belongs to this card, not to a banner at the top of a list the user has
        // scrolled past.
        if (openError != null) {
            Spacer(Modifier.height(8.dp))
            ErrorNote(openError)
        }
    }
}

// A rating as the server stated it, to one decimal place. The app never invents one.
internal fun ratingText(rating: Double): String =
    String.format(java.util.Locale.US, "%.1f", rating) + " / 5"

// A row of choices that wraps onto a second line instead of scrolling off the edge, so every
// choice is visible on a narrow screen and stays visible when the site adds more of them.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun KindChip(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .testTag("kind-" + text)
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) Color.White else Kasb.Card2)
            .border(1.dp, if (active) Color.White else Kasb.Line, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) Kasb.Ink else Kasb.Text,
        )
    }
}

@Composable
private fun KindTag(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(999.dp)).background(Kasb.Card2)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = Kasb.Muted)
    }
}

@Composable
private fun TabPill(text: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) Color.White else Kasb.Card2)
            .border(1.dp, if (active) Color.White else Kasb.Line, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) Kasb.Ink else Kasb.Text,
        )
    }
}

@Composable
fun WallScreen(vm: AppViewModel, slug: String, title: String) {
    val s = LocalStr.current
    var failed by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Kasb.Ink)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Kasb.Text)
                Text(s.wallHint, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            }
            IconButton(onClick = { vm.back() }) {
                Icon(Icons.Filled.Close, contentDescription = s.close, tint = Kasb.Text)
            }
        }
        if (failed) {
            Box(Modifier.padding(16.dp)) { ErrorNote(s.wallFailed) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (vm.wallUrl.isBlank()) {
                CircularProgressIndicator(
                    color = Kasb.Violet,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp).align(Alignment.Center),
                )
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            // The wall is reached through the site's own /go redirect, so this
                            // request is where an app visit is attributed.
                            AppUserAgent.applyTo(this)
                            // The site's own walls (CPAGrip, Mylead) hand back a session cookie on
                            // their first load, so the frame accepts cookies before anything else.
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            // The wall is a third-party page. It gets no file access, no content
                            // access, no location, no popups, no mixed content and no JavaScript
                            // bridge: this app never calls addJavascriptInterface.
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.setGeolocationEnabled(false)
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.setSupportZoom(false)
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val target = request?.url ?: return true
                                    // https only. file:, content:, intent:, javascript: and http are
                                    // refused, so a wall cannot pivot the app elsewhere.
                                    return target.scheme?.lowercase() != "https"
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    failed = true
                                }
                            }
                            loadUrl(vm.wallUrl)
                        }
                    },
                    onRelease = { view ->
                        view.stopLoading()
                        view.loadUrl("about:blank")
                        view.destroy()
                    },
                )
            }
        }
    }
}

// Whether a withdrawal can be sent at all: the site's minimum applies to earnings alone. Gift points
// show in the balance and can never open this, however large they make the total look.
internal fun withdrawUnlocked(earnedCents: Long, minCents: Long): Boolean = earnedCents >= minCents

@Composable
fun WithdrawScreen(vm: AppViewModel) {
    val s = LocalStr.current
    // A preview starts with a figure in the field so the fee and the net amount are visible; a
    // real screen always starts empty.
    var amount by remember { mutableStateOf(if (vm.previewMode) "20.00" else "") }
    // The payout tabs, their order and their labels come from the server. Only methods this build
    // knows how to collect details for are offered, so a new server method can never send the
    // wrong fields.
    val collectable = listOf("vodafone_cash", "paypal", "bank_transfer")
    val methods = vm.config.payoutOrder(collectable)
    var method by remember(methods) { mutableStateOf(methods.firstOrNull() ?: "vodafone_cash") }
    var vcPhone by remember { mutableStateOf(vm.user?.phone ?: "") }
    var ppEmail by remember { mutableStateOf(vm.user?.email ?: "") }
    var bankHolder by remember { mutableStateOf("") }
    var bankAccount by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var bankCountry by remember { mutableStateOf("EG") }
    KasbScaffold(
        title = s.withdrawTitle,
        subtitle = s.withdrawSub,
        onBack = { vm.back() },
        onRefresh = { vm.sync(force = true) },
        refreshing = vm.syncing,
    ) {
        Spacer(Modifier.height(10.dp))
        // The site takes withdrawal requests only inside its window, and refuses the rest. Say when
        // it opens before the form is filled, in the site's own words for the date, and say it again
        // if a request comes back refused for being outside the window.
        val window = vm.config.withdrawWindow
        val windowClosed = window != null && window.on && !window.open
        val windowWords = window?.let {
            if (vm.lang.arabic) "الطلبات بتتفتح يوم " + it.nextLabel
            else "Requests open on " + it.nextLabel
        }
        // The site answers 400 with this one code when a request falls outside the window.
        val refusedOutsideWindow = vm.error == "withdraw_window_closed"
        if (refusedOutsideWindow && windowWords != null) {
            ErrorNote(windowWords)
        } else {
            Messages(vm)
        }
        if (windowClosed && windowWords != null) {
            Spacer(Modifier.height(6.dp))
            NoticePanel(windowWords, "warn")
        }
        val now = System.currentTimeMillis() / 1000
        vm.config.activeNotice("withdraw", vm.lang.arabic, now)?.let { notice ->
            NoticePanel(notice.text.text(vm.lang.arabic), notice.level)
        }
        // The minimum applies to earnings alone: gift points show in the balance and can never be
        // withdrawn, so they are not counted here and never unlock the form.
        val unlocked = withdrawUnlocked(vm.earnedCents, vm.minWithdrawCents)
        val progress = if (vm.minWithdrawCents > 0) {
            (vm.earnedCents.toFloat() / vm.minWithdrawCents.toFloat()).coerceIn(0f, 1f)
        } else 1f
        val percent = (progress * 100).toInt()
        val remaining = (vm.minWithdrawCents - vm.earnedCents).coerceAtLeast(0)
        Panel {
            Text(s.yourEarnings, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Text(
                pointsValue(vm.earnedPoints) + " " + s.points + " · " + money(vm.earnedCents),
                style = MaterialTheme.typography.titleLarge,
                color = Kasb.Text,
            )
            if (vm.giftPoints > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    s.giftPoints + ": " + pointsValue(vm.giftPoints) + " " + s.points + " · " + s.giftNotWithdrawable,
                    style = MaterialTheme.typography.bodySmall,
                    color = Kasb.Muted,
                )
            }
            KeyValue(s.minWithdrawal, money(vm.minWithdrawCents))
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp)),
                color = if (unlocked) Kasb.Good else Kasb.Violet,
                trackColor = Kasb.Card2,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                minimumLine(percent, remaining, vm.minWithdrawCents, s),
                style = MaterialTheme.typography.bodySmall,
                color = Kasb.Muted,
            )
        }
        Spacer(Modifier.height(16.dp))
        // Either not enough to withdraw yet, or enough but outside the window: in both cases the
        // form is not shown, because a filled form that cannot be sent is worse than no form.
        if (!unlocked || windowClosed) {
            if (!unlocked) {
                Panel {
                    Text(s.withdrawMinimumTitle, style = MaterialTheme.typography.titleMedium, color = Kasb.Text)
                    Spacer(Modifier.height(6.dp))
                    Text(s.withdrawMinimumBody, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(s.offers, { vm.openPartners() })
                }
            }
            SectionTitle(s.myRequests)
            if (vm.withdrawals.isEmpty() && vm.loading) {
                Panel { Text(s.loading, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted) }
            } else if (vm.withdrawals.isEmpty()) {
                Panel { Text(s.noRequests, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted) }
            } else {
                vm.withdrawals.forEach { w -> WithdrawalRow(w) }
            }
            return@KasbScaffold
        }
        KasbField(s.amount, amount, { amount = it }, keyboard = KeyboardType.Decimal)
        Spacer(Modifier.height(16.dp))
        Text(s.method, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        Spacer(Modifier.height(8.dp))
        methods.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth()) {
                pair.forEachIndexed { i, key ->
                    if (i > 0) Spacer(Modifier.width(8.dp))
                    val fallback = when (key) {
                        "vodafone_cash" -> s.vodafoneCash
                        "paypal" -> s.paypal
                        else -> s.bankTransfer
                    }
                    TabPill(
                        vm.config.payoutLabel(key, vm.lang.arabic, fallback),
                        method == key,
                        Modifier.weight(1f),
                    ) { method = key }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.width(8.dp))
                    Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        // The minimum and the fee are the site's own numbers for the chosen method. They are shown
        // as sent; the app does not work out a fee and never deducts one.
        vm.config.payoutOption(method)?.let { option ->
            Panel {
                if (option.minCents > 0) {
                    KeyValue(s.methodMinimum, money(option.minCents))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        // What the request costs, before it is sent: the site's flat fee, and what actually arrives.
        // A config that carries no fee says nothing here, because an invented number is worse than
        // no number.
        val requestedCents = (amount.trim().toDoubleOrNull() ?: 0.0).times(100).roundToLong()
        // The site's own fee: a flat charge per withdrawal, stated per method when it differs. The
        // app shows it and the difference, and deducts nothing itself. No fee stated, no line.
        val methodFeeCents = vm.config.payoutOption(method)?.feeCents ?: 0L
        val feeCents = if (methodFeeCents > 0) methodFeeCents else vm.config.withdrawFeeCents
        if (feeCents > 0 && requestedCents > 0) {
            Panel {
                KeyValue(s.youRequest, money(requestedCents))
                KeyValue(s.methodFee, money(feeCents))
                KeyValue(s.youReceive, money((requestedCents - feeCents).coerceAtLeast(0)))
            }
            Spacer(Modifier.height(16.dp))
        }
        when (method) {
            "vodafone_cash" -> KasbField(s.payoutPhone, vcPhone, { vcPhone = it }, keyboard = KeyboardType.Phone, placeholder = s.phoneHint)
            "paypal" -> KasbField(s.payoutEmail, ppEmail, { ppEmail = it }, keyboard = KeyboardType.Email)
            else -> {
                KasbField(s.bankHolder, bankHolder, { bankHolder = it })
                Spacer(Modifier.height(12.dp))
                KasbField(s.bankAccount, bankAccount, { bankAccount = it })
                Spacer(Modifier.height(12.dp))
                KasbField(s.bankName, bankName, { bankName = it })
                Spacer(Modifier.height(12.dp))
                KasbField(s.bankCountry, bankCountry, { bankCountry = it })
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(s.withdrawNote, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            s.requestPayout,
            {
                val details = when (method) {
                    "vodafone_cash" -> mapOf("phone" to vcPhone)
                    "paypal" -> mapOf("email" to ppEmail)
                    else -> mapOf(
                        "holder" to bankHolder,
                        "account" to bankAccount,
                        "bank" to bankName,
                        "country" to bankCountry,
                    )
                }
                // The request can only take earnings, so an amount over them is refused here rather
                // than sent and refused by the server.
                if (requestedCents > vm.earnedCents) {
                    vm.refuseAmountOverEarnings()
                } else {
                    vm.requestWithdraw(amount, method, details)
                }
            },
            busy = vm.busy,
        )
        SectionTitle(s.myRequests)
        if (vm.withdrawals.isEmpty()) {
            Panel { Text(s.noRequests, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted) }
        } else {
            vm.withdrawals.forEach { w -> WithdrawalRow(w) }
        }
    }
}

@Composable
private fun WithdrawalRow(w: WithdrawalDto) {
    val s = LocalStr.current
    val label = when (w.status) {
        "paid" -> s.statusPaid
        "rejected" -> s.statusRejected
        else -> s.statusPending
    }
    val color = when (w.status) {
        "paid" -> Kasb.Good
        "rejected" -> Kasb.Bad
        else -> Kasb.Warn
    }
    Panel(Modifier.padding(bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(money(w.amountCents), style = MaterialTheme.typography.titleMedium, color = Kasb.Text)
                Text(w.details, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                Text(formatDate(w.createdAt), style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            }
            Box(
                Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0x22FFFFFF)).padding(horizontal = 12.dp, vertical = 6.dp),
            ) { Text(label, style = MaterialTheme.typography.bodySmall, color = color) }
        }
    }
}

@Composable
fun ReferralScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val clip = LocalClipboardManager.current
    val context = LocalContext.current
    var copied by remember { mutableStateOf("") }
    val ref = vm.referral
    KasbScaffold(title = s.referralTitle, subtitle = s.referralSub, onBack = { vm.back() }) {
        Spacer(Modifier.height(10.dp))
        Messages(vm)
        Panel {
            Text(s.yourCode, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(4.dp))
            Text(
                ref?.code ?: "-",
                style = MaterialTheme.typography.displayMedium,
                color = Kasb.Text,
                fontWeight = FontWeight.Black,
            )
            Spacer(Modifier.height(14.dp))
            Text(s.yourLink, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(4.dp))
            Text(ref?.link ?: "-", style = MaterialTheme.typography.bodyMedium, color = Kasb.Text)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                GhostButton(
                    if (copied == "link") s.copied else s.copy,
                    {
                        ref?.link?.let { clip.setText(AnnotatedString(it)) }
                        copied = "link"
                    },
                    Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                PrimaryButton(
                    s.share,
                    {
                        val text = (ref?.link ?: "") + " - Kasb"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, s.share))
                    },
                    Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(s.invited, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                    Text("${ref?.invited ?: 0}", style = MaterialTheme.typography.titleLarge, color = Kasb.Text)
                }
                Column {
                    Text(s.qualified, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                    Text("${ref?.qualified ?: 0}", style = MaterialTheme.typography.titleLarge, color = Kasb.Text)
                }
            }
            // The site explains its own two counters, and it sends the words in both languages. The
            // language is read from the screen's own composition, like every other string on it, so
            // an Arabic screen can never print the English half of the server's payload.
            val how = if (LocalArabic.current) ref?.how?.ar else ref?.how?.en
            how?.invited?.takeIf { it.isNotBlank() }?.let { line ->
                Spacer(Modifier.height(8.dp))
                Text(line, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            }
            how?.confirmed?.takeIf { it.isNotBlank() }?.let { line ->
                Spacer(Modifier.height(4.dp))
                Text(line, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            }
            Spacer(Modifier.height(14.dp))
            ref?.installLink?.let { link ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    QrImage(link)
                }
                Spacer(Modifier.height(10.dp))
                Text(s.scanHint, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            }
        }
    }
}

@Composable
fun ProfileScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val clip = LocalClipboardManager.current
    val user = vm.user
    var editing by remember { mutableStateOf(false) }
    var changingPassword by remember { mutableStateOf(false) }
    var copiedLink by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf("") }
    var fresh by remember { mutableStateOf("") }
    var name by remember(user?.username) { mutableStateOf(user?.username ?: "") }
    KasbScaffold(title = s.profileTitle, onBack = { vm.back() }) {
        Spacer(Modifier.height(10.dp))
        Messages(vm)
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!user?.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = user?.avatarUrl,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp).clip(CircleShape),
                    )
                } else {
                    KasbMark(56.dp)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(user?.username ?: "-", style = MaterialTheme.typography.titleLarge, color = Kasb.Text)
                    Text(user?.email ?: "-", style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                }
            }
            Spacer(Modifier.height(14.dp))
            KeyValue(s.phone, user?.phone ?: "-")
            KeyValue(s.country, user?.country ?: "-")
            KeyValue(s.dateOfBirth, user?.dob ?: "-")
            KeyValue(s.memberSince, formatDate(user?.createdAt ?: 0))
            KeyValue(s.yourCode, user?.referralCode ?: "-")
        }
        Spacer(Modifier.height(16.dp))
        Panel {
            Text(s.yourInviteLink, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(4.dp))
            Text(vm.referral?.link ?: "-", style = MaterialTheme.typography.bodyMedium, color = Kasb.Text)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                GhostButton(
                    if (copiedLink) s.copied else s.copy,
                    {
                        vm.referral?.link?.let { clip.setText(AnnotatedString(it)) }
                        copiedLink = true
                    },
                    Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                GhostButton(s.referral, { vm.go(Screen.Referral) }, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
        if (editing) {
            KasbField(s.changeUsername, name, { name = it })
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                PrimaryButton(s.save, { vm.updateUsername(name) { editing = false } }, Modifier.weight(1f), busy = vm.busy)
                Spacer(Modifier.width(10.dp))
                GhostButton(s.cancel, { editing = false }, Modifier.weight(1f))
            }
        } else {
            GhostButton(s.changeUsername, { editing = true })
        }
        Spacer(Modifier.height(16.dp))
        if (changingPassword) {
            Panel {
                Text(s.changePassword, style = MaterialTheme.typography.titleMedium, color = Kasb.Text)
                Spacer(Modifier.height(10.dp))
                KasbField(s.currentPassword, current, { current = it }, password = true)
                Spacer(Modifier.height(12.dp))
                KasbField(s.newPassword, fresh, { fresh = it }, password = true, hint = s.passwordHint)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    PrimaryButton(s.save, {
                        vm.changePassword(current, fresh) {
                            changingPassword = false
                            current = ""
                            fresh = ""
                        }
                    }, Modifier.weight(1f), busy = vm.busy)
                    Spacer(Modifier.width(10.dp))
                    GhostButton(s.cancel, { changingPassword = false }, Modifier.weight(1f))
                }
            }
        } else {
            GhostButton(s.changePassword, { changingPassword = true })
        }
        Spacer(Modifier.height(12.dp))
        GhostButton(s.settings, { vm.go(Screen.Settings) })
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val context = LocalContext.current
    KasbScaffold(title = s.settingsTitle, onBack = { vm.back() }) {
        Spacer(Modifier.height(10.dp))
        Panel {
            Text(s.language, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                TabPill(s.english, !vm.lang.arabic, Modifier.weight(1f)) { vm.chooseLang(us.ci.kasb.app.ui.Lang.EN) }
                Spacer(Modifier.width(10.dp))
                TabPill(s.arabic, vm.lang.arabic, Modifier.weight(1f)) { vm.chooseLang(us.ci.kasb.app.ui.Lang.AR) }
            }
        }
        Spacer(Modifier.height(16.dp))
        Panel {
            Text(s.learn, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(8.dp))
            GhostButton(s.learn, { vm.openLearn() })
            Spacer(Modifier.height(10.dp))
            GhostButton(s.faq, { vm.openFaq() })
            Spacer(Modifier.height(10.dp))
            // A stuck user looks here, so the address is a tap away rather than something to copy.
            Text(
                s.supportLine,
                style = MaterialTheme.typography.bodyMedium,
                color = Kasb.Text,
                modifier = Modifier.fillMaxWidth().clickable {
                    try {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_SENDTO,
                                android.net.Uri.parse("mailto:support@kasb.us.ci"),
                            ),
                        )
                    } catch (e: Exception) {
                        // No mail app on the device: the address is still on screen to read.
                    }
                },
            )
        }
        Spacer(Modifier.height(16.dp))
        Panel {
            Text(s.legal, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                GhostButton(s.terms, { vm.openTerms() }, Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                GhostButton(s.privacy, { vm.openPrivacy() }, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
        Panel {
            KeyValue(s.version, us.ci.kasb.app.BuildConfig.VERSION_NAME)
            vm.config.rateRowLabel(vm.lang.arabic)?.let { rate -> KeyValue(s.pointsRate, rate) }
        }
        Spacer(Modifier.height(16.dp))
        GhostButton(deleteAccountLabel(vm.lang.arabic), { vm.go(Screen.DeleteAccount) })
        Spacer(Modifier.height(10.dp))
        GhostButton(s.signOut, { vm.logout() })
    }
}
