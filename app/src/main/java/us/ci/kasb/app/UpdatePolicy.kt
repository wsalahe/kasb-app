package us.ci.kasb.app

import us.ci.kasb.app.data.ReleaseDto

internal sealed interface UpdateGate {
    data object Checking : UpdateGate
    data object Ready : UpdateGate
    data object Unavailable : UpdateGate
    data class Required(val tag: String, val url: String) : UpdateGate
}

internal data class ReleaseMinimum(val version: Long, val tag: String, val url: String)

internal object UpdatePolicy {
    private val versionPattern = Regex("v?(0|[1-9][0-9]{0,3})\\.(0|[1-9][0-9]{0,3})\\.(0|[1-9][0-9]{0,3})")
    private const val URL_PREFIX = "https://github.com/wsalahe/kasb-app/releases/download/"
    private const val GRACE_MS = 15L * 60 * 1000

    fun version(value: String): Long? {
        val parts = versionPattern.matchEntire(value)?.groupValues ?: return null
        return parts[1].toLong() * 100_000_000 + parts[2].toLong() * 10_000 + parts[3].toLong()
    }

    fun fromRelease(release: ReleaseDto): ReleaseMinimum? {
        if (release.prerelease || release.draft) return null
        return fromTagAndUrl(release.tagName, release.assets.firstOrNull { it.name == "app-release.apk" }?.downloadUrl ?: return null)
    }

    fun fromTagAndUrl(tag: String, url: String): ReleaseMinimum? {
        val parsed = version(tag) ?: return null
        if (url != "$URL_PREFIX$tag/app-release.apk") return null
        return ReleaseMinimum(parsed, tag, url)
    }

    fun decide(installed: Long, minimum: ReleaseMinimum?, wallAgeMs: Long, elapsedAgeMs: Long): UpdateGate {
        if (minimum == null) return UpdateGate.Unavailable
        if (installed < minimum.version) return UpdateGate.Required(minimum.tag, minimum.url)
        return if (wallAgeMs in 0..GRACE_MS && elapsedAgeMs in 0..GRACE_MS) UpdateGate.Ready else UpdateGate.Unavailable
    }
}
