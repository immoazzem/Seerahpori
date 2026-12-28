# Free guide, refund policy and local Saved shelf: one launcher journey

**Result:** On an API 35 x86_64 emulator, a learner could leave the Ummul Muminin free guide to read the course's refund rules and return to exactly the same place. An unfinished public-lesson note survived Android recreating the app's main screen. Only pressing **Save** wrote it. At the same time, Home stopped showing the previous fixture's enrollments, without erasing the note or the existing device bookmark.

## Evidence

[Run 52174370133](https://github.com/immoazzem/Seerahpori/actions/runs/52174370133) passed on its first attempt. [Tested commit `4b7912e3`](https://github.com/immoazzem/Seerahpori/commit/4b7912e31f8d9d1a624a8162deb0a16ab11a9933) added [one instrumentation test](https://github.com/immoazzem/Seerahpori/blob/4b7912e31f8d9d1a624a8162deb0a16ab11a9933/app/src/androidTest/java/dev/mh/seerahpori/IntegratedGuideShelfDeviceTest.kt) and its workflow selection, not a product change. The production app is unchanged from [`6b60e4f0`](https://github.com/immoazzem/Seerahpori/commit/6b60e4f00558df9e4297360a780c941e75930f5c).

- [Android job 161336742382](https://github.com/immoazzem/Seerahpori/actions/runs/52174370133/job/161336742382): **5/5 invocations**. Two checked the disposable, same-debug-key 0.4.0 → 0.5.0 package update (seed then verify). The other three were the combined launcher journey, the withdrawn-course control, and the removed-bookmark control.
- [Host job 161336742051](https://github.com/immoazzem/Seerahpori/actions/runs/52174370133/job/161336742051): **406 tests**, zero failures, errors or skips; **27/27 JavaScript** tests and release lint passed.

| Step | Observation |
| --- | --- |
| Home → My courses | The first Android-created MainActivity received five invented enrollments. All showed 5, Ongoing 2, Completed 1. The finished example showed 8/8; an inconsistent example showed “Progress unavailable.” |
| Free guide → Details → refund policy → Back twice | The native course and policy used live, anonymous publisher pages. The title, the refund link on that course and a policy section were checked against those pages. System Back returned to **2232 → 2232 px** at the course fee, then **1734 → 1734 px** at the originating guide row. Neither Back opened the course search. |
| Guide → type note → recreate → Save | The selected public lesson's edited title and two-line English/Bengali note survived replacement of MainActivity by a distinct instance. The local shelf contained only the upgrade seed before and after recreation. Tapping Save added exactly that lesson's bookmark. |
| Home → Saved | The second instance received a local signed-out response; no previous course card or “See all” remained, and Home offered sign-in. Saved showed both the new note and the seed. The original recent entry and a separate saved public-preview position (47 seconds) were unchanged. Two in-memory enrollment reads; no cookie at the dashboard URL, login, classroom or external handoff. |

The separate negative controls used test data: withdrawing a course from the catalog hid it without requesting a substitute; a returned detail for a different course was not displayed. Removing a saved local record while editing did not restore its draft. Independently adding the same URL back kept the editor closed until tapped, and then showed only the replacement text.

## What is still open

This is **guest reading with synthetic enrollment states**, not a live account sign-out, a network enrollment test or authenticated parity. Saved refers to a device-local bookmark, not a private website note. Activity recreation here is not process death, force-stop or physical-phone evidence. The debug upgrade is not a signed release or a test on a Galaxy S24 Ultra.

For actual account acceptance, compare Home after refresh/reopen with the website's **unfiltered** My Courses for independently known empty and enrolled states, then confirm an already-expired session shows neither zero enrollment nor old cards. Record only whether the states/counts agree. Do not create these conditions by changing an account or opening a paid lesson. These checks were not performed in this gate.

The [last complete Android gate](https://github.com/immoazzem/Seerahpori/actions/runs/51983436967) remains [`c4f2a091`](https://github.com/immoazzem/Seerahpori/commit/c4f2a0911f79ca2741e5b07741f90043c1c698bb). Neither the separate [2× clock](https://github.com/immoazzem/Seerahpori/blob/ed0a64a02511f2d6913e3a780312ac2c86b68622/docs/Public-Classroom-Rate-Clock-QA.md) nor [quality selection](https://github.com/immoazzem/Seerahpori/blob/316f26ac9ed72226564f140678d1f89764035e86/docs/Native-Classroom-Quality-Selection-QA.md) was requalified. The [register](Parity.md) stays at **83: 20 Native / 36 Partial / 16 Planned / 10 Trial / 1 Web**. No release or parity promotion.
