package us.ci.kasb.app.ads

// Every ad id the app uses lives here, so moving to another unit or switching ads off is one edit
// and nothing else in the app names a unit.
//
// These are the real units from the AdMob account (app "Kasb", AdMob app id
// ca-app-pub-7612785564568048~3280031656). The app is registered in AdMob as not listed on a
// supported app store, so AdMob limits serving until it is published and the app is approved.
object AdConfig {
    // Set to false to stop every ad in the app without touching anything else.
    const val ENABLED = true

    // Home panel, below the tiles.
    const val BANNER_UNIT = "ca-app-pub-7612785564568048/5820941223"

    // Shown on the way out of the games list, never during an offer tap and never over a wall.
    const val INTERSTITIAL_UNIT = "ca-app-pub-7612785564568048/5822434511"
}
