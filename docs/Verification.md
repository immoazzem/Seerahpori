# Verification for 0.4.0

22 December 2026 · Android · dev.mh.seerahpori · version code 5

## What was checked

The host test run passed all 63 Android and Kotlin checks and four JavaScript video-control checks. Release lint reported zero errors and 21 warnings. The warnings cover dependency versions, Compose conventions, screen sizing, launcher icons, backup configuration and Android extension functions.

| Android suite | Passed |
| --- | ---: |
| ClassroomTest | 5 |
| DashboardTest | 10 |
| LessonVideoTest | 5 |
| NativeLessonTest | 6 |
| NavigationTest | 5 |
| PolicyTest | 4 |
| StoreTest | 2 |
| StudentTest | 6 |
| StudyPagesTest | 12 |
| VideoStateTest | 8 |

The UI tests use synthetic learner records on Robolectric with Android API 35. They check account navigation with zero and multiple enrollments, course filtering, library search, contact masking, quiz-to-class routing, opening files while preserving the selected lesson and device notes after clearing the session. The document tests cover interrupted transfers, view-only permissions, rejected HTML, size limits and untrusted links. Android’s native PDF renderer requires a device or emulator.

## Android emulator results

The [Android 15 emulator run](https://github.com/immoazzem/Seerahpori/actions/runs/50981721482) passed all four instrumentation invocations at [5d1bcd2](https://github.com/immoazzem/Seerahpori/commit/5d1bcd262be87cee77565305ee5dc88f1f8963c5). The runner used debug builds and a temporary debug key. The release signing key stayed outside GitHub.

| Check | Result |
| --- | --- |
| Set up 0.3.0 | Wrote and reopened a synthetic bookmark with a Bangla note, English interface preference, last lesson and 83-second resume position. |
| Upgrade to 0.4.0 | Replaced the installed debug APK in place. All five values remained readable in the updated app. |
| Read and export a PDF | Generated two pages, rendered the second, verified its blue pixels and checked the exported bytes against the original. The temporary document had no visible filename. |
| Play a free preview | Opened Seerah class 2.1 and activated the native Compose Play action. The player saved at least five seconds of progress for the correct lesson. The test did not verify sound, picture quality, paid access or website completion. |

The first automated preview check searched for the English Play label through Android accessibility. It could not find Play. The passing test targets the Compose action directly. An accessibility check on a phone remains open.

The 21 December site check covered the visible signed-in controls and link formats. The fixtures contain no learner credentials, purchased files, real student scores or contact details.

The release and host checks passed in the offline workspace. Its separate instrumentation compile used the AndroidX Core and Kotlin Serialization versions already selected by the app to accommodate the offline cache. The clean GitHub build uses the checked-in Gradle configuration directly.

## Where to resume

This update covers the learner dashboard and core reading tools. The table separates the work in this build from the remaining website features. Continue with the purchased lesson first. Keep the working player and the device note shortcut.

| Area | In the Android app | Next work |
| --- | --- | --- |
| Guest | Twenty free previews across the three bundled courses, correct class numbers, bookmarks and device notes | Live course and book catalogs, public practice, workshops, offers and help |
| Signed-in learner | Course list and filters, group links, profile summary with masked fields, course quiz scores and rankings | Account edits and sign-out, graded assessments, gifts, scholarships, affiliates, orders and sessions |
| Lesson | Playback and resume, searchable outline, homework indicators, available PDF links | Identify exactly which tools each class offers. Add separate account notes, homework and teacher questions. Check server progress after refresh. |
| Books | Owned books, search, PDF reader and available file actions | Verify different entitlements, claims and orders. Preserve the service’s permission checks. |

## Device checks still open

- Install this signed APK over 0.3.0 on an Android phone and confirm the existing account, bookmarks, language and notes are retained.
- Start a public preview and an enrolled lesson, verify picture and sound, then pause, seek, rotate and resume. Test the embedded fallback.
- Open a class PDF and a book with an entitled account. Confirm page controls, Back, permission handling, save and print where offered. Drive may require additional authorization.
- Compare course counts, profile, quiz results and ranking periods with the service. No account edits, graded quiz submissions, purchases or server completion writes were performed during the audit.

## Release checks

The release uses the 0.3.0 application ID and signing certificate. Its Android version code increases from 4 to 5. The signed APK requests no new permissions, retains all four supported CPU architectures and contains the same embedded player script as 0.3.0. Android v2 and v3 signature checks and 16 KiB ZIP alignment passed. The install archive contains only the signed APK. The earlier 0.3.0 verification record follows below.

- Signing certificate SHA-256 `fd73ab29ad6cc88131cfaae101f74affe116bf46d3f166a08f83a96e2c650390`
- Seerahpori-Study-0.4.0-install.zip SHA-256 `82b80ca1ddd8c390f511bef96cbe7052c7313443d5a3e5d4a716ac950dfca16f`
- Seerahpori-Study-0.4.0.apk SHA-256 `87add02c9d84f727b12f3f057cb1a5d1823b42ee3e07820a33e33c4abb2d229a`

---

# Verification for 0.3.0

20 December 2026 · Android · dev.mh.seerahpori · version code 4

## Playback

During development the public preview of **রাসূলুল্লাহ আগমনের প্রেক্ষাপট** played in the Android SDK on an Android 9 x86 emulator. The instructor was visible and the playback clock advanced from 0:02 to 0:05. That run used a development build. It revealed an issue with the startup timer on a slow device. The revised player accepts a paused picture and counts only foreground samples while starting.

The separate online test below checks the title, video ID, playable flag, duration and player settings through the provider SDK. It does not test decoding. The signed release has not been tested with a paid account or on a physical Samsung phone. Saved playback position is local. Website completion tracking may require **কোর্স প্লেয়ার / Course player**.

## Release checks

The release built successfully. The test runs passed all 39 Android and Kotlin checks, four JavaScript checks and one live preview metadata check. Release lint reported zero errors and 19 warnings.

| Suite | Passed |
| --- | ---: |
| ClassroomTest | 5 |
| LessonVideoTest | 5 |
| NativeLessonTest | 6 |
| NavigationTest | 3 |
| PolicyTest | 4 |
| StoreTest | 2 |
| StudentTest | 6 |
| VideoStateTest | 8 |
| media-panel.test.cjs | 4 |
| PreviewSdkTest | 1 |

The APK passed v2/v3 signature verification and 16 KiB ZIP alignment. Its application ID and signing certificate match 0.2.1. The install ZIP contains exactly one byte-identical copy of the signed APK.

- Signing certificate SHA-256 `fd73ab29ad6cc88131cfaae101f74affe116bf46d3f166a08f83a96e2c650390`
- Seerahpori-Study-0.3.0-install.zip SHA-256 `45366e2751f8a04844f9bdec160f7b12a69d3749563c7f2651ca92e5229e8a9d`
- Seerahpori-Study-0.3.0.apk SHA-256 `3891d356016387bbe161ac9b9fd07256e4cec9a70d19d0a7e1baf031f6edfed6`

---

# Verification for 0.2.1

19 December 2026 · Android · dev.mh.seerahpori · version code 3

The release build completed. The Android and Kotlin suites passed all 30 tests. Release lint reported zero errors and 15 warnings. The standalone JavaScript player suite passed another four tests.

| Suite | Passed |
| --- | ---: |
| ClassroomTest | 5 |
| NativeLessonTest | 5 |
| NavigationTest | 3 |
| PolicyTest | 4 |
| StoreTest | 2 |
| StudentTest | 6 |
| VideoStateTest | 5 |
| media-panel.test.cjs | 4 |

## Playback checks

The prior panel reported readiness while the player was still blank in a mobile-sized Chromium test. A local copy of Seerahpori’s public Introduction preview loaded the live embedded video provider. With the updated adapter, the player reported a duration of 403 seconds, playback advanced beyond 1.7 seconds and a Pause command was acknowledged. The test used a muted browser with programmatic playback enabled. It did not use a paid lesson or a student account.

Android unit and Robolectric tests cover the native Play, Pause and Reload actions, a delayed response, an invisible frame, interrupted playback, access denial and unrelated resource errors. Synthetic JavaScript tests cover delayed initialization, valid timing messages, changed frames and rejected sources. These checks do not verify signed-in playback or progress reporting on a physical phone.

## Release checks

The signed APK passed Android v2/v3 signature validation and 16 KiB ZIP alignment. It uses the 0.2.0 application ID and signing certificate. The ZIP contains one byte-identical copy of the signed APK.

- Signing certificate SHA-256 `fd73ab29ad6cc88131cfaae101f74affe116bf46d3f166a08f83a96e2c650390`
- Seerahpori-Study-0.2.1-install.zip SHA-256 `8cfd779fca1e9633040b3ab84c987ebe8cc1d2b10eebc496ff9f7caa66122f87`
- Seerahpori-Study-0.2.1.apk SHA-256 `e53ddfe132fc7eb4f3e4aff92c7a12d4ef42f725ab30e1705784bae2fa0a8009`

---

# Verification for 0.2.0

19 December 2026 · Android · dev.mh.seerahpori · version code 2

The release build and Android release lint passed. All 23 automated tests passed.

| Suite | Passed |
| --- | ---: |
| ClassroomTest | 5 |
| NativeLessonTest | 3 |
| NavigationTest | 3 |
| PolicyTest | 4 |
| StoreTest | 2 |
| StudentTest | 6 |

The signed-in website was inspected to identify the enrolment cards, class links, module labels, completion states and embedded player. Automated tests use synthetic data and Robolectric, including a 62-lesson layout across nine modules, Bengali and Latin number searches, navigation across modules, authentication redirects, class bookmarks and playback state. The media adapter was also checked with the HTML of one public preview, a synthetic lesson layout and rejected origins. The Android screens in this folder use test data.

No account data, media URLs or paid content are in the test data. The checks do not establish that a live signed-in Android session will fetch every class, play a paid video or report its progress. Those still need verification on a phone. The app never simulates course completion.

## Release checks

The signed APK passed Android v2/v3 signature checks and 16 KiB ZIP alignment. It has the same application ID and signing certificate as 0.1.0, with an incremented version code. The install ZIP contains one APK, identical to the standalone file.

- Signing certificate SHA-256 `fd73ab29ad6cc88131cfaae101f74affe116bf46d3f166a08f83a96e2c650390`
- Seerahpori-Study-0.2.0-install.zip SHA-256 `6f3b04d6cdc6c41ae7c5bf45c0c6890a86bae46d836e63dfe5b56c48e7aa6964`
- Seerahpori-Study-0.2.0.apk SHA-256 `6b971d1f784e1b756b37c7c68a7abb9089d2dc32a01df640b1cb25bf68c40434`
