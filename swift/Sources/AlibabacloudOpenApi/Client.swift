import Foundation
import Tea
import TeaUtils
import AlibabaCloudCredentials
import AlibabaCloudOpenApiUtil
import AlibabacloudGatewaySPI
import DarabonbaXML
import TeaFileForm

open class Client {
    public var _endpoint: String?

    public var _regionId: String?

    public var _protocol: String?

    public var _method: String?

    public var _userAgent: String?

    public var _disableSdkUserAgentInsights: Bool?

    public var _endpointRule: String?

    public var _endpointMap: [String: String]?

    public var _suffix: String?

    public var _endpointSuffix: String?

    public var _readTimeout: Int?

    public var _connectTimeout: Int?

    public var _httpProxy: String?

    public var _httpsProxy: String?

    public var _socks5Proxy: String?

    public var _socks5NetWork: String?

    public var _noProxy: String?

    public var _network: String?

    public var _productId: String?

    public var _maxIdleConns: Int?

    public var _endpointType: String?

    public var _openPlatformEndpoint: String?

    public var _ossPrivateUrl: String?

    public var _credential: AlibabaCloudCredentials.Client?

    public var _signatureVersion: String?

    public var _signatureAlgorithm: String?

    public var _headers: [String: String]?

    public var _spi: AlibabacloudGatewaySPI.Client?

    var _attributeMap: AlibabacloudGatewaySPI.AttributeMap?

    private let _attributeMapLock = NSLock()
    private let configuredEndpoint: String?

    public var _globalParameters: GlobalParameters?

    public var _key: String?

    public var _cert: String?

    public var _ca: String?

    public var _disableHttp2: Bool?

    public var _tlsMinVersion: String?

    public init(_ config: Config) throws {
        if (TeaUtils.Client.isUnset(config)) {
            throw Tea.ReuqestError([
                "code": "ParameterMissing",
                "message": "'config' can not be unset"
            ])
        }
        if (!TeaUtils.Client.empty(config.accessKeyId) && !TeaUtils.Client.empty(config.accessKeySecret)) {
            if (!TeaUtils.Client.empty(config.securityToken)) {
                config.type = "sts"
            }
            else {
                config.type = "access_key"
            }
            var credentialConfig: AlibabaCloudCredentials.Config = AlibabaCloudCredentials.Config([
                "accessKeyId": config.accessKeyId ?? "",
                "type": config.type ?? "",
                "accessKeySecret": config.accessKeySecret ?? ""
            ])
            credentialConfig.securityToken = config.securityToken
            self._credential = try AlibabaCloudCredentials.Client(credentialConfig)
        }
        else if (!TeaUtils.Client.empty(config.bearerToken)) {
            var cc: AlibabaCloudCredentials.Config = AlibabaCloudCredentials.Config([
                "type": "bearer",
                "bearerToken": config.bearerToken ?? ""
            ])
            self._credential = try AlibabaCloudCredentials.Client(cc)
        }
        else if (!TeaUtils.Client.isUnset(config.credential)) {
            self._credential = config.credential
        }
        self.configuredEndpoint = config.endpoint
        self._endpoint = config.endpoint
        self._endpointType = config.endpointType
        self._ossPrivateUrl = config.ossPrivateUrl
        self._network = config.network
        self._suffix = config.suffix
        if TeaUtils.Client.isUnset(config.endpointSuffix) || (config.endpointSuffix ?? "").isEmpty {
            self._endpointSuffix = ProcessInfo.processInfo.environment["ALIBABA_CLOUD_ENDPOINT_SUFFIX"]
        } else {
            self._endpointSuffix = config.endpointSuffix
        }
        self._protocol = config.protocol_
        self._method = config.method
        self._regionId = config.regionId
        self._userAgent = config.userAgent
        self._disableSdkUserAgentInsights = config.disableSdkUserAgentInsights
        self._readTimeout = config.readTimeout
        self._connectTimeout = config.connectTimeout
        self._httpProxy = config.httpProxy
        self._httpsProxy = config.httpsProxy
        self._noProxy = config.noProxy
        self._socks5Proxy = config.socks5Proxy
        self._socks5NetWork = config.socks5NetWork
        self._maxIdleConns = config.maxIdleConns
        self._signatureVersion = config.signatureVersion
        self._signatureAlgorithm = config.signatureAlgorithm
        self._globalParameters = config.globalParameters
        self._key = config.key
        self._cert = config.cert
        self._ca = config.ca
        self._disableHttp2 = config.disableHttp2
        self._tlsMinVersion = config.tlsMinVersion
        self._attributeMap = AlibabacloudGatewaySPI.AttributeMap([:])
        self._attributeMap?.key = [:]
        if type(of: self) == Client.self {
            self._attributeMap?.key?["productVersion"] = "n"
            self._attributeMap?.key?["endpointSource"] = TeaUtils.Client.empty(config.endpoint) ? "u" : "p"
        }
    }

    /// Called by generated product clients after endpoint resolution, before the first request.
    /// Older clients omit this call and keep their existing User-Agent format.
    public static func registerProduct(_ client: Client, version: String) {
        guard type(of: client) != Client.self else { return }
        client._attributeMapLock.lock()
        defer { client._attributeMapLock.unlock() }
        let endpoint = client._endpoint ?? ""
        let source = endpoint.isEmpty ? "u" : (endpoint == client.configuredEndpoint ? "p" : "l")
        var keys = client._attributeMap?.key ?? [:]
        keys["endpointSource"] = source
        keys["productVersion"] = version.isEmpty ? "u" : version
        client._attributeMap?.key = keys
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func doRPCRequest(_ action: String, _ version: String, _ protocol_: String, _ method: String, _ authType: String, _ bodyType: String, _ request: OpenApiRequest, _ runtime: TeaUtils.RuntimeOptions) async throws -> [String: Any] {
        try request.validate()
        try runtime.validate()
        var _runtime: [String: Any] = [
            "timeouted": "retry",
            "key": TeaUtils.Client.defaultString(runtime.key, self._key),
            "cert": TeaUtils.Client.defaultString(runtime.cert, self._cert),
            "ca": TeaUtils.Client.defaultString(runtime.ca, self._ca),
            "readTimeout": TeaUtils.Client.defaultNumber(runtime.readTimeout, self._readTimeout),
            "connectTimeout": TeaUtils.Client.defaultNumber(runtime.connectTimeout, self._connectTimeout),
            "httpProxy": TeaUtils.Client.defaultString(runtime.httpProxy, self._httpProxy),
            "httpsProxy": TeaUtils.Client.defaultString(runtime.httpsProxy, self._httpsProxy),
            "noProxy": TeaUtils.Client.defaultString(runtime.noProxy, self._noProxy),
            "socks5Proxy": TeaUtils.Client.defaultString(runtime.socks5Proxy, self._socks5Proxy),
            "socks5NetWork": TeaUtils.Client.defaultString(runtime.socks5NetWork, self._socks5NetWork),
            "maxIdleConns": TeaUtils.Client.defaultNumber(runtime.maxIdleConns, self._maxIdleConns),
            "retry": [
                "retryable": Client.defaultAny(runtime.autoretry, false),
                "maxAttempts": TeaUtils.Client.defaultNumber(runtime.maxAttempts, 3)
            ],
            "backoff": [
                "policy": TeaUtils.Client.defaultString(runtime.backoffPolicy, "no"),
                "period": TeaUtils.Client.defaultNumber(runtime.backoffPeriod, 1)
            ],
            "ignoreSSL": Client.defaultAny(runtime.ignoreSSL, false),
            "tlsMinVersion": self._tlsMinVersion ?? ""
        ]
        var _lastRequest: Tea.TeaRequest? = nil
        var _lastException: Tea.TeaError? = nil
        var _now: Int32 = Tea.TeaCore.timeNow()
        var _retryTimes: Int32 = 0
        while (Tea.TeaCore.allowRetry(_runtime["retry"], _retryTimes, _now)) {
            if (_retryTimes > 0) {
                var _backoffTime: Int32 = Tea.TeaCore.getBackoffTime(_runtime["backoff"], _retryTimes)
                if (_backoffTime > 0) {
                    try await Tea.TeaCore.sleepAsync(_backoffTime)
                }
            }
            _retryTimes = _retryTimes + 1
            do {
                var _request: Tea.TeaRequest = Tea.TeaRequest()
                _request.protocol_ = TeaUtils.Client.defaultString(self._protocol, protocol_)
                _request.method = method as! String
                _request.pathname = "/"
                var globalQueries: [String: String] = [:]
                var globalHeaders: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(self._globalParameters)) {
                    var globalParams: GlobalParameters = self._globalParameters!
                    if (!TeaUtils.Client.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers ?? [:]
                    }
                }
                var extendsHeaders: [String: String] = [:]
                var extendsQueries: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(runtime.extendsParameters)) {
                    var extendsParameters: TeaUtils.ExtendsParameters = runtime.extendsParameters!
                    if (!TeaUtils.Client.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries ?? [:]
                    }
                }
                _request.query = Tea.TeaConverter.merge([
                    "Action": action as! String,
                    "Format": "json",
                    "Version": version as! String,
                    "Timestamp": AlibabaCloudOpenApiUtil.Client.getTimestamp(),
                    "SignatureNonce": TeaUtils.Client.getNonce()
                ], globalQueries, extendsQueries, request.query ?? [:])
                let hasRpcHeaders: Bool = !TeaUtils.Client.isUnset(self._headers)
                var headers: [String: String] = try getRpcHeaders()
                if (!hasRpcHeaders) {
                    _request.headers = Tea.TeaConverter.merge([
                        "host": try endpointForRequest(request),
                        "x-acs-version": version as! String,
                        "x-acs-action": action as! String,

                    ], globalHeaders, extendsHeaders, request.headers ?? [:])
                }
                else {
                    _request.headers = Tea.TeaConverter.merge([
                        "host": try endpointForRequest(request),
                        "x-acs-version": version as! String,
                        "x-acs-action": action as! String,

                    ], globalHeaders, extendsHeaders, request.headers ?? [:], headers)
                }
                self.refreshAnonymousUserAgent(&_request.headers, authType, request)
                if (!TeaUtils.Client.isUnset(request.body)) {
                    var m: [String: Any] = try TeaUtils.Client.assertAsMap(request.body)
                    var tmp: [String: Any] = TeaUtils.Client.anyifyMapValue(AlibabaCloudOpenApiUtil.Client.query(m))
                    _request.body = Tea.TeaCore.toReadable(TeaUtils.Client.toFormString(tmp))
                    _request.headers["content-type"] = "application/x-www-form-urlencoded";
                }
                var signingCredential: Credential? = nil
                if (!TeaUtils.Client.equalString(authType, "Anonymous")) {
                    if (TeaUtils.Client.isUnset(self._credential)) {
                        throw Tea.ReuqestError([
                            "code": "InvalidCredentials",
                            "message": "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details."
                        ])
                    }
                    signingCredential = try await self.signingCredential()
                    let credentialType: String = signingCredential?.getType() ?? ""
                    if (TeaUtils.Client.equalString(credentialType, "bearer")) {
                        var bearerToken: String = signingCredential?.getBearerToken() ?? ""
                        _request.query["BearerToken"] = bearerToken as! String;
                        _request.query["SignatureType"] = "BEARERTOKEN";
                    }
                    else {
                        var accessKeyId: String = signingCredential?.getAccessKeyId() ?? ""
                        var accessKeySecret: String = signingCredential?.getAccessKeySecret() ?? ""
                        var securityToken: String = signingCredential?.getSecurityToken() ?? ""
                        if (!TeaUtils.Client.empty(securityToken)) {
                            _request.query["SecurityToken"] = securityToken as! String;
                        }
                        _request.query["SignatureMethod"] = "HMAC-SHA1";
                        _request.query["SignatureVersion"] = "1.0";
                        _request.query["AccessKeyId"] = accessKeyId as! String;
                        var t: [String: Any]? = nil
                        if (!TeaUtils.Client.isUnset(request.body)) {
                            t = try TeaUtils.Client.assertAsMap(request.body)
                        }
                        var signedParam: [String: String] = Tea.TeaConverter.merge([:], _request.query, AlibabaCloudOpenApiUtil.Client.query(t))
                        _request.query["Signature"] = AlibabaCloudOpenApiUtil.Client.getRPCSignature(signedParam, _request.method, accessKeySecret);
                    }
                }
                self.applyCredentialSnapshotUserAgent(&_request.headers, authType, signingCredential, request)
                _lastRequest = _request
                var _response: Tea.TeaResponse = try await Tea.TeaCore.doAction(_request, _runtime)
                if (TeaUtils.Client.is4xx(_response.statusCode) || TeaUtils.Client.is5xx(_response.statusCode)) {
                    var _res: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    var err: [String: Any] = try TeaUtils.Client.assertAsMap(_res)
                    var requestId: Any = Client.defaultAny(err["RequestId"], err["requestId"])
                    err["statusCode"] = _response.statusCode
                    throw Tea.ReuqestError([
                        "code": Client.defaultAny(err["Code"], err["code"]),
                        "message": "code: \(_response.statusCode), \(Client.defaultAny(err["Message"], err["message"])) request id: \(requestId)",
                        "data": err,
                        "description": Client.defaultAny(err["Description"], err["description"]),
                        "accessDeniedDetail": Client.defaultAny(err["AccessDeniedDetail"], err["accessDeniedDetail"])
                    ])
                }
                if (TeaUtils.Client.equalString(bodyType, "binary")) {
                    var resp: [String: Any] = [
                        "body": _response.body,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                    return resp as! [String: Any]
                }
                else if (TeaUtils.Client.equalString(bodyType, "byte")) {
                    var byt: [UInt8] = try await TeaUtils.Client.readAsBytes(_response.body)
                    return [
                        "body": byt as! [UInt8],
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(bodyType, "string")) {
                    var str: String = try await TeaUtils.Client.readAsString(_response.body)
                    return [
                        "body": str as! String,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(bodyType, "json")) {
                    var obj: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    var res: [String: Any] = try TeaUtils.Client.assertAsMap(obj)
                    return [
                        "body": res as! [String: Any],
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(bodyType, "array")) {
                    var arr: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    return [
                        "body": arr as! Any,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else {
                    return [
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
            }
            catch {
                if (Tea.TeaCore.isRetryable(error)) {
                    _lastException = error as! Tea.RetryableError
                    continue
                }
                throw error
            }
        }
        throw Tea.UnretryableError(_lastRequest, _lastException)
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func doROARequest(_ action: String, _ version: String, _ protocol_: String, _ method: String, _ authType: String, _ pathname: String, _ bodyType: String, _ request: OpenApiRequest, _ runtime: TeaUtils.RuntimeOptions) async throws -> [String: Any] {
        try request.validate()
        try runtime.validate()
        var _runtime: [String: Any] = [
            "timeouted": "retry",
            "key": TeaUtils.Client.defaultString(runtime.key, self._key),
            "cert": TeaUtils.Client.defaultString(runtime.cert, self._cert),
            "ca": TeaUtils.Client.defaultString(runtime.ca, self._ca),
            "readTimeout": TeaUtils.Client.defaultNumber(runtime.readTimeout, self._readTimeout),
            "connectTimeout": TeaUtils.Client.defaultNumber(runtime.connectTimeout, self._connectTimeout),
            "httpProxy": TeaUtils.Client.defaultString(runtime.httpProxy, self._httpProxy),
            "httpsProxy": TeaUtils.Client.defaultString(runtime.httpsProxy, self._httpsProxy),
            "noProxy": TeaUtils.Client.defaultString(runtime.noProxy, self._noProxy),
            "socks5Proxy": TeaUtils.Client.defaultString(runtime.socks5Proxy, self._socks5Proxy),
            "socks5NetWork": TeaUtils.Client.defaultString(runtime.socks5NetWork, self._socks5NetWork),
            "maxIdleConns": TeaUtils.Client.defaultNumber(runtime.maxIdleConns, self._maxIdleConns),
            "retry": [
                "retryable": Client.defaultAny(runtime.autoretry, false),
                "maxAttempts": TeaUtils.Client.defaultNumber(runtime.maxAttempts, 3)
            ],
            "backoff": [
                "policy": TeaUtils.Client.defaultString(runtime.backoffPolicy, "no"),
                "period": TeaUtils.Client.defaultNumber(runtime.backoffPeriod, 1)
            ],
            "ignoreSSL": Client.defaultAny(runtime.ignoreSSL, false),
            "tlsMinVersion": self._tlsMinVersion ?? ""
        ]
        var _lastRequest: Tea.TeaRequest? = nil
        var _lastException: Tea.TeaError? = nil
        var _now: Int32 = Tea.TeaCore.timeNow()
        var _retryTimes: Int32 = 0
        while (Tea.TeaCore.allowRetry(_runtime["retry"], _retryTimes, _now)) {
            if (_retryTimes > 0) {
                var _backoffTime: Int32 = Tea.TeaCore.getBackoffTime(_runtime["backoff"], _retryTimes)
                if (_backoffTime > 0) {
                    try await Tea.TeaCore.sleepAsync(_backoffTime)
                }
            }
            _retryTimes = _retryTimes + 1
            do {
                var _request: Tea.TeaRequest = Tea.TeaRequest()
                _request.protocol_ = TeaUtils.Client.defaultString(self._protocol, protocol_)
                _request.method = method as! String
                _request.pathname = pathname as! String
                var globalQueries: [String: String] = [:]
                var globalHeaders: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(self._globalParameters)) {
                    var globalParams: GlobalParameters = self._globalParameters!
                    if (!TeaUtils.Client.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers ?? [:]
                    }
                }
                var extendsHeaders: [String: String] = [:]
                var extendsQueries: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(runtime.extendsParameters)) {
                    var extendsParameters: TeaUtils.ExtendsParameters = runtime.extendsParameters!
                    if (!TeaUtils.Client.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries ?? [:]
                    }
                }
                _request.headers = Tea.TeaConverter.merge([
                    "date": TeaUtils.Client.getDateUTCString(),
                    "host": try endpointForRequest(request),
                    "accept": "application/json",
                    "x-acs-signature-nonce": TeaUtils.Client.getNonce(),
                    "x-acs-signature-method": "HMAC-SHA1",
                    "x-acs-signature-version": "1.0",
                    "x-acs-version": version as! String,
                    "x-acs-action": action as! String,

                ], globalHeaders, extendsHeaders, request.headers ?? [:])
                self.refreshAnonymousUserAgent(&_request.headers, authType, request)
                if (!TeaUtils.Client.isUnset(request.body)) {
                    _request.body = Tea.TeaCore.toReadable(TeaUtils.Client.toJSONString(request.body))
                    _request.headers["content-type"] = "application/json; charset=utf-8";
                }
                _request.query = Tea.TeaConverter.merge([:], globalQueries, extendsQueries)
                if (!TeaUtils.Client.isUnset(request.query)) {
                    _request.query = Tea.TeaConverter.merge([:], _request.query, request.query ?? [:])
                }
                var signingCredential: Credential? = nil
                if (!TeaUtils.Client.equalString(authType, "Anonymous")) {
                    if (TeaUtils.Client.isUnset(self._credential)) {
                        throw Tea.ReuqestError([
                            "code": "InvalidCredentials",
                            "message": "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details."
                        ])
                    }
                    signingCredential = try await self.signingCredential()
                    let credentialType: String = signingCredential?.getType() ?? ""
                    if (TeaUtils.Client.equalString(credentialType, "bearer")) {
                        var bearerToken: String = signingCredential?.getBearerToken() ?? ""
                        _request.headers["x-acs-bearer-token"] = bearerToken as! String;
                        _request.headers["x-acs-signature-type"] = "BEARERTOKEN";
                    }
                    else {
                        var accessKeyId: String = signingCredential?.getAccessKeyId() ?? ""
                        var accessKeySecret: String = signingCredential?.getAccessKeySecret() ?? ""
                        var securityToken: String = signingCredential?.getSecurityToken() ?? ""
                        if (!TeaUtils.Client.empty(securityToken)) {
                            _request.headers["x-acs-accesskey-id"] = accessKeyId as! String;
                            _request.headers["x-acs-security-token"] = securityToken as! String;
                        }
                        var stringToSign: String = AlibabaCloudOpenApiUtil.Client.getStringToSign(_request)
                        _request.headers["authorization"] = "acs " + (accessKeyId as! String) + ":" + (AlibabaCloudOpenApiUtil.Client.getROASignature(stringToSign, accessKeySecret));
                    }
                }
                self.applyCredentialSnapshotUserAgent(&_request.headers, authType, signingCredential, request)
                _lastRequest = _request
                var _response: Tea.TeaResponse = try await Tea.TeaCore.doAction(_request, _runtime)
                if (TeaUtils.Client.equalNumber(_response.statusCode, 204)) {
                    return [
                        "headers": _response.headers
                    ]
                }
                if (TeaUtils.Client.is4xx(_response.statusCode) || TeaUtils.Client.is5xx(_response.statusCode)) {
                    var _res: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    var err: [String: Any] = try TeaUtils.Client.assertAsMap(_res)
                    var requestId: Any = Client.defaultAny(err["RequestId"], err["requestId"])
                    requestId = Client.defaultAny(requestId, err["requestid"])
                    err["statusCode"] = _response.statusCode
                    throw Tea.ReuqestError([
                        "code": Client.defaultAny(err["Code"], err["code"]),
                        "message": "code: \(_response.statusCode), \(Client.defaultAny(err["Message"], err["message"])) request id: \(requestId)",
                        "data": err,
                        "description": Client.defaultAny(err["Description"], err["description"]),
                        "accessDeniedDetail": Client.defaultAny(err["AccessDeniedDetail"], err["accessDeniedDetail"])
                    ])
                }
                if (TeaUtils.Client.equalString(bodyType, "binary")) {
                    var resp: [String: Any] = [
                        "body": _response.body,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                    return resp as! [String: Any]
                }
                else if (TeaUtils.Client.equalString(bodyType, "byte")) {
                    var byt: [UInt8] = try await TeaUtils.Client.readAsBytes(_response.body)
                    return [
                        "body": byt as! [UInt8],
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(bodyType, "string")) {
                    var str: String = try await TeaUtils.Client.readAsString(_response.body)
                    return [
                        "body": str as! String,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(bodyType, "json")) {
                    var obj: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    var res: [String: Any] = try TeaUtils.Client.assertAsMap(obj)
                    return [
                        "body": res as! [String: Any],
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(bodyType, "array")) {
                    var arr: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    return [
                        "body": arr as! Any,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else {
                    return [
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
            }
            catch {
                if (Tea.TeaCore.isRetryable(error)) {
                    _lastException = error as! Tea.RetryableError
                    continue
                }
                throw error
            }
        }
        throw Tea.UnretryableError(_lastRequest, _lastException)
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func doROARequestWithForm(_ action: String, _ version: String, _ protocol_: String, _ method: String, _ authType: String, _ pathname: String, _ bodyType: String, _ request: OpenApiRequest, _ runtime: TeaUtils.RuntimeOptions) async throws -> [String: Any] {
        try request.validate()
        try runtime.validate()
        var _runtime: [String: Any] = [
            "timeouted": "retry",
            "key": TeaUtils.Client.defaultString(runtime.key, self._key),
            "cert": TeaUtils.Client.defaultString(runtime.cert, self._cert),
            "ca": TeaUtils.Client.defaultString(runtime.ca, self._ca),
            "readTimeout": TeaUtils.Client.defaultNumber(runtime.readTimeout, self._readTimeout),
            "connectTimeout": TeaUtils.Client.defaultNumber(runtime.connectTimeout, self._connectTimeout),
            "httpProxy": TeaUtils.Client.defaultString(runtime.httpProxy, self._httpProxy),
            "httpsProxy": TeaUtils.Client.defaultString(runtime.httpsProxy, self._httpsProxy),
            "noProxy": TeaUtils.Client.defaultString(runtime.noProxy, self._noProxy),
            "socks5Proxy": TeaUtils.Client.defaultString(runtime.socks5Proxy, self._socks5Proxy),
            "socks5NetWork": TeaUtils.Client.defaultString(runtime.socks5NetWork, self._socks5NetWork),
            "maxIdleConns": TeaUtils.Client.defaultNumber(runtime.maxIdleConns, self._maxIdleConns),
            "retry": [
                "retryable": Client.defaultAny(runtime.autoretry, false),
                "maxAttempts": TeaUtils.Client.defaultNumber(runtime.maxAttempts, 3)
            ],
            "backoff": [
                "policy": TeaUtils.Client.defaultString(runtime.backoffPolicy, "no"),
                "period": TeaUtils.Client.defaultNumber(runtime.backoffPeriod, 1)
            ],
            "ignoreSSL": Client.defaultAny(runtime.ignoreSSL, false),
            "tlsMinVersion": self._tlsMinVersion ?? ""
        ]
        var _lastRequest: Tea.TeaRequest? = nil
        var _lastException: Tea.TeaError? = nil
        var _now: Int32 = Tea.TeaCore.timeNow()
        var _retryTimes: Int32 = 0
        while (Tea.TeaCore.allowRetry(_runtime["retry"], _retryTimes, _now)) {
            if (_retryTimes > 0) {
                var _backoffTime: Int32 = Tea.TeaCore.getBackoffTime(_runtime["backoff"], _retryTimes)
                if (_backoffTime > 0) {
                    try await Tea.TeaCore.sleepAsync(_backoffTime)
                }
            }
            _retryTimes = _retryTimes + 1
            do {
                var _request: Tea.TeaRequest = Tea.TeaRequest()
                _request.protocol_ = TeaUtils.Client.defaultString(self._protocol, protocol_)
                _request.method = method as! String
                _request.pathname = pathname as! String
                var globalQueries: [String: String] = [:]
                var globalHeaders: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(self._globalParameters)) {
                    var globalParams: GlobalParameters = self._globalParameters!
                    if (!TeaUtils.Client.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers ?? [:]
                    }
                }
                var extendsHeaders: [String: String] = [:]
                var extendsQueries: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(runtime.extendsParameters)) {
                    var extendsParameters: TeaUtils.ExtendsParameters = runtime.extendsParameters!
                    if (!TeaUtils.Client.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries ?? [:]
                    }
                }
                _request.headers = Tea.TeaConverter.merge([
                    "date": TeaUtils.Client.getDateUTCString(),
                    "host": try endpointForRequest(request),
                    "accept": "application/json",
                    "x-acs-signature-nonce": TeaUtils.Client.getNonce(),
                    "x-acs-signature-method": "HMAC-SHA1",
                    "x-acs-signature-version": "1.0",
                    "x-acs-version": version as! String,
                    "x-acs-action": action as! String,

                ], globalHeaders, extendsHeaders, request.headers ?? [:])
                self.refreshAnonymousUserAgent(&_request.headers, authType, request)
                if (!TeaUtils.Client.isUnset(request.body)) {
                    var m: [String: Any] = try TeaUtils.Client.assertAsMap(request.body)
                    _request.body = Tea.TeaCore.toReadable(AlibabaCloudOpenApiUtil.Client.toForm(m))
                    _request.headers["content-type"] = "application/x-www-form-urlencoded";
                }
                _request.query = Tea.TeaConverter.merge([:], globalQueries, extendsQueries)
                if (!TeaUtils.Client.isUnset(request.query)) {
                    _request.query = Tea.TeaConverter.merge([:], _request.query, request.query ?? [:])
                }
                var signingCredential: Credential? = nil
                if (!TeaUtils.Client.equalString(authType, "Anonymous")) {
                    if (TeaUtils.Client.isUnset(self._credential)) {
                        throw Tea.ReuqestError([
                            "code": "InvalidCredentials",
                            "message": "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details."
                        ])
                    }
                    signingCredential = try await self.signingCredential()
                    let credentialType: String = signingCredential?.getType() ?? ""
                    if (TeaUtils.Client.equalString(credentialType, "bearer")) {
                        var bearerToken: String = signingCredential?.getBearerToken() ?? ""
                        _request.headers["x-acs-bearer-token"] = bearerToken as! String;
                        _request.headers["x-acs-signature-type"] = "BEARERTOKEN";
                    }
                    else {
                        var accessKeyId: String = signingCredential?.getAccessKeyId() ?? ""
                        var accessKeySecret: String = signingCredential?.getAccessKeySecret() ?? ""
                        var securityToken: String = signingCredential?.getSecurityToken() ?? ""
                        if (!TeaUtils.Client.empty(securityToken)) {
                            _request.headers["x-acs-accesskey-id"] = accessKeyId as! String;
                            _request.headers["x-acs-security-token"] = securityToken as! String;
                        }
                        var stringToSign: String = AlibabaCloudOpenApiUtil.Client.getStringToSign(_request)
                        _request.headers["authorization"] = "acs " + (accessKeyId as! String) + ":" + (AlibabaCloudOpenApiUtil.Client.getROASignature(stringToSign, accessKeySecret));
                    }
                }
                self.applyCredentialSnapshotUserAgent(&_request.headers, authType, signingCredential, request)
                _lastRequest = _request
                var _response: Tea.TeaResponse = try await Tea.TeaCore.doAction(_request, _runtime)
                if (TeaUtils.Client.equalNumber(_response.statusCode, 204)) {
                    return [
                        "headers": _response.headers
                    ]
                }
                if (TeaUtils.Client.is4xx(_response.statusCode) || TeaUtils.Client.is5xx(_response.statusCode)) {
                    var _res: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    var err: [String: Any] = try TeaUtils.Client.assertAsMap(_res)
                    err["statusCode"] = _response.statusCode
                    throw Tea.ReuqestError([
                        "code": Client.defaultAny(err["Code"], err["code"]),
                        "message": "code: \(_response.statusCode), \(Client.defaultAny(err["Message"], err["message"])) request id: \(Client.defaultAny(err["RequestId"], err["requestId"]))",
                        "data": err,
                        "description": Client.defaultAny(err["Description"], err["description"]),
                        "accessDeniedDetail": Client.defaultAny(err["AccessDeniedDetail"], err["accessDeniedDetail"])
                    ])
                }
                if (TeaUtils.Client.equalString(bodyType, "binary")) {
                    var resp: [String: Any] = [
                        "body": _response.body,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                    return resp as! [String: Any]
                }
                else if (TeaUtils.Client.equalString(bodyType, "byte")) {
                    var byt: [UInt8] = try await TeaUtils.Client.readAsBytes(_response.body)
                    return [
                        "body": byt as! [UInt8],
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(bodyType, "string")) {
                    var str: String = try await TeaUtils.Client.readAsString(_response.body)
                    return [
                        "body": str as! String,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(bodyType, "json")) {
                    var obj: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    var res: [String: Any] = try TeaUtils.Client.assertAsMap(obj)
                    return [
                        "body": res as! [String: Any],
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(bodyType, "array")) {
                    var arr: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    return [
                        "body": arr as! Any,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else {
                    return [
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
            }
            catch {
                if (Tea.TeaCore.isRetryable(error)) {
                    _lastException = error as! Tea.RetryableError
                    continue
                }
                throw error
            }
        }
        throw Tea.UnretryableError(_lastRequest, _lastException)
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func doRequest(_ params: Params, _ request: OpenApiRequest, _ runtime: TeaUtils.RuntimeOptions) async throws -> [String: Any] {
        try params.validate()
        try request.validate()
        try runtime.validate()
        var _runtime: [String: Any] = [
            "timeouted": "retry",
            "key": TeaUtils.Client.defaultString(runtime.key, self._key),
            "cert": TeaUtils.Client.defaultString(runtime.cert, self._cert),
            "ca": TeaUtils.Client.defaultString(runtime.ca, self._ca),
            "readTimeout": TeaUtils.Client.defaultNumber(runtime.readTimeout, self._readTimeout),
            "connectTimeout": TeaUtils.Client.defaultNumber(runtime.connectTimeout, self._connectTimeout),
            "httpProxy": TeaUtils.Client.defaultString(runtime.httpProxy, self._httpProxy),
            "httpsProxy": TeaUtils.Client.defaultString(runtime.httpsProxy, self._httpsProxy),
            "noProxy": TeaUtils.Client.defaultString(runtime.noProxy, self._noProxy),
            "socks5Proxy": TeaUtils.Client.defaultString(runtime.socks5Proxy, self._socks5Proxy),
            "socks5NetWork": TeaUtils.Client.defaultString(runtime.socks5NetWork, self._socks5NetWork),
            "maxIdleConns": TeaUtils.Client.defaultNumber(runtime.maxIdleConns, self._maxIdleConns),
            "retry": [
                "retryable": Client.defaultAny(runtime.autoretry, false),
                "maxAttempts": TeaUtils.Client.defaultNumber(runtime.maxAttempts, 3)
            ],
            "backoff": [
                "policy": TeaUtils.Client.defaultString(runtime.backoffPolicy, "no"),
                "period": TeaUtils.Client.defaultNumber(runtime.backoffPeriod, 1)
            ],
            "ignoreSSL": Client.defaultAny(runtime.ignoreSSL, false),
            "tlsMinVersion": self._tlsMinVersion ?? ""
        ]
        var _lastRequest: Tea.TeaRequest? = nil
        var _lastException: Tea.TeaError? = nil
        var _now: Int32 = Tea.TeaCore.timeNow()
        var _retryTimes: Int32 = 0
        while (Tea.TeaCore.allowRetry(_runtime["retry"], _retryTimes, _now)) {
            if (_retryTimes > 0) {
                var _backoffTime: Int32 = Tea.TeaCore.getBackoffTime(_runtime["backoff"], _retryTimes)
                if (_backoffTime > 0) {
                    try await Tea.TeaCore.sleepAsync(_backoffTime)
                }
            }
            _retryTimes = _retryTimes + 1
            do {
                var _request: Tea.TeaRequest = Tea.TeaRequest()
                _request.protocol_ = TeaUtils.Client.defaultString(self._protocol, params.protocol_)
                _request.method = params.method ?? ""
                _request.pathname = params.pathname ?? ""
                var globalQueries: [String: String] = [:]
                var globalHeaders: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(self._globalParameters)) {
                    var globalParams: GlobalParameters = self._globalParameters!
                    if (!TeaUtils.Client.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers ?? [:]
                    }
                }
                var extendsHeaders: [String: String] = [:]
                var extendsQueries: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(runtime.extendsParameters)) {
                    var extendsParameters: TeaUtils.ExtendsParameters = runtime.extendsParameters!
                    if (!TeaUtils.Client.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries ?? [:]
                    }
                }
                _request.query = Tea.TeaConverter.merge([:], globalQueries, extendsQueries, request.query ?? [:])
                _request.headers = Tea.TeaConverter.merge([
                    "host": try endpointForRequest(request),
                    "x-acs-version": params.version ?? "",
                    "x-acs-action": params.action ?? "",

                    "x-acs-date": AlibabaCloudOpenApiUtil.Client.getTimestamp(),
                    "x-acs-signature-nonce": TeaUtils.Client.getNonce(),
                    "accept": "application/json"
                ], globalHeaders, extendsHeaders, request.headers ?? [:])
                if (TeaUtils.Client.equalString(params.style, "RPC")) {
                    var headers: [String: String] = try getRpcHeaders()
                    if (!TeaUtils.Client.isUnset(headers)) {
                        _request.headers = Tea.TeaConverter.merge([:], _request.headers, headers)
                    }
                }
                let requestAuthType: String = params.authType ?? ""
                self.refreshAnonymousUserAgent(&_request.headers, requestAuthType, request)
                var signatureAlgorithm: String = TeaUtils.Client.defaultString(self._signatureAlgorithm, "ACS3-HMAC-SHA256")
                var hashedRequestPayload: String = AlibabaCloudOpenApiUtil.Client.hexEncode(AlibabaCloudOpenApiUtil.Client.hash(TeaUtils.Client.toBytes(""), signatureAlgorithm))
                if (!TeaUtils.Client.isUnset(request.stream)) {
                    var tmp: [UInt8] = try await TeaUtils.Client.readAsBytes(request.stream)
                    hashedRequestPayload = AlibabaCloudOpenApiUtil.Client.hexEncode(AlibabaCloudOpenApiUtil.Client.hash(tmp, signatureAlgorithm))
                    _request.body = Tea.TeaCore.toReadable(tmp as! [UInt8])
                    _request.headers["content-type"] = "application/octet-stream";
                }
                else {
                    if (!TeaUtils.Client.isUnset(request.body)) {
                        if (TeaUtils.Client.equalString(params.reqBodyType, "byte")) {
                            var byteObj: [UInt8] = try TeaUtils.Client.assertAsBytes(request.body)
                            hashedRequestPayload = AlibabaCloudOpenApiUtil.Client.hexEncode(AlibabaCloudOpenApiUtil.Client.hash(byteObj, signatureAlgorithm))
                            _request.body = Tea.TeaCore.toReadable(byteObj as! [UInt8])
                        }
                        else if (TeaUtils.Client.equalString(params.reqBodyType, "json")) {
                            var jsonObj: String = TeaUtils.Client.toJSONString(request.body)
                            hashedRequestPayload = AlibabaCloudOpenApiUtil.Client.hexEncode(AlibabaCloudOpenApiUtil.Client.hash(TeaUtils.Client.toBytes(jsonObj), signatureAlgorithm))
                            _request.body = Tea.TeaCore.toReadable(jsonObj as! String)
                            _request.headers["content-type"] = "application/json; charset=utf-8";
                        }
                        else {
                            var m: [String: Any] = try TeaUtils.Client.assertAsMap(request.body)
                            var formObj: String = AlibabaCloudOpenApiUtil.Client.toForm(m)
                            hashedRequestPayload = AlibabaCloudOpenApiUtil.Client.hexEncode(AlibabaCloudOpenApiUtil.Client.hash(TeaUtils.Client.toBytes(formObj), signatureAlgorithm))
                            _request.body = Tea.TeaCore.toReadable(formObj as! String)
                            _request.headers["content-type"] = "application/x-www-form-urlencoded";
                        }
                    }
                }
                _request.headers["x-acs-content-sha256"] = hashedRequestPayload as! String;
                var signingCredential: Credential? = nil
                if (!TeaUtils.Client.equalString(params.authType, "Anonymous")) {
                    if (TeaUtils.Client.isUnset(self._credential)) {
                        throw Tea.ReuqestError([
                            "code": "InvalidCredentials",
                            "message": "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details."
                        ])
                    }
                    signingCredential = try await self.signingCredential()
                    let credentialType: String = signingCredential?.getType() ?? ""
                    if (TeaUtils.Client.equalString(credentialType, "bearer")) {
                        var bearerToken: String = signingCredential?.getBearerToken() ?? ""
                        _request.headers["x-acs-bearer-token"] = bearerToken as! String;
                        if (TeaUtils.Client.equalString(params.style, "RPC")) {
                            _request.query["SignatureType"] = "BEARERTOKEN";
                        }
                        else {
                            _request.headers["x-acs-signature-type"] = "BEARERTOKEN";
                        }
                    }
                    else {
                        var accessKeyId: String = signingCredential?.getAccessKeyId() ?? ""
                        var accessKeySecret: String = signingCredential?.getAccessKeySecret() ?? ""
                        var securityToken: String = signingCredential?.getSecurityToken() ?? ""
                        if (!TeaUtils.Client.empty(securityToken)) {
                            _request.headers["x-acs-accesskey-id"] = accessKeyId as! String;
                            _request.headers["x-acs-security-token"] = securityToken as! String;
                        }
                        _request.headers["Authorization"] = AlibabaCloudOpenApiUtil.Client.getAuthorization(_request, signatureAlgorithm, hashedRequestPayload, accessKeyId, accessKeySecret);
                    }
                }
                self.applyCredentialSnapshotUserAgent(&_request.headers, requestAuthType, signingCredential, request)
                _lastRequest = _request
                var _response: Tea.TeaResponse = try await Tea.TeaCore.doAction(_request, _runtime)
                if (TeaUtils.Client.is4xx(_response.statusCode) || TeaUtils.Client.is5xx(_response.statusCode)) {
                    var err: [String: Any] = [:]
                    var contentType: String = _response.headers["content-type"] ?? _response.headers["Content-Type"] ?? ""
                    if (contentType.contains("xml")) {
                        var _str: String = try await TeaUtils.Client.readAsString(_response.body)
                        var respMap: [String: Any] = DarabonbaXML.Client.parseXml(_str, nil)
                        err = try TeaUtils.Client.assertAsMap(respMap["Error"])
                    }
                    else {
                        var _res: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                        err = try TeaUtils.Client.assertAsMap(_res)
                    }
                    err["statusCode"] = _response.statusCode
                    throw Tea.ReuqestError([
                        "code": Client.defaultAny(err["Code"], err["code"]),
                        "message": "code: \(_response.statusCode), \(Client.defaultAny(err["Message"], err["message"])) request id: \(Client.defaultAny(err["RequestId"], err["requestId"]))",
                        "data": err,
                        "description": Client.defaultAny(err["Description"], err["description"]),
                        "accessDeniedDetail": Client.defaultAny(err["AccessDeniedDetail"], err["accessDeniedDetail"])
                    ])
                }
                if (TeaUtils.Client.equalString(params.bodyType, "binary")) {
                    var resp: [String: Any] = [
                        "body": _response.body,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                    return resp as! [String: Any]
                }
                else if (TeaUtils.Client.equalString(params.bodyType, "byte")) {
                    var byt: [UInt8] = try await TeaUtils.Client.readAsBytes(_response.body)
                    return [
                        "body": byt as! [UInt8],
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(params.bodyType, "string")) {
                    var str: String = try await TeaUtils.Client.readAsString(_response.body)
                    return [
                        "body": str as! String,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(params.bodyType, "json")) {
                    var obj: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    var res: [String: Any] = try TeaUtils.Client.assertAsMap(obj)
                    return [
                        "body": res as! [String: Any],
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else if (TeaUtils.Client.equalString(params.bodyType, "array")) {
                    var arr: Any = try await TeaUtils.Client.readAsJSON(_response.body)
                    return [
                        "body": arr as! Any,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
                else {
                    var anything: String = try await TeaUtils.Client.readAsString(_response.body)
                    return [
                        "body": anything as! String,
                        "headers": _response.headers,
                        "statusCode": _response.statusCode
                    ]
                }
            }
            catch {
                if (Tea.TeaCore.isRetryable(error)) {
                    _lastException = error as! Tea.RetryableError
                    continue
                }
                throw error
            }
        }
        throw Tea.UnretryableError(_lastRequest, _lastException)
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func execute(_ params: Params, _ request: OpenApiRequest, _ runtime: TeaUtils.RuntimeOptions) async throws -> [String: Any] {
        try params.validate()
        try request.validate()
        try runtime.validate()
        var _runtime: [String: Any] = [
            "timeouted": "retry",
            "key": TeaUtils.Client.defaultString(runtime.key, self._key),
            "cert": TeaUtils.Client.defaultString(runtime.cert, self._cert),
            "ca": TeaUtils.Client.defaultString(runtime.ca, self._ca),
            "readTimeout": TeaUtils.Client.defaultNumber(runtime.readTimeout, self._readTimeout),
            "connectTimeout": TeaUtils.Client.defaultNumber(runtime.connectTimeout, self._connectTimeout),
            "httpProxy": TeaUtils.Client.defaultString(runtime.httpProxy, self._httpProxy),
            "httpsProxy": TeaUtils.Client.defaultString(runtime.httpsProxy, self._httpsProxy),
            "noProxy": TeaUtils.Client.defaultString(runtime.noProxy, self._noProxy),
            "socks5Proxy": TeaUtils.Client.defaultString(runtime.socks5Proxy, self._socks5Proxy),
            "socks5NetWork": TeaUtils.Client.defaultString(runtime.socks5NetWork, self._socks5NetWork),
            "maxIdleConns": TeaUtils.Client.defaultNumber(runtime.maxIdleConns, self._maxIdleConns),
            "retry": [
                "retryable": Client.defaultAny(runtime.autoretry, false),
                "maxAttempts": TeaUtils.Client.defaultNumber(runtime.maxAttempts, 3)
            ],
            "backoff": [
                "policy": TeaUtils.Client.defaultString(runtime.backoffPolicy, "no"),
                "period": TeaUtils.Client.defaultNumber(runtime.backoffPeriod, 1)
            ],
            "ignoreSSL": Client.defaultAny(runtime.ignoreSSL, false),
            "disableHttp2": Client.defaultAny(self._disableHttp2, false),
            "tlsMinVersion": self._tlsMinVersion ?? ""
        ]
        var _lastRequest: Tea.TeaRequest? = nil
        var _lastException: Tea.TeaError? = nil
        var _now: Int32 = Tea.TeaCore.timeNow()
        var _retryTimes: Int32 = 0
        while (Tea.TeaCore.allowRetry(_runtime["retry"], _retryTimes, _now)) {
            if (_retryTimes > 0) {
                var _backoffTime: Int32 = Tea.TeaCore.getBackoffTime(_runtime["backoff"], _retryTimes)
                if (_backoffTime > 0) {
                    try await Tea.TeaCore.sleepAsync(_backoffTime)
                }
            }
            _retryTimes = _retryTimes + 1
            do {
                var _request: Tea.TeaRequest = Tea.TeaRequest()
                var headers: [String: String] = try getRpcHeaders()
                var globalQueries: [String: String] = [:]
                var globalHeaders: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(self._globalParameters)) {
                    var globalParams: GlobalParameters = self._globalParameters!
                    if (!TeaUtils.Client.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers ?? [:]
                    }
                }
                var extendsHeaders: [String: String] = [:]
                var extendsQueries: [String: String] = [:]
                if (!TeaUtils.Client.isUnset(runtime.extendsParameters)) {
                    var extendsParameters: TeaUtils.ExtendsParameters = runtime.extendsParameters!
                    if (!TeaUtils.Client.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers ?? [:]
                    }
                    if (!TeaUtils.Client.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries ?? [:]
                    }
                }
                let spiSigning = try await self.spiSigningContext(params.authType)
                let requestContext = AlibabacloudGatewaySPI.InterceptorContext.Request()
                requestContext.headers = Tea.TeaConverter.merge([:], globalHeaders, extendsHeaders, request.headers ?? [:], headers)
                requestContext.query = Tea.TeaConverter.merge([:], globalQueries, extendsQueries, request.query ?? [:])
                requestContext.body = request.body
                requestContext.stream = request.stream
                requestContext.hostMap = request.hostMap ?? [:]
                requestContext.pathname = params.pathname ?? ""
                requestContext.productId = self._productId ?? ""
                requestContext.action = params.action ?? ""
                requestContext.version = params.version ?? ""
                requestContext.protocol_ = TeaUtils.Client.defaultString(self._protocol, params.protocol_)
                requestContext.method = TeaUtils.Client.defaultString(self._method, params.method)
                requestContext.authType = params.authType ?? ""
                requestContext.bodyType = params.bodyType ?? ""
                requestContext.reqBodyType = params.reqBodyType ?? ""
                requestContext.style = params.style ?? ""
                requestContext.credential = spiSigning.credential
                requestContext.signatureVersion = self._signatureVersion ?? ""
                requestContext.signatureAlgorithm = self._signatureAlgorithm ?? ""
                let originalGatewayHeaders = requestContext.headers ?? [:]
                var gatewayHeaders = originalGatewayHeaders
                let initialMetadata = self.userAgentMetadata(request)
                Utils.applyUserAgentForAuthTypeWithSnapshot(&gatewayHeaders, self._userAgent,
                    self._disableSdkUserAgentInsights, "a", params.authType ?? "",
                    spiSigning.type, spiSigning.path, endpointSource: initialMetadata.endpointSource,
                    productVersion: initialMetadata.productVersion)
                requestContext.userAgent = gatewayHeaders["user-agent"]
                requestContext.headers = gatewayHeaders
                let sdkUserAgentSnapshot = requestContext.userAgent
                let requestEndpoint = try endpointForRequest(request)
                var configurationContext: AlibabacloudGatewaySPI.InterceptorContext.Configuration = AlibabacloudGatewaySPI.InterceptorContext.Configuration([
                    "regionId": self._regionId ?? "",
                    "endpoint": requestEndpoint,
                    "endpointRule": self._endpointRule ?? "",
                    "endpointMap": self._endpointMap ?? [:],
                    "endpointType": self._endpointType ?? "",
                    "network": self._network ?? "",
                    "suffix": self._suffix ?? ""
                ])
                let interceptorContext = AlibabacloudGatewaySPI.InterceptorContext()
                interceptorContext.request = requestContext
                interceptorContext.configuration = configurationContext
                self._attributeMapLock.lock()
                if self._attributeMap == nil {
                    self._attributeMap = AlibabacloudGatewaySPI.AttributeMap([:])
                }
                let sharedAttributeMap = self._attributeMap!
                let originalAttributeMap = Client.copyAttributeMap(sharedAttributeMap)
                var attributeMap: AlibabacloudGatewaySPI.AttributeMap = attributeMapWithEndpointSuffix(Client.copyAttributeMap(sharedAttributeMap))
                let beforeAttributeMap = attributeMapWithEndpointSuffix(Client.copyAttributeMap(originalAttributeMap))
                self._attributeMapLock.unlock()
                attributeMap.key?.removeValue(forKey: "endpointSource")
                defer {
                    self.mergeAttributeMap(sharedAttributeMap, beforeAttributeMap, attributeMap)
                }
                if let localGateway = self._spi as? LocalHTTPGateway {
                    try await localGateway.prepare(interceptorContext)
                    let prepared = interceptorContext.request
                    _request.protocol_ = "HTTP"
                    _request.method = TeaUtils.Client.defaultString(self._method, params.method)
                    if _request.method.isEmpty {
                        _request.method = "POST"
                    }
                    _request.pathname = params.pathname ?? "/"
                    _request.query = prepared?.query ?? requestContext.query ?? [:]
                    if let body = request.body {
                        _request.body = Tea.TeaCore.toReadable(TeaUtils.Client.toJSONString(body))
                    } else {
                        _request.body = Tea.TeaCore.toReadable("{}")
                    }
                    var headers: [String: String] = prepared?.headers ?? requestContext.headers ?? [:]
                    if let userAgent = prepared?.userAgent, (headers["user-agent"] ?? "").isEmpty {
                        headers["user-agent"] = userAgent
                    }
                    headers["host"] = try endpointForRequest(request)
                    _request.headers = headers
                    _lastRequest = _request
                    var _response: Tea.TeaResponse = try await Tea.TeaCore.doAction(_request, _runtime)
                    var responseContext: AlibabacloudGatewaySPI.InterceptorContext.Response = AlibabacloudGatewaySPI.InterceptorContext.Response([
                        "statusCode": _response.statusCode,
                        "headers": _response.headers,
                        "body": _response.body
                    ])
                    interceptorContext.response = responseContext
                    try await localGateway.finish(interceptorContext as! AlibabacloudGatewaySPI.InterceptorContext)
                    var resultBody: Any = interceptorContext.response?.deserializedBody ?? ["ok": true]
                    if let respBody = _response.body {
                        do {
                            resultBody = try await TeaUtils.Client.readAsJSON(respBody)
                        } catch {
                            resultBody = ["ok": true]
                        }
                    }
                    return [
                        "headers": _response.headers,
                        "statusCode": _response.statusCode,
                        "body": resultBody
                    ]
                }
                try await self._spi!.modifyConfiguration(interceptorContext as! AlibabacloudGatewaySPI.InterceptorContext, attributeMap as! AlibabacloudGatewaySPI.AttributeMap)
                var finalMetadata = initialMetadata
                let hasPhase2Metadata = finalMetadata.endpointSource != nil || finalMetadata.productVersion != nil
                let hasSpiSource = attributeMap.key?.keys.contains("endpointSource") == true
                let spiSource = attributeMap.key?["endpointSource"]
                if hasPhase2Metadata && !Client.endpointAuthorityEqual(interceptorContext.configuration?.endpoint, requestEndpoint) {
                    let locallyResolved = finalMetadata.endpointSource == "l" && (self._endpoint ?? "").isEmpty &&
                        ((self._productId ?? "").isEmpty == false || (self._endpointRule ?? "").isEmpty == false || (self._endpointMap?.isEmpty == false))
                    finalMetadata.endpointSource = ["p", "l", "s", "u"].contains(spiSource ?? "") ? spiSource : (locallyResolved ? "l" : "u")
                } else if hasPhase2Metadata && hasSpiSource && request.endpointOverride?.isEmpty != false {
                    finalMetadata.endpointSource = ["p", "l", "s", "u"].contains(spiSource ?? "") ? spiSource : "u"
                }
                let preparedUserAgent = sdkUserAgentSnapshot
                var configuredHeaders = interceptorContext.request?.headers ?? gatewayHeaders
                let configuredHeaderUserAgent = configuredHeaders.first(where: { $0.key.lowercased() == "user-agent" })?.value
                var sdkUserAgentOwned = false
                var configuredUserAgent: String? = configuredHeaderUserAgent
                if configuredHeaderUserAgent == nil {
                    if let propertyUserAgent = interceptorContext.request?.userAgent, propertyUserAgent != preparedUserAgent {
                        configuredUserAgent = propertyUserAgent
                    } else {
                        Utils.applyUserAgentForAuthTypeWithSnapshot(&configuredHeaders, self._userAgent,
                            self._disableSdkUserAgentInsights, "a", params.authType ?? "",
                            spiSigning.type, spiSigning.path, endpointSource: finalMetadata.endpointSource,
                            productVersion: finalMetadata.productVersion)
                        configuredUserAgent = configuredHeaders.first(where: { $0.key.lowercased() == "user-agent" })?.value
                        sdkUserAgentOwned = self._disableSdkUserAgentInsights != true
                    }
                } else if self._disableSdkUserAgentInsights != true && Client.userAgentMatchesSnapshot(configuredHeaders, preparedUserAgent) {
                    Utils.applyUserAgentEndpointSource(&configuredHeaders, finalMetadata.endpointSource ?? "u")
                    configuredUserAgent = configuredHeaders.first(where: { $0.key.lowercased() == "user-agent" })?.value
                    sdkUserAgentOwned = self._disableSdkUserAgentInsights != true
                }
                interceptorContext.request?.headers = configuredHeaders
                if configuredHeaderUserAgent == nil || interceptorContext.request?.userAgent == preparedUserAgent {
                    interceptorContext.request?.userAgent = configuredUserAgent
                }
                let configuredEndpoint = interceptorContext.configuration?.endpoint
                try await self._spi!.modifyRequest(interceptorContext as! AlibabacloudGatewaySPI.InterceptorContext, attributeMap as! AlibabacloudGatewaySPI.AttributeMap)
                let finalHeaders = interceptorContext.request?.headers ?? [:]
                let finalHost = finalHeaders["host"]
                if sdkUserAgentOwned, let finalHost = finalHost,
                    !Client.endpointAuthorityEqual(finalHost, configuredEndpoint),
                    Client.userAgentMatchesSnapshot(finalHeaders, configuredUserAgent) {
                    var correctedHeaders = interceptorContext.request?.headers ?? [:]
                    Utils.applyUserAgentEndpointSource(&correctedHeaders, "u")
                    interceptorContext.request?.headers = correctedHeaders
                    if interceptorContext.request?.userAgent == configuredUserAgent {
                        interceptorContext.request?.userAgent = correctedHeaders.first(where: { $0.key.lowercased() == "user-agent" })?.value
                    }
                }
                _request.protocol_ = interceptorContext.request!.protocol_ ?? ""
                _request.method = interceptorContext.request!.method ?? ""
                _request.pathname = interceptorContext.request!.pathname ?? ""
                _request.query = interceptorContext.request!.query ?? [:]
                _request.body = interceptorContext.request!.stream!
                _request.headers = interceptorContext.request!.headers ?? [:]
                _lastRequest = _request
                var _response: Tea.TeaResponse = try await Tea.TeaCore.doAction(_request, _runtime)
                let responseContext = AlibabacloudGatewaySPI.InterceptorContext.Response()
                responseContext.statusCode = Int(_response.statusCode)
                responseContext.headers = _response.headers
                responseContext.body = _response.body.map { InputStream(data: $0) }
                interceptorContext.response = responseContext
                try await self._spi!.modifyResponse(interceptorContext as! AlibabacloudGatewaySPI.InterceptorContext, attributeMap as! AlibabacloudGatewaySPI.AttributeMap)
                return [
                    "headers": interceptorContext.response!.headers ?? [:],
                    "statusCode": interceptorContext.response!.statusCode!,
                    "body": interceptorContext.response!.deserializedBody!
                ]
            }
            catch {
                if (Tea.TeaCore.isRetryable(error)) {
                    _lastException = error as! Tea.RetryableError
                    continue
                }
                throw error
            }
        }
        throw Tea.UnretryableError(_lastRequest, _lastException)
    }

    /// 供跨模块产品 Client 子类调用的 OSS PrivateLink 文件上传辅助方法。
    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func postOSSObjectWithURL(_ ossPrivateUrl: String, _ bucketName: String, _ data: [String: Any], _ runtime: TeaUtils.RuntimeOptions) async throws -> [String: Any] {
        try runtime.validate()
        var _runtime: [String: Any] = [
            "timeouted": "retry",
            "key": TeaUtils.Client.defaultString(runtime.key, self._key),
            "cert": TeaUtils.Client.defaultString(runtime.cert, self._cert),
            "ca": TeaUtils.Client.defaultString(runtime.ca, self._ca),
            "readTimeout": TeaUtils.Client.defaultNumber(runtime.readTimeout, self._readTimeout),
            "connectTimeout": TeaUtils.Client.defaultNumber(runtime.connectTimeout, self._connectTimeout),
            "httpProxy": TeaUtils.Client.defaultString(runtime.httpProxy, self._httpProxy),
            "httpsProxy": TeaUtils.Client.defaultString(runtime.httpsProxy, self._httpsProxy),
            "noProxy": TeaUtils.Client.defaultString(runtime.noProxy, self._noProxy),
            "socks5Proxy": TeaUtils.Client.defaultString(runtime.socks5Proxy, self._socks5Proxy),
            "socks5NetWork": TeaUtils.Client.defaultString(runtime.socks5NetWork, self._socks5NetWork),
            "maxIdleConns": TeaUtils.Client.defaultNumber(runtime.maxIdleConns, self._maxIdleConns),
            "retry": [
                "retryable": Client.defaultAny(runtime.autoretry, false),
                "maxAttempts": TeaUtils.Client.defaultNumber(runtime.maxAttempts, 3)
            ],
            "backoff": [
                "policy": TeaUtils.Client.defaultString(runtime.backoffPolicy, "no"),
                "period": TeaUtils.Client.defaultNumber(runtime.backoffPeriod, 1)
            ],
            "ignoreSSL": Client.defaultAny(runtime.ignoreSSL, false),
            "disableHttp2": Client.defaultAny(self._disableHttp2, false),
            "tlsMinVersion": self._tlsMinVersion ?? ""
        ]
        let boundary = TeaFileForm.Client.getBoundary()
        let request = try createOSSPrivateRequest(ossPrivateUrl, bucketName, boundary)
        let fileManager = FileManager.default
        let directory = fileManager.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        try fileManager.createDirectory(at: directory, withIntermediateDirectories: false, attributes: [.posixPermissions: 0o700])
        defer { try? fileManager.removeItem(at: directory) }
        let bodyFile = directory.appendingPathComponent("multipart")
        request.headers["content-length"] = String(try writeOSSPrivateMultipartForm(data, boundary, to: bodyFile))
        var _lastException: Tea.TeaError? = nil
        var _now: Int32 = Tea.TeaCore.timeNow()
        var _retryTimes: Int32 = 0
        while (Tea.TeaCore.allowRetry(_runtime["retry"], _retryTimes, _now)) {
            if (_retryTimes > 0) {
                var _backoffTime: Int32 = Tea.TeaCore.getBackoffTime(_runtime["backoff"], _retryTimes)
                if (_backoffTime > 0) {
                    try await Tea.TeaCore.sleepAsync(_backoffTime)
                }
            }
            _retryTimes = _retryTimes + 1
            do {
                guard let stream = InputStream(url: bodyFile) else {
                    throw Tea.TeaError("Could not open the OSS multipart body")
                }
                request.body = stream
                let _response = try await Tea.TeaCore.doAction(request, _runtime)
                let bodyStr = try await TeaUtils.Client.readAsString(_response.body)
                let xml = DarabonbaXML.Client.parseXml(bodyStr, nil)
                let fields = xml.count == 1 ? (xml.values.first as? [String: Any] ?? xml) : xml
                if (TeaUtils.Client.is4xx(_response.statusCode) || TeaUtils.Client.is5xx(_response.statusCode)) {
                    let err = fields["Error"] as? [String: Any] ?? fields
                    throw Tea.ReuqestError([
                        "code": err["Code"] as? String ?? "",
                        "message": err["Message"] as? String ?? "",
                        "data": [
                            "statusCode": Int(_response.statusCode),
                            "httpCode": _response.statusCode,
                            "requestId": err["RequestId"] as? String ?? "",
                            "hostId": err["HostId"] as? String ?? ""
                        ]
                    ])
                }
                return fields
            }
            catch {
                if (Tea.TeaCore.isRetryable(error)) {
                    _lastException = error as! Tea.RetryableError
                    continue
                }
                throw error
            }
        }
        throw Tea.UnretryableError(request, _lastException)
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func callApi(_ params: Params, _ request: OpenApiRequest, _ runtime: TeaUtils.RuntimeOptions) async throws -> [String: Any] {
        if (TeaUtils.Client.isUnset(params)) {
            throw Tea.ReuqestError([
                "code": "ParameterMissing",
                "message": "'params' can not be unset"
            ])
        }
        if (TeaUtils.Client.isUnset(self._signatureVersion) || !TeaUtils.Client.equalString(self._signatureVersion, "v4")) {
            if (TeaUtils.Client.isUnset(self._signatureAlgorithm) || !TeaUtils.Client.equalString(self._signatureAlgorithm, "v2")) {
                return try await doRequest(params as! Params, request as! OpenApiRequest, runtime as! TeaUtils.RuntimeOptions)
            }
            else if (TeaUtils.Client.equalString(params.style, "ROA") && TeaUtils.Client.equalString(params.reqBodyType, "json")) {
                return try await doROARequest(params.action ?? "", params.version ?? "", params.protocol_ ?? "", params.method ?? "", params.authType ?? "", params.pathname ?? "", params.bodyType ?? "", request as! OpenApiRequest, runtime as! TeaUtils.RuntimeOptions)
            }
            else if (TeaUtils.Client.equalString(params.style, "ROA")) {
                return try await doROARequestWithForm(params.action ?? "", params.version ?? "", params.protocol_ ?? "", params.method ?? "", params.authType ?? "", params.pathname ?? "", params.bodyType ?? "", request as! OpenApiRequest, runtime as! TeaUtils.RuntimeOptions)
            }
            else {
                return try await doRPCRequest(params.action ?? "", params.version ?? "", params.protocol_ ?? "", params.method ?? "", params.authType ?? "", params.bodyType ?? "", request as! OpenApiRequest, runtime as! TeaUtils.RuntimeOptions)
            }
        }
        else {
            return try await execute(params as! Params, request as! OpenApiRequest, runtime as! TeaUtils.RuntimeOptions)
        }
    }

    /// 单次请求 RuntimeOptions 非空时优先，否则回退 Config；未配置时返回空字符串。
    public func getOSSPrivateUrl(_ runtime: TeaUtils.RuntimeOptions) -> String {
        if let url = runtime.ossPrivateUrl, !url.isEmpty {
            return url
        }
        return self._ossPrivateUrl ?? ""
    }

    func createOSSPrivateRequest(_ rawUrl: String, _ bucketName: String, _ boundary: String) throws -> Tea.TeaRequest {
        // 按原始地址检查，避免解析器将空 userinfo、? 或 # 归一化。
        guard !rawUrl.contains("@"), !rawUrl.contains("?"), !rawUrl.contains("#"),
              let url = URLComponents(string: rawUrl),
              let scheme = url.scheme?.lowercased(), scheme == "http" || scheme == "https",
              rawUrl.lowercased().hasPrefix(scheme + "://"),
              let urlHost = url.host, !urlHost.isEmpty,
              urlHost.rangeOfCharacter(from: .whitespacesAndNewlines) == nil,
              url.url != nil else {
            throw Tea.ReuqestError([
                "code": "InvalidOSSPrivateUrl",
                "message": "ossPrivateUrl must be an HTTP(S) endpoint without userinfo, query or fragment"
            ])
        }
        var host = urlHost
        if host.contains(":"), !host.hasPrefix("[") {
            host = "[" + host + "]"
        }
        if let port = url.port {
            host += ":" + String(port)
        }
        var pathname = url.percentEncodedPath
        if pathname.isEmpty { pathname = "/" }
        pathname += (pathname.hasSuffix("/") ? "" : "/") + bucketName + "/"
        let request = Tea.TeaRequest()
        request.protocol_ = scheme
        request.method = "POST"
        request.pathname = pathname
        let productVersion = self.userAgentMetadata().productVersion
        request.headers = [
            "host": host,
            "date": TeaUtils.Client.getDateUTCString(),
            "user-agent": Utils.getUserAgentValue(self._userAgent, self._disableSdkUserAgentInsights,
                asyncCall: "n", credentialType: self._credential?.getType(), endpointSource: "p", productVersion: productVersion),
            "content-type": "multipart/form-data; boundary=" + boundary
        ]
        return request
    }

    private static func userAgentMatchesSnapshot(_ headers: [String: String], _ expected: String?) -> Bool {
        guard let expected = expected else { return false }
        var matched = false
        for (key, value) in headers where key.lowercased() == "user-agent" {
            matched = true
            if value != expected { return false }
        }
        return matched
    }

    private static func canonicalEndpointAuthority(_ authority: String?) -> String {
        let value = (authority ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        var host = value
        var port = ""
        if value.hasPrefix("["), let closing = value.firstIndex(of: "]") {
            host = String(value[...closing])
            port = String(value[value.index(after: closing)...])
        } else if let colon = value.lastIndex(of: ":"), value.firstIndex(of: ":") == colon {
            host = String(value[..<colon])
            port = String(value[colon...])
        }
        while host.hasSuffix(".") { host.removeLast() }
        return host + port
    }

    private static func endpointAuthorityEqual(_ left: String?, _ right: String?) -> Bool {
        return canonicalEndpointAuthority(left) == canonicalEndpointAuthority(right)
    }

    func userAgentMetadata(_ request: OpenApiRequest? = nil) -> (endpointSource: String?, productVersion: String?) {
        _attributeMapLock.lock()
        defer { _attributeMapLock.unlock() }
        let attributedSource = self._attributeMap?.key?["endpointSource"]
        let productVersion = self._attributeMap?.key?["productVersion"]
        if attributedSource == nil && productVersion == nil {
            return (nil, nil)
        }
        var endpointSource = "u"
        if request?.endpointOverride?.isEmpty == false {
            endpointSource = "p"
        } else if let source = attributedSource, ["p", "l", "s", "u"].contains(source) {
            endpointSource = source
        }
        if endpointSource == "u" && (self._endpoint ?? "").isEmpty &&
            ((self._productId ?? "").isEmpty == false || (self._endpointRule ?? "").isEmpty == false || (self._endpointMap?.isEmpty == false)) {
            // POP resolves productId/endpointRule/endpointMap locally.
            endpointSource = "l"
        }
        return (endpointSource, productVersion?.isEmpty == false ? productVersion : nil)
    }

    func _getUserAgentValue(_ authType: String? = nil, _ headers: [String: String]? = nil, asyncCall: String = "a", credentialPath: String? = nil, credentialTypeOverride: String? = nil) -> String {
        var credentialType: String? = credentialTypeOverride
        if credentialType == nil, let credential = self._credential {
            credentialType = credential.getType() as? String
        }
        if let authType = authType {
            credentialType = Utils.credentialTypeForAuthType(headers: headers ?? [:], authType: authType, credentialType: credentialType)
        }
        let metadata = self.userAgentMetadata()
        return Utils.getUserAgentValueWithSnapshot(self._userAgent, self._disableSdkUserAgentInsights, asyncCall, credentialType, credentialPath, endpointSource: metadata.endpointSource, productVersion: metadata.productVersion)
    }

    /// Resolve the anonymous request from its merged caller-supplied headers.
    func refreshAnonymousUserAgent(_ headers: inout [String: String], _ authType: String, _ request: OpenApiRequest? = nil) {
        if authType == "Anonymous" {
            let metadata = self.userAgentMetadata(request)
            Utils.applyUserAgentForAuthTypeWithSnapshot(&headers, self._userAgent,
                self._disableSdkUserAgentInsights, "a", authType, nil, nil,
                endpointSource: metadata.endpointSource, productVersion: metadata.productVersion)
        }
    }

    /// Test seam: the credential packages used by generated SDKs wrap their
    /// provider behind a concrete client, so unit tests inject the snapshot a
    /// provider would report. Unset in production, where the path is read from
    /// the credential object itself.
    var _credentialPathSnapshotProvider: (() -> String?)?

    /// Reads, never acquires, the acquisition path of the current credential
    /// snapshot. Absent snapshots make the caller fall back to inference.
    func credentialPathSnapshot() -> String? {
        if let provider = self._credentialPathSnapshotProvider {
            return provider()
        }
        return Utils.credentialPathSnapshot(self._credential)
    }

    /// Re-resolve the official block once the credential snapshot for this call is
    /// available, so cp reports the path of the acquisition that actually signed
    /// the request instead of a provider-name inference. The snapshot is read, not
    /// acquired, so this never triggers a second credential acquisition. A caller
    /// supplied request-level User-Agent wins and is left untouched.
    ///
    /// `signingCredential` is the object the gateway signed with; its cached
    /// snapshot wins over the shared client state so concurrent clients cannot
    /// report each other's path.
    func refreshCredentialPathUserAgent(_ headers: inout [String: String], _ authType: String, _ signingCredential: Any? = nil) {
        if (TeaUtils.Client.equalString(authType, "Anonymous")) {
            return
        }
        let snapshot = (signingCredential.flatMap { Utils.credentialPathSnapshot($0) }
            ?? (signingCredential == nil ? self.credentialPathSnapshot() : nil)) ?? ""
        if snapshot.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return
        }
        if headers["user-agent"] != self._getUserAgentValue(authType) {
            return
        }
        headers["user-agent"] = self._getUserAgentValue(authType, credentialPath: snapshot)
    }

    /// Test seam: unit tests inject the credential snapshot a provider would
    /// return so the single acquisition point can be counted without reaching a
    /// metadata or token endpoint. Unset in production.
    var _credentialSnapshotProvider: (() async throws -> AlibabaCloudCredentials.Credential?)?

    /// One acquisition per request feeds both the signing material and the
    /// optional acquisition path, so a refresh cannot sign with one snapshot and
    /// report another.
    func signingCredential() async throws -> AlibabaCloudCredentials.Credential? {
        if let provider = self._credentialSnapshotProvider {
            return try await provider()
        }
        return try await self._credential?.getCredential()
    }

    struct SPISigningContext {
        let credential: AlibabaCloudCredentials.Client?
        let path: String?
        let type: String?
    }

    /// Freezes the credential acquisition the SPI gateway will sign with, so the
    /// request-level User-Agent reports the same snapshot instead of reading
    /// whatever `self._credential` holds once another request has refreshed it.
    /// The gateway receives a read-only static client built from the snapshot
    /// material, which keeps the acquisition count at one per request.
    func spiSigningContext(_ authType: String?) async throws -> SPISigningContext {
        if (TeaUtils.Client.equalString(authType, "Anonymous")) {
            return SPISigningContext(credential: self._credential, path: nil, type: nil)
        }
        if (TeaUtils.Client.isUnset(self._credential)) {
            throw Tea.ReuqestError([
                "code": "InvalidCredentials",
                "message": "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details."
            ])
        }
        guard let snapshot = try await self.signingCredential() else {
            throw Tea.ReuqestError([
                "code": "InvalidCredentials",
                "message": "The credential provider returned no snapshot; cannot sign the request without acquiring credentials again."
            ])
        }
        let path = Utils.credentialPathSnapshot(snapshot)
        let type = snapshot.getType()
        let frozenCredential: AlibabaCloudCredentials.Client
        do {
            guard let frozen = try self.snapshotCredentialClient(snapshot) else {
                throw Tea.ReuqestError([
                    "code": "InvalidCredentials",
                    "message": "The credential snapshot is missing signing material; cannot fall back to a live credential provider."
                ])
            }
            frozenCredential = frozen
        } catch let error as Tea.ReuqestError {
            throw error
        } catch {
            throw Tea.ReuqestError([
                "code": "InvalidCredentials",
                "message": "The credential snapshot could not be frozen for signing: \(error)"
            ])
        }
        return SPISigningContext(credential: frozenCredential, path: path, type: type)
    }

    /// Builds a credential client that only serves the frozen snapshot material.
    /// It never reaches a provider, so signing cannot acquire a second time.
    func snapshotCredentialClient(_ snapshot: AlibabaCloudCredentials.Credential) throws -> AlibabaCloudCredentials.Client? {
        var credentialConfig = AlibabaCloudCredentials.Config([:])
        if (TeaUtils.Client.equalString(snapshot.getType(), "bearer")) {
            let bearerToken = snapshot.getBearerToken()
            if bearerToken.isEmpty {
                return nil
            }
            credentialConfig.type = "bearer"
            credentialConfig.bearerToken = bearerToken
            return try AlibabaCloudCredentials.Client(credentialConfig)
        }
        let accessKeyId = snapshot.getAccessKeyId()
        let accessKeySecret = snapshot.getAccessKeySecret()
        if accessKeyId.isEmpty || accessKeySecret.isEmpty {
            return nil
        }
        credentialConfig.accessKeyId = accessKeyId
        credentialConfig.accessKeySecret = accessKeySecret
        let securityToken = snapshot.getSecurityToken()
        if securityToken.isEmpty {
            credentialConfig.type = "access_key"
        } else {
            credentialConfig.type = "sts"
            credentialConfig.securityToken = securityToken
        }
        return try AlibabaCloudCredentials.Client(credentialConfig)
    }

    /// Assemble the official block from the same credential that signed this request.
    func applyCredentialSnapshotUserAgent(_ headers: inout [String: String], _ authType: String, _ credential: Any?, _ request: OpenApiRequest? = nil) {
        if authType == "Anonymous" {
            return
        }
        let path = credential != nil ? Utils.credentialPathSnapshot(credential) : self.credentialPathSnapshot()
        let type = (credential as? AlibabaCloudCredentials.Credential)?.getType() ?? self._credential?.getType()
        let metadata = self.userAgentMetadata(request)
        Utils.applyUserAgentForAuthTypeWithSnapshot(&headers, self._userAgent,
            self._disableSdkUserAgentInsights, "a", authType, type, path,
            endpointSource: metadata.endpointSource, productVersion: metadata.productVersion)
    }

    public func getUserAgent() -> String {
        var userAgent: String = TeaUtils.Client.getUserAgent(self._userAgent)
        return userAgent as! String
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    func endpointForRequest(_ request: OpenApiRequest) throws -> String {
        let endpoint = (request.endpointOverride?.isEmpty == false ? request.endpointOverride : self._endpoint) ?? ""
        var suffix = (self._endpointSuffix ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if suffix.isEmpty { suffix = (ProcessInfo.processInfo.environment["ALIBABA_CLOUD_ENDPOINT_SUFFIX"] ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }
        if suffix.isEmpty { suffix = "aliyuncs.com" }
        let old = ".aliyuncs.com"
        return suffix != "aliyuncs.com" && endpoint.hasSuffix(old) ? String(endpoint.dropLast(old.count)) + "." + suffix : endpoint
    }

    private static func copyAttributeMap(_ source: AlibabacloudGatewaySPI.AttributeMap) -> AlibabacloudGatewaySPI.AttributeMap {
        let copied = AlibabacloudGatewaySPI.AttributeMap([:])
        copied.key = source.key ?? [:]
        copied.attributes = source.attributes
        return copied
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

    private func mergeAttributeMap(_ shared: AlibabacloudGatewaySPI.AttributeMap,
        _ before: AlibabacloudGatewaySPI.AttributeMap, _ request: AlibabacloudGatewaySPI.AttributeMap) {
        _attributeMapLock.lock()
        defer { _attributeMapLock.unlock() }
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
                    if !Self.attributeValuesEqual(previous, value) {
                        attributes[name] = value
                    }
                } else {
                    attributes[name] = value
                }
            }
            shared.attributes = attributes
        }
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    func attributeMapWithEndpointSuffix(_ attributeMap: AlibabacloudGatewaySPI.AttributeMap) -> AlibabacloudGatewaySPI.AttributeMap {
        if let existing = attributeMap.key?["endpointSuffix"], !existing.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return attributeMap
        }
        guard let suffix = self._endpointSuffix, !suffix.isEmpty else {
            return attributeMap
        }
        var keys = attributeMap.key ?? [:]
        keys["endpointSuffix"] = suffix
        let copied = AlibabacloudGatewaySPI.AttributeMap([:])
        copied.key = keys
        if let source = attributeMap.attributes {
            var attributes: [String: Any] = [:]
            for (name, value) in source {
                attributes[name] = value
            }
            copied.attributes = attributes
        }
        return copied
    }

    public func getAccessKeyId() async throws -> String {
        if (TeaUtils.Client.isUnset(self._credential)) {
            return ""
        }
        var accessKeyId: String = try await self._credential!.getAccessKeyId()
        return accessKeyId as! String
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func getAccessKeySecret() async throws -> String {
        if (TeaUtils.Client.isUnset(self._credential)) {
            return ""
        }
        var secret: String = try await self._credential!.getAccessKeySecret()
        return secret as! String
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func getSecurityToken() async throws -> String {
        if (TeaUtils.Client.isUnset(self._credential)) {
            return ""
        }
        var token: String = try await self._credential!.getSecurityToken()
        return token as! String
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func getBearerToken() async throws -> String {
        if (TeaUtils.Client.isUnset(self._credential)) {
            return ""
        }
        var token: String = self._credential!.getBearerToken()
        return token as! String
    }

    @available(macOS 10.15, iOS 13, tvOS 13, watchOS 6, *)
    public func getType() async throws -> String {
        if (TeaUtils.Client.isUnset(self._credential)) {
            return ""
        }
        var authType: String = self._credential!.getType()
        return authType as! String
    }

    public static func defaultAny(_ inputValue: Any?, _ defaultValue: Any?) -> Any {
        if (TeaUtils.Client.isUnset(inputValue)) {
            return defaultValue as! Any
        }
        return inputValue as! Any
    }

    public func checkConfig(_ config: Config) throws -> Void {
        if (TeaUtils.Client.empty(self._endpointRule) && TeaUtils.Client.empty(config.endpoint)) {
            throw Tea.ReuqestError([
                "code": "ParameterMissing",
                "message": "'config.endpoint' can not be empty"
            ])
        }
    }

    public func setGatewayClient(_ spi: AlibabacloudGatewaySPI.Client) throws -> Void {
        self._spi = spi
    }

    public func setRpcHeaders(_ headers: [String: String]) throws -> Void {
        self._headers = headers
    }

    public func getRpcHeaders() throws -> [String: String] {
        _attributeMapLock.lock()
        defer { _attributeMapLock.unlock() }
        var headers: [String: String] = self._headers ?? [:]
        self._headers = nil
        return headers as! [String: String]
    }
}
