package us.ci.kasb.app.ui.screens

import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.LocalStr

// A notice's own link, opened exactly as the site sent it: the address is built from the site's base
// and the path in the notice, with the same web session every other in-app page uses. The app does
// not parse the path or decide where it should lead.
@Composable
fun NoticeLinkScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val context = LocalContext.current
    val url = remember { vm.noticeLinkUrl }
    var progress by remember { mutableIntStateOf(0) }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    progress = 100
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
    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    // Back walks the page's own history first, so a link that led somewhere stays readable.
    BackHandler {
        if (webView.canGoBack()) webView.goBack() else vm.back()
    }

    Column(Modifier.fillMaxSize().background(Kasb.Ink)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.back() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.close, tint = Kasb.Text)
            }
            Text(s.noticesTitle, style = MaterialTheme.typography.headlineSmall, color = Kasb.Text)
        }
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = progress / 100f,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = Kasb.Violet,
                    trackColor = Kasb.Card2,
                )
            }
        }
        if (url.isBlank()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.Center) {
                Text(s.wallFailed, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
            }
            return@Column
        }
        Box(Modifier.fillMaxSize()) {
            AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
        }
    }
}
