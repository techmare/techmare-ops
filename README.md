# TECHMARE Ops

Android app for running the TECHMARE store from a phone: orders, stock, used units, storefront, reports and settings — the 16 sections of the web backoffice, in English. WhatsApp messages to customers and store texts stay French.

- Talks to the live store (`techmare-shop` on Cloudflare) through `/api/admin`, signed in with a token from `/api/app/login`. Roles and two-step sign-in are the same as the web backoffice; the server checks every action.
- Each phone appears in **Ma sécurité → Appareils connectés** and can be signed out from there.
- New orders, failed deliveries, buy-in requests and reviews are checked every ~15 minutes and shown as notifications. Telegram alerts keep working as before.

In **Menu → Appearance**, choose Follow device, Light, or Dark. The selection is saved on this phone.

## Install

Download the latest APK from **Releases** and open it on the phone. On first launch, sign in with your backoffice email and password (and your 6-digit code if two-step sign-in is on).

## Build

Kotlin + Jetpack Compose, minSdk 26. `gradle assembleRelease` (Gradle 8.14, JDK 17). GitHub Actions builds and tests every push to `main` and publishes the APK as a release.

Signing secrets (repo → Settings → Secrets → Actions): `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Never commit the keystore.

## Screens against a local store

With `npx wrangler dev --port 8790` running in `techmare-shop` and a token in a file:

```
gradle testDebugUnitTest --tests ma.techmare.ops.ScreensShot -Dops.shots="http://localhost:8790|/path/token|/tmp/shots"
```

renders each screen listed in `/tmp/shots/plan.txt` to PNG. Add `-Dops.theme=dark` for dark-mode captures.
