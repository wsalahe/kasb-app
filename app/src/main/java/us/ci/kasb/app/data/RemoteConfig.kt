package us.ci.kasb.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale

// The shape the server sends under "app" in GET /api/v1/config. Every field is optional: a
// payload that is missing a key, or missing the whole object, falls back to the compiled value.
// Unknown keys are ignored by the JSON reader, so the server can grow this without breaking an
// installed build.

@Serializable
data class Localized(val en: String = "", val ar: String = "") {
    fun text(arabic: Boolean): String = (if (arabic) ar else en).ifBlank { if (arabic) en else ar }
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
)

// What the app actually reads at runtime. Server value first, compiled value second, and a blank
// server string never replaces a compiled one.
data class RemoteConfig(
    val configVersion: Int = 0,
    val tabs: List<AppTab> = emptyList(),
    val payoutMethods: List<AppPayoutMethod> = emptyList(),
    val notices: List<AppNotice> = emptyList(),
    val labels: Map<String, Localized> = emptyMap(),
    val pointsPerDollar: Long = 1000,
    val baseUrl: String = "",
    val ads: AppAds? = null,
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
        val known = listOf("surveys", "videos", "offers")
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
        payoutMethods.firstOrNull { it.key == key }?.label?.text(arabic)?.takeIf { it.isNotBlank() } ?: fallback

    // Server order wins, but only for methods this build can actually collect details for.
    // An unknown method is not offered rather than sending the wrong fields to the API.
    fun payoutOrder(collectable: List<String>): List<String> {
        val fromServer = payoutMethods.map { it.key }.filter { it in collectable }.distinct()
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
                payoutMethods = app?.payoutMethods.orEmpty().filter { it.key.isNotBlank() },
                notices = app?.notices.orEmpty(),
                labels = app?.labels.orEmpty(),
                pointsPerDollar = cfg.pointsPerDollar,
                baseUrl = cfg.baseUrl,
                ads = app?.ads,
            )
        }
    }
}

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
