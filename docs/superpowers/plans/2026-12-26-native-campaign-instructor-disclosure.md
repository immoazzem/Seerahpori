# Native campaign instructor disclosure implementation plan

**Goal:** Match the public instructor card's inline disclosure in the native guest guide without ever turning unrelated hidden content into a biography.

1. Observe the anonymous campaign button in a browser. Check both labels, the actual expanded text boundaries, the matched target, and restoration when closed.
2. Exercise All courses → bundle → campaign → guide on API 35 against the unmodified reader; demonstrate the missing control. Preserve and extend every existing free public CI lane.
3. Carry only the identity of a verified teacher card and control in the guide. Resolve its plain-text body on a fresh same-page anonymous read after an explicit tap, bound to that teacher's visible name, role and teaser. Reject missing, cross-card, duplicate, interactive or concealed substitute content.
4. Render as an inline native disclosure with the publisher's labels, paragraph breaks and accessible states. Cancel or discard superseded loads, including when the guide is refreshed. Keep FAQ state and normal system/visible Back behavior.
5. Verify current publication, revised/withdrawn and stale responses under deterministic tests; run the complete hosted Android, unit, release-lint and JS suites. Report scope and SHA separately from proof. No release or account mutation.
