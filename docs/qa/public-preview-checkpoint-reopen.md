# Public preview: reopening with a malformed playback position

**Result:** host reproduction and corrective candidate verified. No installed Android app was exercised. Branch: `qa/public-preview-checkpoint-reopen`.

| Stage | Commit | app/src/main tree | Evidence |
|---|---|---|---|
| Product baseline | `626d5135d6307a0d0a1aeba95ffedb95c4cb852a` | `e5e2499033893e1603d32d6e17f6eea727ee86fd` | Source inspected |
| Baseline reproduction | `89babc3d28a2c761e94505e9bcf489d741d2b3e6` | Same as baseline | [Run 53229762450 / job 164839838842](https://github.com/immoazzem/Seerahpori/actions/runs/53229762450/job/164839838842) |
| Corrected product / test | `920cbb2110aabb5782dee7e3f53758a0fc497d60` | `3de2b3ada20e83ae895299ee57fc2ed24156486f` | [Run 53229907063 / job 164840289953](https://github.com/immoazzem/Seerahpori/actions/runs/53229907063/job/164840289953) |

The app's classroom calls `StudyStore.playbackPosition` when opening a lesson, before loading playback. The public-preview branch reads the device checkpoint. The previous implementation trusted both its type and value. With a synthetic stored string, the read threw ClassCastException; with integers -19 and 2147483647, it returned those impossible seek targets. This is evidence of behavior with malformed input, not evidence that a normal Android write produced malformed data or that any user experienced a crash.

The correction rejects an unreadable type or a value outside 0..86400. These are read-only fallbacks to 0, not destructive resets of the shelf. Valid positions and other lessons are unchanged. A later save can replace the malformed key normally.

Both jobs ran **six independent JVM processes** against one temporary synthetic typed preference file: seed, reopen, wrong type, negative, oversized, clear. First run confirmed all three exact undesired outcomes; second run returned 0 for all three and accepted a subsequent legitimate save of 31 each time. A valid public position of 73 survived reopening, the neighbor stayed at 26, wrong-course and unknown keys were not saved, a private position of 57 was session-only and did not cross process restart, write-time clamping and reset worked, and clearing positions preserved an unrelated raw bookmark sentinel.

The harness compiles unchanged-by-the-harness StudyStore, Course and PrivateStudySession with exact production Student.lesson/preview/isMedia source, a filesystem-backed Kotlin preference adapter, and compile-only unused APIs. The actual Android API-35 regression is included in AccountSessionStoreTest but was **not run**. No Android preference XML, UI, storage crash durability, entitlement, account, remote course, video playback, S24, bookmark JSON CRUD or broad feature-parity claim. No parity register change; no build artifacts uploaded. Standard public runner using preinstalled Kotlin 2.4.21 and JRE 17.0.21.1, no dependency resolution or SDK/emulator request.
