# One host-output switch on the public lesson: **inconclusive**

On the normal-output launch the Android decoder was not muted and actually decoded stereo audio, but **the monitored Linux speaker never received a matching stream**. The earlier no-host-audio condition produced no guest clock records in this pair. Removing `-no-audio` alone therefore did not establish the intended comparison or demonstrate 2× playback. Do not promote a feature on this evidence.

[CI 52069467424, attempt 1, job 161000704139](https://github.com/immoazzem/Seerahpori/actions/runs/52069467424/job/161000704139) · [test-only 1871447c3fb7834daaf9dcbfc00eb3bd3275e18f](https://github.com/immoazzem/Seerahpori/commit/1871447c3fb7834daaf9dcbfc00eb3bd3275e18f) · [previous matched-product traces](Public-Classroom-Rate-Clock-QA.md).

## Design

A single standard public `ubuntu-24.04` VM built one unmodified APK from the [last cumulative green product](https://github.com/immoazzem/Seerahpori/commit/c4f2a0911f79ca2741e5b07741f90043c1c698bb) (main tree `41fee408b78b156e195a6d776e23b1f62eab98aa`, APK SHA-256 `35f15c698522a5a11b1b82e3830f773322bd22976c9a924bedf3b3974c21e366`). The same test APK and these same product bytes were used twice. No new app version or installable was published.

Each arm booted a separate fresh API 35 x86_64 Pixel 6 AVD on the same four-CPU runner, using emulator 37.3.10.0/build 16970787, two guest cores, SwiftShader, no snapshots, and identical normalized AVD configurations. Both seeded and verified the real 0.4.0 install-over and confirmed the public lesson had no existing resume marker. Only the presence of Android's [documented `-no-audio` launch option](https://developer.android.com/studio/run/emulator-commandline#advanced) differed; the control ran first. Both had access to the same private, non-muted PulseAudio 16.1 [system-clocked virtual sink](https://wiki.freedesktop.org/Software/PulseAudio/Documentation/User/Modules/#module-null-sink). The sink does not drive a physical speaker. No player mute, audio-track removal, alternate media, synthetic seek or speed workaround. No samples, microphone, recording or network payloads were captured. Actual routing required a PulseAudio playback client, not just an emulator command-line claim.

| Observation | Disabled control | Normal startup |
|---|---|---|
| Exact APK installed; upgrade seed and verify | Both passed | Both passed |
| Host stream on the specified sink, whole test | 0 of 129 host polls | 0 of 104 host polls |
| Guest clock records | 0; Android test reported failure before emitting a trace, exact cause unrecorded | 329 complete numeric records; all eight rates reached by the UI |
| 2× media / whole elapsed since Play | **Unavailable** | **9,453 / 8,992 ms (1.05×)**, strict gate failed |
| 2× event-time evidence | **Unavailable** | 18 BUFFERING entries, 41 audio underruns, 0 position discontinuities; maximum gap without a stall signal 1,704 ms |
| Actual host stream during 2× | **No window to align** | **0 of 15** aligned host samples over 8,083 ms (offset uncertainty 170.4 ms) |

## What the normal arm did show

- All 36 fast-window SDK and Media3 position reads agreed and both selected rates stayed at 2.0. The original slow clock passed and the original fast clock failed its unchanged, strict 22% tolerance. The three prespecified fast windows were **2,941/2,757**, **2,812/2,998**, and **3,409/2,729** ms media/wall. Every window contained buffering and underruns; none was discarded. The paired result is not a substitution of a faster historical control.
- Media3 rendered **441 audio output buffers** at **48,000 Hz stereo**; player gain stayed 1.0 and phone media volume was 5 at both endpoints. It also rendered **270 video frames** and dropped **15** (observed input heights 240p/360p). **49,763–53,217 ms** of media were buffered. This proves guest decoding, not delivery to an audible speaker.
- The four-vCPU host was **91.6% busy** during the inner aligned span; the QEMU process used **3.536 host cores** and the guest app used **0.280 guest cores** over Play→end. The counters have different scopes and intervals. High host load was observed, but the experiment did not vary CPU and cannot establish it caused the stalls.

## Replay and decision

The live job failed closed on the missing control measurement (`before-play:2.0`); it did not publish a paired comparison. The [offline reader](../tools/replay_public_audio_output.py) reports each arm independently from four archived files whose SHA-256 matches the live job. It returns **2 (incomplete pair)**; the normal arm separately remains **held**. The existing speed reporter's 15 regression tests passed before the live runs. To inspect without playing or downloading any media:

```sh
python3 -B tools/replay_public_audio_output.py
gzip -cd docs/qa/audio-output/52069467424/normal.trace.gz | python3 -B tools/public_rate_clock_report.py
```

No rerun. No change to the player, speed threshold or parity counts. The earlier [49-test cumulative checkpoint](https://github.com/immoazzem/Seerahpori/actions/runs/51983436967) remains the last fully accepted one. [Intro volume](https://github.com/immoazzem/Seerahpori/blob/bab0b6b025b7a436b4f90d955b21f8d1e7b1ade2/docs/Native-Campaign-Intro-Volume-QA.md) and [homepage catalog links](https://github.com/immoazzem/Seerahpori/blob/9cc665dce9483269c2d37520a7c9dfc607440ea9/docs/Native-Home-Guide-Catalog-Links-QA.md) remain separately held. No handset, account, paid lesson, release or deployment claim. A future test would need an independently witnessed active output path, preferably on a consenting real device. Re-running this configuration alone would not add that evidence.
