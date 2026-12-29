#include <darabonba/Core.hpp>
#include <alibabacloud/Utils.hpp>
#include <darabonba/Model.hpp>
#include <darabonba/http/Request.hpp>
#include <darabonba/Stream.hpp>
#include <darabonba/http/Form.hpp>
#include <darabonba/encode/Encoder.hpp>
#include <openssl/hmac.h>
#include <openssl/sha.h>
#include <openssl/md5.h>
#include <openssl/evp.h>
#include <map>
#include <mutex>
#include <vector>
#include <string>
#include <sstream>
#include <set>
#include <algorithm>
#include <cstdlib>
#include <cstring>
#include <iterator>
#include <cctype>
#include <iomanip>
#include <ctime>
#include <chrono>
#include <random>
#include <thread>
#include <algorithm>
#include <regex>

using namespace std;
using json = nlohmann::json;

namespace AlibabaCloud
{
namespace OpenApi
{
namespace Utils
{

namespace {
std::mutex userAgentAttributeMapMutex;
}

AlibabaCloud::Gateway::Models::AttributeMap Utils::copyAttributeMap(
    AlibabaCloud::Gateway::Models::AttributeMap &source) {
  std::lock_guard<std::mutex> lock(userAgentAttributeMapMutex);
  AlibabaCloud::Gateway::Models::AttributeMap copied;
  if (source.hasKey()) {
    copied.setKey(source.getKey());
  }
  if (source.hasAttributes()) {
    copied.setAttributes(source.attributes());
  }
  return copied;
}

void Utils::mergeAttributeMap(AlibabaCloud::Gateway::Models::AttributeMap &source,
    AlibabaCloud::Gateway::Models::AttributeMap &before,
    AlibabaCloud::Gateway::Models::AttributeMap &request) {
  std::lock_guard<std::mutex> lock(userAgentAttributeMapMutex);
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

// Helper function to URL encode
static string urlEncode(const string &str) {
  ostringstream escaped;
  escaped.fill('0');
  escaped << hex;

  for (char c : str) {
    if (isalnum(c) || c == '-' || c == '_' || c == '.' || c == '~') {
      escaped << c;
    } else {
      escaped << uppercase;
      escaped << '%' << setw(2) << int((unsigned char)c);
      escaped << nouppercase;
    }
  }

  return escaped.str();
}

// Helper function to flatten map recursively
static void flattenMap(const json &obj, map<string, string> &result, const string &prefix) {
  if (obj.is_null()) {
    return;
  }

  if (obj.is_object()) {
    for (auto it = obj.begin(); it != obj.end(); ++it) {
      string key = prefix.empty() ? it.key() : prefix + "." + it.key();
      flattenMap(it.value(), result, key);
    }
  } else if (obj.is_array()) {
    for (size_t i = 0; i < obj.size(); ++i) {
      string key = prefix + "." + to_string(i + 1);
      flattenMap(obj[i], result, key);
    }
  } else {
    if (obj.is_string()) {
      result[prefix] = obj.get<string>();
    } else {
      result[prefix] = obj.dump();
    }
  }
}

// Helper function to filter out Stream types from JSON
static json exceptStream(const json &obj) {
  if (obj.is_array()) {
    json result = json::array();
    for (const auto &item : obj) {
      if (!item.is_null()) {
        json filtered = exceptStream(item);
        if (!filtered.is_null()) {
          result.push_back(filtered);
        }
      } else {
        result.push_back(item);
      }
    }
    return result;
  } else if (obj.is_object()) {
    json result = json::object();
    for (auto it = obj.begin(); it != obj.end(); ++it) {
      if (!it.value().is_null()) {
        json filtered = exceptStream(it.value());
        if (!filtered.is_null()) {
          result[it.key()] = filtered;
        }
      } else {
        result[it.key()] = it.value();
      }
    }
    return result;
  }
  // Note: In C++, we cannot directly detect Stream types in JSON
  // Stream types should not be serialized to JSON in the first place
  // If a field contains a Stream, it should be handled before calling toMap()
  return obj;
}

/**
 * Convert all params of body other than type of readable into content 
 * @param body source Model
 * @param content target Model
 * @return void
 */
void Utils::convert(const Darabonba::Model &body, const Darabonba::Model &content) {
  // Convert body to JSON map
  json bodyMap = body.toMap();
  
  // Filter out Stream types
  json filteredMap = exceptStream(bodyMap);
  
  // Apply filtered map to content
  const_cast<Darabonba::Model &>(content).fromMap(filteredMap);
}

/**
 * If endpointType is internal, use internal endpoint
 * If serverUse is true and endpointType is accelerate, use accelerate endpoint
 * Default return endpoint
 * @param serverUse whether use accelerate endpoint
 * @param endpointType value must be internal or accelerate
 * @return the final endpoint
 */
string Utils::getEndpoint(const string &endpoint, const bool &serverUse, const string &endpointType) {
  string result = endpoint;
  
  if (endpointType == "internal") {
    size_t pos = result.find('.');
    if (pos != string::npos) {
      result = result.substr(0, pos) + "-internal" + result.substr(pos);
    }
  }
  
  if (serverUse && endpointType == "accelerate") {
    return "oss-accelerate.aliyuncs.com";
  }
  
  return result;
}

/**
 * Get throttling param
 * @param the response headers
 * @return time left
 */
int64_t Utils::getThrottlingTimeLeft(const map<string, string> &headers) {
  auto it = headers.find("x-acs-retry-after");
  if (it == headers.end() || it->second.empty()) {
    return -1;
  }
  try {
    int64_t timeLeft = stoll(it->second);
    // Only a positive wait time is valid; missing/empty/invalid/<=0 → -1
    // so callers' >= 0 check won't treat 0 as a usable backoff.
    if (timeLeft <= 0) {
      return -1;
    }
    return timeLeft;
  } catch (...) {
    return -1;
  }
}

/**
 * Hash the raw data with signatureAlgorithm
 * @param raw hashing data
 * @param signatureAlgorithm the autograph method
 * @return hashed bytes
 */
Darabonba::Bytes Utils::hash(const Darabonba::Bytes &raw, const string &signatureAlgorithm) {
  if (signatureAlgorithm == "ACS3-HMAC-SHA256" || signatureAlgorithm == "ACS3-RSA-SHA256") {
    unsigned char hashData[SHA256_DIGEST_LENGTH];
    SHA256(reinterpret_cast<const unsigned char*>(raw.data()), raw.size(), hashData);
    Darabonba::Bytes result;
    result.assign(hashData, hashData + SHA256_DIGEST_LENGTH);
    return result;
  } else if (signatureAlgorithm == "ACS3-HMAC-SM3") {
    // SM3 is not commonly available in OpenSSL, would need external library
    // For now, return empty bytes
    return Darabonba::Bytes();
  }
  
  return Darabonba::Bytes();
}

/**
 * Flatten map with prefix
 * @param the response headers
 * @return time left
 */
map<string, string> Utils::flatMap(const json &params, const string &prefix) {
  map<string, string> result;
  flattenMap(params, result, prefix);
  return result;
}

/**
 * Generate a nonce string
 * @return the nonce string
 */
string Utils::getNonce() {
  static auto startTime = chrono::system_clock::now();
  auto now = chrono::system_clock::now();
  auto duration = chrono::duration_cast<chrono::milliseconds>(now.time_since_epoch());
  
  random_device rd;
  mt19937_64 gen(rd());
  uniform_int_distribution<uint64_t> dis;
  
  ostringstream oss;
  oss << chrono::duration_cast<chrono::milliseconds>(startTime.time_since_epoch()).count()
      << "-" << this_thread::get_id()
      << "-" << duration.count()
      << "-" << dis(gen);
  
  string msg = oss.str();
  
  // Use EVP API instead of deprecated MD5
  unsigned char hashData[MD5_DIGEST_LENGTH];
  EVP_MD_CTX *mdctx = EVP_MD_CTX_new();
  EVP_DigestInit_ex(mdctx, EVP_md5(), NULL);
  EVP_DigestUpdate(mdctx, msg.c_str(), msg.length());
  EVP_DigestFinal_ex(mdctx, hashData, NULL);
  EVP_MD_CTX_free(mdctx);
  
  ostringstream result;
  for (int i = 0; i < MD5_DIGEST_LENGTH; ++i) {
    result << hex << setw(2) << setfill('0') << static_cast<int>(hashData[i]);
  }
  
  return result.str();
}

/**
 * Get the string to be signed according to request
 * @param request  which contains signed messages
 * @return the signed string
 */
string Utils::getStringToSign(const Darabonba::Http::Request &request) {
  string method = request.getMethod();
  string pathname = request.getPathname();
  auto headers = request.getHeaders();
  auto query = request.getQuery();
  
  string accept = headers.count("accept") ? headers.at("accept") : "";
  string contentMd5 = headers.count("content-md5") ? headers.at("content-md5") : "";
  string contentType = headers.count("content-type") ? headers.at("content-type") : "";
  string date = headers.count("date") ? headers.at("date") : "";
  
  ostringstream header;
  header << method << "\n" << accept << "\n" << contentMd5 << "\n" 
         << contentType << "\n" << date << "\n";
  
  // Get canonicalized ACS headers
  map<string, string> acsHeaders;
  for (const auto &h : headers) {
    string lowerKey = h.first;
    transform(lowerKey.begin(), lowerKey.end(), lowerKey.begin(), ::tolower);
    if (lowerKey.find("x-acs-") == 0) {
      acsHeaders[lowerKey] = h.second;
    }
  }
  
  ostringstream canonHeaders;
  for (const auto &h : acsHeaders) {
    canonHeaders << h.first << ":" << h.second << "\n";
  }
  
  // Get canonicalized resource
  ostringstream resource;
  resource << pathname;
  
  if (!query.empty()) {
    vector<string> sortedKeys;
    for (const auto &q : query) {
      sortedKeys.push_back(q.first);
    }
    sort(sortedKeys.begin(), sortedKeys.end());
    
    resource << "?";
    bool first = true;
    for (const auto &key : sortedKeys) {
      if (!first) resource << "&";
      first = false;
      resource << key;
      if (!query.at(key).empty()) {
        resource << "=" << query.at(key);
      }
    }
  }
  
  return header.str() + canonHeaders.str() + resource.str();
}

/**
 * Get signature according to stringToSign, secret
 * @param stringToSign  the signed string
 * @param secret accesskey secret
 * @return the signature
 */
string Utils::getROASignature(const string &stringToSign, const string &secret) {
  unsigned char hashData[SHA_DIGEST_LENGTH];
  unsigned int hashLen;
  
  HMAC(EVP_sha1(), secret.c_str(), static_cast<int>(secret.length()),
       reinterpret_cast<const unsigned char*>(stringToSign.c_str()),
       static_cast<int>(stringToSign.length()), hashData, &hashLen);
  
  Darabonba::Bytes bytes;
  bytes.assign(hashData, hashData + hashLen);
  return Darabonba::Encode::Encoder::base64EncodeToString(bytes);
}

/**
 * Parse filter into a form string
 * @param filter object
 * @return the string
 */
string Utils::toForm(const Darabonba::Json &filter) {
  if (filter.is_null()) {
    return "";
  }
  
  map<string, string> flattened;
  flattenMap(json(filter), flattened, "");
  return Darabonba::Http::Form::toFormString(flattened);
}

/**
 * Get timestamp
 * @return the timestamp string
 */
string Utils::getTimestamp() {
  auto now = chrono::system_clock::now();
  time_t tt = chrono::system_clock::to_time_t(now);
  tm utc_tm;
  
#ifdef _WIN32
  // Windows uses gmtime_s with reversed parameter order
  gmtime_s(&utc_tm, &tt);
#else
  // Unix/Linux/macOS use gmtime_r
  gmtime_r(&tt, &utc_tm);
#endif
  
  ostringstream oss;
  oss << put_time(&utc_tm, "%Y-%m-%dT%H:%M:%SZ");
  return oss.str();
}

/**
 * Get UTC string
 * @return the UTC string
 */
string Utils::getDateUTCString() {
  auto now = chrono::system_clock::now();
  time_t tt = chrono::system_clock::to_time_t(now);
  tm utc_tm;
  
#ifdef _WIN32
  // Windows uses gmtime_s with reversed parameter order
  gmtime_s(&utc_tm, &tt);
#else
  // Unix/Linux/macOS use gmtime_r
  gmtime_r(&tt, &utc_tm);
#endif
  
  ostringstream oss;
  oss << put_time(&utc_tm, "%a, %d %b %Y %H:%M:%S GMT");
  return oss.str();
}

/**
 * Parse filter into a object which's type is map[string]string
 * @param filter query param
 * @return the object
 */
map<string, string> Utils::query(const Darabonba::Json &filter) {
  if (filter.is_null()) {
    return map<string, string>();
  }
  
  map<string, string> result;
  flattenMap(json(filter), result, "");
  return result;
}

/**
 * Get signature according to signedParams, method and secret
 * @param signedParams params which need to be signed
 * @param method http method e.g. GET
 * @param secret AccessKeySecret
 * @return the signature
 */
string Utils::getRPCSignature(const map<string, string> &signedParams, const string &method, const string &secret) {
  // Sort parameters
  vector<pair<string, string>> sortedParams(signedParams.begin(), signedParams.end());
  sort(sortedParams.begin(), sortedParams.end());
  
  // Build canonicalized query string
  ostringstream oss;
  bool first = true;
  for (const auto &p : sortedParams) {
    if (!first) oss << "&";
    first = false;
    oss << urlEncode(p.first) << "=" << urlEncode(p.second);
  }
  
  string canonicalized = oss.str();
  string stringToSign = method + "&" + urlEncode("/") + "&" + urlEncode(canonicalized);
  
  // HMAC-SHA1 signature
  string key = secret + "&";
  unsigned char hashData[SHA_DIGEST_LENGTH];
  unsigned int hashLen;
  
  HMAC(EVP_sha1(), key.c_str(), static_cast<int>(key.length()),
       reinterpret_cast<const unsigned char*>(stringToSign.c_str()),
       static_cast<int>(stringToSign.length()), hashData, &hashLen);
  
  Darabonba::Bytes bytes;
  bytes.assign(hashData, hashData + hashLen);
  return Darabonba::Encode::Encoder::base64EncodeToString(bytes);
}

/**
 * Parse array into a string with specified style
 * @param array the array
 * @param prefix the prefix string
 * @style specified style e.g. repeatList
 * @return the string
 */
string Utils::arrayToStringWithSpecifiedStyle(const Darabonba::Json &array, const string &prefix, const string &style) {
  if (array.is_null() || !array.is_array()) {
    return "";
  }
  
  json arr = json(array);
  
  if (style == "repeatList") {
    map<string, string> flattened;
    json obj = json::object();
    obj[prefix] = arr;
    flattenMap(obj, flattened, "");
    
    vector<pair<string, string>> sorted(flattened.begin(), flattened.end());
    sort(sorted.begin(), sorted.end());
    
    ostringstream oss;
    bool first = true;
    for (const auto &p : sorted) {
      if (!first) oss << "&&";
      first = false;
      oss << urlEncode(p.first) << "=" << urlEncode(p.second);
    }
    return oss.str();
  } else if (style == "json") {
    return arr.dump();
  } else if (style == "simple") {
    ostringstream oss;
    for (size_t i = 0; i < arr.size(); ++i) {
      if (i > 0) oss << ",";
      if (arr[i].is_string()) {
        oss << arr[i].get<string>();
      } else {
        oss << arr[i].dump();
      }
    }
    return oss.str();
  } else if (style == "spaceDelimited") {
    ostringstream oss;
    for (size_t i = 0; i < arr.size(); ++i) {
      if (i > 0) oss << " ";
      if (arr[i].is_string()) {
        oss << arr[i].get<string>();
      } else {
        oss << arr[i].dump();
      }
    }
    return oss.str();
  } else if (style == "pipeDelimited") {
    ostringstream oss;
    for (size_t i = 0; i < arr.size(); ++i) {
      if (i > 0) oss << "|";
      if (arr[i].is_string()) {
        oss << arr[i].get<string>();
      } else {
        oss << arr[i].dump();
      }
    }
    return oss.str();
  }
  
  return "";
}

/**
 * Stringify the value of map
 * @return the new stringified map
 */
map<string, string> Utils::stringifyMapValue(const json &m) {
  map<string, string> result;
  
  if (m.is_null() || !m.is_object()) {
    return result;
  }
  
  for (auto it = m.begin(); it != m.end(); ++it) {
    if (it.value().is_string()) {
      result[it.key()] = it.value().get<string>();
    } else if (!it.value().is_null()) {
      result[it.key()] = it.value().dump();
    }
  }
  
  return result;
}

/**
 * Transform input as array.
 */
vector<json> Utils::toArray(const Darabonba::Json &input) {
  vector<json> result;
  
  if (input.is_null()) {
    return result;
  }
  
  json arr = json(input);
  if (!arr.is_array()) {
    return result;
  }
  
  for (const auto &item : arr) {
    result.push_back(item);
  }
  
  return result;
}

/**
 * Parse map with flat style
 * Transform a map to a flat style map where dictionary keys are prefixed with length info.
 * Map keys are transformed from "key" to "#length#key" format.
 *
 * @param input the input
 * @return transformed json
 */
Darabonba::Json Utils::mapToFlatStyle(const Darabonba::Json &input) {
  if (input.is_null()) {
    return input;
  }
  
  json obj = json(input);
  
  // Handle array
  if (obj.is_array()) {
    json result = json::array();
    for (const auto &item : obj) {
      result.push_back(json(mapToFlatStyle(item)));
    }
    return result;
  }
  
  // Handle object/map - apply flat style to all keys
  if (obj.is_object()) {
    json result = json::object();
    
    for (auto it = obj.begin(); it != obj.end(); ++it) {
      const string &key = it.key();
      const json &value = it.value();
      
      // Transform key to flat style format: #length#key
      string flatKey = "#" + to_string(key.length()) + "#" + key;
      result[flatKey] = json(mapToFlatStyle(value));
    }
    
    return result;
  }
  
  // For primitive types, return as-is
  return obj;
}

/**
 * Transform input as map.
 */
json Utils::parseToMap(const Darabonba::Json &input) {
  if (input.is_null()) {
    return json();
  }
  
  return json(input);
}

/**
 * Get the authorization 
 * @param request request params
 * @param signatureAlgorithm the autograph method
 * @param payload the hashed request
 * @param accesskey the accesskey string
 * @param accessKeySecret the accessKeySecret string
 * @return authorization string
 */
string Utils::getAuthorization(const Darabonba::Http::Request &request, const string &signatureAlgorithm, 
                                const string &payload, const string &accesskey, const string &accessKeySecret) {
  string pathname = request.getPathname();
  if (pathname.empty()) {
    pathname = "/";
  }
  
  // URL encode pathname
  string canonicalURI = pathname;
  replace(canonicalURI.begin(), canonicalURI.end(), '+', ' ');
  canonicalURI = regex_replace(canonicalURI, regex("\\*"), "%2A");
  canonicalURI = regex_replace(canonicalURI, regex("%7E"), "~");
  
  string method = request.getMethod();
  
  // Get canonical query string
  auto query = request.getQuery();
  vector<string> sortedKeys;
  for (const auto &q : query) {
    sortedKeys.push_back(q.first);
  }
  sort(sortedKeys.begin(), sortedKeys.end());
  
  ostringstream canonicalQuery;
  bool first = true;
  for (const auto &key : sortedKeys) {
    if (!first) canonicalQuery << "&";
    first = false;
    canonicalQuery << key << "=";
    if (!query[key].empty()) {
      canonicalQuery << urlEncode(query[key]);
    }
  }
  
  // Get canonical headers
  auto headers = request.getHeaders();
  map<string, vector<string>> headerMap;
  for (const auto &h : headers) {
    string lowerKey = h.first;
    transform(lowerKey.begin(), lowerKey.end(), lowerKey.begin(), ::tolower);
    if (lowerKey.find("x-acs-") == 0 || lowerKey == "host" || lowerKey == "content-type") {
      headerMap[lowerKey].push_back(h.second);
    }
  }
  
  vector<string> signedHeaderKeys;
  ostringstream canonicalHeaders;
  for (auto &h : headerMap) {
    signedHeaderKeys.push_back(h.first);
    sort(h.second.begin(), h.second.end());
    canonicalHeaders << h.first << ":";
    for (size_t i = 0; i < h.second.size(); ++i) {
      if (i > 0) canonicalHeaders << ",";
      canonicalHeaders << h.second[i];
    }
    canonicalHeaders << "\n";
  }
  
  ostringstream signedHeaders;
  for (size_t i = 0; i < signedHeaderKeys.size(); ++i) {
    if (i > 0) signedHeaders << ";";
    signedHeaders << signedHeaderKeys[i];
  }
  
  // Build canonical request
  ostringstream canonicalRequest;
  canonicalRequest << method << "\n"
                   << canonicalURI << "\n"
                   << canonicalQuery.str() << "\n"
                   << canonicalHeaders.str() << "\n"
                   << signedHeaders.str() << "\n"
                   << payload;
  
  // Hash canonical request
  string canonicalRequestStr = canonicalRequest.str();
  Darabonba::Bytes requestBytes;
  requestBytes.assign(canonicalRequestStr.begin(), canonicalRequestStr.end());
  Darabonba::Bytes hashedRequest = hash(requestBytes, signatureAlgorithm);
  string hashedRequestHex = Darabonba::Encode::Encoder::hexEncode(hashedRequest);
  
  // Build string to sign
  string stringToSign = signatureAlgorithm + "\n" + hashedRequestHex;
  
  // Sign
  Darabonba::Bytes signature;
  if (signatureAlgorithm == "ACS3-HMAC-SHA256") {
    unsigned char hashData[SHA256_DIGEST_LENGTH];
    unsigned int hashLen;
    HMAC(EVP_sha256(), accessKeySecret.c_str(), static_cast<int>(accessKeySecret.length()),
         reinterpret_cast<const unsigned char*>(stringToSign.c_str()),
         static_cast<int>(stringToSign.length()), hashData, &hashLen);
    signature.assign(hashData, hashData + hashLen);
  } else if (signatureAlgorithm == "ACS3-RSA-SHA256") {
    // RSA signature - would need private key handling
    // For now, return empty
  }
  
  string signatureHex = Darabonba::Encode::Encoder::hexEncode(signature);
  
  // Build authorization header
  ostringstream auth;
  auth << signatureAlgorithm << " "
       << "Credential=" << accesskey << ","
       << "SignedHeaders=" << signedHeaders.str() << ","
       << "Signature=" << signatureHex;
  
  return auth.str();
}

static string getDefaultAgent() {
#ifdef _WIN32
  string os = "Windows";
#elif __APPLE__
  string os = "Darwin";
#elif __linux__
  string os = "Linux";
#else
  string os = "Unknown";
#endif

#ifdef __x86_64__
  string arch = "x86_64";
#elif __i386__
  string arch = "i386";
#elif __aarch64__
  string arch = "aarch64";
#elif __arm__
  string arch = "arm";
#else
  string arch = "unknown";
#endif

  return "AlibabaCloud (" + os + "; " + arch + ") C++/" + to_string(__cplusplus) + " Core/1.0.0-beta TeaDSL/2";
}

static string compilerToolchainVersion() {
#if defined(__clang__)
  return "clang-" + to_string(__clang_major__) + "." + to_string(__clang_minor__) + "." +
         to_string(__clang_patchlevel__);
#elif defined(__GNUC__)
  return "gcc-" + to_string(__GNUC__) + "." + to_string(__GNUC_MINOR__) + "." +
         to_string(__GNUC_PATCHLEVEL__);
#elif defined(_MSC_VER)
  return "msvc-" + to_string(_MSC_VER);
#else
  return "unknown";
#endif
}

string Utils::getUserAgent(const string &userAgent) {
  string defaultUA = getDefaultAgent();
  
  if (userAgent.empty()) {
    return defaultUA;
  }
  
  return defaultUA + " " + userAgent;
}

static bool isValidUserAgentText(const string &value);
static string percentByte(unsigned char value);
static bool isUserAgentFieldLiteralByte(unsigned char value);

static const char *const ACUA_PREFIX = "acua/0.5.0";
static const char *const ACUA_PHASE2_PREFIX = "acua/1.0.0";
static const char *const ACUC_PREFIX = "acuc/0.1";

static const map<string, string> &agentRules() {
  static const map<string, string> rules = {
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
  return rules;
}

static bool hasAgentValue(const char *value) {
  // UTF-8 encodings of the non-ASCII Unicode White_Space characters used by the CLI.
  static const string spaces[] = {
    "\xC2\x85", "\xC2\xA0", "\xE1\x9A\x80", "\xE2\x80\x80", "\xE2\x80\x81",
    "\xE2\x80\x82", "\xE2\x80\x83", "\xE2\x80\x84", "\xE2\x80\x85", "\xE2\x80\x86",
    "\xE2\x80\x87", "\xE2\x80\x88", "\xE2\x80\x89", "\xE2\x80\x8A", "\xE2\x80\xA8",
    "\xE2\x80\xA9", "\xE2\x80\xAF", "\xE2\x81\x9F", "\xE3\x80\x80",
  };
  if (value == nullptr) {
    return false;
  }
  while (*value != '\0') {
    if (std::strchr(" \t\n\v\f\r", *value) != nullptr) {
      ++value;
      continue;
    }
    const auto *space = std::find_if(std::begin(spaces), std::end(spaces),
        [value](const string &candidate) {
          return std::strncmp(value, candidate.c_str(), candidate.size()) == 0;
        });
    if (space == std::end(spaces)) {
      return true;
    }
    value += space->size();
  }
  return false;
}

static string detectedAgents() {
  set<string> codes;
  for (const auto &rule : agentRules()) {
    if (hasAgentValue(getenv(rule.first.c_str()))) {
      codes.insert(rule.second);
    }
  }
  if (codes.empty()) {
    return hasAgentValue(getenv("AGENT")) ? "g" : "u";
  }
  string out;
  for (const auto &code : codes) {
    if (!out.empty()) {
      out += ",";
    }
    out += code;
  }
  return out;
}

string Utils::credentialPath(const string &typeName, const string &providerName) {
  // Only an acquisition snapshot path is trusted. Provider names - from a
  // merged diagnostic header or a legacy model - are never encoded, because
  // reconstructing a chain from them reports steps that did not happen.
  (void)providerName;
  static const map<string, string> mapping = {
    {"access_key", "u,a"}, {"sts", "u,t"}, {"bearer", "u,b"}, {"id_token", "u,d"},
    {"ecs_ram_role", "i,f,t"}, {"instance", "i,f,t"}, {"instance_metadata", "i,f,t"},
    {"ram_role_arn", "u,r,t"}, {"oidc_role_arn", "u,w,t"}, {"rsa_key_pair", "u,q,a"},
    {"credentials_uri", "h,t"}, {"credential_uri", "h,t"},
    {"cloud_sso", "u,l,t"}, {"oauth", "u,v,t"},
  };
  if (typeName == "anonymous" || typeName == "none") {
    return "n";
  }
  auto it = mapping.find(typeName);
  if (it != mapping.end()) {
    return it->second;
  }
  return "u";
}

namespace {
bool isCredentialPath(const string &path) {
  if (path == "n" || path == "u") {
    return true;
  }
  if (path.empty() || path.back() == ',') {
    return false;
  }
  std::istringstream stream(path);
  string source;
  string token;
  if (!std::getline(stream, source, ',') || source.size() != 1 ||
      string("pejsciokhxmu").find(source) == string::npos || !std::getline(stream, token, ',')) {
    return false;
  }
  if (token == "o") {
    if (string("pecsxu").find(source) == string::npos || !std::getline(stream, token, ',')) {
      return false;
    }
  }
  const auto isType = [](const string &value) {
    return value == "oi" || (value.size() == 1 && string("atbdyz").find(value) != string::npos);
  };
  if (isType(token) && !std::getline(stream, token, ',')) {
    return true;
  }
  do {
    string output;
    if (!std::getline(stream, output, ',')) {
      return false;
    }
    if (token.size() != 1 ||
        !((string("fwrl").find(token) != string::npos && output == "t") ||
          (token == "v" && (output == "t" || output == "b")) ||
          (token == "q" && output == "a") ||
          (token == "g" && isType(output)))) {
      return false;
    }
  } while (std::getline(stream, token, ','));
  return true;
}
} // namespace

string Utils::credentialPathWithSnapshot(const string &typeName, const string &providerName,
    const string &snapshot) {
  if (typeName == "anonymous" || typeName == "none") {
    return "n";
  }
  if (isCredentialPath(snapshot)) {
    return snapshot;
  }
  (void)providerName;
  return credentialPath(typeName, "");
}

string Utils::applyUserAgentCredentialPath(const string &userAgent,
    const string &credentialType, const string &credentialPath) {
  size_t start = string::npos;
  size_t fieldsStart = string::npos;
  for (const char *prefix : {ACUA_PREFIX, ACUA_PHASE2_PREFIX}) {
    const string blockPrefix = string(" ") + prefix + " (";
    start = userAgent.find(blockPrefix);
    if (start != string::npos) {
      fieldsStart = start + blockPrefix.size();
      break;
    }
  }
  if (start == string::npos) {
    return userAgent;
  }
  size_t fieldsEnd = userAgent.find(')', fieldsStart);
  if (fieldsEnd == string::npos) {
    return userAgent;
  }
  string fields = userAgent.substr(fieldsStart, fieldsEnd - fieldsStart);
  size_t cpStart = fields.find("cp=");
  if (cpStart == string::npos) {
    return userAgent;
  }
  size_t valueStart = cpStart + 3;
  size_t valueEnd = fields.find(';', valueStart);
  if (valueEnd == string::npos) {
    valueEnd = fields.size();
  }
  fields.replace(valueStart, valueEnd - valueStart,
                 credentialPathWithSnapshot(credentialType, "", credentialPath));
  return userAgent.substr(0, fieldsStart) + fields + userAgent.substr(fieldsEnd);
}

string Utils::credentialTypeForAuthType(const map<string, string> &headers,
    const string &authType, const string &credentialType) {
  if (authType != "Anonymous") {
    return credentialType;
  }
  for (const auto &entry : headers) {
    if (entry.second.empty()) {
      continue;
    }
    string key = entry.first;
    transform(key.begin(), key.end(), key.begin(), ::tolower);
    if (key == "x-acs-zero-trust-idtoken") {
      return "id_token";
    }
    string value = entry.second;
    transform(value.begin(), value.end(), value.begin(), ::tolower);
    if (key == "authorization" && value.rfind("bearer ", 0) == 0) {
      return "bearer";
    }
  }
  return "anonymous";
}

map<string, string> Utils::officialUserAgentFields(const string &asyncCall,
    const string &credentialType, const string &providerName, const string &credentialPath) {
  map<string, string> fields;
  fields["l"] = "C++/" + compilerToolchainVersion();
#ifdef ALIBABACLOUD_OPENAPI_CORE_VERSION
  fields["d"] = "openapi-core@" ALIBABACLOUD_OPENAPI_CORE_VERSION;
#else
  fields["d"] = "openapi-core@u";
#endif
  fields["sg"] = "2";
  fields["a"] = detectedAgents();
  // The C++ client is synchronous, so the DSL sentinel resolves to a sync entry.
  fields["ac"] = asyncCall == "a" ? "n" : (asyncCall.empty() ? "u" : asyncCall);
  fields["cp"] = credentialPathWithSnapshot(credentialType, providerName, credentialPath);
  return fields;
}

string Utils::getUserAgentValue(const string &userAgent, bool disableSdkUserAgentInsights,
    const string &asyncCall, const string &credentialType, const string &providerName,
    const string &credentialPath) {
  if (disableSdkUserAgentInsights) {
    return getUserAgent(userAgent);
  }
  return buildUserAgent(userAgent, false, ACUA_PREFIX,
    officialUserAgentFields(asyncCall, credentialType, providerName, credentialPath));
}

string Utils::getUserAgentValueWithMetadata(const string &userAgent, bool disableSdkUserAgentInsights,
    const string &asyncCall, const string &credentialType, const string &credentialPath,
    const string &endpointSource, const string &productVersion) {
  if (disableSdkUserAgentInsights) {
    return getUserAgent(userAgent);
  }
  map<string, string> officialFields = officialUserAgentFields(
    asyncCall, credentialType, "", credentialPath);
  officialFields["ep"] = endpointSource.empty() ? "u" : endpointSource;
  if (!productVersion.empty()) {
    officialFields["pv"] = productVersion;
  }
  return buildUserAgent(userAgent, disableSdkUserAgentInsights, ACUA_PHASE2_PREFIX, officialFields);
}

string Utils::buildUserAgent(const string &userAgent, bool disableSdkUserAgentInsights,
    const string &prefix, const map<string, string> &officialFields) {
  if (disableSdkUserAgentInsights) {
    return getUserAgent(userAgent);
  }
  string result = getDefaultAgent();
  const string fields = formatUserAgentFields(officialFields);
  if (!fields.empty()) {
    result += string(" ") + prefix + " (" + fields + ")";
  }
  if (!userAgent.empty() && isValidUserAgentText(userAgent)) {
    result += string(" ") + ACUC_PREFIX + " (" + encodeUserAgentCaller(userAgent) + ")";
  }
  return result;
}

void Utils::applyUserAgent(map<string, string> &headers, const string &clientUserAgentValue,
    const string &configuredUserAgent, bool disableSdkUserAgentInsights,
    const string &asyncCall, const string &credentialType, const string &credentialPath) {
  applyUserAgentWithMetadata(headers, clientUserAgentValue, configuredUserAgent,
    disableSdkUserAgentInsights, asyncCall, credentialType, credentialPath, "", "");
}

void Utils::applyUserAgentEndpointSource(map<string, string> &headers, const string &endpointSource) {
  if (endpointSource != "p" && endpointSource != "l" && endpointSource != "s" && endpointSource != "u") {
    return;
  }
  const string blockPrefix = string(" ") + ACUA_PHASE2_PREFIX + " (";
  for (auto &entry : headers) {
    string key = entry.first;
    transform(key.begin(), key.end(), key.begin(), ::tolower);
    if (key != "user-agent") {
      continue;
    }
    const size_t blockStart = entry.second.find(blockPrefix);
    if (blockStart == string::npos) {
      continue;
    }
    const size_t fieldsStart = blockStart + blockPrefix.size();
    const size_t fieldsEnd = entry.second.find(')', fieldsStart);
    if (fieldsEnd == string::npos) {
      continue;
    }
    string fields = entry.second.substr(fieldsStart, fieldsEnd - fieldsStart);
    size_t epStart = fields.find("ep=");
    if (epStart != string::npos && (epStart == 0 || fields[epStart - 1] == ';')) {
      const size_t valueStart = epStart + 3;
      size_t valueEnd = fields.find(';', valueStart);
      if (valueEnd == string::npos) {
        valueEnd = fields.size();
      }
      fields.replace(valueStart, valueEnd - valueStart, endpointSource);
      entry.second = entry.second.substr(0, fieldsStart) + fields + entry.second.substr(fieldsEnd);
    }
  }
}

void Utils::applyUserAgentWithMetadata(map<string, string> &headers, const string &clientUserAgentValue,
    const string &configuredUserAgent, bool disableSdkUserAgentInsights,
    const string &asyncCall, const string &credentialType, const string &credentialPath,
    const string &endpointSource, const string &productVersion) {
  // x-acs-credentials-provider is a caller-visible diagnostic header. It is
  // never read back: only the signing snapshot path selects cp.
  const string providerName;
  bool hasCaller = false;
  string caller;
  for (auto it = headers.begin(); it != headers.end();) {
    string key = it->first;
    transform(key.begin(), key.end(), key.begin(), ::tolower);
    if (key == "user-agent") {
      if (!it->second.empty() && it->second != clientUserAgentValue) {
        hasCaller = true;
        caller = it->second;
      }
      it = headers.erase(it);
    } else {
      ++it;
    }
  }
  if (disableSdkUserAgentInsights) {
    headers["user-agent"] = hasCaller ? caller : clientUserAgentValue;
    return;
  }
  const string effective = hasCaller && isValidUserAgentText(caller) ? caller : configuredUserAgent;
  if (endpointSource.empty() && productVersion.empty()) {
    headers["user-agent"] = getUserAgentValue(effective, false, asyncCall, credentialType, providerName, credentialPath);
    return;
  }
  headers["user-agent"] = getUserAgentValueWithMetadata(effective, false, asyncCall,
    credentialType, credentialPath, endpointSource, productVersion);
}

/**
 * Official keys whose values are comma separated lists; the commas are
 * structural and stay literal while each element is encoded as text.
 */
static bool isUserAgentListField(const string &key) {
  return key == "a" || key == "f" || key == "cp";
}

/**
 * Official keys whose values are single enum codes; unrepresentable text is
 * reported as the unknown code "u".
 */
static bool isUserAgentEnumField(const string &key) {
  return key == "sg" || key == "cs" || key == "cm" || key == "ac" || key == "ep";
}

/**
 * Report whether text can be written into a User-Agent segment: it must be
 * valid UTF-8 (no overlong forms, surrogates or out-of-range code points) and
 * must not contain Unicode control characters.
 */
static bool isValidUserAgentText(const string &value) {
  size_t i = 0;
  const size_t size = value.size();
  while (i < size) {
    const unsigned char current = static_cast<unsigned char>(value[i]);
    unsigned int codePoint = 0;
    size_t length = 0;
    if (current < 0x80) {
      codePoint = current;
      length = 1;
    } else if ((current & 0xe0) == 0xc0) {
      codePoint = current & 0x1f;
      length = 2;
    } else if ((current & 0xf0) == 0xe0) {
      codePoint = current & 0x0f;
      length = 3;
    } else if ((current & 0xf8) == 0xf0) {
      codePoint = current & 0x07;
      length = 4;
    } else {
      return false;
    }
    if (i + length > size) {
      return false;
    }
    for (size_t offset = 1; offset < length; ++offset) {
      const unsigned char next = static_cast<unsigned char>(value[i + offset]);
      if ((next & 0xc0) != 0x80) {
        return false;
      }
      codePoint = (codePoint << 6) | (next & 0x3f);
    }
    if ((length == 2 && codePoint < 0x80) || (length == 3 && codePoint < 0x800) ||
        (length == 4 && codePoint < 0x10000)) {
      return false;
    }
    if (codePoint > 0x10ffff || (codePoint >= 0xd800 && codePoint <= 0xdfff)) {
      return false;
    }
    if (codePoint <= 0x1f || (codePoint >= 0x7f && codePoint <= 0x9f)) {
      return false;
    }
    i += length;
  }
  return true;
}

/**
 * Encode one official field by type. List fields keep their structural commas
 * and encode every element as text. Returns false when the text cannot be
 * reported so the caller can apply the field convention.
 */
static bool encodeUserAgentOfficialValue(const string &key, const string &value, string &out) {
  if (isUserAgentListField(key)) {
    vector<string> parts;
    size_t start = 0;
    while (true) {
      const size_t comma = value.find(',', start);
      const string part = comma == string::npos ? value.substr(start) : value.substr(start, comma - start);
      if (!isValidUserAgentText(part)) {
        return false;
      }
      parts.push_back(part);
      if (comma == string::npos) {
        break;
      }
      start = comma + 1;
    }
    out.clear();
    for (size_t index = 0; index < parts.size(); ++index) {
      if (index > 0) {
        out += ",";
      }
      for (size_t i = 0; i < parts[index].size(); ++i) {
        const unsigned char current = static_cast<unsigned char>(parts[index][i]);
        if (isUserAgentFieldLiteralByte(current)) {
          out += static_cast<char>(current);
        } else {
          out += percentByte(current);
        }
      }
    }
    return true;
  }
  if (!isValidUserAgentText(value)) {
    return false;
  }
  out.clear();
  for (size_t i = 0; i < value.size(); ++i) {
    const unsigned char current = static_cast<unsigned char>(value[i]);
    if (isUserAgentFieldLiteralByte(current)) {
      out += static_cast<char>(current);
    } else {
      out += percentByte(current);
    }
  }
  return true;
}

static string percentByte(unsigned char value) {
  static const char hexDigits[] = "0123456789ABCDEF";
  string result = "%";
  result += hexDigits[value >> 4];
  result += hexDigits[value & 0x0f];
  return result;
}

static bool isUserAgentFieldLiteralByte(unsigned char value) {
  if ((value >= 'a' && value <= 'z') || (value >= 'A' && value <= 'Z') ||
      (value >= '0' && value <= '9')) {
    return true;
  }
  static const string extra = "._~:/+@-";
  return extra.find(static_cast<char>(value)) != string::npos;
}

string Utils::encodeUserAgentCaller(const string &value) {
  string result;
  size_t i = 0;
  const size_t size = value.size();
  while (i < size) {
    const unsigned char current = static_cast<unsigned char>(value[i]);
    switch (current) {
      case '%':
        result += "%25";
        ++i;
        continue;
      case '(':
        result += "%28";
        ++i;
        continue;
      case ')':
        result += "%29";
        ++i;
        continue;
      case '\\':
        result += "%5C";
        ++i;
        continue;
      default:
        break;
    }
    if (current >= 0x20 && current <= 0x7e) {
      result += static_cast<char>(current);
      ++i;
      continue;
    }
    if (current < 0x80) {
      result += percentByte(current);
      ++i;
      continue;
    }
    size_t length = 0;
    if ((current & 0xe0) == 0xc0) {
      length = 2;
    } else if ((current & 0xf0) == 0xe0) {
      length = 3;
    } else if ((current & 0xf8) == 0xf0) {
      length = 4;
    }
    bool valid = length > 0 && i + length <= size;
    for (size_t offset = 1; valid && offset < length; ++offset) {
      valid = (static_cast<unsigned char>(value[i + offset]) & 0xc0) == 0x80;
    }
    if (!valid) {
      result += percentByte(current);
      ++i;
      continue;
    }
    for (size_t offset = 0; offset < length; ++offset) {
      result += percentByte(static_cast<unsigned char>(value[i + offset]));
    }
    i += length;
  }
  return result;
}

string Utils::formatUserAgentFields(const map<string, string> &fields) {
  vector<string> keys;
  for (const auto &item : fields) {
    if (!item.first.empty() && !item.second.empty()) {
      keys.push_back(item.first);
    }
  }
  sort(keys.begin(), keys.end());
  string result;
  for (const auto &key : keys) {
    string encoded;
    if (!encodeUserAgentOfficialValue(key, fields.at(key), encoded)) {
      if (isUserAgentEnumField(key)) {
        encoded = "u";
      } else {
        continue;
      }
    }
    if (!result.empty()) {
      result += ";";
    }
    result += key + "=" + encoded;
  }
  return result;
}

/**
 * Get endpoint according to productId, regionId, endpointType, network and suffix
 * @return endpoint
 */
string Utils::getEndpointRules(const string &product, const string &regionId, const string &endpointType, const string &network, const string &suffix) {
  string result;
  
  if (endpointType == "regional") {
    if (regionId.empty()) {
      throw runtime_error("RegionId is empty, please set a valid RegionId");
    }
    result = "<product><suffix><network>." + regionId + ".aliyuncs.com";
  } else {
    result = "<product><suffix><network>.aliyuncs.com";
  }
  
  // Replace product
  string lowerProduct = product;
  transform(lowerProduct.begin(), lowerProduct.end(), lowerProduct.begin(), ::tolower);
  size_t pos = result.find("<product>");
  if (pos != string::npos) {
    result.replace(pos, 9, lowerProduct);
  }
  
  // Replace network
  string networkStr = (network.empty() || network == "public") ? "" : "-" + network;
  pos = result.find("<network>");
  if (pos != string::npos) {
    result.replace(pos, 9, networkStr);
  }
  
  // Replace suffix
  string suffixStr = suffix.empty() ? "" : "-" + suffix;
  pos = result.find("<suffix>");
  if (pos != string::npos) {
    result.replace(pos, 8, suffixStr);
  }
  
  return result;
}

void Utils::applyUserAgentForAuthTypeWithSnapshot(map<string, string> &headers,
    const string &userAgent, bool disableSdkUserAgentInsights, const string &asyncCall,
    const string &authType, const string &credentialType, const string &credentialPath) {
  applyUserAgentForAuthTypeWithSnapshotAndMetadata(headers, userAgent,
    disableSdkUserAgentInsights, asyncCall, authType, credentialType, credentialPath, "", "");
}

void Utils::applyUserAgentForAuthTypeWithSnapshotAndMetadata(map<string, string> &headers,
    const string &userAgent, bool disableSdkUserAgentInsights, const string &asyncCall,
    const string &authType, const string &credentialType, const string &credentialPath,
    const string &endpointSource, const string &productVersion) {
  const string legacy = disableSdkUserAgentInsights ? getUserAgent(userAgent) : "";
  applyUserAgentWithMetadata(headers, legacy, userAgent, disableSdkUserAgentInsights, asyncCall,
    credentialTypeForAuthType(headers, authType, credentialType),
    authType == "Anonymous" ? "" : credentialPath, endpointSource, productVersion);
}

string Utils::getUserAgentValueWithSnapshot(const string &userAgent, bool disableSdkUserAgentInsights,
    const string &asyncCall, const string &credentialType, const string &credentialPath) {
  return getUserAgentValue(userAgent, disableSdkUserAgentInsights, asyncCall, credentialType, "", credentialPath);
}

} // namespace Utils
} // namespace OpenApi

} // namespace AlibabaCloud
