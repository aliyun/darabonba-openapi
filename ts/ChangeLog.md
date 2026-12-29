### 2026-12-28 Version 1.0.12

* Resolve the Core package version from release metadata for User-Agent reporting. Generated clients that register their release after endpoint resolution also report their product package version and endpoint source; previously generated clients retain their existing User-Agent format.
* Exclude readable streams, including nested streams, from `Utils.convert` while preserving model conversion and accessor semantics.
* Pin the `sax` dependency to 1.4.3 for compatibility with supported Node.js versions.

### 2026-12-15 Version 1.0.11

* Normalize outbound `User-Agent` fields across synchronous and asynchronous request entry points, reuse a single credential snapshot per request, and preserve caller-provided `User-Agent` content when SDK user-agent enrichment is disabled.

### 2026-11-24 Version 1.0.10

* Allow any domain as `endpointSuffix`. Do not reject values other than `aliyuncs.com` or `aliyuncs.alibaba`.
* Support OSS PrivateLink file upload.

### 2026-11-05 Version 1.0.9

* Pass `endpointSuffix` from client config, then `ALIBABA_CLOUD_ENDPOINT_SUFFIX`, onto the request attribute map.
* Leave that map unchanged when the caller already set a non-empty `endpointSuffix`.
