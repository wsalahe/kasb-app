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

## App Links and Google sign-in

Google sign-in leaves the app for the phone's browser and comes back through an App Link on our
own domain, `https://kasb.us.ci/app/google?code=<48 hex>`. Android only opens that link in this app
if the site serves `https://kasb.us.ci/.well-known/assetlinks.json` naming this package
(`us.ci.kasb.app`) and the SHA-256 of the certificate that signs the installed APK. Our release
certificate's SHA-256 is `f9a6ce12fe4a5c0f4ca6cba3442b6cdc63232ae01e1d7242e2a4a1c68e79db18`.

Two things follow, and both fail silently on the phone rather than loudly in a build:

- Rotating the release key, or changing the keystore secrets, breaks sign-in and the invite links
  until the new fingerprint is published in that file. `apksigner verify --print-certs` prints the
  fingerprint a build actually carries; the `apk` job prints it on every run.
- Deleting or mangling the assetlinks file has the same effect. The link then opens in the browser
  and the app never receives the code.

The invite links (`https://kasb.us.ci/ref/<token>` and `/install/<username>`) are not App Links in
the verified sense: they are ordinary `VIEW` filters without `autoVerify`, so they work without that
file. Only `/app/google` depends on it.

## Licence

Apache License 2.0.
