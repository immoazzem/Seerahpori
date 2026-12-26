# Public lesson: paused picture-in-picture re-entry

**Disposition: focused diagnostic passed; no product fix or cumulative promotion.** Android API 35 x86_64, public guest lesson, native Bunny 4.2.2 / Media3 player. On both fresh instrumentation invocations the paused second tap reached the actual SDK button, the classroom asked Android to enter PiP, Android returned true and separately delivered the mode callback. Explicit Play also reached the real player. The two older failures did not recur here; this does not establish their causes.

## Provenance

- Parent: [last fully green volume proof db9b217](https://github.com/immoazzem/Seerahpori/commit/db9b21798a85f009e5405f3263c61177b9bbbeb5); its tested source was [ff026dc](https://github.com/immoazzem/Seerahpori/commit/ff026dc6f0027cdcac0e59ec24b85318b4365836), [CI 51899173033](https://github.com/immoazzem/Seerahpori/actions/runs/51899173033): 36 device invocations, 260 host tests and 27 JavaScript tests. These are historical baseline totals, not tests rerun by this diagnostic.
- Branch `qa/public-pip-reentry-trace`, tested [53c567b](https://github.com/immoazzem/Seerahpori/commit/53c567bd7aca566e5b1fc6b2a67a6a73e467daaa). Tracked `app/src/main` tree stayed `13a7acfca423b79003241402049556f6ed7b0ff1`. The dedicated workflow checks that hash and applies a small logging patch to the **disposable debug build only**. No release source changes.
- [CI 51922368237](https://github.com/immoazzem/Seerahpori/actions/runs/51922368237), [reader job 160532428510](https://github.com/immoazzem/Seerahpori/actions/runs/51922368237/job/160532428510), attempt 1: **4/4 invocations** (two debug fixture seed/install-over checks, one immediate PiP journey, one separate focus-stability comparison). Standard public Ubuntu runner. No host, release lint, JS or cumulative outline job in this run.
- Prior blockers were distinct: [CI 51916627117 / 160513936032](https://github.com/immoazzem/Seerahpori/actions/runs/51916627117/job/160513936032) failed on the second, deliberately paused entry after **5,565 → 7,584 → 9,952 ms**; [CI 51909683313 / 160491826212](https://github.com/immoazzem/Seerahpori/actions/runs/51909683313/job/160491826212) verified a paused round trip at **11,375 ms** then failed at explicit Play. Both used the same PiP test and relevant classroom methods as the green base. No evidence assigns either failure to the outline.

## What was exercised

The inherited gesture, system Expand, inline controls/identity/volume, clock, paused stability, explicit Play and system Dismiss assertions were retained. The immediate case added **no settling wait, retry, programmatic PiP invocation or replacement Play control**. As in the inherited test, inline playback must have progressed after Expand before Pause; “immediate” means no added wait for focus or animation after that pause. The second case starts a separate process and classroom, and waits **only before its second PiP tap** for RESUMED + focused input, enabled/clickable attached button, near-opaque ancestors and unchanged visible bounds for at least 350 ms. It is a comparator, never a fallback or retry.

The app-window touch observer delegates the original event. The real SDK ImageButton gets a passive DOWN/UP observer which returns false and preserves its [existing click listener](https://github.com/BunnyWay/bunny-stream-android/blob/4.2.2/bunny-stream-player/src/main/java/net/bunny/bunnystreamplayer/ui/widget/BunnyPlayerView.kt#L634-L636). The debug patch distinguishes guard rejection, framework return/throw and the later mode callback; a separate Media3 listener reports play intent, playback, and clock state. Only the diagnostic tag was captured. No credentials, private lessons, signed media URLs or general device logs were exported.

## Results

| Guest journey | Immediate single tap | Separate stable-focus single tap |
|---|---:|---:|
| Playing clock: before first PiP → floating → inline | 5,431 → 10,388 → 13,720 ms | 5,367 → 8,672 → 10,919 ms |
| Paused second entry, time from observed Expand acceptance to physical window DOWN | 3,979 ms | 2,479 ms |
| Classroom at second tap | RESUMED, focused | RESUMED, focused |
| Visible target chosen → fresh before touch, alpha | y=843–861 → 810–861; 0.50 | y=756–861 unchanged; 1.00 |
| Provider ImageButton received | DOWN + UP at screen (817.5, 852); UP local y=96 | DOWN + UP at screen (817.5, 808.5); UP local y=52.5 |
| Activity → Android | NativeReady; framework returned true | NativeReady; framework returned true |
| Actual second pinned callback after that return | 1,670 ms | 1,715 ms |
| Paused clock: before PiP → after Expand | **13,746 → 13,746 ms** | **10,935 → 10,935 ms** |
| Explicit Play after paused expansion | Actual Play command → SDK Play → Media3 playing | Actual Play command → SDK Play → Media3 playing |
| Final playing PiP: entry → closing; saved | 16,322 → 21,546 ms; **21s** | 14,187 → 19,483 ms; **19s** |

The two processes have independent timing. Do not infer from wall-time differences that the comparison sped up input. In each process **three provider DOWN/UP pairs, three Activity calls, three true framework returns and three pinned callbacks** were observed. Each real moving decoder stopped on system Dismiss; the neighboring lesson bookmark remained unchanged.

**What this narrows:** mere nonempty geometry did not mean settled chrome. In the immediate arm the chosen second target was only 18 px high; it grew to 51 px by the fresh sample. Root and screen coordinates agreed, input reached the moving ImageButton, and entry succeeded. In the comparator its 105 px-high target was stable. This makes moving geometry a concrete lead if a future attempt misses, not an explanation of a historical failure lacking touch telemetry. If a failure recurs, compare window and provider DOWN/UP, guard/return and framework callback **on that failing attempt**. For post-Expand Play, inspect the separately recorded actual UI command and Media3 state before attributing it to PiP entry.

No production workaround, raw Back hook, silent rerun, outline cherry-pick, release, merge, S24 verification, installed-user signer claim or account action. The full-outline cumulative gate remains separate; both earlier red runs remain red.
