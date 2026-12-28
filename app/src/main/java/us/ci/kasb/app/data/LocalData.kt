package us.ci.kasb.app.data

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// Everything the app puts on the device outside its prefs file. Signing out or deleting an account
// has to take all of it: a person who deletes their account and then finds the site still signed in
// inside a WebView, or a copy of their balance left in a cached image, has been told something
// untrue. The WebView calls run on the main thread because the platform requires it; the file
// deletes run off it.
object LocalData {
    suspend fun clear(context: Context) {
        withContext(Dispatchers.Main) {
            runCatching { CookieManager.getInstance().removeAllCookies(null) }
            runCatching { CookieManager.getInstance().flush() }
            runCatching { WebStorage.getInstance().deleteAllData() }
            runCatching {
                val view = WebView(context)
                view.clearCache(true)
                view.clearFormData()
                view.destroy()
            }
        }
        withContext(Dispatchers.IO) {
            // A downloaded update is an app for the next account to install, and the image cache
            // holds pictures of this one's screens.
            deleteTree(File(context.cacheDir, "updates"))
            deleteTree(File(context.cacheDir, "image_cache"))
            // The WebView's own directory keeps what the calls above do not reach: service worker
            // scripts and their cached pages, which are rendered with the account's own numbers
            // when the page was served. The directory itself stays, so the next page has somewhere
            // to go.
            val webViewDir = File(context.filesDir.parentFile, "app_webview")
            listOf("Service Worker", "CacheStorage", "databases", "Local Storage", "IndexedDB")
                .forEach { deleteTree(File(webViewDir, it)) }
        }
    }

    private fun deleteTree(target: File) {
        runCatching {
            if (target.isDirectory) target.listFiles()?.forEach { deleteTree(it) }
            target.delete()
        }
    }
}
