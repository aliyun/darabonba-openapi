### 2026-12-28 Version 0.4.10
* Resolve the Core package version from release metadata for User-Agent reporting. Generated clients that register their release after endpoint resolution also report their product package version and endpoint source; previously generated clients retain their existing User-Agent format.
* Await asynchronous retry backoff so throttling retries do not block the event loop and respond promptly to cancellation.

### 2026-12-15 Version 0.4.9
* Normalize outbound `User-Agent` fields across synchronous and asynchronous request entry points, reuse a single credential snapshot per request, and preserve caller-provided `User-Agent` content when SDK user-agent enrichment is disabled.

### 2026-11-24 Version 0.4.8
* Allow any domain as `endpointSuffix`. Do not reject values other than `aliyuncs.com` or `aliyuncs.alibaba`.
* Support OSS PrivateLink file upload.

### 2026-11-05 Version 0.4.7
* Pass `endpointSuffix` from client config, then `ALIBABA_CLOUD_ENDPOINT_SUFFIX`, onto the request attribute map.
* Leave that map unchanged when the caller already set a non-empty `endpointSuffix`.

### 2026-08-12 Version 0.4.6
* Raise cryptography upper bound to `<51.0.0` on Python >=3.9 so `cryptography` 50.0.0 (CVE-2026-69247) can be installed.

### 2024-09-23 Version 0.3.12
* Solve the inconsistency of credentials refresh in all methods.

### 2022-11-14 Version 0.3.6
* Add gateway client setter.

### 2022-10-14 Version 0.3.5
* Return description and accessDeniedDetail in error info.

### 2022-04-11 Version 0.3.2
* Support bearer token.
* Support endpointOverride for OpenApiRequest.
* Support xml response for pop.
* Add statusCode for error.

### 2021-02-19 Version 0.2.2
* Recodegen.

### 2020-01-07 Version 0.2.0
* Support pop s3.

### 2020-12-11 Version 0.1.0
* Support async io.
* Drop support for python3.4.
* Drop support for python3.5.
* Added support for python3.9.
* fix access key unset. 

### 2020-09-25 Version 0.0.5
* Support Array.

### 2020-09-08 Version 0.0.4
* Improve throw exception.

### 2020-09-01 Version 0.0.3
* Improve dependency.

### 2020-08-24 Version 0.0.2
* Improve validate type.

### 2020-08-10 Version 0.0.1
* First release