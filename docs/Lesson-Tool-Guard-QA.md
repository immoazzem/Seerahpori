# Lesson-tool confirmation guard QA

24 December 2026 · isolated development branch · based on cb3335117bc15cc073b0bcc2432634f26d7cf6fa

## Scope and evidence

- App source: the production adapter (`app/src/main/assets/lesson-tools.js`) and the native `ToolSession.perform` now carry an attempt UUID plus exact attachment name, MIME and byte count. The adapter requires one staged File object, consumes its single-use receipt before the click, and rejects missing, replaced, extra, incomplete and preview-only attachments. Before preparing a homework answer it rejects existing media controls. A website that consumes the input into preview-only state must be separately verified; the trial intentionally refuses submission in that case.
- Quiz grading compares the current question/options and navigation index as before, plus reviewed question count, selected option, answered flags and submit label. Retake requires the reviewed result and confirmed state. The current website exposes visible answered flags, not a complete hidden answer vector; no claim is made about other unseen choices or server validation.
- Real account mutations were not performed. Existing player/media assets, authentication, package identity, version code and signing configuration were not changed.
- Red: exact pre-change lesson adapter tested under Node 24.24.0, 6 pass / 17 fail of 23. Failures were the intended incorrect click/prepare decisions.
- Green: the revised adapter and all 23 lesson tests passed under Node 24.24.0. Four unchanged video adapter tests also passed. Tests were run with the exact source and test files read from the GitHub connector and supplied to Node via stdin (read-only workstation); only the tests' source-file loading line was replaced by an exact source string. These are synthetic DOM fixtures, not an Android runtime.
- Updated existing network-disabled Android WebView instrumentation fixture for attachment ID, metadata, stale text-only submission and changed reviewed quiz selection. It has not been compiled or executed: the attached environment is read-only and has no Android SDK or Gradle runtime/cache available. No private hosted CI was triggered because included capacity was not verified.
- No signed APK produced; no update to the existing app. The v0.4.0 release remains the owner baseline. Do not install a debug or differently signed build over it.

## Before integrating or releasing

1. Run the checkout's full `node --test tools/*.test.cjs` and Android Gradle unit, lint and existing instrumentation checks from a writable, configured environment.
2. In the Android WebView fixture, verify that the exact selected File remains identifiable through the DOM change event and that sending a different reviewed snapshot is rejected.
3. Use an authorized test account to check actual homework receipts, file identity/preview behavior, quiz grading, retakes, interruption and duplicate prevention; do not submit on the owner's behalf. Keep guest, non-entitled and entitled states separate.
4. Verify normal playback and a same-signer upgrade preserving data before distributing a new APK.
5. Continue the 83-task parity inventory; next useful read-only flows include public catalog/book information, public practice setup and native student services. This QA change does not make the website parity complete.
