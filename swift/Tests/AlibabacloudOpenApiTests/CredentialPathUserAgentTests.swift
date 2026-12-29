import Foundation
import XCTest
import Tea
import TeaUtils
@testable import AlibabaCloudCredentials
@testable import AlibabacloudOpenApi

/// Verifies that the final outgoing User-Agent reports the credential
/// acquisition path (`cp`) of the same snapshot that signed the request,
/// degrading to the actual credential type only when that snapshot has no path.
final class CredentialPathUserAgentTests: XCTestCase {
    private let defaultPrefix: String = {
        var ua = TeaUtils.Client.getUserAgent(nil) as! String
        while ua.hasSuffix(" ") { ua.removeLast() }
        return ua
    }()

    private func expectedUserAgent(cp: String, endpointSource: String = "p") -> String {
        defaultPrefix + " acua/1.0.0 (" + Utils.formatUserAgentFields([
            "l": "Swift/" + Utils.swiftToolchainVersion,
            "d": "openapi-core@\(Utils.openApiCoreVersion)",
            "sg": "2",
            "a": Utils.detectedAgents(),
            "ac": "y",
            "cp": cp,
            "ep": endpointSource,
            "pv": "n",
        ]) + ")"
    }

    // MARK: Snapshot preference in the official block

    func testSnapshotPathWinsOverProviderInference() {
        XCTAssertEqual(Utils.officialUserAgentFields("y", "ram_role_arn", nil, "e,a,r,t")["cp"], "e,a,r,t")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "oidc_role_arn", nil, "e,w,t")["cp"], "e,w,t")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "sts", "static_sts", "e,t,r,t")["cp"], "e,t,r,t")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "access_key", "static_ak", "c,a,r,t,r,t")["cp"],
                       "c,a,r,t,r,t")
    }

    func testEmptySnapshotDegradesToActualType() {
        // ram_role_arn degrades to u,r,t in every language (Go/Python/PHP/TS/Java/C#/C++/Swift).
        XCTAssertEqual(Utils.credentialPath("ram_role_arn", "env/ram_role_arn"), "u,r,t")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "ram_role_arn", "env/ram_role_arn", "")["cp"], "u,r,t")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "ram_role_arn", "env/ram_role_arn", "   ")["cp"], "u,r,t")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "access_key", "static_ak", nil)["cp"], "u,a")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "sts", "static_sts", nil)["cp"], "u,t")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "anonymous", nil, nil)["cp"], "n")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "anonymous", nil, "e,a,r,t")["cp"], "n")
    }

    func testSnapshotPathRejectsWhitespaceAndPreservesOrder() {
        XCTAssertEqual(Utils.credentialPath("ram_role_arn", nil, "  e,a,r,t  "), "u,r,t")
        XCTAssertEqual(Utils.credentialPath("ram_role_arn", nil, "c,a,r,t,r,t"), "c,a,r,t,r,t")
    }

    // MARK: Final outgoing User-Agent over the wire

    func testOutgoingUserAgentCarriesSnapshotVectors() async throws {
        for cp in ["e,a,r,t", "e,t,r,t", "e,w,t", "c,a", "c,a,r,t,r,t"] {
            let seen = try await recordedUserAgent(snapshot: cp)
            XCTAssertEqual(seen, expectedUserAgent(cp: cp), cp)
        }
    }

    func testOutgoingUserAgentKeepsOIDCExchangeAction() async throws {
        let seen = try await recordedUserAgent(snapshot: "e,o,w,t")
        XCTAssertEqual(seen, expectedUserAgent(cp: "e,o,w,t"))
        XCTAssertEqual(seen?.components(separatedBy: "cp=e,o,w,t").count, 2)
    }

    func testOutgoingUserAgentDegradesToModelTypeWithoutSnapshot() async throws {
        let credential = try StsCredential("mock-id", "mock-secret", "mock-token")
        let seen = try await recordedUserAgent(snapshot: nil) {
            $0._credentialSnapshotProvider = { credential }
        }
        XCTAssertEqual(seen, expectedUserAgent(cp: "u,t"))
        XCTAssertFalse(seen?.contains("e,r,t") ?? true)
        XCTAssertEqual(seen?.components(separatedBy: "cp=u,t").count, 2)
    }

    func testSigningCredentialIsFetchedOncePerRequest() async throws {
        let counter = SnapshotCounter()
        let credential = try AccessKeyCredential("mock-id", "mock-secret")
        let seen = try await recordedUserAgent(snapshot: nil) {
            $0._credentialSnapshotProvider = {
                counter.increment()
                return credential
            }
        }
        XCTAssertEqual(seen, expectedUserAgent(cp: "u,a"))
        XCTAssertEqual(counter.count, 1)
    }

    func testConcurrentRequestsFetchAndRefreshTheirOwnSnapshot() async throws {
        let counter = SnapshotCounter()
        let box = CredentialPathHeaderBox()
        let server = try HTTPTestServer(body: "{}", connections: 2) { headers, _ in
            for line in headers.split(separator: "\r\n") {
                if line.lowercased().hasPrefix("user-agent:") {
                    box.append(String(line.dropFirst("user-agent:".count)).trimmingCharacters(in: .whitespaces))
                }
            }
        }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "http"
        config.signatureAlgorithm = "ACS3-HMAC-SHA256"
        let client = try AlibabacloudOpenApi.Client(config)
        client._credentialSnapshotProvider = {
            counter.increment()
            return try StsCredential("mock-id", "mock-secret", "mock-token")
        }
        let params = Params([
            "action": "DescribeRegions", "version": "2014-05-26", "protocol": "http",
            "method": "GET", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "formData"
        ])
        let runtime = RuntimeOptions(["autoretry": false, "connectTimeout": 2000, "readTimeout": 2000])
        async let first = client.callApi(params, OpenApiRequest(["query": ["RegionId": "cn-hangzhou"]]), runtime)
        async let second = client.callApi(params, OpenApiRequest(["query": ["RegionId": "cn-hangzhou"]]), runtime)
        _ = try await (first, second)
        XCTAssertEqual(counter.count, 2)
        let seen = box.values
        XCTAssertEqual(seen.count, 2)
        for userAgent in seen {
            XCTAssertEqual(userAgent, expectedUserAgent(cp: "u,t"))
            XCTAssertFalse(userAgent.contains("e,r,t"))
        }
    }

    func testOutgoingUserAgentRejectsWhitespaceInSnapshot() async throws {
        let seen = try await recordedUserAgent(snapshot: "  e,a,r,t \n")
        XCTAssertEqual(seen, expectedUserAgent(cp: "u,a"))
    }

    func testAnonymousRequestKeepsNoCredentialPath() async throws {
        let seen = try await recordedUserAgent(snapshot: "e,a,r,t", authType: "Anonymous")
        XCTAssertEqual(seen, expectedUserAgent(cp: "n"))
        XCTAssertFalse(seen?.contains("e,a,r,t") ?? true)
    }

    func testCallerSuppliedUserAgentCannotReplaceOfficialFields() async throws {
        let custom = "caller/1.0 acua/0.5.0 (cp=n;sg=1)"
        let seen = try await recordedUserAgent(snapshot: "e,a,r,t",
                                               headers: ["User-Agent": custom])
        XCTAssertEqual(seen, expectedUserAgent(cp: "e,a,r,t") +
                       " acuc/0.1 (caller/1.0 acua/0.5.0 %28cp=n;sg=1%29)")
        let disabled = try await recordedUserAgent(snapshot: "e,a,r,t",
                                                   headers: ["User-Agent": custom], disableInsights: true)
        let disabledPrefix = TeaUtils.Client.getUserAgent(nil) as! String
        XCTAssertEqual(disabled, disabledPrefix + custom)
    }

    func testSnapshotIsAcquiredOncePerRequest() async throws {
        let counter = SnapshotCounter()
        let seen = try await recordedUserAgent(snapshot: "e,a,r,t") {
            $0._credentialSnapshotProvider = {
                counter.increment()
                return PathSnapshotCredential(type: "access_key", accessKeyId: "mock-id",
                                              accessKeySecret: "mock-secret",
                                              securityToken: "", credentialPath: "e,a,r,t")
            }
        }
        XCTAssertEqual(seen, expectedUserAgent(cp: "e,a,r,t"))
        XCTAssertEqual(counter.count, 1, "signing and User-Agent must share one acquisition")
    }

    // MARK: SPI / doAction path
    /// The SPI branch freezes one acquisition before the gateway signs and
    /// hands that material to the signing point, so the User-Agent path and the
    /// signed access key come from the same snapshot.
    func testSpiSigningContextFreezesMaterialAndPath() async throws {
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "configured-ak"
        config.accessKeySecret = "configured-sk"
        let client = try AlibabacloudOpenApi.Client(config)
        let acquire = SnapshotCounter()
        client._credentialSnapshotProvider = {
            acquire.increment()
            return PathSnapshotCredential(type: "sts", accessKeyId: "snapshot-ak",
                                          accessKeySecret: "snapshot-sk",
                                          securityToken: "snapshot-token",
                                          credentialPath: "e,a,r,t")
        }
        let signing = try await client.spiSigningContext("AK")
        XCTAssertEqual(signing.path, "e,a,r,t")
        XCTAssertEqual(signing.type, "sts")
        let holder = try XCTUnwrap(signing.credential)
        let signedAccessKeyId = try await holder.getAccessKeyId()
        let signedSecurityToken = try await holder.getSecurityToken()
        XCTAssertEqual(signedAccessKeyId, "snapshot-ak")
        XCTAssertEqual(signedSecurityToken, "snapshot-token")
        XCTAssertEqual(acquire.count, 1)
        let userAgent = client._getUserAgentValue("AK", nil,
                                                  credentialPath: signing.path,
                                                  credentialTypeOverride: signing.type)
        XCTAssertEqual(userAgent, expectedUserAgent(cp: "e,a,r,t", endpointSource: "u"))
    }

    /// Without a path on the model the block degrades to the model's actual
    /// type, never to a provider-name guess.
    func testSpiSigningContextFallsBackToKnownType() async throws {
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "configured-ak"
        config.accessKeySecret = "configured-sk"
        let client = try AlibabacloudOpenApi.Client(config)
        client._credentialSnapshotProvider = {
            PathSnapshotCredential(type: "ram_role_arn", accessKeyId: "snapshot-ak",
                                   accessKeySecret: "snapshot-sk", securityToken: "snapshot-token",
                                   credentialPath: nil)
        }
        let signing = try await client.spiSigningContext("AK")
        XCTAssertNil(signing.path)
        let userAgent = client._getUserAgentValue("AK", nil,
                                                  credentialPath: signing.path,
                                                  credentialTypeOverride: signing.type)
        XCTAssertEqual(userAgent, expectedUserAgent(cp: "u,r,t", endpointSource: "u"))
    }

    /// A snapshot without signing fields must fail safely instead of falling
    /// back to the live provider, which would acquire credentials again.
    func testSpiSigningContextRejectsSnapshotWithoutFields() async throws {
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "configured-ak"
        config.accessKeySecret = "configured-sk"
        let client = try AlibabacloudOpenApi.Client(config)
        let acquire = SnapshotCounter()
        client._credentialSnapshotProvider = {
            acquire.increment()
            return PathSnapshotCredential(type: "ram_role_arn", accessKeyId: "", accessKeySecret: "",
                                          securityToken: "", credentialPath: "e,a,r,t")
        }
        do {
            _ = try await client.spiSigningContext("AK")
            XCTFail("missing snapshot signing material must fail safely")
        } catch let error as Tea.ReuqestError {
            XCTAssertEqual(error.code, "InvalidCredentials")
        }
        XCTAssertEqual(acquire.count, 1, "failure handling must not acquire again")
    }

    /// A provider returning no snapshot must fail safely rather than reuse the
    /// live client credential.
    func testSpiSigningContextRejectsMissingSnapshot() async throws {
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "configured-ak"
        config.accessKeySecret = "configured-sk"
        let client = try AlibabacloudOpenApi.Client(config)
        let acquire = SnapshotCounter()
        client._credentialSnapshotProvider = {
            acquire.increment()
            return nil
        }
        do {
            _ = try await client.spiSigningContext("AK")
            XCTFail("a missing snapshot must fail safely")
        } catch let error as Tea.ReuqestError {
            XCTAssertEqual(error.code, "InvalidCredentials")
        }
        XCTAssertEqual(acquire.count, 1, "failure handling must not acquire again")
    }

    /// Two SPI requests must each report the path of the acquisition that
    /// signed them. Each client keeps a private snapshot; a stale shared value
    /// must never reach the wire. Concurrent per-request material is covered by
    /// the mock-SPI test above.
    func testSpiRequestsReportTheirOwnSnapshotOnTheWire() async throws {
        let box = CredentialPathHeaderBox()
        let server = try HTTPTestServer(body: "{}", connections: 2) { headers, _ in
            for line in headers.split(separator: "\r\n") {
                if line.lowercased().hasPrefix("user-agent:") {
                    box.append(String(line.dropFirst("user-agent:".count)).trimmingCharacters(in: .whitespaces))
                }
            }
        }
        defer { server.stop() }

        func makeClient(path: String) throws -> (AlibabacloudOpenApi.Client, SnapshotCounter) {
            var config = AlibabacloudOpenApi.Config()
            config.accessKeyId = "mock-id"
            config.accessKeySecret = "mock-secret"
            config.endpoint = "127.0.0.1:\(server.port)"
            config.protocol_ = "http"
            config.signatureAlgorithm = "ACS3-HMAC-SHA256"
            let client = try AlibabacloudOpenApi.Client(config)
            try client.setGatewayClient(LocalHTTPGateway())
            client._credentialPathSnapshotProvider = { "stale,path" }
            let counter = SnapshotCounter()
            client._credentialSnapshotProvider = {
                counter.increment()
                return PathSnapshotCredential(type: "sts", accessKeyId: "signing-\(path)",
                                              accessKeySecret: "sk", securityToken: "token",
                                              credentialPath: path)
            }
            return (client, counter)
        }

        let (clientA, counterA) = try makeClient(path: "e,a,r,t")
        let (clientB, counterB) = try makeClient(path: "e,o,w,t")
        // The LocalHTTPGateway branch always attaches a body stream, and macOS
        // URLSession rejects a GET upload task with NSURLErrorDataLengthExceedsMaximum.
        let params = Params([
            "action": "DescribeRegions", "version": "2014-05-26", "protocol": "http",
            "method": "POST", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "formData"
        ])
        let runtime = RuntimeOptions(["autoretry": false, "connectTimeout": 2000, "readTimeout": 2000])
        do {
            _ = try await clientA.execute(params, OpenApiRequest(["query": ["RegionId": "cn-hangzhou"]]), runtime)
            _ = try await clientB.execute(params, OpenApiRequest(["query": ["RegionId": "cn-hangzhou"]]), runtime)
        } catch {
            var detail = String(describing: error)
            if let unretryable = error as? Tea.UnretryableError,
               let retryable = unretryable.couse as? Tea.RetryableError {
                detail = String(describing: retryable.couse)
            }
            XCTFail("SPI wire request failed: \(detail); seen=\(box.values)")
            throw error
        }
        XCTAssertEqual(counterA.count, 1)
        XCTAssertEqual(counterB.count, 1)
        // A transport retry may repeat a request on the wire; the set of
        // reported paths must still be exactly the two per-request snapshots.
        let seen = Set(box.values)
        XCTAssertEqual(seen, [expectedUserAgent(cp: "e,a,r,t"), expectedUserAgent(cp: "e,o,w,t")], "\(seen)")
    }

    /// Each concurrent request must freeze and report its own snapshot. The SPI
    /// signing context carries the material, path and type together, and the UA
    /// is assembled from that same context before signing.
    func testConcurrentSpiSigningContextsKeepPerRequestMaterialAndUserAgent() async throws {
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        let client = try AlibabacloudOpenApi.Client(config)
        client._credentialPathSnapshotProvider = { "stale,path" }
        let acquire = SnapshotCounter()
        client._credentialSnapshotProvider = {
            let index = acquire.incrementAndGet()
            if index % 2 == 1 {
                return PathSnapshotCredential(type: "sts", accessKeyId: "ak-a",
                                              accessKeySecret: "sk-a", securityToken: "token-a",
                                              credentialPath: "e,a,r,t")
            }
            return PathSnapshotCredential(type: "sts", accessKeyId: "ak-b",
                                          accessKeySecret: "sk-b", securityToken: "token-b",
                                          credentialPath: "e,o,w,t")
        }
        async let first = client.spiSigningContext("AK")
        async let second = client.spiSigningContext("AK")
        let contexts = try await [first, second]
        XCTAssertEqual(acquire.count, 2)
        var observations: [(String, String)] = []
        for context in contexts {
            let snapshot = try await context.credential!.getCredential()
            let userAgent = client._getUserAgentValue("AK", nil,
                                                      credentialPath: context.path,
                                                      credentialTypeOverride: context.type)
            observations.append((userAgent, snapshot?.getAccessKeyId() ?? ""))
        }
        XCTAssertEqual(observations.count, 2, "\(observations)")
        XCTAssertTrue(observations.contains {
            $0.0 == expectedUserAgent(cp: "e,a,r,t", endpointSource: "u") && $0.1 == "ak-a"
        }, "\(observations)")
        XCTAssertTrue(observations.contains {
            $0.0 == expectedUserAgent(cp: "e,o,w,t", endpointSource: "u") && $0.1 == "ak-b"
        }, "\(observations)")
    }

    /// A signing credential without a snapshot path falls back to the known
    /// type only; the shared client path may belong to another request.
    func testApplyWithoutSigningPathDoesNotReuseSharedSnapshot() throws {
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        let client = try AlibabacloudOpenApi.Client(config)
        client._credentialPathSnapshotProvider = { "stale,path" }
        let signing = PathSnapshotCredential(type: "sts", accessKeyId: "ak", accessKeySecret: "sk",
                                             securityToken: "token", credentialPath: nil)
        var headers: [String: String] = [:]
        client.applyCredentialSnapshotUserAgent(&headers, "AK", signing)
        XCTAssertEqual(headers["user-agent"], expectedUserAgent(cp: "u,t", endpointSource: "u"))
    }

    /// The SPI branch re-resolves the official block from the snapshot the
    /// gateway already signed with. It must only read that snapshot (never
    /// acquire a second one) and write the same cp into the signed User-Agent.
    func testSpiRefreshReadsSigningSnapshotWithoutReacquiring() throws {
        let readCounter = SnapshotCounter()
        let acquireCounter = SnapshotCounter()
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        let client = try AlibabacloudOpenApi.Client(config)
        client._credentialPathSnapshotProvider = {
            readCounter.increment()
            return "e,a,r,t"
        }
        client._credentialSnapshotProvider = {
            acquireCounter.increment()
            return nil
        }
        // Mirror the request the gateway has just signed: its User-Agent is the
        // one _getUserAgentValue(authType) produces before the path is applied.
        var headers = ["user-agent": client._getUserAgentValue("AK")]
        client.refreshCredentialPathUserAgent(&headers, "AK")
        XCTAssertEqual(readCounter.count, 1, "SPI path reads the signing snapshot exactly once")
        XCTAssertEqual(acquireCounter.count, 0, "SPI path must not acquire credentials again")
        XCTAssertEqual(headers["user-agent"], expectedUserAgent(cp: "e,a,r,t", endpointSource: "u"))
    }

    /// The path of the credential that signed this request wins over the shared
    /// client snapshot, so a stale or concurrent value cannot leak into cp.
    func testApplyPrefersSigningCredentialPathOverSharedSnapshot() throws {
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        let client = try AlibabacloudOpenApi.Client(config)
        client._credentialPathSnapshotProvider = { "stale,path" }
        let signing = CredentialPathSnapshot(credentialPath: "e,a,r,t")
        var headers: [String: String] = [:]
        client.applyCredentialSnapshotUserAgent(&headers, "AK", signing)
        XCTAssertEqual(headers["user-agent"], expectedUserAgent(cp: "e,a,r,t", endpointSource: "u"))
    }

    /// The SPI backfill receives the credential object the gateway signed with,
    /// so it reports that snapshot instead of the shared client state.
    func testSpiRefreshPrefersSigningCredentialPath() throws {
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        let client = try AlibabacloudOpenApi.Client(config)
        client._credentialPathSnapshotProvider = { "stale,path" }
        let signing = CredentialPathSnapshot(credentialPath: "e,o,w,t")
        var headers = ["user-agent": client._getUserAgentValue("AK")]
        client.refreshCredentialPathUserAgent(&headers, "AK", signing)
        XCTAssertEqual(headers["user-agent"], expectedUserAgent(cp: "e,o,w,t", endpointSource: "u"))
    }

    /// Two clients with different acquisition paths running together must each
    /// sign with, and report, their own snapshot exactly once.
    func testConcurrentClientsReportTheirOwnSigningSnapshot() async throws {
        let box = CredentialPathHeaderBox()
        let server = try HTTPTestServer(body: "{}", connections: 2) { headers, _ in
            for line in headers.split(separator: "\r\n") {
                if line.lowercased().hasPrefix("user-agent:") {
                    box.append(String(line.dropFirst("user-agent:".count)).trimmingCharacters(in: .whitespaces))
                }
            }
        }
        defer { server.stop() }

        func makeClient(path: String) throws -> (AlibabacloudOpenApi.Client, SnapshotCounter) {
            var config = AlibabacloudOpenApi.Config()
            config.accessKeyId = "mock-id"
            config.accessKeySecret = "mock-secret"
            config.endpoint = "127.0.0.1:\(server.port)"
            config.protocol_ = "http"
            config.signatureAlgorithm = "ACS3-HMAC-SHA256"
            let client = try AlibabacloudOpenApi.Client(config)
            let counter = SnapshotCounter()
            // Each request reports its own acquisition path, never a shared one.
            client._credentialSnapshotProvider = {
                counter.increment()
                return PathSnapshotCredential(type: "sts", accessKeyId: "mock-id",
                                              accessKeySecret: "mock-secret",
                                              securityToken: "mock-token", credentialPath: path)
            }
            return (client, counter)
        }

        let (clientA, counterA) = try makeClient(path: "e,a,r,t")
        let (clientB, counterB) = try makeClient(path: "e,o,w,t")
        let params = Params([
            "action": "DescribeRegions", "version": "2014-05-26", "protocol": "http",
            "method": "GET", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "formData"
        ])
        let runtime = RuntimeOptions(["autoretry": false, "connectTimeout": 2000, "readTimeout": 2000])
        async let first = clientA.callApi(params, OpenApiRequest(["query": ["RegionId": "cn-hangzhou"]]), runtime)
        async let second = clientB.callApi(params, OpenApiRequest(["query": ["RegionId": "cn-hangzhou"]]), runtime)
        _ = try await (first, second)

        XCTAssertEqual(counterA.count, 1)
        XCTAssertEqual(counterB.count, 1)
        let seen = box.values
        XCTAssertEqual(seen.count, 2)
        XCTAssertTrue(seen.contains(expectedUserAgent(cp: "e,a,r,t")), "\(seen)")
        XCTAssertTrue(seen.contains(expectedUserAgent(cp: "e,o,w,t")), "\(seen)")
    }

    /// Nil authType is a normal generated Params state; it must still apply
    /// the SDK/acua block (with the signing snapshot cp) and caller segment
    /// before the request is signed and sent.
    func testNilAuthTypeStillAppliesSDKUserAgent() async throws {
        let box = CredentialPathHeaderBox()
        let headersBox = CredentialPathHeadersBox()
        let server = try HTTPTestServer(body: "{}") { headers, _ in
            headersBox.record(headers)
            for line in headers.split(separator: "\r\n") {
                if line.lowercased().hasPrefix("user-agent:") {
                    box.append(String(line.dropFirst("user-agent:".count)).trimmingCharacters(in: .whitespaces))
                }
            }
        }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "http"
        config.signatureAlgorithm = "ACS3-HMAC-SHA256"
        let client = try AlibabacloudOpenApi.Client(config)
        client._credentialSnapshotProvider = {
            PathSnapshotCredential(type: "sts", accessKeyId: "mock-id",
                                   accessKeySecret: "mock-secret",
                                   securityToken: "mock-token", credentialPath: "e,a,r,t")
        }
        _ = try await client.callApi(NilAuthTypeParams([
            "action": "DescribeRegions", "version": "2014-05-26", "protocol": "http",
            "method": "GET", "pathname": "/", "style": "RPC",
            "bodyType": "string", "reqBodyType": "formData"
        ]), OpenApiRequest(["query": ["RegionId": "cn-hangzhou"],
                            "headers": ["user-agent": "request-caller"]]), RuntimeOptions([
            "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
        ]))
        let seen = box.value ?? ""
        XCTAssertTrue(seen.hasPrefix(defaultPrefix + " acua/1.0.0 ("), seen)
        XCTAssertTrue(seen.contains("ep=p"), seen)
        XCTAssertTrue(seen.contains("pv=n"), seen)
        XCTAssertTrue(seen.contains("cp=e,a,r,t"), seen)
        XCTAssertTrue(seen.hasSuffix(" acuc/0.1 (request-caller)"), seen)
        let wireHeaders = headersBox.value.lowercased()
        XCTAssertTrue(wireHeaders.contains("\r\nauthorization:"), "signature header must still be sent")
    }

    private func recordedUserAgent(snapshot: String?,
                                   authType: String = "AK",
                                   headers: [String: String] = [:],
                                   disableInsights: Bool? = nil,
                                   adjust: ((inout AlibabacloudOpenApi.Client) -> Void)? = nil) async throws -> String? {
        let box = CredentialPathHeaderBox()
        let server = try HTTPTestServer(body: "{}") { headers, _ in
            for line in headers.split(separator: "\r\n") {
                if line.lowercased().hasPrefix("user-agent:") {
                    box.append(String(line.dropFirst("user-agent:".count)).trimmingCharacters(in: .whitespaces))
                }
            }
        }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "http"
        config.signatureAlgorithm = "ACS3-HMAC-SHA256"
        config.disableSdkUserAgentInsights = disableInsights
        var client = try AlibabacloudOpenApi.Client(config)
        if let snapshot = snapshot {
            // The acquisition path is carried by the credential model, the same
            // snapshot that signs the request.
            client._credentialSnapshotProvider = {
                PathSnapshotCredential(type: "access_key", accessKeyId: "mock-id",
                                       accessKeySecret: "mock-secret",
                                       securityToken: "", credentialPath: snapshot)
            }
        }
        adjust?(&client)
        _ = try await client.callApi(Params([
            "action": "DescribeRegions", "version": "2014-05-26", "protocol": "http",
            "method": "GET", "pathname": "/", "style": "RPC", "authType": authType,
            "bodyType": "string", "reqBodyType": "formData"
        ]), OpenApiRequest(["query": ["RegionId": "cn-hangzhou"], "headers": headers]), RuntimeOptions([
            "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
        ]))
        return box.value
    }
}

private final class NilAuthTypeParams: Params {
    override func validate() throws {}
}

private struct CredentialPathSnapshot {
    let credentialPath: String
}

private struct PathSnapshotBox {
    let credentialPath: String?
}

// `Credential`'s default initializer is internal, so the test target imports
// the dependency with @testable to subclass it.
private final class PathSnapshotCredential: Credential {
    private let type: String
    private let accessKeyId: String
    private let accessKeySecret: String
    private let securityToken: String
    let credential: PathSnapshotBox

    init(type: String, accessKeyId: String, accessKeySecret: String,
         securityToken: String, credentialPath: String?) {
        self.type = type
        self.accessKeyId = accessKeyId
        self.accessKeySecret = accessKeySecret
        self.securityToken = securityToken
        self.credential = PathSnapshotBox(credentialPath: credentialPath)
        super.init()
    }

    override func getType() -> String { type }
    override func getAccessKeyId() -> String { accessKeyId }
    override func getAccessKeySecret() -> String { accessKeySecret }
    override func getSecurityToken() -> String { securityToken }
}

private final class SnapshotCounter {
    private let lock = NSLock()
    private var value = 0

    var count: Int {
        lock.lock()
        defer { lock.unlock() }
        return value
    }

    func increment() {
        lock.lock()
        defer { lock.unlock() }
        value += 1
    }

    func incrementAndGet() -> Int {
        lock.lock()
        defer { lock.unlock() }
        value += 1
        return value
    }
}

private final class CredentialPathHeadersBox {
    private let lock = NSLock()
    private var recorded: [String] = []

    var value: String {
        lock.lock()
        defer { lock.unlock() }
        return recorded.last ?? ""
    }

    func record(_ headers: String) {
        lock.lock()
        defer { lock.unlock() }
        recorded.append(headers)
    }
}

private final class CredentialPathHeaderBox {
    private let lock = NSLock()
    private var recorded: [String] = []

    var value: String? {
        lock.lock()
        defer { lock.unlock() }
        return recorded.last
    }

    var values: [String] {
        lock.lock()
        defer { lock.unlock() }
        return recorded
    }

    func append(_ userAgent: String) {
        lock.lock()
        defer { lock.unlock() }
        recorded.append(userAgent)
    }
}
