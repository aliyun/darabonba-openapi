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
    private final class RecordingSPI: AlibabacloudGatewaySPI.Client {
        var signingAccessKeyId: String?
        var signingSecurityToken: String?
        var userAgent: String?
        var sawRequest = false
        var sawResponse = false
        var responseStatusCode: Int?
        var responseBodyPresent = false

        override func modifyConfiguration(_ context: InterceptorContext,
                                          _ attributeMap: AttributeMap) async throws {}

        override func modifyRequest(_ context: InterceptorContext,
                                    _ attributeMap: AttributeMap) async throws {
            guard let request = context.request else {
                throw Tea.TeaError("installed SPI received no Request")
            }
            guard let configuration = context.configuration, let endpoint = configuration.endpoint else {
                throw Tea.TeaError("installed SPI received no Configuration")
            }
            guard let credential = request.credential else {
                throw Tea.TeaError("installed SPI received no credential")
            }
            sawRequest = true
            signingAccessKeyId = try await credential.getAccessKeyId()
            signingSecurityToken = try await credential.getSecurityToken()
            userAgent = request.userAgent
            request.headers = [
                "host": endpoint,
                "user-agent": request.userAgent ?? "",
                "x-fixture-auth-identity": signingAccessKeyId ?? "",
            ]
        }

        override func modifyResponse(_ context: InterceptorContext,
                                     _ attributeMap: AttributeMap) async throws {
            guard let response = context.response else {
                throw Tea.TeaError("installed SPI received no Response")
            }
            sawResponse = true
            responseStatusCode = response.statusCode
            responseBodyPresent = response.body != nil
            response.deserializedBody = ["ok": true]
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
        XCTAssertTrue(userAgent.contains("cp=e,a,r,t"), userAgent)
        XCTAssertFalse(userAgent.contains("e,o,w,t"), userAgent)

        let wire = (recorder.value ?? "").lowercased()
        XCTAssertTrue(wire.contains("cp=e,a,r,t"), wire)
        XCTAssertTrue(wire.contains("x-fixture-auth-identity: signing-fixture"), wire)
    }
}
