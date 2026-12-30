# Scholarship shelves: reproduce the host timeout and verify the synchronized witness

**Qualified 30 December 2026.** The unchanged native scholarship shelf passed the corrected fixture on both the host and Android. The earlier host timeout was reproduced at the original first Give gate. The correction is test synchronization, not a change to how the app loads network data.

## Matched host comparison

Two fresh Robolectric activities used the identical synthetic shelf responses, Home → Scholarships click, and subsequent tab/Refresh/Back sequence. Both first catalog predicates require exactly one native discovery list and exactly one completed read. The original predicate checks the callback count first, which short-circuits the semantics-tree query. The corrected predicate checks the tree first, then the same exact count. Both have the original **20-second** deadline; no extra click, direct callback, artificial wait or extended acceptance deadline.

| Probe | Observed |
| --- | --- |
| Historical first gate, before any diagnostic tree access | **20,004 ms**, timeout. Zero callback starts, zero completions, zero tree queries, last loader = none, no external handoff. The tree count was not observed; it was not asserted to be zero. |
| Same historical activity, after the recorded failure | Without another tap, a tree-first diagnostic reached exactly one Give callback entry and return, and one native list, in **20 ms**, after two queries. This is a post-failure observation, **not** a successful original gate. |
| Independent tree-first acceptance | Fresh Activity; no recovery or retry. First catalog: **17 ms**, two tree queries, one start, one completion, one native list. Remaining seven exact read gates: **14–15 ms** each. Final Home: **11 ms**, within the unchanged **8-second** deadline. |

The historical control subsequently finished the original journey using the diagnostic continuation: all eight ordered callbacks exactly once, final Home in 8 ms, no external handoff. Independently, the fresh acceptance matched the same eight callback entries and completions (Give listed → Receive listed → withdrawn → conflicting heading → duplicate guide → wrong document location → revised guide → Give listed). It retained the original UI checks: the current tab's steps, removal of stale or conflicting guidance, preserved selection notice and course card, no editable controls, and Home via Back. No production code, source parser, fixture markup, route or timeout was changed.

The timing contrast and diagnostic without a second tap demonstrate that the count-first wait can prevent the necessary host UI synchronization in this reproduced test. They do not establish the exact internal Robolectric frame/coroutine scheduling event, prove a network performance improvement, or retrospectively identify every earlier host timeout.

## Real guest and build proof

- Branch `qa/scholarship-host-sync-witness`, from [prior partial proof `218b811356449495a3d2a45ea5e8c4007c3f3570`](https://github.com/immoazzem/Seerahpori/commit/218b811356449495a3d2a45ea5e8c4007c3f3570). [Tested `b216e60e07e53537d373d72f4af99587008d91fe`](https://github.com/immoazzem/Seerahpori/commit/b216e60e07e53537d373d72f4af99587008d91fe); [unchanged product `463b2b03a3df008ec5c8a54ef43223976510dae2`](https://github.com/immoazzem/Seerahpori/commit/463b2b03a3df008ec5c8a54ef43223976510dae2), the same **88-file** `app/src/main` tree `18e3c7a77ed908697c07e5d7456ae7bc13181266`. Only the shared test, host test and branch-specific CI workflow changed.
- [Single standard public CI run 52781579746](https://github.com/immoazzem/Seerahpori/actions/runs/52781579746), [job 163371563724](https://github.com/immoazzem/Seerahpori/actions/runs/52781579746/job/163371563724): **green**. **442/442 host tests**, zero failures/errors/skips (including the historical *diagnostic* test, which deliberately preserves and records the old deadline failure); **27/27 JavaScript**, zero failures/skips; release lint passed.
- **API 35 x86_64: 5/5 instrumentation invocations.** Both disposable 0.4.0 → 0.5.0 debug upgrade phases retained study data. The shared, eight-read controlled fixture passed. Independent live guest Home → Scholarships → Receive read three ordered steps and verified both preparation actions, then returned Home through Back. The separate live Give → Receive → Give → Home round trip checked both current campaign cards, withheld both incompatible historical estimate actions, and verified the two Receive preparation actions. No detail or application action was opened. These retained the original live tests without alteration.
- Zero uploaded artifacts. No runtime rerun, merge, release, deployment or published APK.

SVC-01, SVC-02 and SVC-03 remain **Partial**. The [current campaign route evidence](Native-Scholarship-Current-Campaigns-QA.md) is unchanged; no new sponsor calculator was created and the old budget estimator is still held. Eligibility, identity entry, application, checkout, payment, award, owner-signed upgrade and physical S24 behavior remain unverified.
