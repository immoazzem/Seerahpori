# Seerahpori Study

An unofficial Android app for [Seerahpori](https://www.seerahpori.com) learners. Watch a class, open its PDF, work through a quiz and return to your place in the lesson. The Library tab lists books available to your account.

**v0.5.0 test build** · Android 8.0+ · বাংলা / English · Kotlin · Jetpack Compose

[Install](#install) · [Start learning](#start-learning) · [Playback and progress](#playback-and-progress) · [Build and test](#build-and-test) · [Website coverage](docs/Parity.md) · [Verification](docs/Verification.md)

<p align="center">
  <a href="docs/Home.png"><img src="docs/Home.png" width="29%" alt="Bangla home screen with sign-in and free courses"></a>
  <a href="docs/Dashboard.png"><img src="docs/Dashboard.png" width="29%" alt="Dashboard with course progress, quizzes and account shortcuts"></a>
  <a href="docs/Library.png"><img src="docs/Library.png" width="29%" alt="Searchable library with three sample books"></a>
</p>

Screenshots use sample data. See also [English Home](docs/English.png), [course guide](docs/Lessons.png) and [curriculum search](docs/NativeSearch.png).

**Public campaign curriculum (QA branch):** From All courses, open the Quran bundle, its campaign and **Browse course curriculum**. Search by lesson name or number. A free badge alone won’t open a classroom; the [campaign and ordinary course must independently agree](docs/Native-Campaign-Curriculum-QA.md).

## Install

You need an internet connection to stream lessons. Free previews work without signing in. Paid lessons require an account enrolled in the course.

- **With a signed APK** — Open `Seerahpori-Study-0.5.0.apk` on your phone. If you received `Seerahpori-Study-0.5.0-install.zip`, extract it in Files or Samsung My Files first.
- **Updating an existing installation** — Choose **Update** to keep your notes and bookmarks. The signed v0.5.0 build keeps the package and signing certificate from v0.4.0. If Android offers only a fresh install, check your existing app before proceeding. See the [APK and ZIP checksums](docs/Verification.md#release-checks).
- **From source** — Follow [Build and test](#build-and-test). GitHub’s **Download ZIP** contains the project source. The install ZIP contains an APK.

## Start learning

**বাংলায় শুরু করুন** — **আমার কোর্স** থেকে লগইন করুন। **ক্লাস চালিয়ে যান** চাপুন, তারপর **ভিডিও চালান** বেছে নিন। ক্লাসের পিডিএফ দেখতে **রিসোর্স** চাপুন। আপনার বইগুলো **বই** ট্যাবে এবং ফোনের নোট **সংরক্ষিত** ট্যাবে পাবেন।

1. On **Home**, choose **My courses** and sign in through Seerahpori’s phone or email verification form. To try the app first, choose a course under **Free lessons**.
2. Tap **Continue learning** to open the class suggested by Seerahpori. Expand a module in **Curriculum** or use **Search**. For example, `১২` and `12` match the same lesson number.
3. Tap **Play lesson** or choose **Resume at** when a saved time appears. You can skip ten seconds in either direction, change speed or open full screen.
4. Use **Device note** or **Notes** to write a local reminder or tap the bookmark icon to save a class. Reopen either from **Saved**. Removing a bookmark also deletes its note.

Switch between **EN** and **বাংলা** on Home. The language switch changes the interface. Lessons retain their original audio.

## Your dashboard and library

| To do this | Where to go |
| --- | --- |
| Switch courses | **Home → See all**. Filter by All, Ongoing or Completed. Tap the course you intend to resume. |
| Check which account is open | **Settings → My account**. Contact details stay masked until you tap Show details. |
| Open a lesson PDF | Choose **Files** beside Curriculum on a supported enrolled lesson. Opening the file pauses the lesson. Close the reader and press Play when ready. |
| Find an owned book | Search **Library** by title, author or course. The website controls which books appear. The public catalog and free-book claims are separate. |
| Read a PDF | Swipe between pages, tap the page number to jump, or pinch or double-tap to zoom. Tap a fullscreen page to show the controls again. Save to a location you choose when available. Printing requires a print action from the book provider. |
| Review quiz progress | **Home → Quizzes** lists course quizzes and the reported scores. Choose a lesson to open its quiz when available. Choose **Leaderboard** to compare periods. |
| Read the course behind a gift | **Home → Gifts → View course details**. Read the ordinary course and return to the same gift list. The gift and course may have different published prices. [Checks and limits](docs/Native-Gift-Course-Details-QA.md). |
| Preview a course gift card | **Home → Gifts → Preview gift card**. Try a greeting and see how it looks with the chosen course and published gift price. The app does not save or send the greeting. [Verification and limits](docs/Native-Public-Gift-Card-QA.md). |
| See what a scholarship application asks for | **Home → Scholarships → Receive → Before you apply** on a supported course. Read the stages, first-step checklist, districts and award notice. No name or number is entered and no application is sent. [Targeted QA and limits](docs/Native-Scholarship-Application-Guide-QA.md). |
| Estimate a scholarship | **Home → Scholarships → Give → Estimate a scholarship** on a supported public offer. Enter learners or a taka budget to see the whole shares and unused amount. No personal details or payment are sent. [Verification and limits](docs/Native-Scholarship-Estimate-QA.md). |
| Check a leaderboard | When enrolled, open **Home → Leaderboard**, or open it from a course in **Quizzes**. Select one of the periods offered by the website. If **Open quiz overview** is available, it returns to your native quiz list without starting an attempt. |

Course content, dates, profile labels and ranking information can appear in the language supplied by the site. From a free lesson, **Course details** opens the publisher’s overview, instructor, fee and FAQs in the app. Go Back and press Play to continue watching. **Full course outline** remains the way to change free lessons. Starting a public practice quiz, enrolling and joining a group still use their separate official or external flows. [Verification and limits](docs/Native-Preview-Course-Details-QA.md).

## Classroom tools in 0.5.0

**These are test features.** The native controls use the class’s own forms. A confirmed action can change your account or affect a quiz score. Live submissions and grading still need end-to-end verification. Use a test account for trials.

**ক্লাসের টুল** — ভিডিওর নিচে টুলের সারি ডানে-বাঁয়ে সরিয়ে দেখুন। **ফোনের নোট** শুধু এই ফোনে থাকে। **অ্যাকাউন্ট নোট** সীরাহপড়িতে সংরক্ষণের জন্য আলাদা। জমা দেওয়ার ফল নিশ্চিত না হলে আবার পাঠানোর আগে রিফ্রেশ করে দেখুন।

Open an enrolled lesson and swipe the row under Previous and Next. Only the tools offered for that lesson appear. Opening one pauses playback. Close it and press Play to resume.

| Tool | How to use it |
| --- | --- |
| **Device note** | Keep a reminder on this phone. It remains separate from your account notes. |
| **Account notes** | Read private notes and review a draft of up to 5,000 characters before saving it to your account. |
| **Homework** | Read the prompt and status. Add up to 5,000 characters and an optional link where offered. If the form accepts files, choose one supported photo up to 5 MB or audio file up to 12 MB. Recording requires a compatible recorder app. |
| **Ask teacher** | Read the thread and review a written question of up to 2,000 characters before sending it. Voice and image questions are still pending. |
| **Quiz** | Pick an option and navigate the enabled questions. Confirm separately to submit for grading or start another attempt. Seerahpori supplies the result. |
| **Curriculum** | Tap the completed count to refresh the course outline without reloading the video. |

Drafts are held in memory. Leaving a tool or restarting the app can discard them. If an action cannot be confirmed, check the refreshed list, assignment or result on Seerahpori before trying again. The app does not automatically resend work.

### What still requires Seerahpori

Use the website for account edits, Google sign-in, server sign-out, public practice, book claims, orders, checkout, sending gifts, paying for or applying for a scholarship, affiliates and booking. If a classroom form has changed or a confirmation is missing, verify the outcome there. Clearing the app session removes cookies on this phone and leaves other sessions alone.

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
| A book or file does not render | Retry or choose **Open in Drive**. Drive may require permission or a Google login. The in-app reader accepts PDF responses up to 64 MiB. |
| Android refuses to install an update | Check the package and signing certificate. A locally signed debug build cannot replace a differently signed installation. Uninstalling deletes local notes. |

## Privacy and access

- The app uses Seerahpori’s sign-in form. Enter verification codes there. Never include codes, cookies or signed video URLs in an issue.
- Bookmarks, device notes, the last lesson and playback positions live in app-private preferences without additional encryption. **Settings → Clear session** removes site data, recent history and playback positions. Bookmarks and device notes remain on the device. Account notes, messages and homework are subject to the service’s own storage rules.
- The reader uses links offered by the signed-in page. Requests to Google Drive do not include the Seerahpori session. Temporary pages use private file descriptors. PDFs you deliberately save or print remain outside the app after clearing the session.
- Seerahpori controls course access. Bunny Stream delivers the video and may receive playback diagnostics. The repository contains no course videos or service keys. Offline video downloads are unsupported.

## How it works

| Component | Responsibility |
| --- | --- |
| [Student.kt](app/src/main/java/dev/mh/seerahpori/Student.kt) | Reads enrollment cards and lesson outlines from approved Seerahpori pages over HTTPS using jsoup. Public previews are fetched without session cookies. |
| [ClassroomActivity.kt](app/src/main/java/dev/mh/seerahpori/ClassroomActivity.kt) and [LessonScreen.kt](app/src/main/java/dev/mh/seerahpori/LessonScreen.kt) | Coordinate lesson changes, player state and the Compose classroom. |
| [LessonToolScreen.kt](app/src/main/java/dev/mh/seerahpori/LessonToolScreen.kt), [LessonTools.kt](app/src/main/java/dev/mh/seerahpori/LessonTools.kt) and [lesson-tools.js](app/src/main/assets/lesson-tools.js) | Render native controls. A separate background WebView limited to the selected class calls the website’s form handlers. It has no JavaScript interface to the app. |
| [LessonVideo.kt](app/src/main/java/dev/mh/seerahpori/LessonVideo.kt) and [AndroidVideo.kt](app/src/main/java/dev/mh/seerahpori/AndroidVideo.kt) | Validate the selected lesson’s player reference and pass provider-supplied playback parameters to the Bunny Stream SDK. |
| [StudyPages.kt](app/src/main/java/dev/mh/seerahpori/StudyPages.kt) and [Dashboard.kt](app/src/main/java/dev/mh/seerahpori/Dashboard.kt) | Parse allowed dashboard pages and present courses, profiles, owned books, quiz results and rankings in Compose. |
| [Reader.kt](app/src/main/java/dev/mh/seerahpori/Reader.kt) and [StudyPdf.kt](app/src/main/java/dev/mh/seerahpori/StudyPdf.kt) | Load permitted PDF responses, render the current page with Android PdfRenderer and support user-initiated saving and printing. |
| [StudyStore.kt](app/src/main/java/dev/mh/seerahpori/StudyStore.kt) | Persists bookmarks, notes, language and resume positions on the device. |

WebView handles [sign-in](app/src/main/java/dev/mh/seerahpori/LoginActivity.kt), dynamically rendered lesson frames and the [embedded player fallback](app/src/main/assets/media-panel.js). Changes to the provider’s page structure can affect course discovery or playback. Links marked **↗** open outside the app.

## Build and test

Use JDK 21, Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` to your SDK directory or open the project in Android Studio. The repository includes Gradle 8.14.3. On Windows, use `gradlew.bat`.

```sh
git clone --branch study/lesson-tools-0.5 https://github.com/immoazzem/Seerahpori.git
cd Seerahpori
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Use an emulator or a separate test device if your phone already has the signed release.

### Run the checks

```sh
./gradlew :app:testDebugUnitTest :app:lintRelease
node --test tools/*.test.cjs
```

The first run downloads dependencies and Robolectric’s Android runtime. The JavaScript tests require Node.js. The optional online check below validates a public preview’s identity and playback settings without a student account.

```sh
./gradlew -I tools/preview.gradle :app:testDebugUnitTest --tests dev.mh.seerahpori.PreviewSdkTest
```

To test classroom forms and PDF rendering on Android, connect a disposable emulator and run the following checks. This installs a debug build. Use a separate device from the signed app.

```sh
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=dev.mh.seerahpori.LessonToolsDeviceTest
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=dev.mh.seerahpori.ReaderDeviceTest
```

The [Android workflow](.github/workflows/reader-android.yml) builds the 0.4.0 and 0.5.0 debug APKs with a shared temporary debug key. It checks the update with synthetic study data, tests sample classroom forms with network access disabled, exercises Android’s PDF renderer and opens a public video preview. No private signing key or student credentials are needed. See the [verification report](docs/Verification.md) for the checks performed on this version and the remaining device tests.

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
