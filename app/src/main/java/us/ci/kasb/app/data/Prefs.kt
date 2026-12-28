package us.ci.kasb.app.data

import android.content.Context
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("kasb", Context.MODE_PRIVATE)
    private val appContext = context.applicationContext

    // The session token never sits in plain text on disk. It is sealed with an AES-256-GCM key
    // that lives in the Android Keystore and cannot be exported, so a copy of the app's files
    // does not hand over a session. Backups are off in the manifest as well; this covers the rest.
    var token: String?
        get() = sp.getString("token_sealed", null)?.let { sealed ->
            try {
                val raw = Base64.decode(sealed, Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, keyStoreKey(), javax.crypto.spec.GCMParameterSpec(128, raw, 0, 12))
                String(cipher.doFinal(raw, 12, raw.size - 12))
            } catch (e: Exception) {
                null
            }
        }
        set(value) {
            val editor = sp.edit()
            if (value == null) {
                editor.remove("token_sealed")
                // The key that sealed the session has nothing left to open, so it goes with it.
                forgetSessionKey()
            } else {
                try {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.ENCRYPT_MODE, keyStoreKey())
                    val sealed = cipher.iv + cipher.doFinal(value.toByteArray())
                    editor.putString("token_sealed", Base64.encodeToString(sealed, Base64.NO_WRAP))
                } catch (e: Exception) {
                    editor.remove("token_sealed")
                }
            }
            // The session token is the one write that must not be lost if the process dies the
            // instant after sign-in, so it is committed rather than applied asynchronously.
            editor.commit()
        }

    // Signing out or deleting an account leaves nothing of the account behind. The language and
    // whether onboarding was seen belong to the phone, not to the account, so they stay; everything
    // else goes, including the device token and the Keystore key that sealed the session.
    fun wipe() {
        val keptLang = sp.getString("lang", "en") ?: "en"
        val keptOnboarded = sp.getBoolean("onboarded", false)
        sp.edit().clear().commit()
        sp.edit().putString("lang", keptLang).putBoolean("onboarded", keptOnboarded).commit()
        forgetSessionKey()
    }

    private fun forgetSessionKey() {
        runCatching {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (store.containsAlias(KEY_ALIAS)) store.deleteEntry(KEY_ALIAS)
        }
    }

    private fun keyStoreKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    var lang: String
        get() = sp.getString("lang", "en") ?: "en"
        set(value) { sp.edit().putString("lang", value).apply() }

    // The gift this account has already been shown. Kept locally because the site is only told
    // after the fact: if that call fails the card still never comes back, and the report is
    // retried on the next launch.
    var giftShownFor: String?
        get() = sp.getString("gift_shown_for", null)
        set(value) { sp.edit().putString("gift_shown_for", value).apply() }

    var giftReportPending: Boolean
        get() = sp.getBoolean("gift_report_pending", false)
        set(value) { sp.edit().putBoolean("gift_report_pending", value).apply() }

    // The referral token from an invite link. It outlives the launch it arrived in, because a
    // download today and a signup tomorrow still has to bind.
    var pendingReferralToken: String?
        get() = sp.getString("referral_token", null)
        set(value) { sp.edit().putString("referral_token", value).apply() }

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(value) { sp.edit().putBoolean("onboarded", value).apply() }

    internal fun rememberMinimum(info: AppVersionDto, wallMs: Long) {
        sp.edit()
            .putString("first_party_version", kotlinx.serialization.json.Json.encodeToString(AppVersionDto.serializer(), info))
            .putLong("first_party_wall", wallMs)
            .apply()
    }

    internal fun cachedMinimum(): AppVersionDto? = runCatching {
        val data = sp.getString("first_party_version", null) ?: return null
        us.ci.kasb.app.UpdatePolicy.validate(kotlinx.serialization.json.Json.decodeFromString(AppVersionDto.serializer(), data))
    }.getOrNull()

    // A stored answer older than the cache window is treated as no answer at all, so an install
    // that has not reached the server in a week asks again instead of trusting an old floor.
    internal fun cachedUpdateGate(installed: Int, wallMs: Long): us.ci.kasb.app.UpdateGate {
        val age = wallMs - sp.getLong("first_party_wall", 0)
        if (age < 0 || age > us.ci.kasb.app.UpdatePolicy.CACHE_MAX_AGE_MS) return us.ci.kasb.app.UpdateGate.Unavailable
        return us.ci.kasb.app.UpdatePolicy.decide(installed, cachedMinimum())
    }

    var pendingInvite: String
        get() = sp.getString("invite", "") ?: ""
        set(value) { sp.edit().putString("invite", value).apply() }

    val deviceToken: String
        get() {
            val existing = sp.getString("device_token", null)
            if (existing != null && existing.length >= 16) return existing
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            val fresh = bytes.joinToString("") { "%02x".format(it) }
            sp.edit().putString("device_token", fresh).apply()
            return fresh
        }

    val deviceFingerprint: String
        get() {
            val id = try {
                Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID) ?: ""
            } catch (e: Exception) {
                ""
            }
            return "android:${id}:${android.os.Build.MANUFACTURER}:${android.os.Build.MODEL}"
        }

    private companion object {
        const val KEY_ALIAS = "kasb_session_v1"
    }
}
