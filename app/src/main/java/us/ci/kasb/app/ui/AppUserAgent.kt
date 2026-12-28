package us.ci.kasb.app.ui

import android.webkit.WebSettings
import android.webkit.WebView
import us.ci.kasb.app.BuildConfig

// The site tells an app visit from a browser visit by the user agent: a request that carries
// KasbApp/ is attributed to the APK channel. The suffix goes after the browser's own string and
// changes nothing in front of it, so a page that reads the user agent to decide what a phone is
// shown still sees the same Chrome and Android version it saw before.
object AppUserAgent {
    const val TOKEN = "KasbApp"

    fun withSuffix(base: String, versionName: String = BuildConfig.VERSION_NAME): String =
        base.trim().trimEnd(';').trim() + " " + TOKEN + "/" + versionName

    // Applied once, when the WebView is made. A second call would repeat the suffix, so a string
    // that already carries it is left as it is.
    fun applyTo(view: WebView) {
        val settings = view.settings
        val current = settings.userAgentString
        if (current != null && current.contains("$TOKEN/")) return
        val base = current ?: WebSettings.getDefaultUserAgent(view.context)
        settings.userAgentString = withSuffix(base)
    }
}
