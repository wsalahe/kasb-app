package us.ci.kasb.app.data

import android.content.Context
import android.provider.Settings
import java.security.SecureRandom

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("kasb", Context.MODE_PRIVATE)
    private val appContext = context.applicationContext

    var token: String?
        get() = sp.getString("token", null)
        set(value) {
            sp.edit().apply { if (value == null) remove("token") else putString("token", value) }.apply()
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

    // One random token per install, hashed on the server, so the one-account-per-phone rule
    // behaves the way it does on the web.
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
}
