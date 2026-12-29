// This file is auto-generated, don't edit it. Thanks.
#ifndef ALIBABACLOUD_OPENAPI_HPP_
#define ALIBABACLOUD_OPENAPI_HPP_
#include <darabonba/Core.hpp>
#include <alibabacloud/OpenapiModel.hpp>
#include <alibabacloud/OpenapiException.hpp>
#include <alibabacloud/Utils.hpp>
#include <darabonba/Runtime.hpp>
#include <alibabacloud/gateway/SPI.hpp>
#include <map>
#include <utility>
#include <alibabacloud/credentials/Client.hpp>
#include <darabonba/policy/Retry.hpp>
using namespace std;
using json = nlohmann::json;
namespace AlibabaCloud
{
namespace OpenApi
{
  namespace Utils { class UserAgentTestAccess; }
  class Client {
    public:

    /**
     * Init client with Config
     * @param config config contains the necessary information to create a client
     */
      Client(AlibabaCloud::OpenApi::Utils::Models::Config &config);

      Darabonba::Json doRPCRequest(const string &action, const string &version, const string &protocol, const string &method, const string &authType, const string &bodyType, const Utils::Models::OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime);

      Darabonba::Json doROARequest(const string &action, const string &version, const string &protocol, const string &method, const string &authType, const string &pathname, const string &bodyType, const Utils::Models::OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime);

      Darabonba::Json doROARequestWithForm(const string &action, const string &version, const string &protocol, const string &method, const string &authType, const string &pathname, const string &bodyType, const Utils::Models::OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime);

      Darabonba::Json doRequest(const Utils::Models::Params &params, const Utils::Models::OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime);

      Darabonba::Json execute(const Utils::Models::Params &params, const Utils::Models::OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime);

      Darabonba::Json callApi(const Utils::Models::Params &params, const Utils::Models::OpenApiRequest &request, const Darabonba::RuntimeOptions &runtime);

      protected:
      Darabonba::Json postOSSObjectWithURL(const string &ossPrivateUrl, const string &bucketName, const Darabonba::Json &form, const Darabonba::RuntimeOptions &runtime);
      public:

      /**
       * Get accesskey id by using credential
       * @return accesskey id
       */
      string getAccessKeyId();

      /**
       * Get accesskey secret by using credential
       * @return accesskey secret
       */
      string getAccessKeySecret();

      /**
       * Get security token by using credential
       * @return security token
       */
      string getSecurityToken();

      /**
       * Get bearer token by credential
       * @return bearer token
       */
      string getBearerToken();

      /**
       * Get credential type by credential
       * @return credential type e.g. access_key
       */
      string getType();

      /**
       * If the endpointRule and config.endpoint are empty, throw error
       * @param config config contains the necessary information to create a client
       */
      void checkConfig(const AlibabaCloud::OpenApi::Utils::Models::Config &config);

      /**
       * set gateway client
       * @param spi.
       */
      void setGatewayClient(const shared_ptr<AlibabaCloud::Gateway::SPI> &spi);

      json getAccessDeniedDetail(const json &err);
    protected:
      string endpointForRequest(const Utils::Models::OpenApiRequest &request);
    private:
      friend class Utils::UserAgentTestAccess;
      pair<string, string> userAgentMetadata(const Utils::Models::OpenApiRequest *request = nullptr) const;
      static string requestHeader(const map<string, string> &headers, const string &name);
      static bool userAgentMatchesSnapshot(const map<string, string> &headers, const string &expected);
      static string canonicalEndpointAuthority(const string &authority);
      static bool endpointAuthorityEqual(const string &left, const string &right);
      static void applyUserAgentEndpointSource(InterceptorContextRequest &request,
        const string &expected, const string &endpointSource);

    protected:
      string _endpoint;

      string _regionId;

      string _protocol;

      string _method;

      string _userAgent;

      string _endpointRule;

      map<string, string> _endpointMap;

      string _suffix;

      string _endpointSuffix;

      int32_t _readTimeout;

      int32_t _connectTimeout;

      string _httpProxy;

      string _httpsProxy;

      string _socks5Proxy;

      string _socks5NetWork;

      string _noProxy;

      string _network;

      string _productId;

      int32_t _maxConnections;

      int32_t _maxHostConnections;

      string _endpointType;

      string _openPlatformEndpoint;

      shared_ptr<AlibabaCloud::Credentials::Client> _credential;

      string _signatureVersion;

      string _signatureAlgorithm;

      shared_ptr<AlibabaCloud::Gateway::SPI> _spi;

      Utils::Models::GlobalParameters _globalParameters;

      string _key;

      string _cert;

      string _ca;

      bool _disableHttp2;

      bool _disableSdkUserAgentInsights;

      Darabonba::Policy::RetryOptions _retryOptions;

      string _tlsMinVersion;

      bool _ipv4Only;

      AlibabaCloud::Gateway::Models::AttributeMap _attributeMap;

      int64_t _maxIdleConns;

      string _ossPrivateUrl;

      /**
       * 解析单次请求和全局配置中的 OSS 私网地址，空字符串回退到全局配置。
       */
      protected:
      string getOSSPrivateUrl(const Darabonba::RuntimeOptions &runtime);
      public:
  };
} // namespace AlibabaCloud
} // namespace OpenApi
#endif
