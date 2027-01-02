# Bookmark write acknowledgment: isolated migration candidate (HOST GREEN; release hold)

Jan 2, 2027 18:36 Asia/Dhaka. The prior preservation fix is not an Android durability guarantee. This QA branch is a **storage migration and UI integration candidate**, not a release-ready fix. No actual Android UI or preference XML was exercised.

| Identity | Evidence |
|---|---|
| Branch | `qa/bookmark-acknowledged-writer` |
| Baseline product | `c1e5b5e9c8f3049989712912220a9d1d28e244d0`, app/src/main `20457995527c70d5e5db4a0a22474c2248a21f78` |
| Baseline tested | `54016a283896a27060aba895bd1ecac1e2deb703`, [53297870607 / job 165056773830](https://github.com/immoazzem/Seerahpori/actions/runs/53297870607/job/165056773830), **17/51 passed and 34/51 failed** |
| Corrective product/test candidate | `43165ee3defe243eb60bc15975423e0ab7aef2e7`, app/src/main `6baac47a5e1771881b88b218bfa1118fd69561e4`, [53298220275 / job 165057858471](https://github.com/immoazzem/Seerahpori/actions/runs/53298220275/job/165057858471), **60/60 writer/control assertions + 14/14 independent cold JVM readback checks** |

Both standard public runs downloaded only the prior pinned Android JSON jar, 18,279 bytes, SHA-256 dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79. Kotlin 2.4.21/JRE17.0.21.1 preinstalled; no SDK, Gradle dependency resolution, APK or uploaded artifacts. Compiled actual production StudyStore/Course/PrivateStudySession and verbatim route predicates with a synthetic typed SharedPreferences/Looper adapter. No actual Android write failure, clock timing or user data observed.

## What was reproduced

Android [SharedPreferences.Editor.apply documentation](https://developer.android.com/reference/android/content/SharedPreferences.Editor#apply()) distinguishes immediate in-memory changes from asynchronous disk work. The deterministic host boundary implements that distinction, and also models a negative commit result with changed in-memory data. It can inspect the real temporary backing file separately from the cached model.

- On both Save and Delete, baseline returned positive before release and showed unconfirmed data. It did not produce a confirmed target file and did not retain the prior visible snapshot. There was no claim that real hardware had lost a note.
- In the four first-write / existing-target × Save / Delete failure fixtures, baseline reported success, showed the dirty in-memory map (same/new StudyStore), accepted more writes and later persisted that candidate when writing English preference or playback position. Android's documented in-memory-first semantics plus the modeled entire-map write motivated the separate namespace. No freezing of unrelated persistence.
- Baseline also did not serialize the held writer and rejected neither a simulated main-thread write nor a malformed new-format target. These included intended new-contract checks, not 34 independent real user defects.

## Candidate behavior, observed on host

- Device-only bookmarks move to a separate `bookmarks-v1` preferences namespace. Until first successful mutation, read the legacy `shelf.saved` JSON; once the new value exists, it is authoritative even when empty/opaque-only. An unreadable or wrong-type root in either relevant namespace refuses mutation; a corrupt new value must not resurrect legacy entries. The old legacy JSON is retained untouched as an unresolved migration shadow.
- A per-preference-object process ledger exposes an immutable last-confirmed raw JSON string independent of the preference cache. Same-process reads stay on the old snapshot while the write is held; they do not take the writer lock. One writer serializes the two StudyStore instances. A positive worker commit publishes; false/exception retains the confirmed snapshot and refuses subsequent bookmark mutations in this process. No guessed rollback or same-process disk readback.
- Both modeled held writes had no positive ack before release; confirmed values after release were correct. All four negative-result paths retained the prior same/fresh-instance visible snapshot even though dirty candidate memory changed. A second write was refused; later English and playback changes still persisted (false, position44) independently without flushing the dirty bookmark candidate.
- Concurrent edits survived; a simulated main-thread direct bookmark call refused without mutation. Canonical query/fragment edited without duplication, Bengali/quotes/newline/emoji preserved, title120/note5000 limits, repeated Remove and history reset worked; opaque objects/scalars and extension fields retained. Separate cold process observed confirmed Saves/Deletes, prior snapshots from the simulated failed commits and updated unrelated preferences, two concurrent edits, no legacy resurrection, and the surviving canonical note.
- The previous 23+7 host passing checks remain evidence for the old storage format, not claimed rerun unchanged on this migration. Equivalent relevant controls are in the new 60+14 suite.

## UI source integration only

MainActivity and **ClassroomActivity** are both actual write entry points. The old classroom path ignored Boolean and closed the editor unconditionally. The candidate routes both synchronous store methods through Dispatchers.IO, throws a shared refusal on false, and updates visible data only after positive result. Both use the shared EditPage suspend callback; while pending the draft fields, Save/Delete and dismiss actions are guarded; failure surfaces a localized notice and keeps the draft. These Kotlin/Compose files and updated native test fixtures were source-inspected but **not compiled or run**. Activity recreation/cancellation during an in-flight save, stale or competing editor session, actual error notice, real disk failure, and prior Android suite compatibility remain open.

## HOLD: migration/privacy and actual Android

The duplicate legacy bookmark data remains on disk by design in this provisional branch; deletion is presently logical in the new authoritative namespace, not erasure of the retained old copy. A downgrade or partial backup/restore could re-expose that legacy shadow if the new namespace disappears. Do not ship until safe migration marker/cleanup/downgrade/backup semantics and retained data privacy have explicit acceptance and tests. No blind legacy removal to force a green migration. A real negative commit result can be uncertain even on disk; the simulation kept its backing unchanged, not a proof of Android rollback.

Next: compile exact candidate and adjusted [native durability gates](bookmark-durability-native-gate.md) on a qualified offline Android host. Verify real prior v0.4 preference import, malformed/unknown row preservation, separate physical preference files, pending Save/Delete in both native editors with activity recreation and no false closure, commit failure with untouched confirmed snapshot, cold reader after controlled SIGKILL, backup/restore and legacy shadow treatment, and all old native tests. No merge, release, deployment, spending, distribution or phone action.
