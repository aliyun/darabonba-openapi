// This file is auto-generated, don't edit it
import * as $dara from '@darabonba/typescript';
import OpenApiUtil, * as $OpenApiUtil from './utils';
import UserAgent from './internal/useragent';
import Credential, * as $Credential from '@alicloud/credentials';
import SPI, * as $SPI from '@alicloud/gateway-spi';
import * as fs from 'fs';
import { tmpdir } from 'os';
import { join } from 'path';
import { pipeline } from 'stream';


export * as $OpenApiUtil from './utils';
export { default as OpenApiUtil } from './utils';

import * as $_error from './exceptions/error';
export * from './exceptions/error';
import * as $_model from './models/model';
export * from './models/model';
import * as websocketUtils from './websocketUtils';
export * as websocketUtils from './websocketUtils';
export * as WebSocketUtils from './websocketUtils';
export * as $WebSocketUtils from './websocketUtils';

function cloneAttributeMap(source: $SPI.AttributeMap): $SPI.AttributeMap {
  return new $SPI.AttributeMap({
    key: source.key ? { ...source.key } : undefined,
    attributes: source.attributes ? { ...source.attributes } : undefined,
  });
}

function userAgentMatchesSnapshot(headers: { [key: string]: string }, expected?: string): boolean {
  if (expected === undefined) {
    return false;
  }
  let matched = false;
  for (const key of Object.keys(headers || {})) {
    if (key.toLowerCase() === 'user-agent') {
      matched = true;
      if (headers[key] !== expected) {
        return false;
      }
    }
  }
  return matched;
}

function userAgentMetadata(client: Client, request?: $OpenApiUtil.OpenApiRequest): { endpointSource: string; productVersion?: string } {
  let endpointSource = "u";
  const key = client._attributeMap && client._attributeMap.key;
  if (request && request.endpointOverride) {
    endpointSource = "p";
  } else if (key) {
    const source = key["endpointSource"];
    if (source === "p" || source === "l" || source === "s" || source === "u") {
      endpointSource = source;
    }
  }
  if (endpointSource === "u" && !client._endpoint &&
    (client._productId || client._endpointRule || (client._endpointMap && Object.keys(client._endpointMap).length > 0))) {
    // POP resolves productId/endpointRule/endpointMap locally before returning the endpoint.
    endpointSource = "l";
  }
  const metadata: { endpointSource: string; productVersion?: string } = { endpointSource: endpointSource };
  if (key && key["productVersion"]) {
    metadata.productVersion = key["productVersion"];
  }
  return metadata;
}

function applyUserAgent(client: Client, request: $OpenApiUtil.OpenApiRequest, headers: { [key: string]: string },
  asyncCall: string, authType: string, credentialModel: any): void {
  const metadata = userAgentMetadata(client, request);
  UserAgent.applyUserAgentForAuthTypeWithSnapshot(headers, client._userAgent,
    client._disableSdkUserAgentInsights, asyncCall, authType, UserAgent.credentialSnapshotType(credentialModel),
    UserAgent.credentialModelPath(credentialModel), metadata.endpointSource, metadata.productVersion);
}

function canonicalEndpointAuthority(authority?: string): string {
  const value = (authority || '').trim().toLowerCase();
  let host = value;
  let port = '';
  if (value.charAt(0) === '[') {
    const closing = value.indexOf(']');
    if (closing !== -1) {
      host = value.substring(0, closing + 1);
      port = value.substring(closing + 1);
    }
  } else {
    const colon = value.lastIndexOf(':');
    if (colon !== -1 && value.indexOf(':') === colon) {
      host = value.substring(0, colon);
      port = value.substring(colon);
    }
  }
  return (host.charAt(host.length - 1) === '.' ? host.substring(0, host.length - 1) : host) + port;
}

function endpointAuthorityEqual(left?: string, right?: string): boolean {
  return canonicalEndpointAuthority(left) === canonicalEndpointAuthority(right);
}

function mergeAttributeMap(source: $SPI.AttributeMap, before: $SPI.AttributeMap, request: $SPI.AttributeMap): void {
  const keys = source.key || {};
  const beforeKeys = before.key || {};
  const requestKeys = request.key || {};
  for (const key of Object.keys(beforeKeys)) {
    if (key !== "endpointSource" && !Object.prototype.hasOwnProperty.call(requestKeys, key)) {
      delete keys[key];
    }
  }
  for (const key of Object.keys(requestKeys)) {
    if (key !== "endpointSource" && (!Object.prototype.hasOwnProperty.call(beforeKeys, key) || requestKeys[key] !== beforeKeys[key])) {
      keys[key] = requestKeys[key];
    }
  }
  source.key = keys;
  if (source.attributes !== undefined || request.attributes !== undefined) {
    const attributes = source.attributes || {};
    const beforeAttributes = before.attributes || {};
    const requestAttributes = request.attributes || {};
    for (const key of Object.keys(beforeAttributes)) {
      if (!Object.prototype.hasOwnProperty.call(requestAttributes, key)) {
        delete attributes[key];
      }
    }
    for (const key of Object.keys(requestAttributes)) {
      if (!Object.prototype.hasOwnProperty.call(beforeAttributes, key) || requestAttributes[key] !== beforeAttributes[key]) {
        attributes[key] = requestAttributes[key];
      }
    }
    source.attributes = attributes;
  }
}

export default class Client {
  _endpoint: string;
  _regionId: string;
  _protocol: string;
  _method: string;
  _userAgent: string;
  _disableSdkUserAgentInsights: boolean;
  _endpointRule: string;
  _endpointMap: {[key: string ]: string};
  _suffix: string;
  _endpointSuffix: string;
  _readTimeout: number;
  _connectTimeout: number;
  _httpProxy: string;
  _httpsProxy: string;
  _socks5Proxy: string;
  _socks5NetWork: string;
  _noProxy: string;
  _network: string;
  _productId: string;
  _maxIdleConns: number;
  _endpointType: string;
  _openPlatformEndpoint: string;
  _ossPrivateUrl: string;
  _credential: Credential;
  _signatureVersion: string;
  _signatureAlgorithm: string;
  _headers: {[key: string ]: string};
  _spi: SPI;
  _globalParameters: $OpenApiUtil.GlobalParameters;
  _key: string;
  _cert: string;
  _ca: string;
  _disableHttp2: boolean;
  _retryOptions: $dara.RetryOptions;
  _tlsMinVersion: string;
  _ipv4Only: boolean;
  _attributeMap: $SPI.AttributeMap;

  /**
   * @remarks
   * Init client with Config
   * 
   * @param config - config contains the necessary information to create a client
   */
  constructor(config: $OpenApiUtil.Config) {
    if ($dara.isNull(config)) {
      throw new $_error.ClientError({
        code: "ParameterMissing",
        message: "'config' can not be unset",
      });
    }

    if ($dara.isNull(this._attributeMap)) {
      this._attributeMap = new $SPI.AttributeMap({ });
    }
    if ($dara.isNull(this._attributeMap.key)) {
      this._attributeMap.key = { };
    }
    if (this.constructor === Client) {
      this._attributeMap.key["productVersion"] = "n";
      this._attributeMap.key["endpointSource"] = config.endpoint ? "p" : "u";
    }

    if ((!$dara.isNull(config.accessKeyId) && config.accessKeyId != "") && (!$dara.isNull(config.accessKeySecret) && config.accessKeySecret != "")) {
      if (!$dara.isNull(config.securityToken) && config.securityToken != "") {
        config.type = "sts";
      } else {
        config.type = "access_key";
      }

      let credentialConfig = new $Credential.Config({
        accessKeyId: config.accessKeyId,
        type: config.type,
        accessKeySecret: config.accessKeySecret,
      });
      credentialConfig.securityToken = config.securityToken;
      this._credential = new Credential(credentialConfig);
    } else if (!$dara.isNull(config.bearerToken) && config.bearerToken != "") {
      let cc = new $Credential.Config({
        type: "bearer",
        bearerToken: config.bearerToken,
      });
      this._credential = new Credential(cc);
    } else if (!$dara.isNull(config.credential)) {
      this._credential = config.credential;
    }

    if ($dara.isNull(config.userAgent)) {
      this._userAgent = process.env["ALIBABA_CLOUD_USER_AGENT"];
    } else {
      this._userAgent = config.userAgent;
    }
    this._disableSdkUserAgentInsights = config.disableSdkUserAgentInsights;

    this._endpoint = config.endpoint;
    this._endpointType = config.endpointType;
    this._ossPrivateUrl = config.ossPrivateUrl;
    this._network = config.network;
    this._suffix = config.suffix;
    if ($dara.isNull(config.endpointSuffix) || !config.endpointSuffix) {
      this._endpointSuffix = process.env.ALIBABA_CLOUD_ENDPOINT_SUFFIX;
    } else {
      this._endpointSuffix = config.endpointSuffix;
    }
    this._protocol = config.protocol;
    this._method = config.method;
    this._regionId = config.regionId;
    this._readTimeout = config.readTimeout;
    this._connectTimeout = config.connectTimeout;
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
    this._retryOptions = config.retryOptions;
    this._tlsMinVersion = config.tlsMinVersion;
    this._ipv4Only = config.ipv4Only;
  }

  /**
   * @remarks
   * Encapsulate the request and invoke the network
   * 
   * @param action - api name
   * @param version - product version
   * @param protocol - http or https
   * @param method - e.g. GET
   * @param authType - authorization type e.g. AK
   * @param bodyType - response body type e.g. String
   * @param request - object of OpenApiRequest
   * @param runtime - which controls some details of call api, such as retry times
   * @returns the response
   */
  async doRPCRequest(action: string, version: string, protocol: string, method: string, authType: string, bodyType: string, request: $OpenApiUtil.OpenApiRequest, runtime: $dara.RuntimeOptions): Promise<{[key: string]: any}> {
    let credentialPathFromSnapshot: string;
    let credentialModel: any;
    let _runtime: { [key: string]: any } = {
      key: runtime.key || this._key,
      cert: runtime.cert || this._cert,
      ca: runtime.ca || this._ca,
      readTimeout: runtime.readTimeout || this._readTimeout,
      connectTimeout: runtime.connectTimeout || this._connectTimeout,
      httpProxy: runtime.httpProxy || this._httpProxy,
      httpsProxy: runtime.httpsProxy || this._httpsProxy,
      noProxy: runtime.noProxy || this._noProxy,
      socks5Proxy: runtime.socks5Proxy || this._socks5Proxy,
      socks5NetWork: runtime.socks5NetWork || this._socks5NetWork,
      maxIdleConns: runtime.maxIdleConns || this._maxIdleConns,
      ipv4Only: this._ipv4Only,
      retryOptions: this._retryOptions,
      ignoreSSL: runtime.ignoreSSL,
      tlsMinVersion: this._tlsMinVersion,
    }

    let _retriesAttempted = 0;
    let _lastRequest = null, _lastResponse = null;
    let _context = new $dara.RetryPolicyContext({
      retriesAttempted: _retriesAttempted,
    });
    while ($dara.shouldRetry(_runtime['retryOptions'], _context)) {
      let _backoffTime = 0;
      if (_retriesAttempted > 0) {
        _backoffTime = $dara.getBackoffDelay(_runtime['retryOptions'], _context);
        if (_backoffTime > 0) {
          await $dara.sleep(_backoffTime);
        }
      }

      const _retryAttempts = _retriesAttempted;
      _retriesAttempted = _retriesAttempted + 1;
      try {
        let request_ = new $dara.Request();
        request_.protocol = this._protocol || protocol;
        request_.method = method;
        request_.pathname = "/";
        let globalQueries : {[key: string ]: string} = { };
        let globalHeaders : {[key: string ]: string} = { };
        if (!$dara.isNull(this._globalParameters)) {
          let globalParams = this._globalParameters;
          if (!$dara.isNull(globalParams.queries)) {
            globalQueries = globalParams.queries;
          }

          if (!$dara.isNull(globalParams.headers)) {
            globalHeaders = globalParams.headers;
          }

        }

        let extendsHeaders : {[key: string ]: string} = { };
        let extendsQueries : {[key: string ]: string} = { };
        if (!$dara.isNull(runtime.extendsParameters)) {
          let extendsParameters = runtime.extendsParameters;
          if (!$dara.isNull(extendsParameters.headers)) {
            extendsHeaders = extendsParameters.headers;
          }

          if (!$dara.isNull(extendsParameters.queries)) {
            extendsQueries = extendsParameters.queries;
          }

        }

        request_.query = {
          Action: action,
          Format: "json",
          Version: version,
          Timestamp: OpenApiUtil.getTimestamp(),
          SignatureNonce: OpenApiUtil.getNonce(),
          ...globalQueries,
          ...extendsQueries,
          ...request.query,
        };
        let headers = this.getRpcHeaders();
        if ($dara.isNull(headers)) {
          // endpoint is setted in product client
          request_.headers = {
            host: this.endpointForRequest(request),
            'x-acs-version': version,
            'x-acs-action': action,
            ...globalHeaders,
            ...extendsHeaders,
            ...request.headers,
          };
        } else {
          request_.headers = {
            host: this.endpointForRequest(request),
            'x-acs-version': version,
            'x-acs-action': action,
            ...globalHeaders,
            ...extendsHeaders,
            ...request.headers,
            ...headers,
          };
        }

        OpenApiUtil.applyRetryHeaders(request_.headers, _retryAttempts, _backoffTime);

        if (!$dara.isNull(request.body)) {
          let m = request.body;
          let tmp = OpenApiUtil.query(m);
          request_.body = new $dara.BytesReadable($dara.Form.toFormString(tmp));
          request_.headers["content-type"] = "application/x-www-form-urlencoded";
        }

        if (authType != "Anonymous") {
          if ($dara.isNull(this._credential)) {
            throw new $_error.ClientError({
              code: `InvalidCredentials`,
              message: `Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.`,
            });
          }

          credentialModel = await this._credential.getCredential();
          credentialPathFromSnapshot = (credentialModel as { credentialPath?: string }).credentialPath;
          if (!$dara.isNull(credentialModel.providerName)) {
            request_.headers["x-acs-credentials-provider"] = credentialModel.providerName;
          }

          let credentialType = credentialModel.type;
          if (credentialType == "bearer") {
            let bearerToken = credentialModel.bearerToken;
            request_.query["BearerToken"] = bearerToken;
            request_.query["SignatureType"] = "BEARERTOKEN";
          } else if (credentialType == "id_token") {
            let idToken = credentialModel.securityToken;
            request_.headers["x-acs-zero-trust-idtoken"] = idToken;
          } else {
            let accessKeyId = credentialModel.accessKeyId;
            let accessKeySecret = credentialModel.accessKeySecret;
            let securityToken = credentialModel.securityToken;
            if (!$dara.isNull(securityToken) && securityToken != "") {
              request_.query["SecurityToken"] = securityToken;
            }

            request_.query["SignatureMethod"] = "HMAC-SHA1";
            request_.query["SignatureVersion"] = "1.0";
            request_.query["AccessKeyId"] = accessKeyId;
            let t : {[key: string ]: any} = null;
            if (!$dara.isNull(request.body)) {
              t = request.body;
            }

            let signedParam = {
              ...request_.query,
              ...OpenApiUtil.query(t),
            };
            request_.query["Signature"] = OpenApiUtil.getRPCSignature(signedParam, request_.method, accessKeySecret);
          }

        }

        request_.headers = { ...request_.headers };
        applyUserAgent(this, request, request_.headers, 'a', authType, credentialModel);
        _lastRequest = request_;
        let response_ = await $dara.doAction(request_, _runtime);
        _lastResponse = response_;

        if ((response_.statusCode >= 400) && (response_.statusCode < 600)) {
          let _res = await $dara.Stream.readAsJSON(response_.body);
          let err = _res;
          let requestId = err["RequestId"] || err["requestId"];
          let code = err["Code"] || err["code"];
          let retryAfter = OpenApiUtil.getThrottlingTimeLeft(response_.headers);
          if (!$dara.isNull(retryAfter)) {
            throw new $_error.ThrottlingError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              retryAfter: retryAfter,
              data: err,
              requestId: `${requestId}`,
            });
          } else if ((response_.statusCode >= 400) && (response_.statusCode < 500)) {
            throw new $_error.ClientError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              data: err,
              accessDeniedDetail: this.getAccessDeniedDetail(err),
              requestId: `${requestId}`,
            });
          } else {
            throw new $_error.ServerError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              data: err,
              requestId: `${requestId}`,
            });
          }

        }

        if (bodyType == "binary") {
          let resp = {
            body: response_.body,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
          return resp;
        } else if (bodyType == "byte") {
          let byt = await $dara.Stream.readAsBytes(response_.body);
          return {
            body: byt,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (bodyType == "string") {
          let _str = await $dara.Stream.readAsString(response_.body);
          return {
            body: _str,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (bodyType == "json") {
          let obj = await $dara.Stream.readAsJSON(response_.body);
          let res = obj;
          return {
            body: res,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (bodyType == "array") {
          let arr = await $dara.Stream.readAsJSON(response_.body);
          return {
            body: arr,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else {
          return {
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        }

      } catch (ex) {
        _context = new $dara.RetryPolicyContext({
          retriesAttempted : _retriesAttempted,
          httpRequest : _lastRequest,
          httpResponse : _lastResponse,
          exception : ex,
        });
        continue;
      }
    }

    throw $dara.newUnretryableError(_context);
  }

  /**
   * @remarks
   * Encapsulate the request and invoke the network
   * 
   * @param action - api name
   * @param version - product version
   * @param protocol - http or https
   * @param method - e.g. GET
   * @param authType - authorization type e.g. AK
   * @param pathname - pathname of every api
   * @param bodyType - response body type e.g. String
   * @param request - object of OpenApiRequest
   * @param runtime - which controls some details of call api, such as retry times
   * @returns the response
   */
  async doROARequest(action: string, version: string, protocol: string, method: string, authType: string, pathname: string, bodyType: string, request: $OpenApiUtil.OpenApiRequest, runtime: $dara.RuntimeOptions): Promise<{[key: string]: any}> {
    let credentialPathFromSnapshot: string;
    let credentialModel: any;
    let _runtime: { [key: string]: any } = {
      key: runtime.key || this._key,
      cert: runtime.cert || this._cert,
      ca: runtime.ca || this._ca,
      readTimeout: runtime.readTimeout || this._readTimeout,
      connectTimeout: runtime.connectTimeout || this._connectTimeout,
      httpProxy: runtime.httpProxy || this._httpProxy,
      httpsProxy: runtime.httpsProxy || this._httpsProxy,
      noProxy: runtime.noProxy || this._noProxy,
      socks5Proxy: runtime.socks5Proxy || this._socks5Proxy,
      socks5NetWork: runtime.socks5NetWork || this._socks5NetWork,
      maxIdleConns: runtime.maxIdleConns || this._maxIdleConns,
      ipv4Only: this._ipv4Only,
      retryOptions: this._retryOptions,
      ignoreSSL: runtime.ignoreSSL,
      tlsMinVersion: this._tlsMinVersion,
    }

    let _retriesAttempted = 0;
    let _lastRequest = null, _lastResponse = null;
    let _context = new $dara.RetryPolicyContext({
      retriesAttempted: _retriesAttempted,
    });
    while ($dara.shouldRetry(_runtime['retryOptions'], _context)) {
      let _backoffTime = 0;
      if (_retriesAttempted > 0) {
        _backoffTime = $dara.getBackoffDelay(_runtime['retryOptions'], _context);
        if (_backoffTime > 0) {
          await $dara.sleep(_backoffTime);
        }
      }

      const _retryAttempts = _retriesAttempted;
      _retriesAttempted = _retriesAttempted + 1;
      try {
        let request_ = new $dara.Request();
        request_.protocol = this._protocol || protocol;
        request_.method = method;
        request_.pathname = pathname;
        let globalQueries : {[key: string ]: string} = { };
        let globalHeaders : {[key: string ]: string} = { };
        if (!$dara.isNull(this._globalParameters)) {
          let globalParams = this._globalParameters;
          if (!$dara.isNull(globalParams.queries)) {
            globalQueries = globalParams.queries;
          }

          if (!$dara.isNull(globalParams.headers)) {
            globalHeaders = globalParams.headers;
          }

        }

        let extendsHeaders : {[key: string ]: string} = { };
        let extendsQueries : {[key: string ]: string} = { };
        if (!$dara.isNull(runtime.extendsParameters)) {
          let extendsParameters = runtime.extendsParameters;
          if (!$dara.isNull(extendsParameters.headers)) {
            extendsHeaders = extendsParameters.headers;
          }

          if (!$dara.isNull(extendsParameters.queries)) {
            extendsQueries = extendsParameters.queries;
          }

        }

        request_.headers = {
          date: OpenApiUtil.getDateUTCString(),
          host: this.endpointForRequest(request),
          accept: "application/json",
          'x-acs-signature-nonce': OpenApiUtil.getNonce(),
          'x-acs-signature-method': "HMAC-SHA1",
          'x-acs-signature-version': "1.0",
          'x-acs-version': version,
          'x-acs-action': action,
          ...globalHeaders,
          ...extendsHeaders,
          ...request.headers,
        };
        OpenApiUtil.applyRetryHeaders(request_.headers, _retryAttempts, _backoffTime);
        if (!$dara.isNull(request.body)) {
          request_.body = new $dara.BytesReadable(typeof request.body === "string" ? request.body : JSON.stringify(request.body));
          request_.headers["content-type"] = "application/json; charset=utf-8";
        }

        request_.query = {
          ...globalQueries,
          ...extendsQueries,
        };
        if (!$dara.isNull(request.query)) {
          request_.query = {
            ...request_.query,
            ...request.query,
          };
        }

        if (authType != "Anonymous") {
          if ($dara.isNull(this._credential)) {
            throw new $_error.ClientError({
              code: `InvalidCredentials`,
              message: `Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.`,
            });
          }

          credentialModel = await this._credential.getCredential();
          credentialPathFromSnapshot = (credentialModel as { credentialPath?: string }).credentialPath;
          if (!$dara.isNull(credentialModel.providerName)) {
            request_.headers["x-acs-credentials-provider"] = credentialModel.providerName;
          }

          let credentialType = credentialModel.type;
          if (credentialType == "bearer") {
            let bearerToken = credentialModel.bearerToken;
            request_.headers["x-acs-bearer-token"] = bearerToken;
            request_.headers["x-acs-signature-type"] = "BEARERTOKEN";
          } else if (credentialType == "id_token") {
            let idToken = credentialModel.securityToken;
            request_.headers["x-acs-zero-trust-idtoken"] = idToken;
          } else {
            let accessKeyId = credentialModel.accessKeyId;
            let accessKeySecret = credentialModel.accessKeySecret;
            let securityToken = credentialModel.securityToken;
            if (!$dara.isNull(securityToken) && securityToken != "") {
              request_.headers["x-acs-accesskey-id"] = accessKeyId;
              request_.headers["x-acs-security-token"] = securityToken;
            }

            let stringToSign = OpenApiUtil.getStringToSign(request_);
            request_.headers["authorization"] = `acs ${accessKeyId}:${OpenApiUtil.getROASignature(stringToSign, accessKeySecret)}`;
          }

        }

        request_.headers = { ...request_.headers };
        applyUserAgent(this, request, request_.headers, 'a', authType, credentialModel);
        _lastRequest = request_;
        let response_ = await $dara.doAction(request_, _runtime);
        _lastResponse = response_;

        if (response_.statusCode == 204) {
          return {
            headers: response_.headers,
          };
        }

        if ((response_.statusCode >= 400) && (response_.statusCode < 600)) {
          let _res = await $dara.Stream.readAsJSON(response_.body);
          let err = _res;
          let requestId = err["RequestId"] || err["requestId"];
          requestId = requestId || err["requestid"];
          let code = err["Code"] || err["code"];
          let retryAfter = OpenApiUtil.getThrottlingTimeLeft(response_.headers);
          if (!$dara.isNull(retryAfter)) {
            throw new $_error.ThrottlingError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              retryAfter: retryAfter,
              data: err,
              requestId: `${requestId}`,
            });
          } else if ((response_.statusCode >= 400) && (response_.statusCode < 500)) {
            throw new $_error.ClientError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              data: err,
              accessDeniedDetail: this.getAccessDeniedDetail(err),
              requestId: `${requestId}`,
            });
          } else {
            throw new $_error.ServerError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              data: err,
              requestId: `${requestId}`,
            });
          }

        }

        if (bodyType == "binary") {
          let resp = {
            body: response_.body,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
          return resp;
        } else if (bodyType == "byte") {
          let byt = await $dara.Stream.readAsBytes(response_.body);
          return {
            body: byt,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (bodyType == "string") {
          let _str = await $dara.Stream.readAsString(response_.body);
          return {
            body: _str,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (bodyType == "json") {
          let obj = await $dara.Stream.readAsJSON(response_.body);
          let res = obj;
          return {
            body: res,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (bodyType == "array") {
          let arr = await $dara.Stream.readAsJSON(response_.body);
          return {
            body: arr,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else {
          return {
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        }

      } catch (ex) {
        _context = new $dara.RetryPolicyContext({
          retriesAttempted : _retriesAttempted,
          httpRequest : _lastRequest,
          httpResponse : _lastResponse,
          exception : ex,
        });
        continue;
      }
    }

    throw $dara.newUnretryableError(_context);
  }

  /**
   * @remarks
   * Encapsulate the request and invoke the network with form body
   * 
   * @param action - api name
   * @param version - product version
   * @param protocol - http or https
   * @param method - e.g. GET
   * @param authType - authorization type e.g. AK
   * @param pathname - pathname of every api
   * @param bodyType - response body type e.g. String
   * @param request - object of OpenApiRequest
   * @param runtime - which controls some details of call api, such as retry times
   * @returns the response
   */
  async doROARequestWithForm(action: string, version: string, protocol: string, method: string, authType: string, pathname: string, bodyType: string, request: $OpenApiUtil.OpenApiRequest, runtime: $dara.RuntimeOptions): Promise<{[key: string]: any}> {
    let credentialPathFromSnapshot: string;
    let credentialModel: any;
    let _runtime: { [key: string]: any } = {
      key: runtime.key || this._key,
      cert: runtime.cert || this._cert,
      ca: runtime.ca || this._ca,
      readTimeout: runtime.readTimeout || this._readTimeout,
      connectTimeout: runtime.connectTimeout || this._connectTimeout,
      httpProxy: runtime.httpProxy || this._httpProxy,
      httpsProxy: runtime.httpsProxy || this._httpsProxy,
      noProxy: runtime.noProxy || this._noProxy,
      socks5Proxy: runtime.socks5Proxy || this._socks5Proxy,
      socks5NetWork: runtime.socks5NetWork || this._socks5NetWork,
      maxIdleConns: runtime.maxIdleConns || this._maxIdleConns,
      ipv4Only: this._ipv4Only,
      retryOptions: this._retryOptions,
      ignoreSSL: runtime.ignoreSSL,
      tlsMinVersion: this._tlsMinVersion,
    }

    let _retriesAttempted = 0;
    let _lastRequest = null, _lastResponse = null;
    let _context = new $dara.RetryPolicyContext({
      retriesAttempted: _retriesAttempted,
    });
    while ($dara.shouldRetry(_runtime['retryOptions'], _context)) {
      let _backoffTime = 0;
      if (_retriesAttempted > 0) {
        _backoffTime = $dara.getBackoffDelay(_runtime['retryOptions'], _context);
        if (_backoffTime > 0) {
          await $dara.sleep(_backoffTime);
        }
      }

      const _retryAttempts = _retriesAttempted;
      _retriesAttempted = _retriesAttempted + 1;
      try {
        let request_ = new $dara.Request();
        request_.protocol = this._protocol || protocol;
        request_.method = method;
        request_.pathname = pathname;
        let globalQueries : {[key: string ]: string} = { };
        let globalHeaders : {[key: string ]: string} = { };
        if (!$dara.isNull(this._globalParameters)) {
          let globalParams = this._globalParameters;
          if (!$dara.isNull(globalParams.queries)) {
            globalQueries = globalParams.queries;
          }

          if (!$dara.isNull(globalParams.headers)) {
            globalHeaders = globalParams.headers;
          }

        }

        let extendsHeaders : {[key: string ]: string} = { };
        let extendsQueries : {[key: string ]: string} = { };
        if (!$dara.isNull(runtime.extendsParameters)) {
          let extendsParameters = runtime.extendsParameters;
          if (!$dara.isNull(extendsParameters.headers)) {
            extendsHeaders = extendsParameters.headers;
          }

          if (!$dara.isNull(extendsParameters.queries)) {
            extendsQueries = extendsParameters.queries;
          }

        }

        request_.headers = {
          date: OpenApiUtil.getDateUTCString(),
          host: this.endpointForRequest(request),
          accept: "application/json",
          'x-acs-signature-nonce': OpenApiUtil.getNonce(),
          'x-acs-signature-method': "HMAC-SHA1",
          'x-acs-signature-version': "1.0",
          'x-acs-version': version,
          'x-acs-action': action,
          ...globalHeaders,
          ...extendsHeaders,
          ...request.headers,
        };
        OpenApiUtil.applyRetryHeaders(request_.headers, _retryAttempts, _backoffTime);
        if (!$dara.isNull(request.body)) {
          let m = request.body;
          request_.body = new $dara.BytesReadable(OpenApiUtil.toForm(m));
          request_.headers["content-type"] = "application/x-www-form-urlencoded";
        }

        request_.query = {
          ...globalQueries,
          ...extendsQueries,
        };
        if (!$dara.isNull(request.query)) {
          request_.query = {
            ...request_.query,
            ...request.query,
          };
        }

        if (authType != "Anonymous") {
          if ($dara.isNull(this._credential)) {
            throw new $_error.ClientError({
              code: `InvalidCredentials`,
              message: `Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.`,
            });
          }

          credentialModel = await this._credential.getCredential();
          credentialPathFromSnapshot = (credentialModel as { credentialPath?: string }).credentialPath;
          if (!$dara.isNull(credentialModel.providerName)) {
            request_.headers["x-acs-credentials-provider"] = credentialModel.providerName;
          }

          let credentialType = credentialModel.type;
          if (credentialType == "bearer") {
            let bearerToken = credentialModel.bearerToken;
            request_.headers["x-acs-bearer-token"] = bearerToken;
            request_.headers["x-acs-signature-type"] = "BEARERTOKEN";
          } else if (credentialType == "id_token") {
            let idToken = credentialModel.securityToken;
            request_.headers["x-acs-zero-trust-idtoken"] = idToken;
          } else {
            let accessKeyId = credentialModel.accessKeyId;
            let accessKeySecret = credentialModel.accessKeySecret;
            let securityToken = credentialModel.securityToken;
            if (!$dara.isNull(securityToken) && securityToken != "") {
              request_.headers["x-acs-accesskey-id"] = accessKeyId;
              request_.headers["x-acs-security-token"] = securityToken;
            }

            let stringToSign = OpenApiUtil.getStringToSign(request_);
            request_.headers["authorization"] = `acs ${accessKeyId}:${OpenApiUtil.getROASignature(stringToSign, accessKeySecret)}`;
          }

        }

        request_.headers = { ...request_.headers };
        applyUserAgent(this, request, request_.headers, 'a', authType, credentialModel);
        _lastRequest = request_;
        let response_ = await $dara.doAction(request_, _runtime);
        _lastResponse = response_;

        if (response_.statusCode == 204) {
          return {
            headers: response_.headers,
          };
        }

        if ((response_.statusCode >= 400) && (response_.statusCode < 600)) {
          let _res = await $dara.Stream.readAsJSON(response_.body);
          let err = _res;
          let requestId = err["RequestId"] || err["requestId"];
          let code = err["Code"] || err["code"];
          let retryAfter = OpenApiUtil.getThrottlingTimeLeft(response_.headers);
          if (!$dara.isNull(retryAfter)) {
            throw new $_error.ThrottlingError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              retryAfter: retryAfter,
              data: err,
              requestId: `${requestId}`,
            });
          } else if ((response_.statusCode >= 400) && (response_.statusCode < 500)) {
            throw new $_error.ClientError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              data: err,
              accessDeniedDetail: this.getAccessDeniedDetail(err),
              requestId: `${requestId}`,
            });
          } else {
            throw new $_error.ServerError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              data: err,
              requestId: `${requestId}`,
            });
          }

        }

        if (bodyType == "binary") {
          let resp = {
            body: response_.body,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
          return resp;
        } else if (bodyType == "byte") {
          let byt = await $dara.Stream.readAsBytes(response_.body);
          return {
            body: byt,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (bodyType == "string") {
          let _str = await $dara.Stream.readAsString(response_.body);
          return {
            body: _str,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (bodyType == "json") {
          let obj = await $dara.Stream.readAsJSON(response_.body);
          let res = obj;
          return {
            body: res,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (bodyType == "array") {
          let arr = await $dara.Stream.readAsJSON(response_.body);
          return {
            body: arr,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else {
          return {
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        }

      } catch (ex) {
        _context = new $dara.RetryPolicyContext({
          retriesAttempted : _retriesAttempted,
          httpRequest : _lastRequest,
          httpResponse : _lastResponse,
          exception : ex,
        });
        continue;
      }
    }

    throw $dara.newUnretryableError(_context);
  }

  /**
   * @remarks
   * Encapsulate the request and invoke the network
   * 
   * @param action - api name
   * @param version - product version
   * @param protocol - http or https
   * @param method - e.g. GET
   * @param authType - authorization type e.g. AK
   * @param bodyType - response body type e.g. String
   * @param request - object of OpenApiRequest
   * @param runtime - which controls some details of call api, such as retry times
   * @returns the response
   */
  async doRequest(params: $OpenApiUtil.Params, request: $OpenApiUtil.OpenApiRequest, runtime: $dara.RuntimeOptions): Promise<{[key: string]: any}> {
    let credentialPathFromSnapshot: string;
    let credentialModel: any;
    const protocol = `${this._protocol || params.protocol || ''}`.toLowerCase();
    let isWebSocket = protocol === 'ws' || protocol === 'wss';
    let wsHandler: $dara.WebSocketHandler | undefined;
    let websocketSubProtocol = '';

    if (isWebSocket) {
      websocketSubProtocol = params.websocketSubProtocol || '';
      if (!websocketSubProtocol) {
        throw new Error('websocketSubProtocol is required: please set it in params.websocketSubProtocol');
      }
      if (websocketSubProtocol !== websocketUtils.SubProtocolAWAP && websocketSubProtocol !== websocketUtils.SubProtocolGeneral) {
        throw new Error(`websocketSubProtocol must be 'awap' or 'general', got: ${websocketSubProtocol}`);
      }

      request.headers = request.headers || {};
      request.headers['sec-websocket-protocol'] = websocketSubProtocol;
      wsHandler = $dara.getWebSocketHandler(runtime);
      if (!wsHandler) {
        throw new Error('WebSocketHandler is required: please set it in runtime.WebSocketHandler');
      }
    }

    let _runtime: { [key: string]: any } = {
      key: runtime.key || this._key,
      cert: runtime.cert || this._cert,
      ca: runtime.ca || this._ca,
      readTimeout: runtime.readTimeout || this._readTimeout,
      connectTimeout: runtime.connectTimeout || this._connectTimeout,
      httpProxy: runtime.httpProxy || this._httpProxy,
      httpsProxy: runtime.httpsProxy || this._httpsProxy,
      noProxy: runtime.noProxy || this._noProxy,
      socks5Proxy: runtime.socks5Proxy || this._socks5Proxy,
      socks5NetWork: runtime.socks5NetWork || this._socks5NetWork,
      maxIdleConns: runtime.maxIdleConns || this._maxIdleConns,
      ipv4Only: this._ipv4Only,
      retryOptions: this._retryOptions,
      ignoreSSL: runtime.ignoreSSL,
      tlsMinVersion: this._tlsMinVersion,
    };

    if (isWebSocket) {
      _runtime = {
        ..._runtime,
        webSocketPingInterval: $dara.getWebSocketPingInterval(runtime),
        webSocketPongTimeout: $dara.getWebSocketPongTimeout(runtime),
        webSocketEnableReconnect: $dara.getWebSocketEnableReconnect(runtime),
        webSocketReconnectInterval: $dara.getWebSocketReconnectInterval(runtime),
        webSocketMaxReconnectTimes: $dara.getWebSocketMaxReconnectTimes(runtime),
        webSocketWriteTimeout: $dara.getWebSocketWriteTimeout(runtime),
        webSocketHandshakeTimeout: $dara.getWebSocketHandshakeTimeout(runtime),
        webSocketHandler: wsHandler,
      };
    }

    let _retriesAttempted = 0;
    let _lastRequest = null, _lastResponse = null;
    let _context = new $dara.RetryPolicyContext({
      retriesAttempted: _retriesAttempted,
    });
    while ($dara.shouldRetry(_runtime['retryOptions'], _context)) {
      let _backoffTime = 0;
      if (_retriesAttempted > 0) {
        _backoffTime = $dara.getBackoffDelay(_runtime['retryOptions'], _context);
        if (_backoffTime > 0) {
          await $dara.sleep(_backoffTime);
        }
      }

      const _retryAttempts = _retriesAttempted;
      _retriesAttempted = _retriesAttempted + 1;
      try {
        let request_ = new $dara.Request();
        request_.protocol = this._protocol || params.protocol;
        request_.method = params.method;
        request_.pathname = params.pathname;
        let globalQueries : {[key: string ]: string} = { };
        let globalHeaders : {[key: string ]: string} = { };
        if (!$dara.isNull(this._globalParameters)) {
          let globalParams = this._globalParameters;
          if (!$dara.isNull(globalParams.queries)) {
            globalQueries = globalParams.queries;
          }

          if (!$dara.isNull(globalParams.headers)) {
            globalHeaders = globalParams.headers;
          }

        }

        let extendsHeaders : {[key: string ]: string} = { };
        let extendsQueries : {[key: string ]: string} = { };
        if (!$dara.isNull(runtime.extendsParameters)) {
          let extendsParameters = runtime.extendsParameters;
          if (!$dara.isNull(extendsParameters.headers)) {
            extendsHeaders = extendsParameters.headers;
          }

          if (!$dara.isNull(extendsParameters.queries)) {
            extendsQueries = extendsParameters.queries;
          }

        }

        request_.query = {
          ...globalQueries,
          ...extendsQueries,
          ...request.query,
        };
        // endpoint is setted in product client
        request_.headers = {
          host: this.endpointForRequest(request),
          'x-acs-version': params.version,
          'x-acs-action': params.action,
          'x-acs-date': OpenApiUtil.getTimestamp(),
          'x-acs-signature-nonce': OpenApiUtil.getNonce(),
          accept: "application/json",
          ...globalHeaders,
          ...extendsHeaders,
          ...request.headers,
        };
        if (params.style == "RPC") {
          let headers = this.getRpcHeaders();
          if (!$dara.isNull(headers)) {
            request_.headers = {
              ...request_.headers,
              ...headers,
            };
          }

        }

        OpenApiUtil.applyRetryHeaders(request_.headers, _retryAttempts, _backoffTime);

        let signatureAlgorithm = this._signatureAlgorithm || "ACS3-HMAC-SHA256";
        let hashedRequestPayload = OpenApiUtil.hash(Buffer.from("", "utf-8"), signatureAlgorithm);
        if (!$dara.isNull(request.stream)) {
          let tmp = await $dara.Stream.readAsBytes(request.stream);
          hashedRequestPayload = OpenApiUtil.hash(tmp, signatureAlgorithm);
          request_.body = new $dara.BytesReadable(tmp);
          request_.headers["content-type"] = "application/octet-stream";
        } else {
          if (!$dara.isNull(request.body)) {
            if (params.reqBodyType == "byte") {
              let byteObj = Buffer.from(request.body);
              hashedRequestPayload = OpenApiUtil.hash(byteObj, signatureAlgorithm);
              request_.body = new $dara.BytesReadable(byteObj);
            } else if (params.reqBodyType == "json") {
              let jsonObj = typeof request.body === "string" ? request.body : JSON.stringify(request.body);
              hashedRequestPayload = OpenApiUtil.hash(Buffer.from(jsonObj, "utf8"), signatureAlgorithm);
              request_.body = new $dara.BytesReadable(jsonObj);
              request_.headers["content-type"] = "application/json; charset=utf-8";
            } else {
              let m = request.body;
              let formObj = OpenApiUtil.toForm(m);
              hashedRequestPayload = OpenApiUtil.hash(Buffer.from(formObj, "utf8"), signatureAlgorithm);
              request_.body = new $dara.BytesReadable(formObj);
              request_.headers["content-type"] = "application/x-www-form-urlencoded";
            }

          }

        }

        request_.headers["x-acs-content-sha256"] = hashedRequestPayload.toString("hex");
        if (params.authType != "Anonymous") {
          if ($dara.isNull(this._credential)) {
            throw new $_error.ClientError({
              code: `InvalidCredentials`,
              message: `Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.`,
            });
          }

          credentialModel = await this._credential.getCredential();
          credentialPathFromSnapshot = (credentialModel as { credentialPath?: string }).credentialPath;
          if (!$dara.isNull(credentialModel.providerName)) {
            request_.headers["x-acs-credentials-provider"] = credentialModel.providerName;
          }

          let authType = credentialModel.type;
          if (authType == "bearer") {
            let bearerToken = credentialModel.bearerToken;
            request_.headers["x-acs-bearer-token"] = bearerToken;
            if (params.style == "RPC") {
              request_.query["SignatureType"] = "BEARERTOKEN";
            } else {
              request_.headers["x-acs-signature-type"] = "BEARERTOKEN";
            }

          } else if (authType == "id_token") {
            let idToken = credentialModel.securityToken;
            request_.headers["x-acs-zero-trust-idtoken"] = idToken;
          } else {
            let accessKeyId = credentialModel.accessKeyId;
            let accessKeySecret = credentialModel.accessKeySecret;
            let securityToken = credentialModel.securityToken;
            if (!$dara.isNull(securityToken) && securityToken != "") {
              request_.headers["x-acs-accesskey-id"] = accessKeyId;
              request_.headers["x-acs-security-token"] = securityToken;
            }

            request_.headers["Authorization"] = OpenApiUtil.getAuthorization(request_, signatureAlgorithm, hashedRequestPayload.toString("hex"), accessKeyId, accessKeySecret);
          }

        } else {
          if (params.style == "RPC") {
            request_.query["Format"] = "json";
          }
        }

        request_.headers = { ...request_.headers };
        applyUserAgent(this, request, request_.headers, 'a', params.authType, credentialModel);
        _lastRequest = request_;
        if (isWebSocket) {
          const streamHandler = new websocketUtils.StreamHandler(
            wsHandler!,
            websocketSubProtocol,
          );
          const wsRuntime = $dara.cast({
            ..._runtime,
            webSocketHandler: streamHandler,
          }, new $dara.RuntimeOptions({}));
          // ipv4Only is not a RuntimeOptions field, so cast() drops it.
          wsRuntime['ipv4Only'] = _runtime['ipv4Only'];
          const { client: wsClient, response: response_ } = await $dara.newWebSocketClientAndConnect(request_, wsRuntime);
          const wsClientObj = websocketUtils.newWebSocketClient(wsClient, response_);
          streamHandler.client = wsClientObj;
          return {
            webSocketClient: wsClientObj,
          };
        }

        let response_ = await $dara.doAction(request_, _runtime);
        _lastResponse = response_;

        if ((response_.statusCode >= 400) && (response_.statusCode < 600)) {
          let err : {[key: string ]: any} = { };
          if (!$dara.isNull(response_.headers["content-type"]) && response_.headers["content-type"] == "text/xml;charset=utf-8") {
            let _str = await $dara.Stream.readAsString(response_.body);
            let respMap = $dara.XML.parseXml(_str, null);
            err = respMap["Error"];
          } else {
            let _res = await $dara.Stream.readAsJSON(response_.body);
            err = _res;
          }

          let requestId = err["RequestId"] || err["requestId"];
          let code = err["Code"] || err["code"];
          let retryAfter = OpenApiUtil.getThrottlingTimeLeft(response_.headers);
          if (!$dara.isNull(retryAfter)) {
            throw new $_error.ThrottlingError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              retryAfter: retryAfter,
              data: err,
              requestId: `${requestId}`,
            });
          } else if ((response_.statusCode >= 400) && (response_.statusCode < 500)) {
            throw new $_error.ClientError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              data: err,
              accessDeniedDetail: this.getAccessDeniedDetail(err),
              requestId: `${requestId}`,
            });
          } else {
            throw new $_error.ServerError({
              statusCode: response_.statusCode,
              code: `${code}`,
              message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${requestId}`,
              detail: `${err["Detail"] || err["detail"]}`,
              description: `${err["Description"] || err["description"]}`,
              data: err,
              requestId: `${requestId}`,
            });
          }

        }

        if (params.bodyType == "binary") {
          let resp = {
            body: response_.body,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
          return resp;
        } else if (params.bodyType == "byte") {
          let byt = await $dara.Stream.readAsBytes(response_.body);
          return {
            body: byt,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (params.bodyType == "string") {
          let respStr = await $dara.Stream.readAsString(response_.body);
          return {
            body: respStr,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (params.bodyType == "json") {
          let obj = await $dara.Stream.readAsJSON(response_.body);
          let res = obj;
          return {
            body: res,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else if (params.bodyType == "array") {
          let arr = await $dara.Stream.readAsJSON(response_.body);
          return {
            body: arr,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        } else {
          let anything = await $dara.Stream.readAsString(response_.body);
          return {
            body: anything,
            headers: response_.headers,
            statusCode: response_.statusCode,
          };
        }

      } catch (ex) {
        _context = new $dara.RetryPolicyContext({
          retriesAttempted : _retriesAttempted,
          httpRequest : _lastRequest,
          httpResponse : _lastResponse,
          exception : ex,
        });
        continue;
      }
    }

    throw $dara.newUnretryableError(_context);
  }

  /**
   * @remarks
   * Encapsulate the request and invoke the network
   * 
   * @param action - api name
   * @param version - product version
   * @param protocol - http or https
   * @param method - e.g. GET
   * @param authType - authorization type e.g. AK
   * @param bodyType - response body type e.g. String
   * @param request - object of OpenApiRequest
   * @param runtime - which controls some details of call api, such as retry times
   * @returns the response
   */
  async execute(params: $OpenApiUtil.Params, request: $OpenApiUtil.OpenApiRequest, runtime: $dara.RuntimeOptions): Promise<{[key: string]: any}> {
    let _runtime: { [key: string]: any } = {
      key: runtime.key || this._key,
      cert: runtime.cert || this._cert,
      ca: runtime.ca || this._ca,
      readTimeout: runtime.readTimeout || this._readTimeout,
      connectTimeout: runtime.connectTimeout || this._connectTimeout,
      httpProxy: runtime.httpProxy || this._httpProxy,
      httpsProxy: runtime.httpsProxy || this._httpsProxy,
      noProxy: runtime.noProxy || this._noProxy,
      socks5Proxy: runtime.socks5Proxy || this._socks5Proxy,
      socks5NetWork: runtime.socks5NetWork || this._socks5NetWork,
      maxIdleConns: runtime.maxIdleConns || this._maxIdleConns,
      ipv4Only: this._ipv4Only,
      retryOptions: this._retryOptions,
      ignoreSSL: runtime.ignoreSSL,
      tlsMinVersion: this._tlsMinVersion,
      disableHttp2: this._disableHttp2 || false,
    }

    let _retriesAttempted = 0;
    let _lastRequest = null, _lastResponse = null;
    let _context = new $dara.RetryPolicyContext({
      retriesAttempted: _retriesAttempted,
    });
    while ($dara.shouldRetry(_runtime['retryOptions'], _context)) {
      let _backoffTime = 0;
      if (_retriesAttempted > 0) {
        _backoffTime = $dara.getBackoffDelay(_runtime['retryOptions'], _context);
        if (_backoffTime > 0) {
          await $dara.sleep(_backoffTime);
        }
      }

      const _retryAttempts = _retriesAttempted;
      _retriesAttempted = _retriesAttempted + 1;
      try {
        let request_ = new $dara.Request();
        // spi = new Gateway();//Gateway implements SPI，这一步在产品 SDK 中实例化
        let headers = this.getRpcHeaders();
        let globalQueries : {[key: string ]: string} = { };
        let globalHeaders : {[key: string ]: string} = { };
        if (!$dara.isNull(this._globalParameters)) {
          let globalParams = this._globalParameters;
          if (!$dara.isNull(globalParams.queries)) {
            globalQueries = globalParams.queries;
          }

          if (!$dara.isNull(globalParams.headers)) {
            globalHeaders = globalParams.headers;
          }

        }

        let extendsHeaders : {[key: string ]: string} = { };
        let extendsQueries : {[key: string ]: string} = { };
        if (!$dara.isNull(runtime.extendsParameters)) {
          let extendsParameters = runtime.extendsParameters;
          if (!$dara.isNull(extendsParameters.headers)) {
            extendsHeaders = extendsParameters.headers;
          }

          if (!$dara.isNull(extendsParameters.queries)) {
            extendsQueries = extendsParameters.queries;
          }

        }

        // The SPI signing point asks the credential for material while signing.
        // Freeze this request's acquisition so the signed material and the
        // reported cp come from one snapshot.
        let uaCredential: Credential = this._credential;
        let uaCredentialType: string | undefined;
        let uaCredentialPath: string | undefined;
        if (params.authType === 'Anonymous') {
          uaCredentialType = 'anonymous';
        } else if (!$dara.isNull(this._credential)) {
          const uaModel: any = await this._credential.getCredential();
          uaCredentialType = uaModel.type;
          uaCredentialPath = uaModel.credentialPath;
          uaCredential = <any>{
            getType: () => String(uaModel.type || ''),
            getBearerToken: () => uaModel.bearerToken,
            getAccessKeyId: async () => uaModel.accessKeyId,
            getAccessKeySecret: async () => uaModel.accessKeySecret,
            getSecurityToken: async () => uaModel.securityToken,
            getCredential: async () => uaModel,
          };
        }
        const uaHeaders = { ...globalHeaders, ...extendsHeaders, ...request.headers, ...headers };
        const initialUserAgentMetadata = userAgentMetadata(this, request);
        UserAgent.applyUserAgentForAuthTypeWithSnapshot(uaHeaders, this._userAgent,
          this._disableSdkUserAgentInsights, 'a', params.authType, uaCredentialType, uaCredentialPath,
          initialUserAgentMetadata.endpointSource, initialUserAgentMetadata.productVersion);
        const initialUserAgentHeader = Object.keys(uaHeaders).find(key => key.toLowerCase() === 'user-agent');
        const initialUserAgent = initialUserAgentHeader === undefined ? undefined : uaHeaders[initialUserAgentHeader];
        let requestContext = new $SPI.InterceptorContextRequest({
          headers: uaHeaders,
          query: {
            ...globalQueries,
            ...extendsQueries,
            ...request.query,
          },
          body: request.body,
          stream: request.stream,
          hostMap: request.hostMap,
          pathname: params.pathname,
          productId: this._productId,
          action: params.action,
          version: params.version,
          protocol: this._protocol || params.protocol,
          method: this._method || params.method,
          authType: params.authType,
          bodyType: params.bodyType,
          reqBodyType: params.reqBodyType,
          style: params.style,
          credential: uaCredential,
          signatureVersion: this._signatureVersion,
          signatureAlgorithm: this._signatureAlgorithm,
          userAgent: initialUserAgent,
        });
        const requestEndpoint = this.endpointForRequest(request);
        let configurationContext = new $SPI.InterceptorContextConfiguration({
          regionId: this._regionId,
          endpoint: requestEndpoint,
          endpointRule: this._endpointRule,
          endpointMap: this._endpointMap,
          endpointType: this._endpointType,
          network: this._network,
          suffix: this._suffix,
        });
        let interceptorContext = new $SPI.InterceptorContext({
          request: requestContext,
          configuration: configurationContext,
        });
        if (!this._attributeMap) {
          this._attributeMap = new $SPI.AttributeMap({});
        }
        const sharedAttributeMap = this._attributeMap;
        const originalAttributeMap = cloneAttributeMap(sharedAttributeMap);
        let attributeMap = cloneAttributeMap(sharedAttributeMap);
        attributeMap.key = attributeMap.key || {};
        originalAttributeMap.key = originalAttributeMap.key || {};
        if (this._endpointSuffix && !(attributeMap.key["endpointSuffix"] || "").trim()) {
          originalAttributeMap.key["endpointSuffix"] = this._endpointSuffix;
          attributeMap.key["endpointSuffix"] = this._endpointSuffix;
        }
        // Only UA provenance is request-scoped. Other SPI changes are merged back.
        delete attributeMap.key["endpointSource"];
        try {
          // 1. spi.modifyConfiguration(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
          await this._spi.modifyConfiguration(interceptorContext, attributeMap);
          attributeMap.key = attributeMap.key || {};
          let userAgentMetadata = { ...initialUserAgentMetadata };
          const hasSpiSource = Object.prototype.hasOwnProperty.call(attributeMap.key, "endpointSource");
          const source = attributeMap.key["endpointSource"];
          if (!endpointAuthorityEqual(interceptorContext.configuration.endpoint, requestEndpoint)) {
            const locallyResolved = userAgentMetadata.endpointSource === "l" && !this._endpoint &&
              (this._productId || this._endpointRule || (this._endpointMap && Object.keys(this._endpointMap).length > 0));
            userAgentMetadata.endpointSource = source === "p" || source === "l" || source === "s" || source === "u"
              ? source : (locallyResolved ? "l" : "u");
          } else if (hasSpiSource && !(request && request.endpointOverride)) {
            userAgentMetadata.endpointSource = source === "p" || source === "l" || source === "s" || source === "u" ? source : "u";
          }
          const preparedUserAgent = initialUserAgent;
          let requestHeaders = interceptorContext.request.headers || {};
          if (Object.isFrozen(requestHeaders)) {
            requestHeaders = { ...requestHeaders };
          }
          interceptorContext.request.headers = requestHeaders;
          let userAgentHeader = Object.keys(requestHeaders)
            .find(key => key.toLowerCase() === 'user-agent');
          let configuredUserAgent = userAgentHeader === undefined ? undefined : requestHeaders[userAgentHeader];
          let sdkUserAgentOwned = false;
          if (configuredUserAgent === undefined) {
            UserAgent.applyUserAgentForAuthTypeWithSnapshot(requestHeaders, this._userAgent,
              this._disableSdkUserAgentInsights, 'a', params.authType, uaCredentialType, uaCredentialPath,
              userAgentMetadata.endpointSource, userAgentMetadata.productVersion);
            userAgentHeader = Object.keys(requestHeaders).find(key => key.toLowerCase() === 'user-agent');
            configuredUserAgent = userAgentHeader === undefined ? undefined : requestHeaders[userAgentHeader];
            sdkUserAgentOwned = this._disableSdkUserAgentInsights !== true;
            if (interceptorContext.request.userAgent == null || interceptorContext.request.userAgent === preparedUserAgent) {
              interceptorContext.request.userAgent = configuredUserAgent;
            }
          } else if (this._disableSdkUserAgentInsights !== true && userAgentMatchesSnapshot(requestHeaders, preparedUserAgent)) {
            UserAgent.applyUserAgentEndpointSource(requestHeaders, userAgentMetadata.endpointSource);
            userAgentHeader = Object.keys(requestHeaders).find(key => key.toLowerCase() === 'user-agent');
            configuredUserAgent = userAgentHeader === undefined ? undefined : requestHeaders[userAgentHeader];
            sdkUserAgentOwned = true;
            if (interceptorContext.request.userAgent == null || interceptorContext.request.userAgent === preparedUserAgent) {
              interceptorContext.request.userAgent = configuredUserAgent;
            }
          }
          const configuredEndpoint = interceptorContext.configuration.endpoint;
          // 2. spi.modifyRequest(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
          await this._spi.modifyRequest(interceptorContext, attributeMap);
          const finalHeaders = interceptorContext.request.headers || {};
          const finalHost = finalHeaders["host"];
          if (sdkUserAgentOwned && finalHost !== undefined && !endpointAuthorityEqual(finalHost, configuredEndpoint) &&
            userAgentMatchesSnapshot(finalHeaders, configuredUserAgent)) {
            if (Object.isFrozen(interceptorContext.request.headers)) {
              interceptorContext.request.headers = { ...interceptorContext.request.headers };
            }
            UserAgent.applyUserAgentEndpointSource(interceptorContext.request.headers, "u");
            const correctedHeader = Object.keys(interceptorContext.request.headers)
              .find(key => key.toLowerCase() === "user-agent");
            const correctedUserAgent = correctedHeader === undefined ? undefined :
              interceptorContext.request.headers[correctedHeader];
            if (interceptorContext.request.userAgent === configuredUserAgent) {
              interceptorContext.request.userAgent = correctedUserAgent;
            }
          }
          request_.protocol = interceptorContext.request.protocol;
          request_.method = interceptorContext.request.method;
          request_.pathname = interceptorContext.request.pathname;
          request_.query = interceptorContext.request.query;
          request_.body = interceptorContext.request.stream;
          request_.headers = interceptorContext.request.headers;
          _lastRequest = request_;
          let response_ = await $dara.doAction(request_, _runtime);
          _lastResponse = response_;

          let responseContext = new $SPI.InterceptorContextResponse({
            statusCode: response_.statusCode,
            headers: response_.headers,
            body: response_.body,
          });
          interceptorContext.response = responseContext;
          // 3. spi.modifyResponse(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
          await this._spi.modifyResponse(interceptorContext, attributeMap);
          let resp = {
            headers: interceptorContext.response.headers,
            statusCode: interceptorContext.response.statusCode,
            body: interceptorContext.response.deserializedBody,
          };
          return resp;
        } finally {
          mergeAttributeMap(sharedAttributeMap, originalAttributeMap, attributeMap);
        }
      } catch (ex) {
        _context = new $dara.RetryPolicyContext({
          retriesAttempted : _retriesAttempted,
          httpRequest : _lastRequest,
          httpResponse : _lastResponse,
          exception : ex,
        });
        continue;
      }
    }

    throw $dara.newUnretryableError(_context);
  }

  async *callSSEApi(params: $OpenApiUtil.Params, request: $OpenApiUtil.OpenApiRequest, runtime: $dara.RuntimeOptions): AsyncGenerator<$_model.SSEResponse, any, unknown> {
    let credentialPathFromSnapshot: string;
    let credentialModel: any;
    let _runtime: { [key: string]: any } = {
      key: runtime.key || this._key,
      cert: runtime.cert || this._cert,
      ca: runtime.ca || this._ca,
      readTimeout: runtime.readTimeout || this._readTimeout,
      connectTimeout: runtime.connectTimeout || this._connectTimeout,
      httpProxy: runtime.httpProxy || this._httpProxy,
      httpsProxy: runtime.httpsProxy || this._httpsProxy,
      noProxy: runtime.noProxy || this._noProxy,
      socks5Proxy: runtime.socks5Proxy || this._socks5Proxy,
      socks5NetWork: runtime.socks5NetWork || this._socks5NetWork,
      maxIdleConns: runtime.maxIdleConns || this._maxIdleConns,
      ipv4Only: this._ipv4Only,
      retryOptions: this._retryOptions,
      ignoreSSL: runtime.ignoreSSL,
      tlsMinVersion: this._tlsMinVersion,
    }

    let _retriesAttempted = 0;
    let _lastRequest = null, _lastResponse = null;
    let _context = new $dara.RetryPolicyContext({
      retriesAttempted: _retriesAttempted,
    });
    while ($dara.shouldRetry(_runtime['retryOptions'], _context)) {
      let _backoffTime = 0;
      if (_retriesAttempted > 0) {
        _backoffTime = $dara.getBackoffDelay(_runtime['retryOptions'], _context);
        if (_backoffTime > 0) {
          await $dara.sleep(_backoffTime);
        }
      }

      const _retryAttempts = _retriesAttempted;
      _retriesAttempted = _retriesAttempted + 1;
      try {
        let request_ = new $dara.Request();
        request_.protocol = this._protocol || params.protocol;
        request_.method = params.method;
        request_.pathname = params.pathname;
        let globalQueries : {[key: string ]: string} = { };
        let globalHeaders : {[key: string ]: string} = { };
        if (!$dara.isNull(this._globalParameters)) {
          let globalParams = this._globalParameters;
          if (!$dara.isNull(globalParams.queries)) {
            globalQueries = globalParams.queries;
          }

          if (!$dara.isNull(globalParams.headers)) {
            globalHeaders = globalParams.headers;
          }

        }

        let extendsHeaders : {[key: string ]: string} = { };
        let extendsQueries : {[key: string ]: string} = { };
        if (!$dara.isNull(runtime.extendsParameters)) {
          let extendsParameters = runtime.extendsParameters;
          if (!$dara.isNull(extendsParameters.headers)) {
            extendsHeaders = extendsParameters.headers;
          }

          if (!$dara.isNull(extendsParameters.queries)) {
            extendsQueries = extendsParameters.queries;
          }

        }

        request_.query = {
          ...globalQueries,
          ...extendsQueries,
          ...request.query,
        };
        // endpoint is setted in product client
        request_.headers = {
          host: this.endpointForRequest(request),
          'x-acs-version': params.version,
          'x-acs-action': params.action,
          'x-acs-date': OpenApiUtil.getTimestamp(),
          'x-acs-signature-nonce': OpenApiUtil.getNonce(),
          accept: "application/json",
          ...extendsHeaders,
          ...globalHeaders,
          ...request.headers,
        };
        if (params.style == "RPC") {
          let headers = this.getRpcHeaders();
          if (!$dara.isNull(headers)) {
            request_.headers = {
              ...request_.headers,
              ...headers,
            };
          }

        }

        OpenApiUtil.applyRetryHeaders(request_.headers, _retryAttempts, _backoffTime);

        let signatureAlgorithm = this._signatureAlgorithm || "ACS3-HMAC-SHA256";
        let hashedRequestPayload = OpenApiUtil.hash(Buffer.from("", "utf-8"), signatureAlgorithm);
        if (!$dara.isNull(request.stream)) {
          let tmp = await $dara.Stream.readAsBytes(request.stream);
          hashedRequestPayload = OpenApiUtil.hash(tmp, signatureAlgorithm);
          request_.body = new $dara.BytesReadable(tmp);
          request_.headers["content-type"] = "application/octet-stream";
        } else {
          if (!$dara.isNull(request.body)) {
            if (params.reqBodyType == "byte") {
              let byteObj = Buffer.from(request.body);
              hashedRequestPayload = OpenApiUtil.hash(byteObj, signatureAlgorithm);
              request_.body = new $dara.BytesReadable(byteObj);
            } else if (params.reqBodyType == "json") {
              let jsonObj = typeof request.body === "string" ? request.body : JSON.stringify(request.body);
              hashedRequestPayload = OpenApiUtil.hash(Buffer.from(jsonObj, "utf8"), signatureAlgorithm);
              request_.body = new $dara.BytesReadable(jsonObj);
              request_.headers["content-type"] = "application/json; charset=utf-8";
            } else {
              let m = request.body;
              let formObj = OpenApiUtil.toForm(m);
              hashedRequestPayload = OpenApiUtil.hash(Buffer.from(formObj, "utf8"), signatureAlgorithm);
              request_.body = new $dara.BytesReadable(formObj);
              request_.headers["content-type"] = "application/x-www-form-urlencoded";
            }

          }

        }

        request_.headers["x-acs-content-sha256"] = hashedRequestPayload.toString("hex");
        if (params.authType != "Anonymous") {
          credentialModel = await this._credential.getCredential();
          credentialPathFromSnapshot = (credentialModel as { credentialPath?: string }).credentialPath;
          if (!$dara.isNull(credentialModel.providerName)) {
            request_.headers["x-acs-credentials-provider"] = credentialModel.providerName;
          }

          let authType = credentialModel.type;
          if (authType == "bearer") {
            let bearerToken = credentialModel.bearerToken;
            request_.headers["x-acs-bearer-token"] = bearerToken;
          } else if (authType == "id_token") {
            let idToken = credentialModel.securityToken;
            request_.headers["x-acs-zero-trust-idtoken"] = idToken;
          } else {
            let accessKeyId = credentialModel.accessKeyId;
            let accessKeySecret = credentialModel.accessKeySecret;
            let securityToken = credentialModel.securityToken;
            if (!$dara.isNull(securityToken) && securityToken != "") {
              request_.headers["x-acs-accesskey-id"] = accessKeyId;
              request_.headers["x-acs-security-token"] = securityToken;
            }

            request_.headers["Authorization"] = OpenApiUtil.getAuthorization(request_, signatureAlgorithm, hashedRequestPayload.toString("hex"), accessKeyId, accessKeySecret);
          }

        }

        request_.headers = { ...request_.headers };
        applyUserAgent(this, request, request_.headers, 'a', params.authType, credentialModel);
        _lastRequest = request_;
        let response_ = await $dara.doAction(request_, _runtime);
        _lastResponse = response_;

        if ((response_.statusCode >= 400) && (response_.statusCode < 600)) {
          let err : {[key: string ]: any} = { };
          if (!$dara.isNull(response_.headers["content-type"]) && response_.headers["content-type"] == "text/xml;charset=utf-8") {
            let _str = await $dara.Stream.readAsString(response_.body);
            let respMap = $dara.XML.parseXml(_str, null);
            err = respMap["Error"];
          } else {
            let _res = await $dara.Stream.readAsJSON(response_.body);
            err = _res;
          }

          err["statusCode"] = response_.statusCode;
          throw $dara.newError({
            code: `${err["Code"] || err["code"]}`,
            message: `code: ${response_.statusCode}, ${err["Message"] || err["message"]} request id: ${err["RequestId"] || err["requestId"]}`,
            data: err,
            detail: `${err["Detail"] || err["detail"]}`,
            description: `${err["Description"] || err["description"]}`,
            accessDeniedDetail: err["AccessDeniedDetail"] || err["accessDeniedDetail"],
          });
        }

        let events = await $dara.Stream.readAsSSE(response_.body);

        for await (let event of events) {
          yield new $_model.SSEResponse({
            statusCode: response_.statusCode,
            headers: response_.headers,
            event: event,
          });
        }
        return null;
      } catch (ex) {
        _context = new $dara.RetryPolicyContext({
          retriesAttempted : _retriesAttempted,
          httpRequest : _lastRequest,
          httpResponse : _lastResponse,
          exception : ex,
        });
        continue;
      }
    }

    throw $dara.newUnretryableError(_context);
  }

  /**
   * @remarks
   * 通过 OSS PrivateLink 上传文件；Host 不拼接 Bucket，Bucket 放入 URL 路径。
   */
  protected async postOSSObjectWithURL(ossPrivateUrl: string, bucketName: string, form: {[key: string]: any}, runtime: $dara.RuntimeOptions): Promise<{[key: string]: any}> {
    let _runtime: { [key: string]: any } = {
      key: runtime.key || this._key,
      cert: runtime.cert || this._cert,
      ca: runtime.ca || this._ca,
      readTimeout: runtime.readTimeout || this._readTimeout,
      connectTimeout: runtime.connectTimeout || this._connectTimeout,
      httpProxy: runtime.httpProxy || this._httpProxy,
      httpsProxy: runtime.httpsProxy || this._httpsProxy,
      noProxy: runtime.noProxy || this._noProxy,
      socks5Proxy: runtime.socks5Proxy || this._socks5Proxy,
      socks5NetWork: runtime.socks5NetWork || this._socks5NetWork,
      maxIdleConns: runtime.maxIdleConns || this._maxIdleConns,
      ipv4Only: this._ipv4Only,
      retryOptions: this._retryOptions,
      ignoreSSL: runtime.ignoreSSL || false,
      disableHttp2: this._disableHttp2 || false,
      tlsMinVersion: this._tlsMinVersion,
    }

    let _retriesAttempted = 0;
    let _lastRequest = null, _lastResponse = null;
    let _context = new $dara.RetryPolicyContext({
      retriesAttempted: _retriesAttempted,
    });
    // 任意 Readable 无法倒带；仅启用重试时建立权限受限的磁盘副本。
    let uploadDirectory: string;
    let uploadPath: string;
    let uploadBoundary: string;
    let uploadReady = false;
    let uploadError: any;
    try {
      while ($dara.shouldRetry(_runtime['retryOptions'], _context)) {
        if (_retriesAttempted > 0) {
          let _backoffTime = $dara.getBackoffDelay(_runtime['retryOptions'], _context);
          if (_backoffTime > 0) {
            await $dara.sleep(_backoffTime);
          }
        }

        _retriesAttempted = _retriesAttempted + 1;
        let uploadStream: fs.ReadStream;
        let uploadClosed: Promise<void>;
        try {
          let request_ = new $dara.Request();
          let url = new $dara.URL("http://localhost");
          let urlHost = "";
          try {
            url = $dara.URL.parse(ossPrivateUrl);
            urlHost = url.host();
          } catch (__err) {
            throw new $_error.ClientError({
              code: "InvalidOSSPrivateUrl",
              message: "ossPrivateUrl must be a valid HTTP(S) endpoint",
            });
          }
          // 各语言 URL 解析器对空 userinfo、末尾 ? 和 # 的表示不一致，统一按原始地址拦截。
          if ($dara.isNull(urlHost) || (urlHost == "") || ((url.protocol() != "http") && (url.protocol() != "https")) || ossPrivateUrl.includes("@") || ossPrivateUrl.includes("?") || ossPrivateUrl.includes("#")) {
            throw new $_error.ClientError({
              code: "InvalidOSSPrivateUrl",
              message: "ossPrivateUrl must be an HTTP(S) endpoint without userinfo, query or fragment",
            });
          }

          let pathname = url.pathname();
          if (pathname == "") {
            pathname = "/";
          }

          if (pathname.endsWith("/")) {
            pathname = `${pathname}${bucketName}/`;
          } else {
            pathname = `${pathname}/${bucketName}/`;
          }

          let boundary = uploadBoundary || $dara.Form.getBoundary();
          request_.protocol = url.protocol();
          request_.method = "POST";
          request_.pathname = pathname;
          request_.headers = {
            host: urlHost,
            date: OpenApiUtil.getDateUTCString(),
            'user-agent': UserAgent.getUserAgentValue(this._userAgent, this._disableSdkUserAgentInsights),
            'content-type': `multipart/form-data; boundary=${boundary}`,
          };
          if (_runtime.retryOptions && _runtime.retryOptions.retryable) {
            if (!uploadReady) {
              // URL 校验先于读取文件。pipeline 与 Form 背压避免在内存缓存整个上传。
              uploadDirectory = await fs.promises.mkdtemp(join(tmpdir(), 'alicloud-oss-pvl-'));
              uploadPath = join(uploadDirectory, 'multipart');
              uploadBoundary = boundary;
              await new Promise<void>((resolve, reject) => {
                pipeline($dara.Form.toFileForm(form, boundary),
                  fs.createWriteStream(uploadPath, { flags: 'wx', mode: 0o600 }),
                  error => error ? reject(error) : resolve());
              });
              uploadReady = true;
            }
            uploadStream = fs.createReadStream(uploadPath);
            uploadClosed = new Promise<void>(resolve => uploadStream.once('close', () => resolve()));
            request_.body = uploadStream;
          } else {
            request_.body = $dara.Form.toFileForm(form, boundary);
          }
          const metadata = userAgentMetadata(this, undefined);
          UserAgent.applyUserAgent(request_.headers, UserAgent.getUserAgentValue(this._userAgent, this._disableSdkUserAgentInsights), this._userAgent, this._disableSdkUserAgentInsights, 'a', this._credential, 'Anonymous', undefined, 'p', metadata.productVersion);
          _lastRequest = request_;
          let response_ = await $dara.doAction(request_, _runtime);
          _lastResponse = response_;

          let bodyStr = await $dara.Stream.readAsString(response_.body);
          if ((response_.statusCode >= 400) && (response_.statusCode < 600)) {
            let respMap = $dara.XML.parseXml(bodyStr, null);
            // 部分语言的 XML 解析结果不保留根节点 Error，两种结构均需兼容。
            let err = respMap;
            let errNode = respMap["Error"];
            if (!$dara.isNull(errNode)) {
              err = errNode;
            }
            throw new $_error.ClientError({
              code: String(err["Code"]),
              message: String(err["Message"]),
              statusCode: response_.statusCode,
              data: {
                httpCode: response_.statusCode,
                requestId: String(err["RequestId"]),
                hostId: String(err["HostId"]),
              },
            });
          }

          return $dara.XML.parseXml(bodyStr, null);
        } catch (ex) {
          // 未完成副本时文件源可能已消耗，禁止把残缺内容作为重试请求发送。
          if (uploadDirectory && !uploadReady) { throw ex; }
          _context = new $dara.RetryPolicyContext({
            retriesAttempted : _retriesAttempted,
            httpRequest : _lastRequest,
            httpResponse : _lastResponse,
            exception : ex,
          });
          continue;
        } finally {
          if (uploadStream) {
            uploadStream.destroy();
            await uploadClosed;
          }
        }
      }

      throw $dara.newUnretryableError(_context);
    } catch (error) {
      uploadError = error;
      throw error;
    } finally {
      // 等待每轮文件句柄关闭后再清理，兼容 Windows，成功和失败均不留副本。
      try {
        if (uploadDirectory) {
          try {
            await fs.promises.unlink(uploadPath);
          } catch (error) {
            if (error.code !== 'ENOENT') { throw error; }
          }
          await fs.promises.rmdir(uploadDirectory);
        }
      } catch (cleanupError) {
        // 清理错误不能掩盖原始 OSS/文件错误；同时保留清理失败的诊断信息。
        if (uploadError) {
          uploadError.cleanupError = cleanupError;
          throw uploadError;
        }
        throw cleanupError;
      }
    }
  }

  async callApi(params: $OpenApiUtil.Params, request: $OpenApiUtil.OpenApiRequest, runtime: $dara.RuntimeOptions): Promise<{[key: string]: any}> {
    if ($dara.isNull(params)) {
      throw new $_error.ClientError({
        code: "ParameterMissing",
        message: "'params' can not be unset",
      });
    }

    if ($dara.isNull(this._signatureVersion) || this._signatureVersion != "v4") {
      if ($dara.isNull(this._signatureAlgorithm) || this._signatureAlgorithm != "v2") {
        return await this.doRequest(params, request, runtime);
      } else if ((params.style == "ROA") && (params.reqBodyType == "json")) {
        return await this.doROARequest(params.action, params.version, params.protocol, params.method, params.authType, params.pathname, params.bodyType, request, runtime);
      } else if (params.style == "ROA") {
        return await this.doROARequestWithForm(params.action, params.version, params.protocol, params.method, params.authType, params.pathname, params.bodyType, request, runtime);
      } else {
        return await this.doRPCRequest(params.action, params.version, params.protocol, params.method, params.authType, params.bodyType, request, runtime);
      }

    } else {
      return await this.execute(params, request, runtime);
    }

  }

  private endpointForRequest(request: $OpenApiUtil.OpenApiRequest): string {
    const endpoint = request.endpointOverride || this._endpoint;
    const attributes = this.attributeMapWithEndpointSuffix();
    let suffix = ((attributes.key && attributes.key.endpointSuffix) || '').trim().toLowerCase();
    if (!suffix) suffix = (process.env.ALIBABA_CLOUD_ENDPOINT_SUFFIX || '').trim().toLowerCase();
    if (!suffix) suffix = 'aliyuncs.com';
    const old = '.aliyuncs.com';
    return endpoint && suffix !== 'aliyuncs.com' && endpoint.endsWith(old)
      ? endpoint.substring(0, endpoint.length - old.length) + '.' + suffix : endpoint;
  }

  attributeMapWithEndpointSuffix(): $SPI.AttributeMap {
    let attributeMap = this._attributeMap;
    if ($dara.isNull(attributeMap)) {
      attributeMap = new $SPI.AttributeMap({ });
    }
    if (attributeMap.key && attributeMap.key["endpointSuffix"] && attributeMap.key["endpointSuffix"].trim()) {
      return attributeMap;
    }
    if (!this._endpointSuffix) {
      return attributeMap;
    }
    let keys: {[key: string]: string} = {};
    if (attributeMap.key) {
      let source = attributeMap.key;
      for (let name of Object.keys(source)) {
        keys[name] = source[name];
      }
    }
    keys["endpointSuffix"] = this._endpointSuffix;
    let attributes: {[key: string]: any} = undefined;
    if (attributeMap.attributes) {
      attributes = {};
      for (let name of Object.keys(attributeMap.attributes)) {
        attributes[name] = attributeMap.attributes[name];
      }
    }
    return new $SPI.AttributeMap({
      key: keys,
      attributes: attributes,
    });
  }

  async getAccessKeyId(): Promise<string> {
    if ($dara.isNull(this._credential)) {
      return "";
    }

    let accessKeyId = await this._credential.getAccessKeyId();
    return accessKeyId;
  }

  /**
   * @remarks
   * Get accesskey secret by using credential
   * @returns accesskey secret
   */
  async getAccessKeySecret(): Promise<string> {
    if ($dara.isNull(this._credential)) {
      return "";
    }

    let secret = await this._credential.getAccessKeySecret();
    return secret;
  }

  /**
   * @remarks
   * Get security token by using credential
   * @returns security token
   */
  async getSecurityToken(): Promise<string> {
    if ($dara.isNull(this._credential)) {
      return "";
    }

    let token = await this._credential.getSecurityToken();
    return token;
  }

  /**
   * @remarks
   * Get bearer token by credential
   * @returns bearer token
   */
  async getBearerToken(): Promise<string> {
    if ($dara.isNull(this._credential)) {
      return "";
    }

    let token = this._credential.getBearerToken();
    return token;
  }

  /**
   * @remarks
   * Get credential type by credential
   * @returns credential type e.g. access_key
   */
  async getType(): Promise<string> {
    if ($dara.isNull(this._credential)) {
      return "";
    }

    let authType = this._credential.getType();
    return authType;
  }

  /**
   * @remarks
   * If the endpointRule and config.endpoint are empty, throw error
   * 
   * @param config - config contains the necessary information to create a client
   */
  checkConfig(config: $OpenApiUtil.Config): void {
    if ($dara.isNull(this._endpointRule) && $dara.isNull(config.endpoint)) {
      throw new $_error.ClientError({
        code: "ParameterMissing",
        message: "'config.endpoint' can not be empty",
      });
    }

  }

  /**
   * @remarks
   * set gateway client
   * 
   * @param spi - .
   */
  setGatewayClient(spi: SPI): void {
    this._spi = spi;
  }

  /**
   * @remarks
   * set RPC header for debug
   * 
   * @param headers - headers for debug, this header can be used only once.
   */
  setRpcHeaders(headers: {[key: string ]: string}): void {
    this._headers = headers;
  }

  /**
   * @remarks
   * get RPC header for debug
   */
  getRpcHeaders(): {[key: string ]: string} {
    let headers : {[key: string ]: string} = this._headers;
    this._headers = null;
    return headers;
  }

  /**
   * @remarks
   * 解析单次请求和全局配置中的 OSS 私网地址，空字符串回退到全局配置。
   */
  protected getOSSPrivateUrl(runtime: $dara.RuntimeOptions): string {
    if (!$dara.isNull(runtime.ossPrivateUrl) && runtime.ossPrivateUrl != "") {
      return runtime.ossPrivateUrl;
    }

    return this._ossPrivateUrl;
  }

  getAccessDeniedDetail(err: {[key: string ]: any}): {[key: string ]: any} {
    let accessDeniedDetail : {[key: string ]: any} = null;
    if (!$dara.isNull(err["AccessDeniedDetail"])) {
      let detail1 = err["AccessDeniedDetail"];
      accessDeniedDetail = detail1;
    } else if (!$dara.isNull(err["accessDeniedDetail"])) {
      let detail2 = err["accessDeniedDetail"];
      accessDeniedDetail = detail2;
    }

    return accessDeniedDetail;
  }

}
