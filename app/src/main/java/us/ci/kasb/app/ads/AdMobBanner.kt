package us.ci.kasb.app.ads

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import us.ci.kasb.app.ui.Kasb

// A plain banner with a small "Ad" label. It carries no reward and makes no claim: the label says
// what it is, so nothing here reads as part of the earning flow. If the ad cannot load, the whole
// slot goes rather than leaving an empty box on the panel.
@Composable
fun AdMobBanner(modifier: Modifier = Modifier) {
    if (!AdConfig.ENABLED) return
    var failed by remember { mutableStateOf(false) }
    if (failed) return
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Ad",
            style = MaterialTheme.typography.labelSmall,
            color = Kasb.Muted,
            modifier = Modifier.padding(bottom = 2.dp),
        )
        AndroidView(
            factory = { context ->
                AdView(context).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = AdConfig.BANNER_UNIT
                    adListener = object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            failed = true
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            },
            onRelease = { view -> view.destroy() },
        )
    }
}
