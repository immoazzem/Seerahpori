# Native policy-to-policy reading, bounded QA plan

The publisher places three public document links in its policy header. Settings already opens the documents individually; guests currently have to exit the reader to switch. Keep official redirection explicit, do not infer links from navigation elsewhere on the site, and do not touch accounts, forms, transactions, or policy text.

1. Reproduce the missing links using Settings on an API 35 guest installation; use controlled HTML to test changes which cannot be made on the publisher's site.
2. Parse only the legal document's own visible header. Check its current tab, canonical identity and destination document, not a footer or a guessed URL.
3. Keep both Android Back and the reader's Back button in document history, retaining each reading position. Refetch the path on selection, refresh and restoration, and never issue a child GET through a withdrawn link.
4. Run the targeted guest reader, controlled withdrawal/restoration, adjacent regressions, all host tests, release lint and JavaScript. Leave cumulative classroom qualification and parity counts alone.
