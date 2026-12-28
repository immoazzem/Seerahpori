# Quran Shikhi: actual publisher withdrawal after the dated offer

**28 December 2026 · Anonymous guest flow · QA branch only.** The ordinary [Quran Shikhi course](https://www.seerahpori.com/courses/quran-shikhi) stopped listing the timed ৳500 ordinary fee and published an untimed ৳870 instead. The native reader showed the new ordinary fee. This is a dated observation of a course listing, not a payable quote.

## Independent first-party observations

* In the [27 December device log](https://github.com/immoazzem/Seerahpori/actions/runs/52090155852/job/161066801604), the ordinary Quran Shikhi fee was **৳500** and the fee-card deadline was **28 December 14:04 UTC (20:04 Bangladesh time)**.
* On 28 December, a new anonymous GET of the same canonical course returned **HTTP 200, Date 14:30:00 GMT** (20:30:00 Bangladesh), **Age absent**, Cloudflare **DYNAMIC**, cache-control **private, no-cache, no-store, max-age=0, must-revalidate**. Both the ordinary fee card and sticky price strip showed **৳870**, previous **৳1,500**, without timing controls. The card listed a **৳630 (42%)** saving. A separate bundle teaser still mentioned ৳500; it was not the ordinary course price. Rendered relative countdown digits from a crawler were not used.
* The positive control, [Seerah Shikkha](https://www.seerahpori.com/courses/seerah-shikkha), returned **HTTP 200, Date 14:31:29 GMT**, **Age absent**, the same cache-control and DYNAMIC status. Its fee-card and sticky timers both still supplied **2027-01-05T23:00:00.000Z** (6 January 05:00 Bangladesh). Its current ordinary fee was **৳500**, previous **৳2,500**, saving **৳2,000 (80%)**. This distinguishes withdrawal for one course from all timers breaking.

## Android qualification

The [test and CI head caef2582](https://github.com/immoazzem/Seerahpori/commit/caef258236fbb65b27a45bfc74fb98f7658614f0) is two QA-only commits beyond [unchanged product 6b60e4f0](https://github.com/immoazzem/Seerahpori/commit/6b60e4f00558df9e4297360a780c941e75930f5c); the [diff](https://github.com/immoazzem/Seerahpori/compare/6b60e4f00558df9e4297360a780c941e75930f5c...caef258236fbb65b27a45bfc74fb98f7658614f0) adds only the dated instrumentation and its workflow. It does not import the separate player-quality diagnostic.

[Public standard CI run 52316283828](https://github.com/immoazzem/Seerahpori/actions/runs/52316283828), [API 35 x86_64 job 161799267914](https://github.com/immoazzem/Seerahpori/actions/runs/52316283828/job/161799267914), passed **1/1 instrumentation test** covering **two actual live guest journeys** in the same process. No test fixture or synthetic clock replaced the course responses. The test independently read the same live canonical public pages as a witness and then exercised the installed app’s normal Home → All courses → search → View details → Published price → Back flow.

1. **Seerah Shikkha**, witness HTTP Date **14:38:20 GMT**, Age absent: the two published controls agreed. The native screen had the ৳500 current fee, previous ৳2,500, saving ৳2,000 (80%), the 6 January 05:00 Bangladesh deadline and a time-left label.
2. **Quran Shikhi**, witness HTTP Date **14:38:25 GMT** (20:38:25 Bangladesh), Age absent: neither source price control advertised timing. The native screen had ৳870, previous ৳1,500 and saving ৳630 (42%). No old ৳500 fee, deadline, countdown, expired banner or unverified banner appeared on the displayed ordinary fee card. Back restored the original course search for each journey.

Every job step passed. There were **zero uploaded artifacts**. This is an observation on fresh detail entry, not a continuous recording at 20:04, an assertion that a previously open screen automatically refetched, or a fresh cumulative suite. No account sign-in, enrollment, checkout, coupon, gift, media playback, physical S24, release, deployment or production signer was tested. It does not change any parity counts or clear the separate player speed/quality holds.
