package us.ci.kasb.app.ads

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import us.ci.kasb.app.EmbedPage

// The AppGallery build ships without an ad SDK on purpose: Google's ads cannot serve on Huawei
// devices without Play services, so the slot would be empty on exactly the phones this build is
// for, and the store rejects the SDK. Nothing is shown and no ad request is ever made.

internal fun initAds(context: Context) {
    // No SDK to start.
}

@Composable
internal fun DashboardBanner(modifier: Modifier = Modifier) {
    // No banner in this build.
}

@Composable
internal fun exitWithAd(page: EmbedPage, onLeave: () -> Unit): () -> Unit = onLeave
