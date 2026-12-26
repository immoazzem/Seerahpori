# Native scholarship estimate implementation plan

Goal: give a guest a usable preview of the public contribution calculator from Home → Scholarships → Give without requesting identity, initiating a payment or representing an estimate as a confirmed fee or award.

Use the existing Kotlin, Jsoup anonymous reader and Compose UI, not a WebView. Read only an advertised, strict first-party Give-course link; recheck it against a fresh catalog and the selected row's title and unit. Read the publisher's current controls and initial summary. Calculate whole people, rounded-down budget totals and unused taka locally; keep source and estimate distinct. Unknown variants, withdrawal, disagreement and unsafe numbers fail closed.

1. Add baseline host and real-Android tests for a card with vs. without a valid planner, and guest Give → two distinct courses → counts/amount/remainder → Back.
2. Verify the baseline fails for the missing reachable action. Add synthetic tests for mismatched/changed sources, malformed controls, privacy and integer boundaries.
3. Add the offer-bound public loader and estimator; integrate native controls into the existing Give screen. Leave Receive, general fallback, account, payment, media, signing and releases untouched.
4. Run the complete inherited standard Ubuntu host + API 35 instrumentation suites, JavaScript and release lint. Publish only a QA proof with scope and evidence. No PII, checkout fields or form tokens in tests, logs or checked-in source fixtures.
