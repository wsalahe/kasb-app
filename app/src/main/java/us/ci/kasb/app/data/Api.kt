package us.ci.kasb.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class Api(private val base: String, private val prefs: Prefs) {

    sealed class Res<out T> {
        data class Ok<T>(val value: T) : Res<T>()
        data class Err(val code: String, val status: Int = 0) : Res<Nothing>()
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
    private val media = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Pair(0, "")
            }
        }

    private fun errorCode(status: Int, body: String): String {
        if (status == 0) return "network"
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
        var reply = raw(method, path, body, auth)
        if (method == "GET" && (reply.first == 0 || reply.first in listOf(502, 503, 504))) {
            delay(600)
            reply = raw(method, path, body, auth)
        }
        val (status, text) = reply
        if (status in 200..299) {
            return try {
                Res.Ok(decode(text))
            } catch (e: Exception) {
                Res.Err("parse", status)
            }
        }
        return Res.Err(errorCode(status, text), status)
    }

    // The update check talks to GitHub, not to Kasb, and it is allowed to fail silently.
    suspend fun latestRelease(): Res<ReleaseDto> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/wsalahe/kasb-app/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Res.Err("http_${response.code}", response.code)
                } else {
                    val body = response.body?.string() ?: ""
                    try {
                        Res.Ok(json.decodeFromString(ReleaseDto.serializer(), body))
                    } catch (e: Exception) {
                        Res.Err("parse", response.code)
                    }
                }
            }
        } catch (e: Exception) {
            Res.Err("network", 0)
        }
    }

    suspend fun config(): Res<ConfigResponse> = call("GET", "/config", null, false) {
        json.decodeFromString(ConfigResponse.serializer(), it)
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

    suspend fun logout(token: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(base + "/auth/logout")
            .header("Authorization", "Bearer $token")
            .post("".toRequestBody(media)).build()
        try {
            client.newCall(request).execute().close()
        } catch (ex: java.io.IOException) {
            // The local token is already cleared. Do not auto-retry writes.
        }
    }

    suspend fun me(): Res<MeResponse> = call("GET", "/me", null, true) {
        json.decodeFromString(MeResponse.serializer(), it)
    }

    suspend fun forgot(req: ForgotRequest): Res<StatusResponse> = call(
        "POST", "/auth/forgot", json.encodeToString(ForgotRequest.serializer(), req), false
    ) { json.decodeFromString(StatusResponse.serializer(), it) }

    suspend fun updateUsername(username: String): Res<MeResponse> = call(
        "PATCH", "/me", json.encodeToString(UsernameRequest.serializer(), UsernameRequest(username)), true
    ) { json.decodeFromString(MeResponse.serializer(), it) }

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

    suspend fun offers(): Res<OffersResponse> = call("GET", "/offers", null, true) {
        json.decodeFromString(OffersResponse.serializer(), it)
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

    suspend fun referral(): Res<ReferralResponse> = call("GET", "/referral", null, true) {
        json.decodeFromString(ReferralResponse.serializer(), it)
    }
}
