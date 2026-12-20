# Seerahpori Study

An unofficial Android app for [Seerahpori](https://www.seerahpori.com) learners. Open an enrolled course, find a class by name or number, and pick up where you left off. The lesson list, video controls and notes stay together on one screen.

**v0.3.0** · Android 8.0+ · বাংলা / English · Kotlin · Jetpack Compose

[Install](#install) · [Start learning](#start-learning) · [Playback and progress](#playback-and-progress) · [Build and test](#build-and-test) · [Verification](docs/Verification.md)

<p align="center">
  <a href="docs/Home.png"><img src="docs/Home.png" width="29%" alt="Bangla home screen with sign-in and free courses"></a>
  <a href="docs/Lessons.png"><img src="docs/Lessons.png" width="29%" alt="Course guide with free lessons and bookmark buttons"></a>
  <a href="docs/NativeSearch.png"><img src="docs/NativeSearch.png" width="29%" alt="English curriculum search for lesson 61 using sample data"></a>
</p>

## Install

You need an internet connection to stream lessons. Free previews work without signing in. Paid lessons require an account enrolled in the course.

- **With a signed APK** — Open `Seerahpori-Study-0.3.0.apk` on your phone. If you received `Seerahpori-Study-0.3.0-install.zip`, extract it in Files or Samsung My Files first.
- **Updating an existing installation** — Choose **Update** to keep your notes and bookmarks. The signed v0.3.0 build uses the same application ID and certificate as v0.2.1. See the [APK and ZIP checksums](docs/Verification.md#release-checks).
- **From source** — Follow [Build and test](#build-and-test). GitHub’s **Download ZIP** contains the project source. The install ZIP contains an APK.

## Start learning

**বাংলায় শুরু করুন** — **আমার কোর্স** থেকে লগইন করুন। **ক্লাস চালিয়ে যান** চাপুন, তারপর **ভিডিও চালান** বেছে নিন। পরে নোট পড়তে **সংরক্ষিত** ট্যাব খুলুন।

1. On **Home**, choose **My courses** and sign in through Seerahpori’s phone or email verification form. To try the app first, choose a course under **Free lessons**.
2. Tap **Continue learning** to open the class suggested by Seerahpori. Expand a module in **Curriculum** or use **Search**. For example, `১২` and `12` match the same lesson number.
3. Tap **Play lesson** or choose **Resume at** when a saved time appears. You can skip ten seconds in either direction, change speed or open full screen.
4. Use **Notes** to write a reminder or tap the bookmark icon to save a class. Reopen either from **Saved**. Removing a bookmark also deletes its note.

Switch between **EN** and **বাংলা** on Home. The language switch changes the interface. Lessons retain their original audio.

## Playback and progress

| What you want to do | Which player to use |
| --- | --- |
| Watch a supported lesson and resume on this phone | **Android player** uses the Bunny Stream Android SDK and saves your playback position locally. |
| Use Seerahpori’s own completion tracking | Select **কোর্স প্লেয়ার / Course player** to use the site’s embedded player within the classroom. |

**A saved timestamp and a completed class are different.** The course card shows progress reported by Seerahpori. Watching in the Android player may leave that count unchanged. The app never marks a lesson complete on your behalf.

### Troubleshooting

| Symptom | What to try |
| --- | --- |
| A purchased course is missing | Refresh **My courses** and check which account you signed in with. |
| The video stays blank or times out | Tap **আবার চেষ্টা করুন / Retry** to reload the lesson. If it still fails, select **Course player**. |
| The login form or embedded player fails to load | Check your connection and update Android System WebView. |
| Android refuses to install an update | Check the package and signing certificate. A locally signed debug build cannot replace a differently signed installation. Uninstalling deletes local notes. |

## Privacy and access

- The app uses Seerahpori’s sign-in form. Enter verification codes there. Never include codes, cookies or signed video URLs in an issue.
- Bookmarks, notes, the last lesson and playback positions live in app-private preferences without additional encryption. **Settings → Clear session** removes site data, recent history and playback positions. Bookmarks and notes remain on the device.
- Seerahpori controls course access. Bunny Stream delivers the video and may receive playback diagnostics. The repository contains no course videos or service keys. Offline video downloads are unsupported.

## How it works

| Component | Responsibility |
| --- | --- |
| [Student.kt](app/src/main/java/dev/mh/seerahpori/Student.kt) | Reads enrollment cards and lesson outlines from approved Seerahpori pages over HTTPS using jsoup. Public previews are fetched without session cookies. |
| [ClassroomActivity.kt](app/src/main/java/dev/mh/seerahpori/ClassroomActivity.kt) and [LessonScreen.kt](app/src/main/java/dev/mh/seerahpori/LessonScreen.kt) | Coordinate lesson changes, player state and the Compose classroom. |
| [LessonVideo.kt](app/src/main/java/dev/mh/seerahpori/LessonVideo.kt) and [AndroidVideo.kt](app/src/main/java/dev/mh/seerahpori/AndroidVideo.kt) | Validate the selected lesson’s player reference and pass provider-supplied playback parameters to the Bunny Stream SDK. |
| [StudyStore.kt](app/src/main/java/dev/mh/seerahpori/StudyStore.kt) | Persists bookmarks, notes, language and resume positions on the device. |

WebView handles [sign-in](app/src/main/java/dev/mh/seerahpori/LoginActivity.kt), dynamically rendered lesson frames and the [embedded player fallback](app/src/main/assets/media-panel.js). Changes to the provider’s page structure can affect course discovery or playback. Links marked **↗** open outside the app.

## Build and test

Use JDK 21, Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` to your SDK directory or open the project in Android Studio. The repository includes Gradle 8.14.3. On Windows, use `gradlew.bat`.

```sh
git clone https://github.com/immoazzem/Seerahpori.git
cd Seerahpori
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Use an emulator or a separate test device if your phone already has the signed release.

### Run the checks

```sh
./gradlew :app:testDebugUnitTest :app:lintRelease
node --test tools/media-panel.test.cjs
```

The first run downloads dependencies and Robolectric’s Android runtime. The JavaScript tests require Node.js. The optional online check below validates a public preview’s identity and playback settings without a student account.

```sh
./gradlew -I tools/preview.gradle :app:testDebugUnitTest --tests dev.mh.seerahpori.PreviewSdkTest
```

For v0.3.0, **39 Android and Kotlin tests, four JavaScript tests and one live preview check passed**. A learner also confirmed video playback after installation. The [verification report](docs/Verification.md) records the original emulator run, lint findings and signed package checks.

<details>
<summary>Build and sign a release</summary>

Run `./gradlew :app:assembleRelease` to generate the unsigned APK. For an update, increment `versionCode` in [app/build.gradle](app/build.gradle), keep `dev.mh.seerahpori` and use the original signing key. Store the key and certificate outside the repository. With Build Tools on your `PATH` and `KEY_DIR` set to that directory, run the following commands.

```sh
apksigner sign --key "$KEY_DIR/study.pk8" --cert "$KEY_DIR/certificate.pem" --out study.apk app/build/outputs/apk/release/app-release-unsigned.apk
apksigner verify --verbose --print-certs study.apk
zipalign -c -P 16 4 study.apk
```

</details>

## Credits

This independent project is unaffiliated with Seerahpori. Course content remains subject to [Seerahpori’s terms](https://www.seerahpori.com/terms). The app uses Bunny Stream for playback and Noto Sans Bengali under the [SIL Open Font License 1.1](app/src/main/assets/Noto-Bengali-OFL.txt).
