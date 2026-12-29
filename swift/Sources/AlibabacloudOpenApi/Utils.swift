import Foundation
import TeaUtils
import AlibabaCloudCredentials
import AlibabacloudGatewaySPI

public class Utils {

    private static let attributeMapLock = NSLock()

    static func copyAttributeMap(_ source: AlibabacloudGatewaySPI.AttributeMap) -> AlibabacloudGatewaySPI.AttributeMap {
        attributeMapLock.lock()
        defer { attributeMapLock.unlock() }
        let copied = AlibabacloudGatewaySPI.AttributeMap([:])
        copied.key = source.key
        copied.attributes = source.attributes
        return copied
    }

    static func mergeAttributeMap(_ shared: AlibabacloudGatewaySPI.AttributeMap,
        _ before: AlibabacloudGatewaySPI.AttributeMap, _ request: AlibabacloudGatewaySPI.AttributeMap) {
        attributeMapLock.lock()
        defer { attributeMapLock.unlock() }
        var keys = shared.key ?? [:]
        let beforeKeys = before.key ?? [:]
        let requestKeys = request.key ?? [:]
        for (name, _) in beforeKeys where name != "endpointSource" && requestKeys[name] == nil {
            keys.removeValue(forKey: name)
        }
        for (name, value) in requestKeys where name != "endpointSource" {
            if beforeKeys[name] == nil || beforeKeys[name] != value {
                keys[name] = value
            }
        }
        shared.key = keys
        if shared.attributes != nil || request.attributes != nil {
            var attributes = shared.attributes ?? [:]
            let beforeAttributes = before.attributes ?? [:]
            let requestAttributes = request.attributes ?? [:]
            for (name, _) in beforeAttributes where requestAttributes[name] == nil {
                attributes.removeValue(forKey: name)
            }
            for (name, value) in requestAttributes {
                if let previous = beforeAttributes[name] {
                    if !attributeValuesEqual(previous, value) {
                        attributes[name] = value
                    }
                } else {
                    attributes[name] = value
                }
            }
            shared.attributes = attributes
        }
    }

    private static func attributeValuesEqual(_ left: Any, _ right: Any) -> Bool {
        if let left = left as? AnyHashable, let right = right as? AnyHashable {
            return left == right
        }
        if let left = left as? NSObject, let right = right as? NSObject {
            return left.isEqual(right)
        }
        return false
    }

    // Both SwiftPM and CocoaPods ship the release manifest in a Core-only bundle.
    // Bundle.module traps if an application repackages the library without resources.
    static let openApiCoreVersion: String = {
        let name = "AlibabacloudOpenApi_AlibabacloudOpenApi"
        #if os(Linux)
        let roots = [Bundle.main.bundleURL]
        #else
        let framework = Bundle(for: Utils.self)
        var roots = [framework.resourceURL, framework.bundleURL, Bundle.main.resourceURL, Bundle.main.bundleURL].compactMap { $0 }
        if framework.bundleURL.pathExtension == "xctest" {
            roots.append(framework.bundleURL.deletingLastPathComponent())
        }
        #endif
        for root in roots {
            for ext in ["bundle", "resources"] {
                guard let bundle = Bundle(url: root.appendingPathComponent(name + "." + ext)),
                      let url = bundle.url(forResource: "AlibabacloudOpenApi", withExtension: "podspec"),
                      let spec = try? String(contentsOf: url, encoding: .utf8) else { continue }
                return releaseVersion(spec)
            }
        }
        return "u"
    }()

    static func releaseVersion(_ spec: String) -> String {
        let pattern = #"(?m)^\s*spec\.version\s*=\s*["']([0-9]+(?:\.[0-9]+)*(?:[-+][0-9A-Za-z.-]+)?)["']"#
        guard let regex = try? NSRegularExpression(pattern: pattern),
              let match = regex.firstMatch(in: spec, range: NSRange(spec.startIndex..., in: spec)),
              let range = Range(match.range(at: 1), in: spec) else { return "u" }
        return String(spec[range])
    }

    static let acuaPrefix = "acua/0.5.0"

    static let acuaPhase2Prefix = "acua/1.0.0"

    /// Compiler toolchain version used to build the package. Release toolchains
    /// report the same version as the compiler, so this is the actual toolchain.
    static let swiftToolchainVersion: String = {
        #if swift(>=6.3)
        return "6.3"
        #elseif swift(>=6.2)
        return "6.2"
        #elseif swift(>=6.1)
        return "6.1"
        #elseif swift(>=6.0)
        return "6.0"
        #elseif swift(>=5.10)
        return "5.10"
        #elseif swift(>=5.9)
        return "5.9"
        #elseif swift(>=5.8)
        return "5.8"
        #elseif swift(>=5.7)
        return "5.7"
        #elseif swift(>=5.6)
        return "5.6"
        #elseif swift(>=5.5)
        return "5.5"
        #else
        return "unknown"
        #endif
    }()

    /// Official insights fields this SDK can confirm on its own. `d` carries the
    /// real core version without a leading "v". Callers cannot inject entries.
    static func officialUserAgentFields(_ asyncCall: String = "u", _ credentialType: String? = nil, _ providerName: String? = nil, _ credentialPathSnapshot: String? = nil) -> [String: String] {
        return [
            "l": "Swift/" + Utils.swiftToolchainVersion,
            "d": "openapi-core@\(Utils.openApiCoreVersion)",
            "sg": "2",
            "a": Utils.detectedAgents(),
            "ac": asyncCall == "a" ? "y" : (asyncCall.isEmpty ? "u" : asyncCall),
            "cp": Utils.credentialPath(credentialType, providerName, credentialPathSnapshot),
        ]
    }

    /**
     Build the User-Agent value written to the request header.

     When disableSdkUserAgentInsights is true the legacy getUserAgent output is returned: the
     existing SDK default prefix followed by the caller supplied userAgent unchanged.
     Otherwise the SDK keeps the existing prefix and appends the "acua/0.5.0 (k=v;...)" segment
     only when official fields are present, followed by an optional "acuc/0.1 (userAgent)"
     segment when userAgent is non-empty. Actual requests additionally provide endpoint metadata
     and use acua/1.0.0. Caller content is escaped per the User-Agent spec.
     */
    static func getUserAgentValue(_ userAgent: String?, _ disableSdkUserAgentInsights: Bool?, asyncCall: String = "u", credentialType: String? = nil, providerName: String? = nil, credentialPath: String? = nil, endpointSource: String? = nil, productVersion: String? = nil) -> String {
        if let disable = disableSdkUserAgentInsights, disable {
            return TeaUtils.Client.getUserAgent(userAgent) as! String
        }
        var officialFields = Utils.officialUserAgentFields(asyncCall, credentialType, providerName, credentialPath)
        var acuaPrefix = Utils.acuaPrefix
        if endpointSource != nil || productVersion != nil {
            if let source = endpointSource, ["p", "l", "s", "u"].contains(source) {
                officialFields["ep"] = source
            } else {
                officialFields["ep"] = "u"
            }
            if let version = productVersion, !version.isEmpty {
                officialFields["pv"] = version
            }
            acuaPrefix = Utils.acuaPhase2Prefix
        }
        var prefix = TeaUtils.Client.getUserAgent(nil) as! String
        // TeaUtils.getUserAgent(nil) keeps a trailing separator space; strip it so the
        // appended insights segments stay single-space like the legacy caller output
        while prefix.hasSuffix(" ") {
            prefix.removeLast()
        }
        var result: String = prefix
        let fields = formatUserAgentFields(officialFields)
        if !fields.isEmpty {
            result += " " + acuaPrefix + " (" + fields + ")"
        }
        if let caller = userAgent, !caller.isEmpty, Utils.isValidUserAgentText(caller) {
            result += " acuc/0.1 (" + encodeUserAgentCaller(caller) + ")"
        }
        return result
    }

    /// Agent markers shared by every SDK language. The reported value is the
    /// sorted, de-duplicated set of matching codes, or "u" when nothing matched.
    private static let agentRules: [(String, String)] = [
        ("AUGMENT_AGENT", "a"), ("CLAUDECODE", "b"), ("CLAUDE_CODE", "b"),
        ("CURSOR_AGENT", "c"), ("CODEX_SHELL", "d"), ("CODEX_SANDBOX", "d"),
        ("ANTIGRAVITY_AGENT", "e"), ("AMP_CURRENT_THREAD_ID", "f"),
        ("DSH_SHELL", "h"), ("MAVIS_SESSION_TRANSFER_CLIENT", "i"),
        ("GEMINI_CLI", "j"), ("HERMES_AGENT", "k"), ("CLINE_ACTIVE", "l"),
        ("KIMI_AGENT_CLIENT_ID", "m"), ("ALIBABA_CLOUD_OPEN_AGENT", "n"),
        ("OPENCODE", "o"), ("OPENCODE_CLIENT", "o"), ("PI_CODING_AGENT", "p"),
        ("QODER_AGENT", "q"),
        ("QODER_CLI", "r"), ("QODERCN_CLI", "r"), ("QWENPAW_LOG_LEVEL", "s"),
        ("TRAE_BRAND_NAME", "t"), ("KIRO_SESSION_ID", "v"),
        ("WORKBUDDY_APP_NAME", "w"), ("COPILOT_CLI", "x"),
        ("QWENWORK_BASE_URL", "y"), ("QODERWORK_EXECUTION_ENV", "y"),
        ("ZCODE_APP_VERSION", "z"),
    ]

    static func detectedAgents(_ env: [String: String] = ProcessInfo.processInfo.environment) -> String {
        var codes = Set<String>()
        for (name, code) in agentRules {
            if hasAgentValue(env[name]) {
                codes.insert(code)
            }
        }
        if codes.isEmpty {
            return hasAgentValue(env["AGENT"]) ? "g" : "u"
        }
        return codes.sorted().joined(separator: ",")
    }

    private static func hasAgentValue(_ value: String?) -> Bool {
        return value?.unicodeScalars.contains(where: { !$0.properties.isWhitespace }) ?? false
    }

    /// Reads the optional credentialPath stored on a credential snapshot.
    /// Reflection keeps this module compiling against released credential
    /// packages that predate the property; absence degrades cp to the type.
    static func credentialPathSnapshot(_ value: Any?) -> String? {
        guard let value = value else { return nil }
        var mirror: Mirror? = Mirror(reflecting: value)
        while let current = mirror {
            if let child = current.children.first(where: { $0.label == "credentialPath" }),
               let path = child.value as? String {
                return path
            }
            for label in ["some", "credential"] {
                if let child = current.children.first(where: { $0.label == label }),
                   let path = credentialPathSnapshot(child.value) {
                    return path
                }
            }
            mirror = current.superclassMirror
        }
        return nil
    }

    /// Encodes cp. Only an acquisition snapshot path is trusted; provider names
    /// are never encoded. Without a snapshot the value degrades to the actual
    /// auth type so released credential packages keep working.
    private static let credentialPathPattern = try! NSRegularExpression(pattern: #"\A(?:[nu]|(?:[pecsxu],o|[pejsciokhxmu]),(?:(?:oi|[atbdyz])|(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))(?:,(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))*)\z"#)

    static func credentialPath(_ typeName: String?, _ providerName: String?, _ snapshotPath: String? = nil) -> String {
        _ = providerName
        let name = (typeName ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if name == "anonymous" || name == "none" {
            return "n"
        }
        if let path = snapshotPath,
           credentialPathPattern.firstMatch(in: path, range: NSRange(path.startIndex..., in: path)) != nil {
            return path
        }
        switch name {
        case "access_key": return "u,a"
        case "sts": return "u,t"
        case "bearer": return "u,b"
        case "id_token": return "u,d"
        case "ecs_ram_role", "instance", "instance_metadata": return "i,f,t"
        case "ram_role_arn": return "u,r,t"
        case "oidc_role_arn": return "u,w,t"
        case "rsa_key_pair": return "u,q,a"
        case "credentials_uri", "credential_uri": return "h,t"
        case "cloud_sso": return "u,l,t"
        case "oauth": return "u,v,t"
        case "anonymous", "none": return "n"
        default: return "u"
        }
    }

    /// Resolve the credential type reported for the request. Anonymous requests
    /// report "anonymous" (cp=n) unless the caller carried Bearer or zero-trust
    /// id-token material on the request itself.
    static func credentialTypeForAuthType(headers: [String: String], authType: String, credentialType: String?) -> String? {
        if authType != "Anonymous" {
            return credentialType
        }
        for (key, value) in headers {
            if value.isEmpty {
                continue
            }
            let lower = key.lowercased()
            if lower == "x-acs-zero-trust-idtoken" {
                return "id_token"
            }
            if lower == "authorization" && value.lowercased().hasPrefix("bearer ") {
                return "bearer"
            }
        }
        return "anonymous"
    }

    // DSL-declared snapshot contract. Swift keeps its own refresh helpers for
    // header merging, but the generator-visible names resolve to this same
    // implementation so every language exposes one contract.
    static func credentialSnapshotType(_ credentialModel: Any?) -> String {
        guard let credential = credentialModel as? AlibabaCloudCredentials.Credential else { return "" }
        return credential.getType()
    }

    static func credentialModelPath(_ credentialModel: Any?) -> String {
        return Utils.credentialPathSnapshot(credentialModel) ?? ""
    }

    /// The frozen snapshot is already a single Credential object in Swift, so the
    /// snapshot handle is the credential itself.
    static func credentialSnapshot(_ credential: AlibabaCloudCredentials.Client?, _ authType: String) -> AlibabaCloudCredentials.Client? {
        return credential
    }

    static func applyUserAgentForAuthTypeWithSnapshot(_ headers: inout [String: String], _ userAgent: String?, _ disableSdkUserAgentInsights: Bool?, _ asyncCall: String, _ authType: String, _ credentialType: String?, _ credentialPath: String?, endpointSource: String? = nil, productVersion: String? = nil) {
        let resolved = Utils.credentialTypeForAuthType(headers: headers, authType: authType, credentialType: credentialType)
        let keys = headers.keys.filter { $0.lowercased() == "user-agent" }
        var caller = headers["user-agent"]
        for key in keys {
            let value = headers.removeValue(forKey: key)
            if caller == nil || caller?.isEmpty == true {
                caller = value
            }
        }
        if disableSdkUserAgentInsights == true, let caller = caller, !caller.isEmpty {
            headers["user-agent"] = Utils.getUserAgentValue(caller, disableSdkUserAgentInsights, asyncCall: asyncCall)
            return
        }
        let effective = caller.flatMap { !$0.isEmpty && isValidUserAgentText($0) ? $0 : nil } ?? userAgent
        let path = authType == "Anonymous" ? nil : credentialPath
        headers["user-agent"] = Utils.getUserAgentValue(effective, disableSdkUserAgentInsights, asyncCall: asyncCall, credentialType: resolved, providerName: nil, credentialPath: path, endpointSource: endpointSource, productVersion: productVersion)
    }

    private static let userAgentEndpointSourcePattern = try! NSRegularExpression(pattern: #"(acua/1\.0\.0 \((?:[^)]*?;)?)ep=[plsu](?=[;)])"#)

    static func applyUserAgentEndpointSource(_ headers: inout [String: String], _ endpointSource: String) {
        guard ["p", "l", "s", "u"].contains(endpointSource) else { return }
        for key in headers.keys.filter({ $0.lowercased() == "user-agent" }) {
            guard let value = headers[key] else { continue }
            let range = NSRange(value.startIndex..., in: value)
            headers[key] = userAgentEndpointSourcePattern.stringByReplacingMatches(
                in: value, range: range, withTemplate: "$1ep=\(endpointSource)")
        }
    }

    static func getUserAgentValueWithSnapshot(_ userAgent: String?, _ disableSdkUserAgentInsights: Bool?, _ asyncCall: String, _ credentialType: String?, _ credentialPath: String?, endpointSource: String? = nil, productVersion: String? = nil) -> String {
        return Utils.getUserAgentValue(userAgent, disableSdkUserAgentInsights, asyncCall: asyncCall, credentialType: credentialType, providerName: nil, credentialPath: credentialPath, endpointSource: endpointSource, productVersion: productVersion)
    }

    /// Official keys whose values are comma separated lists; the commas are
    /// structural and stay literal while each element is encoded as text.
    private static let userAgentListFields: Set<String> = ["a", "f", "cp"]

    /// Official keys whose values are single enum codes; unrepresentable text is
    /// reported as the unknown code "u".
    private static let userAgentEnumFields: Set<String> = ["sg", "cs", "cm", "ac", "ep"]

    /// Report whether text can be written into a User-Agent segment. Swift strings
    /// are always valid Unicode, so only Unicode control characters can disqualify
    /// the value.
    static func isValidUserAgentText(_ value: String) -> Bool {
        for scalar in value.unicodeScalars {
            if scalar.properties.generalCategory == .control {
                return false
            }
        }
        return true
    }

    /// Encode one official field by type. Returns nil when the text cannot be
    /// reported so the caller can apply the field convention.
    private static func encodeUserAgentOfficialValue(_ key: String, _ value: String) -> String? {
        if userAgentListFields.contains(key) {
            let parts = value.split(separator: ",", omittingEmptySubsequences: false).map(String.init)
            guard parts.allSatisfy(isValidUserAgentText) else {
                return nil
            }
            return parts.map(encodeUserAgentFieldValue).joined(separator: ",")
        }
        guard isValidUserAgentText(value) else {
            return nil
        }
        return encodeUserAgentFieldValue(value)
    }

    static func formatUserAgentFields(_ fields: [String: String]) -> String {
        let keys = fields.keys.sorted()
        var pairs: [String] = []
        for key in keys {
            guard let value = fields[key], !key.isEmpty, !value.isEmpty else {
                continue
            }
            guard let encoded = encodeUserAgentOfficialValue(key, value) else {
                if userAgentEnumFields.contains(key) {
                    pairs.append(key + "=u")
                }
                continue
            }
            pairs.append(key + "=" + encoded)
        }
        return pairs.joined(separator: ";")
    }

    static func encodeUserAgentCaller(_ value: String) -> String {
        var result = ""
        for scalar in value.unicodeScalars {
            switch scalar {
            case "%":
                result += "%25"
            case "(":
                result += "%28"
            case ")":
                result += "%29"
            case "\\":
                result += "%5C"
            default:
                if scalar.value >= 0x20 && scalar.value <= 0x7E {
                    result.unicodeScalars.append(scalar)
                } else {
                    appendPercentBytes(&result, String(scalar))
                }
            }
        }
        return result
    }

    private static func encodeUserAgentFieldValue(_ value: String) -> String {
        var result = ""
        for byte in value.utf8 {
            if isUserAgentFieldLiteral(byte) {
                result.append(Character(Unicode.Scalar(byte)))
            } else {
                result += percentByte(byte)
            }
        }
        return result
    }

    private static func isUserAgentFieldLiteral(_ byte: UInt8) -> Bool {
        if byte >= 0x61 && byte <= 0x7A { return true }
        if byte >= 0x41 && byte <= 0x5A { return true }
        if byte >= 0x30 && byte <= 0x39 { return true }
        switch byte {
        case UInt8(ascii: "."), UInt8(ascii: "_"), UInt8(ascii: "~"), UInt8(ascii: ":"),
             UInt8(ascii: "/"), UInt8(ascii: "+"), UInt8(ascii: "@"), UInt8(ascii: "-"):
            return true
        default:
            return false
        }
    }

    private static func appendPercentBytes(_ result: inout String, _ text: String) {
        for byte in text.utf8 {
            result += percentByte(byte)
        }
    }

    private static func percentByte(_ byte: UInt8) -> String {
        return String(format: "%%%02X", byte)
    }
}
