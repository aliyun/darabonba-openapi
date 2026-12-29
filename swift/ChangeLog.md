### 2026-12-27 Version 1.2.0

* Report the product package version and endpoint source for generated clients that register their release after endpoint resolution. Previously generated clients retain their existing User-Agent format.

### 2026-12-15 Version 1.1.3

* Normalize outbound `User-Agent` fields across synchronous and asynchronous request entry points, reuse a single credential snapshot per request, and preserve caller-provided `User-Agent` content when SDK user-agent enrichment is disabled.

### 2026-11-24 Version 1.1.2

* Allow any domain as `endpointSuffix`. Do not reject values other than `aliyuncs.com` or `aliyuncs.alibaba`.
* Support OSS PrivateLink file upload.

### 2026-11-05 Version 1.1.1

* Pass `endpointSuffix` from client config, then `ALIBABA_CLOUD_ENDPOINT_SUFFIX`, onto the request attribute map.
* Leave that map unchanged when the caller already set a non-empty `endpointSuffix`.
