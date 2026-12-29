// This file is auto-generated, don't edit it. Thanks.

using AlibabaCloud.OpenApiClient.Internal;
using System;
using System.IO;
using System.Collections;
using System.Collections.Generic;
using System.Threading.Tasks;
using Darabonba.Utils;
using CredentialClient = Aliyun.Credentials.Client;
using SPIClient = AlibabaCloud.GatewaySpi.Client;
using AlibabaCloud.OpenApiClient.Models;
using AlibabaCloud.GatewaySpi.Models;
using AlibabaCloud.OpenApiClient.Exceptions;
using System.Threading;
using Aliyun.Credentials.Models;
using Aliyun.Credentials.Provider;

namespace AlibabaCloud.OpenApiClient
{
    public class Client 
    {
        protected string _endpoint;
        protected string _regionId;
        protected string _protocol;
        protected string _method;
        protected string _userAgent;
        protected string _endpointRule;
        protected Dictionary<string, string> _endpointMap;
        protected string _suffix;
        protected string _endpointSuffix;
        protected int? _readTimeout;
        protected int? _connectTimeout;
        protected string _httpProxy;
        protected string _httpsProxy;
        protected string _socks5Proxy;
        protected string _socks5NetWork;
        protected string _noProxy;
        protected string _network;
        protected string _productId;
        protected int? _maxIdleConns;
        protected string _endpointType;
        protected string _openPlatformEndpoint;
        protected string _ossPrivateUrl;
        protected CredentialClient _credential;
        protected string _signatureVersion;
        protected string _signatureAlgorithm;
        protected Dictionary<string, string> _headers;
        protected SPIClient _spi;
        protected GlobalParameters _globalParameters;
        protected string _key;
        protected string _cert;
        protected string _ca;
        protected bool? _disableHttp2;
        protected bool? _disableSdkUserAgentInsights;

        protected Darabonba.RetryPolicy.RetryOptions _retryOptions;
        protected string _tlsMinVersion;
        protected AttributeMap _attributeMap;
        protected bool? _ipv4Only;

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Init client with Config</para>
        /// </description>
        /// 
        /// <param name="config">
        /// config contains the necessary information to create a client
        /// </param>
        public Client(AlibabaCloud.OpenApiClient.Models.Config config)
        {
            if (config.IsNull())
            {
                throw new ClientException
                {
                    Code = "ParameterMissing",
                    Message = "'config' can not be unset",
                };
            }
            this._attributeMap = new AttributeMap
            {
                Key = new Dictionary<string, string>()
            };
            if (base.GetType() == typeof(Client))
            {
                this._attributeMap.Key["productVersion"] = "n";
                this._attributeMap.Key["endpointSource"] = string.IsNullOrEmpty(config.Endpoint) ? "u" : "p";
            }
            if ((!config.AccessKeyId.IsNull() && config.AccessKeyId != "") && (!config.AccessKeySecret.IsNull() && config.AccessKeySecret != ""))
            {
                if (!config.SecurityToken.IsNull() && config.SecurityToken != "")
                {
                    config.Type = "sts";
                }
                else
                {
                    config.Type = "access_key";
                }
                Aliyun.Credentials.Models.Config credentialConfig = new Aliyun.Credentials.Models.Config
                {
                    AccessKeyId = config.AccessKeyId,
                    Type = config.Type,
                    AccessKeySecret = config.AccessKeySecret,
                };
                credentialConfig.SecurityToken = config.SecurityToken;
                this._credential = new CredentialClient(credentialConfig);
            }
            else if (!config.BearerToken.IsNull() && config.BearerToken != "")
            {
                Aliyun.Credentials.Models.Config cc = new Aliyun.Credentials.Models.Config
                {
                    Type = "bearer",
                    BearerToken = config.BearerToken,
                };
                this._credential = new CredentialClient(cc);
            }
            else if (!config.Credential.IsNull())
            {
                this._credential = config.Credential;
            }
            this._endpoint = config.Endpoint;
            this._endpointType = config.EndpointType;
            this._ossPrivateUrl = config.OssPrivateUrl;
            this._network = config.Network;
            this._suffix = config.Suffix;
            if (string.IsNullOrEmpty(config.EndpointSuffix))
            {
                this._endpointSuffix = Environment.GetEnvironmentVariable("ALIBABA_CLOUD_ENDPOINT_SUFFIX");
            }
            else
            {
                this._endpointSuffix = config.EndpointSuffix;
            }
            this._protocol = config.Protocol;
            this._method = config.Method;
            this._regionId = config.RegionId;
            this._userAgent = config.UserAgent;
            this._readTimeout = config.ReadTimeout;
            this._connectTimeout = config.ConnectTimeout;
            this._httpProxy = config.HttpProxy;
            this._httpsProxy = config.HttpsProxy;
            this._noProxy = config.NoProxy;
            this._socks5Proxy = config.Socks5Proxy;
            this._socks5NetWork = config.Socks5NetWork;
            this._maxIdleConns = config.MaxIdleConns;
            this._signatureVersion = config.SignatureVersion;
            this._signatureAlgorithm = config.SignatureAlgorithm;
            this._globalParameters = config.GlobalParameters;
            this._key = config.Key;
            this._cert = config.Cert;
            this._ca = config.Ca;
            this._disableHttp2 = config.DisableHttp2;
            this._disableSdkUserAgentInsights = config.DisableSdkUserAgentInsights;
            this._retryOptions = config.RetryOptions;
            this._tlsMinVersion = config.TlsMinVersion;
            this._ipv4Only = config.Ipv4Only;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public Dictionary<string, object> DoRPCRequest(string action, string version, string protocol, string method, string authType, string bodyType, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        Thread.Sleep(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    request_.Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, protocol);
                    request_.Method = method;
                    request_.Pathname = "/";
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        new Dictionary<string, string>()
                        {
                            {"Action", action},
                            {"Format", "json"},
                            {"Version", version},
                            {"Timestamp", Utils.GetTimestamp()},
                            {"SignatureNonce", Utils.GetNonce()},
                        },
                        globalQueries,
                        extendsQueries,
                        request.Query
                    );
                    Dictionary<string, string> headers = GetRpcHeaders();
                    if (headers.IsNull())
                    {
                        // endpoint is setted in product client
                        request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            new Dictionary<string, string>()
                            {
                                {"host", EndpointForRequest(request)},
                                {"x-acs-version", version},
                                {"x-acs-action", action},
                            },
                            globalHeaders,
                            extendsHeaders,
                            request.Headers
                        );
                    }
                    else
                    {
                        request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            new Dictionary<string, string>()
                            {
                                {"host", EndpointForRequest(request)},
                                {"x-acs-version", version},
                                {"x-acs-action", action},
                            },
                            globalHeaders,
                            extendsHeaders,
                            request.Headers,
                            headers
                        );
                    }
                    Utils.ApplyRetryHeaders(request_.Headers, _retriesAttempted, backoffTime);
                    if (!request.Body.IsNull())
                    {
                        Dictionary<string, object> m = (Dictionary<string, object>)(request.Body);
                        Dictionary<string, object> tmp = Darabonba.Core.ToObject(Utils.Query(m));
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(Darabonba.Utils.FormUtils.ToFormString(tmp));
                        request_.Headers["content-type"] = "application/x-www-form-urlencoded";
                    }
                    if (authType == "Anonymous")
                    {
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, null, null, UserAgentEndpointSource(request), UserAgentProductVersion());
                    }
                    if (authType != "Anonymous")
                    {
                        if (_credential.IsNull())
                        {
                            throw new ClientException
                            {
                                Code = "InvalidCredentials",
                                Message = "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.",
                            };
                        }
                        CredentialModel credentialModel = this._credential.GetCredential();
                        if (!credentialModel.ProviderName.IsNull())
                        {
                            request_.Headers["x-acs-credentials-provider"] = credentialModel.ProviderName;
                        }
                        string credentialType = credentialModel.Type;
                        string credentialPath = UseragentClient.CredentialPathOf(credentialModel);
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, credentialType, credentialPath, UserAgentEndpointSource(request), UserAgentProductVersion());
                        if (credentialType == "bearer")
                        {
                            string bearerToken = credentialModel.BearerToken;
                            request_.Query["BearerToken"] = bearerToken;
                            request_.Query["SignatureType"] = "BEARERTOKEN";
                        }
                        else if (credentialType == "id_token")
                        {
                            string idToken = credentialModel.SecurityToken;
                            request_.Headers["x-acs-zero-trust-idtoken"] = idToken;
                        }
                        else
                        {
                            string accessKeyId = credentialModel.AccessKeyId;
                            string accessKeySecret = credentialModel.AccessKeySecret;
                            string securityToken = credentialModel.SecurityToken;
                            if (!securityToken.IsNull() && securityToken != "")
                            {
                                request_.Query["SecurityToken"] = securityToken;
                            }
                            request_.Query["SignatureMethod"] = "HMAC-SHA1";
                            request_.Query["SignatureVersion"] = "1.0";
                            request_.Query["AccessKeyId"] = accessKeyId;
                            Dictionary<string, object> t = null;
                            if (!request.Body.IsNull())
                            {
                                t = (Dictionary<string, object>)(request.Body);
                            }
                            Dictionary<string, string> signedParam = Darabonba.Utils.ConverterUtils.Merge<string>
                            (
                                request_.Query,
                                Utils.Query(t)
                            );
                            request_.Query["Signature"] = Utils.GetRPCSignature(signedParam, request_.Method, accessKeySecret);
                        }
                    }
                    _lastRequest = request_;
                    Darabonba.Response response_ = Darabonba.Core.DoAction(request_, runtime_);
                    _lastResponse = response_;

                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        object _res = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> err = (Dictionary<string, object>)(_res);
                        object requestId = Darabonba.Core.GetDefaultValue(err.Get("RequestId"), err.Get("requestId"));
                        object code = Darabonba.Core.GetDefaultValue(err.Get("Code"), err.Get("code"));
                        long? retryAfter = Utils.GetThrottlingTimeLeft(response_.Headers);
                        if (retryAfter != null)
                        {
                            throw new ThrottlingException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                RetryAfter = retryAfter,
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                        else if ((response_.StatusCode >= 400) && (response_.StatusCode < 500))
                        {
                            throw new ClientException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                AccessDeniedDetail = GetAccessDeniedDetail(err),
                                RequestId = "" + requestId,
                            };
                        }
                        else
                        {
                            throw new ServerException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                    }
                    if (bodyType == "binary")
                    {
                        Dictionary<string, object> resp = new Dictionary<string, object>
                        {
                            {"body", response_.Body},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                        return resp;
                    }
                    else if (bodyType == "byte")
                    {
                        byte[] byt = Darabonba.Utils.StreamUtils.ReadAsBytes(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", byt},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "string")
                    {
                        string _str = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", _str},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "json")
                    {
                        object obj = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> res = (Dictionary<string, object>)(obj);
                        return new Dictionary<string, object>
                        {
                            {"body", res},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "array")
                    {
                        object arr = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", arr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public async Task<Dictionary<string, object>> DoRPCRequestAsync(string action, string version, string protocol, string method, string authType, string bodyType, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        await Task.Delay(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    request_.Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, protocol);
                    request_.Method = method;
                    request_.Pathname = "/";
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        new Dictionary<string, string>()
                        {
                            {"Action", action},
                            {"Format", "json"},
                            {"Version", version},
                            {"Timestamp", Utils.GetTimestamp()},
                            {"SignatureNonce", Utils.GetNonce()},
                        },
                        globalQueries,
                        extendsQueries,
                        request.Query
                    );
                    Dictionary<string, string> headers = GetRpcHeaders();
                    if (headers.IsNull())
                    {
                        // endpoint is setted in product client
                        request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            new Dictionary<string, string>()
                            {
                                {"host", EndpointForRequest(request)},
                                {"x-acs-version", version},
                                {"x-acs-action", action},
                            },
                            globalHeaders,
                            extendsHeaders,
                            request.Headers
                        );
                    }
                    else
                    {
                        request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            new Dictionary<string, string>()
                            {
                                {"host", EndpointForRequest(request)},
                                {"x-acs-version", version},
                                {"x-acs-action", action},
                            },
                            globalHeaders,
                            extendsHeaders,
                            request.Headers,
                            headers
                        );
                    }
                    Utils.ApplyRetryHeaders(request_.Headers, _retriesAttempted, backoffTime);
                    if (!request.Body.IsNull())
                    {
                        Dictionary<string, object> m = (Dictionary<string, object>)(request.Body);
                        Dictionary<string, object> tmp = Darabonba.Core.ToObject(Utils.Query(m));
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(Darabonba.Utils.FormUtils.ToFormString(tmp));
                        request_.Headers["content-type"] = "application/x-www-form-urlencoded";
                    }
                    if (authType == "Anonymous")
                    {
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, null, null, UserAgentEndpointSource(request), UserAgentProductVersion());
                    }
                    if (authType != "Anonymous")
                    {
                        if (_credential.IsNull())
                        {
                            throw new ClientException
                            {
                                Code = "InvalidCredentials",
                                Message = "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.",
                            };
                        }
                        CredentialModel credentialModel = await this._credential.GetCredentialAsync();
                        if (!credentialModel.ProviderName.IsNull())
                        {
                            request_.Headers["x-acs-credentials-provider"] = credentialModel.ProviderName;
                        }
                        string credentialType = credentialModel.Type;
                        string credentialPath = UseragentClient.CredentialPathOf(credentialModel);
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, credentialType, credentialPath, UserAgentEndpointSource(request), UserAgentProductVersion());
                        if (credentialType == "bearer")
                        {
                            string bearerToken = credentialModel.BearerToken;
                            request_.Query["BearerToken"] = bearerToken;
                            request_.Query["SignatureType"] = "BEARERTOKEN";
                        }
                        else if (credentialType == "id_token")
                        {
                            string idToken = credentialModel.SecurityToken;
                            request_.Headers["x-acs-zero-trust-idtoken"] = idToken;
                        }
                        else
                        {
                            string accessKeyId = credentialModel.AccessKeyId;
                            string accessKeySecret = credentialModel.AccessKeySecret;
                            string securityToken = credentialModel.SecurityToken;
                            if (!securityToken.IsNull() && securityToken != "")
                            {
                                request_.Query["SecurityToken"] = securityToken;
                            }
                            request_.Query["SignatureMethod"] = "HMAC-SHA1";
                            request_.Query["SignatureVersion"] = "1.0";
                            request_.Query["AccessKeyId"] = accessKeyId;
                            Dictionary<string, object> t = null;
                            if (!request.Body.IsNull())
                            {
                                t = (Dictionary<string, object>)(request.Body);
                            }
                            Dictionary<string, string> signedParam = Darabonba.Utils.ConverterUtils.Merge<string>
                            (
                                request_.Query,
                                Utils.Query(t)
                            );
                            request_.Query["Signature"] = Utils.GetRPCSignature(signedParam, request_.Method, accessKeySecret);
                        }
                    }
                    _lastRequest = request_;
                    Darabonba.Response response_ = await Darabonba.Core.DoActionAsync(request_, runtime_);
                    _lastResponse = response_;

                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        object _res = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> err = (Dictionary<string, object>)(_res);
                        object requestId = Darabonba.Core.GetDefaultValue(err.Get("RequestId"), err.Get("requestId"));
                        object code = Darabonba.Core.GetDefaultValue(err.Get("Code"), err.Get("code"));
                        long? retryAfter = Utils.GetThrottlingTimeLeft(response_.Headers);
                        if (retryAfter != null)
                        {
                            throw new ThrottlingException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                RetryAfter = retryAfter,
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                        else if ((response_.StatusCode >= 400) && (response_.StatusCode < 500))
                        {
                            throw new ClientException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                AccessDeniedDetail = GetAccessDeniedDetail(err),
                                RequestId = "" + requestId,
                            };
                        }
                        else
                        {
                            throw new ServerException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                    }
                    if (bodyType == "binary")
                    {
                        Dictionary<string, object> resp = new Dictionary<string, object>
                        {
                            {"body", response_.Body},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                        return resp;
                    }
                    else if (bodyType == "byte")
                    {
                        byte[] byt = Darabonba.Utils.StreamUtils.ReadAsBytes(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", byt},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "string")
                    {
                        string _str = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", _str},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "json")
                    {
                        object obj = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> res = (Dictionary<string, object>)(obj);
                        return new Dictionary<string, object>
                        {
                            {"body", res},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "array")
                    {
                        object arr = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", arr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="pathname">
        /// pathname of every api
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public Dictionary<string, object> DoROARequest(string action, string version, string protocol, string method, string authType, string pathname, string bodyType, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        Thread.Sleep(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    request_.Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, protocol);
                    request_.Method = method;
                    request_.Pathname = pathname;
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        new Dictionary<string, string>()
                        {
                            {"date", Utils.GetDateUTCString()},
                            {"host", EndpointForRequest(request)},
                            {"accept", "application/json"},
                            {"x-acs-signature-nonce", Utils.GetNonce()},
                            {"x-acs-signature-method", "HMAC-SHA1"},
                            {"x-acs-signature-version", "1.0"},
                            {"x-acs-version", version},
                            {"x-acs-action", action},
                        },
                        globalHeaders,
                        extendsHeaders,
                        request.Headers
                    );
                    Utils.ApplyRetryHeaders(request_.Headers, _retriesAttempted, backoffTime);
                    if (!request.Body.IsNull())
                    {
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(Darabonba.Utils.JSONUtils.SerializeObject(request.Body));
                        request_.Headers["content-type"] = "application/json; charset=utf-8";
                    }
                    request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        globalQueries,
                        extendsQueries
                    );
                    if (!request.Query.IsNull())
                    {
                        request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            request_.Query,
                            request.Query
                        );
                    }
                    if (authType == "Anonymous")
                    {
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, null, null, UserAgentEndpointSource(request), UserAgentProductVersion());
                    }
                    if (authType != "Anonymous")
                    {
                        if (_credential.IsNull())
                        {
                            throw new ClientException
                            {
                                Code = "InvalidCredentials",
                                Message = "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.",
                            };
                        }
                        CredentialModel credentialModel = this._credential.GetCredential();
                        if (!credentialModel.ProviderName.IsNull())
                        {
                            request_.Headers["x-acs-credentials-provider"] = credentialModel.ProviderName;
                        }
                        string credentialType = credentialModel.Type;
                        string credentialPath = UseragentClient.CredentialPathOf(credentialModel);
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, credentialType, credentialPath, UserAgentEndpointSource(request), UserAgentProductVersion());
                        if (credentialType == "bearer")
                        {
                            string bearerToken = credentialModel.BearerToken;
                            request_.Headers["x-acs-bearer-token"] = bearerToken;
                            request_.Headers["x-acs-signature-type"] = "BEARERTOKEN";
                        }
                        else if (credentialType == "id_token")
                        {
                            string idToken = credentialModel.SecurityToken;
                            request_.Headers["x-acs-zero-trust-idtoken"] = idToken;
                        }
                        else
                        {
                            string accessKeyId = credentialModel.AccessKeyId;
                            string accessKeySecret = credentialModel.AccessKeySecret;
                            string securityToken = credentialModel.SecurityToken;
                            if (!securityToken.IsNull() && securityToken != "")
                            {
                                request_.Headers["x-acs-accesskey-id"] = accessKeyId;
                                request_.Headers["x-acs-security-token"] = securityToken;
                            }
                            string stringToSign = Utils.GetStringToSign(request_);
                            request_.Headers["authorization"] = "acs " + accessKeyId + ":" + Utils.GetROASignature(stringToSign, accessKeySecret);
                        }
                    }
                    _lastRequest = request_;
                    Darabonba.Response response_ = Darabonba.Core.DoAction(request_, runtime_);
                    _lastResponse = response_;

                    if (response_.StatusCode == 204)
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                        };
                    }
                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        object _res = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> err = (Dictionary<string, object>)(_res);
                        string requestId = (string)Darabonba.Core.GetDefaultValue(err.Get("RequestId"), err.Get("requestId"));
                        requestId = (string)Darabonba.Core.GetDefaultValue(requestId, err.Get("requestid"));
                        string code = (string)Darabonba.Core.GetDefaultValue(err.Get("Code"), err.Get("code"));
                        long? retryAfter = Utils.GetThrottlingTimeLeft(response_.Headers);
                        if (retryAfter != null)
                        {
                            throw new ThrottlingException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                RetryAfter = retryAfter,
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                        else if ((response_.StatusCode >= 400) && (response_.StatusCode < 500))
                        {
                            throw new ClientException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                AccessDeniedDetail = GetAccessDeniedDetail(err),
                                RequestId = "" + requestId,
                            };
                        }
                        else
                        {
                            throw new ServerException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                    }
                    if (bodyType == "binary")
                    {
                        Dictionary<string, object> resp = new Dictionary<string, object>
                        {
                            {"body", response_.Body},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                        return resp;
                    }
                    else if (bodyType == "byte")
                    {
                        byte[] byt = Darabonba.Utils.StreamUtils.ReadAsBytes(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", byt},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "string")
                    {
                        string _str = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", _str},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "json")
                    {
                        object obj = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> res = (Dictionary<string, object>)(obj);
                        return new Dictionary<string, object>
                        {
                            {"body", res},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "array")
                    {
                        object arr = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", arr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="pathname">
        /// pathname of every api
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public async Task<Dictionary<string, object>> DoROARequestAsync(string action, string version, string protocol, string method, string authType, string pathname, string bodyType, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        await Task.Delay(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    request_.Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, protocol);
                    request_.Method = method;
                    request_.Pathname = pathname;
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        new Dictionary<string, string>()
                        {
                            {"date", Utils.GetDateUTCString()},
                            {"host", EndpointForRequest(request)},
                            {"accept", "application/json"},
                            {"x-acs-signature-nonce", Utils.GetNonce()},
                            {"x-acs-signature-method", "HMAC-SHA1"},
                            {"x-acs-signature-version", "1.0"},
                            {"x-acs-version", version},
                            {"x-acs-action", action},
                        },
                        globalHeaders,
                        extendsHeaders,
                        request.Headers
                    );
                    Utils.ApplyRetryHeaders(request_.Headers, _retriesAttempted, backoffTime);
                    if (!request.Body.IsNull())
                    {
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(Darabonba.Utils.JSONUtils.SerializeObject(request.Body));
                        request_.Headers["content-type"] = "application/json; charset=utf-8";
                    }
                    request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        globalQueries,
                        extendsQueries
                    );
                    if (!request.Query.IsNull())
                    {
                        request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            request_.Query,
                            request.Query
                        );
                    }
                    if (authType == "Anonymous")
                    {
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, null, null, UserAgentEndpointSource(request), UserAgentProductVersion());
                    }
                    if (authType != "Anonymous")
                    {
                        if (_credential.IsNull())
                        {
                            throw new ClientException
                            {
                                Code = "InvalidCredentials",
                                Message = "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.",
                            };
                        }
                        CredentialModel credentialModel = await this._credential.GetCredentialAsync();
                        if (!credentialModel.ProviderName.IsNull())
                        {
                            request_.Headers["x-acs-credentials-provider"] = credentialModel.ProviderName;
                        }
                        string credentialType = credentialModel.Type;
                        string credentialPath = UseragentClient.CredentialPathOf(credentialModel);
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, credentialType, credentialPath, UserAgentEndpointSource(request), UserAgentProductVersion());
                        if (credentialType == "bearer")
                        {
                            string bearerToken = credentialModel.BearerToken;
                            request_.Headers["x-acs-bearer-token"] = bearerToken;
                            request_.Headers["x-acs-signature-type"] = "BEARERTOKEN";
                        }
                        else if (credentialType == "id_token")
                        {
                            string idToken = credentialModel.SecurityToken;
                            request_.Headers["x-acs-zero-trust-idtoken"] = idToken;
                        }
                        else
                        {
                            string accessKeyId = credentialModel.AccessKeyId;
                            string accessKeySecret = credentialModel.AccessKeySecret;
                            string securityToken = credentialModel.SecurityToken;
                            if (!securityToken.IsNull() && securityToken != "")
                            {
                                request_.Headers["x-acs-accesskey-id"] = accessKeyId;
                                request_.Headers["x-acs-security-token"] = securityToken;
                            }
                            string stringToSign = Utils.GetStringToSign(request_);
                            request_.Headers["authorization"] = "acs " + accessKeyId + ":" + Utils.GetROASignature(stringToSign, accessKeySecret);
                        }
                    }
                    _lastRequest = request_;
                    Darabonba.Response response_ = await Darabonba.Core.DoActionAsync(request_, runtime_);
                    _lastResponse = response_;

                    if (response_.StatusCode == 204)
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                        };
                    }
                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        object _res = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> err = (Dictionary<string, object>)(_res);
                        string requestId = (string)Darabonba.Core.GetDefaultValue(err.Get("RequestId"), err.Get("requestId"));
                        requestId = (string)Darabonba.Core.GetDefaultValue(requestId, err.Get("requestid"));
                        string code = (string)Darabonba.Core.GetDefaultValue(err.Get("Code"), err.Get("code"));
                        long? retryAfter = Utils.GetThrottlingTimeLeft(response_.Headers);
                        if (retryAfter != null)
                        {
                            throw new ThrottlingException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                RetryAfter = retryAfter,
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                        else if ((response_.StatusCode >= 400) && (response_.StatusCode < 500))
                        {
                            throw new ClientException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                AccessDeniedDetail = GetAccessDeniedDetail(err),
                                RequestId = "" + requestId,
                            };
                        }
                        else
                        {
                            throw new ServerException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                    }
                    if (bodyType == "binary")
                    {
                        Dictionary<string, object> resp = new Dictionary<string, object>
                        {
                            {"body", response_.Body},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                        return resp;
                    }
                    else if (bodyType == "byte")
                    {
                        byte[] byt = Darabonba.Utils.StreamUtils.ReadAsBytes(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", byt},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "string")
                    {
                        string _str = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", _str},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "json")
                    {
                        object obj = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> res = (Dictionary<string, object>)(obj);
                        return new Dictionary<string, object>
                        {
                            {"body", res},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "array")
                    {
                        object arr = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", arr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network with form body</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="pathname">
        /// pathname of every api
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public Dictionary<string, object> DoROARequestWithForm(string action, string version, string protocol, string method, string authType, string pathname, string bodyType, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        Thread.Sleep(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    request_.Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, protocol);
                    request_.Method = method;
                    request_.Pathname = pathname;
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        new Dictionary<string, string>()
                        {
                            {"date", Utils.GetDateUTCString()},
                            {"host", EndpointForRequest(request)},
                            {"accept", "application/json"},
                            {"x-acs-signature-nonce", Utils.GetNonce()},
                            {"x-acs-signature-method", "HMAC-SHA1"},
                            {"x-acs-signature-version", "1.0"},
                            {"x-acs-version", version},
                            {"x-acs-action", action},
                        },
                        globalHeaders,
                        extendsHeaders,
                        request.Headers
                    );
                    Utils.ApplyRetryHeaders(request_.Headers, _retriesAttempted, backoffTime);
                    if (!request.Body.IsNull())
                    {
                        Dictionary<string, object> m = (Dictionary<string, object>)(request.Body);
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(Utils.ToForm(m));
                        request_.Headers["content-type"] = "application/x-www-form-urlencoded";
                    }
                    request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        globalQueries,
                        extendsQueries
                    );
                    if (!request.Query.IsNull())
                    {
                        request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            request_.Query,
                            request.Query
                        );
                    }
                    if (authType == "Anonymous")
                    {
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, null, null, UserAgentEndpointSource(request), UserAgentProductVersion());
                    }
                    if (authType != "Anonymous")
                    {
                        if (_credential.IsNull())
                        {
                            throw new ClientException
                            {
                                Code = "InvalidCredentials",
                                Message = "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.",
                            };
                        }
                        CredentialModel credentialModel = this._credential.GetCredential();
                        if (!credentialModel.ProviderName.IsNull())
                        {
                            request_.Headers["x-acs-credentials-provider"] = credentialModel.ProviderName;
                        }
                        string credentialType = credentialModel.Type;
                        string credentialPath = UseragentClient.CredentialPathOf(credentialModel);
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, credentialType, credentialPath, UserAgentEndpointSource(request), UserAgentProductVersion());
                        if (credentialType == "bearer")
                        {
                            string bearerToken = credentialModel.BearerToken;
                            request_.Headers["x-acs-bearer-token"] = bearerToken;
                            request_.Headers["x-acs-signature-type"] = "BEARERTOKEN";
                        }
                        else if (credentialType == "id_token")
                        {
                            string idToken = credentialModel.SecurityToken;
                            request_.Headers["x-acs-zero-trust-idtoken"] = idToken;
                        }
                        else
                        {
                            string accessKeyId = credentialModel.AccessKeyId;
                            string accessKeySecret = credentialModel.AccessKeySecret;
                            string securityToken = credentialModel.SecurityToken;
                            if (!securityToken.IsNull() && securityToken != "")
                            {
                                request_.Headers["x-acs-accesskey-id"] = accessKeyId;
                                request_.Headers["x-acs-security-token"] = securityToken;
                            }
                            string stringToSign = Utils.GetStringToSign(request_);
                            request_.Headers["authorization"] = "acs " + accessKeyId + ":" + Utils.GetROASignature(stringToSign, accessKeySecret);
                        }
                    }
                    _lastRequest = request_;
                    Darabonba.Response response_ = Darabonba.Core.DoAction(request_, runtime_);
                    _lastResponse = response_;

                    if (response_.StatusCode == 204)
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                        };
                    }
                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        object _res = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> err = (Dictionary<string, object>)(_res);
                        string requestId = (string)Darabonba.Core.GetDefaultValue(err.Get("RequestId"), err.Get("requestId"));
                        string code = (string)Darabonba.Core.GetDefaultValue(err.Get("Code"), err.Get("code"));
                        long? retryAfter = Utils.GetThrottlingTimeLeft(response_.Headers);
                        if (retryAfter != null)
                        {
                            throw new ThrottlingException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                RetryAfter = retryAfter,
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                        else if ((response_.StatusCode >= 400) && (response_.StatusCode < 500))
                        {
                            throw new ClientException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                AccessDeniedDetail = GetAccessDeniedDetail(err),
                                RequestId = "" + requestId,
                            };
                        }
                        else
                        {
                            throw new ServerException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                    }
                    if (bodyType == "binary")
                    {
                        Dictionary<string, object> resp = new Dictionary<string, object>
                        {
                            {"body", response_.Body},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                        return resp;
                    }
                    else if (bodyType == "byte")
                    {
                        byte[] byt = Darabonba.Utils.StreamUtils.ReadAsBytes(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", byt},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "string")
                    {
                        string _str = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", _str},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "json")
                    {
                        object obj = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> res = (Dictionary<string, object>)(obj);
                        return new Dictionary<string, object>
                        {
                            {"body", res},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "array")
                    {
                        object arr = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", arr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network with form body</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="pathname">
        /// pathname of every api
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public async Task<Dictionary<string, object>> DoROARequestWithFormAsync(string action, string version, string protocol, string method, string authType, string pathname, string bodyType, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        await Task.Delay(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    request_.Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, protocol);
                    request_.Method = method;
                    request_.Pathname = pathname;
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        new Dictionary<string, string>()
                        {
                            {"date", Utils.GetDateUTCString()},
                            {"host", EndpointForRequest(request)},
                            {"accept", "application/json"},
                            {"x-acs-signature-nonce", Utils.GetNonce()},
                            {"x-acs-signature-method", "HMAC-SHA1"},
                            {"x-acs-signature-version", "1.0"},
                            {"x-acs-version", version},
                            {"x-acs-action", action},
                        },
                        globalHeaders,
                        extendsHeaders,
                        request.Headers
                    );
                    Utils.ApplyRetryHeaders(request_.Headers, _retriesAttempted, backoffTime);
                    if (!request.Body.IsNull())
                    {
                        Dictionary<string, object> m = (Dictionary<string, object>)(request.Body);
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(Utils.ToForm(m));
                        request_.Headers["content-type"] = "application/x-www-form-urlencoded";
                    }
                    request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        globalQueries,
                        extendsQueries
                    );
                    if (!request.Query.IsNull())
                    {
                        request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            request_.Query,
                            request.Query
                        );
                    }
                    if (authType == "Anonymous")
                    {
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, null, null, UserAgentEndpointSource(request), UserAgentProductVersion());
                    }
                    if (authType != "Anonymous")
                    {
                        if (_credential.IsNull())
                        {
                            throw new ClientException
                            {
                                Code = "InvalidCredentials",
                                Message = "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.",
                            };
                        }
                        CredentialModel credentialModel = await this._credential.GetCredentialAsync();
                        if (!credentialModel.ProviderName.IsNull())
                        {
                            request_.Headers["x-acs-credentials-provider"] = credentialModel.ProviderName;
                        }
                        string credentialType = credentialModel.Type;
                        string credentialPath = UseragentClient.CredentialPathOf(credentialModel);
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, credentialType, credentialPath, UserAgentEndpointSource(request), UserAgentProductVersion());
                        if (credentialType == "bearer")
                        {
                            string bearerToken = credentialModel.BearerToken;
                            request_.Headers["x-acs-bearer-token"] = bearerToken;
                            request_.Headers["x-acs-signature-type"] = "BEARERTOKEN";
                        }
                        else if (credentialType == "id_token")
                        {
                            string idToken = credentialModel.SecurityToken;
                            request_.Headers["x-acs-zero-trust-idtoken"] = idToken;
                        }
                        else
                        {
                            string accessKeyId = credentialModel.AccessKeyId;
                            string accessKeySecret = credentialModel.AccessKeySecret;
                            string securityToken = credentialModel.SecurityToken;
                            if (!securityToken.IsNull() && securityToken != "")
                            {
                                request_.Headers["x-acs-accesskey-id"] = accessKeyId;
                                request_.Headers["x-acs-security-token"] = securityToken;
                            }
                            string stringToSign = Utils.GetStringToSign(request_);
                            request_.Headers["authorization"] = "acs " + accessKeyId + ":" + Utils.GetROASignature(stringToSign, accessKeySecret);
                        }
                    }
                    _lastRequest = request_;
                    Darabonba.Response response_ = await Darabonba.Core.DoActionAsync(request_, runtime_);
                    _lastResponse = response_;

                    if (response_.StatusCode == 204)
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                        };
                    }
                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        object _res = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> err = (Dictionary<string, object>)(_res);
                        string requestId = (string)Darabonba.Core.GetDefaultValue(err.Get("RequestId"), err.Get("requestId"));
                        string code = (string)Darabonba.Core.GetDefaultValue(err.Get("Code"), err.Get("code"));
                        long? retryAfter = Utils.GetThrottlingTimeLeft(response_.Headers);
                        if (retryAfter != null)
                        {
                            throw new ThrottlingException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                RetryAfter = retryAfter,
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                        else if ((response_.StatusCode >= 400) && (response_.StatusCode < 500))
                        {
                            throw new ClientException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                AccessDeniedDetail = GetAccessDeniedDetail(err),
                                RequestId = "" + requestId,
                            };
                        }
                        else
                        {
                            throw new ServerException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                    }
                    if (bodyType == "binary")
                    {
                        Dictionary<string, object> resp = new Dictionary<string, object>
                        {
                            {"body", response_.Body},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                        return resp;
                    }
                    else if (bodyType == "byte")
                    {
                        byte[] byt = Darabonba.Utils.StreamUtils.ReadAsBytes(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", byt},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "string")
                    {
                        string _str = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", _str},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "json")
                    {
                        object obj = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> res = (Dictionary<string, object>)(obj);
                        return new Dictionary<string, object>
                        {
                            {"body", res},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (bodyType == "array")
                    {
                        object arr = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", arr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else
                    {
                        return new Dictionary<string, object>
                        {
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public Dictionary<string, object> DoRequest(Params params_, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        Thread.Sleep(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    request_.Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, params_.Protocol);
                    request_.Method = params_.Method;
                    request_.Pathname = params_.Pathname;
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        globalQueries,
                        extendsQueries,
                        request.Query
                    );
                    // endpoint is setted in product client
                    request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        new Dictionary<string, string>()
                        {
                            {"host", EndpointForRequest(request)},
                            {"x-acs-version", params_.Version},
                            {"x-acs-action", params_.Action},
                            {"x-acs-date", Utils.GetTimestamp()},
                            {"x-acs-signature-nonce", Utils.GetNonce()},
                            {"accept", "application/json"},
                        },
                        globalHeaders,
                        extendsHeaders,
                        request.Headers
                    );
                    if (params_.Style == "RPC")
                    {
                        Dictionary<string, string> headers = GetRpcHeaders();
                        if (!headers.IsNull())
                        {
                            request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                            (
                                request_.Headers,
                                headers
                            );
                        }
                    }
                    Utils.ApplyRetryHeaders(request_.Headers, _retriesAttempted, backoffTime);
                    string signatureAlgorithm = (string)Darabonba.Core.GetDefaultValue(_signatureAlgorithm, "ACS3-HMAC-SHA256");
                    byte[] hashedRequestPayload = Utils.Hash(Darabonba.Utils.BytesUtils.From("", "utf-8"), signatureAlgorithm);
                    if (!request.Stream.IsNull())
                    {
                        byte[] tmp = Darabonba.Utils.StreamUtils.ReadAsBytes(request.Stream);
                        hashedRequestPayload = Utils.Hash(tmp, signatureAlgorithm);
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(tmp);
                        request_.Headers["content-type"] = "application/octet-stream";
                    }
                    else
                    {
                        if (!request.Body.IsNull())
                        {
                            if (params_.ReqBodyType == "byte")
                            {
                                byte[] byteObj = (byte[])(request.Body);
                                hashedRequestPayload = Utils.Hash(byteObj, signatureAlgorithm);
                                request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(byteObj);
                            }
                            else if (params_.ReqBodyType == "json")
                            {
                                string jsonObj = Darabonba.Utils.JSONUtils.SerializeObject(request.Body);
                                hashedRequestPayload = Utils.Hash(Darabonba.Utils.StringUtils.ToBytes(jsonObj, "utf8"), signatureAlgorithm);
                                request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(jsonObj);
                                request_.Headers["content-type"] = "application/json; charset=utf-8";
                            }
                            else
                            {
                                Dictionary<string, object> m = (Dictionary<string, object>)(request.Body);
                                string formObj = Utils.ToForm(m);
                                hashedRequestPayload = Utils.Hash(Darabonba.Utils.StringUtils.ToBytes(formObj, "utf8"), signatureAlgorithm);
                                request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(formObj);
                                request_.Headers["content-type"] = "application/x-www-form-urlencoded";
                            }
                        }
                    }
                    request_.Headers["x-acs-content-sha256"] = Darabonba.Utils.BytesUtils.ToHex(hashedRequestPayload);
                    if (params_.AuthType == "Anonymous")
                    {
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", params_.AuthType, null, null, UserAgentEndpointSource(request), UserAgentProductVersion());
                    }
                    if (params_.AuthType != "Anonymous")
                    {
                        if (_credential.IsNull())
                        {
                            throw new ClientException
                            {
                                Code = "InvalidCredentials",
                                Message = "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.",
                            };
                        }
                        CredentialModel credentialModel = this._credential.GetCredential();
                        if (!credentialModel.ProviderName.IsNull())
                        {
                            request_.Headers["x-acs-credentials-provider"] = credentialModel.ProviderName;
                        }
                        string authType = credentialModel.Type;
                        string credentialPath = UseragentClient.CredentialPathOf(credentialModel);
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, authType, credentialPath, UserAgentEndpointSource(request), UserAgentProductVersion());
                        if (authType == "bearer")
                        {
                            string bearerToken = credentialModel.BearerToken;
                            request_.Headers["x-acs-bearer-token"] = bearerToken;
                            if (params_.Style == "RPC")
                            {
                                request_.Query["SignatureType"] = "BEARERTOKEN";
                            }
                            else
                            {
                                request_.Headers["x-acs-signature-type"] = "BEARERTOKEN";
                            }
                        }
                        else if (authType == "id_token")
                        {
                            string idToken = credentialModel.SecurityToken;
                            request_.Headers["x-acs-zero-trust-idtoken"] = idToken;
                        }
                        else
                        {
                            string accessKeyId = credentialModel.AccessKeyId;
                            string accessKeySecret = credentialModel.AccessKeySecret;
                            string securityToken = credentialModel.SecurityToken;
                            if (!securityToken.IsNull() && securityToken != "")
                            {
                                request_.Headers["x-acs-accesskey-id"] = accessKeyId;
                                request_.Headers["x-acs-security-token"] = securityToken;
                            }
                            request_.Headers["Authorization"] = Utils.GetAuthorization(request_, signatureAlgorithm, Darabonba.Utils.BytesUtils.ToHex(hashedRequestPayload), accessKeyId, accessKeySecret);
                        }
                    }
                    else
                    {
                        if (params_.Style == "RPC")
                        {
                            request_.Query["Format"] = "json";
                        }
                    }
                    _lastRequest = request_;
                    Darabonba.Response response_ = Darabonba.Core.DoAction(request_, runtime_);
                    _lastResponse = response_;

                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        Dictionary<string, object> err = new Dictionary<string, object>(){};
                        if (!response_.Headers.Get("content-type").IsNull() && response_.Headers.Get("content-type") == "text/xml;charset=utf-8")
                        {
                            string _str = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                            Dictionary<string, object> respMap = Darabonba.Utils.XmlUtils.ParseXml(_str, null);
                            err = (Dictionary<string, object>)(respMap.Get("Error"));
                        }
                        else
                        {
                            object _res = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                            err = (Dictionary<string, object>)(_res);
                        }
                        string requestId = (string)Darabonba.Core.GetDefaultValue(err.Get("RequestId"), err.Get("requestId"));
                        string code = (string)Darabonba.Core.GetDefaultValue(err.Get("Code"), err.Get("code"));
                        long? retryAfter = Utils.GetThrottlingTimeLeft(response_.Headers);
                        if (retryAfter != null)
                        {
                            throw new ThrottlingException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                RetryAfter = retryAfter,
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                        else if ((response_.StatusCode >= 400) && (response_.StatusCode < 500))
                        {
                            throw new ClientException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                AccessDeniedDetail = GetAccessDeniedDetail(err),
                                RequestId = "" + requestId,
                            };
                        }
                        else
                        {
                            throw new ServerException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                    }
                    if (params_.BodyType == "binary")
                    {
                        Dictionary<string, object> resp = new Dictionary<string, object>
                        {
                            {"body", response_.Body},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                        return resp;
                    }
                    else if (params_.BodyType == "byte")
                    {
                        byte[] byt = Darabonba.Utils.StreamUtils.ReadAsBytes(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", byt},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (params_.BodyType == "string")
                    {
                        string respStr = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", respStr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (params_.BodyType == "json")
                    {
                        object obj = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> res = (Dictionary<string, object>)(obj);
                        return new Dictionary<string, object>
                        {
                            {"body", res},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (params_.BodyType == "array")
                    {
                        object arr = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", arr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else
                    {
                        string anything = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", anything},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public async Task<Dictionary<string, object>> DoRequestAsync(Params params_, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        await Task.Delay(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    request_.Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, params_.Protocol);
                    request_.Method = params_.Method;
                    request_.Pathname = params_.Pathname;
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        globalQueries,
                        extendsQueries,
                        request.Query
                    );
                    // endpoint is setted in product client
                    request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        new Dictionary<string, string>()
                        {
                            {"host", EndpointForRequest(request)},
                            {"x-acs-version", params_.Version},
                            {"x-acs-action", params_.Action},
                            {"x-acs-date", Utils.GetTimestamp()},
                            {"x-acs-signature-nonce", Utils.GetNonce()},
                            {"accept", "application/json"},
                        },
                        globalHeaders,
                        extendsHeaders,
                        request.Headers
                    );
                    if (params_.Style == "RPC")
                    {
                        Dictionary<string, string> headers = GetRpcHeaders();
                        if (!headers.IsNull())
                        {
                            request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                            (
                                request_.Headers,
                                headers
                            );
                        }
                    }
                    Utils.ApplyRetryHeaders(request_.Headers, _retriesAttempted, backoffTime);
                    string signatureAlgorithm = (string)Darabonba.Core.GetDefaultValue(_signatureAlgorithm, "ACS3-HMAC-SHA256");
                    byte[] hashedRequestPayload = Utils.Hash(Darabonba.Utils.BytesUtils.From("", "utf-8"), signatureAlgorithm);
                    if (!request.Stream.IsNull())
                    {
                        byte[] tmp = Darabonba.Utils.StreamUtils.ReadAsBytes(request.Stream);
                        hashedRequestPayload = Utils.Hash(tmp, signatureAlgorithm);
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(tmp);
                        request_.Headers["content-type"] = "application/octet-stream";
                    }
                    else
                    {
                        if (!request.Body.IsNull())
                        {
                            if (params_.ReqBodyType == "byte")
                            {
                                byte[] byteObj = (byte[])(request.Body);
                                hashedRequestPayload = Utils.Hash(byteObj, signatureAlgorithm);
                                request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(byteObj);
                            }
                            else if (params_.ReqBodyType == "json")
                            {
                                string jsonObj = Darabonba.Utils.JSONUtils.SerializeObject(request.Body);
                                hashedRequestPayload = Utils.Hash(Darabonba.Utils.StringUtils.ToBytes(jsonObj, "utf8"), signatureAlgorithm);
                                request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(jsonObj);
                                request_.Headers["content-type"] = "application/json; charset=utf-8";
                            }
                            else
                            {
                                Dictionary<string, object> m = (Dictionary<string, object>)(request.Body);
                                string formObj = Utils.ToForm(m);
                                hashedRequestPayload = Utils.Hash(Darabonba.Utils.StringUtils.ToBytes(formObj, "utf8"), signatureAlgorithm);
                                request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(formObj);
                                request_.Headers["content-type"] = "application/x-www-form-urlencoded";
                            }
                        }
                    }
                    request_.Headers["x-acs-content-sha256"] = Darabonba.Utils.BytesUtils.ToHex(hashedRequestPayload);
                    if (params_.AuthType == "Anonymous")
                    {
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", params_.AuthType, null, null, UserAgentEndpointSource(request), UserAgentProductVersion());
                    }
                    if (params_.AuthType != "Anonymous")
                    {
                        if (_credential.IsNull())
                        {
                            throw new ClientException
                            {
                                Code = "InvalidCredentials",
                                Message = "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.",
                            };
                        }
                        CredentialModel credentialModel = await this._credential.GetCredentialAsync();
                        if (!credentialModel.ProviderName.IsNull())
                        {
                            request_.Headers["x-acs-credentials-provider"] = credentialModel.ProviderName;
                        }
                        string authType = credentialModel.Type;
                        string credentialPath = UseragentClient.CredentialPathOf(credentialModel);
                        UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, authType, credentialPath, UserAgentEndpointSource(request), UserAgentProductVersion());
                        if (authType == "bearer")
                        {
                            string bearerToken = credentialModel.BearerToken;
                            request_.Headers["x-acs-bearer-token"] = bearerToken;
                            if (params_.Style == "RPC")
                            {
                                request_.Query["SignatureType"] = "BEARERTOKEN";
                            }
                            else
                            {
                                request_.Headers["x-acs-signature-type"] = "BEARERTOKEN";
                            }
                        }
                        else if (authType == "id_token")
                        {
                            string idToken = credentialModel.SecurityToken;
                            request_.Headers["x-acs-zero-trust-idtoken"] = idToken;
                        }
                        else
                        {
                            string accessKeyId = credentialModel.AccessKeyId;
                            string accessKeySecret = credentialModel.AccessKeySecret;
                            string securityToken = credentialModel.SecurityToken;
                            if (!securityToken.IsNull() && securityToken != "")
                            {
                                request_.Headers["x-acs-accesskey-id"] = accessKeyId;
                                request_.Headers["x-acs-security-token"] = securityToken;
                            }
                            request_.Headers["Authorization"] = Utils.GetAuthorization(request_, signatureAlgorithm, Darabonba.Utils.BytesUtils.ToHex(hashedRequestPayload), accessKeyId, accessKeySecret);
                        }
                    }
                    else
                    {
                        if (params_.Style == "RPC")
                        {
                            request_.Query["Format"] = "json";
                        }
                    }
                    _lastRequest = request_;
                    Darabonba.Response response_ = await Darabonba.Core.DoActionAsync(request_, runtime_);
                    _lastResponse = response_;

                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        Dictionary<string, object> err = new Dictionary<string, object>(){};
                        if (!response_.Headers.Get("content-type").IsNull() && response_.Headers.Get("content-type") == "text/xml;charset=utf-8")
                        {
                            string _str = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                            Dictionary<string, object> respMap = Darabonba.Utils.XmlUtils.ParseXml(_str, null);
                            err = (Dictionary<string, object>)(respMap.Get("Error"));
                        }
                        else
                        {
                            object _res = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                            err = (Dictionary<string, object>)(_res);
                        }
                        string requestId = (string)Darabonba.Core.GetDefaultValue(err.Get("RequestId"), err.Get("requestId"));
                        string code = (string)Darabonba.Core.GetDefaultValue(err.Get("Code"), err.Get("code"));
                        long? retryAfter = Utils.GetThrottlingTimeLeft(response_.Headers);
                        if (retryAfter != null)
                        {
                            throw new ThrottlingException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                RetryAfter = retryAfter,
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                        else if ((response_.StatusCode >= 400) && (response_.StatusCode < 500))
                        {
                            throw new ClientException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                AccessDeniedDetail = GetAccessDeniedDetail(err),
                                RequestId = "" + requestId,
                            };
                        }
                        else
                        {
                            throw new ServerException
                            {
                                StatusCode = response_.StatusCode,
                                Code = "" + code,
                                Message = "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + requestId,
                                Detail = "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail")),
                                Description = "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description")),
                                Data = err,
                                RequestId = "" + requestId,
                            };
                        }
                    }
                    if (params_.BodyType == "binary")
                    {
                        Dictionary<string, object> resp = new Dictionary<string, object>
                        {
                            {"body", response_.Body},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                        return resp;
                    }
                    else if (params_.BodyType == "byte")
                    {
                        byte[] byt = Darabonba.Utils.StreamUtils.ReadAsBytes(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", byt},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (params_.BodyType == "string")
                    {
                        string respStr = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", respStr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (params_.BodyType == "json")
                    {
                        object obj = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        Dictionary<string, object> res = (Dictionary<string, object>)(obj);
                        return new Dictionary<string, object>
                        {
                            {"body", res},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else if (params_.BodyType == "array")
                    {
                        object arr = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", arr},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                    else
                    {
                        string anything = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                        return new Dictionary<string, object>
                        {
                            {"body", anything},
                            {"headers", response_.Headers},
                            {"statusCode", response_.StatusCode},
                        };
                    }
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public Dictionary<string, object> Execute(Params params_, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
                {"disableHttp2", (bool?)Darabonba.Core.GetDefaultValue(_disableHttp2, false)},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        Thread.Sleep(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    // spi = new Gateway();//Gateway implements SPI，这一步在产品 SDK 中实例化
                    Dictionary<string, string> headers = GetRpcHeaders();
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    CredentialModel uaModel;
                    CredentialClient uaCredential = UseragentClient.CredentialSnapshot(_credential, params_.AuthType, out uaModel);
                    var uaHeaders = Darabonba.Utils.ConverterUtils.Merge<string>(globalHeaders,
                        extendsHeaders, request.Headers, headers);
                    string endpointSource = UserAgentEndpointSource(request);
                    string productVersion = UserAgentProductVersion();
                    UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(uaHeaders,
                        _userAgent, _disableSdkUserAgentInsights, "a", params_.AuthType,
                        UseragentClient.CredentialSnapshotType(uaModel), UseragentClient.CredentialModelPath(uaModel),
                        endpointSource, productVersion);
                    string sdkUserAgentSnapshot = uaHeaders.Get("user-agent");
                    InterceptorContext.InterceptorContextRequest requestContext = new InterceptorContext.InterceptorContextRequest
                    {
                        Headers = uaHeaders,
                        Query = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            globalQueries,
                            extendsQueries,
                            request.Query
                        ),
                        Body = request.Body,
                        Stream = request.Stream,
                        HostMap = request.HostMap,
                        Pathname = params_.Pathname,
                        ProductId = _productId,
                        Action = params_.Action,
                        Version = params_.Version,
                        Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, params_.Protocol),
                        Method = (string)Darabonba.Core.GetDefaultValue(_method, params_.Method),
                        AuthType = params_.AuthType,
                        BodyType = params_.BodyType,
                        ReqBodyType = params_.ReqBodyType,
                        Style = params_.Style,
                        Credential = uaCredential,
                        SignatureVersion = _signatureVersion,
                        SignatureAlgorithm = _signatureAlgorithm,
                        UserAgent = uaHeaders.Get("user-agent"),
                    };
                    InterceptorContext.InterceptorContextConfiguration configurationContext = new InterceptorContext.InterceptorContextConfiguration
                    {
                        RegionId = _regionId,
                        Endpoint = EndpointForRequest(request),
                        EndpointRule = _endpointRule,
                        EndpointMap = _endpointMap,
                        EndpointType = _endpointType,
                        Network = _network,
                        Suffix = _suffix,
                    };
                    string requestEndpoint = configurationContext.Endpoint;
                    InterceptorContext interceptorContext = new InterceptorContext
                    {
                        Request = requestContext,
                        Configuration = configurationContext,
                    };
                    AttributeMap sharedAttributeMap = AttributeMapForRequest();
                    AttributeMap originalAttributeMap;
                    AttributeMap attributeMap;
                    IsolateAttributeMap(sharedAttributeMap, out originalAttributeMap, out attributeMap);
                    string requestSuffix;
                    if (!string.IsNullOrEmpty(_endpointSuffix) &&
                        (!attributeMap.Key.TryGetValue("endpointSuffix", out requestSuffix) || string.IsNullOrWhiteSpace(requestSuffix)))
                    {
                        originalAttributeMap.Key["endpointSuffix"] = _endpointSuffix;
                        attributeMap.Key["endpointSuffix"] = _endpointSuffix;
                    }
                    attributeMap.Key.Remove("endpointSource");
                    Action restoreEndpointSource = () =>
                    {
                        MergeAttributeMap(sharedAttributeMap, originalAttributeMap, attributeMap);
                        // A later completion must diff only changes made after this merge.
                        originalAttributeMap = CopyAttributeMap(attributeMap);
                    };
                    // 1. spi.modifyConfiguration(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
                    try
                    {
                        this._spi.ModifyConfiguration(interceptorContext, attributeMap);
                    }
                    catch
                    {
                        restoreEndpointSource();
                        throw;
                    }
                    endpointSource = UserAgentEndpointSourceForSpi(request, attributeMap, requestEndpoint,
                        interceptorContext.Configuration.Endpoint, endpointSource);
                    string configuredUserAgent = null;
                    bool sdkUserAgentOwned = false;
                    if (interceptorContext.Request.Headers != null)
                    {
                        if (RequestHeader(interceptorContext.Request.Headers, "user-agent") == null)
                        {
                            if (interceptorContext.Request.UserAgent != null && interceptorContext.Request.UserAgent != sdkUserAgentSnapshot)
                            {
                                configuredUserAgent = interceptorContext.Request.UserAgent;
                            }
                            else
                            {
                                UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(interceptorContext.Request.Headers,
                                    _userAgent, _disableSdkUserAgentInsights, "a", params_.AuthType,
                                    UseragentClient.CredentialSnapshotType(uaModel), UseragentClient.CredentialModelPath(uaModel),
                                    endpointSource, productVersion);
                                interceptorContext.Request.UserAgent = RequestHeader(interceptorContext.Request.Headers, "user-agent");
                                configuredUserAgent = interceptorContext.Request.UserAgent;
                                sdkUserAgentOwned = _disableSdkUserAgentInsights != true;
                            }
                        }
                        else if (_disableSdkUserAgentInsights != true && UserAgentMatchesSnapshot(interceptorContext.Request.Headers, sdkUserAgentSnapshot))
                        {
                            ApplyUserAgentEndpointSource(interceptorContext.Request, sdkUserAgentSnapshot, endpointSource);
                            configuredUserAgent = RequestHeader(interceptorContext.Request.Headers, "user-agent");
                            sdkUserAgentOwned = _disableSdkUserAgentInsights != true;
                        }
                    }
                    string configuredEndpoint = interceptorContext.Configuration.Endpoint;
                    // 2. spi.modifyRequest(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
                    try
                    {
                        this._spi.ModifyRequest(interceptorContext, attributeMap);
                    }
                    catch
                    {
                        restoreEndpointSource();
                        throw;
                    }
                    string finalHost = RequestHost(interceptorContext.Request.Headers);
                    if (sdkUserAgentOwned && finalHost != null && !EndpointAuthorityEqual(finalHost, configuredEndpoint))
                    {
                        ApplyUserAgentEndpointSource(interceptorContext.Request, configuredUserAgent, "u");
                    }
                    string responseEndpointSource;
                    attributeMap.Key = attributeMap.Key ?? new Dictionary<string, string>();
                    bool hadResponseEndpointSource = attributeMap.Key.TryGetValue("endpointSource", out responseEndpointSource);
                    restoreEndpointSource();
                    request_.Protocol = interceptorContext.Request.Protocol;
                    request_.Method = interceptorContext.Request.Method;
                    request_.Pathname = interceptorContext.Request.Pathname;
                    request_.Query = interceptorContext.Request.Query;
                    request_.Body = interceptorContext.Request.Stream;
                    request_.Headers = interceptorContext.Request.Headers;
                    _lastRequest = request_;
                    Darabonba.Response response_ = Darabonba.Core.DoAction(request_, runtime_);
                    _lastResponse = response_;

                    InterceptorContext.InterceptorContextResponse responseContext = new InterceptorContext.InterceptorContextResponse
                    {
                        StatusCode = response_.StatusCode,
                        Headers = response_.Headers,
                        Body = response_.Body,
                    };
                    interceptorContext.Response = responseContext;
                    // 3. spi.modifyResponse(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
                    if (hadResponseEndpointSource)
                    {
                        attributeMap.Key["endpointSource"] = responseEndpointSource;
                    }
                    else
                    {
                        attributeMap.Key.Remove("endpointSource");
                    }
                    try
                    {
                        this._spi.ModifyResponse(interceptorContext, attributeMap);
                    }
                    finally
                    {
                        restoreEndpointSource();
                    }
                    return new Dictionary<string, object>
                    {
                        {"headers", interceptorContext.Response.Headers},
                        {"statusCode", interceptorContext.Response.StatusCode},
                        {"body", interceptorContext.Response.DeserializedBody},
                    };
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Encapsulate the request and invoke the network</para>
        /// </description>
        /// 
        /// <param name="action">
        /// api name
        /// </param>
        /// <param name="version">
        /// product version
        /// </param>
        /// <param name="protocol">
        /// http or https
        /// </param>
        /// <param name="method">
        /// e.g. GET
        /// </param>
        /// <param name="authType">
        /// authorization type e.g. AK
        /// </param>
        /// <param name="bodyType">
        /// response body type e.g. String
        /// </param>
        /// <param name="request">
        /// object of OpenApiRequest
        /// </param>
        /// <param name="runtime">
        /// which controls some details of call api, such as retry times
        /// </param>
        /// 
        /// <returns>
        /// the response
        /// </returns>
        public async Task<Dictionary<string, object>> ExecuteAsync(Params params_, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
                {"disableHttp2", (bool?)Darabonba.Core.GetDefaultValue(_disableHttp2, false)},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                int backoffTime = 0;
                if (_retriesAttempted > 0)
                {
                    backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        await Task.Delay(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    // spi = new Gateway();//Gateway implements SPI，这一步在产品 SDK 中实例化
                    Dictionary<string, string> headers = GetRpcHeaders();
                    Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
                    Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
                    if (!_globalParameters.IsNull())
                    {
                        GlobalParameters globalParams = _globalParameters;
                        if (!globalParams.Queries.IsNull())
                        {
                            globalQueries = globalParams.Queries;
                        }
                        if (!globalParams.Headers.IsNull())
                        {
                            globalHeaders = globalParams.Headers;
                        }
                    }
                    Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
                    Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
                    if (!runtime.ExtendsParameters.IsNull())
                    {
                        Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                        if (!extendsParameters.Headers.IsNull())
                        {
                            extendsHeaders = extendsParameters.Headers;
                        }
                        if (!extendsParameters.Queries.IsNull())
                        {
                            extendsQueries = extendsParameters.Queries;
                        }
                    }
                    CredentialModel uaModel;
                    CredentialClient uaCredential = UseragentClient.CredentialSnapshot(_credential, params_.AuthType, out uaModel);
                    var uaHeaders = Darabonba.Utils.ConverterUtils.Merge<string>(globalHeaders,
                        extendsHeaders, request.Headers, headers);
                    string endpointSource = UserAgentEndpointSource(request);
                    string productVersion = UserAgentProductVersion();
                    UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(uaHeaders,
                        _userAgent, _disableSdkUserAgentInsights, "a", params_.AuthType,
                        UseragentClient.CredentialSnapshotType(uaModel), UseragentClient.CredentialModelPath(uaModel),
                        endpointSource, productVersion);
                    string sdkUserAgentSnapshot = uaHeaders.Get("user-agent");
                    InterceptorContext.InterceptorContextRequest requestContext = new InterceptorContext.InterceptorContextRequest
                    {
                        Headers = uaHeaders,
                        Query = Darabonba.Utils.ConverterUtils.Merge<string>
                        (
                            globalQueries,
                            extendsQueries,
                            request.Query
                        ),
                        Body = request.Body,
                        Stream = request.Stream,
                        HostMap = request.HostMap,
                        Pathname = params_.Pathname,
                        ProductId = _productId,
                        Action = params_.Action,
                        Version = params_.Version,
                        Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, params_.Protocol),
                        Method = (string)Darabonba.Core.GetDefaultValue(_method, params_.Method),
                        AuthType = params_.AuthType,
                        BodyType = params_.BodyType,
                        ReqBodyType = params_.ReqBodyType,
                        Style = params_.Style,
                        Credential = uaCredential,
                        SignatureVersion = _signatureVersion,
                        SignatureAlgorithm = _signatureAlgorithm,
                        UserAgent = uaHeaders.Get("user-agent"),
                    };
                    InterceptorContext.InterceptorContextConfiguration configurationContext = new InterceptorContext.InterceptorContextConfiguration
                    {
                        RegionId = _regionId,
                        Endpoint = EndpointForRequest(request),
                        EndpointRule = _endpointRule,
                        EndpointMap = _endpointMap,
                        EndpointType = _endpointType,
                        Network = _network,
                        Suffix = _suffix,
                    };
                    string requestEndpoint = configurationContext.Endpoint;
                    InterceptorContext interceptorContext = new InterceptorContext
                    {
                        Request = requestContext,
                        Configuration = configurationContext,
                    };
                    AttributeMap sharedAttributeMap = AttributeMapForRequest();
                    AttributeMap originalAttributeMap;
                    AttributeMap attributeMap;
                    IsolateAttributeMap(sharedAttributeMap, out originalAttributeMap, out attributeMap);
                    string requestSuffix;
                    if (!string.IsNullOrEmpty(_endpointSuffix) &&
                        (!attributeMap.Key.TryGetValue("endpointSuffix", out requestSuffix) || string.IsNullOrWhiteSpace(requestSuffix)))
                    {
                        originalAttributeMap.Key["endpointSuffix"] = _endpointSuffix;
                        attributeMap.Key["endpointSuffix"] = _endpointSuffix;
                    }
                    attributeMap.Key.Remove("endpointSource");
                    Action restoreEndpointSource = () =>
                    {
                        MergeAttributeMap(sharedAttributeMap, originalAttributeMap, attributeMap);
                        // A later completion must diff only changes made after this merge.
                        originalAttributeMap = CopyAttributeMap(attributeMap);
                    };
                    // 1. spi.modifyConfiguration(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
                    try
                    {
                        await this._spi.ModifyConfigurationAsync(interceptorContext, attributeMap);
                    }
                    catch
                    {
                        restoreEndpointSource();
                        throw;
                    }
                    endpointSource = UserAgentEndpointSourceForSpi(request, attributeMap, requestEndpoint,
                        interceptorContext.Configuration.Endpoint, endpointSource);
                    string configuredUserAgent = null;
                    bool sdkUserAgentOwned = false;
                    if (interceptorContext.Request.Headers != null)
                    {
                        if (RequestHeader(interceptorContext.Request.Headers, "user-agent") == null)
                        {
                            if (interceptorContext.Request.UserAgent != null && interceptorContext.Request.UserAgent != sdkUserAgentSnapshot)
                            {
                                configuredUserAgent = interceptorContext.Request.UserAgent;
                            }
                            else
                            {
                                UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(interceptorContext.Request.Headers,
                                    _userAgent, _disableSdkUserAgentInsights, "a", params_.AuthType,
                                    UseragentClient.CredentialSnapshotType(uaModel), UseragentClient.CredentialModelPath(uaModel),
                                    endpointSource, productVersion);
                                interceptorContext.Request.UserAgent = RequestHeader(interceptorContext.Request.Headers, "user-agent");
                                configuredUserAgent = interceptorContext.Request.UserAgent;
                                sdkUserAgentOwned = _disableSdkUserAgentInsights != true;
                            }
                        }
                        else if (_disableSdkUserAgentInsights != true && UserAgentMatchesSnapshot(interceptorContext.Request.Headers, sdkUserAgentSnapshot))
                        {
                            ApplyUserAgentEndpointSource(interceptorContext.Request, sdkUserAgentSnapshot, endpointSource);
                            configuredUserAgent = RequestHeader(interceptorContext.Request.Headers, "user-agent");
                            sdkUserAgentOwned = _disableSdkUserAgentInsights != true;
                        }
                    }
                    string configuredEndpoint = interceptorContext.Configuration.Endpoint;
                    // 2. spi.modifyRequest(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
                    try
                    {
                        await this._spi.ModifyRequestAsync(interceptorContext, attributeMap);
                    }
                    catch
                    {
                        restoreEndpointSource();
                        throw;
                    }
                    string finalHost = RequestHost(interceptorContext.Request.Headers);
                    if (sdkUserAgentOwned && finalHost != null && !EndpointAuthorityEqual(finalHost, configuredEndpoint))
                    {
                        ApplyUserAgentEndpointSource(interceptorContext.Request, configuredUserAgent, "u");
                    }
                    string responseEndpointSource;
                    attributeMap.Key = attributeMap.Key ?? new Dictionary<string, string>();
                    bool hadResponseEndpointSource = attributeMap.Key.TryGetValue("endpointSource", out responseEndpointSource);
                    restoreEndpointSource();
                    request_.Protocol = interceptorContext.Request.Protocol;
                    request_.Method = interceptorContext.Request.Method;
                    request_.Pathname = interceptorContext.Request.Pathname;
                    request_.Query = interceptorContext.Request.Query;
                    request_.Body = interceptorContext.Request.Stream;
                    request_.Headers = interceptorContext.Request.Headers;
                    _lastRequest = request_;
                    Darabonba.Response response_ = await Darabonba.Core.DoActionAsync(request_, runtime_);
                    _lastResponse = response_;

                    InterceptorContext.InterceptorContextResponse responseContext = new InterceptorContext.InterceptorContextResponse
                    {
                        StatusCode = response_.StatusCode,
                        Headers = response_.Headers,
                        Body = response_.Body,
                    };
                    interceptorContext.Response = responseContext;
                    // 3. spi.modifyResponse(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
                    if (hadResponseEndpointSource)
                    {
                        attributeMap.Key["endpointSource"] = responseEndpointSource;
                    }
                    else
                    {
                        attributeMap.Key.Remove("endpointSource");
                    }
                    try
                    {
                        await this._spi.ModifyResponseAsync(interceptorContext, attributeMap);
                    }
                    finally
                    {
                        restoreEndpointSource();
                    }
                    return new Dictionary<string, object>
                    {
                        {"headers", interceptorContext.Response.Headers},
                        {"statusCode", interceptorContext.Response.StatusCode},
                        {"body", interceptorContext.Response.DeserializedBody},
                    };
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }


        public IEnumerable<SSEResponse> CallSSEApi(Params params_, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"ipv4Only", (bool?)_ipv4Only},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", runtime.IgnoreSSL},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.Request request_ = new Darabonba.Request();
            request_.Protocol = (string)Darabonba.Core.GetDefaultValue(_protocol, params_.Protocol);
            request_.Method = params_.Method;
            request_.Pathname = params_.Pathname;
            Dictionary<string, string> globalQueries = new Dictionary<string, string>(){};
            Dictionary<string, string> globalHeaders = new Dictionary<string, string>(){};
            if (!_globalParameters.IsNull())
            {
                GlobalParameters globalParams = _globalParameters;
                if (!globalParams.Queries.IsNull())
                {
                    globalQueries = globalParams.Queries;
                }
                if (!globalParams.Headers.IsNull())
                {
                    globalHeaders = globalParams.Headers;
                }
            }
            Dictionary<string, string> extendsHeaders = new Dictionary<string, string>(){};
            Dictionary<string, string> extendsQueries = new Dictionary<string, string>(){};
            if (!runtime.ExtendsParameters.IsNull())
            {
                Darabonba.Models.ExtendsParameters extendsParameters = runtime.ExtendsParameters;
                if (!extendsParameters.Headers.IsNull())
                {
                    extendsHeaders = extendsParameters.Headers;
                }
                if (!extendsParameters.Queries.IsNull())
                {
                    extendsQueries = extendsParameters.Queries;
                }
            }
            request_.Query = Darabonba.Utils.ConverterUtils.Merge<string>
            (
                globalQueries,
                extendsQueries,
                request.Query
            );
            // endpoint is setted in product client
            request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
            (
                new Dictionary<string, string>()
                {
                    {"host", EndpointForRequest(request)},
                    {"x-acs-version", params_.Version},
                    {"x-acs-action", params_.Action},
                    {"x-acs-date", Utils.GetTimestamp()},
                    {"x-acs-signature-nonce", Utils.GetNonce()},
                    {"accept", "application/json"},
                },
                extendsHeaders,
                globalHeaders,
                request.Headers
            );
            if (params_.Style == "RPC")
            {
                Dictionary<string, string> headers = GetRpcHeaders();
                if (!headers.IsNull())
                {
                    request_.Headers = Darabonba.Utils.ConverterUtils.Merge<string>
                    (
                        request_.Headers,
                        headers
                    );
                }
            }
            string signatureAlgorithm = (string)Darabonba.Core.GetDefaultValue(_signatureAlgorithm, "ACS3-HMAC-SHA256");
            byte[] hashedRequestPayload = Utils.Hash(Darabonba.Utils.BytesUtils.From("", "utf-8"), signatureAlgorithm);
            if (!request.Stream.IsNull())
            {
                byte[] tmp = Darabonba.Utils.StreamUtils.ReadAsBytes(request.Stream);
                hashedRequestPayload = Utils.Hash(tmp, signatureAlgorithm);
                request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(tmp);
                request_.Headers["content-type"] = "application/octet-stream";
            }
            else
            {
                if (!request.Body.IsNull())
                {
                    if (params_.ReqBodyType == "byte")
                    {
                        byte[] byteObj = (byte[])(request.Body);
                        hashedRequestPayload = Utils.Hash(byteObj, signatureAlgorithm);
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(byteObj);
                    }
                    else if (params_.ReqBodyType == "json")
                    {
                        string jsonObj = Darabonba.Utils.JSONUtils.SerializeObject(request.Body);
                        hashedRequestPayload = Utils.Hash(Darabonba.Utils.StringUtils.ToBytes(jsonObj, "utf8"), signatureAlgorithm);
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(jsonObj);
                        request_.Headers["content-type"] = "application/json; charset=utf-8";
                    }
                    else
                    {
                        Dictionary<string, object> m = (Dictionary<string, object>)(request.Body);
                        string formObj = Utils.ToForm(m);
                        hashedRequestPayload = Utils.Hash(Darabonba.Utils.StringUtils.ToBytes(formObj, "utf8"), signatureAlgorithm);
                        request_.Body = Darabonba.Utils.StreamUtils.BytesReadable(formObj);
                        request_.Headers["content-type"] = "application/x-www-form-urlencoded";
                    }
                }
            }
            request_.Headers["x-acs-content-sha256"] = Darabonba.Utils.BytesUtils.ToHex(hashedRequestPayload);
            if (params_.AuthType == "Anonymous")
            {
                UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", params_.AuthType, null, null, UserAgentEndpointSource(request), UserAgentProductVersion());
            }
            if (params_.AuthType != "Anonymous")
            {
                CredentialModel credentialModel = this._credential.GetCredential();
                if (!credentialModel.ProviderName.IsNull())
                {
                    request_.Headers["x-acs-credentials-provider"] = credentialModel.ProviderName;
                }
                string authType = credentialModel.Type;
                string credentialPath = UseragentClient.CredentialPathOf(credentialModel);
                UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.Headers, _userAgent, _disableSdkUserAgentInsights, "a", authType, authType, credentialPath, UserAgentEndpointSource(request), UserAgentProductVersion());
                if (authType == "bearer")
                {
                    string bearerToken = credentialModel.BearerToken;
                    request_.Headers["x-acs-bearer-token"] = bearerToken;
                }
                else if (authType == "id_token")
                {
                    string idToken = credentialModel.SecurityToken;
                    request_.Headers["x-acs-zero-trust-idtoken"] = idToken;
                }
                else
                {
                    string accessKeyId = credentialModel.AccessKeyId;
                    string accessKeySecret = credentialModel.AccessKeySecret;
                    string securityToken = credentialModel.SecurityToken;
                    if (!securityToken.IsNull() && securityToken != "")
                    {
                        request_.Headers["x-acs-accesskey-id"] = accessKeyId;
                        request_.Headers["x-acs-security-token"] = securityToken;
                    }
                    request_.Headers["Authorization"] = Utils.GetAuthorization(request_, signatureAlgorithm, Darabonba.Utils.BytesUtils.ToHex(hashedRequestPayload), accessKeyId, accessKeySecret);
                }
            }
            Darabonba.Response response_ = Darabonba.Core.DoSSEAction(request_, runtime_);

            if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
            {
                Dictionary<string, object> err = new Dictionary<string, object>(){};
                if (!response_.Headers.Get("content-type").IsNull() && response_.Headers.Get("content-type") == "text/xml;charset=utf-8")
                {
                    string _str = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                    Dictionary<string, object> respMap = Darabonba.Utils.XmlUtils.ParseXml(_str, null);
                    err = (Dictionary<string, object>)(respMap.Get("Error"));
                }
                else
                {
                    object _res = Darabonba.Utils.StreamUtils.ReadAsJSON(response_.Body);
                    err = (Dictionary<string, object>)(_res);
                }
                err["statusCode"] = response_.StatusCode;
                throw new Darabonba.Exceptions.DaraException(new Dictionary<string, object>
                {
                    {"code", "" + Darabonba.Core.GetDefaultValue(err.Get("Code"), err.Get("code"))},
                    {"message", "code: " + response_.StatusCode + ", " + Darabonba.Core.GetDefaultValue(err.Get("Message"), err.Get("message")) + " request id: " + Darabonba.Core.GetDefaultValue(err.Get("RequestId"), err.Get("requestId"))},
                    {"detail", "" + Darabonba.Core.GetDefaultValue(err.Get("Detail"), err.Get("detail"))},
                    {"data", err},
                    {"description", "" + Darabonba.Core.GetDefaultValue(err.Get("Description"), err.Get("description"))},
                    {"accessDeniedDetail", Darabonba.Core.GetDefaultValue(err.Get("AccessDeniedDetail"), err.Get("accessDeniedDetail"))},
                });
            }
            IEnumerable<Darabonba.Models.SSEEvent> events = Darabonba.Utils.StreamUtils.ReadAsSSE(response_.Body);

            foreach (var event_ in events) {
                yield return new SSEResponse
                {
                    StatusCode = response_.StatusCode,
                    Headers = response_.Headers,
                    Event = event_,
                };
            }
        }


        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>通过 OSS PrivateLink 上传文件；Host 不拼接 Bucket，Bucket 放入 URL 路径。</para>
        /// </description>
        protected Dictionary<string, object> PostOSSObjectWithURL(string ossPrivateUrl, string bucketName, Dictionary<string, object> form, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"ipv4Only", _ipv4Only},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", (bool?)Darabonba.Core.GetDefaultValue(runtime.IgnoreSSL, false)},
                {"disableHttp2", (bool?)Darabonba.Core.GetDefaultValue(_disableHttp2, false)},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                if (_retriesAttempted > 0)
                {
                    int backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        Thread.Sleep(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    Darabonba.URL url = new Darabonba.URL("http://localhost");
                    string urlHost = "";
                    try
                    {
                        url = Darabonba.URL.Parse(ossPrivateUrl);
                        urlHost = url.Host();
                    }
                    catch (Exception)
                    {
                        throw new ClientException
                        {
                            Code = "InvalidOSSPrivateUrl",
                            Message = "ossPrivateUrl must be a valid HTTP(S) endpoint",
                        };
                    }
                    // 各语言 URL 解析器对空 userinfo、末尾 ? 和 # 的表示不一致，统一按原始地址拦截。
                    if (urlHost == null || (urlHost == "") || ((url.Protocol() != "http") && (url.Protocol() != "https")) || ossPrivateUrl.Contains("@") || ossPrivateUrl.Contains("?") || ossPrivateUrl.Contains("#"))
                    {
                        throw new ClientException
                        {
                            Code = "InvalidOSSPrivateUrl",
                            Message = "ossPrivateUrl must be an HTTP(S) endpoint without userinfo, query or fragment",
                        };
                    }
                    string pathname = url.Pathname();
                    if (pathname == "")
                    {
                        pathname = "/";
                    }
                    if (pathname.EndsWith("/"))
                    {
                        pathname = "" + pathname + bucketName + "/";
                    }
                    else
                    {
                        pathname = "" + pathname + "/" + bucketName + "/";
                    }
                    string boundary = Darabonba.Utils.FormUtils.GetBoundary();
                    request_.Protocol = url.Protocol();
                    request_.Method = "POST";
                    request_.Pathname = pathname;
                    request_.Headers = new Dictionary<string, string>
                    {
                        {"host", urlHost},
                        {"date", Utils.GetDateUTCString()},
                        {"user-agent", UseragentClient.GetUserAgentValueWithMetadata(_userAgent, _disableSdkUserAgentInsights, "a", null, null, "p", UserAgentProductVersion())},
                        {"content-type", "multipart/form-data; boundary=" + boundary},
                    };
                    request_.Body = Darabonba.Utils.FormUtils.ToFileForm(form, boundary);
                    _lastRequest = request_;
                    Darabonba.Response response_ = Darabonba.Core.DoAction(request_, runtime_);
                    _lastResponse = response_;

                    string bodyStr = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        Dictionary<string, object> respMap = Darabonba.Utils.XmlUtils.ParseXml(bodyStr, null);
                        // 部分语言的 XML 解析结果不保留根节点 Error，两种结构均需兼容。
                        Dictionary<string, object> err = respMap;
                        object errNode = respMap.Get("Error");
                        if (errNode != null)
                        {
                            err = (Dictionary<string, object>)errNode;
                        }
                        throw new ClientException
                        {
                            Code = (string)err.Get("Code"),
                            Message = (string)err.Get("Message"),
                            StatusCode = response_.StatusCode,
                            Data = new Dictionary<string, object>
                            {
                                {"httpCode", response_.StatusCode},
                                {"requestId", (string)err.Get("RequestId")},
                                {"hostId", (string)err.Get("HostId")},
                            },
                        };
                    }
                    return Darabonba.Utils.XmlUtils.ParseXml(bodyStr, null);
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>通过 OSS PrivateLink 上传文件；Host 不拼接 Bucket，Bucket 放入 URL 路径。</para>
        /// </description>
        protected async Task<Dictionary<string, object>> PostOSSObjectWithURLAsync(string ossPrivateUrl, string bucketName, Dictionary<string, object> form, Darabonba.Models.RuntimeOptions runtime)
        {
            Dictionary<string, object> runtime_ = new Dictionary<string, object>
            {
                {"key", (string)Darabonba.Core.GetDefaultValue(runtime.Key, _key)},
                {"cert", (string)Darabonba.Core.GetDefaultValue(runtime.Cert, _cert)},
                {"ca", (string)Darabonba.Core.GetDefaultValue(runtime.Ca, _ca)},
                {"readTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ReadTimeout, _readTimeout))},
                {"connectTimeout", (int?)(Darabonba.Core.GetDefaultValue(runtime.ConnectTimeout, _connectTimeout))},
                {"httpProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpProxy, _httpProxy)},
                {"httpsProxy", (string)Darabonba.Core.GetDefaultValue(runtime.HttpsProxy, _httpsProxy)},
                {"noProxy", (string)Darabonba.Core.GetDefaultValue(runtime.NoProxy, _noProxy)},
                {"socks5Proxy", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5Proxy, _socks5Proxy)},
                {"socks5NetWork", (string)Darabonba.Core.GetDefaultValue(runtime.Socks5NetWork, _socks5NetWork)},
                {"maxIdleConns", (int?)(Darabonba.Core.GetDefaultValue(runtime.MaxIdleConns, _maxIdleConns))},
                {"ipv4Only", _ipv4Only},
                {"retryOptions", _retryOptions},
                {"ignoreSSL", (bool?)Darabonba.Core.GetDefaultValue(runtime.IgnoreSSL, false)},
                {"disableHttp2", (bool?)Darabonba.Core.GetDefaultValue(_disableHttp2, false)},
                {"tlsMinVersion", _tlsMinVersion},
            };

            Darabonba.RetryPolicy.RetryPolicyContext _retryPolicyContext = null;
            Darabonba.Request _lastRequest = null;
            Darabonba.Response _lastResponse = null;
            Exception _lastException = null;
            long _now = System.DateTime.Now.Millisecond;
            int _retriesAttempted = 0;
            _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
            {
                RetriesAttempted = _retriesAttempted
            };
            while (Darabonba.Core.ShouldRetry((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext))
            {
                if (_retriesAttempted > 0)
                {
                    int backoffTime = Darabonba.Core.GetBackoffDelay((Darabonba.RetryPolicy.RetryOptions)runtime_["retryOptions"], _retryPolicyContext);
                    if (backoffTime > 0)
                    {
                        await Task.Delay(backoffTime);
                    }
                }
                try
                {
                    Darabonba.Request request_ = new Darabonba.Request();
                    Darabonba.URL url = new Darabonba.URL("http://localhost");
                    string urlHost = "";
                    try
                    {
                        url = Darabonba.URL.Parse(ossPrivateUrl);
                        urlHost = url.Host();
                    }
                    catch (Exception)
                    {
                        throw new ClientException
                        {
                            Code = "InvalidOSSPrivateUrl",
                            Message = "ossPrivateUrl must be a valid HTTP(S) endpoint",
                        };
                    }
                    // 各语言 URL 解析器对空 userinfo、末尾 ? 和 # 的表示不一致，统一按原始地址拦截。
                    if (urlHost == null || (urlHost == "") || ((url.Protocol() != "http") && (url.Protocol() != "https")) || ossPrivateUrl.Contains("@") || ossPrivateUrl.Contains("?") || ossPrivateUrl.Contains("#"))
                    {
                        throw new ClientException
                        {
                            Code = "InvalidOSSPrivateUrl",
                            Message = "ossPrivateUrl must be an HTTP(S) endpoint without userinfo, query or fragment",
                        };
                    }
                    string pathname = url.Pathname();
                    if (pathname == "")
                    {
                        pathname = "/";
                    }
                    if (pathname.EndsWith("/"))
                    {
                        pathname = "" + pathname + bucketName + "/";
                    }
                    else
                    {
                        pathname = "" + pathname + "/" + bucketName + "/";
                    }
                    string boundary = Darabonba.Utils.FormUtils.GetBoundary();
                    request_.Protocol = url.Protocol();
                    request_.Method = "POST";
                    request_.Pathname = pathname;
                    request_.Headers = new Dictionary<string, string>
                    {
                        {"host", urlHost},
                        {"date", Utils.GetDateUTCString()},
                        {"user-agent", UseragentClient.GetUserAgentValueWithMetadata(_userAgent, _disableSdkUserAgentInsights, "a", null, null, "p", UserAgentProductVersion())},
                        {"content-type", "multipart/form-data; boundary=" + boundary},
                    };
                    request_.Body = Darabonba.Utils.FormUtils.ToFileForm(form, boundary);
                    _lastRequest = request_;
                    Darabonba.Response response_ = await Darabonba.Core.DoActionAsync(request_, runtime_);
                    _lastResponse = response_;

                    string bodyStr = Darabonba.Utils.StreamUtils.ReadAsString(response_.Body);
                    if ((response_.StatusCode >= 400) && (response_.StatusCode < 600))
                    {
                        Dictionary<string, object> respMap = Darabonba.Utils.XmlUtils.ParseXml(bodyStr, null);
                        // 部分语言的 XML 解析结果不保留根节点 Error，两种结构均需兼容。
                        Dictionary<string, object> err = respMap;
                        object errNode = respMap.Get("Error");
                        if (errNode != null)
                        {
                            err = (Dictionary<string, object>)errNode;
                        }
                        throw new ClientException
                        {
                            Code = (string)err.Get("Code"),
                            Message = (string)err.Get("Message"),
                            StatusCode = response_.StatusCode,
                            Data = new Dictionary<string, object>
                            {
                                {"httpCode", response_.StatusCode},
                                {"requestId", (string)err.Get("RequestId")},
                                {"hostId", (string)err.Get("HostId")},
                            },
                        };
                    }
                    return Darabonba.Utils.XmlUtils.ParseXml(bodyStr, null);
                }
                catch (Exception e)
                {
                    _retriesAttempted++;
                    _lastException = e;
                    _retryPolicyContext = new Darabonba.RetryPolicy.RetryPolicyContext
                    {
                        RetriesAttempted = _retriesAttempted,
                        Request = _lastRequest,
                        Response = _lastResponse,
                        Exception = _lastException
                    };
                }
            }

            throw Darabonba.Core.ThrowException(_retryPolicyContext);
        }

        // Older generated upload clients use this helper for nullable runtime options.
        public static object DefaultAny(object inputValue, object defaultValue)
        {
            return inputValue ?? defaultValue;
        }

        public Dictionary<string, object> CallApi(Params params_, OpenApiRequest request, AlibabaCloud.TeaUtil.Models.RuntimeOptions runtime)
        {
            Darabonba.Models.RuntimeOptions options = runtime;
            return CallApi(params_, request, options);
        }

        public Dictionary<string, object> CallApi(Params params_, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            if (params_.IsNull())
            {
                throw new ClientException
                {
                    Code = "ParameterMissing",
                    Message = "'params' can not be unset",
                };
            }
            if (_signatureVersion.IsNull() || _signatureVersion != "v4")
            {
                if (_signatureAlgorithm.IsNull() || _signatureAlgorithm != "v2")
                {
                    return DoRequest(params_, request, runtime);
                }
                else if ((params_.Style == "ROA") && (params_.ReqBodyType == "json"))
                {
                    return DoROARequest(params_.Action, params_.Version, params_.Protocol, params_.Method, params_.AuthType, params_.Pathname, params_.BodyType, request, runtime);
                }
                else if (params_.Style == "ROA")
                {
                    return DoROARequestWithForm(params_.Action, params_.Version, params_.Protocol, params_.Method, params_.AuthType, params_.Pathname, params_.BodyType, request, runtime);
                }
                else
                {
                    return DoRPCRequest(params_.Action, params_.Version, params_.Protocol, params_.Method, params_.AuthType, params_.BodyType, request, runtime);
                }
            }
            else
            {
                return Execute(params_, request, runtime);
            }
        }

        public Task<Dictionary<string, object>> CallApiAsync(Params params_, OpenApiRequest request, AlibabaCloud.TeaUtil.Models.RuntimeOptions runtime)
        {
            Darabonba.Models.RuntimeOptions options = runtime;
            return CallApiAsync(params_, request, options);
        }

        public async Task<Dictionary<string, object>> CallApiAsync(Params params_, OpenApiRequest request, Darabonba.Models.RuntimeOptions runtime)
        {
            if (params_.IsNull())
            {
                throw new ClientException
                {
                    Code = "ParameterMissing",
                    Message = "'params' can not be unset",
                };
            }
            if (_signatureVersion.IsNull() || _signatureVersion != "v4")
            {
                if (_signatureAlgorithm.IsNull() || _signatureAlgorithm != "v2")
                {
                    return await DoRequestAsync(params_, request, runtime);
                }
                else if ((params_.Style == "ROA") && (params_.ReqBodyType == "json"))
                {
                    return await DoROARequestAsync(params_.Action, params_.Version, params_.Protocol, params_.Method, params_.AuthType, params_.Pathname, params_.BodyType, request, runtime);
                }
                else if (params_.Style == "ROA")
                {
                    return await DoROARequestWithFormAsync(params_.Action, params_.Version, params_.Protocol, params_.Method, params_.AuthType, params_.Pathname, params_.BodyType, request, runtime);
                }
                else
                {
                    return await DoRPCRequestAsync(params_.Action, params_.Version, params_.Protocol, params_.Method, params_.AuthType, params_.BodyType, request, runtime);
                }
            }
            else
            {
                return await ExecuteAsync(params_, request, runtime);
            }
        }

        private string UserAgentEndpointSource(OpenApiRequest request)
        {
            if (request != null && !string.IsNullOrEmpty(request.EndpointOverride))
            {
                return "p";
            }
            lock (AttributeMapMergeLock)
            {
                string endpointSource = "u";
                if (!_attributeMap.IsNull() && _attributeMap.Key != null)
                {
                    string source;
                    if (_attributeMap.Key.TryGetValue("endpointSource", out source) &&
                        (source == "p" || source == "l" || source == "s" || source == "u"))
                    {
                        endpointSource = source;
                    }
                }
                if (endpointSource == "u" && string.IsNullOrEmpty(_endpoint) &&
                    (!string.IsNullOrEmpty(_productId) || !string.IsNullOrEmpty(_endpointRule) || (_endpointMap != null && _endpointMap.Count > 0)))
                {
                    // POP resolves productId/endpointRule/endpointMap locally.
                    return "l";
                }
                return endpointSource;
            }
        }

        private string UserAgentProductVersion()
        {
            lock (AttributeMapMergeLock)
            {
                if (!_attributeMap.IsNull() && _attributeMap.Key != null)
                {
                    string productVersion;
                    if (_attributeMap.Key.TryGetValue("productVersion", out productVersion) && !string.IsNullOrEmpty(productVersion))
                    {
                        return productVersion;
                    }
                }
                return null;
            }
        }

        private static readonly object AttributeMapMergeLock = new object();

        private static AttributeMap CopyAttributeMap(AttributeMap source)
        {
            return new AttributeMap
            {
                Key = source.Key == null ? new Dictionary<string, string>() : new Dictionary<string, string>(source.Key),
                Attributes = source.Attributes == null ? new Dictionary<string, object>() : new Dictionary<string, object>(source.Attributes)
            };
        }

        private static void IsolateAttributeMap(AttributeMap source, out AttributeMap before, out AttributeMap request)
        {
            lock (AttributeMapMergeLock)
            {
                before = CopyAttributeMap(source);
                request = CopyAttributeMap(source);
            }
        }

        private static void MergeAttributeMap(AttributeMap source, AttributeMap before, AttributeMap request)
        {
            lock (AttributeMapMergeLock)
            {
                source.Key = source.Key ?? new Dictionary<string, string>();
                var beforeKeys = before.Key ?? new Dictionary<string, string>();
                var requestKeys = request.Key ?? new Dictionary<string, string>();
                foreach (var key in beforeKeys.Keys)
                {
                    if (key != "endpointSource" && !requestKeys.ContainsKey(key))
                    {
                        source.Key.Remove(key);
                    }
                }
                foreach (var pair in requestKeys)
                {
                    string beforeValue;
                    if (pair.Key != "endpointSource" &&
                        (!beforeKeys.TryGetValue(pair.Key, out beforeValue) || pair.Value != beforeValue))
                    {
                        source.Key[pair.Key] = pair.Value;
                    }
                }
                var beforeAttributes = before.Attributes ?? new Dictionary<string, object>();
                var requestAttributes = request.Attributes ?? new Dictionary<string, object>();
                if (source.Attributes != null || requestAttributes.Count > 0)
                {
                    source.Attributes = source.Attributes ?? new Dictionary<string, object>();
                    foreach (var key in beforeAttributes.Keys)
                    {
                        if (!requestAttributes.ContainsKey(key))
                        {
                            source.Attributes.Remove(key);
                        }
                    }
                    foreach (var pair in requestAttributes)
                    {
                        object beforeValue;
                        if (!beforeAttributes.TryGetValue(pair.Key, out beforeValue) || !object.Equals(pair.Value, beforeValue))
                        {
                            source.Attributes[pair.Key] = pair.Value;
                        }
                    }
                }
            }
        }

        private AttributeMap AttributeMapForRequest()
        {
            // Only endpointSource is request-scoped. The original maps are passed
            // to every SPI callback so unrelated state keeps its old lifetime.
            return _attributeMap.IsNull() ? new AttributeMap() : _attributeMap;
        }

        private static string RequestHeader(IDictionary<string, string> headers, string name)
        {
            if (headers == null)
            {
                return null;
            }
            foreach (var pair in headers)
            {
                if (pair.Key.Equals(name, StringComparison.OrdinalIgnoreCase))
                {
                    return pair.Value;
                }
            }
            return null;
        }

        private static string RequestHost(IDictionary<string, string> headers)
        {
            if (headers == null)
            {
                return null;
            }
            string host;
            return headers.TryGetValue("host", out host) ? host : null;
        }

        private static bool UserAgentMatchesSnapshot(IDictionary<string, string> headers, string expected)
        {
            if (headers == null || expected == null)
            {
                return false;
            }
            bool matched = false;
            foreach (var pair in headers)
            {
                if (pair.Key.Equals("user-agent", StringComparison.OrdinalIgnoreCase))
                {
                    matched = true;
                    if (pair.Value != expected)
                    {
                        return false;
                    }
                }
            }
            return matched;
        }

        private static string CanonicalEndpointAuthority(string authority)
        {
            string value = (authority ?? string.Empty).Trim().ToLowerInvariant();
            string host = value;
            string port = string.Empty;
            if (value.StartsWith("[", StringComparison.Ordinal))
            {
                int closing = value.IndexOf(']');
                if (closing >= 0)
                {
                    host = value.Substring(0, closing + 1);
                    port = value.Substring(closing + 1);
                }
            }
            else
            {
                int colon = value.LastIndexOf(':');
                if (colon >= 0 && value.IndexOf(':') == colon)
                {
                    host = value.Substring(0, colon);
                    port = value.Substring(colon);
                }
            }
            return host.TrimEnd('.') + port;
        }

        private static bool EndpointAuthorityEqual(string left, string right)
        {
            return CanonicalEndpointAuthority(left) == CanonicalEndpointAuthority(right);
        }

        private static void ApplyUserAgentEndpointSource(InterceptorContext.InterceptorContextRequest request,
            string expected, string endpointSource)
        {
            if (request == null || !UserAgentMatchesSnapshot(request.Headers, expected))
            {
                return;
            }
            UseragentClient.ApplyUserAgentEndpointSource(request.Headers, endpointSource);
            if (request.UserAgent == expected)
            {
                request.UserAgent = RequestHeader(request.Headers, "user-agent");
            }
        }

        private string UserAgentEndpointSourceForSpi(OpenApiRequest request, AttributeMap attributeMap,
            string requestEndpoint, string finalEndpoint, string initialEndpointSource)
        {
            string endpointSource = initialEndpointSource;
            bool hasSpiSource = !attributeMap.IsNull() && attributeMap.Key != null && attributeMap.Key.ContainsKey("endpointSource");
            string source = hasSpiSource ? attributeMap.Key["endpointSource"] : null;
            if (!EndpointAuthorityEqual(finalEndpoint, requestEndpoint))
            {
                endpointSource = source == "p" || source == "l" || source == "s" || source == "u" ? source :
                    endpointSource == "l" && string.IsNullOrEmpty(_endpoint) &&
                    (!string.IsNullOrEmpty(_productId) || !string.IsNullOrEmpty(_endpointRule) || (_endpointMap != null && _endpointMap.Count > 0)) ? "l" : "u";
            }
            else if (hasSpiSource && (request == null || string.IsNullOrEmpty(request.EndpointOverride)))
            {
                endpointSource = source == "p" || source == "l" || source == "s" || source == "u" ? source : "u";
            }
            return endpointSource;
        }

        private string EndpointForRequest(OpenApiRequest request)
        {
            string endpoint = string.IsNullOrEmpty(request.EndpointOverride) ? _endpoint : request.EndpointOverride;
            AttributeMap attributes = AttributeMapWithEndpointSuffix();
            string suffix = null;
            if (attributes.Key != null) attributes.Key.TryGetValue("endpointSuffix", out suffix);
            if (string.IsNullOrWhiteSpace(suffix)) suffix = Environment.GetEnvironmentVariable("ALIBABA_CLOUD_ENDPOINT_SUFFIX");
            suffix = string.IsNullOrWhiteSpace(suffix) ? "aliyuncs.com" : suffix.Trim().ToLowerInvariant();
            const string old = ".aliyuncs.com";
            return !string.IsNullOrEmpty(endpoint) && suffix != "aliyuncs.com" && endpoint.EndsWith(old, StringComparison.Ordinal)
                ? endpoint.Substring(0, endpoint.Length - old.Length) + "." + suffix : endpoint;
        }

        protected AttributeMap AttributeMapWithEndpointSuffix()
        {
            AttributeMap attributeMap = new AttributeMap();
            if (!_attributeMap.IsNull())
            {
                attributeMap = _attributeMap;
            }
            if (!attributeMap.IsNull() && attributeMap.Key != null && attributeMap.Key.ContainsKey("endpointSuffix") && !string.IsNullOrWhiteSpace(attributeMap.Key["endpointSuffix"]))
            {
                return attributeMap;
            }
            if (string.IsNullOrEmpty(this._endpointSuffix))
            {
                return attributeMap;
            }
            Dictionary<string, string> keys = new Dictionary<string, string>();
            if (!attributeMap.IsNull() && attributeMap.Key != null)
            {
                foreach (KeyValuePair<string, string> item in attributeMap.Key)
                {
                    keys[item.Key] = item.Value;
                }
            }
            keys["endpointSuffix"] = this._endpointSuffix;
            AttributeMap copied = new AttributeMap();
            copied.Key = keys;
            if (!attributeMap.IsNull() && attributeMap.Attributes != null)
            {
                Dictionary<string, object> attributes = new Dictionary<string, object>();
                foreach (KeyValuePair<string, object> item in attributeMap.Attributes)
                {
                    attributes[item.Key] = item.Value;
                }
                copied.Attributes = attributes;
            }
            return copied;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get accesskey id by using credential</para>
        /// </description>
        /// 
        /// <returns>
        /// accesskey id
        /// </returns>
        public string GetAccessKeyId()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string accessKeyId = this._credential.GetAccessKeyId();
            return accessKeyId;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get accesskey id by using credential</para>
        /// </description>
        /// 
        /// <returns>
        /// accesskey id
        /// </returns>
        public async Task<string> GetAccessKeyIdAsync()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string accessKeyId = await this._credential.GetAccessKeyIdAsync();
            return accessKeyId;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get accesskey secret by using credential</para>
        /// </description>
        /// 
        /// <returns>
        /// accesskey secret
        /// </returns>
        public string GetAccessKeySecret()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string secret = this._credential.GetAccessKeySecret();
            return secret;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get accesskey secret by using credential</para>
        /// </description>
        /// 
        /// <returns>
        /// accesskey secret
        /// </returns>
        public async Task<string> GetAccessKeySecretAsync()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string secret = await this._credential.GetAccessKeySecretAsync();
            return secret;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get security token by using credential</para>
        /// </description>
        /// 
        /// <returns>
        /// security token
        /// </returns>
        public string GetSecurityToken()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string token = this._credential.GetSecurityToken();
            return token;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get security token by using credential</para>
        /// </description>
        /// 
        /// <returns>
        /// security token
        /// </returns>
        public async Task<string> GetSecurityTokenAsync()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string token = await this._credential.GetSecurityTokenAsync();
            return token;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get bearer token by credential</para>
        /// </description>
        /// 
        /// <returns>
        /// bearer token
        /// </returns>
        public string GetBearerToken()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string token = this._credential.GetBearerToken();
            return token;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get bearer token by credential</para>
        /// </description>
        /// 
        /// <returns>
        /// bearer token
        /// </returns>
        public async Task<string> GetBearerTokenAsync()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string token = this._credential.GetBearerToken();
            return token;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get credential type by credential</para>
        /// </description>
        /// 
        /// <returns>
        /// credential type e.g. access_key
        /// </returns>
        public string GetType()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string authType = this._credential.GetType();
            return authType;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>Get credential type by credential</para>
        /// </description>
        /// 
        /// <returns>
        /// credential type e.g. access_key
        /// </returns>
        public async Task<string> GetTypeAsync()
        {
            if (_credential.IsNull())
            {
                return "";
            }
            string authType = this._credential.GetType();
            return authType;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>If the endpointRule and config.endpoint are empty, throw error</para>
        /// </description>
        /// 
        /// <param name="config">
        /// config contains the necessary information to create a client
        /// </param>
        public void CheckConfig(AlibabaCloud.OpenApiClient.Models.Config config)
        {
            if (_endpointRule.IsNull() && config.Endpoint.IsNull())
            {
                throw new ClientException
                {
                    Code = "ParameterMissing",
                    Message = "'config.endpoint' can not be empty",
                };
            }
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>set gateway client</para>
        /// </description>
        /// 
        /// <param name="spi">
        /// .
        /// </param>
        public void SetGatewayClient(SPIClient spi)
        {
            this._spi = spi;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>set RPC header for debug</para>
        /// </description>
        /// 
        /// <param name="headers">
        /// headers for debug, this header can be used only once.
        /// </param>
        public void SetRpcHeaders(Dictionary<string, string> headers)
        {
            this._headers = headers;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>get RPC header for debug</para>
        /// </description>
        public Dictionary<string, string> GetRpcHeaders()
        {
            Dictionary<string, string> headers = _headers;
            this._headers = null;
            return headers;
        }

        /// <term><b>Description:</b></term>
        /// <description>
        /// <para>解析单次请求和全局配置中的 OSS 私网地址，空字符串回退到全局配置。</para>
        /// </description>
        protected string GetOSSPrivateUrl(Darabonba.Models.RuntimeOptions runtime)
        {
            if (!string.IsNullOrEmpty(runtime.OssPrivateUrl))
            {
                return runtime.OssPrivateUrl;
            }
            return _ossPrivateUrl;
        }

        public Dictionary<string, object> GetAccessDeniedDetail(Dictionary<string, object> err)
        {
            Dictionary<string, object> accessDeniedDetail = null;
            if (!err.Get("AccessDeniedDetail").IsNull())
            {
                Dictionary<string, object> detail1 = (Dictionary<string, object>)(err.Get("AccessDeniedDetail"));
                accessDeniedDetail = detail1;
            }
            else if (!err.Get("accessDeniedDetail").IsNull())
            {
                Dictionary<string, object> detail2 = (Dictionary<string, object>)(err.Get("accessDeniedDetail"));
                accessDeniedDetail = detail2;
            }
            return accessDeniedDetail;
        }

    }
}

