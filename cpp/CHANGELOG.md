### 2026-12-28 Version 1.0.2

* Resolve the Core package version from release metadata for User-Agent reporting. Generated clients that register their release after endpoint resolution also report their product package version and endpoint source; previously generated clients retain their existing User-Agent format.

### 2026-12-15 Version 1.0.1

* Normalize outbound `User-Agent` fields across synchronous and asynchronous request entry points, reuse a single credential snapshot per request, and preserve caller-provided `User-Agent` content when SDK user-agent enrichment is disabled.
