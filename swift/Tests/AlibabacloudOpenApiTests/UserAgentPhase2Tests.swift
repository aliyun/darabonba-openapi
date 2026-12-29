import Foundation
import XCTest
import Tea
import TeaUtils
@testable import AlibabacloudOpenApi

final class UserAgentPhase2Tests: XCTestCase {
    func testDirectCommonWithoutEndpointUsesNotApplicableVersionAndUnknownSource() throws {
        var config = AlibabacloudOpenApi.Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        let client = try AlibabacloudOpenApi.Client(config)
        let userAgent = client._getUserAgentValue("AK")
        XCTAssertTrue(userAgent.contains(" acua/1.0.0 ("), userAgent)
        XCTAssertTrue(userAgent.contains("ep=u"), userAgent)
        XCTAssertTrue(userAgent.contains("pv=n"), userAgent)
    }

    func testUnmarkedOldGeneratedPathKeepsLegacyUserAgent() async throws {
        let userAgent = try await recordedUserAgent { endpoint in
            var config = AlibabacloudOpenApi.Config()
            config.accessKeyId = "mock-id"
            config.accessKeySecret = "mock-secret"
            config.endpoint = endpoint
            config.protocol_ = "http"
            return try UnmarkedOpenApiClient(config)
        }
        XCTAssertTrue(userAgent.contains(" acua/0.5.0 ("), userAgent)
        XCTAssertFalse(userAgent.contains("acua/1.0.0"), userAgent)
        XCTAssertFalse(userAgent.contains("ep="), userAgent)
        XCTAssertFalse(userAgent.contains("pv="), userAgent)
    }

    func testUnmarkedGeneratedPathWithEndpointOverrideKeepsLegacyUserAgent() async throws {
        let userAgent = try await recordedUserAgent(overrideEndpoint: true) { _ in
            var config = AlibabacloudOpenApi.Config()
            config.accessKeyId = "mock-id"
            config.accessKeySecret = "mock-secret"
            config.protocol_ = "http"
            return try UnmarkedOpenApiClient(config)
        }
        XCTAssertTrue(userAgent.contains(" acua/0.5.0 ("), userAgent)
        XCTAssertFalse(userAgent.contains("acua/1.0.0"), userAgent)
        XCTAssertFalse(userAgent.contains("ep="), userAgent)
        XCTAssertFalse(userAgent.contains("pv="), userAgent)
    }

    func testRegisteredProductUsesPackageVersionAndConfiguredEndpoint() async throws {
        let userAgent = try await recordedUserAgent { endpoint in
            var config = AlibabacloudOpenApi.Config()
            config.accessKeyId = "mock-id"
            config.accessKeySecret = "mock-secret"
            config.endpoint = endpoint
            config.protocol_ = "http"
            return try AttributedOpenApiClient(config)
        }
        XCTAssertTrue(userAgent.contains(" acua/1.0.0 ("), userAgent)
        XCTAssertTrue(userAgent.contains("ep=p"), userAgent)
        XCTAssertTrue(userAgent.contains("pv=2.3.4"), userAgent)
        let root = URL(fileURLWithPath: #filePath).deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
        let spec = try String(contentsOf: root.appendingPathComponent("AlibabacloudOpenApi.podspec"), encoding: .utf8)
        let expected = Utils.releaseVersion(spec)
        XCTAssertNotEqual(expected, "u")
        XCTAssertTrue(userAgent.contains("d=openapi-core@" + expected + ";"), userAgent)
    }

    func testOnlyThePodReleaseCanSupplyCoreVersion() {
        XCTAssertEqual(Utils.releaseVersion("  spec.version = '2.5.0-beta.1'"), "2.5.0-beta.1")
        XCTAssertEqual(Utils.releaseVersion("spec.swift_version = '5.6'"), "u")
        XCTAssertEqual(Utils.releaseVersion("spec.version = '1.0;pv=other'"), "u")
    }

    func testRequestEndpointOverrideWinsOverGeneratedLocalEndpoint() async throws {
        let userAgent = try await recordedUserAgent(overrideEndpoint: true) { _ in
            var config = AlibabacloudOpenApi.Config()
            config.accessKeyId = "mock-id"
            config.accessKeySecret = "mock-secret"
            config.protocol_ = "http"
            return try LocallyResolvedOpenApiClient(config)
        }
        XCTAssertTrue(userAgent.contains("ep=p"), userAgent)
        XCTAssertTrue(userAgent.contains("pv=2.3.4"), userAgent)
        XCTAssertFalse(userAgent.contains("ep=l"), userAgent)
    }

    func testRegistrationComparesTheResolvedEndpointWithTheOriginalConfiguration() throws {
        let config = AlibabacloudOpenApi.Config()
        config.endpoint = "configured.example.com"
        let client = try UnmarkedOpenApiClient(config)
        client._attributeMap?.key?["unrelated"] = "preserve"
        client._endpoint = "resolved.example.com"
        config.endpoint = client._endpoint
        AlibabacloudOpenApi.Client.registerProduct(client, version: "5.11.8")
        let ua = client._getUserAgentValue("AK")
        XCTAssertTrue(ua.contains("ep=l"), ua)
        XCTAssertTrue(ua.contains("pv=5.11.8"), ua)
        XCTAssertTrue(ua.contains("openapi-core@" + Utils.openApiCoreVersion), ua)
        XCTAssertEqual(client._attributeMap?.key?["unrelated"], "preserve")
    }

    func testUnknownProductVersionAndEndpointRemainUnknown() throws {
        let client = try UnmarkedOpenApiClient(AlibabacloudOpenApi.Config())
        AlibabacloudOpenApi.Client.registerProduct(client, version: "")
        let ua = client._getUserAgentValue("AK")
        XCTAssertTrue(ua.contains("ep=u"), ua)
        XCTAssertTrue(ua.contains("pv=u"), ua)
    }

    func testRegistrationDoesNotChangeDirectCommonOrDisableFlag() throws {
        let config = AlibabacloudOpenApi.Config()
        let common = try AlibabacloudOpenApi.Client(config)
        AlibabacloudOpenApi.Client.registerProduct(common, version: "2.3.4")
        XCTAssertTrue(common._getUserAgentValue("AK").contains("pv=n"))

        config.disableSdkUserAgentInsights = true
        config.userAgent = "caller/1.0"
        let disabled = try AttributedOpenApiClient(config)
        let ua = disabled._getUserAgentValue("AK")
        XCTAssertTrue(ua.contains("caller/1.0"), ua)
        XCTAssertFalse(ua.contains("acua/"), ua)
        XCTAssertFalse(ua.contains("pv="), ua)
    }

    private func recordedUserAgent(overrideEndpoint: Bool = false, _ makeClient: (String) throws -> AlibabacloudOpenApi.Client) async throws -> String {
        let box = Phase2HeaderBox()
        let server = try HTTPTestServer(body: "{}") { headers, _ in
            for line in headers.split(separator: "\r\n") {
                if line.lowercased().hasPrefix("user-agent:") {
                    box.value = String(line.dropFirst("user-agent:".count)).trimmingCharacters(in: .whitespaces)
                }
            }
        }
        defer { server.stop() }
        let endpoint = "127.0.0.1:\(server.port)"
        var client = try makeClient(endpoint)
        client._credentialPathSnapshotProvider = { "" }
        let params = AlibabacloudOpenApi.Params([
            "action": "DescribeRegions", "version": "2014-05-26", "protocol": "http",
            "method": "GET", "pathname": "/", "style": "RPC", "authType": "AK",
            "bodyType": "string", "reqBodyType": "formData"
        ])
        let request = AlibabacloudOpenApi.OpenApiRequest(["query": ["RegionId": "cn-hangzhou"]])
        if overrideEndpoint {
            request.endpointOverride = endpoint
        }
        _ = try await client.callApi(params, request, RuntimeOptions([
            "autoretry": false, "connectTimeout": 2000, "readTimeout": 2000
        ]))
        return box.value ?? ""
    }
}

private final class UnmarkedOpenApiClient: AlibabacloudOpenApi.Client {}

private final class AttributedOpenApiClient: AlibabacloudOpenApi.Client {
    override init(_ config: AlibabacloudOpenApi.Config) throws {
        try super.init(config)
        AlibabacloudOpenApi.Client.registerProduct(self, version: "2.3.4")
    }
}

private final class LocallyResolvedOpenApiClient: AlibabacloudOpenApi.Client {
    override init(_ config: AlibabacloudOpenApi.Config) throws {
        try super.init(config)
        self._endpoint = "192.0.2.1"
        AlibabacloudOpenApi.Client.registerProduct(self, version: "2.3.4")
    }
}

private final class Phase2HeaderBox {
    var value: String?
}
