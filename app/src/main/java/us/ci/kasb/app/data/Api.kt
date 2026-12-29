package us.ci.kasb.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class Api(private val base: String, private val prefs: Prefs) {

    sealed class Res<out T> {
        data class Ok<T>(val value: T) : Res<T>()
        // The body is kept so a refusal that carries its own sentence (a locked clickout, for one)
        // can show the server's words instead of a generic failure.
        data class Err(val code: String, val status: Int = 0, val body: String = "") : Res<Nothing>()
    }

    private val json = wire

    companion object {
        // The one JSON the app reads the wire with. Unknown keys are ignored, which is what lets the
        // site add a field without breaking an installed build.
        val wire = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
            // The site writes a refusal's reason and sentence as null on a successful claim. Without
            // this, that null would fail the whole decode and a credited board would read as a failed
            // claim in the app, so a null for a field with a default takes the default.
            coerceInputValues = true
        }

        // The exact decode the app performs on /api/v1/config, so a test can feed it a payload the
        // site actually served instead of a hand-written one.
        fun decodeConfig(body: String): ConfigResponse =
            wire.decodeFromString(ConfigResponse.serializer(), body)

        fun decodeClaim(body: String): GameClaimDto =
            wire.decodeFromString(GameClaimDto.serializer(), body)
    }
    private val media = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private suspend fun raw(method: String, path: String, body: String?, auth: Boolean): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            try {
                val builder = Request.Builder().url(base + path).header("Accept", "application/json")
                if (method == "GET") builder.get() else builder.method(method, (body ?: "").toRequestBody(media))
                if (auth) prefs.token?.let { builder.header("Authorization", "Bearer $it") }
                client.newCall(builder.build()).execute().use { response ->
                    Pair(response.code, response.body?.string() ?: "")
                }
            } catch (e: Exception) {
                Pair(0, "")
            }
        }

    // A refusal that says the account still needs its date of birth and country. It arrives in two
    // shapes, one from a click and one from a claim, and both mean the same state to the app.
    fun gateFrom(body: String): Pair<String, String>? = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        if (root["profile_required"]?.jsonPrimitive?.booleanOrNull != true) return null
        val note = root["note"]?.jsonPrimitive?.contentOrNull
            ?: root["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val noteAr = root["note_ar"]?.jsonPrimitive?.contentOrNull
            ?: root["message_ar"]?.jsonPrimitive?.contentOrNull.orEmpty()
        note to noteAr
    }.getOrNull()

    private fun errorCode(status: Int, body: String): String {
        if (status == 0) return "network"
        // The gate is a state the screens draw, so it gets its own code rather than a status number
        // the app would show as a raw failure.
        if (status == 403 && gateFrom(body) != null) return "profile_required"
        return try {
            val parsed = json.decodeFromString(ErrorBody.serializer(), body)
            parsed.error.ifBlank { "http_$status" }
        } catch (e: Exception) {
            "http_$status"
        }
    }

    private suspend fun <T> call(
        method: String,
        path: String,
        body: String?,
        auth: Boolean,
        decode: (String) -> T,
    ): Res<T> {
        val (status, text) = raw(method, path, body, auth)
        if (status in 200..299) {
            return try {
                Res.Ok(decode(text))
            } catch (e: Exception) {
                Res.Err("parse", status)
            }
        }
        return Res.Err(errorCode(status, text), status, text)
    }

    private val updateClient = client.newBuilder()
        .callTimeout(8, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    // Public first-party metadata; this request never carries a session token.
    internal suspend fun latestVersion(): AppVersionDto? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(base + "/app-version")
                .header("Accept", "application/json").get().build()
            updateClient.newBuilder().followRedirects(false).build().newCall(request).execute().use { response ->
                val body = response.body
                if (!response.isSuccessful || body == null || body.source().request(4097)) null
                else json.decodeFromString(AppVersionDto.serializer(), body.string())
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { null }
    }

    suspend fun config(): Res<ConfigResponse> = call("GET", "/config", null, false) {
        decodeConfig(it)
    }

    suspend fun signup(req: SignupRequest): Res<StatusResponse> = call(
        "POST", "/auth/signup", json.encodeToString(SignupRequest.serializer(), req), false
    ) { json.decodeFromString(StatusResponse.serializer(), it) }

    suspend fun verify(req: VerifyRequest): Res<AuthResponse> = call(
        "POST", "/auth/verify", json.encodeToString(VerifyRequest.serializer(), req), false
    ) { json.decodeFromString(AuthResponse.serializer(), it) }

    suspend fun resend(req: EmailRequest): Res<StatusResponse> = call(
        "POST", "/auth/resend", json.encodeToString(EmailRequest.serializer(), req), false
    ) { json.decodeFromString(StatusResponse.serializer(), it) }

    suspend fun login(req: LoginRequest): Res<AuthResponse> = call(
        "POST", "/auth/login", json.encodeToString(LoginRequest.serializer(), req), false
    ) { json.decodeFromString(AuthResponse.serializer(), it) }

    suspend fun logout(): Res<StatusResponse> = call("POST", "/auth/logout", null, true) {
        json.decodeFromString(StatusResponse.serializer(), it)
    }

    internal suspend fun refresh(): Res<RefreshResponse> = call("POST", "/auth/refresh", null, true) {
        json.decodeFromString(RefreshResponse.serializer(), it)
    }

    suspend fun me(): Res<MeResponse> = call("GET", "/me", null, true) {
        json.decodeFromString(MeResponse.serializer(), it)
    }

    suspend fun forgot(req: ForgotRequest): Res<StatusResponse> = call(
        "POST", "/auth/forgot", json.encodeToString(ForgotRequest.serializer(), req), false
    ) { json.decodeFromString(StatusResponse.serializer(), it) }

    internal suspend fun deleteAccount(password: String): DeleteAccountResult {
        val (status, text) = raw("POST", "/me/delete",
            json.encodeToString(DeleteAccountRequest.serializer(), DeleteAccountRequest(password)), true)
        val payload = runCatching { json.decodeFromString(DeleteAccountPayload.serializer(), text) }.getOrNull()
        return when {
            status == 200 && payload?.status == "deleted" -> DeleteAccountResult.Deleted
            status == 409 && payload?.error == "no_password_set" ->
                DeleteAccountResult.NoPassword(payload.deleteUrl)
            status == 409 && payload?.reason == "pending_withdrawal" ->
                DeleteAccountResult.Pending(payload.pendingCents, payload.pendingCount, payload.message)
            else -> DeleteAccountResult.Failed(payload?.error?.takeIf { it.isNotBlank() } ?: "network")
        }
    }

    suspend fun changePassword(req: PasswordRequest): Res<StatusResponse> = call(
        "POST", "/me/password", json.encodeToString(PasswordRequest.serializer(), req), true
    ) { json.decodeFromString(StatusResponse.serializer(), it) }

    suspend fun balance(): Res<BalanceResponse> = call("GET", "/balance", null, true) {
        json.decodeFromString(BalanceResponse.serializer(), it)
    }

    suspend fun ledger(before: Long = 0): Res<LedgerResponse> =
        call("GET", if (before > 0) "/ledger?before=$before" else "/ledger", null, true) {
            json.decodeFromString(LedgerResponse.serializer(), it)
        }

    // The site does the ordering and the narrowing. The app asks for what he picked and draws the
    // list exactly as it comes back, so the app and the site can never drift apart.
    suspend fun offers(sort: String = "", type: String = "", device: String = ""): Res<OffersResponse> {
        val query = listOfNotNull(
            sort.takeIf { it.isNotBlank() }?.let { "sort=" + it },
            type.takeIf { it.isNotBlank() }?.let { "type=" + it },
            device.takeIf { it.isNotBlank() }?.let { "device=" + it },
        ).joinToString("&")
        return call("GET", if (query.isEmpty()) "/offers" else "/offers?" + query, null, true) {
            json.decodeFromString(OffersResponse.serializer(), it)
        }
    }

    // The surveys payload: the per-survey list (empty, the network publishes none) and the openable
    // entries with signed wall links that carry an expiry.
    suspend fun surveys(): Res<SurveysResponse> = call("GET", "/surveys", null, true) {
        json.decodeFromString(SurveysResponse.serializer(), it)
    }

    // A one-time web session for the games page the app shows inside itself. The code is what the
    // page trades for a cookie, so the app's own token never appears in a URL or in the page.
    // The networks Kasb actually carries, from the site's own partners list. It is not the offers
    // inventory: a network with nothing open today still belongs on this list. The site answers
    // either with a bare array or with the array inside an object, so both are read here.
    suspend fun partners(): Res<PartnersResponse> = call("GET", "/partners", null, true) { body ->
        val text = body.trim()
        if (text.startsWith("[")) {
            PartnersResponse(partners = json.decodeFromString(ListSerializer(PartnerDto.serializer()), text))
        } else {
            json.decodeFromString(PartnersResponse.serializer(), text)
        }
    }

    // The game's round and the day's allowance, both from the server. Without a round from here the
    // app has nothing to claim against, so a missing endpoint simply leaves the game switched off.
    suspend fun gameToday(): Res<GameTodayDto> = call("GET", "/games/today", null, true) {
        json.decodeFromString(GameTodayDto.serializer(), it)
    }

    suspend fun claimGame(req: GameClaimRequest): Res<GameClaimDto> = call(
        "POST", "/games/claim", json.encodeToString(GameClaimRequest.serializer(), req), true
    ) {
        json.decodeFromString(GameClaimDto.serializer(), it)
    }

    // Notices are asked for as the app, always: without client=app the server treats the caller as
    // the site and the same notice keeps coming back.
    suspend fun notices(limit: Int = 20): Res<NoticesResponse> =
        call("GET", "/notices?client=app&limit=" + limit, null, true) {
            json.decodeFromString(NoticesResponse.serializer(), it)
        }

    suspend fun markNoticeSeen(id: Long): Res<StatusResponse> = call(
        "POST", "/notices/seen", "{\"id\":" + id + ",\"client\":\"app\"}", true
    ) {
        json.decodeFromString(StatusResponse.serializer(), it)
    }

    suspend fun webSession(): Res<WebSessionDto> = call("POST", "/web-session", "{}", true) {
        json.decodeFromString(WebSessionDto.serializer(), it)
    }

    // The details step. The site takes a partial update and answers with the fresh profile, so the
    // app reads the gate's new state from the response instead of guessing that it cleared.
    suspend fun patchProfile(dob: String, country: String): Res<MeResponse> = call(
        "PATCH", "/me",
        json.encodeToString(ProfilePatch.serializer(), ProfilePatch(dob, country)), true
    ) { json.decodeFromString(MeResponse.serializer(), it) }

    // A survey marked click=true hands back its wall address per tap, for this user, and it is
    // short lived. Nothing about the address is rebuilt in the app.
    suspend fun offerClick(slug: String, offerId: String): Res<ClickDto> = call(
        "POST", "/offers/" + slug + "/click",
        json.encodeToString(ClickRequest.serializer(), ClickRequest(offerId)), true
    ) { json.decodeFromString(ClickDto.serializer(), it) }

    // One page of the surveys list: individual surveys and the wall rows, ten at a time.
    suspend fun surveysPage(page: Int, perPage: Int): Res<SurveyListResponse> =
        call("GET", "/surveys?page=" + page + "&per_page=" + perPage, null, true) {
            json.decodeFromString(SurveyListResponse.serializer(), it)
        }

    suspend fun wall(slug: String): Res<WallDto> = call("GET", "/offers/$slug", null, true) {
        json.decodeFromString(WallDto.serializer(), it)
    }

    suspend fun withdrawals(): Res<WithdrawalsResponse> = call("GET", "/withdrawals", null, true) {
        json.decodeFromString(WithdrawalsResponse.serializer(), it)
    }

    suspend fun requestWithdrawal(req: WithdrawRequest): Res<WithdrawResponse> = call(
        "POST", "/withdrawals", json.encodeToString(WithdrawRequest.serializer(), req), true
    ) { json.decodeFromString(WithdrawResponse.serializer(), it) }

    // Tells the site the gift was shown so it is never shown again. Safe to repeat: the site
    // answers cleared=false the second time.
    suspend fun giftShown(): Res<GiftShownResponse> = call("POST", "/gift/shown", "{}", true) {
        json.decodeFromString(GiftShownResponse.serializer(), it)
    }

    // Binds the token from an invite link. A token the site does not know, or one already used, is
    // a no-op there; nothing is credited until the invitee's first confirmed earning.
    suspend fun bindReferral(token: String): Res<StatusResponse> = call(
        "POST",
        "/referral/bind",
        json.encodeToString(BindReferralRequest.serializer(), BindReferralRequest(token)),
        true,
    ) {
        json.decodeFromString(StatusResponse.serializer(), it)
    }

    suspend fun referral(): Res<ReferralResponse> = call("GET", "/referral", null, true) {
        json.decodeFromString(ReferralResponse.serializer(), it)
    }
}
