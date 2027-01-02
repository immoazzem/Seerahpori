# Device bookmark shelf: preserve unreadable/unknown records on edit

January 2, 2027, 12:31 Asia/Dhaka. **Host data-loss reproduction → corrected host pass.** No actual user shelf or device was touched.

- Branch `qa/bookmark-shelf-preservation`
- Baseline product `920cbb2110aabb5782dee7e3f53758a0fc497d60`, app/src/main tree `3de2b3ada20e83ae895299ee57fc2ed24156486f`
- Reproduction test commit `34f68805bac5347b0d677184bcc11c642c23f44e` [53260350652 / job 164937743889](https://github.com/immoazzem/Seerahpori/actions/runs/53260350652/job/164937743889) **failed**, 15/23 assertions failed.
- Corrective product/test commit `c1e5b5e9c8f3049989712912220a9d1d28e244d0`, app/src/main tree `20457995527c70d5e5db4a0a22474c2248a21f78`, [53260480280 / job 164938120740](https://github.com/immoazzem/Seerahpori/actions/runs/53260480280/job/164938120740) **successful**, 23/23 preservation assertions and 7/7 preceding cold CRUD phases green.

## Root cause and correction

MainActivity's native bookmark editor calls StudyStore.save or remove and then refreshes the shelf. The old implementation rebuilt the stored JSON from all(), which was intended as a display projection, not a lossless view of storage: undecodable rows were dropped, unknown object fields discarded, and invalid root JSON or a wrong preference type was treated as empty. Thus a later ordinary edit could erase unreadable old data. This is a synthetic reproduced vulnerability in the storage logic; it does not establish that a user experienced corruption.

The new store distinguishes unreadable from absent; rejects writes to an unreadable root (returns false); retains untouched raw entries of a mixed array, including fields irrelevant to the current UI; when updating a known canonical link, keeps additional fields on the first matched object while replacing the three explicitly edited fields. A known targeted link is still the only deduplication/deletion key. Remove an absent link does not rewrite. This preserves fields/entries semantically, not exact whitespace or JSON formatting. The MainActivity/Compose source now checks the Boolean result, reports a localized Toast if the write was refused, and does not dismiss the draft in that case. The Compose path was source-inspected only, not compiled or run.

## Observed in the same host test

- Mixed save/delete: both accepted only the intended visible change in both runs. Baseline lost two opaque rows, the neighbor extension field, and the selected extension on update. Corrected retained all of them. That is five failing data-preservation assertions resolved.
- Malformed JSON and wrong-type roots, each save and delete: all four baseline mutations overwrote the old root. All four corrected cases preserved the original string/int exactly and returned false.
- The other six baseline failures checked truthful Boolean edit outcomes (not present in the old Unit-returning API). They pass corrected.
- Eight display or unrelated-preference controls passed baseline and corrected. The separate playback position 29 and English setting never changed.
- Seven previous cold public bookmark CRUD phases were freshly rerun corrected, retaining Bengali/emoji/quoted multiline note content, one canonical edited record, unrelated notes, deletion isolation, empty reopen and separate preferences.

Both jobs used a standard non-paid public runner, preinstalled Kotlin 2.4.21/JRE 17.0.21.1, and the same pinned 18,279-byte Android JSON parser (SHA-256 dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79). Actual StudyStore/Course/PrivateStudySession and extracted production route predicates compiled with a file-backed typed preference adapter. Neither job uploaded artifacts. No new SDK, Gradle resolution, app build, parity register promotion, live account, real SharedPreferences/UI, playback, merge, release or deployment.

Next: on an eligible authorized Android executor, replay the mixed/unreadable scenarios through actual editor Save/Delete and process restart; confirm the draft remains open and Toast is rendered. Android preference durability, native accessibility and S24 remain unverified.
