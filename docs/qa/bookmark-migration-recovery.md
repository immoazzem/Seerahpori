# Bookmark migration protocol: interruption and partial-restore guard (HOST GREEN; release hold)

Jan 2, 2027 20:34 Asia/Dhaka. This isolated candidate improves the logical migration and deletion recovery protocol. It is not an Android runtime or secure-erasure verdict.

| Identity | Evidence |
|---|---|
| Branch | `qa/bookmark-migration-recovery` |
| Baseline product | `43165ee3defe243eb60bc15975423e0ab7aef2e7`, app/src/main `6baac47a5e1771881b88b218bfa1118fd69561e4` |
| Baseline test commit | `a31507090bafc4b0029c78ce19ff08f0f96d7d50`, [53310985637 / job 165097860420](https://github.com/immoazzem/Seerahpori/actions/runs/53310985637/job/165097860420), **4/25 cases green; 21 failed; 72/164 assertions passed, 92 failed** |
| Corrective product/test candidate | `ea9fb4f530bfb721c88c4f7c68d33470aa8cd12f`, app/src/main `274116f9fabeef7f82b2b14d0dff24da14cabdb0`, [53311290202 / job 165098815713](https://github.com/immoazzem/Seerahpori/actions/runs/53311290202/job/165098815713), **28/28 cases; 179/179 assertions; 28 separate cold reader JVMs** |

Both standard public Ubuntu jobs used preinstalled Kotlin/JDK and the existing pinned 18,279-byte Android JSON jar (SHA-256 dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79), actual StudyStore/Course/PrivateStudySession with verbatim route predicates, and a synthetic typed memory/disk adapter backed by temporary files. No SDK, Gradle dependency resolution, app build, actual Android preference XML, real user data or artifacts. The eight corrective writers deliberately halted with exit 77; they are not eight passing writer tests. Matching expected boundaries plus separate reader assertions are the evidence.

## Baseline and design

The [previous acknowledged writer candidate](bookmark-acknowledged-writer.md) separated the bookmark namespace but retained the old `shelf.saved` string as a shadow. Baseline showed that logical Remove left the old copy; a missing target with a legacy marker still read old data; divergent prepared/unmarked/downgrade copies could be changed without reconciliation. Six requested prepare/copy/cleanup halt boundaries did not exist (expected missing-protocol failures); two mutation boundaries did halt. These are synthetic contract tests, not 92 demonstrated user losses.

The corrected first actual Save/Delete follows four serial worker commits, not a claim of a cross-file transaction:

1. Add `bookmark-migration-v1=prepared` to legacy preferences and positively confirm it; leave legacy saved data unchanged.
2. Copy the exact unchanged prior raw JSON (not the new user mutation) to isolated `bookmarks-v1.saved` and positively confirm commit.
3. Recheck prepared marker and exact matching copies. In one legacy-file edit, remove only `saved` and set marker `done`; require positive confirmation. The target copy is already confirmed, so an interruption here preserves the prior record. It is a logical preference-key cleanup, not forensic erasure.
4. Commit the user's requested change separately and acknowledge only after the positive result. On false/exception, retain the previous confirmed in-process snapshot and refuse further bookmark mutations pending cold reconciliation. Negative commit is not a cache rollback.

The previous process-scoped serialized ledger and distinct on-disk namespace remain; unrelated playback/language edits in the legacy file need not be frozen. Same-process target reads used for copy equality are not independent disk readback; the copy's positive commit and subsequent cold tests provide the bounded evidence.

## Exact cold recovery behavior

| Simulated interruption | Observed fresh reader |
|---|---|
| Prepare after memory before modeled disk | Marker absent; legacy prior still authoritative, safe first migration retries |
| Prepare after disk / copy after memory before disk | Prepared marker, missing target; refuse edits and **do not fall back**; intact legacy retained for recovery |
| Copy after disk / cleanup after memory before disk | Prepared marker + exact matching prior copies; cold old view, safe cleanup and requested edit can resume |
| Cleanup after disk / requested mutation after memory before disk | Done marker, no legacy saved key, target prior; cold old view, subsequent requested save works |
| Requested mutation after disk before return | Done marker, logical shadow absent, new durable view read from target; no false statement that the interrupted writer returned a result |

Five injected negative-result paths (prepare, copy, cleanup, cleanup followed by an unrelated write, requested mutation) refused acknowledgment/further bookmark mutation and preserved the prior confirmed view. In the cleanup-negative case, later unrelated writes could flush the cached legacy removal and done marker, but the **unchanged target copy was already positively confirmed** and the user's new edit had not run. Unrelated English and playback changes persisted without losing the prior note. This deliberately models cached-memory changes after failure, not actual hardware error behavior.

Other fresh cases:
- Done marker + target missing, malformed string or wrong type; wrong-type marker; malformed legacy: no stale fallback and no mutation.
- Prepared but unequal copies, unmarked divergent target, or done with legacy reintroduced (old-version writer/partial restore): retain both, show only valid target read-only, block further bookmark writes.
- Authoritative empty target, fresh empty migration, and remove both known entries while retaining opaque rows: cold reader doesn't resurrect old notes.
- Held requested Save after completed migration keeps prior confirmed UI readback available without waiting on writer lock; no positive ack before release. Concurrent first migration/second editor established one copy writer and both edits survived cold readback. Bengali text, unknown object/scalar rows and extra fields retained.

## Release HOLD (not a claim of full safety)

- A legitimate crash after a confirmed prepare and before any confirmed target copy leaves intact legacy data but intentionally unavailable for automatic mutation. The app cannot distinguish that state from lost/restored target state. A clear native recovery UI (read-only diagnosed state, explicit validated backup/recovery choice, no implicit overwrite) remains necessary; current generic refusal notice is not that workflow.
- An old binary ignores the marker and may show/create legacy values. The candidate detects a reintroduced legacy copy only when marker evidence remains. It cannot prevent intentional downgrade, arbitrary file edits or restoring a complete pre-migration backup that contains neither marker nor target. Partial backup/restore combinations with missing evidence may be indistinguishable. Do not advertise prevention of all restoration/resurrection.
- The positive legacy cleanup removes a logical key, not forensic/secure erasure of prior XML, backups, copies or old app data. Actual Android SharedPreferences failure and power-loss semantics may differ from the modeled backing. Verify Android platform migration, backup exclusion/restore design, signer/version upgrade and user-facing behavior before shipping.
- MainActivity/ClassroomActivity async acknowledgment source remains from the previous candidate, not Android-compiled or exercised. The prior native durability test seed was adjusted to use completed-migration fixture aliases, so its future held write tests requested mutation, not the preliminary copy. The real Android migration/cleanup interruptions, actual app UI, process recreation, preference XML/backup, physical device and previous full 60+14 and older suites remain unverified on this candidate; earlier counts are not claimed rerun unchanged.

Next: qualify actual Android compile/executor; validate the real upgrade from a disposable v0.4 fixture, explicit blocked-state recovery design, real app storage/backup/downgrade and both native editors, followed by the six native durability scenarios. Do not merge, release, deploy, distribute or claim secure deletion or actual user-data recovery.
