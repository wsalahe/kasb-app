package us.ci.kasb.app.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import us.ci.kasb.app.EmbedPage

// The store build's ads: AdMob, as before. The AppGallery build has its own file in its own source
// set that shows nothing, so nothing above this seam names an ad SDK.

internal fun initAds(context: Context) {
    MobileAds.initialize(context) {}
}

@Composable
internal fun DashboardBanner(modifier: Modifier = Modifier) {
    AdMobBanner(modifier)
}

// The interstitial belongs to the games list only, and only on the way out of it. It is loaded
// while the list is open, so leaving never waits on a request. The screen goes back when the ad
// closes, so a tap never lands on a screen that is being covered.
@Composable
internal fun exitWithAd(page: EmbedPage, onLeave: () -> Unit): () -> Unit {
    val context = LocalContext.current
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
    return {
        val ad = interstitial
        val activity = context.findActivity()
        interstitial = null
        if (ad != null && activity != null) {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    onLeave()
                }

                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    onLeave()
                }
            }
            ad.show(activity)
        } else {
            onLeave()
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
