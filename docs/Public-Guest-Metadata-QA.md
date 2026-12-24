# Consolidated Android public guest metadata QA

This isolated QA check supplements host parser evidence; it changes no production reader or account behavior.

One API 35 instrumentation run calls the existing anonymous bounded HTTPS readers for the public catalog, one currently advertised paid book detail and one currently advertised free book detail (published titles, formats, prices, no content download), all three public policies, the workshop catalog, gift offers and both scholarship previews. It reports only named route families. No form is started or submitted; no credentials, account/session fields, checkout, private library, paid lesson or ebook files are accessed. No static prices or inventory counts are expected.

The same standard public runner retains the previous category, learning-guide and campaign smoke, 0.4.0 debug install-over/data-preservation checks, classroom fixture and reader fixture, existing supported public-preview regression, full host suite, release lint and JavaScript regression step.

A passing guest test does not establish access for enrolled or unentitled signed-in learners, purchases, real scholarship requests, claims, verified book downloads or attendance. The current public workshop parser recognizes the observed explicit empty layout only; an unfamiliar populated layout fails closed. Real device and owner-signed upgrade remain separate release gates.
