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

    // Where a build may come from. The site URL is what every build up to 1.2.47 was pinned to and
    // it now answers a redirect, so it stays for one release cycle; the GitHub release asset and the
    // host it redirects to are where the file actually lives since Google flagged the site domain
    // for serving an APK. A payload naming anything else is rejected, and so is a download.
    const val APK_URL = "https://kasb.us.ci/download/apk"
    private const val RELEASE_PREFIX = "https://github.com/wsalahe/kasb-app/releases/download/"
    private const val ASSET_PREFIX = "https://objects.githubusercontent.com/"
    const val MAX_APK_BYTES = 26_214_400L

    fun allowedDownload(url: String): Boolean =
        url == APK_URL || url.startsWith(RELEASE_PREFIX) || url.startsWith(ASSET_PREFIX)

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
            it.minVersionCode in 0..it.versionCode && allowedDownload(it.downloadUrl) &&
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
        installed < info.minVersionCode -> UpdateGate.Required(info.versionName, info.downloadUrl, info.size)
        else -> UpdateGate.Ready
    }
}
