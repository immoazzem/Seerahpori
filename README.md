# Seerahpori Study for Android

Personal, unofficial Android client for Seerahpori. The app uses Kotlin and Jetpack Compose for your enrolled courses, curriculum, progress, search, class switching and study notes. Videos stay on the provider’s service. Your account controls access.

## Version 0.3.0

Install the signed update over 0.1.0, 0.2.0 or 0.2.1. The application ID is unchanged. Your local bookmarks and notes remain on the device. Use the signed APK or extract it from the install ZIP with Samsung My Files.

1. Open **আমার কোর্স**. If your previous session is valid, your enrolled course and progress appear on Home. Otherwise, use the official phone or email code form. It closes when the site returns to the student area.
2. Tap **ক্লাস চালিয়ে যান** to go directly to the current class. For supported lessons, tap **ভিডিও চালান / Play lesson** to use the Android player. A second button appears when a local resume position is available.
3. Use **পাঠ্যসূচি** to expand a module or **খুঁজুন** to search by lesson name or number. Bengali and Western numerals work. Previous and Next switch lessons across module boundaries.
4. Bookmark a class or enter a personal note. Notes stay in Saved. The app saves your position locally when playback timing is available.
5. Change the app controls with **EN** or **বাংলা**. Course content remains in the provider’s language.

### Watching a lesson

The Android player uses Bunny Stream’s playback SDK. The app reads the player reference from the selected Seerahpori lesson and passes the video and library IDs, plus any supplied token and expiry, to the SDK. Access is controlled by the course and video providers. Playback requires an internet connection. The app has no management key, generates no access grants and offers no offline download.

- Tap the player to access its controls, including full screen. The lesson screen also has pause, ten-second skip and speed controls.
- Native playback saves the position on this device. The website may report different progress. Use **কোর্স প্লেয়ার / Course player** to use the site's own progress handling. The app never marks a class complete itself.
- If the Android player cannot start, use **Retry** for a fresh lesson request or select **Course player**. The lesson list remains available. You can switch back with **Android**. If a login prompt appears, use Seerahpori’s sign-in form.

### What runs where

- Home, curriculum, lesson controls, search, bookmarks and notes are native Android screens. The app reads enrolled courses and lessons from Seerahpori over HTTPS. Only validated first-party pages receive study session cookies from the HTML reader. It disables redirects and fetches public samples without the session.
- Android WebView handles the site’s login form. If the initial page lacks a supported video reference, a limited WebView can resolve a dynamically rendered frame or show the embedded course player. It blocks navigation away from the selected lesson. The classroom remains in Compose.
- Website changes can affect sign-in, lesson discovery and playback. Keep Android System WebView up to date. Website links marked ↗ open separately. The native classroom does not include homework, group chat, quizzes or documents.

### Privacy

Enter verification codes on Seerahpori’s form. This repository contains no lecture files, credentials, student records or signing keys. The provider SDK communicates with Bunny Stream and may collect playback diagnostics. The release strips Android debug logging and removes advertising ID permissions. The study app does not save playback grants to preferences.

App-private preferences hold bookmarks, notes, the recent class and local video positions. These are not separately encrypted. Clear session removes site data, positions and recent history. Bookmarks and notes remain on the device until deleted. Uninstalling removes local data.

## Build

Use JDK 21, Android SDK Platform 36, Build Tools 35.0.0 and the included Gradle wrapper. Minimum API 26, target API 36. Set ANDROID_HOME, then run

    ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:assembleRelease

Use gradlew.bat on Windows. Open the project root in Android Studio. The first build downloads dependencies. Robolectric downloads the Android test runtime unless ROBOLECTRIC_DEPS points to a local directory of instrumented SDK jars. The four player checks run with `node --test tools/media-panel.test.cjs`. An optional online check reads the second public preview and fetches the SDK play data and settings. Run it separately with `./gradlew -I tools/preview.gradle :app:testDebugUnitTest --tests dev.mh.seerahpori.PreviewSdkTest`. This check requires neither an account nor a video download. See [verification](docs/Verification.md).

The unsigned release is in app/build/outputs/apk/release/app-release-unsigned.apk. Increment versionCode for every update, preserve dev.mh.seerahpori and use the original signing key from outside the repository.

    apksigner sign --key "$KEY_DIR/study.pk8" --cert "$KEY_DIR/certificate.pem" --out study.apk app/build/outputs/apk/release/app-release-unsigned.apk
    apksigner verify --verbose --print-certs study.apk

### Sources and credits

[Seerahpori](https://www.seerahpori.com) provides [course pages](https://www.seerahpori.com/courses) and [terms of use](https://www.seerahpori.com/terms). This project has no affiliation with the provider. [Bunny playback control API](https://bunny.net/docs/stream/playback-api) documents the supported embed controls. Noto Sans Bengali is distributed under the [SIL Open Font License](app/src/main/assets/Noto-Bengali-OFL.txt).
