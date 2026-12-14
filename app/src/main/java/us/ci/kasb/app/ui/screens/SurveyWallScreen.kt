package us.ci.kasb.app.ui.screens

import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

// The survey network's own wall, inside the app, signed with the account that is logged in. The
// address comes from the site with this account already in it; the app never builds one and never
// adds a parameter of its own. Points are credited by the site when the network posts back, so this
// screen's only job after a survey is to let the balance be read again.
@Composable
fun SurveyWallScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val url = vm.surveyWallUrl
    var failed by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var web by remember { mutableStateOf<WebView?>(null) }

    // The system back button walks the wall's own history first, so a survey in progress is not
    // thrown away by a back press. Only at the wall's first page does it leave the screen.
    BackHandler {
        val view = web
        if (view != null && view.canGoBack()) view.goBack() else vm.closeSurveyWall()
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
        // The wall could not be shown inside the app. The browser is the honest fallback: it can
        // frame nothing and it is where the network expects to be opened from. If no browser takes
        // it either, the screen keeps the note and the retry.
        val handToBrowser: () -> Unit = {
            if (!failed) {
                failed = true
                if (!vm.openSurveyWallInBrowser()) failed = true
            }
        }
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.setSupportZoom(false)
                        settings.builtInZoomControls = false
                        webViewClient = object : WebViewClient() {
                            // Every page of the wall stays inside the app: the network's own pages,
                            // its survey frames and its redirects are the wall.
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean = false

                            override fun onPageFinished(view: WebView, url: String) {
                                progress = 100
                                // A frame that was refused can finish with nothing in it and no
                                // error at all. An empty document is treated the same as a failed
                                // load: the wall goes to the browser instead of a blank page.
                                view.evaluateJavascript(
                                    "document.body ? document.body.innerText.trim().length : 0",
                                ) { value ->
                                    val length = value?.trim('"')?.toIntOrNull() ?: 1
                                    if (length == 0 && !failed) handToBrowser()
                                }
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError,
                            ) {
                                // A failed sub-resource is the network's business; only the page
                                // itself failing means the wall did not open.
                                if (request.isForMainFrame) handToBrowser()
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        web = this
                        loadUrl(url)
                    }
                },
                update = { view -> web = view },
                onRelease = { view -> view.destroy() },
            )
            if (failed) {
                Column(
                    Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    ErrorNote(s.wallFailed)
                    Spacer(Modifier.height(12.dp))
                    GhostButton(s.updateRetry, {
                        failed = false
                        progress = 0
                        web?.let { it.stopLoading(); it.clearCache(false); it.loadUrl(url) }
                    })
                }
            }
        }
    }
}
