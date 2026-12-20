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
