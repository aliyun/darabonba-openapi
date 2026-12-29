import Foundation
import XCTest
import Tea
import TeaUtils
@testable import AlibabaCloudCredentials
import AlibabacloudGatewaySPI
@testable import AlibabacloudOpenApi

/// Exercises the ordinary GatewaySPI path (a gateway client that is not the
/// test-only LocalHTTPGateway). The SDK must hand the installed SPI a populated
/// InterceptorContext, and the response it returns must carry the status, body
/// and headers the published SPI models declare.
final class GatewaySPIContextTests: XCTestCase {
    private final class GeneratedCompatibilityClient: AlibabacloudOpenApi.Client {}

    private final class RecordingSPI: AlibabacloudGatewaySPI.Client {
        var signingAccessKeyId: String?
        var signingSecurityToken: String?
        var userAgent: String?
        var sawRequest = false
        var sawResponse = false
        var responseStatusCode: Int?
        var responseBodyPresent = false
        var changedEndpoint: String?
        var endpointSource: String?
        var configurationHostOverride: String?
        var requestHostOverride: String?
        var configurationUserAgent: String?
        var mixedCaseUserAgent: String?
        var responseGatewayUserAgent: String?
        var headerOnlyUserAgent: String?
        var propertyOnlyUserAgent: String?
        var clearUserAgent = false
        var mutateAttributes = false
        var replacementClosure: () -> Void = {}
        var failConfiguration = false
        var seenState: [String?] = []

        override func modifyConfiguration(_ context: InterceptorContext,
                                          _ attributeMap: AttributeMap) async throws {
            if let endpoint = changedEndpoint {
                context.configuration?.endpoint = endpoint
            }
            if let source = endpointSource {
                var keys = attributeMap.key ?? [:]
                keys["endpointSource"] = source
                attributeMap.key = keys
            }
            if let host = configurationHostOverride {
                context.request?.headers?["host"] = host
            }
            if let userAgent = configurationUserAgent {
                context.request?.headers = ["user-agent": userAgent]
                context.request?.userAgent = userAgent
            }
            if let userAgent = headerOnlyUserAgent {
                context.request?.headers = ["user-agent": userAgent]
            }
            if let userAgent = propertyOnlyUserAgent {
                context.request?.headers = [:]
                context.request?.userAgent = userAgent
            }
            if clearUserAgent {
                context.request?.headers = [:]
                context.request?.userAgent = nil
            }
            if mutateAttributes {
                var attributes = attributeMap.attributes ?? [:]
                attributes.removeValue(forKey: "remove")
                attributes["equal"] = 1
                attributes["changed"] = 2
                attributes["added"] = "new"
                attributes["closure"] = replacementClosure
                attributeMap.attributes = attributes
            }
            var keys = attributeMap.key ?? [:]
            if keys["endpointSuffix"] != nil {
                seenState.append(keys["x-state"])
                keys["x-state"] = "persisted"
                attributeMap.key = keys
            }
            if failConfiguration {
                failConfiguration = false
                throw Tea.TeaError("expected configuration failure")
            }
        }

        override func modifyRequest(_ context: InterceptorContext,
                                    _ attributeMap: AttributeMap) async throws {
            guard let request = context.request else {
                throw Tea.TeaError("installed SPI received no Request")
            }
            guard let configuration = context.configuration else {
                throw Tea.TeaError("installed SPI received no Configuration")
            }
            let endpoint = configuration.endpoint ?? ""
            guard let credential = request.credential else {
                throw Tea.TeaError("installed SPI received no credential")
            }
            sawRequest = true
            signingAccessKeyId = try await credential.getAccessKeyId()
            signingSecurityToken = try await credential.getSecurityToken()
            userAgent = request.userAgent
            if let gatewayUserAgent = mixedCaseUserAgent {
                request.headers = [
                    "User-Agent": request.userAgent ?? "",
                    "user-agent": gatewayUserAgent,
                    "host": requestHostOverride ?? endpoint,
                    "x-fixture-auth-identity": signingAccessKeyId ?? "",
                ]
            } else {
                request.headers = [
                    "host": requestHostOverride ?? endpoint,
                    "user-agent": headerOnlyUserAgent ?? configurationUserAgent ?? request.userAgent ?? "",
                    "x-fixture-auth-identity": signingAccessKeyId ?? "",
                ]
            }
        }

        override func modifyResponse(_ context: InterceptorContext,
                                     _ attributeMap: AttributeMap) async throws {
            guard let response = context.response else {
                throw Tea.TeaError("installed SPI received no Response")
            }
            sawResponse = true
            responseGatewayUserAgent = context.request?.headers?["user-agent"]
            responseStatusCode = response.statusCode
            responseBodyPresent = response.body != nil
            response.deserializedBody = ["ok": true]
        }
    }

    private final class ConcurrentMergeSPI: AlibabacloudGatewaySPI.Client {
        private let condition = NSCondition()
        private var responses = 0

        override func modifyConfiguration(_ context: InterceptorContext,
                                          _ attributeMap: AttributeMap) async throws {
        }

        override func modifyRequest(_ context: InterceptorContext,
                                    _ attributeMap: AttributeMap) async throws {
            let marker = context.request?.headers?["x-merge-case"] ?? ""
            var keys = attributeMap.key ?? [:]
            keys[marker] = marker
            attributeMap.key = keys
            context.request?.headers?["host"] = context.configuration?.endpoint ?? ""
            context.request?.headers?["user-agent"] = context.request?.userAgent ?? ""
        }

        override func modifyResponse(_ context: InterceptorContext,
                                     _ attributeMap: AttributeMap) async throws {
            context.response?.deserializedBody = ["ok": true]
            condition.lock()
            responses += 1
            if responses >= 2 {
                condition.broadcast()
            } else {
                while responses < 2 {
                    condition.wait()
                }
            }
            condition.unlock()
        }
    }

    private final class HeaderRecorder {
        private let lock = NSLock()
        private var recorded: [String] = []

        var value: String? {
            lock.lock()
            defer { lock.unlock() }
            return recorded.last
        }

        func record(_ header: String) {
            lock.lock()
            defer { lock.unlock() }
            recorded.append(header)
        }
    }

    // The released credentials package has no acquisition-path field, so the
    // fixture carries the path in a child named `credential`, which the SDK's
    // snapshot reader walks through Mirror.
    private struct FixturePathBox {
        let credentialPath: String?
    }

    private final class FixtureCredential: Credential {
        private let type: String
        private let accessKeyId: String
        private let accessKeySecret: String
        private let securityToken: String
        let credential: FixturePathBox

        init(type: String, accessKeyId: String, accessKeySecret: String,
             securityToken: String, credentialPath: String?) {
            self.type = type
            self.accessKeyId = accessKeyId
            self.accessKeySecret = accessKeySecret
            self.securityToken = securityToken
            self.credential = FixturePathBox(credentialPath: credentialPath)
            super.init()
        }

        override func getType() -> String { type }
        override func getAccessKeyId() -> String { accessKeyId }
        override func getAccessKeySecret() -> String { accessKeySecret }
        override func getSecurityToken() -> String { securityToken }
    }

    private final class AcquisitionCounter {
        private let lock = NSLock()
        private var value = 0

        var count: Int {
            lock.lock()
            defer { lock.unlock() }
            return value
        }

        func increment() -> Int {
            lock.lock()
            defer { lock.unlock() }
            value += 1
            return value
        }
    }

    func testOrdinarySPIReceivesRequestConfigurationAndTypedResponse() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in
            recorder.record(header)
        }
        defer { server.stop() }

        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "original-fixture"
        config.accessKeySecret = "original-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        try client.setGatewayClient(spi)
        let acquisitions = AcquisitionCounter()
        client._credentialSnapshotProvider = {
            _ = acquisitions.increment()
            return FixtureCredential(type: "sts", accessKeyId: "signing-fixture",
                                     accessKeySecret: "signing-secret",
                                     securityToken: "signing-token",
                                     credentialPath: "e,a,r,t")
        }
        // A stale shared value must not leak into the signed User-Agent.
        client._credentialPathSnapshotProvider = { "e,o,w,t" }

        let params = Params([
            "action": "Fixture", "version": "2014-05-26", "protocol": "HTTP",
            "method": "POST", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "json"
        ])
        let request = OpenApiRequest(["body": ["fixture": "value"]])
        request.stream = Tea.TeaCore.toReadable("{}")
        let result = try await client.execute(params, request, RuntimeOptions([
            "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
        ]))

        XCTAssertTrue(spi.sawRequest, "the installed SPI must receive the request context")
        XCTAssertTrue(spi.sawResponse, "the installed SPI must receive the response context")
        XCTAssertEqual(spi.signingAccessKeyId, "signing-fixture")
        XCTAssertEqual(spi.signingSecurityToken, "signing-token")
        XCTAssertEqual(spi.responseStatusCode, 200)
        XCTAssertTrue(spi.responseBodyPresent, "SPI response must expose the HTTP body")
        XCTAssertEqual(acquisitions.count, 1, "signing and User-Agent must use one acquisition")
        XCTAssertEqual(result["statusCode"] as? Int, 200)

        let userAgent = spi.userAgent ?? ""
        XCTAssertTrue(userAgent.contains(" acua/1.0.0 ("), userAgent)
        XCTAssertTrue(userAgent.contains("cp=e,a,r,t"), userAgent)
        XCTAssertTrue(userAgent.contains("ep=p"), userAgent)
        XCTAssertTrue(userAgent.contains("pv=n"), userAgent)
        XCTAssertFalse(userAgent.contains("e,o,w,t"), userAgent)

        let wire = (recorder.value ?? "").lowercased()
        XCTAssertTrue(wire.contains("cp=e,a,r,t"), wire)
        XCTAssertTrue(wire.contains("x-fixture-auth-identity: signing-fixture"), wire)
    }

    func testFinalSPIEndpointChangeIsUnknownUnlessExplicitlySPIResolved() async throws {
        let changed = try await recordedSPIUserAgent(changeEndpoint: true, endpointSource: nil)
        XCTAssertTrue(changed.userAgent.contains("ep=u"), changed.userAgent)
        XCTAssertFalse(changed.userAgent.contains("ep=p"), changed.userAgent)
        XCTAssertTrue(changed.wire.contains("ep=u"), changed.wire)

        let explicit = try await recordedSPIUserAgent(changeEndpoint: true, endpointSource: "s")
        XCTAssertTrue(explicit.userAgent.contains("ep=s"), explicit.userAgent)
        XCTAssertFalse(explicit.userAgent.contains("ep=u"), explicit.userAgent)
        XCTAssertTrue(explicit.wire.contains("ep=s"), explicit.wire)
    }

    func testProductIdOnlyLocalEndpointIsLocal() async throws {
        let result = try await recordedSPIUserAgent(changeEndpoint: true, endpointSource: nil, productIdOnly: true)
        XCTAssertTrue(result.wire.contains("ep=l"), result.wire)
    }

    func testExplicitProvidedSourceWithFinalAuthorityIsPreserved() async throws {
        let result = try await recordedSPIUserAgent(changeEndpoint: true, endpointSource: "p")
        XCTAssertTrue(result.wire.contains("ep=p"), result.wire)
        XCTAssertFalse(result.wire.contains("ep=u"), result.wire)
    }

    func testConfigurationHostMismatchIsUnknown() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in
            recorder.record(header)
        }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "original.invalid"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        let host = "127.0.0.1:\(server.port)"
        spi.configurationHostOverride = host
        spi.requestHostOverride = host
        spi.endpointSource = "s"
        try client.setGatewayClient(spi)
        let params = Params([
            "action": "Fixture", "version": "2014-05-26", "protocol": "HTTP",
            "method": "POST", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "json"
        ])
        let request = OpenApiRequest(["body": ["fixture": "value"]])
        request.stream = Tea.TeaCore.toReadable("{}")
        _ = try await client.execute(params, request, RuntimeOptions([
            "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
        ]))
        let wire = recorder.value ?? ""
        XCTAssertTrue(wire.contains("ep=u"), wire)
        XCTAssertFalse(wire.contains("ep=s"), wire)
    }

    func testFinalAuthorityEquivalenceAndGatewayUserAgentOwnership() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in
            recorder.record(header)
        }
        defer { server.stop() }
        let host = "127.0.0.1:\(server.port)"
        let localhost = "localhost:\(server.port)"

        func execute(_ client: AlibabacloudOpenApi.Client, _ spi: RecordingSPI) async throws {
            try client.setGatewayClient(spi)
            let params = Params([
                "action": "Fixture", "version": "2014-05-26", "protocol": "HTTP",
                "method": "POST", "pathname": "/", "style": "RPC", "authType": "AK",
                "bodyType": "string", "reqBodyType": "json"
            ])
            let request = OpenApiRequest(["body": ["fixture": "value"]])
            request.stream = Tea.TeaCore.toReadable("{}")
            _ = try await client.execute(params, request, RuntimeOptions([
                "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
            ]))
        }

        var equivalentConfig = AlibabacloudOpenApi.Config()
        equivalentConfig.accessKeyId = "mock-id"
        equivalentConfig.accessKeySecret = "mock-secret"
        equivalentConfig.endpoint = "original.invalid"
        equivalentConfig.protocol_ = "HTTP"
        let equivalent = try AlibabacloudOpenApi.Client(equivalentConfig)
        let equivalentSpi = try RecordingSPI()
        equivalentSpi.changedEndpoint = localhost.uppercased()
        equivalentSpi.requestHostOverride = localhost
        equivalentSpi.endpointSource = "p"
        try await execute(equivalent, equivalentSpi)
        XCTAssertTrue((recorder.value ?? "").contains("ep=p"), recorder.value ?? "")

        var emptyConfig = AlibabacloudOpenApi.Config()
        emptyConfig.accessKeyId = "mock-id"
        emptyConfig.accessKeySecret = "mock-secret"
        emptyConfig.protocol_ = "HTTP"
        let empty = try AlibabacloudOpenApi.Client(emptyConfig)
        empty._attributeMap?.key?["endpointSource"] = "l"
        let emptySpi = try RecordingSPI()
        emptySpi.requestHostOverride = host
        try await execute(empty, emptySpi)
        XCTAssertTrue((recorder.value ?? "").contains("ep=u"), recorder.value ?? "")

        let gatewayUserAgent = "gateway-config acua/1.0.0 (ep=p;pv=n)"
        let configured = try AlibabacloudOpenApi.Client(equivalentConfig)
        let configuredSpi = try RecordingSPI()
        configuredSpi.requestHostOverride = host
        configuredSpi.configurationUserAgent = gatewayUserAgent
        try await execute(configured, configuredSpi)
        XCTAssertTrue((recorder.value ?? "").contains(gatewayUserAgent), recorder.value ?? "")

        let mixed = try AlibabacloudOpenApi.Client(equivalentConfig)
        mixed._attributeMap?.key?["endpointSource"] = "p"
        let mixedSpi = try RecordingSPI()
        mixedSpi.requestHostOverride = host
        mixedSpi.mixedCaseUserAgent = gatewayUserAgent
        try await execute(mixed, mixedSpi)
        XCTAssertEqual(gatewayUserAgent, mixedSpi.responseGatewayUserAgent)
    }

    func testDirectCommonRequestOverrideSurvivesNoopSPI() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in
            recorder.record(header)
        }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        try client.setGatewayClient(spi)
        let params = Params([
            "action": "Fixture", "version": "2014-05-26", "protocol": "HTTP",
            "method": "POST", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "json"
        ])
        let request = OpenApiRequest(["body": ["fixture": "value"]])
        request.stream = Tea.TeaCore.toReadable("{}")
        request.endpointOverride = "127.0.0.1:\(server.port)"
        _ = try await client.execute(params, request, RuntimeOptions([
            "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
        ]))
        for userAgent in [spi.userAgent ?? "", recorder.value ?? ""] {
            XCTAssertTrue(userAgent.contains("ep=p"), userAgent)
            XCTAssertFalse(userAgent.contains("ep=u"), userAgent)
            XCTAssertTrue(userAgent.contains("pv=n"), userAgent)
        }
    }

    func testModifyRequestFinalHostChangeIsReportedUnknown() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in
            recorder.record(header)
        }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "original.invalid"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        spi.requestHostOverride = "127.0.0.1:\(server.port)"
        try client.setGatewayClient(spi)
        let params = Params([
            "action": "Fixture", "version": "2014-05-26", "protocol": "HTTP",
            "method": "POST", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "json"
        ])
        let request = OpenApiRequest(["body": ["fixture": "value"]])
        request.stream = Tea.TeaCore.toReadable("{}")
        _ = try await client.execute(params, request, RuntimeOptions([
            "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
        ]))
        let wire = recorder.value ?? ""
        XCTAssertTrue(wire.contains("ep=u"), wire)
        XCTAssertFalse(wire.contains("ep=p"), wire)
        XCTAssertTrue(wire.contains("pv=n"), wire)
    }

    func testGeneratedCompatibilitySPIEndpointChangeKeepsLegacyUserAgent() async throws {
        let result = try await recordedSPIUserAgent(changeEndpoint: true, endpointSource: nil, generatedCompatibility: true)
        for userAgent in [result.userAgent, result.wire] {
            XCTAssertTrue(userAgent.contains(" acua/0.5.0 ("), userAgent)
            XCTAssertFalse(userAgent.contains("acua/1.0.0"), userAgent)
            XCTAssertFalse(userAgent.contains("ep="), userAgent)
            XCTAssertFalse(userAgent.contains("pv="), userAgent)
        }
    }

    func testHeaderOnlyGatewayUserAgentUpdatesEffectiveProperty() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in recorder.record(header) }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        spi.headerOnlyUserAgent = "gateway-header-only"
        try await executeRecording(client, spi)
        XCTAssertEqual("gateway-header-only", spi.userAgent)
        let wireRequest = try XCTUnwrap(recorder.value)
        let normalizedWire = wireRequest.replacingOccurrences(of: "\r\n", with: "\n")
        let userAgentLines = normalizedWire.split(separator: "\n").filter {
            $0.lowercased().hasPrefix("user-agent:")
        }
        XCTAssertEqual(1, userAgentLines.count, wireRequest)
        XCTAssertEqual("gateway-header-only", userAgentLines.first.map {
            String($0.dropFirst("user-agent:".count)).trimmingCharacters(in: .whitespaces)
        }, wireRequest)
    }

    func testPropertyOnlyGatewayUserAgentIsPreserved() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in recorder.record(header) }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        spi.propertyOnlyUserAgent = "gateway-property"
        try await executeRecording(client, spi)
        XCTAssertEqual("gateway-property", spi.userAgent)
        XCTAssertTrue(recorder.value?.contains("gateway-property") == true, recorder.value ?? "")
    }

    func testDisabledInsightsPreserveCallerOfficialSegment() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in recorder.record(header) }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "original.invalid"
        config.protocol_ = "HTTP"
        config.disableSdkUserAgentInsights = true
        config.userAgent = "caller acua/1.0.0 (ep=p;pv=custom)"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        spi.changedEndpoint = "127.0.0.1:\(server.port)"
        try await executeRecording(client, spi)
        XCTAssertTrue(recorder.value?.contains("caller acua/1.0.0 (ep=p;pv=custom)") == true, recorder.value ?? "")
        XCTAssertFalse(recorder.value?.contains("ep=u") == true, recorder.value ?? "")
    }

    func testAttributeChangesMergeAfterSuccessAndConfigurationFailure() async throws {
        let server = try HTTPTestServer(body: "{}") { _, _ in }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.endpointSuffix = "example.net"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        try await executeRecording(client, spi)
        spi.failConfiguration = true
        do {
            try await executeRecording(client, spi)
            XCTFail("expected configuration failure")
        } catch {
            let teaError = try XCTUnwrap(error as? Tea.TeaError)
            XCTAssertEqual("expected configuration failure", teaError.getMessage())
        }
        try await executeRecording(client, spi)
        XCTAssertEqual([nil, "persisted", "persisted"], spi.seenState)
        XCTAssertEqual("persisted", client._attributeMap?.key?["x-state"])
        XCTAssertNil(client._attributeMap?.key?["endpointSuffix"])
    }

    func testEquivalentConfigurationAuthorityKeepsProvidedSourceWithoutExplicitMetadata() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in recorder.record(header) }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "localhost:\(server.port)"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        spi.changedEndpoint = config.endpoint?.uppercased()
        try await executeRecording(client, spi)
        XCTAssertTrue((recorder.value ?? "").contains("ep=p"), recorder.value ?? "")
    }

    func testMissingSharedMapAndClearedUserAgentAreRebuilt() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in recorder.record(header) }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        client._attributeMap = nil
        let spi = try RecordingSPI()
        spi.clearUserAgent = true
        try await executeRecording(client, spi)
        XCTAssertNotNil(client._attributeMap)
        XCTAssertTrue(spi.userAgent?.contains("acua/0.5.0") == true)
        client._attributeMap?.key = ["productVersion": "1.2.3", "endpointSource": "p"]
        let phase2Spi = try RecordingSPI()
        phase2Spi.clearUserAgent = true
        try await executeRecording(client, phase2Spi)
        XCTAssertEqual(2, recorder.value?.components(separatedBy: "acua/1.0.0").count)
        XCTAssertTrue(phase2Spi.userAgent?.contains("acua/1.0.0") == true)
        XCTAssertTrue(phase2Spi.userAgent?.contains("pv=1.2.3") == true)
    }

    func testAttributeDiffMergesValuesAndDeletions() async throws {
        let server = try HTTPTestServer(body: "{}") { _, _ in }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let originalClosure: () -> Void = {}
        client._attributeMap?.attributes = [
            "remove": "old", "equal": 1, "changed": 1, "closure": originalClosure
        ]
        let spi = try RecordingSPI()
        spi.mutateAttributes = true
        try await executeRecording(client, spi)
        let attributes = try XCTUnwrap(client._attributeMap?.attributes)
        XCTAssertNil(attributes["remove"])
        XCTAssertEqual(1, attributes["equal"] as? Int)
        XCTAssertEqual(2, attributes["changed"] as? Int)
        XCTAssertEqual("new", attributes["added"] as? String)
        XCTAssertNotNil(attributes["closure"])
    }

    func testBracketedFinalAuthorityIsComparedWithoutChangingTransport() async throws {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in recorder.record(header) }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "localhost:\(server.port)"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try RecordingSPI()
        spi.requestHostOverride = "[localhost]:\(server.port)"
        try await executeRecording(client, spi)
        XCTAssertTrue(recorder.value?.contains("ep=u") == true, recorder.value ?? "")
    }

    func testConcurrentMergesShareOneSynchronizedMap() async throws {
        let server = try HTTPTestServer(body: "{}") { _, _ in }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "HTTP"
        let client = try AlibabacloudOpenApi.Client(config)
        let spi = try ConcurrentMergeSPI()
        try client.setGatewayClient(spi)
        let params = Params([
            "action": "Fixture", "version": "2014-05-26", "protocol": "HTTP",
            "method": "POST", "pathname": "/", "style": "RPC", "authType": "Anonymous",
            "bodyType": "string", "reqBodyType": "json"
        ])
        func execute(_ marker: String) async throws {
            let request = OpenApiRequest(["headers": ["x-merge-case": marker]])
            request.stream = Tea.TeaCore.toReadable("{}")
            _ = try await client.execute(params, request, RuntimeOptions([
                "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
            ]))
        }
        async let first: Void = execute("a")
        async let second: Void = execute("b")
        try await (first, second)
        XCTAssertEqual("a", client._attributeMap?.key?["a"])
        XCTAssertEqual("b", client._attributeMap?.key?["b"])
    }

    private func executeRecording(_ client: AlibabacloudOpenApi.Client, _ spi: RecordingSPI) async throws {
        try client.setGatewayClient(spi)
        let params = Params([
            "action": "Fixture", "version": "2014-05-26", "protocol": "HTTP",
            "method": "POST", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "json"
        ])
        let request = OpenApiRequest(["body": ["fixture": "value"]])
        request.stream = Tea.TeaCore.toReadable("{}")
        _ = try await client.execute(params, request, RuntimeOptions([
            "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
        ]))
    }

    private func recordedSPIUserAgent(changeEndpoint: Bool, endpointSource: String?, generatedCompatibility: Bool = false, productIdOnly: Bool = false) async throws -> (userAgent: String, wire: String) {
        let recorder = HeaderRecorder()
        let server = try HTTPTestServer(body: "{}") { header, _ in
            recorder.record(header)
        }
        defer { server.stop() }
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = productIdOnly ? nil : "127.0.0.1:\(server.port)"
        config.protocol_ = "HTTP"
        let client = generatedCompatibility ? try GeneratedCompatibilityClient(config) : try AlibabacloudOpenApi.Client(config)
        if productIdOnly {
            client._productId = "test"
        }
        let spi = try RecordingSPI()
        if changeEndpoint {
            spi.changedEndpoint = "localhost:\(server.port)"
        }
        spi.endpointSource = endpointSource
        try client.setGatewayClient(spi)
        let params = Params([
            "action": "Fixture", "version": "2014-05-26", "protocol": "HTTP",
            "method": "POST", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "json"
        ])
        let request = OpenApiRequest(["body": ["fixture": "value"]])
        request.stream = Tea.TeaCore.toReadable("{}")
        _ = try await client.execute(params, request, RuntimeOptions([
            "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
        ]))
        return (spi.userAgent ?? "", recorder.value ?? "")
    }
}
