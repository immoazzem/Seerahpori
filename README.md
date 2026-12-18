# Seerahpori Study for Android

A personal, unofficial Kotlin and Jetpack Compose app for studying on Seerahpori. It opens the provider's sign-in, dashboard, and lesson pages in an embedded Android WebView. The provider controls enrolment, videos, course progress and account access.

<p><img width="29%" alt="Bangla home" src="docs/Home.png"> <img width="29%" alt="Course guide" src="docs/Lessons.png"> <img width="29%" alt="English home" src="docs/English.png"></p>

The images above show the native app rendered in automated UI tests.

## Start a class

1. Open **আমার কোর্স → ড্যাশবোর্ড** on the home screen.
2. Sign in on the official Seerahpori page using the phone number or email associated with your purchase. Enter the one-time code there. Google sign-in may be unavailable in the embedded view.
3. Choose your course on the dashboard. Tap a video to play it. The player’s full-screen button requests landscape. Android Back closes full screen first, then navigates back through pages. The X closes the classroom.
4. To try a public lesson, select the first course and tap **ভূমিকা**. There is no need to sign in for this preview.

The app starts in Bangla. Tap **EN** to change the app controls. The language of the provider's pages and classes stays the same.

## Features and boundaries

- Native course guides for three courses with 20 public preview links. This small index was checked on 18 December 2026. **See all** opens the live catalogue if a course or link changes.
- Private study notes and bookmarks. Save from the course guide or from a recognized study path in the classroom. Editing a saved item replaces that note. Removing a bookmark deletes its note.
- The last page shortcut restores a supported page, without a playback timestamp. A lesson selected inside a page with no distinct URL may reopen on the course overview. Sign-in, billing and account pages are excluded from study history.
- Settings → Clear session clears app WebView data and the last study page. Saved notes and bookmarks stay on the device. All accounts on the installation can see the same saved notes. Keep the installation private. Uninstalling clears this local data.
- An internet connection and an up-to-date Android System WebView are needed for classes. This build does not download lessons or PDFs. No background playback, automatic progress mirroring, reminders or Obsidian sync is included.
- Sign-in and playback depend on the provider. Use a phone number or email code if Google sign-in is unavailable. No password or one-time code needs to be sent to the developer.

## Architecture and privacy

- MainActivity.kt and Pages.kt implement the native home, course guides, saved lessons and settings. Design.kt and Illustration.kt provide the theme, vector icons and drawings.
- ClassroomActivity.kt is an internal activity. The WebView accepts only HTTPS Seerahpori pages for top-level navigation. The website embeds its own player. The WebView allows JavaScript for the site, has no JavaScript-to-native bridge, denies file and content access, and rejects certificate failures. External HTTPS links require a user action and confirmation.
- StudyStore.kt stores notes, language and page references in app-private preferences. Data is not separately encrypted. The official website manages session cookies inside the WebView. No analytics SDK, third-party login form, payment handler or custom playback server is included.
- Course.kt contains the static public directory and page validation rules. No lecture media, course files or user credentials are included.
- The only Android platform permission requested is INTERNET. No access to text messages, contacts, storage, microphone or camera is requested.

## Build and test

Use JDK 21, Android SDK Platform 36, Android SDK Build Tools 35.0.0 or the version requested by AGP, and the Gradle wrapper. The app targets API 36 and supports API 26 and later. No API keys are needed.

From the project directory on macOS or Linux, with ANDROID_HOME set, run

    ./gradlew :app:assembleDebug :app:testDebugUnitTest
    ./gradlew :app:assembleRelease

Use gradlew.bat on Windows. Android Studio can open this directory directly. The first build downloads dependencies. Robolectric downloads its Android test runtime automatically, unless ROBOLECTRIC_DEPS is set to a local directory containing the required instrumented SDK jars. UI tests produce PNGs in app/build/reports/screenshots.

The unsigned package is built at app/build/outputs/apk/release/app-release-unsigned.apk. Signing keys are intentionally excluded from this project. For an update, increase versionCode and versionName, keep the application ID dev.mh.seerahpori, and use the same private key and certificate as the installed release. With the Android build tools on PATH and your private signing files outside the source tree, run

    apksigner sign --key "$KEY_DIR/study.pk8" --cert "$KEY_DIR/certificate.pem" --out study.apk app/build/outputs/apk/release/app-release-unsigned.apk
    apksigner verify --verbose --print-certs study.apk
    adb install -r study.apk

Debug builds use a different key. Do not use a debug package as an update to an installed signed release.

## Sources

The directory points to [Seerahpori's public catalogue](https://www.seerahpori.com/courses), [Seerah](https://www.seerahpori.com/courses/seerah-shikkha), [Quran](https://www.seerahpori.com/courses/quran-shikhi) and [Mothers of the Believers](https://www.seerahpori.com/courses/ummul-muminin-11). For account and usage terms, see [Seerahpori’s policy](https://www.seerahpori.com/terms). This personal project has no affiliation with the provider. Noto Sans Bengali is included under the SIL Open Font License in app/src/main/assets/Noto-Bengali-OFL.txt.
