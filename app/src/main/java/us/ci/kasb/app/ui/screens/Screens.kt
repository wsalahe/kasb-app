package us.ci.kasb.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.Screen
import us.ci.kasb.app.data.LedgerEntry
import us.ci.kasb.app.data.NetworkDto
import us.ci.kasb.app.data.WithdrawalDto
import us.ci.kasb.app.reward.RewardVideo
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbField
import us.ci.kasb.app.ui.KasbMark
import us.ci.kasb.app.ui.KasbScaffold
import us.ci.kasb.app.ui.KeyValue
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.data.AppTab
import us.ci.kasb.app.data.Localized
import us.ci.kasb.app.data.TabFilter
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
                "password_changed" -> s.passwordChanged
                else -> s.resendDone
            },
        )
        Spacer(Modifier.height(10.dp))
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
        KasbField(s.inviteCode + " (" + s.optional + ")", invite, { invite = it })
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = ageOk, onCheckedChange = { ageOk = it })
            Text(s.ageConfirm, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        }
        Spacer(Modifier.height(18.dp))
        PrimaryButton(s.signUp, { vm.signup(email, username, password, dob, country, phone, invite, ageOk) }, enabled = dob.isNotBlank(), busy = vm.busy)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text(s.haveAccount, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
            Spacer(Modifier.width(6.dp))
            Text(
                s.signIn,
                style = MaterialTheme.typography.bodyMedium,
                color = Kasb.Text,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { vm.go(Screen.Login) },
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

@Composable
private fun LedgerLine(entry: LedgerEntry) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.type.replace('_', ' '),
                style = MaterialTheme.typography.bodyMedium,
                color = Kasb.Text,
            )
            Text(formatDate(entry.createdAt), style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        }
        Text(
            (if (entry.amountCents >= 0) "+" else "") + pointsText(entry.amountCents) + " ",
            style = MaterialTheme.typography.bodyMedium,
            color = if (entry.amountCents >= 0) Kasb.Good else Kasb.Bad,
            fontWeight = FontWeight.Bold,
        )
    }
}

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
        vm.optionalUpdate?.let { version ->
            Panel(Modifier.padding(bottom = 12.dp)) {
                Text("${s.updateAvailable}: $version", color = Kasb.Text)
                Spacer(Modifier.height(8.dp))
                GhostButton(s.updateNow, {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(us.ci.kasb.app.UpdatePolicy.APK_URL))) }
                })
            }
        }
        val now = System.currentTimeMillis() / 1000
        vm.config.activeNotice("home", vm.lang.arabic, now)?.let { notice ->
            NoticePanel(notice.text.text(vm.lang.arabic), notice.level)
        }
        Messages(vm)
        Panel {
            Text(s.availableToWithdraw, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(4.dp))
            Text(
                pointsText(vm.balanceCents) + " " + s.points,
                style = MaterialTheme.typography.displayMedium,
                color = Kasb.Text,
            )
            Text(
                money(vm.balanceCents) + " · " + vm.config.rateLabel(vm.lang.arabic, s.pointsRate),
                style = MaterialTheme.typography.bodySmall,
                color = Kasb.Muted,
            )
            Spacer(Modifier.height(8.dp))
            KeyValue(s.minWithdrawal, money(vm.minWithdrawCents))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                PrimaryButton(s.offers, { vm.go(Screen.Offers) }, Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                GhostButton(s.withdraw, { vm.go(Screen.Withdraw) }, Modifier.weight(1f))
            }
        }
        SectionTitle(s.offers)
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) {
                Tile(s.offers, s.offersSub, listOf(Kasb.Violet, Color(0xFF4C2FD6))) { vm.go(Screen.Offers) }
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                Tile(s.surveys, s.surveysSub, listOf(Kasb.Good, Color(0xFF1E9C86))) { vm.go(Screen.Offers) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) {
                Tile(s.withdraw, money(vm.balanceCents), listOf(Kasb.Warn, Color(0xFFD97706))) { vm.go(Screen.Withdraw) }
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                Tile(s.referral, vm.referral?.code ?: "", listOf(Color(0xFF3B82F6), Color(0xFF1E3A8A))) { vm.go(Screen.Referral) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) {
                Tile(s.videos, s.videosSub, listOf(Color(0xFFE879F9), Color(0xFF7E22CE))) { vm.go(Screen.Offers) }
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                Tile(s.profile, vm.user?.username ?: "", listOf(Color(0xFF334155), Color(0xFF0F172A))) { vm.go(Screen.Profile) }
            }
        }
        vm.config.ads?.takeIf { it.enabled }?.let { ads ->
            Spacer(Modifier.height(12.dp))
            Panel {
                Text(
                    ads.title.text(vm.lang.arabic).ifBlank { s.adsTitle },
                    style = MaterialTheme.typography.titleMedium,
                    color = Kasb.Text,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    ads.subtitle.text(vm.lang.arabic).ifBlank { s.adsSubtitle },
                    style = MaterialTheme.typography.bodySmall,
                    color = Kasb.Muted,
                )
                Spacer(Modifier.height(12.dp))
                GhostButton(ads.cta.text(vm.lang.arabic).ifBlank { s.adsCta }, { vm.openAds() })
            }
        }
        Spacer(Modifier.height(4.dp))
        GhostButton(s.learn, { vm.go(Screen.Learn) })
        SectionTitle(s.recentActivity)
        Panel {
            if (vm.ledger.isEmpty() && vm.loading) {
                Text(s.loading, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
            } else if (vm.ledger.isEmpty()) {
                Text(s.noActivity, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
            } else {
                vm.ledger.take(4).forEach { LedgerLine(it) }
                if (vm.ledger.size > 4) {
                    TextButton(onClick = { vm.go(Screen.Ledger) }) {
                        Text(s.recentActivity, color = Kasb.Text)
                    }
                }
            }
        }
    }
}

@Composable
fun LedgerScreen(vm: AppViewModel) {
    val s = LocalStr.current
    KasbScaffold(
        title = s.recentActivity,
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
    openLabel: String,
    unavailableLabel: String,
    onOpen: () -> Unit,
) {
    Panel(Modifier.padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(net.name, style = MaterialTheme.typography.titleMedium, color = Kasb.Text)
                Text(net.kind, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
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

@Composable
fun OffersScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val arabic = vm.lang.arabic
    // Tabs, their filters, their labels and their empty states all come from the server. The
    // compiled three are used only when the payload carries none.
    val tabs = vm.config.tabs.ifEmpty { defaultTabs(s) }
    var selected by remember { mutableIntStateOf(0) }
    val index = selected.coerceIn(0, tabs.lastIndex)
    val tab = tabs[index]
    KasbScaffold(
        title = vm.config.tabTitle(tab, arabic, s.offersTitle),
        onBack = { vm.back() },
        onRefresh = { vm.sync(force = true) },
        refreshing = vm.syncing,
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            tabs.forEachIndexed { i, t ->
                if (i > 0) Spacer(Modifier.width(8.dp))
                TabPill(vm.config.tabLabel(t, arabic, t.key), index == i, Modifier.weight(1f)) { selected = i }
            }
        }
        val fallbackSub = if (tab.type == "content") s.videosSub else s.offersSub
        Text(
            vm.config.tabSubtitle(tab, arabic, fallbackSub),
            style = MaterialTheme.typography.bodyMedium,
            color = Kasb.Muted,
        )
        Spacer(Modifier.height(14.dp))
        Messages(vm)
        val now = System.currentTimeMillis() / 1000
        vm.config.activeNotice(tab.key, arabic, now)?.let { notice ->
            NoticePanel(notice.text.text(arabic), notice.level)
        }
        if (tab.type == "content") {
            // Videos come only from a registered reward-video network. With none registered there
            // is no player and no promise: just the honest empty state.
            Panel {
                Text(
                    vm.config.tabEmpty(tab, arabic, s.videosEmpty),
                    style = MaterialTheme.typography.titleMedium,
                    color = Kasb.Text,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    vm.config.tabEmptyBody(tab, arabic, s.videosEmptyBody),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Kasb.Muted,
                )
            }
            return@KasbScaffold
        }
        val list = networksFor(tab, vm.networks)
        if (list.isEmpty() && vm.loading) {
            Panel { Text(s.loading, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted) }
        } else if (list.isEmpty()) {
            Panel {
                Text(
                    vm.config.tabEmpty(tab, arabic, s.noOffers),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Kasb.Muted,
                )
                if (tab.emptyBody != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        vm.config.tabEmptyBody(tab, arabic, ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = Kasb.Muted,
                    )
                }
            }
        } else {
            list.forEach { net ->
                NetworkCard(
                    net = net,
                    openLabel = vm.config.label("open", arabic, s.open),
                    unavailableLabel = vm.config.label("unavailable", arabic, s.unavailable),
                ) { vm.openWall(net.slug, net.name) }
            }
        }
    }
}

// A networks tab shows the offers that match its own filter. No filter means everything.
private fun networksFor(tab: AppTab, all: List<NetworkDto>): List<NetworkDto> {
    val include = tab.filter?.includeKinds.orEmpty()
    val exclude = tab.filter?.excludeKinds.orEmpty()
    return all.filter { net -> (include.isEmpty() || net.kind in include) && net.kind !in exclude }
}

// Used only when the server sends no tabs at all, so the screen still works offline.
private fun defaultTabs(s: Str): List<AppTab> = listOf(
    AppTab(
        key = "offers", type = "networks",
        filter = TabFilter(excludeKinds = listOf("surveys")),
        label = Localized(s.offers, s.offers),
        title = Localized(s.offersTitle, s.offersTitle),
        subtitle = Localized(s.offersSub, s.offersSub),
        empty = Localized(s.noOffers, s.noOffers),
    ),
    AppTab(
        key = "surveys", type = "networks",
        filter = TabFilter(includeKinds = listOf("surveys")),
        label = Localized(s.surveys, s.surveys),
        title = Localized(s.surveysTitle, s.surveysTitle),
        subtitle = Localized(s.surveysSub, s.surveysSub),
        empty = Localized(s.noOffers, s.noOffers),
    ),
    AppTab(
        key = "videos", type = "content",
        label = Localized(s.videos, s.videos),
        title = Localized(s.videosTitle, s.videosTitle),
        subtitle = Localized(s.videosSub, s.videosSub),
        empty = Localized(s.videosEmpty, s.videosEmpty),
        emptyBody = Localized(s.videosEmptyBody, s.videosEmptyBody),
    ),
)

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

@Composable
fun WithdrawScreen(vm: AppViewModel) {
    val s = LocalStr.current
    var amount by remember { mutableStateOf("") }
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
        Messages(vm)
        val now = System.currentTimeMillis() / 1000
        vm.config.activeNotice("withdraw", vm.lang.arabic, now)?.let { notice ->
            NoticePanel(notice.text.text(vm.lang.arabic), notice.level)
        }
        val unlocked = vm.balanceCents >= vm.minWithdrawCents
        val progress = if (vm.minWithdrawCents > 0) {
            (vm.balanceCents.toFloat() / vm.minWithdrawCents.toFloat()).coerceIn(0f, 1f)
        } else 1f
        val percent = (progress * 100).toInt()
        val remaining = (vm.minWithdrawCents - vm.balanceCents).coerceAtLeast(0)
        Panel {
            Text(s.availableToWithdraw, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Text(
                pointsText(vm.balanceCents) + " " + s.points + " · " + money(vm.balanceCents),
                style = MaterialTheme.typography.titleLarge,
                color = Kasb.Text,
            )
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
                "$percent% · " + money(remaining) + " " + s.leftToUnlock,
                style = MaterialTheme.typography.bodySmall,
                color = Kasb.Muted,
            )
        }
        Spacer(Modifier.height(16.dp))
        if (!unlocked) {
            Panel {
                Text(s.withdrawLockedTitle, style = MaterialTheme.typography.titleMedium, color = Kasb.Text)
                Spacer(Modifier.height(6.dp))
                Text(s.withdrawLockedBody, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
                Spacer(Modifier.height(12.dp))
                PrimaryButton(s.offers, { vm.go(Screen.Offers) })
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
        Spacer(Modifier.height(16.dp))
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
                vm.requestWithdraw(amount, method, details)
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
            GhostButton(s.learn, { vm.go(Screen.Learn) })
            Spacer(Modifier.height(10.dp))
            GhostButton(s.faq, { vm.go(Screen.Faq) })
        }
        Spacer(Modifier.height(16.dp))
        Panel {
            Text(s.legal, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                GhostButton(s.terms, { vm.go(Screen.Legal("terms")) }, Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                GhostButton(s.privacy, { vm.go(Screen.Legal("privacy")) }, Modifier.weight(1f))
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

// The ads section is opt-in and never earns anything: he taps to open the site's own /ads page
// inside the app, and the page itself is the only thing that can show an ad.
@Composable
fun AdsScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val arabic = vm.lang.arabic
    val ads = vm.config.ads
    val url = vm.config.adsUrl()
    var showPage by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val title = ads?.title?.text(arabic)?.takeIf { it.isNotBlank() } ?: s.adsTitle
    val subtitle = ads?.subtitle?.text(arabic)?.takeIf { it.isNotBlank() } ?: s.adsSubtitle
    val cta = ads?.cta?.text(arabic)?.takeIf { it.isNotBlank() } ?: s.adsCta
    val emptyText = ads?.empty?.text(arabic)?.takeIf { it.isNotBlank() } ?: s.adsEmpty
    val note = ads?.reward?.note?.text(arabic)?.takeIf { it.isNotBlank() } ?: s.adsNoPoints

    if (showPage && url != null) {
        Column(Modifier.fillMaxSize().background(Kasb.Ink)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = Kasb.Text)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                }
                IconButton(onClick = { showPage = false }) {
                    Icon(Icons.Filled.Close, contentDescription = s.close, tint = Kasb.Text)
                }
            }
            if (failed) {
                Box(Modifier.padding(16.dp)) { ErrorNote(emptyText) }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.useWideViewPort = true
                            settings.setSupportZoom(false)
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val target = request?.url ?: return true
                                    return target.host != "kasb.us.ci"
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    failed = true
                                }
                            }
                            loadUrl(url)
                        }
                    },
                )
            }
        }
        return
    }

    KasbScaffold(title = title, onBack = { vm.back() }) {
        Spacer(Modifier.height(10.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        Spacer(Modifier.height(16.dp))
        if (url == null) {
            Panel { Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted) }
        } else {
            PrimaryButton(cta, { failed = false; showPage = true })
            Spacer(Modifier.height(10.dp))
            Text(note, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        }
    }
}
