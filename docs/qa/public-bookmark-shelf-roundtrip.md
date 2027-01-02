# Public preview bookmarks: save, edit, reopen and remove

Host result 2027-01-02 10:30 Asia/Dhaka: **seven of seven cold JVM phases passed**. The app's bookmark callback in MainActivity calls StudyStore.save/remove followed by refresh, which reloads StudyStore.all(). This check invoked those production store paths, not Compose buttons. No product code changed.

- Branch: `qa/public-bookmark-shelf-roundtrip`
- Product: `920cbb2110aabb5782dee7e3f53758a0fc497d60`; exact app/src/main tree `3de2b3ada20e83ae895299ee57fc2ed24156486f`
- Tested commit: [cb088f1adbb0a9a047f388501885c74f628502f9](https://github.com/immoazzem/Seerahpori/commit/cb088f1adbb0a9a047f388501885c74f628502f9)
- [Run 53248387256 / job 164899737350](https://github.com/immoazzem/Seerahpori/actions/runs/53248387256/job/164899737350), standard public Ubuntu 24.04, no artifacts. Kotlin 2.4.21 and JRE 17.0.21.1. Fixed Android JSON parser 18,279 bytes, SHA-256 dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79.

| Separate host process | Result |
|---|---|
| Create | Two fixture bookmarks stored and independently decoded. Bengali text, newline, emoji, quotes and backslash round-tripped. |
| Reopen and edit | Exact notes survived a fresh process. A query/fragment variant of the same study link updated the original instead of creating a third record. Neighbor unchanged. |
| Reopen and check bounds | Updated title and note survived; a different record was limited to 120 title and 5,000 note characters in the ASCII boundary fixture. |
| Remove one | Only the selected bookmark disappeared; repeating remove did not affect the other. |
| Reset private history | The history ticket changed and the separate device bookmark remained. This is not an account-sharing or sign-in test. |
| Remove last | Persisted JSON was a valid empty array. |
| Reopen empty | No bookmark reappeared. Independent playback checkpoint (29) and language preference remained. |

Synthetic data only. StudyStore, Course and PrivateStudySession were compiled from the product source. The shared-preferences adapter is synchronous and file-backed; the JSON parser was real, not a stub. This does not test actual Android SharedPreferences, process death during a write, Compose, private account access, playback, a real handset, or broader website parity. No SDK or Gradle resolution, APK, live enrollment, deployment or merge. Next: drive Save → edit → reopen → remove through the native UI with real preferences on an eligible Android executor; include a second untouched note.
