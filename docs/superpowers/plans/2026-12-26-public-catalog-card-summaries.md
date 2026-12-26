# Public catalog card summaries: implementation and verification plan

Scope: native, anonymous course and bundle comparison within the existing catalog. The public HTML publishes a separate card description on each of three ordinary cards and on the bundle card. Details, prices, category membership, search, playback and account state remain separate.

1. Reproduce lost revisions with a JVM test through the real catalog parser. Reproduce the missing UI through Home → All courses on API 35, using a separate anonymous fetch of the publisher’s card DOM for the expected text and prices. No course prose is a checked-in fixture.
2. Parse only a published description in the same, identified card. Strip hidden content/formatting, deduplicate identical copies, reject disagreement and title/price repetitions. Bound oversized copy on whitespace rather than cutting Bengali characters or emoji. Do not guess missing copy from detail pages.
3. Let guests compare compact text, with an accessible native button only when there is more to read. Remember which cards were opened for the current catalog, never the publisher’s prose. Preserve the originating search on detail Back. Check revisions and withdrawals on refresh.
4. Run the unchanged full-outline cumulative lane, with its cross-process bookmark checks and settled physical PiP tap, plus the new live guest journey. Record exact commits, jobs and limits. No signed APK, account action, physical-handset claim or release.
