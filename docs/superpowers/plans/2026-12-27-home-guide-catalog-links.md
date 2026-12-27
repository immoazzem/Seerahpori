# Native learning-guide catalog links implementation plan

> For agentic workers: use the test-first implementation workflow for each task.

**Goal:** A guest can enter the native catalog from either section that advertises it on the homepage and return to the point where they were reading.

**Architecture:** Extend each parsed teaching-method or vision section with an optional catalog label, never an executable URL. The source is the anonymous first-party homepage; display only its own verified public section action. Keep the reading position for the lifetime of one guide visit.

**Scope:** PUB-01 stays Partial. No external handoff, account, checkout, media, device setting, signing, main change or release.

- [ ] RED: exercise the real guest Home → How learning works entry, independently compare both links to the publisher, tap once per link, use system and visible Back, and compare exact section-relative Y before/after without rescrolling. On the unchanged production app fail on the absent section action, not a network/compiler error.
- [ ] In PublicLearning.kt parse one direct active anchor at the section's known location, constrain the resolved destination to the exact official catalog, reject duplicated, hidden, scripted, conflicting-label or unrelated controls, and keep method/vision/hero independent. Use synthetic cases for revised, withdrawn, hidden, duplicate, external or malformed links.
- [ ] In PublicLearningScreen.kt display each eligible button within its own card. Use Shell's native catalog route; preserve the guide visit's list state across both forms of Back. Explicit Refresh and reopening the guide must respect the new source.
- [ ] Verify the two current live public links through the native entry, all cumulative API 35 checks including the 0.4.0 upgrade, all host tests, release lint and JavaScript. No physical-device, complete homepage-parity or owner-signer claim.
