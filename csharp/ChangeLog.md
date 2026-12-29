### 2026-12-29 Version 0.2.6

- Restore `Client.DefaultAny(object, object)` so generated SDKs that use it for file uploads can build with this release. The method returns the default value only when the input is null.
- The assembly version stays `0.2.0.0`. The file version matches this package version.

### 2026-12-28 Version 0.2.5

- Resolve the Core package version from release metadata for User-Agent reporting. Generated clients that register their release after endpoint resolution also report their product package version and endpoint source; previously generated clients retain their existing User-Agent format.
- Fix `ArgumentException` when building the `User-Agent` in .NET single-file applications. Read the `Core/` version from assembly metadata when the DLL has no file path.
- The assembly version stays `0.2.0.0`. The file version matches this package version.

### 2026-12-15 Version 0.2.4

- Normalize outbound `User-Agent` fields across synchronous and asynchronous request entry points, reuse a single credential snapshot per request, and preserve caller-provided `User-Agent` content when SDK user-agent enrichment is disabled.
- The assembly version stays `0.2.0.0`. The file version matches this package version.

### 2026-11-05 Version 0.2.3

- Pass `endpointSuffix` from client config, then `ALIBABA_CLOUD_ENDPOINT_SUFFIX`, onto the request attribute map.
- Leave that map unchanged when the caller already set a non-empty `endpointSuffix`.
- The assembly version stays `0.2.0.0`. The file version matches this package version.

### 2026-09-09 Version 0.2.2

- Add StringifyMapValue and MapToFlatStyle utilities.
- Support error details and improve throttling retries and detection.
- Update the user agent and core version.

### 2025-12-30 Version 0.2.1

- Support call sse api.

### 2025-08-11 Version 0.2.0

- Upgrade by darabonba v2.
  
### 2024-09-23 Version 0.1.12

- Solve the inconsistency of credentials refresh in all methods.

### 2024-08-06 Version 0.1.11

- Support extends query parameters.

### 2024-06-24 Version 0.1.10

- Support bearer token credentials request.

### 2023-02-07 Version 0.1.7

- Add ca configs.
- Get accessDeniedDetail from error map.

### 2022-11-14 Version 0.1.6

- Add gateway client setter.

### 2022-10-14 Version 0.1.5

- Return description and accessDeniedDetail in error info.

### 2022-04-11 Version 0.1.2

- Support bearer token.
- Support endpointOverride for OpenApiRequest.
- Support xml response for pop.
- Add statusCode for error.

### 2021-12-09 Version 0.1.0

- Support SPI && execute function.

### 2021-09-17 Version 0.0.15

- Add contentType in DoRequest.

### 2021-06-11 Version 0.0.13

- Recodegen.

### 2021-04-25 Version 0.0.12

- update Authors.

### 2021-02-22 Version 0.0.10

- add requestid in error message

### 2021-02-20 Version 0.0.9

- add rpc header for debug

### 2021-02-19 Version 0.0.8

- Recodegen

### 2021-01-20 Version 0.0.7

- Recodegen

### 2020-09-25 Version 0.0.5

- Supported return Array result

### 2020-09-08 Version 0.0.4

- Get Err by `DefaultAny()`

### 2020-08-24 Version 0.0.3

- Recodegen

### 2020-08-14 Version 0.0.2

- fixed openApiRequest Body type

### 2020-08-13 Version 0.0.1

- First release
