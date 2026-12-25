# Public bookstore: editorial details (LIB-05, QA only)

The earlier shelf already offered current free/paid formats, prices and contents headings.
The next missing task was finding a book by its advertised subtitle and deciding whether it fits before leaving the native app.
The public catalog and one official book-detail page were inspected on 25 December 2026. The native catalog now shows and searches the advertised subtitle. Details render only the provider's present, labelled editorial sections: synopsis, highlights, author information and paired specification labels and values. Missing sections stay absent; long public descriptions are not truncated at the card-label cutoff.

The public GET transport, existing explicit official-page handoff, navigation, account shelf and player are unchanged. No reader contents, checkout, enrollment, claim or entitlement inference. No real book text or user information is bundled. The UI journey uses synthetic text; the separate Android transport check compares current first-party public card subtitles and paid/free details against live markup, without writing to the website. Commercial terms, fulfilment, related-book navigation and the physical-device/signed update remain out of scope. LIB-04 and LIB-05 remain Partial.

Local regression: on the prior source, subtitle search alone failed (6 existing checks passed). After implementation, ten parser/route checks passed; the 27 existing JS player/lesson checks passed. Full host/lint and API 35 verification are separate GitHub Actions gates.
