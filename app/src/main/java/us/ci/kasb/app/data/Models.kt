package us.ci.kasb.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    val id: Long = 0,
    val email: String = "",
    val username: String = "",
    val dob: String = "",
    val country: String = "",
    val phone: String = "",
    @SerialName("referral_code") val referralCode: String = "",
    val verified: Boolean = false,
    @SerialName("created_at") val createdAt: Long = 0,
    @SerialName("avatar_url") val avatarUrl: String = "",
)

@Serializable
data class BindReferralRequest(val token: String)

@Serializable
data class GiftLabel(val ar: String = "", val en: String = "")

// What the site wants shown once: the points it credited, what they are worth and the words for
// it. A null means there is nothing to show, and the app holds no figure of its own.
@Serializable
data class PendingGift(
    val points: Long = 0,
    val usd: String = "",
    val label: GiftLabel = GiftLabel(),
)

@Serializable
data class GiftShownResponse(
    val cleared: Boolean = false,
    @SerialName("pending_gift") val pendingGift: PendingGift? = null,
)

@Serializable
data class AuthResponse(
    val status: String = "",
    val token: String = "",
    @SerialName("expires_at") val expiresAt: Long = 0,
    val user: UserDto = UserDto(),
    @SerialName("balance_cents") val balanceCents: Long = 0,
    val points: Long = 0,
    // Set when the site wants the gift card shown once, on signup or on a later launch.
    @SerialName("pending_gift") val pendingGift: PendingGift? = null,
)

@Serializable
data class ReferralsDto(val invited: Int = 0, val qualified: Int = 0)

@Serializable
data class MeResponse(
    // False for an account created with Google: it has no password to confirm, so the app must not
    // ask for one. True by default, because an unknown answer must not hide the normal flow.
    @SerialName("has_password") val hasPassword: Boolean = true,
    @SerialName("pending_gift") val pendingGift: PendingGift? = null,
    val user: UserDto = UserDto(),
    @SerialName("balance_cents") val balanceCents: Long = 0,
    val points: Long = 0,
    // Credits the site is still holding: they release themselves, so the app shows them as on hold
    // rather than as spendable, and says when the last of them clears.
    @SerialName("held_points") val heldPoints: Long = 0,
    @SerialName("held_count") val heldCount: Int = 0,
    @SerialName("held_until") val heldUntil: Long = 0,
    val referrals: ReferralsDto = ReferralsDto(),
    // The site's earning gate. An account with no date of birth or country can sign in, browse and
    // read its balance, and earns nothing until it answers. The app shows this as a state with the
    // site's own sentence, never as an error and never with a sentence of its own.
    @SerialName("profile_required") val profileRequired: Boolean = false,
    val note: String = "",
    @SerialName("note_ar") val noteAr: String = "",
)

@Serializable
// The details step: the two fields the gate asks for, and nothing else. The site takes a partial
// update, so a screen that only knows these two never has to send a username with them.
data class ProfilePatch(
    val dob: String,
    val country: String,
)

@Serializable
data class BalanceResponse(
    @SerialName("balance_cents") val balanceCents: Long = 0,
    val points: Long = 0,
    // The site now splits the balance: only what was earned can be withdrawn, and the signup gift
    // shows in the total without counting toward the minimum. Nullable on purpose: a payload that
    // does not carry the split is read as all-earnings, which is what it was before the split, so an
    // older server can never make a withdrawable balance look like a gift.
    @SerialName("earned_cents") val earnedCents: Long? = null,
    @SerialName("earned_points") val earnedPoints: Long? = null,
    @SerialName("gift_points") val giftPoints: Long? = null,
    // Same three fields as /me: what the site is holding and when it clears.
    @SerialName("held_points") val heldPoints: Long = 0,
    @SerialName("held_count") val heldCount: Int = 0,
    @SerialName("held_until") val heldUntil: Long = 0,
    // The site states this on every response; the compiled fallback matches what it states today,
    // fifteen dollars, so a payload that ever omitted it could not show a stale twenty.
    @SerialName("min_withdraw_cents") val minWithdrawCents: Long = 2000,
    // The flat fee the site takes out of a withdrawal, in cents. Zero or absent means the site
    // stated none, and the app then shows no fee line at all rather than inventing a number.
    @SerialName("withdraw_fee_cents") val withdrawFeeCents: Long = 0,
    @SerialName("points_per_dollar") val pointsPerDollar: Long = 1000,
)

@Serializable
data class LedgerEntry(
    val id: Long = 0,
    val type: String = "",
    @SerialName("amount_cents") val amountCents: Long = 0,
    val points: Long = 0,
    val note: String = "",
    @SerialName("created_at") val createdAt: Long = 0,
)

@Serializable
data class LedgerResponse(
    val entries: List<LedgerEntry> = emptyList(),
    @SerialName("next_before") val nextBefore: Long = 0,
)

@Serializable
data class NetworkDto(
    val slug: String = "",
    val name: String = "",
    val kind: String = "",
    val available: Boolean = false,
    @SerialName("wall_url") val wallUrl: String = "",
    // Some networks cannot complete their redirect and cookie chain inside an in-app frame, so the
    // server marks them and the app hands them to the phone's own browser instead.
    val external: Boolean = false,
    // What this offer pays, in cents of the user's balance, computed by the server. The app shows it
    // as points and never does its own arithmetic on it. Zero or absent means show no number.
    @SerialName("reward_cents") val rewardCents: Long = 0,
    // Only an https icon the network itself supplied is ever drawn; anything else is no image.
    @SerialName("icon_url") val iconUrl: String = "",
    // What the network says the offer asks for ("Reach level 5", "Install and open for 3 days"),
    // when it gives any. Either a plain string or an {"en","ar"} pair; both read as the same text.
    @Serializable(with = FlexTextSerializer::class) val steps: Localized = Localized(),
    // Some payloads name the same thing "target" instead of "steps".
    @Serializable(with = FlexTextSerializer::class) val target: Localized = Localized(),
    // The reward the server worked out, in points and in cents. The app prints both and never
    // converts one into the other.
    @SerialName("reward_points") val rewardPoints: Long = 0,
    @SerialName("bonus_percent") val bonusPercent: Double = 0.0,
    // What the offer asks for: roughly how long, how hard, and on which devices.
    @SerialName("est_minutes") val estMinutes: Int = 0,
    val difficulty: String = "",
    val devices: List<String> = emptyList(),
)

@Serializable
data class OffersResponse(
    val networks: List<NetworkDto> = emptyList(),
    @SerialName("points_per_dollar") val pointsPerDollar: Long = 1000,
)

@Serializable
// One network Kasb actually carries, exactly as the site's partners endpoint lists it. The site
// sends the words for the line under the name, the letter to fall back to, the logo and the wall
// address; the app prints what it is given and never builds any of it from the slug.
data class PartnerDto(
    val slug: String = "",
    val name: String = "",
    val kind: String = "",
    val initial: String = "",
    @SerialName("kind_label") @Serializable(with = FlexTextSerializer::class) val kindLabel: Localized = Localized(),
    @Serializable(with = FlexTextSerializer::class) val description: Localized = Localized(),
    @SerialName("logo_url") val logoUrl: String = "",
    @SerialName("wall_url") val wallUrl: String = "",
    // False means there is nothing to open: the card is drawn, the tap does nothing.
    val available: Boolean = false,
)

@Serializable
data class PartnersPage(
    @Serializable(with = FlexTextSerializer::class) val title: Localized = Localized(),
    @Serializable(with = FlexTextSerializer::class) val subtitle: Localized = Localized(),
)

@Serializable
data class PartnersResponse(
    val ok: Boolean = true,
    val page: PartnersPage = PartnersPage(),
    val count: Int = 0,
    val partners: List<PartnerDto> = emptyList(),
)

@Serializable
data class WallDto(
    val slug: String = "",
    val name: String = "",
    val kind: String = "",
    @SerialName("wall_url") val wallUrl: String = "",
    val external: Boolean = false,
)

@Serializable
data class WithdrawalDto(
    val id: Long = 0,
    @SerialName("amount_cents") val amountCents: Long = 0,
    val points: Long = 0,
    val method: String = "",
    val details: String = "",
    val status: String = "",
    val note: String = "",
    @SerialName("created_at") val createdAt: Long = 0,
    @SerialName("decided_at") val decidedAt: Long = 0,
)

@Serializable
data class WithdrawalsResponse(val withdrawals: List<WithdrawalDto> = emptyList())

@Serializable
data class WithdrawResponse(
    val status: String = "",
    val id: Long = 0,
    @SerialName("amount_cents") val amountCents: Long = 0,
    // What actually reaches him once the fee is taken: the only figure the app may show.
    @SerialName("net_cents") val netCents: Long = 0,
    @SerialName("balance_cents") val balanceCents: Long = 0,
    val points: Long = 0,
)

// What the two counters mean, in the site's own words. Older responses carry no `how` at all, and
// then the screen shows the counters alone rather than a gap.
@Serializable
data class ReferralHowText(
    val invited: String = "",
    val confirmed: String = "",
)

@Serializable
data class ReferralHow(
    val ar: ReferralHowText? = null,
    val en: ReferralHowText? = null,
)

@Serializable
data class ReferralResponse(
    val code: String = "",
    val username: String = "",
    val link: String = "",
    @SerialName("install_link") val installLink: String = "",
    val invited: Int = 0,
    val qualified: Int = 0,
    val how: ReferralHow? = null,
)

// The site takes withdrawal requests only inside a window (the 25th to the 30th of the month, as it
// stands today). A request outside it is refused, so the app has to say so before the person fills
// the form rather than after.
@Serializable
data class WithdrawWindowDto(
    val on: Boolean = false,
    val open: Boolean = true,
    val start: Int = 0,
    val end: Int = 0,
    @SerialName("next_open") val nextOpen: String = "",
    // The site's own words for the next opening, used as sent so the two cannot drift.
    @SerialName("next_label") val nextLabel: String = "",
    @SerialName("closes_label") val closesLabel: String = "",
)

@Serializable
data class ConfigResponse(
    val ok: Boolean = false,
    @SerialName("base_url") val baseUrl: String = "",
    @SerialName("points_per_dollar") val pointsPerDollar: Long = 1000,
    @SerialName("min_withdraw_cents") val minWithdrawCents: Long = 2000,
    // The flat fee the site takes out of a withdrawal, in cents. Zero or absent means the site
    // stated none, and the withdraw screen then shows no fee line rather than inventing a number.
    @SerialName("withdraw_fee_cents") val withdrawFeeCents: Long = 0,
    @SerialName("min_account_age_days_withdraw") val minAccountAgeDays: Int = 0,
    @SerialName("withdraw_window") val withdrawWindow: WithdrawWindowDto? = null,
    // The site sends these as objects now: {"key","min_cents","fee_percent"}. Older payloads sent
    // bare strings, so both are read; a string becomes a method with no minimum or fee stated.
    @Serializable(with = PayoutMethodsSerializer::class)
    @SerialName("payout_methods") val payoutMethods: List<PayoutMethodDto> = emptyList(),
    // Everything the app draws from the server lives under this one optional object. A payload
    // without it, or with only some of it, keeps the compiled values.
    val app: AppConfig? = null,
)

@Serializable
data class SignupRequest(
    val email: String,
    val username: String,
    val password: String,
    val dob: String,
    val country: String,
    val phone: String,
    val invite: String = "",
    @SerialName("device_token") val deviceToken: String,
    @SerialName("device_fp") val deviceFp: String,
    val lang: String = "en",
)

@Serializable
data class VerifyRequest(
    val email: String,
    val code: String,
    @SerialName("device_token") val deviceToken: String,
    @SerialName("device_fp") val deviceFp: String,
)

@Serializable
data class LoginRequest(
    val identifier: String,
    val password: String,
    @SerialName("device_token") val deviceToken: String,
    @SerialName("device_fp") val deviceFp: String,
)

@Serializable
data class EmailRequest(val email: String, val lang: String = "en")

@Serializable
data class WithdrawRequest(
    @SerialName("amount_cents") val amountCents: Long,
    val method: String,
    val details: Map<String, String>,
)

@Serializable
data class ForgotRequest(val email: String, val lang: String)

@Serializable
data class PasswordRequest(val current: String, val new: String)

// GET /api/v1/notices?client=app. A notice is the site telling this person something happened to
// their own account: a credit that landed, a withdrawal that was decided. The site keeps seen state
// per client, so the app marks what it showed as seen by the app and leaves the site's own state be.
@Serializable
data class NoticeDto(
    val id: Long = 0,
    val kind: String = "",
    val title: String = "",
    @SerialName("title_ar") val titleAr: String = "",
    val body: String = "",
    @SerialName("body_ar") val bodyAr: String = "",
    // A site path, opened as sent. The app never rebuilds or parses it.
    val link: String = "",
    @SerialName("link_ar") val linkAr: String = "",
    @SerialName("created_at") val createdAt: Long = 0,
    @SerialName("seen_at") val seenAt: Long? = null,
    @SerialName("seen_here") val seenHere: Boolean = false,
    @SerialName("seen_site") val seenSite: Boolean = false,
    @SerialName("seen_app") val seenApp: Boolean = false,
) {
    fun title(arabic: Boolean): String = (if (arabic) titleAr else title).ifBlank { if (arabic) title else titleAr }
    fun body(arabic: Boolean): String = (if (arabic) bodyAr else body).ifBlank { if (arabic) body else bodyAr }
    fun link(arabic: Boolean): String = (if (arabic) linkAr else link).ifBlank { link }
}

// GET /api/v1/games/today. The server issues the round, so a claim can be refused when it is
// replayed, and it states the day's allowance so the app can show it rather than guess.
// The board the site dealt. The phone draws this deck as it arrives, so the board in the app is the
// board in the browser and the day's allowance is spent once, on whichever surface it was opened.
// Null at the cap: the site deals nothing more today and says so by leaving this out.
@Serializable
data class GameBoardDto(
    val id: String = "",
    val deck: List<String> = emptyList(),
    val pairs: Int = 0,
    @SerialName("points_per_board") val pointsPerBoard: Long = 0,
    @SerialName("used_today") val usedToday: Int = 0,
    val cap: Int = 0,
    @SerialName("dealt_at") val dealtAt: Long = 0,
    @SerialName("min_seconds") val minSeconds: Int = 0,
)

@Serializable
data class GameTodayDto(
    val game: String = "memory",
    @SerialName("round_id") val roundId: String = "",
    val board: GameBoardDto? = null,
    @SerialName("played_today") val playedToday: Int = 0,
    val cap: Int = 0,
    @SerialName("points_today") val pointsToday: Long = 0,
    @SerialName("points_per_board") val pointsPerBoard: Long = 0,
    @SerialName("move_limit") val moveLimit: Int = 0,
    @SerialName("seconds_limit") val secondsLimit: Int = 0,
)

@Serializable
data class GameClaimRequest(
    val game: String = "memory",
    @SerialName("round_id") val roundId: String = "",
    @SerialName("board_id") val boardId: String = "",
    val result: String = "won",
    val moves: Int = 0,
    val seconds: Int = 0,
)

// What the server says after a claim. `credited` is the only number the app may show as earned.
@Serializable
data class GameClaimDto(
    val credited: Long = 0,
    @SerialName("played_today") val playedToday: Int = 0,
    val cap: Int = 0,
    @SerialName("points_today") val pointsToday: Long = 0,
    val reason: String = "",
    // The site's own sentence for a refusal, in both languages. The app shows it as sent rather than
    // writing its own explanation of why a board did not count.
    val message: String = "",
    @SerialName("message_ar") val messageAr: String = "",
)

@Serializable
data class NoticesResponse(
    val ok: Boolean = false,
    val count: Int = 0,
    val notices: List<NoticeDto> = emptyList(),
)

@Serializable
data class StatusResponse(val status: String = "")

// POST /api/v1/auth/refresh. The old token keeps working for an hour after this, so a failed save
// does not sign anyone out on the spot.
@Serializable
internal data class RefreshResponse(
    val status: String = "",
    val token: String = "",
    @SerialName("expires_at") val expiresAt: Long = 0,
)

@Serializable
data class ErrorBody(val error: String = "", val message: String? = null)

@Serializable
internal data class AppVersionDto(
    @SerialName("version_name") val versionName: String,
    @SerialName("version_code") val versionCode: Int,
    @SerialName("min_version_code") val minVersionCode: Int,
    @SerialName("download_url") val downloadUrl: String,
    val size: Long,
    // What changed, straight from the release record. Optional: the endpoint may send null.
    val notes: String? = null,
)

@Serializable
internal data class DeleteAccountRequest(val password: String)

@Serializable
internal data class DeleteAccountPayload(
    val status: String = "", val error: String = "", val reason: String = "", val message: String = "",
    // Where the site sends someone whose account has no password: it emails a single-use link and
    // the account goes when that link is opened.
    @SerialName("delete_url") val deleteUrl: String = "",
    @SerialName("pending_count") val pendingCount: Int = 0,
    @SerialName("pending_cents") val pendingCents: Long = 0,
)

internal sealed interface DeleteAccountResult {
    data object Deleted : DeleteAccountResult
    // No password on this account: the deletion happens on the site's own page.
    data class NoPassword(val deleteUrl: String) : DeleteAccountResult
    data class Pending(val cents: Long, val count: Int, val message: String) : DeleteAccountResult
    data class Failed(val reason: String) : DeleteAccountResult
}

@Serializable
data class PayoutMethodDto(
    val key: String = "",
    @SerialName("min_cents") val minCents: Long = 0,
    @SerialName("fee_percent") val feePercent: Double = 0.0,
    // A flat fee for this method, in cents, when the site states one per method instead of at the
    // top level. Zero means it stated none here.
    @SerialName("fee_cents") val feeCents: Long = 0,
)

// GET /api/v1/surveys. `surveys` is the per-survey list, which the network does not publish, so it
// is empty today and may stay empty; `networks` are the openable entries. Nothing here states a
// number that the server did not state: points, reward_cents, minutes and rating arrive null when
// no source knows them, and the app then shows no number at all.
@Serializable
data class SurveysResponse(
    val surveys: List<SurveyItemDto> = emptyList(),
    val count: Int = 0,
    val networks: List<SurveyNetworkDto> = emptyList(),
    @SerialName("points_per_dollar") val pointsPerDollar: Long = 1000,
    val gate: SurveyGateDto? = null,
    @SerialName("lock_note") val lockNote: Localized? = null,
    val note: String = "",
)

// GET /api/v1/surveys?page=&per_page=. `items` is the paged list the site serves now: individual
// surveys and, at the end, one row per wall the app can open. The legacy arrays below are still read
// as a fallback for a payload that does not carry items yet.
@Serializable
data class SurveyListResponse(
    val items: List<SurveyRowDto> = emptyList(),
    // The network entries the site serves alongside the paged list. The web page draws its cards
    // from these, and a payload can carry them while `items` holds no network row at all, which is
    // what made the tab look empty while the site showed a working wall. Both are read; the rows
    // that reach the screen are `items` plus any network here that `items` did not already carry.
    val networks: List<SurveyNetworkDto> = emptyList(),
    val page: Int = 1,
    @SerialName("per_page") val perPage: Int = 10,
    val total: Int = 0,
    @SerialName("has_more") val hasMore: Boolean = false,
    @SerialName("points_per_dollar") val pointsPerDollar: Long = 1000,
    // The gate does not hide a list: the live payload serves the wall row with unlocked false and no
    // note at all. The note is what says the rows are locked, and it only appears when they are.
    val gate: SurveyGateDto? = null,
    @SerialName("lock_note") val lockNote: Localized? = null,
    // A machine code such as surveys_no_feed. Unknown values are informational only.
    val note: String = "",
)

@Serializable
data class SurveyRowDto(
    // "survey" is one survey, "network" is a wall the app opens. A wall row is never mixed into the
    // survey list: it sits at the bottom as its own labelled entry.
    val type: String = "survey",
    val id: String = "",
    val title: String = "",
    @SerialName("title_en") val titleEn: String = "",
    val name: String = "",
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("network_name") val networkName: String = "",
    @SerialName("network_slug") val networkSlug: String = "",
    // Absolute URL to the same asset the partners page uses, or null when the network has none. A
    // null logo means the name is printed as text, never a placeholder box.
    @SerialName("logo_url") val logoUrl: String? = null,
    // The site's one-line description of this row, when it sends one. Blank means the row has none.
    val description: Localized? = null,
    val points: Long? = null,
    val minutes: Int? = null,
    @SerialName("wall_url") val wallUrl: String = "",
    val locked: Boolean = false,
    val click: Boolean = false,
    @SerialName("offer_id") val offerId: String = "",
)

@Serializable
data class SurveyItemDto(
    val id: String = "",
    val name: String = "",
    @SerialName("name_en") val nameEn: String = "",
    val points: Long? = null,
    @SerialName("reward_cents") val rewardCents: Long? = null,
    val minutes: Int? = null,
    val rating: Double? = null,
    @SerialName("wall_url") val wallUrl: String = "",
    @SerialName("expires_at") val expiresAt: Long = 0,
    // A survey that cannot carry its own wall address asks for one per tap, and needs these three
    // to do it. Older payloads send none of them and the card simply has no click path.
    val slug: String = "",
    @SerialName("offer_id") val offerId: String = "",
    val click: Boolean = false,
)

// POST /api/v1/offers/<slug>/click: the tap that turns a survey into a wall address for this user.
@Serializable
data class ClickRequest(
    @SerialName("offer_id") val offerId: String = "",
)

@Serializable
data class ClickDto(
    val slug: String = "",
    val url: String = "",
    val offer: String = "",
)

@Serializable
data class SurveyNetworkDto(
    val id: String = "",
    val slug: String = "",
    val kind: String = "",
    val available: Boolean = false,
    val external: Boolean = false,
    val name: String = "",
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("offer_name") val offerName: String = "",
    // The network behind the entry, which is the name a person recognises on the card.
    @SerialName("network_name") val networkName: String = "",
    @SerialName("network_slug") val networkSlug: String = "",
    // The site's own one-line description of the entry, when it sends one. Never composed here.
    val description: Localized? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
    @SerialName("wall_url") val wallUrl: String = "",
    @SerialName("expires_at") val expiresAt: Long = 0,
    // The offer this tile opens, and whether opening it is a click away. Both come from the server.
    @SerialName("offer_id") val offerId: String = "",
    val points: Long? = null,
    @SerialName("reward_cents") val rewardCents: Long? = null,
    val minutes: Int? = null,
    val rating: Double? = null,
    val locked: Boolean = false,
    val click: Boolean = false,
)

// A network entry drawn as a list row, so the screen has one shape to render whether the row came
// from the paged list or from the network array beside it.
fun SurveyNetworkDto.asRow(): SurveyRowDto = SurveyRowDto(
    type = "network",
    id = id,
    title = name.ifBlank { offerName },
    titleEn = nameEn.ifBlank { offerName },
    name = name,
    nameEn = nameEn,
    networkName = networkName,
    networkSlug = networkSlug,
    logoUrl = logoUrl,
    description = description,
    points = points,
    minutes = minutes,
    wallUrl = wallUrl,
    locked = locked,
    click = click,
    offerId = offerId,
)

// `items` is the paged list and `networks` are the openable entries. A payload can carry one, the
// other, or both, so the screen reads the union: everything the server listed, in its own order,
// plus any network it did not also put in `items`.
fun surveyRowsFrom(items: List<SurveyRowDto>, networks: List<SurveyNetworkDto>): List<SurveyRowDto> {
    // The two arrays describe the same entry from different sides: the list row carries the label
    // and the address, the network entry carries the site's description and the network's name. A
    // row keeps its own values and takes from the network only what it does not have itself.
    val byId = networks.associateBy { it.id }
    val filled = items.map { row ->
        val net = if (row.type == "network") byId[row.id] else null
        if (net == null) {
            row
        } else {
            row.copy(
                networkName = row.networkName.ifBlank { net.networkName },
                networkSlug = row.networkSlug.ifBlank { net.networkSlug },
                logoUrl = row.logoUrl ?: net.logoUrl,
                description = row.description ?: net.description,
                points = row.points ?: net.points,
                minutes = row.minutes ?: net.minutes,
                wallUrl = row.wallUrl.ifBlank { net.wallUrl },
                locked = row.locked || net.locked,
                click = row.click || net.click,
            )
        }
    }
    val known = items.map { it.type + ":" + it.id }.toSet()
    return filled + networks.filter { "network:" + it.id !in known }.map { it.asRow() }
}

@Serializable
data class SurveyGateDto(
    val enabled: Boolean = false,
    val unlocked: Boolean = false,
    val hours: Int = 0,
    @SerialName("unlocked_until") val unlockedUntil: Long = 0,
    @SerialName("seconds_left") val secondsLeft: Long = 0,
)

@Serializable
data class WebSessionDto(
    val code: String = "",
    @SerialName("expires_in") val expiresIn: Int = 0,
)
