# Native course-header category navigation (QA)

Source: `1fbedfbe168d11fa832eec28c75b1911190d12bd` on `qa/native-course-category-link`, based on the cumulative free-class shortcut checkpoint `00ca00dcd6bba29b60c803dae6ff97e4dd053539`.

The [Ummul Muminin public course](https://www.seerahpori.com/courses/ummul-muminin-11) publishes **সীরাহ** as a course-header link, not just a badge. Its [official category](https://www.seerahpori.com/courses?category=category-ce7470) currently includes this course. This is a public discovery relationship, not an enrollment or access rule.

- The Android reader recognizes a single visible, enabled, plain-text anchor directly in the ordinary course header. It must point to an exact first-party category URL and match the label of a filter advertised by the catalog. A static badge or nested, duplicated, hidden, foreign, unlisted or mismatched link does not become a button.
- A tap opens a fresh native filtered catalog, not the browser. The app rechecks the original course header, the advertised category and exact course membership before showing any destination results. A stale membership yields a clear return-to-course action instead of displaying an unrelated subset. Normal HTTP errors retain the existing Retry control.
- Android Back restores the originating detail (including its expanded overview) and then the previous catalog search. The linked catalog has its own search, scroll and detail state. No account, entitlement or external action is inferred; this change does not touch classroom playback.

**Red first:** [host](https://github.com/immoazzem/Seerahpori/actions/runs/51785644063/job/160095024412) and [API 35 emulator](https://github.com/immoazzem/Seerahpori/actions/runs/51785644063/job/160095024667) ran on baseline + tests (`69533d09fb2880eeda15118aea67cf1bb341ac54`). The two positive host journeys and the real guest journey failed because the old header exposed no native category action.

**Candidate verification:** [host tests and release lint](https://github.com/immoazzem/Seerahpori/actions/runs/51786295375/job/160097087949) passed, including the fake/stale controls and round trip with source search/expanded overview restored, plus all 27 JavaScript player and lesson-tool regressions.

**Device:** [API 35 x86_64 emulator](https://github.com/immoazzem/Seerahpori/actions/runs/51786295375/job/160097087673) passed **28/28 instrumentation invocations**, including the existing upgrade checks. The independent live scan found verified header categories on **2 of 3** ordinary courses. The real guest journey searched for উম্মুল, opened the course, tapped the সীরাহ category, checked the selected chip and the matching result, and used Android Back twice to recover the course and original search. The third course was not assigned a category by inference.

**Bounds:** Public anonymous HTML and standard public CI only. No purchase, authentication, private data, signed update, main merge or release. PUB-03/PUB-04 remain Partial; the 83-task register stays 20 Native / 34 Partial / 18 Planned / 10 Trial / 1 Web. Emulator navigation is not physical S24 acceptance or proof of complete website parity.

**Next verified gap:** The same public course separately offers a course-introduction player near its header. The native details show the primary free classroom action, not that distinct introduction. Verify an explicitly invoked, provider-supported playback or official-course-introduction handoff without extracting media or changing working classroom playback.
