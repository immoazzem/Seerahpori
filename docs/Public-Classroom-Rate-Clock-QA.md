# Guest classroom: why the 2× speed check is still held

The classroom really selected **2.0×**. On these three two-core API 35 emulators the lesson did **not** play at twice real time. The audio renderer repeatedly ran out of output while tens of seconds of source media were already buffered. A 200 ms poll sometimes called a window “uninterrupted” even though Media3 reported multiple short stalls between polls.

**Decision:** retain the previous cumulative checkpoint, [`c4f2a091` / run 51983436967](https://github.com/immoazzem/Seerahpori/actions/runs/51983436967). Its earlier 4,173/2,122 ms fast-clock result is historical, not a guarantee. Both the [intro volume](https://github.com/immoazzem/Seerahpori/blob/bab0b6b025b7a436b4f90d955b21f8d1e7b1ade2/docs/Native-Campaign-Intro-Volume-QA.md) and the [homepage guide links](https://github.com/immoazzem/Seerahpori/blob/9cc665dce9483269c2d37520a7c9dfc607440ea9/docs/Native-Home-Guide-Catalog-Links-QA.md) retain their feature-specific results but are not newly accepted cumulative builds.

## Controlled Android comparison

[Test-only source `02ab91c177502f467d774d657d175718f1f6733b`](https://github.com/immoazzem/Seerahpori/commit/02ab91c177502f467d774d657d175718f1f6733b), branch `qa/public-rate-clock-probe`, [run 52063249540, attempt 1](https://github.com/immoazzem/Seerahpori/actions/runs/52063249540). Three independent standard public ubuntu-24.04 runners; identical API 35 x86_64, Pixel 6 profile, SwiftShader, two emulator cores and existing no-host-audio setting. No acoustic or physical-device test.

Each product APK was built **before** adding a test APK; the installed product came from a clean exact checkout. Each job passed both the 0.4.0 upgrade seed and its install-over verification, found the same absent public lesson bookmark, physically cycled all eight provider rates while paused, and measured the same anonymous advertised lesson. No account or paid content. The test only **reads** Media3; it does not write a parameter, position, quality or synthetic clock. The instrumentation blob was `0f068d6ea1e38d6be97c595d93d9501dec0d98bd` for all three, and the previous green/held production sources have identical original speed-test method bodies.

| Exact production source / job | Play tap → end: media / wall (actual) | BUFFERING entries / audio underruns | Buffered source media observed | Longest gap without a stall signal |
|---|---:|---:|---:|---:|
| [last-green `c4f2a0911f79ca2741e5b07741f90043c1c698bb`](https://github.com/immoazzem/Seerahpori/actions/runs/52063249540/job/160980920663) | 6,570 / 9,996 ms (0.66×) | 33 / 123 | 46.8–53.2 s | 637 ms |
| [intro volume `0a0840c3e687e59671fb31ee640f5dc89e3dadf9`](https://github.com/immoazzem/Seerahpori/actions/runs/52063249540/job/160980920502) | 8,000 / 9,263 ms (0.86×) | 22 / 65 | 50.0–53.3 s | 1,328 ms |
| [guide links `fdee76549af4224d8c0b1c77066d511aa437d8de`](https://github.com/immoazzem/Seerahpori/actions/runs/52063249540/job/160980920873) | 6,337 / 9,906 ms (0.64×) | 34 / 99 | 36.8–50.0 s | 550 ms |

The event counts and maximum gaps are from first to last measurement endpoint; Play→end additionally includes startup. The gap is only an **upper bound** on uninterrupted playback, not a guarantee of healthy output throughout it. The Bunny and Media3 position reads agreed on all 36 endpoint/poll samples per product at 2×. Actual Media3 `PlaybackParameters.speed` was 2.0 in all these samples; there was no reported position discontinuity during any of the three measured spans. Wall time was sampled around the SDK and native position reads on the same application looper. Event occurrence times come from Media3, not the later log flush.

| Product | Three predeclared 2× windows: raw media / paired wall ms |
|---|---|
| Last-green | 2,507/3,424 · 2,386/3,199 · 1,625/3,051 |
| Intro volume | 2,278/2,743 · 3,456/2,785 · 2,111/3,521 |
| Guide links | 2,368/3,063 · 1,956/3,201 · 1,728/3,342 |

All nine windows contained buffering and audio underruns. With only sampled READY, the second intro-volume window would conceal **four** BUFFERING transitions; its third would conceal **eleven**. No speed window was dropped from the report. The original .5× clock assertion passed in every job; the original 2× assertion failed in every job. The same symptom on the earlier green APK is evidence against blaming either unrelated new feature. It does not identify which emulator/audio-sink/SDK component caused starvation and does not establish a Galaxy S24 result.

## Reproduce without replaying media

The three [frozen traces](qa/rate-clock/52063249540/) contain only numbered numeric observer records from those exact jobs, without media, network addresses, credentials or unrelated Android logs. The [reporter](../tools/public_rate_clock_report.py) preserves the original **strict 22% tolerance**. It validates event and poll completeness, filters by Media3 occurrence time, and distinguishes an interrupted interval from a measured off-rate interval. It judges the **first** complete continuous window, not the fastest, and separately applies the same tolerance to the full **Play→end** clock, including all startup and stalls. It never subtracts buffering to manufacture a pass. A missing row, missing window, missing real parameter/Play evidence or inconsistent endpoint summary fails closed.

```sh
python3 -B -m unittest discover -s tools -p 'test_public_rate_clock_report.py' -v
gzip -cd docs/qa/rate-clock/52063249540/intro-volume-held.trace.gz | python3 tools/public_rate_clock_report.py
```

Reporter status: **0** = verified, **1** = held, **2** = incomplete input. All three original traces return **1** with no qualifying window. The separate, no-emulator evidence replay expects exactly those failures; its green status is not a classroom acceptance badge. Any future live run on this diagnostic branch must pass both the original assertion and the event/whole-wall check.

No production change or readiness delay could honestly turn these observations into working 2×. No new cumulative run, feature combination, release, merge, tag, deployment, spending, account action or parity-row promotion. A meaningful next comparison would hold the guest source fixed and change one known audio-output environment factor, or capture the same evidence on a consenting physical device. Do not rerun the same suite in hopes of a faster sample.
