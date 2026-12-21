package us.ci.kasb.app.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.util.Locale

// The shape the server sends under "app" in GET /api/v1/config. Every field is optional: a
// payload that is missing a key, or missing the whole object, falls back to the compiled value.
// Unknown keys are ignored by the JSON reader, so the server can grow this without breaking an
// installed build.

@Serializable
data class Localized(val en: String = "", val ar: String = "") {
    fun text(arabic: Boolean): String = (if (arabic) ar else en).ifBlank { if (arabic) en else ar }
}

// Network-supplied text reaches the server as either a plain string or an {"en","ar"} pair,
// depending on what that network hands over. Both read the same way here, and anything else reads
// as empty, so one odd field never fails the whole offers response.
// payout_methods arrives as objects now and as bare strings in older payloads. Both read; a string
// becomes a method with no minimum or fee stated, so the app shows only what the server said.
object PayoutMethodsSerializer : KSerializer<List<PayoutMethodDto>> {
    override val descriptor: SerialDescriptor =
        kotlinx.serialization.builtins.ListSerializer(PayoutMethodDto.serializer()).descriptor

    override fun deserialize(decoder: Decoder): List<PayoutMethodDto> {
        val input = decoder as? JsonDecoder ?: return emptyList()
        val el = input.decodeJsonElement()
        val array = el as? kotlinx.serialization.json.JsonArray ?: return emptyList()
        return array.mapNotNull { item ->
            when {
                item is JsonPrimitive && item.isString ->
                    PayoutMethodDto(key = item.content)
                item is JsonObject ->
                    runCatching {
                        input.json.decodeFromJsonElement(PayoutMethodDto.serializer(), item)
                    }.getOrNull()
                else -> null
            }
        }
    }

    override fun serialize(encoder: Encoder, value: List<PayoutMethodDto>) {
        val output = encoder as? JsonEncoder ?: return
        output.encodeJsonElement(
            kotlinx.serialization.json.JsonArray(
                value.map { output.json.encodeToJsonElement(PayoutMethodDto.serializer(), it) },
            ),
        )
    }
}

object FlexTextSerializer : KSerializer<Localized> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("FlexText") {
        element<String>("en")
        element<String>("ar")
    }

    override fun deserialize(decoder: Decoder): Localized {
        val input = decoder as? JsonDecoder ?: return Localized()
        return when (val el = input.decodeJsonElement()) {
            is JsonPrimitive -> if (el.isString) Localized(el.content, el.content) else Localized()
            is JsonObject -> Localized(
                en = (el["en"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                ar = (el["ar"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            )
            else -> Localized()
        }
    }

    override fun serialize(encoder: Encoder, value: Localized) {
        val output = encoder as? JsonEncoder ?: return
        output.encodeJsonElement(buildJsonObject { put("en", value.en); put("ar", value.ar) })
    }
}

@Serializable
data class TabFilter(
    @SerialName("include_kinds") val includeKinds: List<String> = emptyList(),
    @SerialName("exclude_kinds") val excludeKinds: List<String> = emptyList(),
)

@Serializable
data class AppTab(
    val key: String = "",
    val type: String = "networks",
    val filter: TabFilter? = null,
    val label: Localized = Localized(),
    val title: Localized = Localized(),
    val subtitle: Localized = Localized(),
    val empty: Localized = Localized(),
    @SerialName("empty_body") val emptyBody: Localized? = null,
)

@Serializable
data class AppPayoutMethod(val key: String = "", val label: Localized = Localized())

@Serializable
data class AppNotice(
    val id: String = "",
    val level: String = "info",
    val placement: String = "home",
    val text: Localized = Localized(),
    @SerialName("starts_at") val startsAt: Long = 0,
    @SerialName("ends_at") val endsAt: Long = 0,
)

@Serializable
data class AppAdReward(
    val enabled: Boolean = false,
    val points: Long = 0,
    val note: Localized = Localized(),
)

// The ads section the site added. It is opt-in: nothing opens by itself, and the app never credits
// points for it. The page itself is the site's own /ads page inside the app's WebView.
@Serializable
data class AdPlacement(val screen: String = "", val position: String = "end_of_content")

// The in-flow banner the site serves. The creative is a script unit inside a fixed-size frame on
// our own domain; the app never builds an ad itself and never overlays one.
@Serializable
data class AppAdBanner(
    val enabled: Boolean = false,
    val screens: List<String> = emptyList(),
    val position: String = "end_of_content",
    val placements: List<AdPlacement> = emptyList(),
    val url: String = "/ad-slot",
    @SerialName("width_dp") val widthDp: Int = 300,
    @SerialName("height_dp") val heightDp: Int = 250,
    @SerialName("reserve_height_dp") val reserveHeightDp: Int = 270,
    @SerialName("never_on") val neverOn: List<String> = emptyList(),
    // Two ways the server can allow the dashboard slot: add "dashboard" to screens or placements,
    // or send this flag. Either one is enough, and neither invents a placement the server did not.
    val dashboard: Boolean = false,
)

@Serializable
data class AppAds(
    val enabled: Boolean = false,
    val path: String = "/ads",
    val label: Localized = Localized(),
    val title: Localized = Localized(),
    val subtitle: Localized = Localized(),
    val cta: Localized = Localized(),
    val empty: Localized = Localized(),
    val reward: AppAdReward = AppAdReward(),
    val banner: AppAdBanner? = null,
)

@Serializable
data class AppConfig(
    @SerialName("config_version") val configVersion: Int = 0,
    val tabs: List<AppTab> = emptyList(),
    @SerialName("payout_methods") val payoutMethods: List<AppPayoutMethod> = emptyList(),
    val notices: List<AppNotice> = emptyList(),
    val labels: Map<String, Localized> = emptyMap(),
    val ads: AppAds? = null,
    @SerialName("surveys_wall") val surveysWall: AppSurveysWall? = null,
    // The in-app game, off unless the site sends it switched on.
    val game: AppGame? = null,
)

// The in-app game's switch and its limits. The site states the award and the caps; the app never
// picks its own numbers, and a payload without this object leaves the game switched off.
@Serializable
data class AppGame(
    val enabled: Boolean = false,
    @SerialName("points_per_board") val pointsPerBoard: Long = 0,
    @SerialName("daily_cap") val dailyCap: Int = 0,
    @SerialName("move_limit") val moveLimit: Int = 0,
    @SerialName("seconds_limit") val secondsLimit: Int = 0,
)

// The survey network's own wall. The address template is the network's own, from its documentation;
// the site supplies the public api key and chooses how the wall is opened, so the switch is a config
// value and not baked into a build. No api key, no wall.
@Serializable
data class AppSurveysWall(
    val enabled: Boolean = false,
    // The public key from the network's panel. Safe to ship; it identifies the app, it does not sign.
    @SerialName("api_key") val apiKey: String = "",
    // "webview" frames the wall inside the app, "browser" hands it to the system browser. Anything
    // else reads as webview.
    val mode: String = "webview",
    // Optional full override, with {user_id} or {username} in it. Empty means the documented
    // template below is used.
    val url: String = "",
)

// What the app hands the wall screen: the finished address and how to open it.
data class SurveyWallLink(val url: String, val mode: String)

// The network's documented entry point. The key is a config value, never a compiled secret.
private const val SURVEY_WALL_TEMPLATE =
    "https://theoremreach.com/respondent_entry/direct" +
        "?api_key={API_KEY}&user_id={USER_ID}&transaction_id={TRANSACTION_ID}"

// What the app actually reads at runtime. Server value first, compiled value second, and a blank
// server string never replaces a compiled one.
data class RemoteConfig(
    val configVersion: Int = 0,
    val tabs: List<AppTab> = emptyList(),
    // The methods the site offers, in the site's order, each with the minimum and the fee the site
    // stated for it. The app shows those numbers and never works a fee out for itself.
    val payouts: List<PayoutOption> = emptyList(),
    val notices: List<AppNotice> = emptyList(),
    val labels: Map<String, Localized> = emptyMap(),
    val pointsPerDollar: Long = 1000,
    val baseUrl: String = "",
    val ads: AppAds? = null,
    // The site's withdrawal window: when it is on and closed, requests are refused, and the app says
    // so on the screen rather than after a refusal.
    val withdrawWindow: WithdrawWindowDto? = null,
    // The site's flat fee on a withdrawal, in cents. Zero means it stated none, and the withdraw
    // screen then says nothing about a fee.
    val withdrawFeeCents: Long = 0,
    val surveysWall: AppSurveysWall? = null,
    val game: AppGame? = null,
) {
    // The banner is only ever our own host, only where the payload allows it, and only when it is
    // switched on. Everything else returns null and the screen draws nothing at all.
    fun bannerFor(screen: String, position: String): BannerSlot? {
        val banner = ads?.banner ?: return null
        if (!banner.enabled) return null
        if (screen in banner.neverOn) return null
        // An empty screens list and no placements means the payload set no whitelist at all, so
        // never_on is the only thing that decides. A list that exists is authoritative.
        val noWhitelist = banner.screens.isEmpty() && banner.placements.isEmpty()
        val listed = noWhitelist || screen in banner.screens || banner.placements.any { it.screen == screen }
        val dashboardAllowed = screen == "dashboard" && banner.dashboard
        if (!listed && !dashboardAllowed) return null
        val positions = banner.placements.filter { it.screen == screen }.map { it.position }
        val allowed = if (positions.isEmpty()) listOf(banner.position) else positions
        if (position !in allowed) return null
        val host = baseUrl.trim().trimEnd('/')
        if (!host.startsWith("https://kasb.us.ci")) return null
        val path = banner.url.trim().ifBlank { "/ad-slot" }
        if (!path.startsWith("/") || path.startsWith("//")) return null
        return BannerSlot(
            url = host + path,
            host = "kasb.us.ci",
            path = path,
            widthDp = banner.widthDp.coerceIn(120, 480),
            heightDp = banner.heightDp.coerceIn(50, 600),
            reserveDp = banner.reserveHeightDp.coerceIn(banner.heightDp.coerceIn(50, 600), 700),
        )
    }

    // The survey wall for this account. Null until the site publishes an enabled wall with its api
    // key, which is also the honest answer for a wall that would credit nobody.
    //
    // The template is the network's own, from its documentation:
    //   https://theoremreach.com/respondent_entry/direct?api_key={API_KEY}&user_id={USER_ID}&transaction_id={TRANSACTION_ID}
    // user_id is our account's numeric id, plain, and transaction_id is fresh on every open so the
    // network can tell one opening from the next.
    fun surveyWall(userId: Long, username: String, transactionId: String): SurveyWallLink? {
        val wall = surveysWall ?: return null
        if (!wall.enabled) return null
        // "framed" and "webview" both mean inside the app; anything that names a browser or a new
        // tab means the system browser. Anything unrecognised stays framed, which is the default.
        val raw = wall.mode.trim().lowercase()
        val mode = if (raw == "browser" || raw == "newtab" || raw == "new_tab" || raw == "tab") "browser" else "webview"
        val override = wall.url.trim()
        if (override.isNotEmpty()) {
            if (!override.startsWith("https://")) return null
            var out = override
            var filled = false
            if (out.contains("{user_id}")) {
                out = out.replace("{user_id}", userId.toString())
                filled = true
            }
            // The site's own address carries a transaction id placeholder too, and it has to be
            // fresh on every open or the network cannot tell one opening from the next.
            if (out.contains("{transaction_id}")) {
                out = out.replace("{transaction_id}", android.net.Uri.encode(transactionId))
            }
            if (out.contains("{username}")) {
                out = out.replace("{username}", android.net.Uri.encode(username))
                filled = true
            }
            return if (filled) SurveyWallLink(out, mode) else null
        }
        val key = wall.apiKey.trim()
        if (key.isEmpty() || userId <= 0L) return null
        if (transactionId.isBlank()) return null
        val address = SURVEY_WALL_TEMPLATE
            .replace("{API_KEY}", android.net.Uri.encode(key))
            .replace("{USER_ID}", userId.toString())
            .replace("{TRANSACTION_ID}", android.net.Uri.encode(transactionId))
        return SurveyWallLink(address, mode)
    }

    // The ads page is only ever our own host and only when the server enables it, so a payload
    // cannot point the WebView at somewhere else.
    fun adsUrl(): String? {
        val adsConfig = ads ?: return null
        if (!adsConfig.enabled) return null
        val host = baseUrl.trim().trimEnd('/')
        if (!host.startsWith("https://kasb.us.ci")) return null
        val path = adsConfig.path.trim().ifBlank { "/ads" }
        if (!path.startsWith("/") || path.startsWith("//")) return null
        return host + path
    }

    // The order he asked for. It is a display order only: the payload still decides which tabs
    // exist, their labels, their filters and their empty states. A key we do not know keeps its
    // relative place after the known ones.
    fun orderedTabs(tabs: List<AppTab>): List<AppTab> {
        val known = listOf("surveys", "games", "videos", "offers")
        return tabs.sortedWith(
            compareBy({ known.indexOf(it.key).let { i -> if (i < 0) known.size else i } }, { tabs.indexOf(it) }),
        )
    }

    fun label(key: String, arabic: Boolean, fallback: String): String =
        labels[key]?.text(arabic)?.takeIf { it.isNotBlank() } ?: fallback

    fun tabLabel(tab: AppTab, arabic: Boolean, fallback: String): String =
        tab.label.text(arabic).takeIf { it.isNotBlank() } ?: fallback

    fun tabTitle(tab: AppTab, arabic: Boolean, fallback: String): String =
        tab.title.text(arabic).takeIf { it.isNotBlank() } ?: tabLabel(tab, arabic, fallback)

    fun tabSubtitle(tab: AppTab, arabic: Boolean, fallback: String): String =
        tab.subtitle.text(arabic).takeIf { it.isNotBlank() } ?: fallback

    fun tabEmpty(tab: AppTab, arabic: Boolean, fallback: String): String =
        tab.empty.text(arabic).takeIf { it.isNotBlank() } ?: fallback

    fun tabEmptyBody(tab: AppTab, arabic: Boolean, fallback: String): String =
        tab.emptyBody?.text(arabic)?.takeIf { it.isNotBlank() } ?: fallback

    fun payoutLabel(key: String, arabic: Boolean, fallback: String): String =
        payouts.firstOrNull { it.key == key }?.label?.text(arabic)?.takeIf { it.isNotBlank() } ?: fallback

    fun payoutOption(key: String): PayoutOption? = payouts.firstOrNull { it.key == key }

    // Server order wins, but only for methods this build can actually collect details for.
    // An unknown method is not offered rather than sending the wrong fields to the API.
    fun payoutOrder(collectable: List<String>): List<String> {
        val fromServer = payouts.map { it.key }.filter { it in collectable }.distinct()
        return fromServer.ifEmpty { collectable }
    }

    fun activeNotice(placement: String, arabic: Boolean, nowSeconds: Long): AppNotice? =
        notices.firstOrNull { n ->
            n.placement == placement &&
                n.text.text(arabic).isNotBlank() &&
                (n.startsAt == 0L || n.startsAt <= nowSeconds) &&
                (n.endsAt == 0L || n.endsAt > nowSeconds)
        }

    // The Settings rate row exists only when the server sends a points_rate label. Absent means
    // the row is hidden, and adding the label to the payload brings it back without a new build.
    fun rateRowLabel(arabic: Boolean): String? =
        labels["points_rate"]?.text(arabic)?.takeIf { it.isNotBlank() }

    fun rateLabel(arabic: Boolean, fallback: String): String {
        labels["points_rate"]?.text(arabic)?.takeIf { it.isNotBlank() }?.let { return it }
        if (pointsPerDollar <= 0 || pointsPerDollar == 1000L) return fallback
        val n = String.format(Locale.US, "%,d", pointsPerDollar)
        return if (arabic) arabicDigits(n) + " نقطة = ١ دولار" else "$n points = $1"
    }

    companion object {
        val EMPTY = RemoteConfig()

        fun from(cfg: ConfigResponse): RemoteConfig {
            val app = cfg.app
            return RemoteConfig(
                configVersion = app?.configVersion ?: 0,
                tabs = app?.tabs.orEmpty().filter { it.key.isNotBlank() },
                payouts = mergePayouts(cfg.payoutMethods, app?.payoutMethods.orEmpty()),
                notices = app?.notices.orEmpty(),
                labels = app?.labels.orEmpty(),
                pointsPerDollar = cfg.pointsPerDollar,
                baseUrl = cfg.baseUrl,
                ads = app?.ads,
                withdrawWindow = cfg.withdrawWindow,
                withdrawFeeCents = cfg.withdrawFeeCents,
                surveysWall = app?.surveysWall,
                game = app?.game,
            )
        }
    }
}

// The site sends the rules at the top level and the labels under "app". One list comes out of the
// two, in the site's order, and a method the site lists without a label still gets its key shown.
internal fun mergePayouts(
    rules: List<PayoutMethodDto>,
    labels: List<AppPayoutMethod>,
): List<PayoutOption> {
    val labelFor = labels.associate { it.key to it.label }
    val fromRules = rules.filter { it.key.isNotBlank() }.map { rule ->
        PayoutOption(rule.key, labelFor[rule.key] ?: Localized(), rule.minCents, rule.feePercent, rule.feeCents)
    }
    if (fromRules.isNotEmpty()) return fromRules
    // No rules sent: keep the labels the site did send, with nothing claimed about minimum or fee.
    return labels.filter { it.key.isNotBlank() }.map { PayoutOption(it.key, it.label, 0, 0.0, 0) }
}

// One payout method as the site describes it. minCents and feePercent are the site's numbers, shown
// as given; the app never computes a fee from them.
data class PayoutOption(
    val key: String,
    val label: Localized,
    val minCents: Long,
    val feePercent: Double,
    // The site's flat fee for this method, when it states one here rather than at the top level.
    val feeCents: Long = 0,
)

private fun arabicDigits(s: String): String = s.map { c ->
    if (c in '0'..'9') ('\u0660'.code + (c - '0')).toChar() else c
}.joinToString("")

// What a screen needs to draw one banner: the frame URL, the frame size, and the height to hold
// open while it loads so the page does not jump.
data class BannerSlot(
    val url: String,
    val host: String,
    val path: String,
    val widthDp: Int,
    val heightDp: Int,
    val reserveDp: Int,
)
