# Reading a campaign e-book description in native Android

**Entry:** All courses → Quran learning bundle → View campaign terms → select a named e-book. The new details pane is part of the Android app. It is separate from the bookstore, the user's library and the curriculum.

## What the public site does

The [campaign](https://www.seerahpori.com/lp/quran-shikhi) starts with an empty dialog in its server-rendered markup. Its 24 named e-book buttons populate that dialog when selected; the “more” tile is not a book. In a live browser, selecting the second title showed 73 pages, language and publisher, author, a description, six highlights, 41 contents headings and an author biography. A second browser selection confirmed that a subtitle, when published, is displayed separately from the title. Neither interaction opened an e-book or a checkout.

## Matching and availability

The native reader pairs the active, explicitly labelled popup button with its own public dialog record in the same campaign response. It checks the enclosing section and heading, the unique title, record ID and same-site cover key, and the crossed-out amount on the card against that record. The latter two are comparison keys, not an image request or a price quote. No JavaScript, embedded instructions or publisher-side action runs. Unknown shapes, external or scripted controls, and ambiguous identities cannot open a detail. Regular campaign information and harmless title-only rows remain readable.

Selecting a title, refreshing, or recreating the details pane fetches the anonymous campaign again. A title reused for another book does not replace the original choice, and a withdrawn description does not remain visible after refresh. Missing page counts are omitted rather than guessed. The terms on the separate bundle and the account’s actual entitlements are not mixed into the display.

## Verification

| Check | Result |
| --- | --- |
| [Test-only red `f5373cc0`, reader 160657243048](https://github.com/immoazzem/Seerahpori/actions/runs/51962031462/job/160657243048) | The original app reached the public guest campaign, then failed because it had no native action for the first book. Its Kotlin reader returned the 24 titles without dialog data. |
| Fresh public response | The production Kotlin reader matched 24/24 controls. Book 2 had 73 pages, 6 highlights and 41 contents entries; book 24 omitted page count and had 6 highlights and 19 contents entries. No raw pages, artwork or book files were committed. |
| [Initial implementation `8b7eb588`, run 51962970620](https://github.com/immoazzem/Seerahpori/actions/runs/51962970620) | Host 160660223643: **307/307**, no skips, release lint, **27/27** JS. Reader 160660223342 walked all 24 native book actions and opened two separate details. It checked the last contents entries, present versus absent page count, both ways back, and catalog search. After 37 successful device invocations an inherited free-class test failed: it had verified the real classroom URL, dispatched Back, then threw on its first poll for a temporarily absent Compose root. |
| [Review correction `bb5a31ac`, run 51963485054](https://github.com/immoazzem/Seerahpori/actions/runs/51963485054) | Count every displayed title across shelves and reject pointer/action attributes throughout the button subtree. Two new negative fixtures and the other 14 focused JVM tests passed; the reader still matched all 24 live controls. Reader 160661847169 again passed the new guest journey. Later, after 39 successful invocations, the separate course-introduction test failed inside Compose’s slot writer during Activity destruction after its SDK-start marker. The trace does not establish why the Activity was torn down. |
| [Withdrawal test on API 35, run 51964381842](https://github.com/immoazzem/Seerahpori/actions/runs/51964381842) | Reader 160664654332 passed both the live guest journey and a controlled three-read withdrawal: tapping Refresh removed the previously visible description, without opening another destination. Later an unchanged gift-card check failed in Espresso/Compose draw/measure while awaiting discovery after Back. A host simulator thread-mode experiment was unsuccessful: after a wrong-thread failure in host 160661847437, host 160664653797 showed Compose's Robolectric idling strategy calling Espresso on the UI thread before that test body ran. |
| [Final source `da62d125`](https://github.com/immoazzem/Seerahpori/commit/da62d12550bbec7c66f6e5e33239906fcc38d6e4) | The refresh tap and all of its UI assertions run on Android instrumentation. The host independently checks the same production identity resolver against unchanged, edited, withdrawn and replaced records; both other host Compose book screen tests remain. The inherited free-class return poll now treats absence of a root as “not ready”; its existing 15-second limit and required course/search assertions were not relaxed. All **17** focused JVM cases passed with the final Kotlin source. |

## Final cumulative CI

Source: [`da62d12550bbec7c66f6e5e33239906fcc38d6e4`](https://github.com/immoazzem/Seerahpori/commit/da62d12550bbec7c66f6e5e33239906fcc38d6e4), branch `qa/native-campaign-book-details`, [run 51965299491](https://github.com/immoazzem/Seerahpori/actions/runs/51965299491).

- [Reader 160667562771](https://github.com/immoazzem/Seerahpori/actions/runs/51965299491/job/160667562771): **44/44 Android API 35 invocations, first attempt.** This is an x86_64 emulator, not a physical S24. Both new tests and all 42 inherited invocations passed together.
- [Host 160667563048, first attempt](https://github.com/immoazzem/Seerahpori/actions/runs/51965299491/job/160667563048): all book checks passed. One unrelated, unchanged public-practice fixture timed out among 309 host tests. This fixture had passed the three immediately preceding complete host suites; the log did not identify which of its two 15-second waits expired. Its code and timeouts were not changed. Only the failed host job was rerun, at the identical SHA.
- [Host 160674042251, the one host-only retry](https://github.com/immoazzem/Seerahpori/actions/runs/51965299491/job/160674042251): **309/309 Android host tests**, zero failures, errors or skips; release lint passed; **27/27 JavaScript checks**. The cumulative run finished with both jobs green, with the original successful reader carried forward, not rerun.

## Scope

PUB-08 remains **Partial**. The 83-row register is unchanged: **20 Native, 36 Partial, 16 Planned, 10 Trial, 1 Web**. This covers reading publicly displayed campaign book descriptions, not ebook reading, PDF delivery, account access, commerce, or fidelity to the site's cover carousel. No private content, purchase, production change, signed release or physical S24 verification is claimed.

