// This file is auto-generated, don't edit it. Thanks.
#ifndef ALIBABACLOUD_UTILS_HPP_
#define ALIBABACLOUD_UTILS_HPP_
#include <darabonba/Core.hpp>
#include <alibabacloud/UtilsModel.hpp>
#include <alibabacloud/gateway/AttributeMap.hpp>
#include <darabonba/Model.hpp>
#include <map>
#include <memory>
#include <darabonba/http/Request.hpp>
using namespace std;
using json = nlohmann::json;
namespace AlibabaCloud
{
namespace Gateway { class POP; }
namespace OpenApi
{
class Client;
namespace Utils
{
  class Utils {
    public:
      Utils() {}
      /**
       * Convert all params of body other than type of readable into content 
       * @param body source Model
       * @param content target Model
       * @return void
       */
      static void convert(const Darabonba::Model &body, const Darabonba::Model &content);

      /**
       * If endpointType is internal, use internal endpoint
       * If serverUse is true and endpointType is accelerate, use accelerate endpoint
       * Default return endpoint
       * @param serverUse whether use accelerate endpoint
       * @param endpointType value must be internal or accelerate
       * @return the final endpoint
       */
      static string getEndpoint(const string &endpoint, const bool &serverUse, const string &endpointType);

      /**
       * Get throttling param
       * @param the response headers
       * @return time left
       */
      static int64_t getThrottlingTimeLeft(const map<string, string> &headers);

      /**
       * Hash the raw data with signatureAlgorithm
       * @param raw hashing data
       * @param signatureAlgorithm the autograph method
       * @return hashed bytes
       */
      static Darabonba::Bytes hash(const Darabonba::Bytes &raw, const string &signatureAlgorithm);

      /**
       * Get throttling param
       * @param the response headers
       * @return time left
       */
      static map<string, string> flatMap(const json &params, const string &prefix);

      /**
       * Generate a nonce string
       * @return the nonce string
       */
      static string getNonce();

      /**
       * Get the string to be signed according to request
       * @param request  which contains signed messages
       * @return the signed string
       */
      static string getStringToSign(const Darabonba::Http::Request &request);

      /**
       * Get signature according to stringToSign, secret
       * @param stringToSign  the signed string
       * @param secret accesskey secret
       * @return the signature
       */
      static string getROASignature(const string &stringToSign, const string &secret);

      /**
       * Parse filter into a form string
       * @param filter object
       * @return the string
       */
      static string toForm(const Darabonba::Json &filter);

      /**
       * Get timestamp
       * @return the timestamp string
       */
      static string getTimestamp();

      /**
       * Get UTC string
       * @return the UTC string
       */
      static string getDateUTCString();

      /**
       * Parse filter into a object which's type is map[string]string
       * @param filter query param
       * @return the object
       */
      static map<string, string> query(const Darabonba::Json &filter);

      /**
       * Get signature according to signedParams, method and secret
       * @param signedParams params which need to be signed
       * @param method http method e.g. GET
       * @param secret AccessKeySecret
       * @return the signature
       */
      static string getRPCSignature(const map<string, string> &signedParams, const string &method, const string &secret);

      /**
       * Parse array into a string with specified style
       * @param array the array
       * @param prefix the prefix string
       * @style specified style e.g. repeatList
       * @return the string
       */
      static string arrayToStringWithSpecifiedStyle(const Darabonba::Json &array, const string &prefix, const string &style);

      /**
       * Stringify the value of map
       * @return the new stringified map
       */
      static map<string, string> stringifyMapValue(const json &m);

      /**
       * Transform input as array.
       */
      static vector<json> toArray(const Darabonba::Json &input);

      /**
       * Parse map with flat style
       *
       * @param any the input
       * @return any
       */
      static Darabonba::Json mapToFlatStyle(const Darabonba::Json &input);

      /**
       * Transform input as map.
       */
      static json parseToMap(const Darabonba::Json &input);

      /**
       * Get the authorization 
       * @param request request params
       * @param signatureAlgorithm the autograph method
       * @param payload the hashed request
       * @param accesskey the accesskey string
       * @param accessKeySecret the accessKeySecret string
       * @return authorization string
       */
      static string getAuthorization(const Darabonba::Http::Request &request, const string &signatureAlgorithm, const string &payload, const string &accesskey, const string &accessKeySecret);

      static string getUserAgent(const string &userAgent);

    private:
      static AlibabaCloud::Gateway::Models::AttributeMap copyAttributeMap(
          AlibabaCloud::Gateway::Models::AttributeMap &source);
      static void mergeAttributeMap(AlibabaCloud::Gateway::Models::AttributeMap &source,
          AlibabaCloud::Gateway::Models::AttributeMap &before,
          AlibabaCloud::Gateway::Models::AttributeMap &request);

      friend class ::AlibabaCloud::OpenApi::Client;
      friend class ::AlibabaCloud::Gateway::POP;
      friend class UserAgentTestAccess;
      friend class UserAgentMapHelpersTestAccess;

      static string getUserAgentValue(const string &userAgent, bool disableSdkUserAgentInsights = false,
        const string &asyncCall = "u", const string &credentialType = "", const string &providerName = "",
        const string &credentialPath = "");
      static string getUserAgentValueWithMetadata(const string &userAgent, bool disableSdkUserAgentInsights,
        const string &asyncCall, const string &credentialType = "", const string &credentialPath = "",
        const string &endpointSource = "u", const string &productVersion = "");
      static string buildUserAgent(const string &userAgent, bool disableSdkUserAgentInsights,
        const string &prefix, const map<string, string> &officialFields);

      // Rewrite the cp value inside an existing acua block with the credential
      // path captured by the same snapshot that signs the request. A missing
      // block (legacy/insights disabled) is returned unchanged.
      static string applyUserAgentCredentialPath(const string &userAgent,
          const string &credentialType, const string &credentialPath);
      static void applyUserAgent(map<string, string> &headers, const string &clientUserAgentValue,
        const string &configuredUserAgent, bool disableSdkUserAgentInsights,
        const string &asyncCall, const string &credentialType = "",
        const string &credentialPath = "");
      static void applyUserAgentEndpointSource(map<string, string> &headers, const string &endpointSource);
      static void applyUserAgentWithMetadata(map<string, string> &headers, const string &clientUserAgentValue,
        const string &configuredUserAgent, bool disableSdkUserAgentInsights,
        const string &asyncCall, const string &credentialType = "", const string &credentialPath = "",
        const string &endpointSource = "u", const string &productVersion = "");

      // Escape caller text for the acuc block: only % ( ) and backslash are
      // escaped, other printable ASCII stays literal, non-ASCII and control
      // characters are percent-encoded per UTF-8 byte from the original text.
      static string encodeUserAgentCaller(const string &value);

      // Format official fields with ascending ASCII keys, escaping each value so
      // letters, digits and ._~:/+@- stay literal and other bytes become %HH.
      static string formatUserAgentFields(const map<string, string> &fields);

      // Official insights fields this SDK can confirm on its own. `d` carries the
      // real core version without a leading "v".
      static map<string, string> officialUserAgentFields(const string &asyncCall = "u",
        const string &credentialType = "", const string &providerName = "",
        const string &credentialPath = "");

      // cp field: comma separated acquisition chain. Provider names are never
      // encoded; without a snapshot the value degrades to the actual auth type.
      static string credentialPath(const string &typeName, const string &providerName);

      // cp field preferring the path captured in the same credential snapshot
      // used for signing. An empty snapshot degrades to the credential type,
      // and anonymous requests never expose a credential path.
      static string credentialPathWithSnapshot(const string &typeName, const string &providerName,
        const string &snapshot);

      // Reads the optional credential path reported with the signing snapshot.
      // Overload detection lets this header compile against released credentials
      // libraries that predate the accessor; absence returns an empty snapshot
      // so cp degrades to the actual credential type.
      template <typename T>
      static auto credentialPathOf(const T &model, int) -> decltype(model.getCredentialPath(), string()) {
        return model.getCredentialPath();
      }

      template <typename T>
      static string credentialPathOf(const T &, long) {
        return "";
      }

      // DSL snapshot contract: read type and path from the same acquisition model
      // that produced the signing material. Overload detection keeps this header
      // compiling for every shape the generators hand over: a concrete
      // CredentialModel, a credential Client (whose model is acquired once and
      // reused), or an untagged Json where the type is simply unknown.
      template <typename T>
      static auto credentialSnapshotTypeImpl(const T &model, int) -> decltype(model.getType(), string()) {
        return model.getType();
      }

      template <typename T>
      static auto credentialSnapshotTypeImpl(const std::shared_ptr<T> &client, long)
          -> decltype(client->getCredential().getType(), string()) {
        return client->getCredential().getType();
      }

      template <typename T>
      static string credentialSnapshotTypeImpl(const T &, ...) {
        return "";
      }

      template <typename T>
      static string credentialSnapshotType(const T &model) {
        return credentialSnapshotTypeImpl(model, 0);
      }

      template <typename T>
      static auto credentialPathOf(const std::shared_ptr<T> &client, long)
          -> decltype(client->getCredential().getCredentialPath(), string()) {
        return client->getCredential().getCredentialPath();
      }

      template <typename T>
      static string credentialModelPath(const T &model) {
        return credentialPathOf(model, 0);
      }

      template <typename T>
      static T credentialSnapshot(const T &credential, const string &authType) {
        (void)authType;
        return credential;
      }

      static void applyUserAgentForAuthTypeWithSnapshot(map<string, string> &headers,
        const string &userAgent, bool disableSdkUserAgentInsights, const string &asyncCall,
        const string &authType, const string &credentialType = "", const string &credentialPath = "");
      static void applyUserAgentForAuthTypeWithSnapshotAndMetadata(map<string, string> &headers,
        const string &userAgent, bool disableSdkUserAgentInsights, const string &asyncCall,
        const string &authType, const string &credentialType = "", const string &credentialPath = "",
        const string &endpointSource = "u", const string &productVersion = "");

      static string getUserAgentValueWithSnapshot(const string &userAgent, bool disableSdkUserAgentInsights,
        const string &asyncCall, const string &credentialType = "", const string &credentialPath = "");

      // Resolve the credential type reported as cp for the request auth type. An
      // anonymous request without authentication material reports "anonymous".
      static string credentialTypeForAuthType(const map<string, string> &headers,
        const string &authType, const string &credentialType);

    public:
      /**
       * Get endpoint according to productId, regionId, endpointType, network and suffix
       * @return endpoint
       */
      static string getEndpointRules(const string &product, const string &regionId, const string &endpointType, const string &network, const string &suffix);
  };
} // namespace AlibabaCloud
} // namespace OpenApi
} // namespace Utils
#endif
