import Foundation
import XCTest
import TeaUtils
@testable import AlibabacloudOpenApi

final class UserAgentValueTests: XCTestCase {
    private let defaultUserAgent = TeaUtils.Client.getUserAgent(nil) as! String
    private let defaultPrefix: String = {
        var ua = TeaUtils.Client.getUserAgent(nil) as! String
        while ua.hasSuffix(" ") { ua.removeLast() }
        return ua
    }()
    private let officialBlock: String = " acua/0.5.0 (" + Utils.formatUserAgentFields(Utils.officialUserAgentFields()) + ")"
    private let wireBlock: String = phase2UserAgentBlock("access_key", "static_ak")
    private let wireBlockWithKnownAkSource: String = phase2UserAgentBlock("access_key", "static_ak").replacingOccurrences(of: "cp=u,a", with: "cp=p,a")
    private let anonymousBlock: String = phase2UserAgentBlock("anonymous", nil)
    private let bearerBlock: String = phase2UserAgentBlock("bearer", nil)
    private let idTokenBlock: String = phase2UserAgentBlock("id_token", nil)

    func testOfficialFieldsCarryRealVersionWithoutLeadingV() {
        let d = Utils.officialUserAgentFields()["d"]!
        XCTAssertEqual(d, "openapi-core@" + Utils.openApiCoreVersion)
        XCTAssertFalse(d.contains("@v"))
        let out = Utils.getUserAgentValue("", nil)
        XCTAssertTrue(out.contains("d=openapi-core@" + Utils.openApiCoreVersion))
        XCTAssertFalse(out.contains("openapi-core@v"))
        XCTAssertEqual(Utils.officialUserAgentFields()["l"], "Swift/" + Utils.swiftToolchainVersion)
        XCTAssertFalse(Utils.swiftToolchainVersion.isEmpty)
        XCTAssertTrue(out.contains("acua/0.5.0 ("))
    }

    func testCredentialPathValidatesTheWireGrammar() {
        for invalid in ["p", "p,,t", "p,t,", "x,foo,t", "c,t,r,a", "p,t;sg=1", "p,t\n"] {
            XCTAssertEqual(Utils.credentialPath("sts", nil, invalid), "u,t", invalid)
        }
        for path in ["c,t,r,t,r,t", "e,o,w,t", "c,o,oi", "x,a", "k,q,a", "p,v,b", "u,g,t"] {
            XCTAssertEqual(Utils.credentialPath("sts", nil, path), path)
        }
    }

    func testAnonymousCredentialPathIsNoCredential() {
        XCTAssertEqual(Utils.officialUserAgentFields("y", "anonymous", nil)["cp"], "n")
        XCTAssertEqual(Utils.officialUserAgentFields("y", nil, nil)["cp"], "u")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "access_key", "static_ak")["cp"], "u,a")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "bearer", nil)["cp"], "u,b")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "id_token", nil)["cp"], "u,d")
        XCTAssertEqual(Utils.officialUserAgentFields("y", "access_key", "static_ak")["ac"], "y")
    }

    func testCredentialTypeForAnonymousAuthType() {
        XCTAssertEqual(Utils.credentialTypeForAuthType(headers: [:], authType: "AK", credentialType: "access_key"), "access_key")
        XCTAssertEqual(Utils.credentialTypeForAuthType(headers: [:], authType: "Anonymous", credentialType: "access_key"), "anonymous")
        XCTAssertEqual(Utils.credentialTypeForAuthType(headers: ["Authorization": "Bearer token"], authType: "Anonymous", credentialType: "access_key"), "bearer")
        XCTAssertEqual(Utils.credentialTypeForAuthType(headers: ["x-acs-zero-trust-idtoken": "tkn"], authType: "Anonymous", credentialType: "access_key"), "id_token")
        XCTAssertEqual(Utils.credentialTypeForAuthType(headers: ["Authorization": "Basic abc"], authType: "Anonymous", credentialType: nil), "anonymous")
    }

    func testDetectedAgentsUsesSharedCodes() {
        XCTAssertEqual(Utils.detectedAgents([:]), "u")
        XCTAssertEqual(Utils.detectedAgents(["QODER_AGENT": "1"]), "q")
        XCTAssertEqual(Utils.detectedAgents(["QODER_AGENT": "1", "QODER_CLI": "1"]), "q,r")
        XCTAssertEqual(Utils.detectedAgents(["COPILOT_CLI": "1"]), "x")
        XCTAssertEqual(Utils.detectedAgents(["COPILOT_CLI": "0"]), "x")
        XCTAssertEqual(Utils.detectedAgents(["COPILOT_CLI": "true"]), "x")
        XCTAssertEqual(Utils.detectedAgents(["COPILOT_CLI": "2"]), "x")
        XCTAssertEqual(Utils.detectedAgents(["COPILOT_CLI": "   "]), "u")
        XCTAssertEqual(Utils.detectedAgents(["COPILOT_CLI": "\u{3000}", "AGENT": "\u{0085}"]), "u")
        XCTAssertEqual(Utils.detectedAgents(["COPILOT_CLI": "\u{200B}"]), "x")
        XCTAssertEqual(Utils.detectedAgents(["QODER_WORK_INTEGRATION_PRODUCT": "1"]), "u")
        XCTAssertEqual(Utils.detectedAgents(["QODER_WORK_INTEGRATION_PRODUCT": "1", "AGENT": "my-agent"]), "g")
        XCTAssertEqual(Utils.detectedAgents(["AGENT": "custom"]), "g")
    }

    func testRequestMetadataAddsPhase2FieldsWithoutChangingCallerOrNoMetadataHelpers() {
        var headers = ["User-Agent": "caller-ua"]
        Utils.applyUserAgentForAuthTypeWithSnapshot(&headers, "configured", false, "a", "AK", "sts", "p,t",
                                                    endpointSource: "l", productVersion: "2.3.4")
        XCTAssertEqual(headers.count, 1)
        let value = headers["user-agent"] ?? ""
        XCTAssertTrue(value.contains(" acua/1.0.0 ("), value)
        XCTAssertTrue(value.contains("ac=y"), value)
        XCTAssertTrue(value.contains("cp=p,t"), value)
        XCTAssertTrue(value.contains("ep=l"), value)
        XCTAssertTrue(value.contains("pv=2.3.4"), value)
        XCTAssertTrue(value.contains("acuc/0.1 (caller-ua)"), value)
        let invalidSource = Utils.getUserAgentValue("configured", false, asyncCall: "a",
                                                    credentialType: "sts", credentialPath: "p,t",
                                                    endpointSource: "invalid", productVersion: "2.3.4")
        XCTAssertTrue(invalidSource.contains("ep=u"), invalidSource)
        XCTAssertTrue(invalidSource.contains("pv=2.3.4"), invalidSource)

        var legacyHeaders = ["User-Agent": "caller-ua"]
        Utils.applyUserAgentForAuthTypeWithSnapshot(&legacyHeaders, "configured", false, "a", "AK", "sts", "p,t")
        XCTAssertTrue(legacyHeaders["user-agent"]?.contains(" acua/0.5.0 (") == true)
        XCTAssertFalse(legacyHeaders["user-agent"]?.contains("ep=") ?? true)
        XCTAssertFalse(legacyHeaders["user-agent"]?.contains("pv=") ?? true)
    }

    func testDefaultIncludesOfficialBlockAndAppendsCallerSegment() {
        let out = Utils.getUserAgentValue("example", nil)
        XCTAssertEqual(out, defaultPrefix + officialBlock + " acuc/0.1 (example)")
        XCTAssertEqual(Utils.getUserAgentValue("example", false), out)
        XCTAssertTrue(out.contains("acua/"))
    }

    func testDefaultEmptyCallerKeepsPrefixAndOfficialBlock() {
        XCTAssertEqual(Utils.getUserAgentValue("", nil), defaultPrefix + officialBlock)
        XCTAssertEqual(Utils.getUserAgentValue(nil, false), defaultPrefix + officialBlock)
    }

    func testDefaultKeepsCallerSpacesAndLiterals() {
        XCTAssertEqual(Utils.getUserAgentValue("two  words", false),
                       defaultPrefix + officialBlock + " acuc/0.1 (two  words)")
    }

    func testDefaultEscapesCallerContentOnWire() {
        XCTAssertEqual(Utils.getUserAgentValue("team/blue (test);a=d", false),
                       defaultPrefix + officialBlock + " acuc/0.1 (team/blue %28test%29;a=d)")
        XCTAssertEqual(Utils.getUserAgentValue("100%", false),
                       defaultPrefix + officialBlock + " acuc/0.1 (100%25)")
        XCTAssertEqual(Utils.getUserAgentValue("a\\b", false),
                       defaultPrefix + officialBlock + " acuc/0.1 (a%5Cb)")
        XCTAssertEqual(Utils.getUserAgentValue("\u{8ba1}\u{5212}/1", false),
                       defaultPrefix + officialBlock + " acuc/0.1 (%E8%AE%A1%E5%88%92/1)")
    }

    func testDefaultEncodesCallerExactlyOnce() {
        XCTAssertEqual(Utils.getUserAgentValue("a%28b%29", false),
                       defaultPrefix + officialBlock + " acuc/0.1 (a%2528b%2529)")
    }

    func testOfficialFieldsUseSpecifiedEncoding() {
        XCTAssertEqual(Utils.formatUserAgentFields([:]), "")
        XCTAssertEqual(Utils.formatUserAgentFields(["l": ""]), "")
        let fields = ["sg": "2", "l": "Swift/1.2", "x": "x;y",
                      "pct": "x%3By", "space": "a b"]
        XCTAssertEqual(Utils.formatUserAgentFields(fields),
                       "l=Swift/1.2;pct=x%253By;sg=2;space=a%20b;x=x%3By")
    }

    func testCallerEncodingCoversUnicodeAndControls() {
        XCTAssertEqual(Utils.encodeUserAgentCaller("\u{8ba1}\u{5212}/1"), "%E8%AE%A1%E5%88%92/1")
        XCTAssertEqual(Utils.encodeUserAgentCaller("A-Z_0.9~:/+@-"), "A-Z_0.9~:/+@-")
    }

    func testInvalidCallerTextIsDiscarded() {
        for raw in ["a\tb", "a\u{0}b", "a\u{7f}b", "broken\nagent"] {
            XCTAssertEqual(Utils.getUserAgentValue(raw, false), defaultPrefix + officialBlock, raw)
        }
    }

    func testOfficialListFieldsKeepStructuralCommas() {
        XCTAssertEqual(Utils.formatUserAgentFields(["a": "b,c"]), "a=b,c")
        XCTAssertEqual(Utils.formatUserAgentFields(["a": "c,b"]), "a=c,b")
        XCTAssertEqual(Utils.formatUserAgentFields(["f": "p,q"]), "f=p,q")
        XCTAssertEqual(Utils.formatUserAgentFields(["cp": "c,a,r,t,r,t"]), "cp=c,a,r,t,r,t")
        XCTAssertEqual(Utils.formatUserAgentFields(["cp": "x,y,x"]), "cp=x,y,x")
        XCTAssertEqual(Utils.formatUserAgentFields(["a": "b%2Cc,d"]), "a=b%252Cc,d")
        XCTAssertEqual(Utils.formatUserAgentFields(["a": "b c,d;e"]), "a=b%20c,d%3Be")
        XCTAssertEqual(Utils.formatUserAgentFields(["g": "x;y"]), "g=x%3By")
    }

    func testOfficialTextEncodingCoversNonAsciiAndInvalidValues() {
        XCTAssertEqual(Utils.formatUserAgentFields(["l": "\u{8ba1}\u{5212}/1"]), "l=%E8%AE%A1%E5%88%92/1")
        XCTAssertEqual(Utils.formatUserAgentFields(["l": "Go\t1"]), "")
        XCTAssertEqual(Utils.formatUserAgentFields(["a": "b\tc"]), "")
        XCTAssertEqual(Utils.formatUserAgentFields(["cp": "c,a\t"]), "")
        XCTAssertEqual(Utils.formatUserAgentFields(["sg": "2\t"]), "sg=u")
        XCTAssertEqual(Utils.formatUserAgentFields(["cs": "Cloud\tSSO"]), "cs=u")
        XCTAssertEqual(Utils.formatUserAgentFields(["cm": "1\n"]), "cm=u")
        XCTAssertEqual(Utils.formatUserAgentFields(["ac": "1\u{7f}"]), "ac=u")
    }

    func testDisableReturnsLegacyUserAgentWithPrefix() {
        XCTAssertEqual(Utils.getUserAgentValue("example", true),
                       TeaUtils.Client.getUserAgent("example") as! String)
        XCTAssertEqual(Utils.getUserAgentValue(nil, true),
                       TeaUtils.Client.getUserAgent(nil) as! String)
        XCTAssertEqual(Utils.getUserAgentValue(nil, true), defaultUserAgent)
    }

    func testDisableKeepsFullCallerStringOnce() {
        let sample = "CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)"
        let out = Utils.getUserAgentValue(sample, true)
        XCTAssertEqual(out, TeaUtils.Client.getUserAgent(sample) as? String)
        XCTAssertTrue(out.hasSuffix(sample))
        XCTAssertEqual(out.components(separatedBy: "acua/1.0.0").count - 1, 1)
    }

    func testConfigInsightsSwitchRoundtrip() {
        var cfg = Config()
        cfg.userAgent = "example"
        cfg.disableSdkUserAgentInsights = true
        let mapped = cfg.toMap()
        XCTAssertEqual(mapped["disableSdkUserAgentInsights"] as? Bool, true)
        let restored = Config()
        restored.fromMap(mapped)
        XCTAssertEqual(restored.disableSdkUserAgentInsights, true)
    }

    func testConfigDoesNotExposeOfficialFields() {
        let cfg = Config()
        XCTAssertNil(cfg.toMap()["officialUserAgentFields"])
        XCTAssertNil(cfg.toMap()["disableUserAgentConcat"])
    }

    func testClientDefaultGeneratesInsights() async throws {
        let seen = try await recordedUserAgent { cfg in
            cfg.userAgent = "example"
        }
        let caller = " acuc/0.1 (example)"
        let actual = seen ?? ""
        XCTAssertTrue(actual == defaultPrefix + wireBlock + caller ||
            actual == defaultPrefix + wireBlockWithKnownAkSource + caller, actual)
    }

    func testClientDiscardsInvalidCallerButStillSendsBusinessRequest() async throws {
        let seen = try await recordedUserAgent { cfg in
            cfg.userAgent = "broken\tagent"
        }
        let actual = seen ?? ""
        XCTAssertTrue(actual == defaultPrefix + wireBlock || actual == defaultPrefix + wireBlockWithKnownAkSource,
            actual)
    }

    func testClientDisableSwitchKeepsLegacyPrefix() async throws {
        let verbatim = "CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)"
        let seen = try await recordedUserAgent { cfg in
            cfg.userAgent = verbatim
            cfg.disableSdkUserAgentInsights = true
        }
        XCTAssertEqual(seen, TeaUtils.Client.getUserAgent(verbatim) as? String)
        XCTAssertEqual(seen?.hasSuffix(verbatim), true)
    }

    func testClientAnonymousWithoutMaterialReportsNoCredential() async throws {
        let seen = try await recordedUserAgent(authType: "Anonymous") { _ in }
        XCTAssertEqual(seen, defaultPrefix + anonymousBlock)
        XCTAssertFalse(seen?.contains("cp=p") ?? true)
        XCTAssertFalse(seen?.contains("cp=u") ?? true)
    }

    func testClientAnonymousReportsInjectedBearer() async throws {
        let seen = try await recordedUserAgent(authType: "Anonymous",
                                               headers: ["Authorization": "Bearer mock-token"]) { _ in }
        XCTAssertEqual(seen, defaultPrefix + bearerBlock)
    }

    func testClientAnonymousReportsZeroTrustIdToken() async throws {
        let seen = try await recordedUserAgent(authType: "Anonymous",
                                               headers: ["x-acs-zero-trust-idtoken": "mock-id-token"]) { _ in }
        XCTAssertEqual(seen, defaultPrefix + idTokenBlock)
    }

    private func recordedUserAgent(authType: String = "AK",
                                   headers: [String: String] = [:],
                                   _ adjust: (inout Config) -> Void) async throws -> String? {
        let box = HeaderBox()
        let server = try HTTPTestServer(body: "{}") { headers, _ in
            for line in headers.split(separator: "\r\n") {
                if line.lowercased().hasPrefix("user-agent:") {
                    box.value = String(line.dropFirst("user-agent:".count)).trimmingCharacters(in: .whitespaces)
                }
            }
        }
        defer { server.stop() }
        var config = Config()
        config.accessKeyId = "mock-id"
        config.accessKeySecret = "mock-secret"
        config.endpoint = "127.0.0.1:\(server.port)"
        config.protocol_ = "http"
        config.signatureAlgorithm = "ACS3-HMAC-SHA256"
        adjust(&config)
        var client = try Client(config)
        // Pin the snapshot source so these UA-layout tests do not depend on
        // which credentials package version resolves at build time.
        client._credentialPathSnapshotProvider = { "" }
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

private func phase2UserAgentBlock(_ credentialType: String, _ providerName: String?) -> String {
    var fields = Utils.officialUserAgentFields("y", credentialType, providerName)
    fields["ep"] = "p"
    fields["pv"] = "n"
    return " acua/1.0.0 (" + Utils.formatUserAgentFields(fields) + ")"
}

private final class HeaderBox {
    var value: String?
}
