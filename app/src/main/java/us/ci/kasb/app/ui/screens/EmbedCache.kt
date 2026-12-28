package us.ci.kasb.app.ui.screens

import android.webkit.WebView
import us.ci.kasb.app.EmbedPage

// One WebView per section, kept after the first visit. Creating a WebView and starting its
// renderer is a large part of the cold cost, so a second visit reuses the same one: only the page
// itself is fetched, and the section opens on a warm renderer instead of a black rectangle.
internal object EmbedCache {
    private val views = mutableMapOf<EmbedPage, WebView>()

    fun get(page: EmbedPage, create: () -> WebView): WebView = views.getOrPut(page) { create() }

    // Every page at once, for a sign-out or a deleted account: a kept WebView holds the site's
    // cookies and its signed-in state in memory as well as on disk.
    fun clear() {
        views.keys.toList().forEach { drop(it) }
    }

    fun drop(page: EmbedPage) {
        views.remove(page)?.let { view ->
            runCatching {
                view.stopLoading()
                view.loadUrl("about:blank")
                view.destroy()
            }
        }
    }
}
