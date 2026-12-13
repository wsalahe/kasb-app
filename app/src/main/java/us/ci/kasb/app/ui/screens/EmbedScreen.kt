package us.ci.kasb.app.ui.screens

import android.app.Activity
import android.os.SystemClock
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.ads.AdConfig
import us.ci.kasb.app.EmbedPage
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.LocalStr

// A page from the site, inside the app: the games list and the surveys list. The app never loads
// either with its own token. It asks the server for a one-time code and the page trades that code
// for a session cookie of its own. A fresh code is minted for every open, and the retry mints
// another one, because a code is single use and expires in a minute.
@Composable
fun EmbedScreen(vm: AppViewModel, page: EmbedPage) {
    val s = LocalStr.current
    val title = when (page) {
        EmbedPage.Games -> s.gamesTitle
        EmbedPage.Surveys -> s.surveysTitle
        EmbedPage.Learn -> s.learn
        EmbedPage.Faq -> s.faq
        EmbedPage.Terms -> s.terms
        EmbedPage.Privacy -> s.privacy
    }
    val expectedPath = when (page) {
        EmbedPage.Games -> "/games"
        EmbedPage.Surveys -> "/surveys"
        EmbedPage.Learn -> "/learn"
        EmbedPage.Faq -> "/faq"
        EmbedPage.Terms -> "/terms"
        EmbedPage.Privacy -> "/privacy"
    }
    var failed by remember { mutableStateOf(false) }
    val url = vm.embedUrl
    val blocked = vm.embedFailed || vm.embedMissed || failed
    val context = LocalContext.current
    // The interstitial belongs to the games list only, and only on the way out of it. It is loaded
    // while the list is open, so leaving never waits on a request.
    var interstitial by remember { mutableStateOf<InterstitialAd?>(null) }
    LaunchedEffect(page) {
        if (page == EmbedPage.Games && AdConfig.ENABLED) {
            InterstitialAd.load(
                context,
                AdConfig.INTERSTITIAL_UNIT,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitial = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitial = null
                    }
                },
            )
        }
    }
    // Leave, with the ad if one is ready: the screen goes back when the ad closes, so a tap never
    // lands on a screen that is being covered.
    val leave: () -> Unit = {
        val ad = interstitial
        val activity = context.findActivity()
        interstitial = null
        if (ad != null && activity != null) {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    vm.back()
                }

                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    vm.back()
                }
            }
            ad.show(activity)
        } else {
            vm.back()
        }
    }
    Column(Modifier.fillMaxSize().background(Kasb.Ink)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = Kasb.Text,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { leave() }) {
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
                        vm.mintEmbedSession()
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
                    // The first page that finishes decides whether the handover worked: the page
                    // it was sent to is the only landing that counts.
                    val landed = remember { booleanArrayOf(false) }
                    // Nothing is painted over the app's own background until the page has
                    // something to show, so a slow section never looks like a black screen.
                    var painted by remember(url) { mutableStateOf(false) }
                    val openedAt = remember(url) { SystemClock.elapsedRealtime() }
                    if (!painted) {
                        CircularProgressIndicator(
                            color = Kasb.Violet,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp).align(Alignment.Center),
                        )
                    }
                    AndroidView(
                        modifier = Modifier.fillMaxSize().alpha(if (painted) 1f else 0f),
                        factory = { context ->
                            val view = EmbedCache.get(page) {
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
                                    // The site's own headers decide what may be reused: its embed
                                    // documents are no-store, its CSS revalidates with an ETag. The
                                    // app neither overrides that nor refetches every stylesheet.
                                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    settings.setSupportZoom(false)
                                    // The user agent is left alone on purpose: the pages read it to
                                    // decide what a phone is shown.
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    webChromeClient = WebChromeClient()
                                    // The document's own backdrop is the app's colour, so no frame
                                    // between the tap and the paint is ever black.
                                    setBackgroundColor(android.graphics.Color.parseColor("#08080C"))
                                }
                            }
                            // A reused view still needs this open's callbacks and this open's URL:
                            // the client closes over the state of the screen showing it.
                            view.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val target = request?.url ?: return true
                                        // https only, so a page cannot pivot the app elsewhere.
                                        return target.scheme?.lowercase() != "https"
                                    }

                                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                                        painted = true
                                        if (us.ci.kasb.app.BuildConfig.DEBUG) {
                                            android.util.Log.i(
                                                "KasbPerf",
                                                "$page first paint ${SystemClock.elapsedRealtime() - openedAt}ms",
                                            )
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, address: String?) {
                                        if (us.ci.kasb.app.BuildConfig.DEBUG) {
                                            android.util.Log.i(
                                                "KasbEmbed",
                                                "finished url=$address landed=${landed[0]}",
                                            )
                                        }
                                        painted = true
                                        if (us.ci.kasb.app.BuildConfig.DEBUG) {
                                            android.util.Log.i(
                                                "KasbPerf",
                                                "$page finished ${SystemClock.elapsedRealtime() - openedAt}ms",
                                            )
                                        }
                                        if (landed[0]) return
                                        // A trailing slash is the same page, so trim it before
                                        // deciding: "/surveys/" must count as "/surveys".
                                        val path = Uri.parse(address.orEmpty()).path.orEmpty().trimEnd('/')
                                        // The Arabic pages live under /ar, so the landing only has
                                        // to end with the path this screen expects.
                                        if (path.endsWith(expectedPath)) {
                                            landed[0] = true
                                        } else {
                                            // A code the site would not take lands on its sign-in
                                            // page, or on the offers list. Neither is this screen.
                                            vm.embedMissedLanding()
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame == true) failed = true
                                    }

                                    // The site answers a request that carried no valid session with
                                    // 401 and x-kasb-auth: required, and that body is one line of
                                    // nothing. Without this the path still looks right, the screen
                                    // counts the handover as done, and he is left on a blank page.
                                    // Every error is logged with its URL, main frame or not, because
                                    // a page shell can arrive 200 while its own data call is refused.
                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: WebResourceResponse?,
                                    ) {
                                        val status = errorResponse?.statusCode ?: 0
                                        val authRequired = errorResponse?.responseHeaders
                                            ?.entries
                                            ?.firstOrNull { it.key.equals("x-kasb-auth", true) }
                                            ?.value
                                        if (us.ci.kasb.app.BuildConfig.DEBUG) {
                                            android.util.Log.i(
                                                "KasbEmbed",
                                                "http $status main=${request?.isForMainFrame == true} " +
                                                    "auth=$authRequired url=${request?.url}",
                                            )
                                        }
                                        if (request?.isForMainFrame != true) return
                                        if (status == 401 ||
                                            authRequired?.equals("required", true) == true
                                        ) {
                                            failed = true
                                        }
                                    }
                            }
                            view.loadUrl(url)
                            view
                        },
                        onRelease = { view ->
                            // Kept, not destroyed: the next visit to this section reuses it.
                            view.stopLoading()
                        },
                    )
                }
            }
        }
    }
}

// The activity behind a composable's context, for showing a full-screen ad.
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
