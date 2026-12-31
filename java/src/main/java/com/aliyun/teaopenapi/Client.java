// This file is auto-generated, don't edit it. Thanks.
package com.aliyun.teaopenapi;

import com.aliyun.tea.Tea;
import com.aliyun.tea.TeaConverter;
import com.aliyun.tea.TeaException;
import com.aliyun.tea.TeaModel;
import com.aliyun.tea.TeaPair;
import com.aliyun.tea.TeaRequest;
import com.aliyun.tea.TeaResponse;
import com.aliyun.tea.TeaRetryableException;
import com.aliyun.tea.TeaUnretryableException;
import com.aliyun.tea.interceptor.InterceptorChain;
import com.aliyun.tea.interceptor.RequestInterceptor;
import com.aliyun.tea.interceptor.ResponseInterceptor;
import com.aliyun.tea.interceptor.RuntimeOptionsInterceptor;
import com.aliyun.teaopenapi.models.GlobalParameters;
import com.aliyun.teaopenapi.models.OpenApiRequest;
import com.aliyun.teaopenapi.models.Params;

public class Client {

    private final static InterceptorChain interceptorChain = InterceptorChain.create();
    private final static ThreadLocal<FinalUserAgentRequest> finalUserAgentRequest = new ThreadLocal<FinalUserAgentRequest>();
    private final static java.util.List<RequestInterceptor> requestInterceptors =
            new java.util.concurrent.CopyOnWriteArrayList<RequestInterceptor>();
    private final static RequestInterceptor finalUserAgentInterceptor = new RequestInterceptor() {
        @Override
        public TeaRequest modifyRequest(com.aliyun.tea.interceptor.InterceptorContext context,
                com.aliyun.tea.utils.AttributeMap attributes) {
            for (RequestInterceptor interceptor : requestInterceptors) {
                context.setTeaRequest(interceptor.modifyRequest(context, attributes));
            }
            FinalUserAgentRequest request = finalUserAgentRequest.get();
            if (request != null) {
                // Tea 1.4.3 passes the returned request to subsequent interceptors, but
                // sends the original object. Calibrate only the request Tea will send.
                request.calibrateEndpoint();
            }
            return context.teaRequest();
        }
    };
    static {
        interceptorChain.addRequestInterceptor(finalUserAgentInterceptor);
    }

    private static java.lang.reflect.Method signatureV2Method(String name, Class<?>... parameters) {
        try {
            return com.aliyun.openapiutil.Client.class.getMethod(name, parameters);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static String invokeSignatureV2(java.lang.reflect.Method method, Object... arguments) throws Exception {
        try {
            return (String) method.invoke(null, arguments);
        } catch (java.lang.reflect.InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw error;
        }
    }

    private static String signV2(String text, String secret) throws Exception {
        if (secret == null || secret.length() == 0) return secret;
        java.lang.reflect.Method util = signatureV2Method("getROASignatureWithSHA256", String.class, String.class);
        if (util != null) return invokeSignatureV2(util, text, secret);
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes("UTF-8"), "HmacSHA256"));
        return org.apache.commons.codec.binary.Base64.encodeBase64String(mac.doFinal(text.getBytes("UTF-8")));
    }

    private static String signRpcV2(java.util.Map<String, String> parameters, String method, String secret) throws Exception {
        if (parameters == null || secret == null || secret.length() == 0) return secret;
        java.lang.reflect.Method util = signatureV2Method("getRPCSignatureWithSHA256", java.util.Map.class, String.class, String.class);
        if (util != null) return invokeSignatureV2(util, parameters, method, secret);
        String[] keys = parameters.keySet().toArray(new String[parameters.size()]);
        java.util.Arrays.sort(keys);
        StringBuilder query = new StringBuilder();
        for (String key : keys) {
            String value = parameters.get(key);
            if (value == null || value.length() == 0) continue;
            query.append('&').append(com.aliyun.openapiutil.Client.percentEncode(key)).append('=').append(com.aliyun.openapiutil.Client.percentEncode(value));
        }
        String text = method + "&" + com.aliyun.openapiutil.Client.percentEncode("/") + "&" + com.aliyun.openapiutil.Client.percentEncode(query.substring(1));
        return signV2(text, secret + "&");
    }

    public String _endpoint;
    public String _regionId;
    public String _protocol;
    public String _method;
    public String _userAgent;
    public String _endpointRule;
    public java.util.Map<String, String> _endpointMap;
    public String _suffix;
    public String _endpointSuffix;
    public Integer _readTimeout;
    public Integer _connectTimeout;
    public Integer _callTimeout;
    public String _httpProxy;
    public String _httpsProxy;
    public String _socks5Proxy;
    public String _socks5NetWork;
    public String _noProxy;
    public String _network;
    public String _productId;
    public Integer _maxIdleConns;
    public String _endpointType;
    public String _openPlatformEndpoint;
    public String _ossPrivateUrl;
    public com.aliyun.credentials.Client _credential;
    public String _signatureVersion;
    public String _signatureAlgorithm;
    public java.util.Map<String, String> _headers;
    public com.aliyun.gateway.spi.Client _spi;
    public GlobalParameters _globalParameters;
    public String _key;
    public String _cert;
    public String _ca;
    public Boolean _disableHttp2;
    public Boolean _returnErrorResponse;
    public String _tlsMinVersion;
    public com.aliyun.gateway.spi.models.AttributeMap _attributeMap;
    public Boolean _enableUsageDataCollection;
    public Boolean _ipv4Only;
    private Boolean _disableSdkUserAgentInsights;
    /**
     * <b>description</b> :
     * <p>Init client with Config</p>
     * 
     * @param config config contains the necessary information to create a client
     */
    private String endpointForRequest(OpenApiRequest request) throws Exception {
        String endpoint = com.aliyun.teautil.Common.empty(request.endpointOverride) ? this._endpoint : request.endpointOverride;
        String suffix = this._attributeMap != null && this._attributeMap.key != null ? this._attributeMap.key.get("endpointSuffix") : null;
        if (suffix == null || suffix.trim().isEmpty()) suffix = this._endpointSuffix;
        if (suffix == null || suffix.trim().isEmpty()) suffix = this.endpointSuffixFromEnv();
        suffix = suffix == null ? "" : suffix.trim().toLowerCase(java.util.Locale.ROOT);
        if (suffix.isEmpty()) suffix = "aliyuncs.com";
        String old = ".aliyuncs.com";
        return endpoint != null && !"aliyuncs.com".equals(suffix) && endpoint.endsWith(old)
            ? endpoint.substring(0, endpoint.length() - old.length()) + "." + suffix : endpoint;
    }

    String endpointSuffixFromEnv() {
        return System.getenv("ALIBABA_CLOUD_ENDPOINT_SUFFIX");
    }

    public Client(com.aliyun.teaopenapi.models.Config config) throws Exception {
        if (com.aliyun.teautil.Common.isUnset(config)) {
            throw new TeaException(TeaConverter.buildMap(
                new TeaPair("code", "ParameterMissing"),
                new TeaPair("message", "'config' can not be unset")
            ));
        }

        this._attributeMap = new com.aliyun.gateway.spi.models.AttributeMap();
        this._attributeMap.key = new java.util.HashMap<String, String>();
        if (this.getClass() == Client.class) {
            this._attributeMap.key.put("productVersion", "n");
            this._attributeMap.key.put("endpointSource", com.aliyun.teautil.Common.empty(config.endpoint) ? "u" : "p");
        }

        if (!com.aliyun.teautil.Common.empty(config.accessKeyId) && !com.aliyun.teautil.Common.empty(config.accessKeySecret)) {
            if (!com.aliyun.teautil.Common.empty(config.securityToken)) {
                config.type = "sts";
            } else {
                config.type = "access_key";
            }

            com.aliyun.credentials.models.Config credentialConfig = com.aliyun.credentials.models.Config.build(TeaConverter.buildMap(
                new TeaPair("accessKeyId", config.accessKeyId),
                new TeaPair("type", config.type),
                new TeaPair("accessKeySecret", config.accessKeySecret)
            ));
            credentialConfig.securityToken = config.securityToken;
            this._credential = new com.aliyun.credentials.Client(credentialConfig);
        } else if (!com.aliyun.teautil.Common.empty(config.bearerToken)) {
            com.aliyun.credentials.models.Config cc = com.aliyun.credentials.models.Config.build(TeaConverter.buildMap(
                new TeaPair("type", "bearer"),
                new TeaPair("bearerToken", config.bearerToken)
            ));
            this._credential = new com.aliyun.credentials.Client(cc);
        } else if (!com.aliyun.teautil.Common.isUnset(config.credential)) {
            this._credential = config.credential;
        }

        if (com.aliyun.teautil.Common.isUnset(config.returnErrorResponse)) {
            this._returnErrorResponse = false;
        } else {
            this._returnErrorResponse = config.returnErrorResponse;
        }

        this._endpoint = config.endpoint;
        this._endpointType = config.endpointType;
        this._ossPrivateUrl = config.ossPrivateUrl;
        this._network = config.network;
        this._suffix = config.suffix;
        if (com.aliyun.teautil.Common.empty(config.endpointSuffix)) {
            this._endpointSuffix = this.endpointSuffixFromEnv();
        } else {
            this._endpointSuffix = config.endpointSuffix;
        }
        this._protocol = config.protocol;
        this._method = config.method;
        this._regionId = config.regionId;
        this._userAgent = config.userAgent;
        this._readTimeout = config.readTimeout;
        this._connectTimeout = config.connectTimeout;
        this._callTimeout = config.callTimeout;
        this._httpProxy = config.httpProxy;
        this._httpsProxy = config.httpsProxy;
        this._noProxy = config.noProxy;
        this._socks5Proxy = config.socks5Proxy;
        this._socks5NetWork = config.socks5NetWork;
        this._maxIdleConns = config.maxIdleConns;
        this._signatureVersion = config.signatureVersion;
        this._signatureAlgorithm = config.signatureAlgorithm;
        this._globalParameters = config.globalParameters;
        this._key = config.key;
        this._cert = config.cert;
        this._ca = config.ca;
        this._disableHttp2 = config.disableHttp2;
        this._tlsMinVersion = config.tlsMinVersion;
        this._enableUsageDataCollection = config.enableUsageDataCollection;
        this._ipv4Only = config.ipv4Only;
        this._disableSdkUserAgentInsights = config.disableSdkUserAgentInsights;
    }

    /**
     * <b>description</b> :
     * <p>Encapsulate the request and invoke the network</p>
     * 
     * @param action api name
     * @param version product version
     * @param protocol http or https
     * @param method e.g. GET
     * @param authType authorization type e.g. AK
     * @param bodyType response body type e.g. String
     * @param request object of OpenApiRequest
     * @param runtime which controls some details of call api, such as retry times
     * @return the response
     */
    public java.util.Map<String, ?> doRPCRequest(String action, String version, String protocol, String method, String authType, String bodyType, OpenApiRequest request, com.aliyun.teautil.models.RuntimeOptions runtime) throws Exception {
        TeaModel.validateParams(request, "request");
        java.util.Map<String, Object> runtime_ = TeaConverter.buildMap(
            new TeaPair("timeouted", "retry"),
            new TeaPair("key", com.aliyun.teautil.Common.defaultString(runtime.key, _key)),
            new TeaPair("cert", com.aliyun.teautil.Common.defaultString(runtime.cert, _cert)),
            new TeaPair("ca", com.aliyun.teautil.Common.defaultString(runtime.ca, _ca)),
            new TeaPair("readTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.readTimeout, _readTimeout)),
            new TeaPair("connectTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.connectTimeout, _connectTimeout)),
            new TeaPair("callTimeout", _callTimeout),
            new TeaPair("httpProxy", com.aliyun.teautil.Common.defaultString(runtime.httpProxy, _httpProxy)),
            new TeaPair("httpsProxy", com.aliyun.teautil.Common.defaultString(runtime.httpsProxy, _httpsProxy)),
            new TeaPair("noProxy", com.aliyun.teautil.Common.defaultString(runtime.noProxy, _noProxy)),
            new TeaPair("socks5Proxy", com.aliyun.teautil.Common.defaultString(runtime.socks5Proxy, _socks5Proxy)),
            new TeaPair("socks5NetWork", com.aliyun.teautil.Common.defaultString(runtime.socks5NetWork, _socks5NetWork)),
            new TeaPair("maxIdleConns", com.aliyun.teautil.Common.defaultNumber(runtime.maxIdleConns, _maxIdleConns)),
            new TeaPair("ipv4Only", _ipv4Only),
            new TeaPair("retry", TeaConverter.buildMap(
                new TeaPair("retryable", runtime.autoretry),
                new TeaPair("maxAttempts", com.aliyun.teautil.Common.defaultNumber(runtime.maxAttempts, 3))
            )),
            new TeaPair("backoff", TeaConverter.buildMap(
                new TeaPair("policy", com.aliyun.teautil.Common.defaultString(runtime.backoffPolicy, "no")),
                new TeaPair("period", com.aliyun.teautil.Common.defaultNumber(runtime.backoffPeriod, 1))
            )),
            new TeaPair("ignoreSSL", runtime.ignoreSSL),
            new TeaPair("tlsMinVersion", _tlsMinVersion),
            new TeaPair("domain", runtime.domain)
        );

        TeaRequest _lastRequest = null;
        Exception _lastException = null;
        Integer _lastRetryAfter = null;
        long _now = System.currentTimeMillis();
        int _retryTimes = 0;
        while (Tea.allowRetry((java.util.Map<String, Object>) runtime_.get("retry"), _retryTimes, _now)) {
            if (_retryTimes > 0) {
                int backoffTime = resolveBackoffTime(runtime_.get("backoff"), _retryTimes, _lastRetryAfter);
                if (backoffTime > 0) {
                    Tea.sleep(backoffTime);
                }
            }
            _retryTimes = _retryTimes + 1;
            try {
                TeaRequest request_ = new TeaRequest();
                request_.protocol = com.aliyun.teautil.Common.defaultString(_protocol, protocol);
                request_.method = method;
                request_.pathname = "/";
                java.util.Map<String, String> globalQueries = new java.util.HashMap<>();
                java.util.Map<String, String> globalHeaders = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(_globalParameters)) {
                    GlobalParameters globalParams = _globalParameters;
                    if (!com.aliyun.teautil.Common.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers;
                    }

                }

                java.util.Map<String, String> extendsHeaders = new java.util.HashMap<>();
                java.util.Map<String, String> extendsQueries = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(runtime.extendsParameters)) {
                    com.aliyun.teautil.models.ExtendsParameters extendsParameters = runtime.extendsParameters;
                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries;
                    }

                }

                request_.query = TeaConverter.merge(String.class,
                    TeaConverter.buildMap(
                        new TeaPair("Action", action),
                        new TeaPair("Format", "json"),
                        new TeaPair("Version", version),
                        new TeaPair("Timestamp", com.aliyun.openapiutil.Client.getTimestamp()),
                        new TeaPair("SignatureNonce", com.aliyun.teautil.Common.getNonce())
                    ),
                    globalQueries,
                    extendsQueries,
                    request.query
                );
                String requestEndpoint = this.endpointForRequest(request);
                java.util.Map<String, String> headers = this.getRpcHeaders();
                if (com.aliyun.teautil.Common.isUnset(headers)) {
                    // endpoint is setted in product client
                    request_.headers = TeaConverter.merge(String.class,
                        TeaConverter.buildMap(
                            new TeaPair("host", requestEndpoint),
                            new TeaPair("x-acs-version", version),
                            new TeaPair("x-acs-action", action)
                        ),
                        globalHeaders,
                        extendsHeaders,
                        request.headers
                    );
                } else {
                    request_.headers = TeaConverter.merge(String.class,
                        TeaConverter.buildMap(
                            new TeaPair("host", requestEndpoint),
                            new TeaPair("x-acs-version", version),
                            new TeaPair("x-acs-action", action)
                        ),
                        globalHeaders,
                        extendsHeaders,
                        request.headers,
                        headers
                    );
                }

                if (!com.aliyun.teautil.Common.isUnset(_enableUsageDataCollection) && _enableUsageDataCollection) {
                    String hostname = com.aliyun.teautil.Common.getHostName();
                    if (com.aliyun.teautil.Common.isUnset(hostname)) {
                        hostname = "unknown";
                    }

                    request_.headers.put("x-sdk-hostname", hostname);
                }

                if (!com.aliyun.teautil.Common.isUnset(request.body)) {
                    java.util.Map<String, Object> m = com.aliyun.teautil.Common.assertAsMap(request.body);
                    java.util.Map<String, Object> tmp = com.aliyun.teautil.Common.anyifyMapValue(com.aliyun.openapiutil.Client.query(m));
                    request_.body = Tea.toReadable(com.aliyun.teautil.Common.toFormString(tmp));
                    request_.headers.put("content-type", "application/x-www-form-urlencoded");
                }

                String uaCredentialType = null;
                String uaCredentialPath = null;
                if (!com.aliyun.teautil.Common.equalString(authType, "Anonymous")) {
                    if (com.aliyun.teautil.Common.isUnset(_credential)) {
                        throw new TeaException(TeaConverter.buildMap(
                            new TeaPair("code", "InvalidCredentials"),
                            new TeaPair("message", "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")
                        ));
                    }

                    com.aliyun.credentials.models.CredentialModel credentialModel = _credential.getCredential();
                    // Same snapshot that signs this request; no second acquisition.
                    uaCredentialPath = credentialPathFromSnapshot(credentialModel);
                    if (!com.aliyun.teautil.Common.empty(credentialModel.providerName)) {
                        request_.headers.put("x-acs-credentials-provider", credentialModel.providerName);
                    }

                    String credentialType = credentialModel.type;
                    uaCredentialType = credentialType;
                    if (com.aliyun.teautil.Common.equalString(credentialType, "bearer")) {
                        String bearerToken = credentialModel.bearerToken;
                        request_.query.put("BearerToken", bearerToken);
                        request_.query.put("SignatureType", "BEARERTOKEN");
                    } else if (com.aliyun.teautil.Common.equalString(credentialType, "id_token")) {
                        String idToken = credentialModel.securityToken;
                        request_.headers.put("x-acs-zero-trust-idtoken", idToken);
                    } else {
                        String accessKeyId = credentialModel.accessKeyId;
                        String accessKeySecret = credentialModel.accessKeySecret;
                        String securityToken = credentialModel.securityToken;
                        if (!com.aliyun.teautil.Common.empty(securityToken)) {
                            request_.query.put("SecurityToken", securityToken);
                        }

                        java.util.Map<String, Object> t = null;
                        if (!com.aliyun.teautil.Common.isUnset(request.body)) {
                            t = com.aliyun.teautil.Common.assertAsMap(request.body);
                        }
                        java.util.Map<String, String> bodyParams = com.aliyun.openapiutil.Client.query(t);
                        request_.query.put("SignatureMethod", "HMAC-SHA256");
                        request_.query.put("SignatureVersion", "1.0");
                        request_.query.put("AccessKeyId", accessKeyId);

                        java.util.Map<String, String> signedParam = TeaConverter.merge(String.class,
                            request_.query,
                            bodyParams
                        );
                        request_.query.put("Signature", signRpcV2(signedParam, request_.method, accessKeySecret));
                    }

                }

                this.applyUserAgentForRequest(request_.headers, request, requestEndpoint, "n", this.credentialTypeForAuthType(request_.headers, authType, uaCredentialType), uaCredentialPath);
                _lastRequest = request_;
                TeaResponse response_ = this.doActionWithUserAgent(request_, request, runtime_, requestEndpoint);

                Boolean returnErrorResponse = _returnErrorResponse;
                if (!com.aliyun.teautil.Common.isUnset(runtime.returnErrorResponse)) {
                    returnErrorResponse = runtime.returnErrorResponse;
                }

                Boolean isErrorResponse = com.aliyun.teautil.Common.is4xx(response_.statusCode) || com.aliyun.teautil.Common.is5xx(response_.statusCode);
                if (!returnErrorResponse && isErrorResponse) {
                    Object _res = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    java.util.Map<String, Object> err = com.aliyun.teautil.Common.assertAsMap(_res);
                    Object requestId = Client.defaultAny(err.get("RequestId"), err.get("requestId"));
                    err.put("statusCode", response_.statusCode);
                    TeaException httpError = new TeaException(TeaConverter.buildMap(
                        new TeaPair("code", "" + Client.defaultAny(err.get("Code"), err.get("code")) + ""),
                        new TeaPair("message", "code: " + response_.statusCode + ", " + Client.defaultAny(err.get("Message"), err.get("message")) + " request id: " + requestId + ""),
                        new TeaPair("detail", "" + Client.defaultAny(err.get("Detail"), err.get("detail")) + ""),
                        new TeaPair("data", err),
                        new TeaPair("description", "" + Client.defaultAny(err.get("Description"), err.get("description")) + ""),
                        new TeaPair("accessDeniedDetail", Client.defaultAny(err.get("AccessDeniedDetail"), err.get("accessDeniedDetail")))
                    ));
                    Integer wait = resolveThrottlingWait(response_, runtime);
                    if (wait != null) {
                        _lastException = httpError;
                        _lastRetryAfter = wait;
                        continue;
                    }
                    throw httpError;
                }

                if (com.aliyun.teautil.Common.equalString(bodyType, "binary")) {
                    java.util.Map<String, Object> resp = TeaConverter.buildMap(
                        new TeaPair("body", response_.body),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                    return resp;
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "byte")) {
                    byte[] byt = com.aliyun.teautil.Common.readAsBytes(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", byt),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "string")) {
                    String str = com.aliyun.teautil.Common.readAsString(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", str),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "json")) {
                    Object obj = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    java.util.Map<String, Object> res = com.aliyun.teautil.Common.assertAsMap(obj);
                    return TeaConverter.buildMap(
                        new TeaPair("body", res),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "array")) {
                    Object arr = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", arr),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else {
                    return TeaConverter.buildMap(
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                }

            } catch (Exception e) {
                if (Tea.isRetryable(e)) {
                    _lastException = e;
                    _lastRetryAfter = null;
                    continue;
                }
                throw e;
            }
        }
        throw retriesExhausted(_lastRequest, _lastException);
    }

    /**
     * <b>description</b> :
     * <p>Encapsulate the request and invoke the network</p>
     * 
     * @param action api name
     * @param version product version
     * @param protocol http or https
     * @param method e.g. GET
     * @param authType authorization type e.g. AK
     * @param pathname pathname of every api
     * @param bodyType response body type e.g. String
     * @param request object of OpenApiRequest
     * @param runtime which controls some details of call api, such as retry times
     * @return the response
     */
    public java.util.Map<String, ?> doROARequest(String action, String version, String protocol, String method, String authType, String pathname, String bodyType, OpenApiRequest request, com.aliyun.teautil.models.RuntimeOptions runtime) throws Exception {
        TeaModel.validateParams(request, "request");
        java.util.Map<String, Object> runtime_ = TeaConverter.buildMap(
            new TeaPair("timeouted", "retry"),
            new TeaPair("key", com.aliyun.teautil.Common.defaultString(runtime.key, _key)),
            new TeaPair("cert", com.aliyun.teautil.Common.defaultString(runtime.cert, _cert)),
            new TeaPair("ca", com.aliyun.teautil.Common.defaultString(runtime.ca, _ca)),
            new TeaPair("readTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.readTimeout, _readTimeout)),
            new TeaPair("connectTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.connectTimeout, _connectTimeout)),
            new TeaPair("callTimeout", _callTimeout),
            new TeaPair("httpProxy", com.aliyun.teautil.Common.defaultString(runtime.httpProxy, _httpProxy)),
            new TeaPair("httpsProxy", com.aliyun.teautil.Common.defaultString(runtime.httpsProxy, _httpsProxy)),
            new TeaPair("noProxy", com.aliyun.teautil.Common.defaultString(runtime.noProxy, _noProxy)),
            new TeaPair("socks5Proxy", com.aliyun.teautil.Common.defaultString(runtime.socks5Proxy, _socks5Proxy)),
            new TeaPair("socks5NetWork", com.aliyun.teautil.Common.defaultString(runtime.socks5NetWork, _socks5NetWork)),
            new TeaPair("maxIdleConns", com.aliyun.teautil.Common.defaultNumber(runtime.maxIdleConns, _maxIdleConns)),
            new TeaPair("ipv4Only", _ipv4Only),
            new TeaPair("retry", TeaConverter.buildMap(
                new TeaPair("retryable", runtime.autoretry),
                new TeaPair("maxAttempts", com.aliyun.teautil.Common.defaultNumber(runtime.maxAttempts, 3))
            )),
            new TeaPair("backoff", TeaConverter.buildMap(
                new TeaPair("policy", com.aliyun.teautil.Common.defaultString(runtime.backoffPolicy, "no")),
                new TeaPair("period", com.aliyun.teautil.Common.defaultNumber(runtime.backoffPeriod, 1))
            )),
            new TeaPair("ignoreSSL", runtime.ignoreSSL),
            new TeaPair("tlsMinVersion", _tlsMinVersion),
            new TeaPair("domain", runtime.domain)
        );

        TeaRequest _lastRequest = null;
        Exception _lastException = null;
        Integer _lastRetryAfter = null;
        long _now = System.currentTimeMillis();
        int _retryTimes = 0;
        while (Tea.allowRetry((java.util.Map<String, Object>) runtime_.get("retry"), _retryTimes, _now)) {
            if (_retryTimes > 0) {
                int backoffTime = resolveBackoffTime(runtime_.get("backoff"), _retryTimes, _lastRetryAfter);
                if (backoffTime > 0) {
                    Tea.sleep(backoffTime);
                }
            }
            _retryTimes = _retryTimes + 1;
            try {
                TeaRequest request_ = new TeaRequest();
                request_.protocol = com.aliyun.teautil.Common.defaultString(_protocol, protocol);
                request_.method = method;
                request_.pathname = pathname;
                java.util.Map<String, String> globalQueries = new java.util.HashMap<>();
                java.util.Map<String, String> globalHeaders = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(_globalParameters)) {
                    GlobalParameters globalParams = _globalParameters;
                    if (!com.aliyun.teautil.Common.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers;
                    }

                }

                java.util.Map<String, String> extendsHeaders = new java.util.HashMap<>();
                java.util.Map<String, String> extendsQueries = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(runtime.extendsParameters)) {
                    com.aliyun.teautil.models.ExtendsParameters extendsParameters = runtime.extendsParameters;
                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries;
                    }

                }

                String requestEndpoint = this.endpointForRequest(request);
                request_.headers = TeaConverter.merge(String.class,
                    TeaConverter.buildMap(
                        new TeaPair("date", com.aliyun.teautil.Common.getDateUTCString()),
                        new TeaPair("host", requestEndpoint),
                        new TeaPair("accept", "application/json"),
                        new TeaPair("x-acs-signature-nonce", com.aliyun.teautil.Common.getNonce()),
                        new TeaPair("x-acs-signature-method", "HMAC-SHA256"),
                        new TeaPair("x-acs-signature-version", "1.0"),
                        new TeaPair("x-acs-version", version),
                        new TeaPair("x-acs-action", action)
                    ),
                    globalHeaders,
                    extendsHeaders,
                    request.headers
                );
                if (!com.aliyun.teautil.Common.isUnset(_enableUsageDataCollection) && _enableUsageDataCollection) {
                    String hostname = com.aliyun.teautil.Common.getHostName();
                    if (com.aliyun.teautil.Common.isUnset(hostname)) {
                        hostname = "unknown";
                    }

                    request_.headers.put("x-sdk-hostname", hostname);
                }

                if (!com.aliyun.teautil.Common.isUnset(request.body)) {
                    request_.body = Tea.toReadable(com.aliyun.teautil.Common.toJSONString(request.body));
                    request_.headers.put("content-type", "application/json; charset=utf-8");
                }

                request_.query = TeaConverter.merge(String.class,
                    globalQueries,
                    extendsQueries
                );
                if (!com.aliyun.teautil.Common.isUnset(request.query)) {
                    request_.query = TeaConverter.merge(String.class,
                        request_.query,
                        request.query
                    );
                }

                String uaCredentialType = null;
                String uaCredentialPath = null;
                if (!com.aliyun.teautil.Common.equalString(authType, "Anonymous")) {
                    if (com.aliyun.teautil.Common.isUnset(_credential)) {
                        throw new TeaException(TeaConverter.buildMap(
                            new TeaPair("code", "InvalidCredentials"),
                            new TeaPair("message", "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")
                        ));
                    }

                    com.aliyun.credentials.models.CredentialModel credentialModel = _credential.getCredential();
                    // Same snapshot that signs this request; no second acquisition.
                    uaCredentialPath = credentialPathFromSnapshot(credentialModel);
                    if (!com.aliyun.teautil.Common.empty(credentialModel.providerName)) {
                        request_.headers.put("x-acs-credentials-provider", credentialModel.providerName);
                    }

                    String credentialType = credentialModel.type;
                    uaCredentialType = credentialType;
                    if (com.aliyun.teautil.Common.equalString(credentialType, "bearer")) {
                        String bearerToken = credentialModel.bearerToken;
                        request_.headers.put("x-acs-bearer-token", bearerToken);
                        request_.headers.put("x-acs-signature-type", "BEARERTOKEN");
                    } else if (com.aliyun.teautil.Common.equalString(credentialType, "id_token")) {
                        String idToken = credentialModel.securityToken;
                        request_.headers.put("x-acs-zero-trust-idtoken", idToken);
                    } else {
                        String accessKeyId = credentialModel.accessKeyId;
                        String accessKeySecret = credentialModel.accessKeySecret;
                        String securityToken = credentialModel.securityToken;
                        if (!com.aliyun.teautil.Common.empty(securityToken)) {
                            request_.headers.put("x-acs-accesskey-id", accessKeyId);
                            request_.headers.put("x-acs-security-token", securityToken);
                        }

                        String stringToSign = com.aliyun.openapiutil.Client.getStringToSign(request_);
                        String signature = signV2(stringToSign, accessKeySecret);
                        request_.headers.put("authorization", "acs " + accessKeyId + ":" + signature);
                    }

                }

                this.applyUserAgentForRequest(request_.headers, request, requestEndpoint, "n", this.credentialTypeForAuthType(request_.headers, authType, uaCredentialType), uaCredentialPath);
                _lastRequest = request_;
                TeaResponse response_ = this.doActionWithUserAgent(request_, request, runtime_, requestEndpoint);

                if (com.aliyun.teautil.Common.equalNumber(response_.statusCode, 204)) {
                    return TeaConverter.buildMap(
                        new TeaPair("headers", response_.headers)
                    );
                }

                Boolean returnErrorResponse = _returnErrorResponse;
                if (!com.aliyun.teautil.Common.isUnset(runtime.returnErrorResponse)) {
                    returnErrorResponse = runtime.returnErrorResponse;
                }

                Boolean isErrorResponse = com.aliyun.teautil.Common.is4xx(response_.statusCode) || com.aliyun.teautil.Common.is5xx(response_.statusCode);
                if (!returnErrorResponse && isErrorResponse) {
                    Object _res = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    java.util.Map<String, Object> err = com.aliyun.teautil.Common.assertAsMap(_res);
                    Object requestId = Client.defaultAny(err.get("RequestId"), err.get("requestId"));
                    requestId = Client.defaultAny(requestId, err.get("requestid"));
                    requestId = Client.defaultAny(requestId, err.get("request_id"));
                    Object errorCode = Client.defaultAny(err.get("Code"), err.get("code"));
                    errorCode = Client.defaultAny(errorCode, err.get("error"));
                    Object errorMessage = Client.defaultAny(err.get("Message"), err.get("message"));
                    errorMessage = Client.defaultAny(errorMessage, err.get("error_description"));
                    err.put("statusCode", response_.statusCode);
                    TeaException httpError = new TeaException(TeaConverter.buildMap(
                        new TeaPair("code", "" + errorCode + ""),
                        new TeaPair("message", "code: " + response_.statusCode + ", " + errorMessage + " request id: " + requestId + ""),
                        new TeaPair("detail", "" + Client.defaultAny(err.get("Detail"), err.get("detail")) + ""),
                        new TeaPair("data", err),
                        new TeaPair("description", "" + Client.defaultAny(err.get("Description"), err.get("description")) + ""),
                        new TeaPair("accessDeniedDetail", Client.defaultAny(err.get("AccessDeniedDetail"), err.get("accessDeniedDetail")))
                    ));
                    Integer wait = resolveThrottlingWait(response_, runtime);
                    if (wait != null) {
                        _lastException = httpError;
                        _lastRetryAfter = wait;
                        continue;
                    }
                    throw httpError;
                }

                if (com.aliyun.teautil.Common.equalString(bodyType, "binary")) {
                    java.util.Map<String, Object> resp = TeaConverter.buildMap(
                        new TeaPair("body", response_.body),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                    return resp;
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "byte")) {
                    byte[] byt = com.aliyun.teautil.Common.readAsBytes(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", byt),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "string")) {
                    String str = com.aliyun.teautil.Common.readAsString(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", str),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "json")) {
                    Object obj = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    java.util.Map<String, Object> res = com.aliyun.teautil.Common.assertAsMap(obj);
                    return TeaConverter.buildMap(
                        new TeaPair("body", res),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "array")) {
                    Object arr = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", arr),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else {
                    return TeaConverter.buildMap(
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                }

            } catch (Exception e) {
                if (Tea.isRetryable(e)) {
                    _lastException = e;
                    _lastRetryAfter = null;
                    continue;
                }
                throw e;
            }
        }
        throw retriesExhausted(_lastRequest, _lastException);
    }

    /**
     * <b>description</b> :
     * <p>Encapsulate the request and invoke the network with form body</p>
     * 
     * @param action api name
     * @param version product version
     * @param protocol http or https
     * @param method e.g. GET
     * @param authType authorization type e.g. AK
     * @param pathname pathname of every api
     * @param bodyType response body type e.g. String
     * @param request object of OpenApiRequest
     * @param runtime which controls some details of call api, such as retry times
     * @return the response
     */
    public java.util.Map<String, ?> doROARequestWithForm(String action, String version, String protocol, String method, String authType, String pathname, String bodyType, OpenApiRequest request, com.aliyun.teautil.models.RuntimeOptions runtime) throws Exception {
        TeaModel.validateParams(request, "request");
        java.util.Map<String, Object> runtime_ = TeaConverter.buildMap(
            new TeaPair("timeouted", "retry"),
            new TeaPair("key", com.aliyun.teautil.Common.defaultString(runtime.key, _key)),
            new TeaPair("cert", com.aliyun.teautil.Common.defaultString(runtime.cert, _cert)),
            new TeaPair("ca", com.aliyun.teautil.Common.defaultString(runtime.ca, _ca)),
            new TeaPair("readTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.readTimeout, _readTimeout)),
            new TeaPair("connectTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.connectTimeout, _connectTimeout)),
            new TeaPair("callTimeout", _callTimeout),
            new TeaPair("httpProxy", com.aliyun.teautil.Common.defaultString(runtime.httpProxy, _httpProxy)),
            new TeaPair("httpsProxy", com.aliyun.teautil.Common.defaultString(runtime.httpsProxy, _httpsProxy)),
            new TeaPair("noProxy", com.aliyun.teautil.Common.defaultString(runtime.noProxy, _noProxy)),
            new TeaPair("socks5Proxy", com.aliyun.teautil.Common.defaultString(runtime.socks5Proxy, _socks5Proxy)),
            new TeaPair("socks5NetWork", com.aliyun.teautil.Common.defaultString(runtime.socks5NetWork, _socks5NetWork)),
            new TeaPair("maxIdleConns", com.aliyun.teautil.Common.defaultNumber(runtime.maxIdleConns, _maxIdleConns)),
            new TeaPair("ipv4Only", _ipv4Only),
            new TeaPair("retry", TeaConverter.buildMap(
                new TeaPair("retryable", runtime.autoretry),
                new TeaPair("maxAttempts", com.aliyun.teautil.Common.defaultNumber(runtime.maxAttempts, 3))
            )),
            new TeaPair("backoff", TeaConverter.buildMap(
                new TeaPair("policy", com.aliyun.teautil.Common.defaultString(runtime.backoffPolicy, "no")),
                new TeaPair("period", com.aliyun.teautil.Common.defaultNumber(runtime.backoffPeriod, 1))
            )),
            new TeaPair("ignoreSSL", runtime.ignoreSSL),
            new TeaPair("tlsMinVersion", _tlsMinVersion),
            new TeaPair("domain", runtime.domain)
        );

        TeaRequest _lastRequest = null;
        Exception _lastException = null;
        Integer _lastRetryAfter = null;
        long _now = System.currentTimeMillis();
        int _retryTimes = 0;
        while (Tea.allowRetry((java.util.Map<String, Object>) runtime_.get("retry"), _retryTimes, _now)) {
            if (_retryTimes > 0) {
                int backoffTime = resolveBackoffTime(runtime_.get("backoff"), _retryTimes, _lastRetryAfter);
                if (backoffTime > 0) {
                    Tea.sleep(backoffTime);
                }
            }
            _retryTimes = _retryTimes + 1;
            try {
                TeaRequest request_ = new TeaRequest();
                request_.protocol = com.aliyun.teautil.Common.defaultString(_protocol, protocol);
                request_.method = method;
                request_.pathname = pathname;
                java.util.Map<String, String> globalQueries = new java.util.HashMap<>();
                java.util.Map<String, String> globalHeaders = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(_globalParameters)) {
                    GlobalParameters globalParams = _globalParameters;
                    if (!com.aliyun.teautil.Common.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers;
                    }

                }

                java.util.Map<String, String> extendsHeaders = new java.util.HashMap<>();
                java.util.Map<String, String> extendsQueries = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(runtime.extendsParameters)) {
                    com.aliyun.teautil.models.ExtendsParameters extendsParameters = runtime.extendsParameters;
                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries;
                    }

                }

                String requestEndpoint = this.endpointForRequest(request);
                request_.headers = TeaConverter.merge(String.class,
                    TeaConverter.buildMap(
                        new TeaPair("date", com.aliyun.teautil.Common.getDateUTCString()),
                        new TeaPair("host", requestEndpoint),
                        new TeaPair("accept", "application/json"),
                        new TeaPair("x-acs-signature-nonce", com.aliyun.teautil.Common.getNonce()),
                        new TeaPair("x-acs-signature-method", "HMAC-SHA256"),
                        new TeaPair("x-acs-signature-version", "1.0"),
                        new TeaPair("x-acs-version", version),
                        new TeaPair("x-acs-action", action)
                    ),
                    globalHeaders,
                    extendsHeaders,
                    request.headers
                );
                if (!com.aliyun.teautil.Common.isUnset(_enableUsageDataCollection) && _enableUsageDataCollection) {
                    String hostname = com.aliyun.teautil.Common.getHostName();
                    if (com.aliyun.teautil.Common.isUnset(hostname)) {
                        hostname = "unknown";
                    }

                    request_.headers.put("x-sdk-hostname", hostname);
                }

                if (!com.aliyun.teautil.Common.isUnset(request.body)) {
                    java.util.Map<String, Object> m = com.aliyun.teautil.Common.assertAsMap(request.body);
                    request_.body = Tea.toReadable(com.aliyun.openapiutil.Client.toForm(m));
                    request_.headers.put("content-type", "application/x-www-form-urlencoded");
                }

                request_.query = TeaConverter.merge(String.class,
                    globalQueries,
                    extendsQueries
                );
                if (!com.aliyun.teautil.Common.isUnset(request.query)) {
                    request_.query = TeaConverter.merge(String.class,
                        request_.query,
                        request.query
                    );
                }

                String uaCredentialType = null;
                String uaCredentialPath = null;
                if (!com.aliyun.teautil.Common.equalString(authType, "Anonymous")) {
                    if (com.aliyun.teautil.Common.isUnset(_credential)) {
                        throw new TeaException(TeaConverter.buildMap(
                            new TeaPair("code", "InvalidCredentials"),
                            new TeaPair("message", "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")
                        ));
                    }

                    com.aliyun.credentials.models.CredentialModel credentialModel = _credential.getCredential();
                    // Same snapshot that signs this request; no second acquisition.
                    uaCredentialPath = credentialPathFromSnapshot(credentialModel);
                    if (!com.aliyun.teautil.Common.empty(credentialModel.providerName)) {
                        request_.headers.put("x-acs-credentials-provider", credentialModel.providerName);
                    }

                    String credentialType = credentialModel.type;
                    uaCredentialType = credentialType;
                    if (com.aliyun.teautil.Common.equalString(credentialType, "bearer")) {
                        String bearerToken = credentialModel.bearerToken;
                        request_.headers.put("x-acs-bearer-token", bearerToken);
                        request_.headers.put("x-acs-signature-type", "BEARERTOKEN");
                    } else if (com.aliyun.teautil.Common.equalString(credentialType, "id_token")) {
                        String idToken = credentialModel.securityToken;
                        request_.headers.put("x-acs-zero-trust-idtoken", idToken);
                    } else {
                        String accessKeyId = credentialModel.accessKeyId;
                        String accessKeySecret = credentialModel.accessKeySecret;
                        String securityToken = credentialModel.securityToken;
                        if (!com.aliyun.teautil.Common.empty(securityToken)) {
                            request_.headers.put("x-acs-accesskey-id", accessKeyId);
                            request_.headers.put("x-acs-security-token", securityToken);
                        }

                        String stringToSign = com.aliyun.openapiutil.Client.getStringToSign(request_);
                        String signature = signV2(stringToSign, accessKeySecret);
                        request_.headers.put("authorization", "acs " + accessKeyId + ":" + signature);
                    }

                }

                this.applyUserAgentForRequest(request_.headers, request, requestEndpoint, "n", this.credentialTypeForAuthType(request_.headers, authType, uaCredentialType), uaCredentialPath);
                _lastRequest = request_;
                TeaResponse response_ = this.doActionWithUserAgent(request_, request, runtime_, requestEndpoint);

                if (com.aliyun.teautil.Common.equalNumber(response_.statusCode, 204)) {
                    return TeaConverter.buildMap(
                        new TeaPair("headers", response_.headers)
                    );
                }

                Boolean returnErrorResponse = _returnErrorResponse;
                if (!com.aliyun.teautil.Common.isUnset(runtime.returnErrorResponse)) {
                    returnErrorResponse = runtime.returnErrorResponse;
                }

                Boolean isErrorResponse = com.aliyun.teautil.Common.is4xx(response_.statusCode) || com.aliyun.teautil.Common.is5xx(response_.statusCode);
                if (!returnErrorResponse && isErrorResponse) {
                    Object _res = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    java.util.Map<String, Object> err = com.aliyun.teautil.Common.assertAsMap(_res);
                    Object requestId = Client.defaultAny(err.get("RequestId"), err.get("requestId"));
                    requestId = Client.defaultAny(requestId, err.get("requestid"));
                    requestId = Client.defaultAny(requestId, err.get("request_id"));
                    Object errorCode = Client.defaultAny(err.get("Code"), err.get("code"));
                    errorCode = Client.defaultAny(errorCode, err.get("error"));
                    Object errorMessage = Client.defaultAny(err.get("Message"), err.get("message"));
                    errorMessage = Client.defaultAny(errorMessage, err.get("error_description"));
                    err.put("statusCode", response_.statusCode);
                    TeaException httpError = new TeaException(TeaConverter.buildMap(
                        new TeaPair("code", "" + errorCode + ""),
                        new TeaPair("message", "code: " + response_.statusCode + ", " + errorMessage + " request id: " + requestId + ""),
                        new TeaPair("detail", "" + Client.defaultAny(err.get("Detail"), err.get("detail")) + ""),
                        new TeaPair("data", err),
                        new TeaPair("description", "" + Client.defaultAny(err.get("Description"), err.get("description")) + ""),
                        new TeaPair("accessDeniedDetail", Client.defaultAny(err.get("AccessDeniedDetail"), err.get("accessDeniedDetail")))
                    ));
                    Integer wait = resolveThrottlingWait(response_, runtime);
                    if (wait != null) {
                        _lastException = httpError;
                        _lastRetryAfter = wait;
                        continue;
                    }
                    throw httpError;
                }

                if (com.aliyun.teautil.Common.equalString(bodyType, "binary")) {
                    java.util.Map<String, Object> resp = TeaConverter.buildMap(
                        new TeaPair("body", response_.body),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                    return resp;
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "byte")) {
                    byte[] byt = com.aliyun.teautil.Common.readAsBytes(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", byt),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "string")) {
                    String str = com.aliyun.teautil.Common.readAsString(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", str),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "json")) {
                    Object obj = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    java.util.Map<String, Object> res = com.aliyun.teautil.Common.assertAsMap(obj);
                    return TeaConverter.buildMap(
                        new TeaPair("body", res),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(bodyType, "array")) {
                    Object arr = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", arr),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else {
                    return TeaConverter.buildMap(
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                }

            } catch (Exception e) {
                if (Tea.isRetryable(e)) {
                    _lastException = e;
                    _lastRetryAfter = null;
                    continue;
                }
                throw e;
            }
        }
        throw retriesExhausted(_lastRequest, _lastException);
    }

    /**
     * <b>description</b> :
     * <p>Encapsulate the request and invoke the network</p>
     * 
     * @param runtime which controls some details of call api, such as retry times
     * @return the response
     */
    public java.util.Map<String, ?> doRequest(Params params, OpenApiRequest request, com.aliyun.teautil.models.RuntimeOptions runtime) throws Exception {
        TeaModel.validateParams(params, "params");
        TeaModel.validateParams(request, "request");
        java.util.Map<String, Object> runtime_ = TeaConverter.buildMap(
            new TeaPair("timeouted", "retry"),
            new TeaPair("key", com.aliyun.teautil.Common.defaultString(runtime.key, _key)),
            new TeaPair("cert", com.aliyun.teautil.Common.defaultString(runtime.cert, _cert)),
            new TeaPair("ca", com.aliyun.teautil.Common.defaultString(runtime.ca, _ca)),
            new TeaPair("readTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.readTimeout, _readTimeout)),
            new TeaPair("connectTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.connectTimeout, _connectTimeout)),
            new TeaPair("callTimeout", _callTimeout),
            new TeaPair("httpProxy", com.aliyun.teautil.Common.defaultString(runtime.httpProxy, _httpProxy)),
            new TeaPair("httpsProxy", com.aliyun.teautil.Common.defaultString(runtime.httpsProxy, _httpsProxy)),
            new TeaPair("noProxy", com.aliyun.teautil.Common.defaultString(runtime.noProxy, _noProxy)),
            new TeaPair("socks5Proxy", com.aliyun.teautil.Common.defaultString(runtime.socks5Proxy, _socks5Proxy)),
            new TeaPair("socks5NetWork", com.aliyun.teautil.Common.defaultString(runtime.socks5NetWork, _socks5NetWork)),
            new TeaPair("maxIdleConns", com.aliyun.teautil.Common.defaultNumber(runtime.maxIdleConns, _maxIdleConns)),
            new TeaPair("ipv4Only", _ipv4Only),
            new TeaPair("retry", TeaConverter.buildMap(
                new TeaPair("retryable", runtime.autoretry),
                new TeaPair("maxAttempts", com.aliyun.teautil.Common.defaultNumber(runtime.maxAttempts, 3))
            )),
            new TeaPair("backoff", TeaConverter.buildMap(
                new TeaPair("policy", com.aliyun.teautil.Common.defaultString(runtime.backoffPolicy, "no")),
                new TeaPair("period", com.aliyun.teautil.Common.defaultNumber(runtime.backoffPeriod, 1))
            )),
            new TeaPair("ignoreSSL", runtime.ignoreSSL),
            new TeaPair("tlsMinVersion", _tlsMinVersion),
            new TeaPair("domain", runtime.domain)
        );

        TeaRequest _lastRequest = null;
        Exception _lastException = null;
        Integer _lastRetryAfter = null;
        long _now = System.currentTimeMillis();
        int _retryTimes = 0;
        byte[] replayableRequestStream = null;
        if (!com.aliyun.teautil.Common.isUnset(request.stream)) {
            replayableRequestStream = com.aliyun.teautil.Common.readAsBytes(request.stream);
        }
        while (Tea.allowRetry((java.util.Map<String, Object>) runtime_.get("retry"), _retryTimes, _now)) {
            if (_retryTimes > 0) {
                int backoffTime = resolveBackoffTime(runtime_.get("backoff"), _retryTimes, _lastRetryAfter);
                if (backoffTime > 0) {
                    Tea.sleep(backoffTime);
                }
            }
            _retryTimes = _retryTimes + 1;
            try {
                TeaRequest request_ = new TeaRequest();
                request_.protocol = com.aliyun.teautil.Common.defaultString(_protocol, params.protocol);
                request_.method = params.method;
                request_.pathname = params.pathname;
                java.util.Map<String, String> globalQueries = new java.util.HashMap<>();
                java.util.Map<String, String> globalHeaders = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(_globalParameters)) {
                    GlobalParameters globalParams = _globalParameters;
                    if (!com.aliyun.teautil.Common.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers;
                    }

                }

                java.util.Map<String, String> extendsHeaders = new java.util.HashMap<>();
                java.util.Map<String, String> extendsQueries = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(runtime.extendsParameters)) {
                    com.aliyun.teautil.models.ExtendsParameters extendsParameters = runtime.extendsParameters;
                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries;
                    }

                }

                request_.query = TeaConverter.merge(String.class,
                    globalQueries,
                    extendsQueries,
                    request.query
                );
                String requestEndpoint = this.endpointForRequest(request);
                // endpoint is setted in product client
                request_.headers = TeaConverter.merge(String.class,
                    TeaConverter.buildMap(
                        new TeaPair("host", requestEndpoint),
                        new TeaPair("x-acs-version", params.version),
                        new TeaPair("x-acs-action", params.action),
                            new TeaPair("x-acs-date", com.aliyun.openapiutil.Client.getTimestamp()),
                        new TeaPair("x-acs-signature-nonce", com.aliyun.teautil.Common.getNonce()),
                        new TeaPair("accept", "application/json")
                    ),
                    globalHeaders,
                    extendsHeaders,
                    request.headers
                );
                if (com.aliyun.teautil.Common.equalString(params.style, "RPC")) {
                    java.util.Map<String, String> headers = this.getRpcHeaders();
                    if (!com.aliyun.teautil.Common.isUnset(headers)) {
                        request_.headers = TeaConverter.merge(String.class,
                            request_.headers,
                            headers
                        );
                    }

                }

                if (!com.aliyun.teautil.Common.isUnset(_enableUsageDataCollection) && _enableUsageDataCollection) {
                    String hostname = com.aliyun.teautil.Common.getHostName();
                    if (com.aliyun.teautil.Common.isUnset(hostname)) {
                        hostname = "unknown";
                    }

                    request_.headers.put("x-sdk-hostname", hostname);
                }

                String signatureAlgorithm = com.aliyun.teautil.Common.defaultString(_signatureAlgorithm, "ACS3-HMAC-SHA256");
                String hashedRequestPayload = com.aliyun.openapiutil.Client.hexEncode(com.aliyun.openapiutil.Client.hash(com.aliyun.teautil.Common.toBytes(""), signatureAlgorithm));
                if (replayableRequestStream != null) {
                    byte[] tmp = replayableRequestStream;
                    hashedRequestPayload = com.aliyun.openapiutil.Client.hexEncode(com.aliyun.openapiutil.Client.hash(tmp, signatureAlgorithm));
                    request_.body = Tea.toReadable(tmp);
                    request_.headers.put("content-type", "application/octet-stream");
                } else {
                    if (!com.aliyun.teautil.Common.isUnset(request.body)) {
                        if (com.aliyun.teautil.Common.equalString(params.reqBodyType, "byte")) {
                            byte[] byteObj = com.aliyun.teautil.Common.assertAsBytes(request.body);
                            hashedRequestPayload = com.aliyun.openapiutil.Client.hexEncode(com.aliyun.openapiutil.Client.hash(byteObj, signatureAlgorithm));
                            request_.body = Tea.toReadable(byteObj);
                        } else if (com.aliyun.teautil.Common.equalString(params.reqBodyType, "json")) {
                            String jsonObj = com.aliyun.teautil.Common.toJSONString(request.body);
                            hashedRequestPayload = com.aliyun.openapiutil.Client.hexEncode(com.aliyun.openapiutil.Client.hash(com.aliyun.teautil.Common.toBytes(jsonObj), signatureAlgorithm));
                            request_.body = Tea.toReadable(jsonObj);
                            request_.headers.put("content-type", "application/json; charset=utf-8");
                        } else {
                            java.util.Map<String, Object> m = com.aliyun.teautil.Common.assertAsMap(request.body);
                            String formObj = com.aliyun.openapiutil.Client.toForm(m);
                            hashedRequestPayload = com.aliyun.openapiutil.Client.hexEncode(com.aliyun.openapiutil.Client.hash(com.aliyun.teautil.Common.toBytes(formObj), signatureAlgorithm));
                            request_.body = Tea.toReadable(formObj);
                            request_.headers.put("content-type", "application/x-www-form-urlencoded");
                        }

                    }

                }

                request_.headers.put("x-acs-content-sha256", hashedRequestPayload);
                String uaCredentialType = null;
                String uaCredentialPath = null;
                if (!com.aliyun.teautil.Common.equalString(params.authType, "Anonymous")) {
                    if (com.aliyun.teautil.Common.isUnset(_credential)) {
                        throw new TeaException(TeaConverter.buildMap(
                            new TeaPair("code", "InvalidCredentials"),
                            new TeaPair("message", "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")
                        ));
                    }

                    com.aliyun.credentials.models.CredentialModel credentialModel = _credential.getCredential();
                    // Same snapshot that signs this request; no second acquisition.
                    uaCredentialPath = credentialPathFromSnapshot(credentialModel);
                    if (!com.aliyun.teautil.Common.empty(credentialModel.providerName)) {
                        request_.headers.put("x-acs-credentials-provider", credentialModel.providerName);
                    }

                    String authType = credentialModel.type;
                    uaCredentialType = authType;
                    if (com.aliyun.teautil.Common.equalString(authType, "bearer")) {
                        String bearerToken = credentialModel.bearerToken;
                        request_.headers.put("x-acs-bearer-token", bearerToken);
                        if (com.aliyun.teautil.Common.equalString(params.style, "RPC")) {
                            request_.query.put("SignatureType", "BEARERTOKEN");
                        } else {
                            request_.headers.put("x-acs-signature-type", "BEARERTOKEN");
                        }

                    } else if (com.aliyun.teautil.Common.equalString(authType, "id_token")) {
                        String idToken = credentialModel.securityToken;
                        request_.headers.put("x-acs-zero-trust-idtoken", idToken);
                    } else {
                        String accessKeyId = credentialModel.accessKeyId;
                        String accessKeySecret = credentialModel.accessKeySecret;
                        String securityToken = credentialModel.securityToken;
                        if (!com.aliyun.teautil.Common.empty(securityToken)) {
                            request_.headers.put("x-acs-accesskey-id", accessKeyId);
                            request_.headers.put("x-acs-security-token", securityToken);
                        }

                        request_.headers.put("Authorization", com.aliyun.openapiutil.Client.getAuthorization(request_, signatureAlgorithm, hashedRequestPayload, accessKeyId, accessKeySecret));
                    }

                }

                this.applyUserAgentForRequest(request_.headers, request, requestEndpoint, "n", this.credentialTypeForAuthType(request_.headers, params.authType, uaCredentialType), uaCredentialPath);
                _lastRequest = request_;
                TeaResponse response_ = this.doActionWithUserAgent(request_, request, runtime_, requestEndpoint);

                Boolean returnErrorResponse = _returnErrorResponse;
                if (!com.aliyun.teautil.Common.isUnset(runtime.returnErrorResponse)) {
                    returnErrorResponse = runtime.returnErrorResponse;
                }

                Boolean isErrorResponse = com.aliyun.teautil.Common.is4xx(response_.statusCode) || com.aliyun.teautil.Common.is5xx(response_.statusCode);
                if (!returnErrorResponse && isErrorResponse) {
                    java.util.Map<String, Object> err = new java.util.HashMap<>();
                    if (!com.aliyun.teautil.Common.isUnset(response_.headers.get("content-type")) && com.aliyun.teautil.Common.equalString(response_.headers.get("content-type"), "text/xml;charset=utf-8")) {
                        String _str = com.aliyun.teautil.Common.readAsString(response_.body);
                        java.util.Map<String, Object> respMap = com.aliyun.teaxml.Client.parseXml(_str, null);
                        err = com.aliyun.teautil.Common.assertAsMap(respMap.get("Error"));
                    } else {
                        Object _res = com.aliyun.teautil.Common.readAsJSON(response_.body);
                        err = com.aliyun.teautil.Common.assertAsMap(_res);
                    }

                    err.put("statusCode", response_.statusCode);
                    TeaException httpError = new TeaException(TeaConverter.buildMap(
                        new TeaPair("code", "" + Client.defaultAny(err.get("Code"), err.get("code")) + ""),
                        new TeaPair("message", "code: " + response_.statusCode + ", " + Client.defaultAny(err.get("Message"), err.get("message")) + " request id: " + Client.defaultAny(err.get("RequestId"), err.get("requestId")) + ""),
                        new TeaPair("detail", "" + Client.defaultAny(err.get("Detail"), err.get("detail")) + ""),
                        new TeaPair("data", err),
                        new TeaPair("description", "" + Client.defaultAny(err.get("Description"), err.get("description")) + ""),
                        new TeaPair("accessDeniedDetail", Client.defaultAny(err.get("AccessDeniedDetail"), err.get("accessDeniedDetail")))
                    ));
                    Integer wait = resolveThrottlingWait(response_, runtime);
                    if (wait != null) {
                        _lastException = httpError;
                        _lastRetryAfter = wait;
                        continue;
                    }
                    throw httpError;
                }

                if (com.aliyun.teautil.Common.equalString(params.bodyType, "binary")) {
                    java.util.Map<String, Object> resp = TeaConverter.buildMap(
                        new TeaPair("body", response_.body),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                    return resp;
                } else if (com.aliyun.teautil.Common.equalString(params.bodyType, "byte")) {
                    byte[] byt = com.aliyun.teautil.Common.readAsBytes(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", byt),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(params.bodyType, "string")) {
                    String str = com.aliyun.teautil.Common.readAsString(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", str),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(params.bodyType, "json")) {
                    Object obj = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    java.util.Map<String, Object> res = com.aliyun.teautil.Common.assertAsMap(obj);
                    return TeaConverter.buildMap(
                        new TeaPair("body", res),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else if (com.aliyun.teautil.Common.equalString(params.bodyType, "array")) {
                    Object arr = com.aliyun.teautil.Common.readAsJSON(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", arr),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                } else {
                    String anything = com.aliyun.teautil.Common.readAsString(response_.body);
                    return TeaConverter.buildMap(
                        new TeaPair("body", anything),
                        new TeaPair("headers", response_.headers),
                        new TeaPair("statusCode", response_.statusCode)
                    );
                }

            } catch (Exception e) {
                if (Tea.isRetryable(e)) {
                    _lastException = e;
                    _lastRetryAfter = null;
                    continue;
                }
                throw e;
            }
        }
        throw retriesExhausted(_lastRequest, _lastException);
    }

    /**
     * <b>description</b> :
     * <p>Encapsulate the request and invoke the network</p>
     * 
     * @param runtime which controls some details of call api, such as retry times
     * @return the response
     */
    public java.util.Map<String, ?> execute(Params params, OpenApiRequest request, com.aliyun.teautil.models.RuntimeOptions runtime) throws Exception {
        TeaModel.validateParams(params, "params");
        TeaModel.validateParams(request, "request");
        java.util.Map<String, Object> runtime_ = TeaConverter.buildMap(
            new TeaPair("timeouted", "retry"),
            new TeaPair("key", com.aliyun.teautil.Common.defaultString(runtime.key, _key)),
            new TeaPair("cert", com.aliyun.teautil.Common.defaultString(runtime.cert, _cert)),
            new TeaPair("ca", com.aliyun.teautil.Common.defaultString(runtime.ca, _ca)),
            new TeaPair("readTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.readTimeout, _readTimeout)),
            new TeaPair("connectTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.connectTimeout, _connectTimeout)),
            new TeaPair("callTimeout", _callTimeout),
            new TeaPair("httpProxy", com.aliyun.teautil.Common.defaultString(runtime.httpProxy, _httpProxy)),
            new TeaPair("httpsProxy", com.aliyun.teautil.Common.defaultString(runtime.httpsProxy, _httpsProxy)),
            new TeaPair("noProxy", com.aliyun.teautil.Common.defaultString(runtime.noProxy, _noProxy)),
            new TeaPair("socks5Proxy", com.aliyun.teautil.Common.defaultString(runtime.socks5Proxy, _socks5Proxy)),
            new TeaPair("socks5NetWork", com.aliyun.teautil.Common.defaultString(runtime.socks5NetWork, _socks5NetWork)),
            new TeaPair("maxIdleConns", com.aliyun.teautil.Common.defaultNumber(runtime.maxIdleConns, _maxIdleConns)),
            new TeaPair("ipv4Only", _ipv4Only),
            new TeaPair("retry", TeaConverter.buildMap(
                new TeaPair("retryable", runtime.autoretry),
                new TeaPair("maxAttempts", com.aliyun.teautil.Common.defaultNumber(runtime.maxAttempts, 3))
            )),
            new TeaPair("backoff", TeaConverter.buildMap(
                new TeaPair("policy", com.aliyun.teautil.Common.defaultString(runtime.backoffPolicy, "no")),
                new TeaPair("period", com.aliyun.teautil.Common.defaultNumber(runtime.backoffPeriod, 1))
            )),
            new TeaPair("ignoreSSL", runtime.ignoreSSL),
            new TeaPair("disableHttp2", Client.defaultAny(_disableHttp2, false)),
            new TeaPair("tlsMinVersion", _tlsMinVersion),
            new TeaPair("domain", runtime.domain)
        );

        TeaRequest _lastRequest = null;
        Exception _lastException = null;
        Integer _lastRetryAfter = null;
        long _now = System.currentTimeMillis();
        int _retryTimes = 0;
        byte[] replayableRequestStream = null;
        // Without autoretry there is a single attempt: hand the original stream to the SPI unbuffered.
        if (isAutoretryEnabled(runtime) && !com.aliyun.teautil.Common.isUnset(request.stream)) {
            replayableRequestStream = com.aliyun.teautil.Common.readAsBytes(request.stream);
        }
        while (Tea.allowRetry((java.util.Map<String, Object>) runtime_.get("retry"), _retryTimes, _now)) {
            if (_retryTimes > 0) {
                int backoffTime = resolveBackoffTime(runtime_.get("backoff"), _retryTimes, _lastRetryAfter);
                if (backoffTime > 0) {
                    Tea.sleep(backoffTime);
                }
            }
            _retryTimes = _retryTimes + 1;
            try {
                TeaRequest request_ = new TeaRequest();
                // spi = new Gateway();//Gateway implements SPI，这一步在产品 SDK 中实例化
                java.util.Map<String, String> headers = this.getRpcHeaders();
                java.util.Map<String, String> globalQueries = new java.util.HashMap<>();
                java.util.Map<String, String> globalHeaders = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(_globalParameters)) {
                    GlobalParameters globalParams = _globalParameters;
                    if (!com.aliyun.teautil.Common.isUnset(globalParams.queries)) {
                        globalQueries = globalParams.queries;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(globalParams.headers)) {
                        globalHeaders = globalParams.headers;
                    }

                }

                java.util.Map<String, String> extendsHeaders = new java.util.HashMap<>();
                java.util.Map<String, String> extendsQueries = new java.util.HashMap<>();
                if (!com.aliyun.teautil.Common.isUnset(runtime.extendsParameters)) {
                    com.aliyun.teautil.models.ExtendsParameters extendsParameters = runtime.extendsParameters;
                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.headers)) {
                        extendsHeaders = extendsParameters.headers;
                    }

                    if (!com.aliyun.teautil.Common.isUnset(extendsParameters.queries)) {
                        extendsQueries = extendsParameters.queries;
                    }

                }

                java.util.Map<String, String> mergedHeaders = TeaConverter.merge(String.class,
                    globalHeaders,
                    extendsHeaders,
                    request.headers,
                    headers
                );
                String uaCredentialType = null;
                String uaCredentialPath = null;
                com.aliyun.credentials.Client signingCredential = _credential;
                if (!com.aliyun.teautil.Common.equalString(params.authType, "Anonymous")) {
                    if (com.aliyun.teautil.Common.isUnset(_credential)) {
                        throw new TeaException(TeaConverter.buildMap(
                            new TeaPair("code", "InvalidCredentials"),
                            new TeaPair("message", "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")
                        ));
                    }
                    com.aliyun.credentials.models.CredentialModel credentialModel = _credential.getCredential();
                    // Freeze the single acquisition used for both signing and the User-Agent snapshot.
                    uaCredentialPath = credentialPathFromSnapshot(credentialModel);
                    uaCredentialType = credentialModel.type;
                    signingCredential = new FrozenCredential(credentialModel);
                }
                // Both SPI hooks retain the established view of the prepared UA.
                // The final Host is verified after modifyRequest without re-running
                // credentials, endpoint resolution, or the signing hook.
                java.util.Map<String, String> userAgentMetadata = this.userAgentMetadata(request);
                String requestEndpoint = this.endpointForRequest(request);
                userAgentMetadata.put("ep", this.initialEndpointSource(request, requestEndpoint, userAgentMetadata.get("ep")));
                this.applyUserAgentWithMetadata(mergedHeaders, this.resolveLegacyUserAgent(),
                        this._userAgent, this._disableSdkUserAgentInsights, "n",
                        this.credentialTypeForAuthType(mergedHeaders, params.authType, uaCredentialType),
                        uaCredentialPath, userAgentMetadata.get("ep"), userAgentMetadata.get("pv"));
                String preparedUserAgent = mergedHeaders.get("user-agent");
                com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextRequest requestContext = com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextRequest.build(TeaConverter.buildMap(
                    new TeaPair("headers", mergedHeaders),
                    new TeaPair("query", TeaConverter.merge(String.class,
                        globalQueries,
                        extendsQueries,
                        request.query
                    )),
                    new TeaPair("body", request.body),
                    new TeaPair("stream", replayableRequestStream != null
                        ? new java.io.ByteArrayInputStream(replayableRequestStream)
                        : request.stream),
                    new TeaPair("hostMap", request.hostMap),
                    new TeaPair("pathname", params.pathname),
                    new TeaPair("productId", _productId),
                    new TeaPair("action", params.action),
                    new TeaPair("version", params.version),
                    new TeaPair("protocol", com.aliyun.teautil.Common.defaultString(_protocol, params.protocol)),
                    new TeaPair("method", com.aliyun.teautil.Common.defaultString(_method, params.method)),
                    new TeaPair("authType", params.authType),
                    new TeaPair("bodyType", params.bodyType),
                    new TeaPair("reqBodyType", params.reqBodyType),
                    new TeaPair("style", params.style),
                    new TeaPair("credential", signingCredential),
                    new TeaPair("signatureVersion", _signatureVersion),
                    new TeaPair("signatureAlgorithm", _signatureAlgorithm),
                    new TeaPair("userAgent", mergedHeaders.get("user-agent"))
                ));
                com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextConfiguration configurationContext = com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextConfiguration.build(TeaConverter.buildMap(
                    new TeaPair("regionId", _regionId),
                    new TeaPair("endpoint", requestEndpoint),
                    new TeaPair("endpointRule", _endpointRule),
                    new TeaPair("endpointMap", _endpointMap),
                    new TeaPair("endpointType", _endpointType),
                    new TeaPair("network", _network),
                    new TeaPair("suffix", _suffix)
                ));
                com.aliyun.gateway.spi.models.InterceptorContext interceptorContext = new com.aliyun.gateway.spi.models.InterceptorContext();
                interceptorContext.request = requestContext;
                interceptorContext.configuration = configurationContext;
                com.aliyun.gateway.spi.models.AttributeMap sharedAttributeMap = _attributeMap;
                if (sharedAttributeMap == null) {
                    sharedAttributeMap = new com.aliyun.gateway.spi.models.AttributeMap();
                    _attributeMap = sharedAttributeMap;
                }
                com.aliyun.gateway.spi.models.AttributeMap beforeAttributeMap = copyAttributeMap(sharedAttributeMap);
                com.aliyun.gateway.spi.models.AttributeMap attributeMap = copyAttributeMap(beforeAttributeMap);
                try {
                String callerSuffix = null;
                if (!com.aliyun.teautil.Common.isUnset(attributeMap.key)) {
                    callerSuffix = attributeMap.key.get("endpointSuffix");
                }
                if ((callerSuffix == null || callerSuffix.trim().isEmpty()) && !com.aliyun.teautil.Common.empty(this._endpointSuffix)) {
                    attributeMap = copyAttributeMap(attributeMap);
                    attributeMap.key.put("endpointSuffix", this._endpointSuffix);
                    beforeAttributeMap.key.put("endpointSuffix", this._endpointSuffix);
                }
                if (attributeMap.key == null) {
                    attributeMap.key = new java.util.HashMap<String, String>();
                }

                boolean userAgentInsightsEnabled = !Boolean.TRUE.equals(this._disableSdkUserAgentInsights);
                String spiEndpointSource = userAgentMetadata.get("ep");
                if (userAgentInsightsEnabled) {
                    attributeMap.key.put("endpointSource", spiEndpointSource);
                }
                // 1. spi.modifyConfiguration(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
                _spi.modifyConfiguration(interceptorContext, attributeMap);
                mergeAttributeMap(sharedAttributeMap, beforeAttributeMap, attributeMap);
                beforeAttributeMap = copyAttributeMap(attributeMap);
                // 2. spi.modifyRequest(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
                _spi.modifyRequest(interceptorContext, attributeMap);
                mergeAttributeMap(sharedAttributeMap, beforeAttributeMap, attributeMap);
                beforeAttributeMap = copyAttributeMap(attributeMap);
                spiEndpointSource = attributeMap.key == null ? userAgentMetadata.get("ep")
                        : attributeMap.key.get("endpointSource");
                if (spiEndpointSource == null) {
                    spiEndpointSource = userAgentMetadata.get("ep");
                }
                String finalHost = headerValue(interceptorContext.request.headers, "host");
                String finalEndpointSource = executeEndpointSource(request, requestEndpoint,
                        userAgentMetadata.get("ep"), interceptorContext.configuration.endpoint,
                        spiEndpointSource, finalHost);
                if (userAgentInsightsEnabled) {
                    updatePreparedUserAgentEndpoint(interceptorContext.request, preparedUserAgent, finalEndpointSource);
                }
                request_.protocol = interceptorContext.request.protocol;
                request_.method = interceptorContext.request.method;
                request_.pathname = interceptorContext.request.pathname;
                request_.query = interceptorContext.request.query;
                request_.body = interceptorContext.request.stream;
                request_.headers = interceptorContext.request.headers;
                _lastRequest = request_;
                FinalUserAgentRequest previousUserAgentRequest = finalUserAgentRequest.get();
                finalUserAgentRequest.set(userAgentInsightsEnabled ? new FinalUserAgentRequest(this, request_,
                        request, runtime_, requestEndpoint, userAgentMetadata.get("ep"),
                        interceptorContext.configuration.endpoint, spiEndpointSource, preparedUserAgent,
                        finalEndpointSource) : null);
                TeaResponse response_;
                try {
                    response_ = Tea.doAction(request_, runtime_, interceptorChain);
                } finally {
                    if (previousUserAgentRequest == null) {
                        finalUserAgentRequest.remove();
                    } else {
                        finalUserAgentRequest.set(previousUserAgentRequest);
                    }
                }

                com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextResponse responseContext = com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextResponse.build(TeaConverter.buildMap(
                    new TeaPair("statusCode", response_.statusCode),
                    new TeaPair("headers", response_.headers),
                    new TeaPair("body", response_.body)
                ));
                interceptorContext.response = responseContext;
                // 3. spi.modifyResponse(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
                _spi.modifyResponse(interceptorContext, attributeMap);
                mergeAttributeMap(sharedAttributeMap, beforeAttributeMap, attributeMap);
                beforeAttributeMap = copyAttributeMap(attributeMap);
                return TeaConverter.buildMap(
                    new TeaPair("headers", interceptorContext.response.headers),
                    new TeaPair("statusCode", interceptorContext.response.statusCode),
                    new TeaPair("body", interceptorContext.response.deserializedBody)
                );
                } finally {
                    mergeAttributeMap(sharedAttributeMap, beforeAttributeMap, attributeMap);
                }
            } catch (Exception e) {
                if (Tea.isRetryable(e)) {
                    _lastException = e;
                    _lastRetryAfter = null;
                    continue;
                }
                throw e;
            }
        }
        throw retriesExhausted(_lastRequest, _lastException);
    }

    private TeaResponse doActionWithUserAgent(TeaRequest teaRequest, OpenApiRequest openApiRequest,
            java.util.Map<String, Object> runtime, String requestEndpoint) throws Exception {
        java.util.Map<String, String> metadata = this.userAgentMetadata(openApiRequest);
        String initialSource = this.initialEndpointSource(openApiRequest, requestEndpoint, metadata.get("ep"));
        String preparedUserAgent = headerValue(teaRequest.headers, "user-agent");
        String endpointSource = this.executeEndpointSource(openApiRequest, requestEndpoint, initialSource,
                requestEndpoint, initialSource, headerValue(teaRequest.headers, "host"));
        FinalUserAgentRequest previous = finalUserAgentRequest.get();
        finalUserAgentRequest.set(preparedUserAgent == null || Boolean.TRUE.equals(this._disableSdkUserAgentInsights)
                ? null : new FinalUserAgentRequest(this, teaRequest, openApiRequest, runtime, requestEndpoint,
                initialSource, requestEndpoint, initialSource, preparedUserAgent, endpointSource));
        try {
            return Tea.doAction(teaRequest, runtime, interceptorChain);
        } finally {
            if (previous == null) {
                finalUserAgentRequest.remove();
            } else {
                finalUserAgentRequest.set(previous);
            }
        }
    }

    public void addRuntimeOptionsInterceptor(RuntimeOptionsInterceptor interceptor) {
        interceptorChain.addRuntimeOptionsInterceptor(interceptor);
    }

    public void addRequestInterceptor(RequestInterceptor interceptor) {
        requestInterceptors.add(interceptor);
    }

    public void addResponseInterceptor(ResponseInterceptor interceptor) {
        interceptorChain.addResponseInterceptor(interceptor);
    }

    public java.util.Map<String, ?> callApi(Params params, OpenApiRequest request, com.aliyun.teautil.models.RuntimeOptions runtime) throws Exception {
        if (com.aliyun.teautil.Common.isUnset(params)) {
            throw new TeaException(TeaConverter.buildMap(
                new TeaPair("code", "ParameterMissing"),
                new TeaPair("message", "'params' can not be unset")
            ));
        }

        if (com.aliyun.teautil.Common.isUnset(_signatureVersion) || !com.aliyun.teautil.Common.equalString(_signatureVersion, "v4")) {
            if (com.aliyun.teautil.Common.isUnset(_signatureAlgorithm) || !com.aliyun.teautil.Common.equalString(_signatureAlgorithm, "v2")) {
                return this.doRequest(params, request, runtime);
            } else if (com.aliyun.teautil.Common.equalString(params.style, "ROA") && com.aliyun.teautil.Common.equalString(params.reqBodyType, "json")) {
                return this.doROARequest(params.action, params.version, params.protocol, params.method, params.authType, params.pathname, params.bodyType, request, runtime);
            } else if (com.aliyun.teautil.Common.equalString(params.style, "ROA")) {
                return this.doROARequestWithForm(params.action, params.version, params.protocol, params.method, params.authType, params.pathname, params.bodyType, request, runtime);
            } else {
                return this.doRPCRequest(params.action, params.version, params.protocol, params.method, params.authType, params.bodyType, request, runtime);
            }

        } else {
            return this.execute(params, request, runtime);
        }

    }

    /** 解析 OSS 私网地址，Runtime 非空配置优先于 Config。 */
    protected String getOSSPrivateUrl(com.aliyun.teautil.models.RuntimeOptions runtime) throws Exception {
        if (!com.aliyun.teautil.Common.empty(runtime.ossPrivateUrl)) {
            return runtime.ossPrivateUrl;
        }

        return _ossPrivateUrl;
    }

    /** 通过 OSS PrivateLink 上传文件，使用 Path-style 寻址。 */
    protected java.util.Map<String, ?> postOSSObjectWithURL(String ossPrivateUrl, String bucketName, java.util.Map<String, ?> data, com.aliyun.teautil.models.RuntimeOptions runtime) throws Exception {
        java.util.Map<String, Object> runtime_ = TeaConverter.buildMap(
            new TeaPair("timeouted", "retry"),
            new TeaPair("key", com.aliyun.teautil.Common.defaultString(runtime.key, _key)),
            new TeaPair("cert", com.aliyun.teautil.Common.defaultString(runtime.cert, _cert)),
            new TeaPair("ca", com.aliyun.teautil.Common.defaultString(runtime.ca, _ca)),
            new TeaPair("readTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.readTimeout, _readTimeout)),
            new TeaPair("connectTimeout", com.aliyun.teautil.Common.defaultNumber(runtime.connectTimeout, _connectTimeout)),
            new TeaPair("httpProxy", com.aliyun.teautil.Common.defaultString(runtime.httpProxy, _httpProxy)),
            new TeaPair("httpsProxy", com.aliyun.teautil.Common.defaultString(runtime.httpsProxy, _httpsProxy)),
            new TeaPair("noProxy", com.aliyun.teautil.Common.defaultString(runtime.noProxy, _noProxy)),
            new TeaPair("socks5Proxy", com.aliyun.teautil.Common.defaultString(runtime.socks5Proxy, _socks5Proxy)),
            new TeaPair("socks5NetWork", com.aliyun.teautil.Common.defaultString(runtime.socks5NetWork, _socks5NetWork)),
            new TeaPair("maxIdleConns", com.aliyun.teautil.Common.defaultNumber(runtime.maxIdleConns, _maxIdleConns)),
            new TeaPair("ipv4Only", _ipv4Only),
            new TeaPair("retry", TeaConverter.buildMap(
                new TeaPair("retryable", runtime.autoretry),
                new TeaPair("maxAttempts", com.aliyun.teautil.Common.defaultNumber(runtime.maxAttempts, 3))
            )),
            new TeaPair("backoff", TeaConverter.buildMap(
                new TeaPair("policy", com.aliyun.teautil.Common.defaultString(runtime.backoffPolicy, "no")),
                new TeaPair("period", com.aliyun.teautil.Common.defaultNumber(runtime.backoffPeriod, 1))
            )),
            new TeaPair("ignoreSSL", Client.defaultAny(runtime.ignoreSSL, false)),
            new TeaPair("disableHttp2", _disableHttp2),
            new TeaPair("tlsMinVersion", _tlsMinVersion)
        );

        TeaRequest _lastRequest = null;
        Exception _lastException = null;
        long _now = System.currentTimeMillis();
        int _retryTimes = 0;
        while (Tea.allowRetry((java.util.Map<String, Object>) runtime_.get("retry"), _retryTimes, _now)) {
            if (_retryTimes > 0) {
                int backoffTime = Tea.getBackoffTime(runtime_.get("backoff"), _retryTimes);
                if (backoffTime > 0) {
                    Tea.sleep(backoffTime);
                }
            }
            _retryTimes = _retryTimes + 1;
            try {
                TeaRequest request_ = new TeaRequest();
                com.aliyun.teaurl.models.Url url = new com.aliyun.teaurl.models.Url();
                try {
                    url = com.aliyun.teaurl.Client.parseUrl(ossPrivateUrl);
                } catch (TeaException err) {
                    throw new TeaException(TeaConverter.buildMap(
                        new TeaPair("code", "InvalidOSSPrivateUrl"),
                        new TeaPair("message", "ossPrivateUrl must be a valid HTTP(S) endpoint")
                    ));
                } catch (Exception _err) {
                    TeaException err = new TeaException(_err.getMessage(), _err);
                    throw new TeaException(TeaConverter.buildMap(
                        new TeaPair("code", "InvalidOSSPrivateUrl"),
                        new TeaPair("message", "ossPrivateUrl must be a valid HTTP(S) endpoint")
                    ));
                }
                Boolean invalidProtocol = !com.aliyun.teautil.Common.equalString(url.scheme, "http") && !com.aliyun.teautil.Common.equalString(url.scheme, "https");
                // 各语言 URL 解析器对空 userinfo、末尾 ? 和 # 的表示不一致，统一按原始地址拦截。
                if (com.aliyun.teautil.Common.isUnset(url.host) || com.aliyun.teautil.Common.empty(url.host.hostname) || invalidProtocol || com.aliyun.darabonbastring.Client.contains(ossPrivateUrl, "@") || com.aliyun.darabonbastring.Client.contains(ossPrivateUrl, "?") || com.aliyun.darabonbastring.Client.contains(ossPrivateUrl, "#")) {
                    throw new TeaException(TeaConverter.buildMap(
                        new TeaPair("code", "InvalidOSSPrivateUrl"),
                        new TeaPair("message", "ossPrivateUrl must be an HTTP(S) endpoint without userinfo, query or fragment")
                    ));
                }

                String host = url.host.hostname;
                if (!com.aliyun.teautil.Common.empty(url.host.port) && !com.aliyun.teautil.Common.equalString(url.host.port, "-1")) {
                    host = "" + host + ":" + url.host.port + "";
                }

                String pathname = "/";
                if (!com.aliyun.teautil.Common.isUnset(url.path)) {
                    pathname = com.aliyun.teautil.Common.defaultString(url.path.pathname, "/");
                }

                if (com.aliyun.darabonbastring.Client.hasSuffix(pathname, "/")) {
                    pathname = "" + pathname + "" + bucketName + "/";
                } else {
                    pathname = "" + pathname + "/" + bucketName + "/";
                }

                java.util.Map<String, Object> form = com.aliyun.teautil.Common.assertAsMap(data);
                String boundary = com.aliyun.fileform.Client.getBoundary();
                request_.protocol = url.scheme;
                request_.method = "POST";
                request_.pathname = pathname;
                request_.headers = TeaConverter.buildMap(
                    new TeaPair("host", host),
                    new TeaPair("date", com.aliyun.teautil.Common.getDateUTCString()),
                    new TeaPair("content-type", "multipart/form-data; boundary=" + boundary + "")
                );
                request_.body = com.aliyun.fileform.Client.toFileForm(form, boundary);
                java.util.Map<String, String> userAgentMetadata = this.userAgentMetadata(new OpenApiRequest());
                this.applyUserAgentWithMetadata(request_.headers, this.resolveLegacyUserAgent(), this._userAgent,
                        this._disableSdkUserAgentInsights, "n", null, null, "p", userAgentMetadata.get("pv"));
                _lastRequest = request_;
                TeaResponse response_ = Tea.doAction(request_, runtime_, interceptorChain);

                String bodyStr = com.aliyun.teautil.Common.readAsString(response_.body);
                if (com.aliyun.teautil.Common.is4xx(response_.statusCode) || com.aliyun.teautil.Common.is5xx(response_.statusCode)) {
                    java.util.Map<String, Object> respMap = com.aliyun.teaxml.Client.parseXml(bodyStr, null);
                    // 部分语言的 XML 解析结果不保留根节点 Error，两种结构均需兼容。
                    java.util.Map<String, Object> err = respMap;
                    // 先取出节点再判空，PHP 的 isUnset 为引用传参，不能直接传入数组下标表达式。
                    Object errNode = respMap.get("Error");
                    if (!com.aliyun.teautil.Common.isUnset(errNode)) {
                        err = com.aliyun.teautil.Common.assertAsMap(errNode);
                    }

                    throw new TeaException(TeaConverter.buildMap(
                        new TeaPair("code", err.get("Code")),
                        new TeaPair("message", err.get("Message")),
                        new TeaPair("data", TeaConverter.buildMap(
                            new TeaPair("httpCode", response_.statusCode),
                            new TeaPair("requestId", err.get("RequestId")),
                            new TeaPair("hostId", err.get("HostId"))
                        ))
                    ));
                }

                return com.aliyun.teaxml.Client.parseXml(bodyStr, null);
            } catch (Exception e) {
                if (Tea.isRetryable(e)) {
                    _lastException = e;
                    continue;
                }
                throw e;
            }
        }
        throw new TeaUnretryableException(_lastRequest, _lastException);
    }

    private static void restoreEndpointSource(java.util.Map<String, String> key, String endpointSource) {
        key.put("endpointSource", endpointSource);
    }

    private static void mergeAttributeMap(
            com.aliyun.gateway.spi.models.AttributeMap shared,
            com.aliyun.gateway.spi.models.AttributeMap before,
            com.aliyun.gateway.spi.models.AttributeMap request) {
        synchronized (shared) {
            java.util.Map<String, String> beforeKey = before.key == null
                    ? java.util.Collections.<String, String>emptyMap() : before.key;
            java.util.Map<String, String> requestKey = request.key == null
                    ? java.util.Collections.<String, String>emptyMap() : request.key;
            java.util.Map<String, String> mergedKey = shared.key == null
                    ? new java.util.HashMap<String, String>() : new java.util.HashMap<String, String>(shared.key);
            for (String name : beforeKey.keySet()) {
                if (!"endpointSource".equals(name) && !requestKey.containsKey(name)) {
                    mergedKey.remove(name);
                }
            }
            for (java.util.Map.Entry<String, String> entry : requestKey.entrySet()) {
                if (!"endpointSource".equals(entry.getKey())
                        && (!beforeKey.containsKey(entry.getKey())
                        || !java.util.Objects.equals(entry.getValue(), beforeKey.get(entry.getKey())))) {
                    mergedKey.put(entry.getKey(), entry.getValue());
                }
            }
            if (!java.util.Objects.equals(shared.key, mergedKey)) {
                if (shared.key == null) {
                    shared.key = mergedKey;
                } else {
                    try {
                        for (String name : beforeKey.keySet()) {
                            if (!"endpointSource".equals(name) && !requestKey.containsKey(name)) {
                                shared.key.remove(name);
                            }
                        }
                        for (java.util.Map.Entry<String, String> entry : requestKey.entrySet()) {
                            if (!"endpointSource".equals(entry.getKey())
                                    && (!beforeKey.containsKey(entry.getKey())
                                    || !java.util.Objects.equals(entry.getValue(), beforeKey.get(entry.getKey())))) {
                                shared.key.put(entry.getKey(), entry.getValue());
                            }
                        }
                    } catch (UnsupportedOperationException | NullPointerException error) {
                        shared.key = mergedKey;
                    }
                }
            }

            java.util.Map<String, ?> beforeAttributes = before.attributes == null
                    ? java.util.Collections.<String, Object>emptyMap() : before.attributes;
            java.util.Map<String, ?> requestAttributes = request.attributes == null
                    ? java.util.Collections.<String, Object>emptyMap() : request.attributes;
            java.util.Map<String, Object> mergedAttributes = shared.attributes == null
                    ? new java.util.HashMap<String, Object>() : new java.util.HashMap<String, Object>(shared.attributes);
            for (String name : beforeAttributes.keySet()) {
                if (!requestAttributes.containsKey(name)) {
                    mergedAttributes.remove(name);
                }
            }
            for (java.util.Map.Entry<String, ?> entry : requestAttributes.entrySet()) {
                if (!beforeAttributes.containsKey(entry.getKey())
                        || !java.util.Objects.equals(entry.getValue(), beforeAttributes.get(entry.getKey()))) {
                    mergedAttributes.put(entry.getKey(), entry.getValue());
                }
            }
            if (!java.util.Objects.equals(shared.attributes, mergedAttributes)) {
                if (shared.attributes == null) {
                    shared.attributes = mergedAttributes;
                } else {
                    java.util.Map<String, Object> sharedAttributes =
                            (java.util.Map<String, Object>) shared.attributes;
                    try {
                        for (String name : beforeAttributes.keySet()) {
                            if (!requestAttributes.containsKey(name)) {
                                sharedAttributes.remove(name);
                            }
                        }
                        for (java.util.Map.Entry<String, ?> entry : requestAttributes.entrySet()) {
                            if (!beforeAttributes.containsKey(entry.getKey())
                                    || !java.util.Objects.equals(entry.getValue(), beforeAttributes.get(entry.getKey()))) {
                                sharedAttributes.put(entry.getKey(), entry.getValue());
                            }
                        }
                    } catch (UnsupportedOperationException | NullPointerException error) {
                        shared.attributes = mergedAttributes;
                    }
                }
            }
        }
    }

    private static com.aliyun.gateway.spi.models.AttributeMap copyAttributeMap(
            com.aliyun.gateway.spi.models.AttributeMap original) {
        com.aliyun.gateway.spi.models.AttributeMap copied = new com.aliyun.gateway.spi.models.AttributeMap();
        synchronized (original) {
            copied.key = new java.util.HashMap<String, String>();
            if (original.key != null) {
                copied.key.putAll(original.key);
            }
            if (original.attributes != null) {
                java.util.Map<String, Object> attributes = new java.util.HashMap<String, Object>();
                for (java.util.Map.Entry<String, ?> entry : original.attributes.entrySet()) {
                    attributes.put(entry.getKey(), entry.getValue());
                }
                copied.attributes = attributes;
            }
        }
        return copied;
    }

    private static String headerValue(java.util.Map<String, String> headers, String name) {
        if (headers == null) {
            return null;
        }
        for (java.util.Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private boolean hasLocalEndpointResolver() {
        if (!com.aliyun.teautil.Common.empty(_endpointRule) || !com.aliyun.teautil.Common.empty(_productId)) {
            return true;
        }
        return _endpointMap != null && !com.aliyun.teautil.Common.empty(_endpointMap.get(_regionId));
    }

    private String executeEndpointSource(OpenApiRequest request, String requestEndpoint,
            String initialSource, String configuredEndpoint, String spiSource, String finalHost) {
        if (com.aliyun.teautil.Common.empty(finalHost)) {
            return "u";
        }
        if (spiSource == null) {
            spiSource = initialSource;
        }
        boolean hasOverride = !com.aliyun.teautil.Common.empty(request.endpointOverride);
        if (hasOverride && java.util.Objects.equals(finalHost, request.endpointOverride)) {
            return "p";
        }
        boolean adoptedConfiguration = java.util.Objects.equals(finalHost, configuredEndpoint);
        if (!adoptedConfiguration) {
            return "u";
        }
        boolean sourceChanged = !java.util.Objects.equals(initialSource, spiSource);
        boolean configurationChanged = !java.util.Objects.equals(configuredEndpoint, requestEndpoint);
        if (sourceChanged && isUserAgentEndpointSource(spiSource)) {
            return spiSource;
        }
        if (configurationChanged) {
            if (com.aliyun.teautil.Common.empty(requestEndpoint) && this.hasLocalEndpointResolver()
                    && "u".equals(initialSource) && "u".equals(spiSource)) {
                return "l";
            }
            return "u";
        }
        if (hasOverride) {
            return "u";
        }
        if (isUserAgentEndpointSource(spiSource)) {
            return spiSource;
        }
        if (java.util.Objects.equals(finalHost, requestEndpoint)) {
            return isUserAgentEndpointSource(initialSource) ? initialSource : "u";
        }
        return "u";
    }

    private static final class FinalUserAgentRequest {
        private final Client client;
        private final TeaRequest teaRequest;
        private final OpenApiRequest openApiRequest;
        private final java.util.Map<String, Object> runtime;
        private final String requestEndpoint;
        private final String initialSource;
        private final String configuredEndpoint;
        private final String spiSource;
        private String preparedUserAgent;

        FinalUserAgentRequest(Client client, TeaRequest teaRequest, OpenApiRequest openApiRequest,
                java.util.Map<String, Object> runtime, String requestEndpoint, String initialSource,
                String configuredEndpoint, String spiSource, String preparedUserAgent, String endpointSource) {
            this.client = client;
            this.teaRequest = teaRequest;
            this.openApiRequest = openApiRequest;
            this.runtime = runtime;
            this.requestEndpoint = requestEndpoint;
            this.initialSource = initialSource;
            this.configuredEndpoint = configuredEndpoint;
            this.spiSource = spiSource;
            this.preparedUserAgent = USER_AGENT_ENDPOINT_FIELD.matcher(preparedUserAgent)
                    .replaceFirst("$1ep=" + endpointSource);
        }

        void calibrateEndpoint() {
            Object domain = runtime.get("domain");
            String finalHost = domain == null || com.aliyun.teautil.Common.empty(String.valueOf(domain))
                    ? (teaRequest.headers == null ? null : teaRequest.headers.get("host")) : String.valueOf(domain);
            if (teaRequest.port != null) {
                finalHost = finalHost + ":" + teaRequest.port;
            }
            String endpointSource = client.executeEndpointSource(openApiRequest, requestEndpoint,
                    initialSource, configuredEndpoint, spiSource, finalHost);
            String updated = updatePreparedUserAgentEndpoint(teaRequest, preparedUserAgent, endpointSource);
            if (updated != null) {
                preparedUserAgent = updated;
            }
        }
    }

    private static final java.util.regex.Pattern USER_AGENT_ENDPOINT_FIELD = java.util.regex.Pattern.compile(
            "(acua/1\\.0\\.0 \\([^)]*?[;(])ep=[plsu](?=[;)])");

    /** Update only our own prepared segment; never overwrite a SPI-supplied UA. */
    private static String updatePreparedUserAgentHeaders(
            com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextRequest request,
            String preparedUserAgent, String endpointSource) {
        if (request == null || request.headers == null || preparedUserAgent == null
                || !isUserAgentEndpointSource(endpointSource)) {
            return null;
        }
        String preparedKey = null;
        for (java.util.Map.Entry<String, String> entry : request.headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase("user-agent")
                    && java.util.Objects.equals(entry.getValue(), preparedUserAgent)) {
                if (preparedKey != null) {
                    return null;
                }
                preparedKey = entry.getKey();
            }
        }
        if (preparedKey == null) {
            return null;
        }
        String updated = USER_AGENT_ENDPOINT_FIELD.matcher(preparedUserAgent)
                .replaceFirst("$1ep=" + endpointSource);
        if (updated.equals(preparedUserAgent)) {
            return preparedUserAgent;
        }
        java.util.Map<String, String> updatedHeaders = new java.util.HashMap<String, String>(request.headers);
        updatedHeaders.put(preparedKey, updated);
        request.headers = updatedHeaders;
        if (java.util.Objects.equals(request.userAgent, preparedUserAgent)) {
            request.userAgent = updated;
        }
        return updated;
    }

    private static void updatePreparedUserAgentEndpoint(
            com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextRequest request,
            String preparedUserAgent, String endpointSource) {
        updatePreparedUserAgentHeaders(request, preparedUserAgent, endpointSource);
    }

    private static String updatePreparedUserAgentEndpoint(TeaRequest request,
            String preparedUserAgent, String endpointSource) {
        if (request == null) {
            return null;
        }
        com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextRequest context =
                new com.aliyun.gateway.spi.models.InterceptorContext.InterceptorContextRequest();
        context.headers = request.headers;
        context.userAgent = preparedUserAgent;
        String updated = updatePreparedUserAgentHeaders(context, preparedUserAgent, endpointSource);
        if (updated != null) {
            request.headers = context.headers;
        }
        return updated;
    }

    private static boolean isUserAgentEndpointSource(String source) {
        return "p".equals(source) || "l".equals(source) || "s".equals(source) || "u".equals(source);
    }

    private String initialEndpointSource(OpenApiRequest request, String requestEndpoint, String source) {
        String configured = com.aliyun.teautil.Common.empty(request.endpointOverride)
                ? this._endpoint : request.endpointOverride;
        if ("p".equals(source) && !java.util.Objects.equals(configured, requestEndpoint)) {
            return "u";
        }
        return source;
    }

    /** Resolve only metadata already confirmed by the generated client or this request. */
    private java.util.Map<String, String> userAgentMetadata(OpenApiRequest request) {
        java.util.Map<String, String> metadata = new java.util.HashMap<String, String>();
        String endpointSource = null;
        String productVersion = null;
        com.aliyun.gateway.spi.models.AttributeMap attributes = this._attributeMap;
        if (attributes != null) {
            synchronized (attributes) {
                if (attributes.key != null) {
                    endpointSource = attributes.key.get("endpointSource");
                    productVersion = attributes.key.get("productVersion");
                }
            }
        }
        boolean initialSource = "p".equals(endpointSource) || "l".equals(endpointSource)
                || "s".equals(endpointSource) || "u".equals(endpointSource);
        metadata.put("clientEndpointSource", initialSource ? endpointSource : "u");
        if (!com.aliyun.teautil.Common.empty(request.endpointOverride)) {
            metadata.put("ep", "p");
        } else {
            metadata.put("ep", metadata.get("clientEndpointSource"));
        }
        if (!com.aliyun.teautil.Common.empty(productVersion)) {
            metadata.put("pv", productVersion);
        }
        return metadata;
    }

    private void applyUserAgentForRequest(java.util.Map<String, String> headers, OpenApiRequest request,
            String requestEndpoint, String asyncCall, String credentialType, String credentialPath) throws Exception {
        java.util.Map<String, String> metadata = this.userAgentMetadata(request);
        String initialSource = this.initialEndpointSource(request, requestEndpoint, metadata.get("ep"));
        String finalHost = headerValue(headers, "host");
        metadata.put("ep", this.executeEndpointSource(request, requestEndpoint, initialSource,
                requestEndpoint, initialSource, finalHost));
        this.applyUserAgentWithMetadata(headers, this.resolveLegacyUserAgent(), this._userAgent,
                this._disableSdkUserAgentInsights, asyncCall, credentialType, credentialPath,
                metadata.get("ep"), metadata.get("pv"));
    }

    private String resolveLegacyUserAgent() throws Exception {
        boolean disabled = Boolean.TRUE.equals(this._disableSdkUserAgentInsights);
        String legacy = this.getUserAgent();
        if (disabled || !com.aliyun.teautil.Common.getUserAgent(this._userAgent).equals(legacy)) {
            return legacy;
        }
        return null;
    }

    static final String ACUA_PREFIX = "acua/0.5.0";

    static final String ACUA_PHASE2_PREFIX = "acua/1.0.0";

    static final String ACUC_PREFIX = "acuc/0.1";

    private String assembleUserAgentValue(String userAgent, String asyncCall, String credentialType,
            String credentialPathSnapshot) {
        return buildUserAgentValue(userAgent, ACUA_PREFIX,
                officialUserAgentFields(asyncCall, credentialType, null, credentialPathSnapshot));
    }

    private String assembleUserAgentValueWithMetadata(String userAgent, String asyncCall, String credentialType,
            String credentialPathSnapshot, String endpointSource, String productVersion) {
        java.util.Map<String, String> officialFields = officialUserAgentFields(asyncCall, credentialType, null, credentialPathSnapshot);
        officialFields.put("ep", isUserAgentEndpointSource(endpointSource) ? endpointSource : "u");
        if (!com.aliyun.teautil.Common.empty(productVersion)) {
            officialFields.put("pv", productVersion);
        }
        return buildUserAgentValue(userAgent, ACUA_PHASE2_PREFIX, officialFields);
    }

    private static String buildUserAgentValue(String userAgent, String prefix,
            java.util.Map<String, String> officialFields) {
        StringBuilder sb = new StringBuilder(com.aliyun.teautil.Common.getUserAgent(null));
        String fields = formatUserAgentFields(officialFields);
        sb.append(" ").append(prefix).append(" (").append(fields).append(")");
        if (userAgent != null && !userAgent.isEmpty() && isValidUserAgentText(userAgent)) {
            sb.append(" ").append(ACUC_PREFIX).append(" (").append(encodeUserAgentCaller(userAgent)).append(")");
        }
        return sb.toString();
    }

    // Rewrite the outgoing header after header merging so a request-level value
    // wins over the configured one and invalid caller text falls back. cp comes
    // from the signing snapshot or the actual credential type, never the
    // diagnostic provider header.
    private void applyUserAgent(java.util.Map<String, String> headers, String clientUserAgentValue, String configuredUserAgent,
            Boolean disableSdkUserAgentInsights, String asyncCall, String credentialType) throws Exception {
        applyUserAgent(headers, clientUserAgentValue, configuredUserAgent, disableSdkUserAgentInsights, asyncCall,
                credentialType, null);
    }

    private void applyUserAgent(java.util.Map<String, String> headers, String clientUserAgentValue, String configuredUserAgent,
            Boolean disableSdkUserAgentInsights, String asyncCall, String credentialType, String credentialPath) throws Exception {
        applyUserAgentWithMetadata(headers, clientUserAgentValue, configuredUserAgent, disableSdkUserAgentInsights,
                asyncCall, credentialType, credentialPath, null, null);
    }

    private void applyUserAgentWithMetadata(java.util.Map<String, String> headers, String clientUserAgentValue,
            String configuredUserAgent, Boolean disableSdkUserAgentInsights, String asyncCall, String credentialType,
            String credentialPath, String endpointSource, String productVersion) throws Exception {
        if (headers == null) {
            return;
        }
        if ("anonymous".equals(credentialType)) {
            // Anonymous requests must not reuse a snapshot path from another call.
            credentialPath = null;
        }
        String caller = null;
        for (String key : new java.util.ArrayList<String>(headers.keySet())) {
            if (key != null && key.equalsIgnoreCase("user-agent")) {
                String value = headers.get(key);
                if (value != null && !value.isEmpty() && (!Boolean.TRUE.equals(disableSdkUserAgentInsights) || !value.equals(clientUserAgentValue))) {
                    caller = value;
                }
                headers.remove(key);
            }
        }
        if (disableSdkUserAgentInsights != null && disableSdkUserAgentInsights.booleanValue()) {
            headers.put("user-agent", caller == null ? clientUserAgentValue : com.aliyun.teautil.Common.getUserAgent(caller));
            return;
        }
        String fallback = clientUserAgentValue != null && isValidUserAgentText(clientUserAgentValue)
                ? clientUserAgentValue : configuredUserAgent;
        String effective = caller == null ? fallback : (isValidUserAgentText(caller) ? caller : configuredUserAgent);
        if (endpointSource == null && productVersion == null) {
            headers.put("user-agent", assembleUserAgentValue(effective, asyncCall, credentialType, credentialPath));
            return;
        }
        headers.put("user-agent", assembleUserAgentValueWithMetadata(effective, asyncCall, credentialType,
                credentialPath, endpointSource, productVersion));
    }

    /**
     * <b>description</b> :
     * <p>Version of this darabonba-openapi package reported as the {@code d} official field.</p>
     */
    static final String OPENAPI_CORE_VERSION = loadCoreVersion(Client.class.getClassLoader());

    static String loadCoreVersion(ClassLoader loader) {
        try (java.io.InputStream input = loader.getResourceAsStream("com/aliyun/teaopenapi/sdk-ua/core.properties")) {
            if (input != null) {
                java.util.Properties properties = new java.util.Properties();
                properties.load(input);
                String version = properties.getProperty("sdk.project.version", "").trim();
                if (version.startsWith("v")) {
                    version = version.substring(1);
                }
                if (version.matches("[0-9][A-Za-z0-9._+-]{0,127}")) {
                    return version;
                }
            }
        } catch (java.io.IOException | RuntimeException ignored) {
            // Optional metadata must not prevent a request when a repackaged resource is unreadable.
        }
        return "u";
    }

    /**
     * <b>description</b> :
     * <p>Official ACUA fields. The {@code d} field carries the real package version
     * without a leading {@code v}.</p>
     *
     * @return official field map
     */
    private static java.util.Map<String, String> officialUserAgentFields() {
        return officialUserAgentFields("u", null, null);
    }

    private static final String[][] AGENT_RULES = new String[][] {
            {"AUGMENT_AGENT", "a"}, {"CLAUDECODE", "b"}, {"CLAUDE_CODE", "b"},
            {"CURSOR_AGENT", "c"}, {"CODEX_SHELL", "d"}, {"CODEX_SANDBOX", "d"},
            {"ANTIGRAVITY_AGENT", "e"}, {"AMP_CURRENT_THREAD_ID", "f"},
            {"DSH_SHELL", "h"}, {"MAVIS_SESSION_TRANSFER_CLIENT", "i"},
            {"GEMINI_CLI", "j"}, {"HERMES_AGENT", "k"}, {"CLINE_ACTIVE", "l"},
            {"KIMI_AGENT_CLIENT_ID", "m"}, {"ALIBABA_CLOUD_OPEN_AGENT", "n"},
            {"OPENCODE", "o"}, {"OPENCODE_CLIENT", "o"}, {"PI_CODING_AGENT", "p"},
            {"QODER_AGENT", "q"},
            {"QODER_CLI", "r"}, {"QODERCN_CLI", "r"}, {"QWENPAW_LOG_LEVEL", "s"},
            {"TRAE_BRAND_NAME", "t"}, {"KIRO_SESSION_ID", "v"},
            {"WORKBUDDY_APP_NAME", "w"}, {"COPILOT_CLI", "x"},
            {"QWENWORK_BASE_URL", "y"}, {"QODERWORK_EXECUTION_ENV", "y"},
            {"ZCODE_APP_VERSION", "z"},
    };

    private static String detectedAgents() {
        return detectedAgents(System.getenv());
    }

    private static final java.util.regex.Pattern AGENT_NON_SPACE =
            java.util.regex.Pattern.compile("\\P{IsWhite_Space}");

    private static String detectedAgents(java.util.Map<String, String> env) {
        java.util.TreeSet<String> codes = new java.util.TreeSet<String>();
        for (String[] rule : AGENT_RULES) {
            String value = env.get(rule[0]);
            if (value != null && AGENT_NON_SPACE.matcher(value).find()) {
                codes.add(rule[1]);
            }
        }
        if (codes.isEmpty()) {
            String agent = env.get("AGENT");
            return agent != null && AGENT_NON_SPACE.matcher(agent).find() ? "g" : "u";
        }
        StringBuilder out = new StringBuilder();
        for (String code : codes) {
            if (out.length() > 0) {
                out.append(",");
            }
            out.append(code);
        }
        return out.toString();
    }

    private static String credentialPath(String typeName, String providerName) {
        return credentialPath(typeName, providerName, null);
    }

    /**
     * Prefer the credential path reported by the same acquisition snapshot that
     * signed this request. Without a snapshot the path degrades to the actual
     * authentication type; provider names are never encoded, because a name only
     * describes the configured source, not the material or action that ran.
     */
    private static final java.util.regex.Pattern CREDENTIAL_PATH_START = java.util.regex.Pattern.compile(
            "(?:[pecsxu],o|[pejsciokhxmu]),(?:(?:oi|[atbdyz])|(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))");
    private static final java.util.regex.Pattern CREDENTIAL_PATH_STEP =
            java.util.regex.Pattern.compile(",(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz]))");

    private static boolean isCredentialPath(String path) {
        if (path == null) {
            return false;
        }
        if ("u".equals(path) || "n".equals(path)) {
            return true;
        }
        java.util.regex.Matcher start = CREDENTIAL_PATH_START.matcher(path);
        if (!start.lookingAt()) {
            return false;
        }
        int offset = start.end();
        java.util.regex.Matcher step = CREDENTIAL_PATH_STEP.matcher(path);
        while (offset < path.length()) {
            if (!step.region(offset, path.length()).lookingAt()) {
                return false;
            }
            offset = step.end();
        }
        return true;
    }

    private static String credentialPath(String typeName, String providerName, String credentialPathSnapshot) {
        if ("anonymous".equals(typeName) || "none".equals(typeName)) {
            return "n";
        }
        if (isCredentialPath(credentialPathSnapshot)) {
            return credentialPathSnapshot;
        }
        java.util.Map<String, String> mapping = new java.util.HashMap<String, String>();
        mapping.put("access_key", "u,a");
        mapping.put("sts", "u,t");
        mapping.put("bearer", "u,b");
        mapping.put("id_token", "u,d");
        mapping.put("ecs_ram_role", "i,f,t");
        mapping.put("instance", "i,f,t");
        mapping.put("instance_metadata", "i,f,t");
        mapping.put("ram_role_arn", "u,r,t");
        mapping.put("oidc_role_arn", "u,w,t");
        mapping.put("rsa_key_pair", "u,q,a");
        mapping.put("credentials_uri", "h,t");
        mapping.put("credential_uri", "h,t");
        mapping.put("cloud_sso", "u,l,t");
        mapping.put("oauth", "u,v,t");
        if ("anonymous".equals(typeName) || "none".equals(typeName)) {
            return "n";
        }
        String mapped = mapping.get(typeName);
        return mapped == null ? "u" : mapped;
    }

    /**
     * Read the acquisition path carried by the same credential snapshot that
     * signs the request. credentials-java 1.0.8 exposes the field and reports
     * the static parameter source (for example {@code p,t}); older artifacts
     * predate the field, so the accessor is read reflectively and a producer
     * without it yields {@code null}, leaving the actual-type fallback.
     */
    private static String credentialPathFromSnapshot(Object credentialModel) {
        if (credentialModel == null) {
            return null;
        }
        try {
            java.lang.reflect.Method getter = credentialModel.getClass().getMethod("getCredentialPath");
            Object value = getter.invoke(credentialModel);
            if (value instanceof String) {
                return (String) value;
            }
        } catch (Exception ignored) {
            // Older released artifact: fall through to the field, then to inference.
        }
        try {
            java.lang.reflect.Field field = credentialModel.getClass().getField("credentialPath");
            Object value = field.get(credentialModel);
            if (value instanceof String) {
                return (String) value;
            }
        } catch (Exception ignored) {
            // No snapshot path available from this producer.
        }
        return null;
    }

    private String credentialTypeForAuthType(java.util.Map<String, String> headers, String authType, String uaCredentialType) throws Exception {
        if (!com.aliyun.teautil.Common.equalString(authType, "Anonymous")) {
            return uaCredentialType;
        }
        if (headers != null) {
            for (String key : new java.util.ArrayList<String>(headers.keySet())) {
                if (key == null) {
                    continue;
                }
                String value = headers.get(key);
                if (value == null || value.isEmpty()) {
                    continue;
                }
                if (key.equalsIgnoreCase("x-acs-zero-trust-idtoken")) {
                    return "id_token";
                }
                if (key.equalsIgnoreCase("authorization")
                        && value.toLowerCase(java.util.Locale.ROOT).startsWith("bearer ")) {
                    return "bearer";
                }
            }
        }
        return "anonymous";
    }

    private static java.util.Map<String, String> officialUserAgentFields(String asyncCall, String credentialType, String providerName) {
        return officialUserAgentFields(asyncCall, credentialType, providerName, null);
    }

    private static java.util.Map<String, String> officialUserAgentFields(String asyncCall, String credentialType,
            String providerName, String credentialPathSnapshot) {
        java.util.Map<String, String> fields = new java.util.LinkedHashMap<String, String>();
        fields.put("l", "Java/" + System.getProperty("java.version"));
        fields.put("d", "openapi-core@" + OPENAPI_CORE_VERSION);
        // This line generates the SDK V1 entry, so the generation field is 1.
        fields.put("sg", "1");
        fields.put("a", detectedAgents());
        fields.put("ac", asyncCall == null || asyncCall.isEmpty() ? "u" : asyncCall);
        fields.put("cp", credentialPath(credentialType, providerName, credentialPathSnapshot));
        return fields;
    }

    /**
     * Official keys whose values are comma separated lists; commas are structural.
     */
    private static final java.util.Set<String> userAgentListFields = new java.util.HashSet<String>(
            java.util.Arrays.asList("a", "f", "cp"));

    /**
     * Official keys whose values are single enum codes reported as "u" when unknown.
     */
    private static final java.util.Set<String> userAgentEnumFields = new java.util.HashSet<String>(
            java.util.Arrays.asList("sg", "cs", "cm", "ac", "ep"));

    /**
     * Report whether text can be written into a User-Agent segment: it must not
     * contain Unicode control characters or unpaired surrogates.
     */
    private static boolean isValidUserAgentText(String value) {
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (Character.isHighSurrogate(current)) {
                if (i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1))) {
                    return false;
                }
                i++;
                continue;
            }
            if (Character.isLowSurrogate(current)) {
                return false;
            }
            if (Character.getType(current) == Character.CONTROL) {
                return false;
            }
        }
        return true;
    }

    private static String formatUserAgentFields(java.util.Map<String, String> fields) {
        java.util.List<String> keys = new java.util.ArrayList<String>(fields.keySet());
        java.util.Collections.sort(keys);
        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            String value = fields.get(key);
            if (key == null || key.isEmpty() || value == null || value.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(";");
            }
            int pairStart = sb.length();
            sb.append(key).append("=");
            if (!appendUserAgentOfficialValue(sb, key, value)) {
                if (userAgentEnumFields.contains(key)) {
                    sb.append('u');
                } else {
                    sb.setLength(pairStart);
                    if (sb.length() > 0 && sb.charAt(sb.length() - 1) == ';') {
                        sb.setLength(sb.length() - 1);
                    }
                }
            }
        }
        return sb.toString();
    }

    private static boolean appendUserAgentOfficialValue(StringBuilder sb, String key, String value) {
        if (userAgentListFields.contains(key)) {
            String[] parts = value.split(",", -1);
            for (String part : parts) {
                if (!isValidUserAgentText(part)) {
                    return false;
                }
            }
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) {
                    sb.append(',');
                }
                appendUserAgentFieldValue(sb, parts[i]);
            }
            return true;
        }
        if (!isValidUserAgentText(value)) {
            return false;
        }
        appendUserAgentFieldValue(sb, value);
        return true;
    }

    private static String encodeUserAgentCaller(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            int cp = value.codePointAt(i);
            if (Character.charCount(cp) == 2) {
                i++;
            }
            switch (cp) {
                case '%': sb.append("%25"); continue;
                case '(': sb.append("%28"); continue;
                case ')': sb.append("%29"); continue;
                case '\\': sb.append("%5C"); continue;
                default: break;
            }
            if (cp >= 0x20 && cp <= 0x7E) {
                sb.append((char) cp);
            } else {
                appendPercentBytes(sb, new String(Character.toChars(cp)));
            }
        }
        return sb.toString();
    }

    private static void appendUserAgentFieldValue(StringBuilder sb, String value) {
        byte[] bytes = value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        for (byte b : bytes) {
            int code = b & 0xFF;
            if (isUserAgentFieldLiteral(code)) {
                sb.append((char) code);
            } else {
                sb.append('%').append(Character.toUpperCase(Character.forDigit((code >> 4) & 0xF, 16)))
                        .append(Character.toUpperCase(Character.forDigit(code & 0xF, 16)));
            }
        }
    }

    private static boolean isUserAgentFieldLiteral(int code) {
        if (code >= 'a' && code <= 'z') return true;
        if (code >= 'A' && code <= 'Z') return true;
        if (code >= '0' && code <= '9') return true;
        return "._~:/+@-".indexOf(code) >= 0;
    }

    private static void appendPercentBytes(StringBuilder sb, String text) {
        byte[] bytes = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        for (byte b : bytes) {
            int code = b & 0xFF;
            sb.append('%').append(Character.toUpperCase(Character.forDigit((code >> 4) & 0xF, 16)))
                    .append(Character.toUpperCase(Character.forDigit(code & 0xF, 16)));
        }
    }

    public String getUserAgent() throws Exception {
        String userAgent = com.aliyun.teautil.Common.getUserAgent(_userAgent);
        return userAgent;
    }

    /**
     * <b>description</b> :
     * <p>Get accesskey id by using credential</p>
     * @return accesskey id
     */
    public String getAccessKeyId() throws Exception {
        if (com.aliyun.teautil.Common.isUnset(_credential)) {
            return "";
        }

        String accessKeyId = _credential.getAccessKeyId();
        return accessKeyId;
    }

    /**
     * <b>description</b> :
     * <p>Get accesskey secret by using credential</p>
     * @return accesskey secret
     */
    public String getAccessKeySecret() throws Exception {
        if (com.aliyun.teautil.Common.isUnset(_credential)) {
            return "";
        }

        String secret = _credential.getAccessKeySecret();
        return secret;
    }

    /**
     * <b>description</b> :
     * <p>Get security token by using credential</p>
     * @return security token
     */
    public String getSecurityToken() throws Exception {
        if (com.aliyun.teautil.Common.isUnset(_credential)) {
            return "";
        }

        String token = _credential.getSecurityToken();
        return token;
    }

    /**
     * <b>description</b> :
     * <p>Get bearer token by credential</p>
     * @return bearer token
     */
    public String getBearerToken() throws Exception {
        if (com.aliyun.teautil.Common.isUnset(_credential)) {
            return "";
        }

        String token = _credential.getBearerToken();
        return token;
    }

    /**
     * <b>description</b> :
     * <p>Get credential type by credential</p>
     * @return credential type e.g. access_key
     */
    public String getType() throws Exception {
        if (com.aliyun.teautil.Common.isUnset(_credential)) {
            return "";
        }

        String authType = _credential.getType();
        return authType;
    }

    /**
     * <b>description</b> :
     * <p>If inputValue is not null, return it or return defaultValue</p>
     * 
     * @param inputValue users input value
     * @param defaultValue default value
     * @return the final result
     */
    public static Object defaultAny(Object inputValue, Object defaultValue) throws Exception {
        if (com.aliyun.teautil.Common.isUnset(inputValue)) {
            return defaultValue;
        }

        return inputValue;
    }

    /**
     * <b>description</b> :
     * <p>If the endpointRule and config.endpoint are empty, throw error</p>
     * 
     * @param config config contains the necessary information to create a client
     */
    public void checkConfig(com.aliyun.teaopenapi.models.Config config) throws Exception {
        if (com.aliyun.teautil.Common.empty(_endpointRule) && com.aliyun.teautil.Common.empty(config.endpoint)) {
            throw new TeaException(TeaConverter.buildMap(
                new TeaPair("code", "ParameterMissing"),
                new TeaPair("message", "'config.endpoint' can not be empty")
            ));
        }

    }

    /**
     * <b>description</b> :
     * <p>set gateway client</p>
     * 
     * @param spi .
     */
    public void setGatewayClient(com.aliyun.gateway.spi.Client spi) throws Exception {
        this._spi = spi;
    }

    /**
     * <b>description</b> :
     * <p>set RPC header for debug</p>
     * 
     * @param headers headers for debug, this header can be used only once.
     */
    public void setRpcHeaders(java.util.Map<String, String> headers) throws Exception {
        this._headers = headers;
    }

    /**
     * <b>description</b> :
     * <p>get RPC header for debug</p>
     */
    public java.util.Map<String, String> getRpcHeaders() throws Exception {
        java.util.Map<String, String> headers = _headers;
        this._headers = null;
        return headers;
    }

    /**
     * Align with Python/TS default {@code maxDelay}: never wait more than 120s on a single backoff.
     */
    private static final int DEFAULT_MAX_RETRY_AFTER_MS = 120000;

    /**
     * Parse {@code x-acs-retry-after} (milliseconds). Missing, empty, invalid or {@code <= 0} → null.
     */
    private static Long getThrottlingTimeLeft(java.util.Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return null;
        }
        String raw = null;
        for (java.util.Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && "x-acs-retry-after".equalsIgnoreCase(entry.getKey())) {
                raw = entry.getValue();
                break;
            }
        }
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            long value = Long.parseLong(trimmed);
            if (value <= 0) {
                return null;
            }
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean isAutoretryEnabled(com.aliyun.teautil.models.RuntimeOptions runtime) {
        return runtime != null && Boolean.TRUE.equals(runtime.autoretry);
    }

    /**
     * HTTP 4xx/5xx stay {@link TeaException}. Retry is decided internally and never mutates exception data.
     *
     * @return wait milliseconds when autoretry is on and the header is a positive integer; otherwise null
     */
    private static Integer resolveThrottlingWait(TeaResponse response, com.aliyun.teautil.models.RuntimeOptions runtime) {
        if (!isAutoretryEnabled(runtime)) {
            return null;
        }
        Long retryAfter = getThrottlingTimeLeft(response == null ? null : response.headers);
        if (retryAfter == null) {
            return null;
        }
        if (retryAfter.longValue() > DEFAULT_MAX_RETRY_AFTER_MS) {
            return Integer.valueOf(DEFAULT_MAX_RETRY_AFTER_MS);
        }
        return Integer.valueOf(retryAfter.intValue());
    }

    /**
     * Prefer server {@code x-acs-retry-after} (ms, capped); otherwise existing RuntimeOptions backoff.
     */
    private static int resolveBackoffTime(Object backoff, int retryTimes, Integer retryAfterMs) {
        if (retryAfterMs != null && retryAfterMs.intValue() > 0) {
            return retryAfterMs.intValue();
        }
        return Tea.getBackoffTime(backoff, retryTimes);
    }

    /**
     * HTTP / throttling errors stay {@link TeaException} so {@code catch (TeaException)} and
     * {@code Tea.isRetryable} keep 1.x meaning. Network {@link TeaRetryableException} still becomes
     * {@link TeaUnretryableException}.
     */
    private static RuntimeException retriesExhausted(TeaRequest lastRequest, Exception lastException) {
        if (lastException instanceof TeaException && !(lastException instanceof TeaRetryableException)) {
            return (TeaException) lastException;
        }
        if (lastException == null) {
            return new TeaUnretryableException(lastRequest);
        }
        return new TeaUnretryableException(lastRequest, lastException);
    }

    /**
     * Credential handed to the SPI gateway after one acquisition so signing and
     * the User-Agent {@code cp} snapshot come from the same credential material.
     */
    private static final class FrozenCredential extends com.aliyun.credentials.Client {
        private final com.aliyun.credentials.models.CredentialModel model;

        FrozenCredential(com.aliyun.credentials.models.CredentialModel model) {
            super((com.aliyun.credentials.provider.AlibabaCloudCredentialsProvider) null);
            this.model = model;
        }

        @Override
        public com.aliyun.credentials.models.CredentialModel getCredential() {
            return model;
        }

        @Override
        public String getAccessKeyId() {
            return model == null ? null : model.accessKeyId;
        }

        @Override
        public String getAccessKeySecret() {
            return model == null ? null : model.accessKeySecret;
        }

        @Override
        public String getSecurityToken() {
            return model == null ? null : model.securityToken;
        }

        @Override
        public String getType() {
            return model == null ? null : model.type;
        }

        @Override
        public String getBearerToken() {
            return model == null ? null : model.bearerToken;
        }
    }
}
