# Kasb for Android

The native Android app for <https://kasb.us.ci>: Kotlin, Jetpack Compose and Material 3.
Splash, onboarding, signup, login, email verification, dashboard, offers and surveys, withdraw
requests, referrals with a QR code, profile and settings, in English and Arabic with real RTL.
The only web content in the app is the offer wall itself, in a webview with a visible close button.

It installs next to the Trusted Web Activity wrapper (`wsalahe/kasb-android`); the applicationId is
`us.ci.kasb.app`, so the two do not replace each other.

## Build

Every push to `main` builds a signed release APK as an artifact; a tag `v*` also attaches it to a
GitHub Release. Signing uses four repository secrets, so the signing identity stays the same
across builds and an installed copy can be updated:

| Secret | What it is |
| --- | --- |
| `KEYSTORE_BASE64` | the release keystore, base64 encoded |
| `KEYSTORE_PASSWORD` | the keystore password |
| `KEY_ALIAS` | the key alias inside the keystore |
| `KEY_PASSWORD` | the key password |

## API

`https://kasb.us.ci/api/v1`, bearer tokens only, separate from the site's cookie session.

## Licence

Apache License 2.0.
