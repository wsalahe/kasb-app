package us.ci.kasb.app.ui.screens

import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.LocalStr

// The games page, inside the app. The app never loads the page with its own token: it asks the
// server for a one-time code and the page trades that code for a session cookie of its own. A
// fresh code is minted for every open, and the retry mints another one, because a code is single
// use and expires in a minute.
@Composable
fun GamesScreen(vm: AppViewModel) {
    val s = LocalStr.current
    var failed by remember { mutableStateOf(false) }
    val url = vm.gamesUrl
    val blocked = vm.gamesFailed || vm.gamesSignedOut || failed
    Column(Modifier.fillMaxSize().background(Kasb.Ink)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                s.gamesTitle,
                style = MaterialTheme.typography.titleMedium,
                color = Kasb.Text,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { vm.back() }) {
                Icon(Icons.Filled.Close, contentDescription = s.close, tint = Kasb.Text)
            }
        }
        if (blocked) {
            // A plain retry, and nothing else: it mints a new code and loads the page again.
            Box(Modifier.padding(16.dp).fillMaxWidth()) {
                Column {
                    ErrorNote(s.wallFailed)
                    Spacer(Modifier.height(12.dp))
                    GhostButton(s.updateRetry, {
                        failed = false
                        vm.mintGamesSession()
                    })
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                blocked -> Unit
                url.isBlank() -> CircularProgressIndicator(
                    color = Kasb.Violet,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp).align(Alignment.Center),
                )
                else -> key(url) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            WebView(context).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                // Same restrictions the offer walls get: no file access, no content
                                // access, no location, no popups, no mixed content, no JavaScript
                                // bridge. The page is the site's own, but it is still a page.
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.setGeolocationEnabled(false)
                                settings.javaScriptCanOpenWindowsAutomatically = false
                                settings.setSupportMultipleWindows(false)
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.setSupportZoom(false)
                                // The user agent is left alone on purpose: the page reads it to
                                // decide which offers a phone is shown.
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                webChromeClient = WebChromeClient()
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val target = request?.url ?: return true
                                        // https only, so the page cannot pivot the app elsewhere.
                                        return target.scheme?.lowercase() != "https"
                                    }

                                    override fun onPageFinished(view: WebView?, address: String?) {
                                        // A code the site will not take is answered with its own
                                        // sign-in page. Say it plainly and offer a fresh code.
                                        val landed = address.orEmpty()
                                        if (landed.contains("/login") || landed.contains("/signup")) {
                                            vm.gamesLandedSignedOut()
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame == true) failed = true
                                    }
                                }
                                loadUrl(url)
                            }
                        },
                        onRelease = { view ->
                            view.stopLoading()
                            view.loadUrl("about:blank")
                            view.destroy()
                        },
                    )
                }
            }
        }
    }
}
