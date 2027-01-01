# Pace

A native Kotlin and Compose training log for Android 10+. Record workouts, body weight and meals offline, or connect your own private Pace site to import the daily programme and sync across devices.

## First run

1. Open **Connect Pace**. Paste your own private Pace site URL and sign in. The app accepts HTTPS subdomains of chatgpt.site. Only connect a site you trust. Connecting uploads local days and meal photos. The app locks the linked address after setup.
2. Check for **Synced** and review any day conflicts. The initial programme covers 90 days either side of today. Reconnect via Account to refresh it. Dates use Singapore time.
3. Choose a scheduled session, open run or 2.4 km test. Enter a target like 5:50 for pace cues. Enable precise location and notifications. Start with the app visible and wait outdoors for a fix. A location foreground service runs during the session. Pause, resume or finish from the notification.
4. Finish to save. Open Pace and tap Sync after an offline run. A force-stop before Finish loses the active session. Raw coordinates are discarded. Sync includes summaries and splits, meals, images, body weight, checklists and notes.

Sign-in uses the private site's session in Android WebView. Some identity providers block embedded sign-in. If sign-in fails, local logs and open runs still work. Never put your site address, session cookies, signing keys or personal data in this repository.

## Development

Use JDK 17, Gradle 8.11.1, Android SDK 35 and Build Tools 35.0.0. Run `gradle testDebugUnitTest assembleDebug`. Pushes to main build a test artifact. Debug builds can have different signing keys across machines. Avoid using a debug installation as the only copy of your records.

## Releases

Before pushing a version tag, generate a private PKCS12 key with alias pace, keep an offline backup and store its base64 bytes and password as GitHub Actions repository secrets PACE_KEYSTORE_BASE64 and PACE_KEYSTORE_PASSWORD. Use one password for both store and key. Protect tags and workflow edits. Never commit the key. A v-prefixed tag runs the tests and publishes the signed APK to GitHub Releases.

## Phone checks

Verify a short screen-off run, audio, timer, notification controls and offline save, then confirm that the synced run appears on the site. Check camera capture and gallery import, editing, deletion and conflict handling on a test day before relying on sync.
