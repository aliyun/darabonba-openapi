#include <cstdlib>
#include <darabonba/Core.hpp>
#include <alibabacloud/Openapi.hpp>
#include <alibabacloud/Utils.hpp>
#include <alibabacloud/internal/Useragent.hpp>
#include <map>
#include <memory>
#include <mutex>
#include <alibabacloud/credentials/Client.hpp>
#include <darabonba/Runtime.hpp>
#include <darabonba/policy/Retry.hpp>
#include <darabonba/Exception.hpp>
#include <darabonba/Convert.hpp>
#include <darabonba/Stream.hpp>
#include <darabonba/http/Form.hpp>
#include <darabonba/Bytes.hpp>
#include <darabonba/encode/Encoder.hpp>
#include <darabonba/XML.hpp>
#include <darabonba/http/URL.hpp>
#include <alibabacloud/gateway/SPI.hpp>
#include <alibabacloud/gateway/POP.hpp>
using namespace std;
using json = nlohmann::json;
using namespace AlibabaCloud::OpenApi;
using namespace AlibabaCloud::Gateway;
using namespace AlibabaCloud::Gateway::Models;
using namespace AlibabaCloud::OpenApi::Exceptions;
using namespace AlibabaCloud::Credentials::Models;
using namespace AlibabaCloud::OpenApi::Utils::Models;
using UserAgentClient = AlibabaCloud::OpenApi::Internal::Useragent::Client;
using CredentialClient = AlibabaCloud::Credentials::Client;
namespace AlibabaCloud
{
namespace OpenApi
{

namespace {

std::mutex attributeMapMergeMutex;

AttributeMap copyAttributeMap(AttributeMap &source) {
  AttributeMap copy;
  if (source.hasKey()) {
    copy.setKey(source.getKey());
  }
  if (source.hasAttributes()) {
    copy.setAttributes(source.attributes());
  }
  return copy;
}

void mergeAttributeMap(AttributeMap &source, AttributeMap &before, AttributeMap &request) {
  std::lock_guard<std::mutex> lock(attributeMapMergeMutex);
  const bool sourceHadKey = source.hasKey();
  const map<string, string> originalSourceKeys = sourceHadKey ? source.getKey() : map<string, string>();
  map<string, string> sourceKeys = originalSourceKeys;
  const auto beforeKeys = before.hasKey() ? before.getKey() : map<string, string>();
  const auto requestKeys = request.hasKey() ? request.getKey() : map<string, string>();
  for (const auto &entry : beforeKeys) {
    if (entry.first != "endpointSource" && requestKeys.find(entry.first) == requestKeys.end()) {
      sourceKeys.erase(entry.first);
    }
  }
  for (const auto &entry : requestKeys) {
    const auto beforeEntry = beforeKeys.find(entry.first);
    if (entry.first != "endpointSource" &&
        (beforeEntry == beforeKeys.end() || entry.second != beforeEntry->second)) {
      sourceKeys[entry.first] = entry.second;
    }
  }
  if (!sourceHadKey || originalSourceKeys != sourceKeys) {
    source.setKey(sourceKeys);
  }
  if (source.hasAttributes() || request.hasAttributes()) {
    auto sourceAttributes = source.attributes();
    const auto beforeAttributes = before.attributes();
    const auto requestAttributes = request.attributes();
    for (auto it = beforeAttributes.begin(); it != beforeAttributes.end(); ++it) {
      if (requestAttributes.find(it.key()) == requestAttributes.end()) {
        sourceAttributes.erase(it.key());
      }
    }
    for (auto it = requestAttributes.begin(); it != requestAttributes.end(); ++it) {
      const auto beforeEntry = beforeAttributes.find(it.key());
      if (beforeEntry == beforeAttributes.end() || it.value() != beforeEntry.value()) {
        sourceAttributes[it.key()] = it.value();
      }
    }
    source.setAttributes(sourceAttributes);
  }
}

// libcurl's URL API rejects a "host:port" authority when it is set as the URL
// host component (the runtime copies the "host" header into CURLUPART_HOST),
// which leaves the request URL empty on newer libcurl builds. Split an explicit
// port into the URL port component; the host header keeps the original
// authority so servers still receive the expected Host value.
void splitEndpointPortIntoUrl(Darabonba::Http::Request &request) {
  Darabonba::Http::URL &url = request.getUrl();
  if (!url.getHost().empty()) {
    return;
  }
  std::map<string, string> &headers = request.getHeaders();
  auto hostHeader = headers.find("host");
  if (hostHeader == headers.end() || hostHeader->second.empty()) {
    return;
  }
  const string &authority = hostHeader->second;
  string host = authority;
  uint16_t port = 0;
  size_t colon;
  if (authority[0] == '[') {
    colon = authority.find("]:");
    if (colon != string::npos && colon + 2 < authority.size()) {
      host = authority.substr(0, colon + 1);
      port = static_cast<uint16_t>(std::atoi(authority.substr(colon + 2).c_str()));
    }
  } else {
    colon = authority.rfind(':');
    if (colon != string::npos && colon + 1 < authority.size() &&
        authority.find(':') == colon &&
        authority.find_first_not_of("0123456789", colon + 1) == string::npos) {
      host = authority.substr(0, colon);
      port = static_cast<uint16_t>(std::atoi(authority.substr(colon + 1).c_str()));
    }
  }
  url.setHost(host);
  if (port != 0) {
    url.setPort(port);
  }
}

class FrozenCredentialProvider : public AlibabaCloud::Credentials::Provider {
public:
  explicit FrozenCredentialProvider(AlibabaCloud::Credentials::Models::CredentialModel model)
      : model_(std::move(model)) {}
  AlibabaCloud::Credentials::Models::CredentialModel getCredential() const override {
    return model_;
  }
  std::string getProviderName() const override {
    return model_.getProviderName();
  }

private:
  AlibabaCloud::Credentials::Models::CredentialModel model_;
};

} // namespace

string Client::endpointForRequest(const Utils::Models::OpenApiRequest &request) {
  std::lock_guard<std::mutex> lock(attributeMapMergeMutex);
  string endpoint = request.hasEndpointOverride() && !request.getEndpointOverride().empty() ? request.getEndpointOverride() : _endpoint;
  AlibabaCloud::Gateway::Models::AttributeMap attributes;
  map<string, string> keys;
  if (!Darabonba::isNull(_attributeMap) && _attributeMap.hasKey()) keys = _attributeMap.getKey();
  if (keys["endpointSuffix"].find_first_not_of(" \t\r\n\f\v") == string::npos) keys["endpointSuffix"] = _endpointSuffix;
  attributes.setKey(keys);
  AlibabaCloud::Gateway::POP gateway;
  return gateway.applyEndpointSuffix(endpoint, gateway.resolveEndpointSuffix(attributes));
}

string Client::requestHeader(const map<string, string> &headers, const string &name) {
  for (const auto &entry : headers) {
    string key = entry.first;
    transform(key.begin(), key.end(), key.begin(), ::tolower);
    if (key == name) {
      return entry.second;
    }
  }
  return "";
}

bool Client::userAgentMatchesSnapshot(const map<string, string> &headers, const string &expected) {
  if (expected.empty()) {
    return false;
  }
  bool matched = false;
  for (const auto &entry : headers) {
    string key = entry.first;
    transform(key.begin(), key.end(), key.begin(), ::tolower);
    if (key == "user-agent") {
      matched = true;
      if (entry.second != expected) {
        return false;
      }
    }
  }
  return matched;
}

string Client::canonicalEndpointAuthority(const string &authority) {
  string value = authority;
  const auto first = value.find_first_not_of(" \t\r\n\f\v");
  if (first == string::npos) {
    return "";
  }
  const auto last = value.find_last_not_of(" \t\r\n\f\v");
  value = value.substr(first, last - first + 1);
  transform(value.begin(), value.end(), value.begin(), ::tolower);
  string host = value;
  string port;
  if (value[0] == '[') {
    const auto closing = value.find(']');
    if (closing != string::npos) {
      host = value.substr(0, closing + 1);
      port = value.substr(closing + 1);
    }
  } else {
    const auto colon = value.rfind(':');
    if (colon != string::npos && value.find(':') == colon) {
      host = value.substr(0, colon);
      port = value.substr(colon);
    }
  }
  while (!host.empty() && host.back() == '.') {
    host.pop_back();
  }
  return host + port;
}

bool Client::endpointAuthorityEqual(const string &left, const string &right) {
  return canonicalEndpointAuthority(left) == canonicalEndpointAuthority(right);
}

void Client::applyUserAgentEndpointSource(InterceptorContextRequest &request,
    const string &expected, const string &endpointSource) {
  map<string, string> headers = request.getHeaders();
  if (!userAgentMatchesSnapshot(headers, expected)) {
    return;
  }
  UserAgentClient::applyUserAgentEndpointSource(headers, endpointSource);
  request.setHeaders(headers);
  if (request.getUserAgent() == expected) {
    request.setUserAgent(requestHeader(headers, "user-agent"));
  }
}

pair<string, string> Client::userAgentMetadata(const Utils::Models::OpenApiRequest *request) const {
  std::lock_guard<std::mutex> lock(attributeMapMergeMutex);
  string endpointSource = "u";
  string productVersion;
  map<string, string> keys;
  if (_attributeMap.hasKey()) {
    keys = _attributeMap.key();
  }
  if (request != nullptr && request->hasEndpointOverride() && !request->getEndpointOverride().empty()) {
    endpointSource = "p";
  } else {
    const auto source = keys.find("endpointSource");
    if (source != keys.end() &&
        (source->second == "p" || source->second == "l" || source->second == "s" || source->second == "u")) {
      endpointSource = source->second;
    }
  }
  if (endpointSource == "u" && _endpoint.empty() && (!_productId.empty() || !_endpointRule.empty() || !_endpointMap.empty())) {
    // POP resolves productId/endpointRule/endpointMap locally.
    endpointSource = "l";
  }
  const auto version = keys.find("productVersion");
  if (version != keys.end() && !version->second.empty()) {
    productVersion = version->second;
  }
  return make_pair(endpointSource, productVersion);
}

/**
 * Init client with Config
 * @param config config contains the necessary information to create a client
 */
AlibabaCloud::OpenApi::Client::Client(AlibabaCloud::OpenApi::Utils::Models::Config &config){
  if (config.empty()) {
    throw ClientException(json({
      {"code" , "ParameterMissing"},
      {"message" , "'config' can not be unset"}
    }).get<map<string, string>>());
  }

  this->_attributeMap.setKey({
    {"productVersion", "n"},
    {"endpointSource", config.hasEndpoint() && !config.getEndpoint().empty() ? "p" : "u"}
  });

  if ((!!config.hasAccessKeyId() && config.getAccessKeyId() != "") && (!!config.hasAccessKeySecret() && config.getAccessKeySecret() != "")) {
    if (!!config.hasSecurityToken() && config.getSecurityToken() != "") {
      config.setType("sts");
    } else {
      config.setType("access_key");
    }

    AlibabaCloud::Credentials::Models::Config credentialConfig = AlibabaCloud::Credentials::Models::Config(json({
      {"accessKeyId" , config.getAccessKeyId()},
      {"type" , config.getType()},
      {"accessKeySecret" , config.getAccessKeySecret()}
    }).get<map<string, string>>());
    credentialConfig.setSecurityToken(config.getSecurityToken());
    this->_credential = make_shared<CredentialClient>(credentialConfig);
  } else if (!!config.hasBearerToken() && config.getBearerToken() != "") {
    AlibabaCloud::Credentials::Models::Config cc = AlibabaCloud::Credentials::Models::Config(json({
      {"type" , "bearer"},
      {"bearerToken" , config.getBearerToken()}
    }).get<map<string, string>>());
    this->_credential = make_shared<CredentialClient>(cc);
  } else if (!!config.hasCredential()) {
    this->_credential = config.getCredential();
  }

  this->_endpoint = config.getEndpoint();
  this->_endpointType = config.getEndpointType();
  this->_network = config.getNetwork();
  this->_suffix = config.getSuffix();
  if (!config.hasEndpointSuffix() || config.getEndpointSuffix().empty()) {
    const char *envSuffix = std::getenv("ALIBABA_CLOUD_ENDPOINT_SUFFIX");
    if (envSuffix != nullptr) {
      this->_endpointSuffix = envSuffix;
    }
  } else {
    this->_endpointSuffix = config.getEndpointSuffix();
  }
  this->_protocol = config.getProtocol();
  this->_method = config.getMethod();
  this->_regionId = config.getRegionId();
  this->_userAgent = config.getUserAgent();
  this->_readTimeout = config.getReadTimeout();
  this->_connectTimeout = config.getConnectTimeout();
  this->_httpProxy = config.getHttpProxy();
  this->_httpsProxy = config.getHttpsProxy();
  this->_noProxy = config.getNoProxy();
  this->_socks5Proxy = config.getSocks5Proxy();
  this->_socks5NetWork = config.getSocks5NetWork();
  this->_maxConnections = config.getMaxConnections();
  this->_maxHostConnections = config.getMaxHostConnections();
  this->_signatureVersion = config.getSignatureVersion();
  this->_signatureAlgorithm = config.getSignatureAlgorithm();
  this->_globalParameters = config.getGlobalParameters();
  this->_key = config.getKey();
  this->_cert = config.getCert();
  this->_ca = config.getCa();
  this->_disableHttp2 = config.getDisableHttp2();
  this->_disableSdkUserAgentInsights = config.getDisableSdkUserAgentInsights();
  this->_retryOptions = config.getRetryOptions();
  this->_tlsMinVersion = config.getTlsMinVersion();
  this->_ipv4Only = config.getIpv4Only();
  this->_ossPrivateUrl = config.getOssPrivateUrl();
}


Darabonba::Json Client::doRPCRequest(const string &action, const string &version, const string &protocol, const string &method, const string &authType, const string &bodyType, const OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime) {
  Darabonba::RuntimeOptions runtime_(json({
    {"key", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getKey(), _key))},
    {"cert", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCert(), _cert))},
    {"ca", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCa(), _ca))},
    {"readTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getReadTimeout(), _readTimeout))},
    {"connectTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getConnectTimeout(), _connectTimeout))},
    {"httpProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpProxy(), _httpProxy))},
    {"httpsProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpsProxy(), _httpsProxy))},
    {"noProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getNoProxy(), _noProxy))},
    {"socks5Proxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5Proxy(), _socks5Proxy))},
    {"socks5NetWork", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5NetWork(), _socks5NetWork))},
    {"maxConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxConnections(), _maxConnections))},
    {"keepAlive", runtime.getKeepAlive()},
    {"maxHostConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxHostConnections(), _maxHostConnections))},
    {"retryOptions", runtime.hasRetryOptions() ? runtime.getRetryOptions() : _retryOptions},
    {"ipv4Only", _ipv4Only},
    {"ignoreSSL", runtime.getIgnoreSSL()},
    {"tlsMinVersion", _tlsMinVersion}
    }));

  std::exception_ptr _lastExceptionPtr;
  int _retriesAttempted = 0;
  Darabonba::Policy::RetryPolicyContext _context = json({
    {"retriesAttempted" , _retriesAttempted}
  });
  while (Darabonba::shouldRetry(runtime_.getRetryOptions(), _context)) {
    if (_retriesAttempted > 0) {
      int _backoffTime = Darabonba::getBackoffTime(runtime_.getRetryOptions(), _context);
      if (_backoffTime > 0) {
        Darabonba::sleep(_backoffTime);
      }
    }
    _retriesAttempted++;
    try {
      Darabonba::Http::Request request_ = Darabonba::Http::Request();
      request_.setProtocol(Darabonba::Convert::stringVal(Darabonba::defaultVal(_protocol, protocol)));
      request_.setMethod(method);
      request_.setPathname("/");
      map<string, string> globalQueries = {};
      map<string, string> globalHeaders = {};
      if (!Darabonba::isNull(_globalParameters)) {
        GlobalParameters globalParams = _globalParameters;
        if (!!globalParams.hasQueries()) {
          globalQueries = globalParams.getQueries();
        }

        if (!!globalParams.hasHeaders()) {
          globalHeaders = globalParams.getHeaders();
        }

      }

      map<string, string> extendsHeaders = {};
      map<string, string> extendsQueries = {};
      if (!!runtime.hasExtendsParameters()) {
        Darabonba::ExtendsParameters extendsParameters = runtime.getExtendsParameters();
        if (!!extendsParameters.hasHeaders()) {
          extendsHeaders = extendsParameters.getHeaders();
        }

        if (!!extendsParameters.hasQueries()) {
          extendsQueries = extendsParameters.getQueries();
        }

      }

      request_.setQuery(Darabonba::Core::merge(json({
          {"Action" , action},
          {"Format" , "json"},
          {"Version" , version},
          {"Timestamp" , Utils::Utils::getTimestamp()},
          {"SignatureNonce" , Utils::Utils::getNonce()}
        }),
        globalQueries,
        extendsQueries,
        request.getQuery()
      ).get<map<string, string>>());
      request_.setHeaders(Darabonba::Core::merge(json({
          {"host" , endpointForRequest(request)},
          {"x-acs-version" , version},
          {"x-acs-action" , action}
        }),
        globalHeaders,
        extendsHeaders,
        request.getHeaders()
      ).get<map<string, string>>());

      if (!!request.hasBody()) {
        json m = json(request.getBody());
        json tmp = json(Utils::Utils::query(m));
        request_.setBody(Darabonba::Stream::toReadable(Darabonba::Http::Form::toFormString(tmp)));
        request_.getHeaders()["content-type"] = "application/x-www-form-urlencoded";
      }

        string _uaCredentialType = "";
        string _uaCredentialPath = "";
      if (authType != "Anonymous") {
        if (Darabonba::isNull(_credential)) {
          throw ClientException(json({
            {"code" , DARA_STRING_TEMPLATE("InvalidCredentials")},
            {"message" , DARA_STRING_TEMPLATE("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")}
          }).get<map<string, string>>());
        }

        CredentialModel credentialModel = _credential->getCredential();
        if (!!credentialModel.hasProviderName()) {
          request_.getHeaders()["x-acs-credentials-provider"] = credentialModel.getProviderName();
        }

        string credentialType = credentialModel.getType();
        _uaCredentialType = UserAgentClient::credentialSnapshotType(credentialModel);
        _uaCredentialPath = UserAgentClient::credentialModelPath(credentialModel);
        if (credentialType == "bearer") {
          string bearerToken = credentialModel.getBearerToken();
          request_.getQuery()["BearerToken"] = bearerToken;
          request_.getQuery()["SignatureType"] = "BEARERTOKEN";
        } else if (credentialType == "id_token") {
          string idToken = credentialModel.getSecurityToken();
          request_.getHeaders()["x-acs-zero-trust-idtoken"] = idToken;
        } else {
          string accessKeyId = credentialModel.getAccessKeyId();
          string accessKeySecret = credentialModel.getAccessKeySecret();
          string securityToken = credentialModel.getSecurityToken();
          if (!Darabonba::isNull(securityToken) && securityToken != "") {
            request_.getQuery()["SecurityToken"] = securityToken;
          }

          request_.getQuery()["SignatureMethod"] = "HMAC-SHA1";
          request_.getQuery()["SignatureVersion"] = "1.0";
          request_.getQuery()["AccessKeyId"] = accessKeyId;
          json t = nullptr;
          if (!!request.hasBody()) {
            t = json(request.getBody());
          }

          map<string, string> signedParam = Darabonba::Core::merge(request_.getQuery(),
            Utils::Utils::query(t)
          ).get<map<string, string>>();
          request_.getQuery()["Signature"] = Utils::Utils::getRPCSignature(signedParam, request_.getMethod(), accessKeySecret);
        }

      }

      splitEndpointPortIntoUrl(request_);
      if (authType == "Anonymous") {
        _uaCredentialType = Utils::Utils::credentialTypeForAuthType(request_.getHeaders(), authType, "");
      }
      const pair<string, string> userAgentMetadata = this->userAgentMetadata(&request);
      UserAgentClient::applyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.getHeaders(), _userAgent, _disableSdkUserAgentInsights, "a", authType, _uaCredentialType, _uaCredentialPath, userAgentMetadata.first, userAgentMetadata.second);
      auto futureResp_ = Darabonba::Core::doAction(request_, runtime_);
      shared_ptr<Darabonba::Http::MCurlResponse> response_ = futureResp_.get();
      if ((response_->getStatusCode() >= 400) && (response_->getStatusCode() < 600)) {
        Darabonba::Json _res = Darabonba::Stream::readAsJSON(response_->getBody());
        json err = json(_res);
        Darabonba::Json requestId = Darabonba::defaultVal(err.value("RequestId", Darabonba::Json()), err.value("requestId", Darabonba::Json()));
        Darabonba::Json code = Darabonba::defaultVal(err.value("Code", Darabonba::Json()), err.value("code", Darabonba::Json()));
        int64_t retryAfter = Utils::Utils::getThrottlingTimeLeft(response_->getHeaders());
        if (retryAfter >= 0) {
          throw ThrottlingException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"retryAfter" , retryAfter},
            {"data" , err},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        } else if ((response_->getStatusCode() >= 400) && (response_->getStatusCode() < 500)) {
          throw ClientException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"data" , err},
            {"accessDeniedDetail" , getAccessDeniedDetail(err)},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        } else {
          throw ServerException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"data" , err},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        }

      }

      if (bodyType == "binary") {
        json resp = json({
          {"body" , response_->getBody()},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
        return resp;
      } else if (bodyType == "byte") {
        Darabonba::Bytes byt = Darabonba::Stream::readAsBytes(response_->getBody());
        return json({
          {"body" , byt},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (bodyType == "string") {
        string _str = Darabonba::Stream::readAsString(response_->getBody());
        return json({
          {"body" , _str},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (bodyType == "json") {
        Darabonba::Json obj = Darabonba::Stream::readAsJSON(response_->getBody());
        json res = json(obj);
        return json({
          {"body" , res},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (bodyType == "array") {
        Darabonba::Json arr = Darabonba::Stream::readAsJSON(response_->getBody());
        return json({
          {"body" , arr},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else {
        return json({
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      }

    } catch (const Darabonba::DaraException& ex) {
      _lastExceptionPtr = std::current_exception();
      _context = Darabonba::Policy::RetryPolicyContext(json({
        {"retriesAttempted" , _retriesAttempted},
        {"exception" , ex},
      }));
      continue;
    }
  }

  std::rethrow_exception(_lastExceptionPtr);
}

Darabonba::Json Client::doROARequest(const string &action, const string &version, const string &protocol, const string &method, const string &authType, const string &pathname, const string &bodyType, const OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime) {
  Darabonba::RuntimeOptions runtime_(json({
    {"key", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getKey(), _key))},
    {"cert", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCert(), _cert))},
    {"ca", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCa(), _ca))},
    {"readTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getReadTimeout(), _readTimeout))},
    {"connectTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getConnectTimeout(), _connectTimeout))},
    {"httpProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpProxy(), _httpProxy))},
    {"httpsProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpsProxy(), _httpsProxy))},
    {"noProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getNoProxy(), _noProxy))},
    {"socks5Proxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5Proxy(), _socks5Proxy))},
    {"socks5NetWork", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5NetWork(), _socks5NetWork))},
    {"maxConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxConnections(), _maxConnections))},
    {"keepAlive", runtime.getKeepAlive()},
    {"maxHostConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxHostConnections(), _maxHostConnections))},
    {"retryOptions", runtime.hasRetryOptions() ? runtime.getRetryOptions() : _retryOptions},
    {"ipv4Only", _ipv4Only},
    {"ignoreSSL", runtime.getIgnoreSSL()},
    {"tlsMinVersion", _tlsMinVersion}
    }));

  std::exception_ptr _lastExceptionPtr;
  int _retriesAttempted = 0;
  Darabonba::Policy::RetryPolicyContext _context = json({
    {"retriesAttempted" , _retriesAttempted}
  });
  while (Darabonba::shouldRetry(runtime_.getRetryOptions(), _context)) {
    if (_retriesAttempted > 0) {
      int _backoffTime = Darabonba::getBackoffTime(runtime_.getRetryOptions(), _context);
      if (_backoffTime > 0) {
        Darabonba::sleep(_backoffTime);
      }
    }
    _retriesAttempted++;
    try {
      Darabonba::Http::Request request_ = Darabonba::Http::Request();
      request_.setProtocol(Darabonba::Convert::stringVal(Darabonba::defaultVal(_protocol, protocol)));
      request_.setMethod(method);
      request_.setPathname(pathname);
      map<string, string> globalQueries = {};
      map<string, string> globalHeaders = {};
      if (!Darabonba::isNull(_globalParameters)) {
        GlobalParameters globalParams = _globalParameters;
        if (!!globalParams.hasQueries()) {
          globalQueries = globalParams.getQueries();
        }

        if (!!globalParams.hasHeaders()) {
          globalHeaders = globalParams.getHeaders();
        }

      }

      map<string, string> extendsHeaders = {};
      map<string, string> extendsQueries = {};
      if (!!runtime.hasExtendsParameters()) {
        Darabonba::ExtendsParameters extendsParameters = runtime.getExtendsParameters();
        if (!!extendsParameters.hasHeaders()) {
          extendsHeaders = extendsParameters.getHeaders();
        }

        if (!!extendsParameters.hasQueries()) {
          extendsQueries = extendsParameters.getQueries();
        }

      }

      request_.setHeaders(Darabonba::Core::merge(json({
          {"date" , Utils::Utils::getDateUTCString()},
          {"host" , endpointForRequest(request)},
          {"accept" , "application/json"},
          {"x-acs-signature-nonce" , Utils::Utils::getNonce()},
          {"x-acs-signature-method" , "HMAC-SHA1"},
          {"x-acs-signature-version" , "1.0"},
          {"x-acs-version" , version},
          {"x-acs-action" , action}
        }),
        globalHeaders,
        extendsHeaders,
        request.getHeaders()
      ).get<map<string, string>>());
      if (!!request.hasBody()) {
        request_.setBody(Darabonba::Stream::toReadable(json(request.getBody()).dump()));
        request_.getHeaders()["content-type"] = "application/json; charset=utf-8";
      }

      request_.setQuery(Darabonba::Core::merge(globalQueries,
        extendsQueries
      ).get<map<string, string>>());
      if (!!request.hasQuery()) {
        request_.setQuery(Darabonba::Core::merge(request_.getQuery(),
          request.getQuery()
        ).get<map<string, string>>());
      }

        string _uaCredentialType = "";
        string _uaCredentialPath = "";
      if (authType != "Anonymous") {
        if (Darabonba::isNull(_credential)) {
          throw ClientException(json({
            {"code" , DARA_STRING_TEMPLATE("InvalidCredentials")},
            {"message" , DARA_STRING_TEMPLATE("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")}
          }).get<map<string, string>>());
        }

        CredentialModel credentialModel = _credential->getCredential();
        if (!!credentialModel.hasProviderName()) {
          request_.getHeaders()["x-acs-credentials-provider"] = credentialModel.getProviderName();
        }

        string credentialType = credentialModel.getType();
        _uaCredentialType = UserAgentClient::credentialSnapshotType(credentialModel);
        _uaCredentialPath = UserAgentClient::credentialModelPath(credentialModel);
        if (credentialType == "bearer") {
          string bearerToken = credentialModel.getBearerToken();
          request_.getHeaders()["x-acs-bearer-token"] = bearerToken;
          request_.getHeaders()["x-acs-signature-type"] = "BEARERTOKEN";
        } else if (credentialType == "id_token") {
          string idToken = credentialModel.getSecurityToken();
          request_.getHeaders()["x-acs-zero-trust-idtoken"] = idToken;
        } else {
          string accessKeyId = credentialModel.getAccessKeyId();
          string accessKeySecret = credentialModel.getAccessKeySecret();
          string securityToken = credentialModel.getSecurityToken();
          if (!Darabonba::isNull(securityToken) && securityToken != "") {
            request_.getHeaders()["x-acs-accesskey-id"] = accessKeyId;
            request_.getHeaders()["x-acs-security-token"] = securityToken;
          }

          string stringToSign = Utils::Utils::getStringToSign(request_);
          request_.getHeaders()["authorization"] = DARA_STRING_TEMPLATE("acs " , accessKeyId , ":" , Utils::Utils::getROASignature(stringToSign, accessKeySecret));
        }

      }

      splitEndpointPortIntoUrl(request_);
      if (authType == "Anonymous") {
        _uaCredentialType = Utils::Utils::credentialTypeForAuthType(request_.getHeaders(), authType, "");
      }
      const pair<string, string> userAgentMetadata = this->userAgentMetadata(&request);
      UserAgentClient::applyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.getHeaders(), _userAgent, _disableSdkUserAgentInsights, "a", authType, _uaCredentialType, _uaCredentialPath, userAgentMetadata.first, userAgentMetadata.second);
      auto futureResp_ = Darabonba::Core::doAction(request_, runtime_);
      shared_ptr<Darabonba::Http::MCurlResponse> response_ = futureResp_.get();

      if (response_->getStatusCode() == 204) {
        return json({
          {"headers" , response_->getHeaders()}
        }).get<map<string, map<string, string>>>();
      }

      if ((response_->getStatusCode() >= 400) && (response_->getStatusCode() < 600)) {
        Darabonba::Json _res = Darabonba::Stream::readAsJSON(response_->getBody());
        json err = json(_res);
        string requestId = Darabonba::Convert::stringVal(Darabonba::defaultVal(err.value("RequestId", Darabonba::Json()), err.value("requestId", Darabonba::Json())));
        requestId = Darabonba::Convert::stringVal(Darabonba::defaultVal(requestId, err.value("requestid", Darabonba::Json())));
        string code = Darabonba::Convert::stringVal(Darabonba::defaultVal(err.value("Code", Darabonba::Json()), err.value("code", Darabonba::Json())));
        int64_t retryAfter = Utils::Utils::getThrottlingTimeLeft(response_->getHeaders());
        if (retryAfter >= 0) {
          throw ThrottlingException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"retryAfter" , retryAfter},
            {"data" , err},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        } else if ((response_->getStatusCode() >= 400) && (response_->getStatusCode() < 500)) {
          throw ClientException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"data" , err},
            {"accessDeniedDetail" , getAccessDeniedDetail(err)},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        } else {
          throw ServerException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"data" , err},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        }

      }

      if (bodyType == "binary") {
        json resp = json({
          {"body" , response_->getBody()},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
        return resp;
      } else if (bodyType == "byte") {
        Darabonba::Bytes byt = Darabonba::Stream::readAsBytes(response_->getBody());
        return json({
          {"body" , byt},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (bodyType == "string") {
        string _str = Darabonba::Stream::readAsString(response_->getBody());
        return json({
          {"body" , _str},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (bodyType == "json") {
        Darabonba::Json obj = Darabonba::Stream::readAsJSON(response_->getBody());
        json res = json(obj);
        return json({
          {"body" , res},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (bodyType == "array") {
        Darabonba::Json arr = Darabonba::Stream::readAsJSON(response_->getBody());
        return json({
          {"body" , arr},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else {
        return json({
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      }

    } catch (const Darabonba::DaraException& ex) {
      _lastExceptionPtr = std::current_exception();
      _context = Darabonba::Policy::RetryPolicyContext(json({
        {"retriesAttempted" , _retriesAttempted},
        {"exception" , ex},
      }));
      continue;
    }
  }

  std::rethrow_exception(_lastExceptionPtr);
}

Darabonba::Json Client::doROARequestWithForm(const string &action, const string &version, const string &protocol, const string &method, const string &authType, const string &pathname, const string &bodyType, const OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime) {
  Darabonba::RuntimeOptions runtime_(json({
    {"key", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getKey(), _key))},
    {"cert", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCert(), _cert))},
    {"ca", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCa(), _ca))},
    {"readTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getReadTimeout(), _readTimeout))},
    {"connectTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getConnectTimeout(), _connectTimeout))},
    {"httpProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpProxy(), _httpProxy))},
    {"httpsProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpsProxy(), _httpsProxy))},
    {"noProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getNoProxy(), _noProxy))},
    {"socks5Proxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5Proxy(), _socks5Proxy))},
    {"socks5NetWork", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5NetWork(), _socks5NetWork))},
    {"maxConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxConnections(), _maxConnections))},
    {"keepAlive", runtime.getKeepAlive()},
    {"maxHostConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxHostConnections(), _maxHostConnections))},
    {"retryOptions", runtime.hasRetryOptions() ? runtime.getRetryOptions() : _retryOptions},
    {"ipv4Only", _ipv4Only},
    {"ignoreSSL", runtime.getIgnoreSSL()},
    {"tlsMinVersion", _tlsMinVersion}
    }));

  std::exception_ptr _lastExceptionPtr;
  int _retriesAttempted = 0;
  Darabonba::Policy::RetryPolicyContext _context = json({
    {"retriesAttempted" , _retriesAttempted}
  });
  while (Darabonba::shouldRetry(runtime_.getRetryOptions(), _context)) {
    if (_retriesAttempted > 0) {
      int _backoffTime = Darabonba::getBackoffTime(runtime_.getRetryOptions(), _context);
      if (_backoffTime > 0) {
        Darabonba::sleep(_backoffTime);
      }
    }
    _retriesAttempted++;
    try {
      Darabonba::Http::Request request_ = Darabonba::Http::Request();
      request_.setProtocol(Darabonba::Convert::stringVal(Darabonba::defaultVal(_protocol, protocol)));
      request_.setMethod(method);
      request_.setPathname(pathname);
      map<string, string> globalQueries = {};
      map<string, string> globalHeaders = {};
      if (!Darabonba::isNull(_globalParameters)) {
        GlobalParameters globalParams = _globalParameters;
        if (!!globalParams.hasQueries()) {
          globalQueries = globalParams.getQueries();
        }

        if (!!globalParams.hasHeaders()) {
          globalHeaders = globalParams.getHeaders();
        }

      }

      map<string, string> extendsHeaders = {};
      map<string, string> extendsQueries = {};
      if (!!runtime.hasExtendsParameters()) {
        Darabonba::ExtendsParameters extendsParameters = runtime.getExtendsParameters();
        if (!!extendsParameters.hasHeaders()) {
          extendsHeaders = extendsParameters.getHeaders();
        }

        if (!!extendsParameters.hasQueries()) {
          extendsQueries = extendsParameters.getQueries();
        }

      }

      request_.setHeaders(Darabonba::Core::merge(json({
          {"date" , Utils::Utils::getDateUTCString()},
          {"host" , endpointForRequest(request)},
          {"accept" , "application/json"},
          {"x-acs-signature-nonce" , Utils::Utils::getNonce()},
          {"x-acs-signature-method" , "HMAC-SHA1"},
          {"x-acs-signature-version" , "1.0"},
          {"x-acs-version" , version},
          {"x-acs-action" , action}
        }),
        globalHeaders,
        extendsHeaders,
        request.getHeaders()
      ).get<map<string, string>>());
      if (!!request.hasBody()) {
        json m = json(request.getBody());
        request_.setBody(Darabonba::Stream::toReadable(Utils::Utils::toForm(m)));
        request_.getHeaders()["content-type"] = "application/x-www-form-urlencoded";
      }

      request_.setQuery(Darabonba::Core::merge(globalQueries,
        extendsQueries
      ).get<map<string, string>>());
      if (!!request.hasQuery()) {
        request_.setQuery(Darabonba::Core::merge(request_.getQuery(),
          request.getQuery()
        ).get<map<string, string>>());
      }

        string _uaCredentialType = "";
        string _uaCredentialPath = "";
      if (authType != "Anonymous") {
        if (Darabonba::isNull(_credential)) {
          throw ClientException(json({
            {"code" , DARA_STRING_TEMPLATE("InvalidCredentials")},
            {"message" , DARA_STRING_TEMPLATE("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")}
          }).get<map<string, string>>());
        }

        CredentialModel credentialModel = _credential->getCredential();
        if (!!credentialModel.hasProviderName()) {
          request_.getHeaders()["x-acs-credentials-provider"] = credentialModel.getProviderName();
        }

        string credentialType = credentialModel.getType();
        _uaCredentialType = UserAgentClient::credentialSnapshotType(credentialModel);
        _uaCredentialPath = UserAgentClient::credentialModelPath(credentialModel);
        if (credentialType == "bearer") {
          string bearerToken = credentialModel.getBearerToken();
          request_.getHeaders()["x-acs-bearer-token"] = bearerToken;
          request_.getHeaders()["x-acs-signature-type"] = "BEARERTOKEN";
        } else if (credentialType == "id_token") {
          string idToken = credentialModel.getSecurityToken();
          request_.getHeaders()["x-acs-zero-trust-idtoken"] = idToken;
        } else {
          string accessKeyId = credentialModel.getAccessKeyId();
          string accessKeySecret = credentialModel.getAccessKeySecret();
          string securityToken = credentialModel.getSecurityToken();
          if (!Darabonba::isNull(securityToken) && securityToken != "") {
            request_.getHeaders()["x-acs-accesskey-id"] = accessKeyId;
            request_.getHeaders()["x-acs-security-token"] = securityToken;
          }

          string stringToSign = Utils::Utils::getStringToSign(request_);
          request_.getHeaders()["authorization"] = DARA_STRING_TEMPLATE("acs " , accessKeyId , ":" , Utils::Utils::getROASignature(stringToSign, accessKeySecret));
        }

      }

      splitEndpointPortIntoUrl(request_);
      if (authType == "Anonymous") {
        _uaCredentialType = Utils::Utils::credentialTypeForAuthType(request_.getHeaders(), authType, "");
      }
      const pair<string, string> userAgentMetadata = this->userAgentMetadata(&request);
      UserAgentClient::applyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.getHeaders(), _userAgent, _disableSdkUserAgentInsights, "a", authType, _uaCredentialType, _uaCredentialPath, userAgentMetadata.first, userAgentMetadata.second);
      auto futureResp_ = Darabonba::Core::doAction(request_, runtime_);
      shared_ptr<Darabonba::Http::MCurlResponse> response_ = futureResp_.get();

      if (response_->getStatusCode() == 204) {
        return json({
          {"headers" , response_->getHeaders()}
        }).get<map<string, map<string, string>>>();
      }

      if ((response_->getStatusCode() >= 400) && (response_->getStatusCode() < 600)) {
        Darabonba::Json _res = Darabonba::Stream::readAsJSON(response_->getBody());
        json err = json(_res);
        string requestId = Darabonba::Convert::stringVal(Darabonba::defaultVal(err.value("RequestId", Darabonba::Json()), err.value("requestId", Darabonba::Json())));
        string code = Darabonba::Convert::stringVal(Darabonba::defaultVal(err.value("Code", Darabonba::Json()), err.value("code", Darabonba::Json())));
        int64_t retryAfter = Utils::Utils::getThrottlingTimeLeft(response_->getHeaders());
        if (retryAfter >= 0) {
          throw ThrottlingException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"retryAfter" , retryAfter},
            {"data" , err},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        } else if ((response_->getStatusCode() >= 400) && (response_->getStatusCode() < 500)) {
          throw ClientException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"data" , err},
            {"accessDeniedDetail" , getAccessDeniedDetail(err)},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        } else {
          throw ServerException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"data" , err},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        }

      }

      if (bodyType == "binary") {
        json resp = json({
          {"body" , response_->getBody()},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
        return resp;
      } else if (bodyType == "byte") {
        Darabonba::Bytes byt = Darabonba::Stream::readAsBytes(response_->getBody());
        return json({
          {"body" , byt},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (bodyType == "string") {
        string _str = Darabonba::Stream::readAsString(response_->getBody());
        return json({
          {"body" , _str},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (bodyType == "json") {
        Darabonba::Json obj = Darabonba::Stream::readAsJSON(response_->getBody());
        json res = json(obj);
        return json({
          {"body" , res},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (bodyType == "array") {
        Darabonba::Json arr = Darabonba::Stream::readAsJSON(response_->getBody());
        return json({
          {"body" , arr},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else {
        return json({
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      }

    } catch (const Darabonba::DaraException& ex) {
      _lastExceptionPtr = std::current_exception();
      _context = Darabonba::Policy::RetryPolicyContext(json({
        {"retriesAttempted" , _retriesAttempted},
        {"exception" , ex},
      }));
      continue;
    }
  }

  std::rethrow_exception(_lastExceptionPtr);
}

Darabonba::Json Client::doRequest(const Params &params, const OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime) {
  Darabonba::RuntimeOptions runtime_(json({
    {"key", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getKey(), _key))},
    {"cert", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCert(), _cert))},
    {"ca", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCa(), _ca))},
    {"readTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getReadTimeout(), _readTimeout))},
    {"connectTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getConnectTimeout(), _connectTimeout))},
    {"httpProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpProxy(), _httpProxy))},
    {"httpsProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpsProxy(), _httpsProxy))},
    {"noProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getNoProxy(), _noProxy))},
    {"socks5Proxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5Proxy(), _socks5Proxy))},
    {"socks5NetWork", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5NetWork(), _socks5NetWork))},
    {"maxConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxConnections(), _maxConnections))},
    {"keepAlive", runtime.getKeepAlive()},
    {"maxHostConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxHostConnections(), _maxHostConnections))},
    {"retryOptions", runtime.hasRetryOptions() ? runtime.getRetryOptions() : _retryOptions},
    {"ipv4Only", _ipv4Only},
    {"ignoreSSL", runtime.getIgnoreSSL()},
    {"tlsMinVersion", _tlsMinVersion}
    }));

  std::exception_ptr _lastExceptionPtr;
  int _retriesAttempted = 0;
  Darabonba::Policy::RetryPolicyContext _context = json({
    {"retriesAttempted" , _retriesAttempted}
  });
  while (Darabonba::shouldRetry(runtime_.getRetryOptions(), _context)) {
    if (_retriesAttempted > 0) {
      int _backoffTime = Darabonba::getBackoffTime(runtime_.getRetryOptions(), _context);
      if (_backoffTime > 0) {
        Darabonba::sleep(_backoffTime);
      }
    }
    _retriesAttempted++;
    try {
      Darabonba::Http::Request request_ = Darabonba::Http::Request();
      request_.setProtocol(Darabonba::Convert::stringVal(Darabonba::defaultVal(_protocol, params.getProtocol())));
      request_.setMethod(params.getMethod());
      request_.setPathname(params.getPathname());
      map<string, string> globalQueries = {};
      map<string, string> globalHeaders = {};
      if (!Darabonba::isNull(_globalParameters)) {
        GlobalParameters globalParams = _globalParameters;
        if (!!globalParams.hasQueries()) {
          globalQueries = globalParams.getQueries();
        }

        if (!!globalParams.hasHeaders()) {
          globalHeaders = globalParams.getHeaders();
        }

      }

      map<string, string> extendsHeaders = {};
      map<string, string> extendsQueries = {};
      if (!!runtime.hasExtendsParameters()) {
        Darabonba::ExtendsParameters extendsParameters = runtime.getExtendsParameters();
        if (!!extendsParameters.hasHeaders()) {
          extendsHeaders = extendsParameters.getHeaders();
        }

        if (!!extendsParameters.hasQueries()) {
          extendsQueries = extendsParameters.getQueries();
        }

      }

      request_.setQuery(Darabonba::Core::merge(globalQueries,
        extendsQueries,
        request.getQuery()
      ).get<map<string, string>>());
      // endpoint is setted in product client
      request_.setHeaders(Darabonba::Core::merge(json({
          {"host" , endpointForRequest(request)},
          {"x-acs-version" , params.getVersion()},
          {"x-acs-action" , params.getAction()},
          {"x-acs-date" , Utils::Utils::getTimestamp()},
          {"x-acs-signature-nonce" , Utils::Utils::getNonce()},
          {"accept" , "application/json"}
        }),
        globalHeaders,
        extendsHeaders,
        request.getHeaders()
      ).get<map<string, string>>());
      string signatureAlgorithm = Darabonba::Convert::stringVal(Darabonba::defaultVal(_signatureAlgorithm, "ACS3-HMAC-SHA256"));
      Darabonba::Bytes hashedRequestPayload = Utils::Utils::hash(Darabonba::BytesUtil::from("", "utf-8"), signatureAlgorithm);
      if (!!request.hasStream()) {
        Darabonba::Bytes tmp = Darabonba::Stream::readAsBytes(request.getStream());
        hashedRequestPayload = Utils::Utils::hash(tmp, signatureAlgorithm);
        request_.setBody(Darabonba::Stream::toReadable(tmp));
        request_.getHeaders()["content-type"] = "application/octet-stream";
      } else {
        if (!!request.hasBody()) {
          if (params.getReqBodyType() == "byte") {
            Darabonba::Bytes byteObj = Darabonba::BytesUtil::toBytes(request.getBody());
            hashedRequestPayload = Utils::Utils::hash(byteObj, signatureAlgorithm);
            request_.setBody(Darabonba::Stream::toReadable(byteObj));
          } else if (params.getReqBodyType() == "json") {
            string jsonObj = json(request.getBody()).dump();
            hashedRequestPayload = Utils::Utils::hash(Darabonba::BytesUtil::toBytes(jsonObj), signatureAlgorithm);
            request_.setBody(Darabonba::Stream::toReadable(jsonObj));
            request_.getHeaders()["content-type"] = "application/json; charset=utf-8";
          } else {
            json m = json(request.getBody());
            string formObj = Utils::Utils::toForm(m);
            hashedRequestPayload = Utils::Utils::hash(Darabonba::BytesUtil::toBytes(formObj), signatureAlgorithm);
            request_.setBody(Darabonba::Stream::toReadable(formObj));
            request_.getHeaders()["content-type"] = "application/x-www-form-urlencoded";
          }

        }

      }

      request_.getHeaders()["x-acs-content-sha256"] = Darabonba::Encode::Encoder::hexEncode(hashedRequestPayload);
      string _uaCredentialType = "";
      string _uaCredentialPath = "";
      if (params.getAuthType() != "Anonymous") {
        if (Darabonba::isNull(_credential)) {
          throw ClientException(json({
            {"code" , DARA_STRING_TEMPLATE("InvalidCredentials")},
            {"message" , DARA_STRING_TEMPLATE("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")}
          }).get<map<string, string>>());
        }

        CredentialModel credentialModel = _credential->getCredential();
        if (!!credentialModel.hasProviderName()) {
          request_.getHeaders()["x-acs-credentials-provider"] = credentialModel.getProviderName();
        }

        string authType = credentialModel.getType();
        _uaCredentialType = UserAgentClient::credentialSnapshotType(credentialModel);
        _uaCredentialPath = UserAgentClient::credentialModelPath(credentialModel);
        if (authType == "bearer") {
          string bearerToken = credentialModel.getBearerToken();
          request_.getHeaders()["x-acs-bearer-token"] = bearerToken;
          if (params.getStyle() == "RPC") {
            request_.getQuery()["SignatureType"] = "BEARERTOKEN";
          } else {
            request_.getHeaders()["x-acs-signature-type"] = "BEARERTOKEN";
          }

        } else if (authType == "id_token") {
          string idToken = credentialModel.getSecurityToken();
          request_.getHeaders()["x-acs-zero-trust-idtoken"] = idToken;
        } else {
          string accessKeyId = credentialModel.getAccessKeyId();
          string accessKeySecret = credentialModel.getAccessKeySecret();
          string securityToken = credentialModel.getSecurityToken();
          if (!Darabonba::isNull(securityToken) && securityToken != "") {
            request_.getHeaders()["x-acs-accesskey-id"] = accessKeyId;
            request_.getHeaders()["x-acs-security-token"] = securityToken;
          }

          request_.getHeaders()["Authorization"] = Utils::Utils::getAuthorization(request_, signatureAlgorithm, Darabonba::Encode::Encoder::hexEncode(hashedRequestPayload), accessKeyId, accessKeySecret);
        }

      }

      if (params.getAuthType() == "Anonymous") {
        _uaCredentialType = Utils::Utils::credentialTypeForAuthType(request_.getHeaders(), params.getAuthType(), "");
      }
      const pair<string, string> userAgentMetadata = this->userAgentMetadata(&request);
      UserAgentClient::applyUserAgentForAuthTypeWithSnapshotAndMetadata(request_.getHeaders(), _userAgent, _disableSdkUserAgentInsights, "a", params.getAuthType(), _uaCredentialType, _uaCredentialPath, userAgentMetadata.first, userAgentMetadata.second);
      splitEndpointPortIntoUrl(request_);
      auto futureResp_ = Darabonba::Core::doAction(request_, runtime_);
      shared_ptr<Darabonba::Http::MCurlResponse> response_ = futureResp_.get();

      if ((response_->getStatusCode() >= 400) && (response_->getStatusCode() < 600)) {
        json err = {};
        if (!Darabonba::isNull(response_->getHeaders().at("content-type")) && response_->getHeaders().at("content-type") == "text/xml;charset=utf-8") {
          string _str = Darabonba::Stream::readAsString(response_->getBody());
          json respMap = Darabonba::XML::parseXml(_str, nullptr);
          err = json(respMap.value("Error", Darabonba::Json()));
        } else {
          Darabonba::Json _res = Darabonba::Stream::readAsJSON(response_->getBody());
          err = json(_res);
        }

        string requestId = Darabonba::Convert::stringVal(Darabonba::defaultVal(err.value("RequestId", Darabonba::Json()), err.value("requestId", Darabonba::Json())));
        string code = Darabonba::Convert::stringVal(Darabonba::defaultVal(err.value("Code", Darabonba::Json()), err.value("code", Darabonba::Json())));
        int64_t retryAfter = Utils::Utils::getThrottlingTimeLeft(response_->getHeaders());
        if (retryAfter >= 0) {
          throw ThrottlingException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"retryAfter" , retryAfter},
            {"data" , err},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        } else if ((response_->getStatusCode() >= 400) && (response_->getStatusCode() < 500)) {
          throw ClientException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"data" , err},
            {"accessDeniedDetail" , getAccessDeniedDetail(err)},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        } else {
          throw ServerException(json({
            {"statusCode" , response_->getStatusCode()},
            {"code" , DARA_STRING_TEMPLATE("" , code)},
            {"message" , DARA_STRING_TEMPLATE("code: " , response_->getStatusCode() , ", " , Darabonba::defaultVal(err.value("Message", Darabonba::Json()), err.value("message", Darabonba::Json())) , " request id: " , requestId)},
            {"description" , DARA_STRING_TEMPLATE("" , Darabonba::defaultVal(err.value("Description", Darabonba::Json()), err.value("description", Darabonba::Json())))},
            {"data" , err},
            {"requestId" , DARA_STRING_TEMPLATE("" , requestId)}
          }));
        }

      }

      if (params.getBodyType() == "binary") {
        json resp = json({
          {"body" , response_->getBody()},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
        return resp;
      } else if (params.getBodyType() == "byte") {
        Darabonba::Bytes byt = Darabonba::Stream::readAsBytes(response_->getBody());
        return json({
          {"body" , byt},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (params.getBodyType() == "string") {
        string respStr = Darabonba::Stream::readAsString(response_->getBody());
        return json({
          {"body" , respStr},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (params.getBodyType() == "json") {
        Darabonba::Json obj = Darabonba::Stream::readAsJSON(response_->getBody());
        json res = json(obj);
        return json({
          {"body" , res},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else if (params.getBodyType() == "array") {
        Darabonba::Json arr = Darabonba::Stream::readAsJSON(response_->getBody());
        return json({
          {"body" , arr},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      } else {
        string anything = Darabonba::Stream::readAsString(response_->getBody());
        return json({
          {"body" , anything},
          {"headers" , response_->getHeaders()},
          {"statusCode" , response_->getStatusCode()}
        });
      }

    } catch (const Darabonba::DaraException& ex) {
      _lastExceptionPtr = std::current_exception();
      _context = Darabonba::Policy::RetryPolicyContext(json({
        {"retriesAttempted" , _retriesAttempted},
        {"exception" , ex},
      }));
      continue;
    }
  }

  std::rethrow_exception(_lastExceptionPtr);
}

Darabonba::Json Client::execute(const Params &params, const OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime) {
  Darabonba::RuntimeOptions runtime_(json({
    {"key", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getKey(), _key))},
    {"cert", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCert(), _cert))},
    {"ca", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCa(), _ca))},
    {"readTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getReadTimeout(), _readTimeout))},
    {"connectTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getConnectTimeout(), _connectTimeout))},
    {"httpProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpProxy(), _httpProxy))},
    {"httpsProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpsProxy(), _httpsProxy))},
    {"noProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getNoProxy(), _noProxy))},
    {"socks5Proxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5Proxy(), _socks5Proxy))},
    {"socks5NetWork", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5NetWork(), _socks5NetWork))},
    {"maxConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxConnections(), _maxConnections))},
    {"keepAlive", runtime.getKeepAlive()},
    {"maxHostConnections", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxHostConnections(), _maxHostConnections))},
    {"retryOptions", runtime.hasRetryOptions() ? runtime.getRetryOptions() : _retryOptions},
    {"ipv4Only", _ipv4Only},
    {"ignoreSSL", runtime.getIgnoreSSL()},
    {"tlsMinVersion", _tlsMinVersion},
    {"disableHttp2", Darabonba::Convert::boolVal(Darabonba::defaultVal(_disableHttp2, false))}
    }));

  std::exception_ptr _lastExceptionPtr;
  int _retriesAttempted = 0;
  Darabonba::Policy::RetryPolicyContext _context = json({
    {"retriesAttempted" , _retriesAttempted}
  });
  while (Darabonba::shouldRetry(runtime_.getRetryOptions(), _context)) {
    if (_retriesAttempted > 0) {
      int _backoffTime = Darabonba::getBackoffTime(runtime_.getRetryOptions(), _context);
      if (_backoffTime > 0) {
        Darabonba::sleep(_backoffTime);
      }
    }
    _retriesAttempted++;
    try {
      Darabonba::Http::Request request_ = Darabonba::Http::Request();
      // spi = new Gateway();//Gateway implements SPI，这一步在产品 SDK 中实例化
      map<string, string> globalQueries = {};
      map<string, string> globalHeaders = {};
      if (!Darabonba::isNull(_globalParameters)) {
        GlobalParameters globalParams = _globalParameters;
        if (!!globalParams.hasQueries()) {
          globalQueries = globalParams.getQueries();
        }

        if (!!globalParams.hasHeaders()) {
          globalHeaders = globalParams.getHeaders();
        }

      }

      map<string, string> extendsHeaders = {};
      map<string, string> extendsQueries = {};
      if (!!runtime.hasExtendsParameters()) {
        Darabonba::ExtendsParameters extendsParameters = runtime.getExtendsParameters();
        if (!!extendsParameters.hasHeaders()) {
          extendsHeaders = extendsParameters.getHeaders();
        }

        if (!!extendsParameters.hasQueries()) {
          extendsQueries = extendsParameters.getQueries();
        }

      }

      auto requestHeaders = Darabonba::Core::merge(
          globalHeaders, extendsHeaders, request.getHeaders()).get<map<string, string>>();
      string uaCredentialType = "";
      string uaCredentialPath = "";
      shared_ptr<CredentialClient> signingCredential = _credential;
      if (params.getAuthType() != "Anonymous") {
        if (Darabonba::isNull(_credential)) {
          throw ClientException(json({
            {"code" , DARA_STRING_TEMPLATE("InvalidCredentials")},
            {"message" , DARA_STRING_TEMPLATE("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.")}
          }).get<map<string, string>>());
        }
        CredentialModel credentialModel = _credential->getCredential();
        uaCredentialType = UserAgentClient::credentialSnapshotType(credentialModel);
        uaCredentialPath = UserAgentClient::credentialModelPath(credentialModel);
        signingCredential = make_shared<CredentialClient>(
            make_shared<FrozenCredentialProvider>(credentialModel));
      } else {
        uaCredentialType = Utils::Utils::credentialTypeForAuthType(
            requestHeaders, params.getAuthType(), "");
      }
      pair<string, string> initialUserAgentMetadata = this->userAgentMetadata(&request);
      UserAgentClient::applyUserAgentForAuthTypeWithSnapshotAndMetadata(
          requestHeaders, _userAgent, _disableSdkUserAgentInsights, "n",
          params.getAuthType(), uaCredentialType, uaCredentialPath,
          initialUserAgentMetadata.first, initialUserAgentMetadata.second);
      InterceptorContextRequest requestContext = InterceptorContextRequest(json({
        {"headers" , requestHeaders},
        {"query" , Darabonba::Core::merge(globalQueries,
          extendsQueries,
          request.getQuery()
        ).get<map<string, string>>()},
        {"body" , request.getBody()},
        {"stream" , request.getStream()},
        {"hostMap" , request.getHostMap()},
        {"pathname" , params.getPathname()},
        {"productId" , _productId},
        {"action" , params.getAction()},
        {"version" , params.getVersion()},
        {"protocol" , Darabonba::Convert::stringVal(Darabonba::defaultVal(_protocol, params.getProtocol()))},
        {"method" , Darabonba::Convert::stringVal(Darabonba::defaultVal(_method, params.getMethod()))},
        {"authType" , params.getAuthType()},
        {"bodyType" , params.getBodyType()},
        {"reqBodyType" , params.getReqBodyType()},
        {"style" , params.getStyle()},
        {"signatureVersion" , _signatureVersion},
        {"signatureAlgorithm" , _signatureAlgorithm},
        {"userAgent" , requestHeaders["user-agent"]}
      }));
      if (!Darabonba::isNull(signingCredential)) {
        requestContext.setCredential(*signingCredential);
      }
      const string requestEndpoint = endpointForRequest(request);
      InterceptorContextConfiguration configurationContext = InterceptorContextConfiguration(json({
        {"regionId" , _regionId},
        {"endpoint" , requestEndpoint},
        {"endpointRule" , _endpointRule},
        {"endpointMap" , _endpointMap},
        {"endpointType" , _endpointType},
        {"network" , _network},
        {"suffix" , _suffix}
      }));
      InterceptorContext interceptorContext;
      interceptorContext.setRequest(requestContext);
      interceptorContext.setInterceptorContextConfiguration(configurationContext);
      AttributeMap originalAttributeMap;
      AttributeMap attributeMap;
      {
        std::lock_guard<std::mutex> lock(attributeMapMergeMutex);
        originalAttributeMap = copyAttributeMap(_attributeMap);
        attributeMap = copyAttributeMap(_attributeMap);
      }
      std::map<std::string, std::string> keys = attributeMap.hasKey() ? attributeMap.getKey() : std::map<std::string, std::string>();
      keys["sdkUserAgentInsights"] = _disableSdkUserAgentInsights ? "disabled" : "enabled";
      if (!_endpointSuffix.empty() && keys["endpointSuffix"].find_first_not_of(" \t\r\n\f\v") == std::string::npos) {
        keys["endpointSuffix"] = _endpointSuffix;
        auto originalKeys = originalAttributeMap.hasKey() ? originalAttributeMap.getKey() : std::map<std::string, std::string>();
        originalKeys["endpointSuffix"] = _endpointSuffix;
        originalAttributeMap.setKey(originalKeys);
      }
      // endpointSource is an explicit result of this configuration attempt.
      keys.erase("endpointSource");
      if (!keys.empty()) {
        attributeMap.setKey(keys);
      }
      std::shared_ptr<void> mergeGuard(nullptr, [&](void *) {
        mergeAttributeMap(_attributeMap, originalAttributeMap, attributeMap);
      });

      const string preparedUserAgent = requestContext.getUserAgent();
      // 1. spi.modifyConfiguration(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
      _spi->modifyConfiguration(interceptorContext, attributeMap);

      pair<string, string> userAgentMetadata = initialUserAgentMetadata;
      const bool endpointOverride = request.hasEndpointOverride() && !request.getEndpointOverride().empty();
      string spiEndpointSource;
      bool hasSpiEndpointSource = false;
      if (attributeMap.hasKey()) {
        const map<string, string> attributeKeys = attributeMap.getKey();
        const auto source = attributeKeys.find("endpointSource");
        if (source != attributeKeys.end()) {
          hasSpiEndpointSource = true;
          if (source->second == "p" || source->second == "l" || source->second == "s" || source->second == "u") {
            spiEndpointSource = source->second;
          }
        }
      }
      if (!endpointAuthorityEqual(interceptorContext.getConfiguration().getEndpoint(), requestEndpoint)) {
        if (spiEndpointSource == "p" || spiEndpointSource == "l" || spiEndpointSource == "s" || spiEndpointSource == "u") {
          userAgentMetadata.first = spiEndpointSource;
        } else if (userAgentMetadata.first == "l" && _endpoint.empty() &&
            (!_productId.empty() || !_endpointRule.empty() || !_endpointMap.empty())) {
          // POP selected the endpoint from this request's local product/rule/map.
          userAgentMetadata.first = "l";
        } else {
          userAgentMetadata.first = "u";
        }
      } else if (!endpointOverride && hasSpiEndpointSource) {
        userAgentMetadata.first = spiEndpointSource.empty() ? "u" : spiEndpointSource;
      }
      requestContext = interceptorContext.getRequest();
      requestHeaders = requestContext.getHeaders();
      string configuredUserAgent;
      bool sdkUserAgentOwned = false;
      if (requestHeader(requestHeaders, "user-agent").empty()) {
        if (requestContext.hasUserAgent() && requestContext.getUserAgent() != preparedUserAgent) {
          configuredUserAgent = requestContext.getUserAgent();
        } else {
          UserAgentClient::applyUserAgentForAuthTypeWithSnapshotAndMetadata(
              requestHeaders, _userAgent, _disableSdkUserAgentInsights, "n",
              params.getAuthType(), uaCredentialType, uaCredentialPath,
              userAgentMetadata.first, userAgentMetadata.second);
          requestContext.setHeaders(requestHeaders);
          requestContext.setUserAgent(requestHeader(requestHeaders, "user-agent"));
          configuredUserAgent = requestContext.getUserAgent();
          sdkUserAgentOwned = !_disableSdkUserAgentInsights;
        }
      } else if (!_disableSdkUserAgentInsights && userAgentMatchesSnapshot(requestHeaders, preparedUserAgent)) {
        applyUserAgentEndpointSource(requestContext, preparedUserAgent, userAgentMetadata.first);
        configuredUserAgent = requestHeader(requestContext.getHeaders(), "user-agent");
        sdkUserAgentOwned = !_disableSdkUserAgentInsights;
      }
      interceptorContext.setRequest(requestContext);
      const string configuredEndpoint = interceptorContext.getConfiguration().getEndpoint();
      // 2. spi.modifyRequest(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
      _spi->modifyRequest(interceptorContext, attributeMap);
      InterceptorContextRequest finalRequestContext = interceptorContext.getRequest();
      const auto finalHeaders = finalRequestContext.getHeaders();
      const auto finalHost = finalHeaders.find("host");
      if (sdkUserAgentOwned && finalHost != finalHeaders.end() &&
          !endpointAuthorityEqual(finalHost->second, configuredEndpoint)) {
        applyUserAgentEndpointSource(finalRequestContext, configuredUserAgent, "u");
        interceptorContext.setRequest(finalRequestContext);
      }
      request_.setProtocol(interceptorContext.getRequest().getProtocol());
      request_.setMethod(interceptorContext.getRequest().getMethod());
      request_.setPathname(interceptorContext.getRequest().getPathname());
      request_.setQuery(interceptorContext.getRequest().getQuery());
      request_.setBody(interceptorContext.getRequest().getStream());
      request_.setHeaders(interceptorContext.getRequest().getHeaders());
      splitEndpointPortIntoUrl(request_);
      auto futureResp_ = Darabonba::Core::doAction(request_, runtime_);
      shared_ptr<Darabonba::Http::MCurlResponse> response_ = futureResp_.get();

      InterceptorContextResponse responseContext = InterceptorContextResponse(json({
        {"statusCode" , response_->getStatusCode()},
        {"headers" , response_->getHeaders()}
      }));
      // The Curl response body is a live stream, so pass its shared owner directly.
      responseContext.setBody(response_->getBody());
      interceptorContext.setResponse(responseContext);
      // 3. spi.modifyResponse(context: SPI.InterceptorContext, attributeMap: SPI.AttributeMap);
      _spi->modifyResponse(interceptorContext, attributeMap);
      return json({
        {"headers" , interceptorContext.getResponse().getHeaders()},
        {"statusCode" , interceptorContext.getResponse().getStatusCode()},
        {"body" , interceptorContext.getResponse().getDeserializedBody()}
      });
    } catch (const Darabonba::DaraException& ex) {
      _lastExceptionPtr = std::current_exception();
      _context = Darabonba::Policy::RetryPolicyContext(json({
        {"retriesAttempted" , _retriesAttempted},
        {"exception" , ex},
      }));
      continue;
    }
  }

  std::rethrow_exception(_lastExceptionPtr);
}


Darabonba::Json Client::callApi(const Params &params, const OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime) {
  if (params.empty()) {
    throw ClientException(json({
      {"code" , "ParameterMissing"},
      {"message" , "'params' can not be unset"}
    }).get<map<string, string>>());
  }

  if (Darabonba::isNull(_signatureVersion) || _signatureVersion != "v4") {
    if (Darabonba::isNull(_signatureAlgorithm) || _signatureAlgorithm != "v2") {
      return doRequest(params, request, runtime);
    } else if ((params.getStyle() == "ROA") && (params.getReqBodyType() == "json")) {
      return doROARequest(params.getAction(), params.getVersion(), params.getProtocol(), params.getMethod(), params.getAuthType(), params.getPathname(), params.getBodyType(), request, runtime);
    } else if (params.getStyle() == "ROA") {
      return doROARequestWithForm(params.getAction(), params.getVersion(), params.getProtocol(), params.getMethod(), params.getAuthType(), params.getPathname(), params.getBodyType(), request, runtime);
    } else {
      return doRPCRequest(params.getAction(), params.getVersion(), params.getProtocol(), params.getMethod(), params.getAuthType(), params.getBodyType(), request, runtime);
    }

  } else {
    return execute(params, request, runtime);
  }

}

/**
 * Get accesskey id by using credential
 * @return accesskey id
 */
string Client::getAccessKeyId() {
  if (Darabonba::isNull(_credential)) {
    return "";
  }

  string accessKeyId = _credential->getAccessKeyId();
  return accessKeyId;
}

/**
 * Get accesskey secret by using credential
 * @return accesskey secret
 */
string Client::getAccessKeySecret() {
  if (Darabonba::isNull(_credential)) {
    return "";
  }

  string secret = _credential->getAccessKeySecret();
  return secret;
}

/**
 * Get security token by using credential
 * @return security token
 */
string Client::getSecurityToken() {
  if (Darabonba::isNull(_credential)) {
    return "";
  }

  string token = _credential->getSecurityToken();
  return token;
}

/**
 * Get bearer token by credential
 * @return bearer token
 */
string Client::getBearerToken() {
  if (Darabonba::isNull(_credential)) {
    return "";
  }

  string token = _credential->getBearerToken();
  return token;
}

/**
 * Get credential type by credential
 * @return credential type e.g. access_key
 */
string Client::getType() {
  if (Darabonba::isNull(_credential)) {
    return "";
  }

  string authType = _credential->getType();
  return authType;
}

/**
 * If the endpointRule and config.endpoint are empty, throw error
 * @param config config contains the necessary information to create a client
 */
void Client::checkConfig(const AlibabaCloud::OpenApi::Utils::Models::Config &config) {
  if (Darabonba::isNull(_endpointRule) && !config.hasEndpoint()) {
    throw ClientException(json({
      {"code" , "ParameterMissing"},
      {"message" , "'config.endpoint' can not be empty"}
    }).get<map<string, string>>());
  }

  if (_attributeMap.hasKey() && (!_productId.empty() || !_endpointRule.empty())) {
    map<string, string> keys = _attributeMap.getKey();
    const auto version = keys.find("productVersion");
    if (version != keys.end() && version->second == "n") {
      keys.erase(version);
      keys["endpointSource"] = "u";
      _attributeMap.setKey(keys);
    }
  }
}

/**
 * set gateway client
 * @param spi.
 */
void Client::setGatewayClient(const shared_ptr<SPI> &spi) {
  this->_spi = spi;
}

json Client::getAccessDeniedDetail(const json &err) {
  json accessDeniedDetail = nullptr;
  if (!!err.contains("AccessDeniedDetail")) {
    json detail1 = json(err.value("AccessDeniedDetail", Darabonba::Json()));
    accessDeniedDetail = detail1;
  } else if (!!err.contains("accessDeniedDetail")) {
    json detail2 = json(err.value("accessDeniedDetail", Darabonba::Json()));
    accessDeniedDetail = detail2;
  }

  return accessDeniedDetail;
}


Darabonba::Json Client::postOSSObjectWithURL(const string &ossPrivateUrl, const string &bucketName, const Darabonba::Json &form, const Darabonba::RuntimeOptions &runtime) {
  Darabonba::RuntimeOptions runtime_(json({
    {"key", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getKey(), _key))},
    {"cert", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCert(), _cert))},
    {"ca", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getCa(), _ca))},
    {"readTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getReadTimeout(), _readTimeout))},
    {"connectTimeout", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getConnectTimeout(), _connectTimeout))},
    {"httpProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpProxy(), _httpProxy))},
    {"httpsProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getHttpsProxy(), _httpsProxy))},
    {"noProxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getNoProxy(), _noProxy))},
    {"socks5Proxy", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5Proxy(), _socks5Proxy))},
    {"socks5NetWork", Darabonba::Convert::stringVal(Darabonba::defaultVal(runtime.getSocks5NetWork(), _socks5NetWork))},
    {"maxIdleConns", Darabonba::Convert::int64Val(Darabonba::defaultVal(runtime.getMaxIdleConns(), _maxIdleConns))},
    {"ipv4Only", _ipv4Only},
    {"retryOptions", _retryOptions},
    {"ignoreSSL", Darabonba::Convert::boolVal(Darabonba::defaultVal(runtime.getIgnoreSSL(), false))},
    {"disableHttp2", Darabonba::Convert::boolVal(Darabonba::defaultVal(_disableHttp2, false))},
    {"tlsMinVersion", _tlsMinVersion}
    }));

  std::exception_ptr _lastExceptionPtr;
  int _retriesAttempted = 0;
  Darabonba::Policy::RetryPolicyContext _context = json({
    {"retriesAttempted" , _retriesAttempted}
  });
  while (Darabonba::shouldRetry(runtime_.getRetryOptions(), _context)) {
    if (_retriesAttempted > 0) {
      int _backoffTime = Darabonba::getBackoffTime(runtime_.getRetryOptions(), _context);
      if (_backoffTime > 0) {
        Darabonba::sleep(_backoffTime);
      }
    }
    _retriesAttempted++;
    try {
      Darabonba::Http::Request request_ = Darabonba::Http::Request();
      Darabonba::Http::URL url;
      string urlHost;
      try {
        url = Darabonba::Http::URL::parse(ossPrivateUrl);
        urlHost = url.getHost();
      } catch (const std::exception&) {
        throw ClientException(json({
          {"code" , "InvalidOSSPrivateUrl"},
          {"message" , "ossPrivateUrl must be a valid HTTP(S) endpoint"}
        }).get<map<string, string>>());
      }
      // 各语言 URL 解析器对空 userinfo、末尾 ? 和 # 的表示不一致，统一按原始地址拦截。
      if (urlHost.empty() || (url.getScheme() != "http" && url.getScheme() != "https") || ossPrivateUrl.find('@') != string::npos || ossPrivateUrl.find('?') != string::npos || ossPrivateUrl.find('#') != string::npos) {
        throw ClientException(json({
          {"code" , "InvalidOSSPrivateUrl"},
          {"message" , "ossPrivateUrl must be an HTTP(S) endpoint without userinfo, query or fragment"}
        }).get<map<string, string>>());
      }

      string pathname = url.getPathName();
      if (pathname == "") {
        pathname = "/";
      }

      if (Darabonba::String::hasSuffix(pathname, "/")) {
        pathname = DARA_STRING_TEMPLATE("" , pathname , bucketName , "/");
      } else {
        pathname = DARA_STRING_TEMPLATE("" , pathname , "/" , bucketName , "/");
      }

      string boundary = Darabonba::Http::Form::getBoundary();
      request_.setProtocol(url.getScheme());
      request_.setMethod("POST");
      request_.setPathname(pathname);
      request_.setHeaders(json({
        {"host" , urlHost},
        {"date" , Utils::Utils::getDateUTCString()},
        {"user-agent" , UserAgentClient::getUserAgentValue(_userAgent, _disableSdkUserAgentInsights)},
        {"content-type" , DARA_STRING_TEMPLATE("multipart/form-data; boundary=" , boundary)}
      }).get<map<string, string>>());
      request_.setBody(Darabonba::Http::Form::toFileForm(form, boundary));
      splitEndpointPortIntoUrl(request_);
      const pair<string, string> userAgentMetadata = make_pair(string("p"), this->userAgentMetadata().second);
      Utils::Utils::applyUserAgentWithMetadata(request_.getHeaders(), UserAgentClient::getUserAgentValue(_userAgent, _disableSdkUserAgentInsights), _userAgent, _disableSdkUserAgentInsights, "n", "", "", userAgentMetadata.first, userAgentMetadata.second);
      auto futureResp_ = Darabonba::Core::doAction(request_, runtime_);
      shared_ptr<Darabonba::Http::MCurlResponse> response_ = futureResp_.get();

      string bodyStr = Darabonba::Stream::readAsString(response_->getBody());
      if ((response_->getStatusCode() >= 400) && (response_->getStatusCode() < 600)) {
        json respMap = Darabonba::XML::parseXml(bodyStr, nullptr);
        // 部分语言的 XML 解析结果不保留根节点 Error，两种结构均需兼容。
        json err = respMap;
        if (respMap.contains("Error") && !respMap["Error"].is_null()) {
          err = respMap["Error"];
        }
        throw ClientException(json({
          {"code" , Darabonba::Convert::stringVal(err.value("Code", Darabonba::Json()))},
          {"message" , Darabonba::Convert::stringVal(err.value("Message", Darabonba::Json()))},
          {"statusCode" , response_->getStatusCode()},
          {"data" , json({
            {"httpCode" , response_->getStatusCode()},
            {"requestId" , Darabonba::Convert::stringVal(err.value("RequestId", Darabonba::Json()))},
            {"hostId" , Darabonba::Convert::stringVal(err.value("HostId", Darabonba::Json()))}
          })}
        }));
      }

      return Darabonba::XML::parseXml(bodyStr, nullptr);
    } catch (const Darabonba::DaraException& ex) {
      _lastExceptionPtr = std::current_exception();
      _context = Darabonba::Policy::RetryPolicyContext(json({
        {"retriesAttempted" , _retriesAttempted},
        {"exception" , ex},
      }));
      continue;
    }
  }

  std::rethrow_exception(_lastExceptionPtr);
}

/**
 * 解析单次请求和全局配置中的 OSS 私网地址，空字符串回退到全局配置。
 */
string Client::getOSSPrivateUrl(const Darabonba::RuntimeOptions &runtime) {
  if (!runtime.getOssPrivateUrl().empty()) {
    return runtime.getOssPrivateUrl();
  }
  return _ossPrivateUrl;
}
} // namespace AlibabaCloud
} // namespace OpenApi
