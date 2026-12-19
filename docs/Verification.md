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
