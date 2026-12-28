package us.ci.kasb.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import us.ci.kasb.app.data.BannerSlot
import java.util.Locale

fun money(cents: Long): String = "$" + String.format(Locale.US, "%.2f", cents / 100.0)

fun pointsText(cents: Long): String = String.format(Locale.US, "%,d", cents * 10)

// The date in the language the screen is drawn in. The month name and the field order come from the
// locale's own formatter, so Arabic gets Arabic. Its digits are written Latin afterwards, because
// every other number in the app is Latin and Arabic-Indic digits beside a Latin balance read as a
// glitch.
@Composable
fun formatDate(epochSeconds: Long): String {
    if (epochSeconds <= 0) return ""
    val arabic = LocalArabic.current
    val locale = if (arabic) Locale("ar") else Locale.US
    // The Arabic locale's medium style is a bare 2026/12/12; its long style names the month, which is
    // what the English date does and what a reader can actually check at a glance.
    val style = if (arabic) java.text.DateFormat.LONG else java.text.DateFormat.MEDIUM
    val text = java.text.DateFormat.getDateInstance(style, locale)
        .format(java.util.Date(epochSeconds * 1000))
    return text.map { ch -> if (ch in '\u0660'..'\u0669') ('0' + (ch - '\u0660')) else ch }.joinToString("")
}

@Composable
fun KasbMark(size: Dp = 44.dp) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(us.ci.kasb.app.R.drawable.kasb_mark),
        contentDescription = null,
        modifier = Modifier.size(size),
    )
}

private const val PULL_THRESHOLD = 140f

// A pull gesture that only fires once it is clearly intended. It rides on the same scroll as the
// content, so it costs nothing when it is not used and never blocks a normal scroll.
private class PullState {
    var distance = 0f
    var fired = false
}

@Composable
fun KasbScaffold(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable (() -> Unit)? = null,
    branded: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    bottom: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val pull = remember { PullState() }
    val refreshNow by rememberUpdatedState(onRefresh)
    val isRefreshing by rememberUpdatedState(refreshing)
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val callback = refreshNow
                if (callback == null || isRefreshing) return Offset.Zero
                if (available.y > 0f && scrollState.value == 0) {
                    pull.distance = (pull.distance + available.y).coerceAtMost(240f)
                    if (pull.distance >= PULL_THRESHOLD && !pull.fired) {
                        pull.fired = true
                        callback.invoke()
                    }
                } else if (available.y < 0f) {
                    pull.distance = 0f
                    pull.fired = false
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pull.distance = 0f
                pull.fired = false
                return Velocity.Zero
            }
        }
    }
    LaunchedEffect(refreshing) {
        if (!refreshing) {
            pull.distance = 0f
            pull.fired = false
        }
    }
    Column(Modifier.fillMaxSize().background(Kasb.Ink)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Kasb.Text)
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
            if (branded) {
                KasbMark(42.dp)
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = Kasb.Text)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
                }
            }
            if (refreshing) {
                CircularProgressIndicator(Modifier.size(15.dp), color = Kasb.Muted, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
            }
            if (actions != null) actions()
        }
        if (refreshing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = Kasb.Violet,
                trackColor = Kasb.Card2,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .nestedScroll(connection)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            content = content,
        )
        if (bottom != null) bottom()
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Kasb.Card)
            .border(1.dp, Kasb.Line, RoundedCornerShape(18.dp))
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Kasb.Ink,
            disabledContainerColor = Kasb.Card2,
            disabledContentColor = Kasb.Muted,
        ),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Kasb.Ink, strokeWidth = 2.dp)
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Kasb.Card2,
            contentColor = Kasb.Text,
            disabledContainerColor = Kasb.Card2,
            disabledContentColor = Kasb.Muted,
        ),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun KasbField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    enabled: Boolean = true,
    hint: String? = null,
    imeAction: ImeAction = ImeAction.Next,
) {
    Column(modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            enabled = enabled,
            placeholder = placeholder?.let { { Text(it, color = Kasb.Muted) } },
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = imeAction),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Kasb.Violet,
                unfocusedBorderColor = Kasb.Line,
                focusedTextColor = Kasb.Text,
                unfocusedTextColor = Kasb.Text,
                cursorColor = Kasb.Violet,
                focusedContainerColor = Kasb.Card2,
                unfocusedContainerColor = Kasb.Card2,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (hint != null) {
            Spacer(Modifier.height(4.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
        }
    }
}

@Composable
fun ErrorNote(text: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x22F87171))
            .border(1.dp, Color(0x55F87171), RoundedCornerShape(12.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Kasb.Bad)
    }
}

@Composable
fun NoticeNote(text: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x225EEAD4))
            .border(1.dp, Color(0x555EEAD4), RoundedCornerShape(12.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Kasb.Good)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = Kasb.Text,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
fun Tile(
    title: String,
    subtitle: String,
    colors: List<Color>,
    onPress: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(128.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(colors))
            .clickable(onClick = onClick)
            // Fires on the way down, before the click, so a section can start warming while the
            // finger is still on the tile.
            .then(
                if (onPress == null) Modifier else Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                        awaitFirstDown(requireUnconsumed = false)
                        onPress()
                    }
                },
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xCCFFFFFF),
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun KeyValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Kasb.Text, textAlign = TextAlign.End)
    }
}

@Composable
fun QrImage(text: String, size: Int = 512, modifier: Modifier = Modifier) {
    val bitmap: Bitmap? = try {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bmp
    } catch (e: Exception) {
        null
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = modifier.size(180.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).padding(8.dp),
        )
    }
}

// One in-flow ad banner. It is a fixed-size frame on our own domain holding the network's own
// unit; the app never draws an ad and never covers the screen with one. A click that leaves the
// frame opens in the browser, not inside the app.
@Composable
fun AdBanner(slot: BannerSlot, onFill: ((Boolean) -> Unit)? = null) {
    val s = LocalStr.current
    val currentOnFill by rememberUpdatedState(onFill)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            s.adLabel,
            style = MaterialTheme.typography.labelSmall,
            color = Kasb.Muted,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        // The WebView is the ad's own top level page, sized from the payload. It is never an iframe
        // inside another page and never floats over the content: it sits in the flow, exactly where
        // the screen places it, holding its height open while the network fills it.
        AndroidView(
            modifier = Modifier.width(slot.widthDp.dp).height(slot.reserveDp.dp),
            factory = { ctx ->
                val view = WebView(ctx)
                var settled = false
                var probes = 0
                fun finish(filled: Boolean) {
                    if (settled) return
                    settled = true
                    currentOnFill?.invoke(filled)
                }
                fun probe() {
                    if (settled) return
                    view.evaluateJavascript(FILL_PROBE_JS) { raw ->
                        if (settled) return@evaluateJavascript
                        // evaluateJavascript hands back a JSON string, so the answer is compared as
                        // a bare word rather than as JSON inside JSON.
                        if (raw != null && raw.contains("filled")) {
                            finish(true)
                        } else {
                            probes += 1
                            if (probes >= 3) finish(false) else view.postDelayed({ probe() }, 1300)
                        }
                    }
                }
                view.apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    // The site reads the user agent to tell an app visit from a browser visit.
                    AppUserAgent.applyTo(this)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.setSupportZoom(false)
                    settings.builtInZoomControls = false
                    settings.loadWithOverviewMode = false
                    settings.useWideViewPort = false
                    webViewClient = object : WebViewClient() {
                        private fun handle(url: Uri?): Boolean {
                            val target = url ?: return true
                            val ours = target.host == slot.host && target.path.orEmpty().startsWith(slot.path)
                            if (ours) return false
                            // A click that leaves the frame opens in the browser, not in the app.
                            runCatching {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                            return true
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
                            handle(request?.url)

                        @Suppress("DEPRECATION")
                        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean =
                            handle(url?.let { Uri.parse(it) })

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (currentOnFill != null) view?.postDelayed({ probe() }, 700)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: android.webkit.WebResourceError?,
                        ) {
                            finish(false)
                        }
                    }
                    // The screenshot harness renders a local fixture page this way; the payload can
                    // only ever produce an https URL, so this branch is dead in a real install.
                    val fixture = if (slot.url.startsWith("data:text/html,")) {
                        slot.url.removePrefix("data:text/html,")
                    } else {
                        ""
                    }
                    if (fixture.isNotEmpty()) {
                        loadDataWithBaseURL(null, fixture, "text/html", "utf-8", null)
                    } else {
                        loadUrl(slot.url)
                    }
                }
                view
            },
            onRelease = { view -> runCatching { view.stopLoading(); view.destroy() } },
        )
    }
}

// Says whether the slot actually shows something. It looks at the frame's own text and images, and
// inside a same-origin child frame, because a unit that fails to fill often leaves an empty frame or
// the word "undefined" behind. Nothing here decides what an ad is: it only answers "is this hole
// filled", so a caller can fall back to something useful instead of showing an empty box.
private const val FILL_PROBE_JS = """(function(){
  function scan(doc, depth) {
    if (!doc || depth > 4) return false;
    var nodes = doc.querySelectorAll('iframe,img,canvas,video');
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      var r = el.getBoundingClientRect();
      if (r.width > 20 && r.height > 20) {
        if (el.tagName === 'IFRAME') {
          var inner = null;
          try { inner = el.contentDocument; } catch (e) { return true; }
          if (inner === null) return true;
          if (scan(inner, depth + 1)) return true;
        } else {
          return true;
        }
      }
    }
    return false;
  }
  try {
    var text = (document.body && document.body.innerText || '').trim().toLowerCase();
    var emptyText = text.length === 0 || text === 'undefined';
    return (!emptyText || scan(document, 0)) ? 'filled' : 'empty';
  } catch (e) {
    return 'empty';
  }
})()"""
