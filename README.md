# Seerahpori Study for Android

Personal, unofficial Android client for Seerahpori. The app uses Kotlin and Jetpack Compose for your enrolled courses, curriculum, progress, search, class switching and study notes. Videos stay on the provider’s service. Your account controls access.

## Version 0.2.1

Install the signed update over 0.1.0 or 0.2.0. The application ID is unchanged. Your local bookmarks and notes remain on the device. Use the signed APK or extract it from the install ZIP with Samsung My Files.

1. Open **আমার কোর্স**. If your previous session is valid, your enrolled course and progress appear on Home. Otherwise, use the official phone or email code form. It closes when the site returns to the student area.
2. Tap **ক্লাস চালিয়ে যান** to go directly to the current class. Tap **চালান / Play** below the video, or use the embedded controls. Press Back in full screen to return to the classroom.
3. Use **পাঠ্যসূচি** to expand a module or **খুঁজুন** to search by lesson name or number. Bengali and Western numerals work. Previous and Next switch lessons across module boundaries.
4. Bookmark a class or enter a personal note. Notes stay in Saved. When the embedded player reports timing, the app saves your last position locally and offers a resume control.
5. Change the app controls with **EN** or **বাংলা**. Course content remains in the provider’s language.

### Video troubleshooting

The app waits for a visible frame and a response from the video player. While it connects, the curriculum stays usable. Once connected, the Play and Pause button below the video can start and stop the lesson without tapping inside the frame.

- If the picture is blank, tap the circular arrow next to the bookmark to reload this lesson without the cached page.
- If there is no player response, use **Retry** to reload. **Show player** reveals the official embedded panel if its controls work independently.
- If playback stalls, the app offers a retry. A sign-in prompt, access denial, network failure and media error have separate messages.

### What runs where

- Home and the course directory are native. The app requests regular first-party HTML pages over HTTPS and reads the dashboard cards and lesson outline using jsoup. The learner’s existing session is used only on fixed, validated Seerahpori routes. The HTTP reader does not follow redirects or send cookies to other domains.
- The login form and the video rectangle use Android WebView. The video stays in its original lesson context for access checks and site progress handling. The app limits that surface to the embedded player and blocks top-level page navigation. No raw stream is extracted or downloaded. There is no native JavaScript bridge.
- The app reads supported player events and can request seeking and speed changes via the player’s messaging protocol. Availability depends on the embed. The app does not mark activities complete on its own. Homework, group chat, quizzes and documents are outside the native classroom. Optional website links marked ↗ open separately.
- This integration depends on the provider’s HTML and media player. Changes to either may require an app update. It needs an internet connection and an updated Android System WebView.

### Privacy

Phone and email codes are entered on Seerahpori’s sign-in form. No credentials, student records, lecture files or signing keys are included in the repository. No analytics SDK is bundled. The app uses the Android INTERNET permission. App-private preferences hold bookmarks, notes, the recent class and local video positions. These are not separately encrypted. Clear session removes site data, positions and recent history. Bookmarks and notes remain available to anyone using this installation until you delete them. Uninstalling removes local data.

## Build

Use JDK 21, Android SDK Platform 36, Build Tools 35.0.0 and the included Gradle wrapper. Minimum API 26, target API 36. Set ANDROID_HOME, then run

    ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:assembleRelease

Use gradlew.bat on Windows. Open the project root in Android Studio. The first build downloads dependencies. Robolectric downloads the Android test runtime unless ROBOLECTRIC_DEPS points to a local directory of instrumented SDK jars. The four player checks run with `node --test tools/media-panel.test.cjs`. See [verification](docs/Verification.md).

The unsigned release is in app/build/outputs/apk/release/app-release-unsigned.apk. Increment versionCode for every update, preserve dev.mh.seerahpori and use the original signing key from outside the repository.

    apksigner sign --key "$KEY_DIR/study.pk8" --cert "$KEY_DIR/certificate.pem" --out study.apk app/build/outputs/apk/release/app-release-unsigned.apk
    apksigner verify --verbose --print-certs study.apk

### Sources and credits

[Seerahpori](https://www.seerahpori.com) provides [course pages](https://www.seerahpori.com/courses) and [terms of use](https://www.seerahpori.com/terms). This project has no affiliation with the provider. [Bunny playback control API](https://bunny.net/docs/stream/playback-api) documents the supported embed controls. Noto Sans Bengali is distributed under the [SIL Open Font License](app/src/main/assets/Noto-Bengali-OFL.txt).
