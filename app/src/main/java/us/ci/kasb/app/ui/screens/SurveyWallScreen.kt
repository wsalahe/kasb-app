package us.ci.kasb.app.ui.screens

import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.LocalStr

// The survey network's own wall, inside the app, signed with the account that is logged in. The
// address comes from the site with this account already in it; the app never builds one and never
// adds a parameter of its own. Points are credited by the site when the network posts back, so this
// screen's only job after a survey is to let the balance be read again.
//
// The WebView is created once and the address is loaded once, both remembered for the life of the
// screen. A rebuild of this composable, a state change or a rotation must never load the wall a
// second time: every load is a new session on their side, and a survey in progress would be lost
// under the person's finger.
@Composable
fun SurveyWallScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val context = LocalContext.current
    var url by rememberSaveable { mutableStateOf(vm.surveyWallUrl) }
    var failed by rememberSaveable { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    // The browser is offered once, automatically, the first time the wall refuses to load. A second
    // failure keeps the note and the buttons instead of throwing the person out again.
    var browserOffered by rememberSaveable { mutableStateOf(false) }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setSupportZoom(false)
            settings.builtInZoomControls = false
            webViewClient = object : WebViewClient() {
                // Every page of the wall stays inside the app: its own pages, its survey frames and
                // its redirects are the wall.
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean = false

                override fun onPageFinished(view: WebView, url: String) {
                    progress = 100
                }

                // An aged-out wall address answers 410 with x-kasb-link: expired. The address came
                // from the list, so the list is reloaded and the same row opened again with the
                // fresh one, rather than leaving the person on the site's expiry page.
                override fun onReceivedHttpError(
                    view: WebView,
                    request: WebResourceRequest,
                    errorResponse: WebResourceResponse,
                ) {
                    if (!request.isForMainFrame) return
                    val expired = errorResponse.statusCode == 410 ||
                        errorResponse.responseHeaders?.get("x-kasb-link").equals("expired", true)
                    if (expired) vm.onWallLinkExpired()
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    // A failed sub-resource is the network's business; only the page itself failing
                    // means the wall did not open.
                    if (request.isForMainFrame && !failed) {
                        failed = true
                        if (!browserOffered) {
                            browserOffered = true
                            vm.openSurveyWallInBrowser()
                        }
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    progress = newProgress
                }
            }
        }
    }

    LaunchedEffect(webView) {
        if (url.isNotBlank()) webView.loadUrl(url)
    }
    // A replaced address is the one case where the wall is loaded again: the old one had expired,
    // so nothing was in progress behind it.
    LaunchedEffect(vm.wallReloadKey) {
        if (vm.surveyWallUrl.isNotBlank() && vm.surveyWallUrl != url) {
            url = vm.surveyWallUrl
            failed = false
            progress = 0
            webView.loadUrl(url)
        }
    }
    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    // The system back button walks the wall's own history first, so a survey in progress is not
    // thrown away by a back press. Only at the wall's first page does it leave the screen.
    BackHandler {
        if (webView.canGoBack()) webView.goBack() else vm.closeSurveyWall()
    }

    Column(Modifier.fillMaxSize().background(Kasb.Ink)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.closeSurveyWall() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.close, tint = Kasb.Text)
            }
            Text(s.surveysTitle, style = MaterialTheme.typography.headlineSmall, color = Kasb.Text)
        }
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (progress in 1..99 && !failed) {
                LinearProgressIndicator(
                    progress = progress / 100f,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = Kasb.Violet,
                    trackColor = Kasb.Card2,
                )
            }
        }
        if (url.isBlank()) {
            Column(Modifier.padding(20.dp)) {
                ErrorNote(s.wallFailed)
            }
            return@Column
        }
        Box(Modifier.fillMaxSize()) {
            AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
            if (failed) {
                Column(
                    Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    ErrorNote(s.wallFailed)
                    Spacer(Modifier.height(12.dp))
                    GhostButton(s.updateRetry, {
                        failed = false
                        progress = 0
                        // The same address, loaded again: a retry must not start a new session.
                        webView.reload()
                    })
                    Spacer(Modifier.height(10.dp))
                    GhostButton(s.updateOpenBrowser, { vm.openSurveyWallInBrowser() })
                }
            }
        }
    }
}
