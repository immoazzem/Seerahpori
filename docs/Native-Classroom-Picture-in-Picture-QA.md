# Explicit picture-in-picture on a free lesson

A learner can tap the provider’s picture-in-picture (PiP) control on a playing public preview, watch in Android’s floating window, and expand it back into the same lesson. Paused stays paused. Closing the floating window stops playback and saves the current **local** position. Pressing Home normally still pauses: the app opts in to a tap, not automatic background play.

## Source and scope

- The [official free Seerah Shikkha lesson](https://www.seerahpori.com/courses/seerah-shikkha/preview/deccc9a1-20f1-462a-a45c-decde42f6f90) visibly offered **PIP**, separately from fullscreen, in its embedded web player. Its Settings menu showed Quality and Speed; Quality listed Auto (then reporting 1080p) and 240p, 360p, 480p, 720p and 1080p. The Android test below covers PiP only. No claim about changed quality, a caption track, or another lesson.
- The pinned [Bunny SDK PiP control](https://github.com/BunnyWay/bunny-stream-android/blob/e3374644a767f18325006595ce775cde042124b1/bunny-stream-player/src/main/java/net/bunny/bunnystreamplayer/ui/widget/BunnyPlayerView.kt#L1100-L1158) respects the provider’s settings, uses the existing activity and passes the video’s bounds/aspect ratio to Android. Its device check alone did not register the classroom as a PiP host. Android [requires the host declaration](https://developer.android.com/develop/ui/views/picture-in-picture#declare).
- Only the classroom activity opts in. It accepts the SDK request only for a ready native player and a known public preview; private/embedded/idle paths are not eligible. The same SDK view stays attached. In PiP, its normal control bar and the course UI are hidden; Android owns the window. No overlay permission, new background service, automatic Home entry, video extraction or changes to provider settings.

## Test before fix

Cumulative parent: [`0b7438383628bb0d8fe66fb15ecd3e8cd5982787`](https://github.com/immoazzem/Seerahpori/commit/0b7438383628bb0d8fe66fb15ecd3e8cd5982787). [Test-only `c12047aff351daa433d413498f46b897d47ac3ad`](https://github.com/immoazzem/Seerahpori/commit/c12047aff351daa433d413498f46b897d47ac3ad), [Android red](https://github.com/immoazzem/Seerahpori/actions/runs/51836963098/job/160258610648). After both 0.4.0 upgrade phases passed, the real public lesson was advancing and its SDK PiP button was visible. A tap did **not** pin the classroom. The instrumentation job stopped at that assertion, **not** a full baseline suite. Its [companion job](https://github.com/immoazzem/Seerahpori/actions/runs/51836963098/job/160258610411) passed 260 host tests, release lint and 27 JavaScript checks.

## Fixed candidate and complete check

[Production source `78f07e07b233b2bcdf729fca10d36a66cc3d035c`](https://github.com/immoazzem/Seerahpori/commit/78f07e07b233b2bcdf729fca10d36a66cc3d035c) · [CI 51837678973](https://github.com/immoazzem/Seerahpori/actions/runs/51837678973), attempt 1.

The test opened the native guest classroom using its normal public-lesson intent, tapped Play and physically tapped the SDK’s PiP button. Android reported real pinned-window mode; the picture occupied at least 94% of the activity in each dimension, without the lesson transport or list. To expand or close the window the test used Android’s own advertised accessibility actions. It did not call the activity’s mode setter, simulate a lifecycle change or relaunch the lesson.

| Action | Observed decoder and app state, API 35 x86_64 |
| --- | --- |
| Pin during play, then expand | 5,288 ms before PiP; 9,888 ms floating; 14,623 ms inline. Same activity, task, lesson and SDK player. |
| Pause, pin, then expand | 14,707 ms before and after. No automatic Play or seek. |
| Pin while playing, then close | 17,715 ms in PiP; 23,063 ms before closing. Playback stopped; this lesson’s bookmark was 23 s. The neighbouring lesson was untouched. |
| Normal fullscreen Home → Overview → Back (existing regression) | 8,065 ms at Home, restored and still paused at 8,065 ms inline; explicit Play reached 9,359 ms. |

[Android job 160260914289](https://github.com/immoazzem/Seerahpori/actions/runs/51837678973/job/160260914289): **35/35** instrumentation invocations passed, including the two same-test-signer upgrade phases, existing fullscreen/Home/Overview, all eight speeds and the new PiP journey. [Host job 160260914614](https://github.com/immoazzem/Seerahpori/actions/runs/51837678973/job/160260914614): **260/260** host tests (no skips), release lint and **27/27** JavaScript tests. No rerun or substituted partial suite.

**Limits:** emulator and one real, public preview; not a physical S24, production signer, release APK, private playback, provider completion/synchronization or full web parity. CLS-05 stays Partial; no 83-task status count changes. A useful separate check is to change Quality from the SDK menu on a playing public lesson, verify the actual decoder resolution, and switch back to Auto without disturbing the playhead.
