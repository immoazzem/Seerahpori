# Android build verification

18 December 2026 · Seerahpori Study 0.1.0 · dev.mh.seerahpori · version code 1

The debug and release builds, release lint, and all 12 automated tests passed. The signed release passed apksigner v2 and v3 verification, a 16 KiB zip alignment check, and a check of the launcher, internal classroom and ARM64 library. The unit tests run against Android framework simulations. The screen captures in this directory are generated with Robolectric native graphics at a 412 × 892 dp viewport.

| Suite | Check | Result |
| --- | --- | --- |
| ClassroomTest | refusesAnExternalStart | Pass |
| ClassroomTest | loadsDashboardWithNoLocalFilesAndHandlesFullScreenBack | Pass |
| ClassroomTest | lessonLinkStaysInTheClassroomAndOutsideTopLevelIsBlocked | Pass |
| NavigationTest | sampleStartsInternalPlayer | Pass |
| NavigationTest | languageAndNotes | Pass |
| NavigationTest | dashboardStartsOnlyInternalClassroom | Pass |
| PolicyTest | restrictTopLevelToOfficialHttps | Pass |
| PolicyTest | keepOnlyStableLessonIdentifiers | Pass |
| PolicyTest | neverStoreLoginsOrCheckoutRoutes | Pass |
| PolicyTest | allTwentySamplesUseOfficialPages | Pass |
| StoreTest | clearingRecentKeepsBookmarks | Pass |
| StoreTest | addEditReopenAndRemove | Pass |

All 20 course-guide links were present in the three public course pages. Each returned a successful page containing an embedded player. The public Seerah introduction played and paused in a desktop browser. The dashboard sent a signed-out request to the provider’s login screen.

The checks above do not establish live playback in Android WebView. Signing in with the purchaser’s phone or email, opening their enrolled course, confirming playback, rotating and reopening a real lesson remain device checks. No account or paid video was accessed.

## File integrity

- APK SHA-256 `18073593985799cbce7206d055bb5665e1a80cb6f3b0dc07c7215258598a59f2`
- Signing certificate SHA-256 `fd73ab29ad6cc88131cfaae101f74affe116bf46d3f166a08f83a96e2c650390`
