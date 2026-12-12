package us.ci.kasb.app

import us.ci.kasb.app.data.AppVersionDto

internal sealed interface UpdateGate {
    data object Checking : UpdateGate
    data object Ready : UpdateGate
    data object Unavailable : UpdateGate
    data class Required(val version: String, val url: String) : UpdateGate
}

internal object UpdatePolicy {
    const val APK_URL = "https://kasb.us.ci/download/apk"
    private const val GRACE_MS = 15L * 60 * 1000
    private val versionPattern = Regex("(0|[1-9][0-9]{0,3})\\.(0|[1-9][0-9]?)\\.(0|[1-9][0-9]?)")

    fun versionCode(name: String): Int? {
        val p = versionPattern.matchEntire(name)?.groupValues ?: return null
        return p[1].toInt() * 10000 + p[2].toInt() * 100 + p[3].toInt()
    }

    fun validate(info: AppVersionDto): AppVersionDto? = info.takeIf {
        it.versionCode > 0 && versionCode(it.versionName) == it.versionCode &&
            it.minVersionCode in 0..it.versionCode && it.downloadUrl == APK_URL && it.size in 1..26_214_400
    }

    fun decide(installed: Int, info: AppVersionDto?, wallAgeMs: Long, elapsedAgeMs: Long): UpdateGate {
        if (info == null) return UpdateGate.Unavailable
        if (installed < info.minVersionCode) return UpdateGate.Required(info.versionName, APK_URL)
        return if (wallAgeMs in 0..GRACE_MS && elapsedAgeMs in 0..GRACE_MS) UpdateGate.Ready else UpdateGate.Unavailable
    }
}
