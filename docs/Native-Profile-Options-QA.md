# Signed-in profile: field editing options (ACC-08)

An authorised, read-only inspection of the first-party profile showed a name and two contact rows. In the observed account the mobile row was explicitly labelled as the sign-in identifier and explained that it could not be changed here; the name and email rows each showed an enabled Edit button. No editor was opened, no field value was recorded, and no account change was attempted. Do not infer every account uses a mobile login.

Home → Profile now has a native “Show editing options” view. It describes only the controls that appear on the current profile. Opening this preview neither reveals the masked contacts nor follows an edit action. Ambiguous markup produces no editing claims. The single, fixed first-party profile GET is fenced by the current signed-in session before and after parsing. Revealed details and the open preview are discarded on revalidation or sign-out. Unit and Compose journeys use invented accounts only.

ACC-08 is Partial, not a working editor. Input validation, recovery, linked-provider behaviour, saving and reading the saved profile remain unverified and are not enabled. The previous accepted build, private video playback, gift flow and all account data are unchanged by this feature. QA branch only; no release or device installation requested.

## Verification on 25 December 2026

- [Tested source `e5d7a230e1bfb5011f35f8a51dc3e2eeae5c752b`](https://github.com/immoazzem/Seerahpori/commit/e5d7a230e1bfb5011f35f8a51dc3e2eeae5c752b) and [Actions run 51695074528](https://github.com/immoazzem/Seerahpori/actions/runs/51695074528): both jobs passed on this exact commit.
- The [host job](https://github.com/immoazzem/Seerahpori/actions/runs/51695074528/job/159802639671) ran the complete Android host test suite and release lint, followed by all 27 JavaScript player/lesson checks. Locally, three new privacy regressions were red on the unmodified parser; the seven focused tests passed with the change, using invented values.
- The [API 35 emulator job](https://github.com/immoazzem/Seerahpori/actions/runs/51695074528/job/159802639207) recorded 17 successful instrumentation invocations. The new Home → Profile test opened editing options, kept contact values masked until explicitly revealed, discarded the previous account's details and lock state, and signed out without contacting a provider action. Existing debug upgrade, classroom, PDF, gift and public-video checks remained green.
- The signed-in website's visible row hierarchy and enabled/locked controls matched the parser's selectors on reinspection. This was a structural browser check, **not** a live-account Android write or integration test. No profile editor, save, link, OTP or submission was used.
- The 83 distinct tracker rows are now **20 Native, 34 Partial, 18 Planned, 10 Trial, 1 Web**. This docs-only proof does not change the tested source or create a release.
