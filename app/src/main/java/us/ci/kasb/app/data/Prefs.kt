package us.ci.kasb.app.data

import android.content.Context
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import kotlinx.serialization.json.Json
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
                editor.remove("token_sealed").remove("account_snapshot")
            } else {
                try {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.ENCRYPT_MODE, keyStoreKey())
                    val sealed = cipher.iv + cipher.doFinal(value.toByteArray())
                    editor.putString("token_sealed", Base64.encodeToString(sealed, Base64.NO_WRAP))
                } catch (e: Exception) {
                    editor.remove("token_sealed").remove("account_snapshot")
                }
            }
            editor.apply()
        }

    private fun binding(token: String): String = Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP,
    )

    fun readSnapshot(): AccountSnapshot? {
        val current = token ?: return null
        val encoded = sp.getString("account_snapshot", null) ?: return null
        return runCatching {
            val raw = Base64.decode(encoded, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, keyStoreKey(), javax.crypto.spec.GCMParameterSpec(128, raw, 0, 12))
            cipher.updateAAD("kasb.account-snapshot.v1".toByteArray())
            val decoded = cipher.doFinal(raw, 12, raw.size - 12).toString(Charsets.UTF_8)
            Json.decodeFromString(AccountSnapshot.serializer(), decoded).takeIf { it.tokenBinding == binding(current) }
        }.getOrNull()
    }

    fun cacheSnapshot(balanceCents: Long, entries: List<LedgerEntry>) {
        val current = token ?: return
        runCatching {
            val snapshot = AccountSnapshot(binding(current), System.currentTimeMillis(), balanceCents,
                entries.take(20).map { it.copy(note = "") })
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, keyStoreKey())
            cipher.updateAAD("kasb.account-snapshot.v1".toByteArray())
            val bytes = Json.encodeToString(AccountSnapshot.serializer(), snapshot).toByteArray(Charsets.UTF_8)
            val sealed = Base64.encodeToString(cipher.iv + cipher.doFinal(bytes), Base64.NO_WRAP)
            sp.edit().putString("account_snapshot", sealed).apply()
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

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(value) { sp.edit().putBoolean("onboarded", value).apply() }

    var lastUpdatePrompt: String
        get() = sp.getString("last_update_prompt", "") ?: ""
        set(value) { sp.edit().putString("last_update_prompt", value).apply() }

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
