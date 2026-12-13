package us.ci.kasb.app

import us.ci.kasb.app.data.AppVersionDto

internal sealed interface UpdateGate {
    data object Checking : UpdateGate
    data object Ready : UpdateGate
    data object Unavailable : UpdateGate
    data class Required(val version: String, val url: String, val size: Long = 0) : UpdateGate
}

internal object UpdatePolicy {
    // A newer build the server offers but does not require. Carries everything the card needs, so
    // the screen never has to re-derive it.
    data class Optional(val version: String, val notes: String?, val size: Long, val url: String)

    // The only place a build may come from. A payload that names any other URL is rejected, and
    // the downloader refuses anything that is not on this host.
    const val APK_URL = "https://kasb.us.ci/download/apk"
    const val MAX_APK_BYTES = 26_214_400L

    // How long a validated answer stays usable when the endpoint cannot be reached. Every
    // foreground replaces it with a fresh one; until then a known floor still blocks.
    const val CACHE_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    private val versionPattern = Regex("(0|[1-9][0-9]{0,3})\\.(0|[1-9][0-9]?)\\.(0|[1-9][0-9]?)")

    fun versionCode(name: String): Int? {
        val p = versionPattern.matchEntire(name)?.groupValues ?: return null
        return p[1].toInt() * 10000 + p[2].toInt() * 100 + p[3].toInt()
    }

    fun validate(info: AppVersionDto): AppVersionDto? = info.takeIf {
        it.versionCode > 0 && versionCode(it.versionName) == it.versionCode &&
            it.minVersionCode in 0..it.versionCode && it.downloadUrl == APK_URL &&
            it.size in 1..MAX_APK_BYTES
    }

    // Only a positive answer blocks: the server said this build is below the floor it requires.
    // A check that could not be made never locks a working install out, and a cached answer
    // still enforces a floor the server named earlier.
    // Offered only when the installed build is older than the published one and still at or above
    // the floor: below the floor the gate blocks instead.
    fun optional(installed: Int, info: AppVersionDto?): Optional? = when {
        info == null -> null
        installed < info.minVersionCode -> null
        installed < info.versionCode -> Optional(info.versionName, info.notes, info.size, info.downloadUrl)
        else -> null
    }

    fun decide(installed: Int, info: AppVersionDto?): UpdateGate = when {
        info == null -> UpdateGate.Unavailable
        installed < info.minVersionCode -> UpdateGate.Required(info.versionName, APK_URL, info.size)
        else -> UpdateGate.Ready
    }
}
