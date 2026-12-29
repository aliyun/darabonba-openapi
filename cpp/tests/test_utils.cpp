#include <gtest/gtest.h>
#include <alibabacloud/Utils.hpp>
#include <alibabacloud/Openapi.hpp>
#include <alibabacloud/utils/models/Config.hpp>
#include <alibabacloud/utils/models/OpenApiRequest.hpp>
#include <alibabacloud/utils/models/Params.hpp>
#include <alibabacloud/gateway/POP.hpp>
#include <alibabacloud/OpenapiException.hpp>
#include <alibabacloud/credentials/Client.hpp>
#if defined(__has_include)
#if __has_include(<alibabacloud/credentials/CredentialPath.hpp>)
#include <alibabacloud/credentials/CredentialPath.hpp>
#define OPENAPI_TEST_HAS_CREDENTIAL_PATH 1
#endif
#endif
#include <alibabacloud/credentials/Model.hpp>
#include <alibabacloud/credentials/provider/AccessKeyProvider.hpp>
#include <alibabacloud/credentials/provider/OIDCRoleArnProvider.hpp>
#include <alibabacloud/credentials/provider/Provider.hpp>
#include <alibabacloud/credentials/provider/RamRoleArnProvider.hpp>
#include <alibabacloud/credentials/provider/RefreshableProvider.hpp>
#include <alibabacloud/credentials/provider/StsProvider.hpp>
#include <darabonba/http/Request.hpp>
#include <darabonba/encode/Encoder.hpp>
#include <darabonba/Stream.hpp>
#include <darabonba/Model.hpp>
#include <alibabacloud/exceptions/ClientException.hpp>
#include <string>
#include <map>
#include <utility>
#include <vector>
#include <cstdlib>
#ifndef _WIN32
#include <arpa/inet.h>
#include <netinet/in.h>
#include <sys/socket.h>
#include <unistd.h>
#include <atomic>
#include <cctype>
#include <chrono>
#include <condition_variable>
#include <mutex>
#include <thread>
#endif

namespace AlibabaCloud {
namespace OpenApi {
namespace Utils {

class UserAgentTestAccess : public Utils {
public:
  using Utils::applyUserAgent;
  using Utils::applyUserAgentCredentialPath;
  using Utils::applyUserAgentEndpointSource;
  using Utils::applyUserAgentForAuthTypeWithSnapshot;
  using Utils::applyUserAgentForAuthTypeWithSnapshotAndMetadata;
  using Utils::applyUserAgentWithMetadata;
  using Utils::credentialPath;
  using Utils::credentialPathWithSnapshot;
  using Utils::credentialTypeForAuthType;
  using Utils::formatUserAgentFields;
  using Utils::getUserAgentValue;
  using Utils::getUserAgentValueWithMetadata;
  using Utils::officialUserAgentFields;

  static pair<string, string> clientMetadata(const Client &client) {
    return client.userAgentMetadata();
  }

  static pair<string, string> localRuleMetadata(Client &client) {
    client._endpoint = "";
    client._endpointRule = "central";
    client._attributeMap.setKey({{"endpointSource", "u"}});
    return client.userAgentMetadata();
  }

  static pair<string, string> productIdMetadata(Client &client) {
    client._endpoint = "";
    client._endpointRule = "";
    client._endpointMap.clear();
    client._productId = "test";
    client._attributeMap.setKey({{"endpointSource", "u"}});
    return client.userAgentMetadata();
  }

  static void setProductId(Client &client, const string &productId) {
    client._productId = productId;
  }

  static void applyClientSource(AlibabaCloud::Gateway::Models::InterceptorContextRequest &request,
      const string &expected, const string &source) {
    Client::applyUserAgentEndpointSource(request, expected, source);
  }
};

} // namespace Utils
} // namespace OpenApi
} // namespace AlibabaCloud

using namespace std;
using namespace AlibabaCloud::OpenApi::Utils;
using json = nlohmann::json;

namespace {

struct DownloadResponseModel {
  shared_ptr<Darabonba::IStream> body_;
  friend void from_json(const Darabonba::Json &j, DownloadResponseModel &obj) {
    DARABONBA_FROM_JSON(body, body_);
  }
  shared_ptr<Darabonba::IStream> getBody() const { return body_; }
};

} // namespace

TEST(UserAgentValueTest, OfficialFieldsCarryRealVersionAndEscapeCaller) {
  const string block = " acua/0.5.0 (" + UserAgentTestAccess::formatUserAgentFields(UserAgentTestAccess::officialUserAgentFields()) + ")";
  const map<string, string> fields = UserAgentTestAccess::officialUserAgentFields();
  EXPECT_EQ("openapi-core@" EXPECTED_CORE_VERSION, fields.at("d"));
  EXPECT_EQ(string::npos, fields.at("d").find("@v"));
  EXPECT_EQ(0u, fields.at("l").find("C++/"));
  EXPECT_NE(string::npos, fields.at("l").find_first_of("0123456789"));
  EXPECT_NE(string("C++"), fields.at("l"));
  EXPECT_NE(string::npos, UserAgentTestAccess::getUserAgentValue("", false).find("d=openapi-core@" EXPECTED_CORE_VERSION));
  EXPECT_EQ(Utils::getUserAgent("") + block, UserAgentTestAccess::getUserAgentValue("", false));
  EXPECT_EQ(Utils::getUserAgent(""), UserAgentTestAccess::getUserAgentValue("", true));
  // Caller content is escaped in acuc: only % ( ) and backslash are encoded.
  EXPECT_EQ(Utils::getUserAgent("") + block + " acuc/0.1 (team/blue %28test%29;a=d)",
            UserAgentTestAccess::getUserAgentValue("team/blue (test);a=d", false));
  EXPECT_EQ(Utils::getUserAgent("") + block + " acuc/0.1 (example)",
            UserAgentTestAccess::getUserAgentValue("example", false));
  const map<string, string> callerVectors = {
      {"100%", "100%25"},
      {"a\\b", "a%5Cb"},
      {"two  spaces", "two  spaces"},
      {"a+b/c=d", "a+b/c=d"},
      {"CLI/3 (a(b)c)\\", "CLI/3 %28a%28b%29c%29%5C"},
      {"\xe8\xae\xa1\xe5\x88\x92/1", "%E8%AE%A1%E5%88%92/1"},
  };
  for (const auto &item : callerVectors) {
    EXPECT_EQ(Utils::getUserAgent("") + block + " acuc/0.1 (" + item.second + ")",
              UserAgentTestAccess::getUserAgentValue(item.first, false)) << item.first;
  }
  // Encoding happens once from the original characters.
  EXPECT_EQ(Utils::getUserAgent("") + block + " acuc/0.1 (a%2528b%2529)",
            UserAgentTestAccess::getUserAgentValue("a%28b%29", false));
  // Disabled insights keeps the caller string verbatim after the legacy prefix.
  const string sample = "CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (two  words)";
  EXPECT_EQ(Utils::getUserAgent(sample), UserAgentTestAccess::getUserAgentValue(sample, true));
  const string disabled = UserAgentTestAccess::getUserAgentValue(sample, true);
  EXPECT_TRUE(disabled.rfind(sample) == disabled.size() - sample.size());
}

TEST(UserAgentValueTest, EndpointSourceUpdateKeepsOtherFieldsAndRecognizesLocalRules) {
  map<string, string> headers = {
    {"User-Agent", "caller acua/1.0.0 (ep=p;pv=1.2.3)"},
    {"x-unrelated", "unchanged"}
  };
  UserAgentTestAccess::applyUserAgentEndpointSource(headers, "l");
  EXPECT_EQ("caller acua/1.0.0 (ep=l;pv=1.2.3)", headers["User-Agent"]);
  EXPECT_EQ("unchanged", headers["x-unrelated"]);
  UserAgentTestAccess::applyUserAgentEndpointSource(headers, "invalid");
  EXPECT_EQ("caller acua/1.0.0 (ep=l;pv=1.2.3)", headers["User-Agent"]);

  AlibabaCloud::OpenApi::Utils::Models::Config config;
  config.setEndpoint("configured.invalid");
  AlibabaCloud::OpenApi::Client client(config);
  EXPECT_EQ("l", UserAgentTestAccess::localRuleMetadata(client).first);
  EXPECT_EQ("l", UserAgentTestAccess::productIdMetadata(client).first);

  AlibabaCloud::Gateway::Models::InterceptorContextRequest request(json({}));
  UserAgentTestAccess::applyClientSource(request, "", "u");
  request.setHeaders({{"user-agent", "actual"}});
  UserAgentTestAccess::applyClientSource(request, "expected", "u");
}

TEST(UserAgentValueTest, Phase2MetadataUsesNewBlockWithoutInventingFeatures) {
  const string value = UserAgentTestAccess::getUserAgentValueWithMetadata(
      "caller", false, "n", "anonymous", "", "l", "1.2.3");
  EXPECT_NE(string::npos, value.find(" acua/1.0.0 (")) << value;
  EXPECT_EQ(string::npos, value.find(" acua/0.5.0 (")) << value;
  EXPECT_NE(string::npos, value.find(";ep=l;")) << value;
  EXPECT_NE(string::npos, value.find(";pv=1.2.3;")) << value;
  EXPECT_EQ(string::npos, value.find("f=")) << value;
  EXPECT_NE(string::npos, value.find(" acuc/0.1 (caller)")) << value;

  const string unversioned = UserAgentTestAccess::getUserAgentValueWithMetadata(
      "", false, "n", "anonymous", "", "", "");
  EXPECT_NE(string::npos, unversioned.find(";ep=u;")) << unversioned;
  EXPECT_EQ(string::npos, unversioned.find("pv=")) << unversioned;
  EXPECT_EQ(Utils::getUserAgent("caller"), UserAgentTestAccess::getUserAgentValueWithMetadata(
      "caller", true, "n", "anonymous", "", "p", "n"));
  EXPECT_EQ("ep=u", UserAgentTestAccess::formatUserAgentFields({{"ep", "p\n"}}));
}

TEST(UserAgentValueTest, OfficialFieldFormatting) {
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"l", ""}}));
  EXPECT_EQ("a=x;l=Go/1.23;sg=2",
            UserAgentTestAccess::formatUserAgentFields({{"sg", "2"}, {"l", "Go/1.23"}, {"a", "x"}}));
  EXPECT_EQ("x=x%3By", UserAgentTestAccess::formatUserAgentFields({{"x", "x;y"}}));
  EXPECT_EQ("x=x%253By", UserAgentTestAccess::formatUserAgentFields({{"x", "x%3By"}}));
  EXPECT_EQ("x=x%3Dy", UserAgentTestAccess::formatUserAgentFields({{"x", "x=y"}}));
  EXPECT_EQ("x=a%20b", UserAgentTestAccess::formatUserAgentFields({{"x", "a b"}}));
  EXPECT_EQ("x=A-Z_0.9~:/+@-", UserAgentTestAccess::formatUserAgentFields({{"x", "A-Z_0.9~:/+@-"}}));
  EXPECT_EQ("g=x%3By", UserAgentTestAccess::formatUserAgentFields({{"g", "x;y"}}));
}

TEST(UserAgentValueTest, ListFieldsKeepStructuralCommas) {
  EXPECT_EQ("a=b,c", UserAgentTestAccess::formatUserAgentFields({{"a", "b,c"}}));
  EXPECT_EQ("a=c,b", UserAgentTestAccess::formatUserAgentFields({{"a", "c,b"}}));
  EXPECT_EQ("f=p,q", UserAgentTestAccess::formatUserAgentFields({{"f", "p,q"}}));
  EXPECT_EQ("cp=c,a,r,t,r,t", UserAgentTestAccess::formatUserAgentFields({{"cp", "c,a,r,t,r,t"}}));
  EXPECT_EQ("cp=x,y,x", UserAgentTestAccess::formatUserAgentFields({{"cp", "x,y,x"}}));
  EXPECT_EQ("a=b%252Cc,d", UserAgentTestAccess::formatUserAgentFields({{"a", "b%2Cc,d"}}));
  EXPECT_EQ("a=b%20c,d%3Be", UserAgentTestAccess::formatUserAgentFields({{"a", "b c,d;e"}}));
}

TEST(UserAgentValueTest, OfficialTextEncodingAndInvalidValues) {
  EXPECT_EQ("l=%E8%AE%A1%E5%88%92/1",
            UserAgentTestAccess::formatUserAgentFields({{"l", "\xe8\xae\xa1\xe5\x88\x92/1"}}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"l", "Go\t1"}}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"a", "b\tc"}}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"cp", "c,a\t"}}));
  EXPECT_EQ("l=%C3%A9", UserAgentTestAccess::formatUserAgentFields({{"l", "\xc3\xa9"}}));
  EXPECT_EQ("l=%F0%9F%98%80",
            UserAgentTestAccess::formatUserAgentFields({{"l", "\xf0\x9f\x98\x80"}}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"s", "\xed\xa0\x80"}}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"s", "bad\xff"}}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"s", "\xc0\x80"}}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"s", "\xe8\xae"}}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"s", "\xe8\xae" "A"}}));
  EXPECT_EQ("", UserAgentTestAccess::formatUserAgentFields({{"s", "\xe8" "A"}}));
  EXPECT_EQ("sg=u", UserAgentTestAccess::formatUserAgentFields({{"sg", "2\t"}}));
  EXPECT_EQ("cs=u", UserAgentTestAccess::formatUserAgentFields({{"cs", "Cloud\tSSO"}}));
  EXPECT_EQ("cm=u", UserAgentTestAccess::formatUserAgentFields({{"cm", "1\n"}}));
  EXPECT_EQ("ac=u", UserAgentTestAccess::formatUserAgentFields({{"ac", "1\x7f"}}));
}

TEST(UserAgentValueTest, InvalidCallerTextIsDiscarded) {
  const string block = " acua/0.5.0 (" + UserAgentTestAccess::formatUserAgentFields(UserAgentTestAccess::officialUserAgentFields()) + ")";
  for (const string caller : {"a\tb", "a\nb", "broken\xff" "agent"}) {
    EXPECT_EQ(Utils::getUserAgent("") + block, UserAgentTestAccess::getUserAgentValue(caller, false)) << caller;
  }
  EXPECT_EQ(Utils::getUserAgent("") + block + " acuc/0.1 (caf%C3%A9)",
            UserAgentTestAccess::getUserAgentValue("caf\xc3\xa9", false));
  EXPECT_EQ(Utils::getUserAgent("") + block + " acuc/0.1 (smile%F0%9F%98%80)",
            UserAgentTestAccess::getUserAgentValue("smile\xf0\x9f\x98\x80", false));
}

TEST(UserAgentValueTest, AnonymousCredentialTypeAndZeroTrustTokens) {
  const map<string, string> empty;
  EXPECT_EQ("access_key", UserAgentTestAccess::credentialTypeForAuthType(empty, "AK", "access_key"));
  EXPECT_EQ("anonymous", UserAgentTestAccess::credentialTypeForAuthType(empty, "Anonymous", "access_key"));
  EXPECT_EQ("anonymous", UserAgentTestAccess::credentialTypeForAuthType({{"Authorization", "Basic abc"}}, "Anonymous", ""));
  EXPECT_EQ("bearer", UserAgentTestAccess::credentialTypeForAuthType({{"Authorization", "Bearer token"}}, "Anonymous", ""));
  EXPECT_EQ("id_token", UserAgentTestAccess::credentialTypeForAuthType({{"x-acs-zero-trust-idtoken", "id"}}, "Anonymous", ""));
  EXPECT_EQ("u,d", UserAgentTestAccess::credentialPath("id_token", ""));
}

TEST(UserAgentValueTest, CredentialPathDegradesToActualTypeWithoutSnapshot) {
  // Provider names are never encoded: without a signing snapshot the same auth
  // type always reports the same path, even for chained providers.
  EXPECT_EQ("u,a", UserAgentTestAccess::credentialPath("access_key", "cli_profile/static_ak"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "env/static_sts"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "ecs_ram_role"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "env/oidc_role_arn"));
  EXPECT_EQ("u,t",
            UserAgentTestAccess::credentialPath("sts", "cli_profile/static_ak/ram_role_arn/ram_role_arn"));
  EXPECT_EQ("u,a", UserAgentTestAccess::credentialPath("access_key", "static_ak"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", ""));
  EXPECT_EQ("n", UserAgentTestAccess::credentialPath("anonymous", ""));
  EXPECT_EQ("u", UserAgentTestAccess::credentialPath("", ""));
  EXPECT_EQ("u,b", UserAgentTestAccess::credentialPath("bearer", "system/bearer"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "instance/ram_role_arn"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "instance_metadata/ecs_ram_role"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "oidc/ram_role_arn"));
  EXPECT_EQ("u", UserAgentTestAccess::credentialPath("", "oidc_role_arn/env"));
  EXPECT_EQ("u,q,a", UserAgentTestAccess::credentialPath("rsa_key_pair", "external/rsa_key_pair"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "external"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "uri"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "uri/external"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "env/cloud_sso"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "env/oauth"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "custom"));
  EXPECT_EQ("u,a", UserAgentTestAccess::credentialPath("access_key", ""));
  EXPECT_EQ("u,b", UserAgentTestAccess::credentialPath("bearer", ""));
  EXPECT_EQ("u,r,t", UserAgentTestAccess::credentialPath("ram_role_arn", ""));
  EXPECT_EQ("u,w,t", UserAgentTestAccess::credentialPath("oidc_role_arn", ""));
  EXPECT_EQ("u,q,a", UserAgentTestAccess::credentialPath("rsa_key_pair", ""));
  EXPECT_EQ("i,f,t", UserAgentTestAccess::credentialPath("instance", ""));
  EXPECT_EQ("u,l,t", UserAgentTestAccess::credentialPath("cloud_sso", ""));
  EXPECT_EQ("u,v,t", UserAgentTestAccess::credentialPath("oauth", ""));
  EXPECT_EQ("h,t", UserAgentTestAccess::credentialPath("credentials_uri", ""));
  EXPECT_EQ("h,t", UserAgentTestAccess::credentialPath("credential_uri", ""));
  EXPECT_EQ("n", UserAgentTestAccess::credentialPath("none", ""));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPath("sts", "unknown_provider"));
}

TEST(UserAgentValueTest, CredentialPathValidatesTheWireGrammar) {
  for (const auto *path : {"p", "p,,t", "p,t,", "x,foo,t", "c,t,r,a", "p,t;sg=1", "p,t\n"}) {
    EXPECT_EQ("u,t", UserAgentTestAccess::credentialPathWithSnapshot("sts", "", path)) << path;
  }
  for (const auto *path : {"c,t,r,t,r,t", "e,o,w,t", "c,o,oi", "x,a", "k,q,a", "p,v,b", "u,g,t"}) {
    EXPECT_EQ(path, UserAgentTestAccess::credentialPathWithSnapshot("sts", "", path));
  }
}

TEST(UserAgentValueTest, OfficialFieldsReportAsyncCallAndCredentialPath) {
  const map<string, string> fields = UserAgentTestAccess::officialUserAgentFields("n", "sts", "static_sts");
  EXPECT_EQ("n", fields.at("ac"));
  EXPECT_EQ("u,t", fields.at("cp"));
  EXPECT_EQ("e,a,r,t", UserAgentTestAccess::officialUserAgentFields("n", "sts", "env/ram_role_arn", "e,a,r,t").at("cp"));
  EXPECT_EQ("y", UserAgentTestAccess::officialUserAgentFields("y").at("ac"));
  EXPECT_EQ("n", UserAgentTestAccess::officialUserAgentFields("n", "anonymous", "").at("cp"));
  EXPECT_NE(string::npos, UserAgentTestAccess::getUserAgentValue("", false, "y", "sts", "").find("ac=y"));
}

TEST(UserAgentValueTest, AsyncCallSentinelResolvesToSyncEntry) {
  EXPECT_EQ("n", UserAgentTestAccess::officialUserAgentFields("a").at("ac"));
  EXPECT_EQ("n", UserAgentTestAccess::officialUserAgentFields("n").at("ac"));
  EXPECT_EQ("y", UserAgentTestAccess::officialUserAgentFields("y").at("ac"));
  EXPECT_EQ("u", UserAgentTestAccess::officialUserAgentFields("").at("ac"));
}

// The cp field prefers the path captured in the signing snapshot and degrades
// to the actual credential type when that snapshot is empty.
TEST(UserAgentValueTest, SnapshotPathWinsAndEmptySnapshotDegradesToType) {
  EXPECT_EQ("e,a,r,t", UserAgentTestAccess::credentialPathWithSnapshot("sts", "env/ram_role_arn", "e,a,r,t"));
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPathWithSnapshot("sts", "env/ram_role_arn", "  e,a,r,t \t"));
  EXPECT_EQ("e,t,r,t", UserAgentTestAccess::credentialPathWithSnapshot("sts", "env/ram_role_arn", "e,t,r,t"));
  EXPECT_EQ("e,w,t", UserAgentTestAccess::credentialPathWithSnapshot("sts", "env/oidc_role_arn", "e,w,t"));
  // Empty snapshots never reconstruct a chain from the provider name.
  EXPECT_EQ("u,t", UserAgentTestAccess::credentialPathWithSnapshot("sts", "env/ram_role_arn/ram_role_arn", ""));
  EXPECT_EQ("u,a", UserAgentTestAccess::credentialPathWithSnapshot("access_key", "static_ak", ""));
  // Anonymous requests never expose credential material.
  EXPECT_EQ("n", UserAgentTestAccess::credentialPathWithSnapshot("anonymous", "static_ak", "e,a,r,t"));
  EXPECT_EQ("n", UserAgentTestAccess::officialUserAgentFields("n", "anonymous", "static_ak", "e,a").at("cp"));
  EXPECT_EQ("e,t,r,t", UserAgentTestAccess::officialUserAgentFields("n", "sts", "env/ram_role_arn", "e,t,r,t").at("cp"));
  EXPECT_NE(string::npos, UserAgentTestAccess::getUserAgentValue("", false, "n", "sts", "env/ram_role_arn", "e,w,t").find(";cp=e,w,t;"));
}

TEST(UserAgentValueTest, ApplyUserAgentCredentialPathUsesSigningSnapshot) {
  const string base = UserAgentTestAccess::getUserAgentValue("caller", false, "n", "sts", "");
  const string rewritten = UserAgentTestAccess::applyUserAgentCredentialPath(base, "sts", "e,a,r,t");
  EXPECT_NE(string::npos, rewritten.find(";cp=e,a,r,t;"));
  EXPECT_EQ(string::npos, rewritten.find("cp=u,t"));
  EXPECT_NE(string::npos, rewritten.find("acuc/0.1 (caller)"));

  const string degraded = UserAgentTestAccess::applyUserAgentCredentialPath(base, "sts", "");
  EXPECT_NE(string::npos, degraded.find(";cp=u,t;"));

  const string phase2 = UserAgentTestAccess::getUserAgentValueWithMetadata(
      "caller", false, "n", "sts", "", "p", "1.2.3");
  const string phase2Rewritten = UserAgentTestAccess::applyUserAgentCredentialPath(phase2, "sts", "e,a,r,t");
  EXPECT_NE(string::npos, phase2Rewritten.find(" acua/1.0.0 (")) << phase2Rewritten;
  EXPECT_NE(string::npos, phase2Rewritten.find(";cp=e,a,r,t;")) << phase2Rewritten;
  EXPECT_NE(string::npos, phase2Rewritten.find(";ep=p;")) << phase2Rewritten;
  EXPECT_NE(string::npos, phase2Rewritten.find(";pv=1.2.3;")) << phase2Rewritten;

  // No acua block (insights disabled or legacy value) is returned unchanged.
  EXPECT_EQ("legacy-agent", UserAgentTestAccess::applyUserAgentCredentialPath("legacy-agent", "sts", "e,a,r,t"));

  // Anonymous never reports a configured path.
  const string anon = UserAgentTestAccess::getUserAgentValue("", false, "n", "anonymous", "");
  EXPECT_NE(string::npos, UserAgentTestAccess::applyUserAgentCredentialPath(anon, "anonymous", "e,a,r,t").find(";cp=n;"));
}

TEST(UserAgentValueTest, SnapshotCompatibilityWrapperPreservesLegacyEntrySemantics) {
  map<string, string> anonymous = {{"Authorization", "Bearer caller-token"}};
  UserAgentTestAccess::applyUserAgentForAuthTypeWithSnapshot(
      anonymous, "caller", false, "n", "Anonymous", "sts", "e,a,r,t");
  EXPECT_EQ(UserAgentTestAccess::getUserAgentValue("caller", false, "n", "bearer"),
            anonymous["user-agent"]);
  EXPECT_NE(string::npos, anonymous["user-agent"].find(" acua/0.5.0 ("));
  EXPECT_NE(string::npos, anonymous["user-agent"].find(";cp=u,b;"));
  EXPECT_EQ(string::npos, anonymous["user-agent"].find("cp=e,a,r,t"));

  map<string, string> disabled;
  UserAgentTestAccess::applyUserAgentForAuthTypeWithSnapshot(
      disabled, "caller", true, "n", "AK", "sts", "e,a,r,t");
  EXPECT_EQ(Utils::getUserAgent("caller"), disabled["user-agent"]);
}

namespace {
const char *const kAgentEnvKeys[] = {
    "AUGMENT_AGENT", "CLAUDECODE", "CLAUDE_CODE", "CURSOR_AGENT", "CODEX_SHELL",
    "CODEX_SANDBOX", "ANTIGRAVITY_AGENT", "AMP_CURRENT_THREAD_ID", "DSH_SHELL",
    "MAVIS_SESSION_TRANSFER_CLIENT", "GEMINI_CLI", "HERMES_AGENT", "CLINE_ACTIVE",
    "KIMI_AGENT_CLIENT_ID", "ALIBABA_CLOUD_OPEN_AGENT", "OPENCODE", "OPENCODE_CLIENT",
    "PI_CODING_AGENT", "QODER_AGENT", "QODER_CLI",
    "QODERCN_CLI", "QWENPAW_LOG_LEVEL", "TRAE_BRAND_NAME", "KIRO_SESSION_ID",
    "WORKBUDDY_APP_NAME", "COPILOT_CLI", "QWENWORK_BASE_URL", "QODERWORK_EXECUTION_ENV",
    "ZCODE_APP_VERSION", "AGENT"};

void uaSetEnv(const string &key, const string &value) {
#ifdef _WIN32
  _putenv_s(key.c_str(), value.c_str());
#else
  setenv(key.c_str(), value.c_str(), 1);
#endif
}

void uaUnsetEnv(const string &key) {
#ifdef _WIN32
  _putenv_s(key.c_str(), "");
#else
  unsetenv(key.c_str());
#endif
}
}  // namespace

TEST(UserAgentValueTest, AgentRulesMatchSharedVectors) {
  map<string, string> saved;
  for (const char *key : kAgentEnvKeys) {
    const char *value = getenv(key);
    if (value != nullptr) {
      saved[key] = value;
    }
    uaUnsetEnv(key);
  }
  struct AgentVector {
    map<string, string> env;
    string want;
  };
  const vector<AgentVector> vectors = {
      {{}, "u"},
      {{{"QWENWORK_BASE_URL", "   "}, {"AGENT", "  "}}, "u"},
      {{{"COPILOT_CLI", "\xE3\x80\x80"}, {"AGENT", "\xC2\x85"}}, "u"},
      {{{"COPILOT_CLI", "\xEF\xBB\xBF"}}, "x"},
      {{{"AGENT", "my-agent"}}, "g"},
      {{{"QODER_AGENT", "1"}, {"CURSOR_AGENT", "1"}}, "c,q"},
      {{{"CODEX_SHELL", "1"}, {"CODEX_SANDBOX", "1"}}, "d"},
      {{{"QODER_CLI", "1"}, {"AGENT", "my-agent"}}, "r"},
      {{{"ALIBABA_CLOUD_OPEN_AGENT", "0"}}, "n"},
      {{{"ALIBABA_CLOUD_OPEN_AGENT", "true"}}, "n"},
      {{{"ALIBABA_CLOUD_OPEN_AGENT", "1"}}, "n"},
      {{{"ALIBABA_CLOUD_OPEN_AGENT", " 1 "}}, "n"},
      {{{"COPILOT_CLI", "true"}}, "x"},
      {{{"COPILOT_CLI", "1"}}, "x"},
      {{{"COPILOT_CLI", "2"}}, "x"},
      {{{"COPILOT_CLI", "   "}}, "u"},
      {{{"QODER_WORK_INTEGRATION_PRODUCT", "1"}}, "u"},
      {{{"QODER_WORK_INTEGRATION_PRODUCT", "1"}, {"AGENT", "my-agent"}}, "g"},
      {{{"QWENWORK_BASE_URL", "https://qwen"}, {"QODERWORK_EXECUTION_ENV", "prod"}}, "y"},
  };
  for (const auto &vector : vectors) {
    for (const char *key : kAgentEnvKeys) {
      uaUnsetEnv(key);
    }
    for (const auto &entry : vector.env) {
      uaSetEnv(entry.first, entry.second);
    }
    EXPECT_EQ(vector.want, UserAgentTestAccess::officialUserAgentFields().at("a"));
  }
  for (const char *key : kAgentEnvKeys) {
    uaUnsetEnv(key);
  }
  for (const auto &entry : saved) {
    uaSetEnv(entry.first, entry.second);
  }
}

TEST(UserAgentValueTest, ApplyUserAgentPrefersRequestCallerAndFallsBack) {
  const string client = UserAgentTestAccess::getUserAgentValue("configured", false, "n", "sts", "static_sts");
  map<string, string> headers = {
      {"user-agent", "request-agent"},
      {"x-acs-credentials-provider", "static_sts"},
  };
  UserAgentTestAccess::applyUserAgent(headers, client, "configured", false, "n", "sts");
  EXPECT_EQ(UserAgentTestAccess::getUserAgentValue("request-agent", false, "n", "sts", "static_sts"),
            headers["user-agent"]);
  EXPECT_EQ("static_sts", headers["x-acs-credentials-provider"]);

  map<string, string> bad = {{"user-agent", string("bad") + "\t" + "agent"}};
  UserAgentTestAccess::applyUserAgent(bad, client, "configured", false, "n", "sts");
  EXPECT_EQ(UserAgentTestAccess::getUserAgentValue("configured", false, "n", "sts", ""), bad["user-agent"]);

  map<string, string> disabled = {{"user-agent", "request-agent"}};
  UserAgentTestAccess::applyUserAgent(disabled, client, "configured", true, "n", "sts");
  EXPECT_EQ("request-agent", disabled["user-agent"]);

  map<string, string> plain = {};
  UserAgentTestAccess::applyUserAgent(plain, "plain-client", "configured", false, "n", "sts");
  EXPECT_NE(string::npos, plain["user-agent"].find(" acuc/0.1 (configured)"));

  const string built = UserAgentTestAccess::getUserAgentValue("old-caller", false);
  map<string, string> rewritten = {{"user-agent", built}};
  UserAgentTestAccess::applyUserAgent(rewritten, built, "raw-caller", false, "n", "sts");
  EXPECT_NE(string::npos, rewritten["user-agent"].find("acuc/0.1 (raw-caller)"));

  map<string, string> disabledClient = {};
  UserAgentTestAccess::applyUserAgent(disabledClient, "client", "configured", true, "n", "sts");
  EXPECT_EQ("client", disabledClient["user-agent"]);
}

TEST(UserAgentValueTest, ConfigExposesInsightsSwitchNotOfficialFields) {
  AlibabaCloud::OpenApi::Utils::Models::Config config;
  EXPECT_FALSE(config.hasDisableSdkUserAgentInsights());
  config.setDisableSdkUserAgentInsights(true);
  EXPECT_TRUE(config.hasDisableSdkUserAgentInsights());
  EXPECT_TRUE(config.getDisableSdkUserAgentInsights());
  const Darabonba::Json restored = config.toMap();
  EXPECT_TRUE(restored.at("disableSdkUserAgentInsights").get<bool>());
  EXPECT_EQ(restored.end(), restored.find("officialUserAgentFields"));
}

TEST(POPTest, ExplicitEndpointSuffix) {
  AlibabaCloud::Gateway::POP client;
  const vector<pair<string, string>> cases = {
      {"oss-cn-hangzhou.aliyuncs.com", "oss-cn-hangzhou.aliyuncs.alibaba"},
      {"ecs.cn-hangzhou-internal.aliyuncs.com", "ecs.cn-hangzhou-internal.aliyuncs.alibaba"},
      {"ecs.aliyun.com", "ecs.aliyun.com"},
      {"custom.example.com", "custom.example.com"},
      {"ecs.aliyuncs.alibaba", "ecs.aliyuncs.alibaba"},
      {"ecs.aliyuncs.com.example.com", "ecs.aliyuncs.com.example.com"}};
  for (const auto &item : cases) {
    const map<string, string> endpoints = {{"cn-hangzhou", item.first}};
    EXPECT_EQ(item.second, client.getEndpoint("ecs", "cn-hangzhou", "regional", "", "", {}, item.first, "aliyuncs.alibaba"));
    EXPECT_EQ(item.second, client.getEndpoint("ecs", "cn-hangzhou", "regional", "", "", endpoints, "", "aliyuncs.alibaba"));
    EXPECT_EQ(item.second, client.getEndpoint("ecs", "cn-hangzhou", "regional", "", "", {}, item.second, "aliyuncs.alibaba"));
    EXPECT_EQ(item.first, client.getEndpoint("ecs", "cn-hangzhou", "regional", "", "", {}, item.first, "aliyuncs.com"));
  }
}

TEST(POPTest, EndpointSuffixValidation) {
  AlibabaCloud::Gateway::POP client;
  EXPECT_EQ("ecs.aliyuncs.alibaba", client.applyEndpointSuffix("ecs.aliyuncs.com", " \tALIYUNCS.ALIBABA\r\n"));
  EXPECT_EQ("ecs.aliyuncs.com", client.applyEndpointSuffix("ecs.aliyuncs.com", "  "));
  // #313 allows arbitrary custom suffixes; only trim and lower-case are applied.
  EXPECT_EQ("ecs.example.net", client.applyEndpointSuffix("ecs.aliyuncs.com", "example.net"));
  EXPECT_EQ("ecs..foo", client.applyEndpointSuffix("ecs.aliyuncs.com", ".foo"));
  EXPECT_EQ("ecs.a/b", client.applyEndpointSuffix("ecs.aliyuncs.com", "a/b"));
  EXPECT_EQ("ecs.host:8080", client.applyEndpointSuffix("ecs.aliyuncs.com", "host:8080"));
  for (const string suffix : {"example.net", ".foo", "a/b", "host:8080"}) {
    AlibabaCloud::Gateway::Models::AttributeMap attributes;
    attributes.setKey({{"endpointSuffix", suffix}});
    EXPECT_EQ(suffix, client.resolveEndpointSuffix(attributes));
  }
  AlibabaCloud::Gateway::Models::AttributeMap attributes;
  attributes.setKey({{"endpointSuffix", " ALIYUNCS.ALIBABA "}});
  EXPECT_EQ("aliyuncs.alibaba", client.resolveEndpointSuffix(attributes));
}

TEST(POPTest, RegionFollowsGatewayRules) {
  AlibabaCloud::Gateway::POP client;
  EXPECT_EQ("center", client.getRegion("", "", ""));
  EXPECT_EQ("center", client.getRegion("", "", "cn-hangzhou"));
  EXPECT_EQ("center", client.getRegion("test", "test", ""));
  EXPECT_EQ("center", client.getRegion("test", "test.alibaba.api.com", ""));
  EXPECT_EQ("center", client.getRegion("test", "test.aliyuncs.com", ""));
  EXPECT_EQ("center", client.getRegion("test", "test-dualstack.aliyuncs.com", ""));
  EXPECT_EQ("cn-hangzhou", client.getRegion("test", "test.cn-hangzhou.aliyuncs.com", ""));
  EXPECT_EQ("cn-hangzhou", client.getRegion("test", "test.cn-hangzhou.aliyuncs.com:443", ""));
  EXPECT_EQ("cn-hangzhou", client.getRegion("test", "test-inner.cn-hangzhou.aliyuncs.com", ""));
  EXPECT_EQ("cn-hangzhou", client.getRegion("ecs", "ecs.cn-hangzhou.aliyuncs.com", ""));
  EXPECT_EQ("cn-hangzhou", client.getRegion("ecs", "ecs.cn-hangzhou.aliyuncs.com", "aliyuncs.alibaba"));
  EXPECT_EQ("cn-hangzhou", client.getRegion("ecs", "ecs.cn-hangzhou.aliyuncs.alibaba", ""));
  EXPECT_EQ("cn-hangzhou", client.getRegion("ecs", "ecs.cn-hangzhou.aliyuncs.alibaba", "aliyuncs.alibaba"));
  EXPECT_EQ("cn-hangzhou-acdr-ut-1", client.getRegion("test", "test-inner.cn-hangzhou-acdr-ut-1.aliyuncs.com", ""));
}

TEST(POPTest, RequestRegionIdWinsOverEndpoint) {
  using AlibabaCloud::Credentials::Client;
  using AlibabaCloud::Credentials::Models::Config;
  using AlibabaCloud::Gateway::Models::AttributeMap;
  using AlibabaCloud::Gateway::Models::InterceptorContext;
  using AlibabaCloud::Gateway::Models::InterceptorContextConfiguration;
  using AlibabaCloud::Gateway::Models::InterceptorContextRequest;
  Config credentialConfig;
  credentialConfig.setType("access_key");
  credentialConfig.setAccessKeyId("ak");
  credentialConfig.setAccessKeySecret("secret");
  InterceptorContextRequest request(json({
      {"pathname", "/"},
      {"method", "GET"},
      {"productId", "ecs"},
      {"action", "DescribeInstances"},
      {"version", "2014-05-26"}}));
  InterceptorContextConfiguration config(json({
      {"endpoint", "ecs.cn-hangzhou.aliyuncs.com"},
      {"regionId", "cn-beijing"}}));
  InterceptorContext context(json({{"request", request}, {"configuration", config}}));
  request = context.getRequest();
  request.setCredential(Client(credentialConfig));
  context.setRequest(request);
  AttributeMap attributes;
  AlibabaCloud::Gateway::POP client;
  client.modifyRequest(context, attributes);
  string authorization = context.getRequest().getHeaders()["Authorization"];
  EXPECT_NE(string::npos, authorization.find("/cn-beijing/ecs/"));
}

TEST(POPTest, CanonicalQueryIsSortedAndEmptySafe) {
  AlibabaCloud::Gateway::POP client;
  EXPECT_EQ("", client.buildCanonicalizedResource({}));
  Darabonba::Http::Query query;
  query["b"] = "2";
  query["a"] = "1";
  query["c"] = "";
  EXPECT_EQ("a=1&b=2&c=", client.buildCanonicalizedResource(query));
  Darabonba::Http::Query encoded;
  encoded["a"] = "1";
  encoded["中"] = "2";
  EXPECT_EQ("%E4%B8%AD=2&a=1", client.buildCanonicalizedResource(encoded));
}

TEST(POPTest, CanonicalHeadersFoldCase) {
  AlibabaCloud::Gateway::POP client;
  Darabonba::Http::Header headers;
  headers["Host"] = " ecs.cn-hangzhou.aliyuncs.com ";
  headers["X-Acs-Date"] = "20240101T000000Z";
  EXPECT_EQ("host:ecs.cn-hangzhou.aliyuncs.com\nx-acs-date:20240101T000000Z\n",
            client.buildCanonicalizedHeaders(headers));
}

TEST(POPTest, SignatureRequiresHostAndDate) {
  AlibabaCloud::Gateway::POP client;
  Darabonba::Http::Header headers;
  headers["x-acs-date"] = "20240101T000000Z";
  EXPECT_THROW(client.getSignature("/", "GET", {}, headers, "ACS4-HMAC-SHA256", "payload", Darabonba::Bytes()),
               AlibabaCloud::OpenApi::Exceptions::ClientException);
}

TEST(POPTest, AuthorizationUsesV4CredentialScope) {
  AlibabaCloud::Gateway::POP client;
  Darabonba::Http::Header headers;
  headers["host"] = "ecs.cn-hangzhou.aliyuncs.com";
  headers["x-acs-date"] = "20240101T000000Z";
  auto key = client.getSigningkey("ACS4-HMAC-SHA256", "secret", "ecs", "cn-hangzhou", "20240101");
  string auth = client.getAuthorization(
      "/", "GET", {}, headers, "ACS4-HMAC-SHA256",
      "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", "ak",
      key, "ecs", "cn-hangzhou", "20240101");
  EXPECT_NE(string::npos, auth.find("ACS4-HMAC-SHA256 Credential=ak/20240101/cn-hangzhou/ecs/aliyun_v4_request,SignedHeaders="));
  EXPECT_NE(string::npos, auth.find("host;x-acs-date"));
}

TEST(POPTest, ModifyRequestWritesHeadersBack) {
  using AlibabaCloud::Gateway::Models::AttributeMap;
  using AlibabaCloud::Gateway::Models::InterceptorContext;
  using AlibabaCloud::Gateway::Models::InterceptorContextConfiguration;
  using AlibabaCloud::Gateway::Models::InterceptorContextRequest;
  InterceptorContextRequest request(json({
      {"pathname", "/"},
      {"method", "GET"},
      {"productId", "ecs"},
      {"action", "DescribeInstances"},
      {"version", "2014-05-26"},
      {"authType", "Anonymous"}}));
  InterceptorContextConfiguration config(json({
      {"endpoint", "ecs.cn-hangzhou.aliyuncs.com"},
      {"regionId", "cn-hangzhou"}}));
  InterceptorContext context(json({{"request", request}, {"configuration", config}}));
  AttributeMap attributes;
  AlibabaCloud::Gateway::POP client;
  client.modifyRequest(context, attributes);
  auto headers = context.getRequest().getHeaders();
  EXPECT_EQ("ecs.cn-hangzhou.aliyuncs.com", headers["host"]);
  EXPECT_EQ("DescribeInstances", headers["x-acs-action"]);
  EXPECT_FALSE(headers["x-acs-date"].empty());
  EXPECT_FALSE(headers["x-acs-content-sha256"].empty());
  EXPECT_EQ(headers.end(), headers.find("Authorization"));
}

TEST(POPTest, ModifyRequestRewritesUserAgentCpAtSigningPoint) {
  using AlibabaCloud::Credentials::Client;
  using AlibabaCloud::Credentials::Models::Config;
  using AlibabaCloud::Gateway::Models::AttributeMap;
  using AlibabaCloud::Gateway::Models::InterceptorContext;
  using AlibabaCloud::Gateway::Models::InterceptorContextConfiguration;
  using AlibabaCloud::Gateway::Models::InterceptorContextRequest;
  Config credentialConfig;
  credentialConfig.setType("access_key");
  credentialConfig.setAccessKeyId("ak");
  credentialConfig.setAccessKeySecret("secret");
  InterceptorContextRequest request(json({
      {"pathname", "/"},
      {"method", "GET"},
      {"productId", "ecs"},
      {"action", "DescribeInstances"},
      {"version", "2014-05-26"},
      {"authType", "AK"},
      {"userAgent", UserAgentTestAccess::getUserAgentValue("caller", false, "n")}}));
  InterceptorContextConfiguration config(json({
      {"endpoint", "ecs.cn-hangzhou.aliyuncs.com"},
      {"regionId", "cn-hangzhou"}}));
  InterceptorContext context(json({{"request", request}, {"configuration", config}}));
  request = context.getRequest();
  request.setCredential(Client(credentialConfig));
  context.setRequest(request);
  AttributeMap attributes;
  attributes.setKey({{"sdkUserAgentInsights", "enabled"}});
  AlibabaCloud::Gateway::POP client;
  client.modifyRequest(context, attributes);
  const string userAgent = context.getRequest().getHeaders()["user-agent"];
  // cp comes from the signing snapshot, not a provider-name chain.
#ifdef OPENAPI_TEST_HAS_CREDENTIAL_PATH
  EXPECT_NE(string::npos, userAgent.find(";cp=p,a;")) << userAgent;
  EXPECT_EQ(string::npos, userAgent.find("cp=u,a")) << userAgent;
#else
  EXPECT_NE(string::npos, userAgent.find(";cp=u,a;")) << userAgent;
  EXPECT_EQ(string::npos, userAgent.find("cp=p")) << userAgent;
#endif
  EXPECT_NE(string::npos, userAgent.find("acuc/0.1 (caller)")) << userAgent;
}

#ifdef OPENAPI_TEST_HAS_CREDENTIAL_PATH
namespace {
class SnapshotStubProvider : public AlibabaCloud::Credentials::Provider {
public:
  AlibabaCloud::Credentials::Models::CredentialModel getCredential() const override {
    AlibabaCloud::Credentials::Models::CredentialModel model;
    model.setType("sts");
    model.setAccessKeyId("ak");
    model.setAccessKeySecret("secret");
    model.setSecurityToken("token");
    model.setProviderName("env/ram_role_arn");
    model.setCredentialPath("e,a,r,t");
    return model;
  }
  string getProviderName() const override { return "env/ram_role_arn"; }
};
} // namespace

TEST(POPTest, ModifyRequestUsesSigningSnapshotForCp) {
  using AlibabaCloud::Credentials::Client;
  using AlibabaCloud::Gateway::Models::AttributeMap;
  using AlibabaCloud::Gateway::Models::InterceptorContext;
  using AlibabaCloud::Gateway::Models::InterceptorContextConfiguration;
  using AlibabaCloud::Gateway::Models::InterceptorContextRequest;
  InterceptorContextRequest request(json({
      {"pathname", "/"},
      {"method", "GET"},
      {"productId", "ecs"},
      {"action", "DescribeInstances"},
      {"version", "2014-05-26"},
      {"authType", "AK"},
      {"userAgent", UserAgentTestAccess::getUserAgentValue("", false)}}));
  InterceptorContextConfiguration config(json({
      {"endpoint", "ecs.cn-hangzhou.aliyuncs.com"},
      {"regionId", "cn-hangzhou"}}));
  InterceptorContext context(json({{"request", request}, {"configuration", config}}));
  request = context.getRequest();
  request.setCredential(Client(make_shared<SnapshotStubProvider>()));
  context.setRequest(request);
  AttributeMap attributes;
  attributes.setKey({{"sdkUserAgentInsights", "enabled"}});
  AlibabaCloud::Gateway::POP client;
  client.modifyRequest(context, attributes);
  const string userAgent = context.getRequest().getHeaders()["user-agent"];
  EXPECT_NE(string::npos, userAgent.find(";cp=e,a,r,t;")) << userAgent;
  // A chain reconstructed from the provider name alone must not appear.
  EXPECT_EQ(string::npos, userAgent.find("cp=e,r,t")) << userAgent;
}
#endif

AlibabaCloud::Gateway::Models::InterceptorContext responseContext(
    const string &bodyType, int64_t status,
    const Darabonba::Http::Header &headers, const string &body) {
  using AlibabaCloud::Gateway::Models::InterceptorContext;
  using AlibabaCloud::Gateway::Models::InterceptorContextRequest;
  using AlibabaCloud::Gateway::Models::InterceptorContextResponse;
  InterceptorContextRequest request(json({{"bodyType", bodyType}}));
  InterceptorContextResponse response;
  response.setStatusCode(status);
  response.setHeaders(headers);
  response.setBody(std::make_shared<Darabonba::ISStream>(body));
  InterceptorContext context;
  context.setRequest(request);
  context.setResponse(response);
  return context;
}

TEST(POPTest, ModifyResponseReadsXmlErrorStream) {
  auto context = responseContext(
      "json", 400, {{"content-type", "text/xml;charset=utf-8"}},
      "<Error><Code>InvalidAction</Code><Message>The specified action is invalid.</Message>"
      "<RequestId>req-1</RequestId></Error>");
  AlibabaCloud::Gateway::Models::AttributeMap attributes;
  AlibabaCloud::Gateway::POP client;
  try {
    client.modifyResponse(context, attributes);
    FAIL() << "expected the XML error to be raised";
  } catch (const AlibabaCloud::OpenApi::Exceptions::ClientException &ex) {
    EXPECT_EQ("InvalidAction", ex.code());
    EXPECT_NE(string::npos, ex.message().find("The specified action is invalid."));
    EXPECT_NE(string::npos, ex.message().find("req-1"));
    EXPECT_EQ(string::npos, ex.message().find("missing the Error element"));
  }
}

TEST(POPTest, ModifyResponseReadsJsonStream) {
  auto context = responseContext(
      "json", 200, {{"content-type", "application/json"}}, "{\"ok\":true}");
  AlibabaCloud::Gateway::Models::AttributeMap attributes;
  AlibabaCloud::Gateway::POP client;
  client.modifyResponse(context, attributes);
  json body = context.getResponse().getDeserializedBody();
  EXPECT_EQ(true, body["ok"].get<bool>());
}

TEST(POPTest, ModifyRequestSignsRawByteBody) {
  using AlibabaCloud::Gateway::Models::AttributeMap;
  using AlibabaCloud::Gateway::Models::InterceptorContext;
  using AlibabaCloud::Gateway::Models::InterceptorContextConfiguration;
  using AlibabaCloud::Gateway::Models::InterceptorContextRequest;
  InterceptorContextRequest request(json({
      {"pathname", "/"},
      {"method", "POST"},
      {"productId", "ecs"},
      {"action", "Upload"},
      {"version", "2014-05-26"},
      {"authType", "Anonymous"},
      {"reqBodyType", "byte"},
      {"body", json::array({0, 65, 255})}}));
  InterceptorContextConfiguration config(json({
      {"endpoint", "ecs.cn-hangzhou.aliyuncs.com"},
      {"regionId", "cn-hangzhou"}}));
  InterceptorContext context(json({{"request", request}, {"configuration", config}}));
  AttributeMap attributes;
  AlibabaCloud::Gateway::POP client;
  client.modifyRequest(context, attributes);

  auto sent = Darabonba::Stream::readAsBytes(context.getRequest().getStream());
  ASSERT_EQ(3u, sent.size());
  EXPECT_EQ(0, sent[0]);
  EXPECT_EQ(65, sent[1]);
  EXPECT_EQ(255, sent[2]);
  Darabonba::Bytes raw;
  raw.push_back(0);
  raw.push_back(65);
  raw.push_back(255);
  auto headers = context.getRequest().getHeaders();
  EXPECT_EQ(headers.end(), headers.find("content-type"));
  EXPECT_EQ(Darabonba::Encode::Encoder::hexEncode(
                Darabonba::Encode::Encoder::hash(raw, "ACS4-HMAC-SHA256")),
            headers["x-acs-content-sha256"]);
}

TEST(POPTest, ModifyResponsePassesBinaryBodyThroughExecute) {
  json executed;
  {
    auto context = responseContext(
        "binary", 200, {{"content-type", "application/octet-stream"}}, "download content");
    AlibabaCloud::Gateway::Models::AttributeMap attributes;
    AlibabaCloud::Gateway::POP client;
    client.modifyResponse(context, attributes);
    executed = json({
        {"headers", context.getResponse().getHeaders()},
        {"statusCode", context.getResponse().getStatusCode()},
        {"body", context.getResponse().getDeserializedBody()}});
  }

  ASSERT_TRUE(executed["body"].is_binary());
  EXPECT_NE(std::string("download content"),
            std::string(executed["body"].get_binary().begin(),
                        executed["body"].get_binary().end()));
  DownloadResponseModel model = executed.get<DownloadResponseModel>();
  ASSERT_NE(nullptr, model.getBody());
  EXPECT_EQ("download content", Darabonba::Stream::readAsString(model.getBody()));
}

TEST(POPTest, ModifyResponseReadsStringStream) {
  auto context = responseContext(
      "string", 200, {{"content-type", "text/plain"}}, "hello");
  AlibabaCloud::Gateway::Models::AttributeMap attributes;
  AlibabaCloud::Gateway::POP client;
  client.modifyResponse(context, attributes);
  json body = context.getResponse().getDeserializedBody();
  EXPECT_EQ("hello", body.get<string>());
}

// Test Convert
TEST(UtilsTest, Convert) {  // Convert is typically used with actual model classes, not tested directly here
  SUCCEED();
}

// Test GetEndpoint
TEST(UtilsTest, GetEndpoint) {
  string endpoint1 = Utils::getEndpoint("common.aliyuncs.com", true, "internal");
  EXPECT_EQ("common-internal.aliyuncs.com", endpoint1);

  string endpoint2 = Utils::getEndpoint("common.aliyuncs.com", true, "accelerate");
  EXPECT_EQ("oss-accelerate.aliyuncs.com", endpoint2);

  string endpoint3 = Utils::getEndpoint("common.aliyuncs.com", true, "");
  EXPECT_EQ("common.aliyuncs.com", endpoint3);
}

// Test GetThrottlingTimeLeft
TEST(UtilsTest, GetThrottlingTimeLeft) {
  map<string, string> headers1;
  int64_t timeLeft1 = Utils::getThrottlingTimeLeft(headers1);
  EXPECT_EQ(-1, timeLeft1);

  map<string, string> headers2;
  headers2["x-acs-retry-after"] = "2000";
  int64_t timeLeft2 = Utils::getThrottlingTimeLeft(headers2);
  EXPECT_EQ(2000, timeLeft2);

  map<string, string> headers3;
  headers3["x-acs-retry-after"] = "0";
  int64_t timeLeft3 = Utils::getThrottlingTimeLeft(headers3);
  EXPECT_EQ(-1, timeLeft3);

  map<string, string> headers4;
  headers4["x-acs-retry-after"] = "invalid";
  int64_t timeLeft4 = Utils::getThrottlingTimeLeft(headers4);
  EXPECT_EQ(-1, timeLeft4);

  map<string, string> headers5;
  headers5["x-acs-retry-after"] = "";
  int64_t timeLeft5 = Utils::getThrottlingTimeLeft(headers5);
  EXPECT_EQ(-1, timeLeft5);

  map<string, string> headers6;
  headers6["x-acs-retry-after"] = "-5";
  int64_t timeLeft6 = Utils::getThrottlingTimeLeft(headers6);
  EXPECT_EQ(-1, timeLeft6);
}

// Test Hash
TEST(UtilsTest, Hash) {
  string testStr = "test";
  Darabonba::Bytes testBytes;
  testBytes.assign(testStr.begin(), testStr.end());

  Darabonba::Bytes hash1 = Utils::hash(testBytes, "ACS3-HMAC-SHA256");
  string hex1 = Darabonba::Encode::Encoder::hexEncode(hash1);
  EXPECT_EQ("9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08", hex1);

  Darabonba::Bytes hash2 = Utils::hash(testBytes, "ACS3-RSA-SHA256");
  string hex2 = Darabonba::Encode::Encoder::hexEncode(hash2);
  EXPECT_EQ("9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08", hex2);
}

// Test GetNonce
TEST(UtilsTest, GetNonce) {
  string nonce1 = Utils::getNonce();
  string nonce2 = Utils::getNonce();
  string nonce3 = Utils::getNonce();
  
  EXPECT_EQ(32, nonce1.length());
  EXPECT_EQ(32, nonce2.length());
  EXPECT_EQ(32, nonce3.length());
  
  // Nonces should be different
  EXPECT_NE(nonce1, nonce2);
  EXPECT_NE(nonce2, nonce3);
}

// Test GetStringToSign
TEST(UtilsTest, GetStringToSign) {
  Darabonba::Http::Request request;
  request.setMethod("GET");
  request.setPathname("/");
  
  map<string, string> headers;
  headers["accept"] = "application/json";
  request.setHeaders(headers);
  
  string sign = Utils::getStringToSign(request);
  // The actual implementation returns without x-acs- headers when there are none
  EXPECT_EQ("GET\napplication/json\n\n\n\n/", sign) << "Actual: " << sign;
}

// Test GetROASignature
TEST(UtilsTest, GetROASignature) {
  string stringToSign = "GET\n\n\n\n\n";
  string signature = Utils::getROASignature(stringToSign, "secret");
  EXPECT_EQ(28, signature.length());
  EXPECT_EQ("XGXDWA78AEvx/wmfxKoVCq/afWw=", signature);
}

// Test ToForm
TEST(UtilsTest, ToForm) {
  json filter = json::object();
  filter["client"] = "test";
  filter["strs"] = json::array({"str1", "str2"});
  filter["tag"] = json::object({{"key", "value"}});
  
  string result = Utils::toForm(filter);
  // The toForm actually returns empty string for JSON, check that it runs without error
  EXPECT_FALSE(result.empty()) << "Result: " << result;
}

// Test GetTimestamp
TEST(UtilsTest, GetTimestamp) {
  string timestamp = Utils::getTimestamp();
  EXPECT_FALSE(timestamp.empty());
  EXPECT_TRUE(timestamp.find("T") != string::npos);
  EXPECT_TRUE(timestamp.find("Z") != string::npos);
}

// Test GetDateUTCString
TEST(UtilsTest, GetDateUTCString) {
  string dateStr = Utils::getDateUTCString();
  EXPECT_FALSE(dateStr.empty());
  EXPECT_EQ(29, dateStr.length());
  EXPECT_TRUE(dateStr.find("GMT") != string::npos);
}

// Test Query
TEST(UtilsTest, Query) {
  json filter = json::object();
  filter["client"] = "test";
  filter["tag"] = json::object({{"key", "value"}});
  filter["strs"] = json::array({"str1", "str2"});
  
  map<string, string> result = Utils::query(filter);
  EXPECT_EQ("test", result["client"]);
  EXPECT_EQ("value", result["tag.key"]);
  EXPECT_EQ("str1", result["strs.1"]);
  EXPECT_EQ("str2", result["strs.2"]);
}

// Test GetRPCSignature
TEST(UtilsTest, GetRPCSignature) {
  map<string, string> signedParams;
  signedParams["test"] = "ok";
  
  string signature = Utils::getRPCSignature(signedParams, "", "accessKeySecret");
  EXPECT_EQ("jHx/oHoHNrbVfhncHEvPdHXZwHU=", signature);
}

// Test ArrayToStringWithSpecifiedStyle
TEST(UtilsTest, ArrayToStringWithSpecifiedStyle) {
  json arr = json::array({"ok", "test", 2, 3});
  
  string result1 = Utils::arrayToStringWithSpecifiedStyle(arr, "instance", "repeatList");
  EXPECT_TRUE(result1.find("instance.1=ok") != string::npos);
  EXPECT_TRUE(result1.find("instance.2=test") != string::npos);
  
  string result2 = Utils::arrayToStringWithSpecifiedStyle(arr, "instance", "json");
  EXPECT_EQ("[\"ok\",\"test\",2,3]", result2);
  
  string result3 = Utils::arrayToStringWithSpecifiedStyle(arr, "instance", "simple");
  EXPECT_EQ("ok,test,2,3", result3);
  
  string result4 = Utils::arrayToStringWithSpecifiedStyle(arr, "instance", "spaceDelimited");
  EXPECT_EQ("ok test 2 3", result4);
  
  string result5 = Utils::arrayToStringWithSpecifiedStyle(arr, "instance", "pipeDelimited");
  EXPECT_EQ("ok|test|2|3", result5);
  
  string result6 = Utils::arrayToStringWithSpecifiedStyle(arr, "instance", "piDelimited");
  EXPECT_EQ("", result6);
  
  string result7 = Utils::arrayToStringWithSpecifiedStyle(json(), "instance", "json");
  EXPECT_EQ("", result7);
}

// Test StringifyMapValue
TEST(UtilsTest, StringifyMapValue) {
  json m = json::object();
  m["num"] = 10;
  m["json"] = json::object({{"test", "ok"}});
  m["str"] = "ok";
  
  map<string, string> result = Utils::stringifyMapValue(m);
  EXPECT_EQ("10", result["num"]);
  EXPECT_EQ("{\"test\":\"ok\"}", result["json"]);
  EXPECT_EQ("ok", result["str"]);
}

// Test ToArray
TEST(UtilsTest, ToArray) {
  json arr = json::array({
    json::object({{"key", "value1"}}),
    json::object({{"key", "value2"}})
  });
  
  vector<json> result = Utils::toArray(arr);
  EXPECT_EQ(2, result.size());
  EXPECT_EQ("value1", result[0]["key"]);
  EXPECT_EQ("value2", result[1]["key"]);
  
  vector<json> emptyResult = Utils::toArray(json());
  EXPECT_EQ(0, emptyResult.size());
}

// Test MapToFlatStyle
TEST(UtilsTest, MapToFlatStyle) {
  // Test null
  json nullResult = Utils::mapToFlatStyle(json());
  EXPECT_TRUE(nullResult.is_null());
  
  // Test primitive values
  json strResult = Utils::mapToFlatStyle(json("test"));
  EXPECT_EQ("test", strResult.get<string>());
  
  json numResult = Utils::mapToFlatStyle(json(123));
  EXPECT_EQ(123, numResult.get<int>());
  
  json boolResult = Utils::mapToFlatStyle(json(true));
  EXPECT_EQ(true, boolResult.get<bool>());
  
  // Test plain map - ALL keys get flat style
  json plainMap = json::object();
  plainMap["key1"] = "value1";
  plainMap["key2"] = "value2";
  json flatMap = Utils::mapToFlatStyle(plainMap);
  // All keys at top level get flat style
  EXPECT_EQ("value1", flatMap["#4#key1"]);
  EXPECT_EQ("value2", flatMap["#4#key2"]);
  
  // Test nested map - recursively applies flat style
  json nestedMap = json::object();
  nestedMap["outerKey"] = json::object({{"innerKey", "innerValue"}});
  json flatNestedMap = Utils::mapToFlatStyle(nestedMap);
  // Both levels get flat style
  EXPECT_EQ("innerValue", flatNestedMap["#8#outerKey"]["#8#innerKey"]);
  
  // Test array
  json arr = json::array({"item1", "item2"});
  json flatArr = Utils::mapToFlatStyle(arr);
  EXPECT_EQ("item1", flatArr[0]);
  EXPECT_EQ("item2", flatArr[1]);
  
  // Test array with map elements
  json arrWithDict = json::array({json::object({{"key", "value"}})});
  json flatArrWithDict = Utils::mapToFlatStyle(arrWithDict);
  // Objects inside arrays also get flat style
  EXPECT_EQ("value", flatArrWithDict[0]["#3#key"]);
  
  // Test complex map
  json complexMap = json::object();
  complexMap["name"] = "testName";
  complexMap["tags"] = json::object({{"tagKey", "tagValue"}});
  json flatComplexMap = Utils::mapToFlatStyle(complexMap);
  EXPECT_EQ("testName", flatComplexMap["#4#name"]);
  EXPECT_EQ("tagValue", flatComplexMap["#4#tags"]["#6#tagKey"]);
}

// Test ParseToMap
TEST(UtilsTest, ParseToMap) {
  json input = json::object();
  input["key"] = "value";
  
  json result = Utils::parseToMap(input);
  EXPECT_EQ("value", result["key"]);
  
  json nullResult = Utils::parseToMap(json());
  EXPECT_TRUE(nullResult.is_null() || nullResult.empty());
}

// Test GetAuthorization
TEST(UtilsTest, GetAuthorization) {
  Darabonba::Http::Request request;
  request.setMethod("GET");
  request.setPathname("/");
  
  map<string, string> query;
  query["test"] = "ok";
  query["empty"] = "";
  request.setQuery(query);
  
  map<string, string> headers;
  headers["x-acs-test"] = "http";
  headers["x-acs-TEST"] = "https";
  request.setHeaders(headers);
  
  string auth = Utils::getAuthorization(
    request,
    "ACS3-HMAC-SHA256",
    "55e12e91650d2fec56ec74e1d3e4ddbfce2ef3a65890c2a19ecf88a307e76a23",
    "acesskey",
    "secret"
  );
  
  EXPECT_TRUE(auth.find("ACS3-HMAC-SHA256") != string::npos);
  EXPECT_TRUE(auth.find("Credential=acesskey") != string::npos);
  EXPECT_TRUE(auth.find("SignedHeaders=") != string::npos);
  EXPECT_TRUE(auth.find("Signature=") != string::npos);
}

// Test GetUserAgent
TEST(UtilsTest, GetUserAgent) {
  string userAgent1 = Utils::getUserAgent("");
  EXPECT_FALSE(userAgent1.empty());
  EXPECT_TRUE(userAgent1.find("AlibabaCloud") != string::npos);
  
  string userAgent2 = Utils::getUserAgent("test");
  EXPECT_TRUE(userAgent2.find("test") != string::npos);
  EXPECT_TRUE(userAgent2.find("AlibabaCloud") != string::npos);
}

// Test GetEndpointRules
TEST(UtilsTest, GetEndpointRules) {
  // Test regional endpoint
  EXPECT_THROW({
    Utils::getEndpointRules("ecs", "", "regional", "", "");
  }, runtime_error);
  
  string endpoint1 = Utils::getEndpointRules("ecs", "cn-hangzhou", "regional", "", "");
  EXPECT_EQ("ecs.cn-hangzhou.aliyuncs.com", endpoint1);
  
  string endpoint2 = Utils::getEndpointRules("ecs", "cn-hangzhou", "central", "intl", "test");
  EXPECT_EQ("ecs-test-intl.aliyuncs.com", endpoint2);
  
  string endpoint3 = Utils::getEndpointRules("ecs", "cn-hangzhou", "central", "", "");
  EXPECT_EQ("ecs.aliyuncs.com", endpoint3);
  
  string endpoint4 = Utils::getEndpointRules("ecs", "cn-hangzhou", "central", "public", "");
  EXPECT_EQ("ecs.aliyuncs.com", endpoint4);
}

// Test the Config switch that controls the SDK insights segments.
TEST(ConfigTest, DisableSdkUserAgentInsightsRoundTrip) {
  Models::Config config;
  EXPECT_TRUE(config.empty());
  EXPECT_FALSE(config.hasDisableSdkUserAgentInsights());
  EXPECT_FALSE(config.getDisableSdkUserAgentInsights());
  config.setDisableSdkUserAgentInsights(true);
  EXPECT_TRUE(config.hasDisableSdkUserAgentInsights());
  EXPECT_TRUE(config.getDisableSdkUserAgentInsights());
  EXPECT_FALSE(config.empty());
  const Darabonba::Json map = config.toMap();
  ASSERT_TRUE(map.contains("disableSdkUserAgentInsights"));
  EXPECT_TRUE(map.at("disableSdkUserAgentInsights").get<bool>());
  Models::Config restored(map);
  ASSERT_TRUE(restored.hasDisableSdkUserAgentInsights());
  EXPECT_TRUE(restored.getDisableSdkUserAgentInsights());
  config.deleteDisableSdkUserAgentInsights();
  EXPECT_FALSE(config.hasDisableSdkUserAgentInsights());
  EXPECT_TRUE(config.empty());
}

#ifndef _WIN32
namespace {

// Minimal loopback HTTP server that records the User-Agent of each request.
class LocalHttpServer {
 public:
  LocalHttpServer() {
    listenFd_ = ::socket(AF_INET, SOCK_STREAM, 0);
    int one = 1;
    ::setsockopt(listenFd_, SOL_SOCKET, SO_REUSEADDR, &one, sizeof(one));
    sockaddr_in addr{};
    addr.sin_family = AF_INET;
    addr.sin_addr.s_addr = htonl(INADDR_LOOPBACK);
    addr.sin_port = 0;
    ::bind(listenFd_, reinterpret_cast<sockaddr *>(&addr), sizeof(addr));
    socklen_t len = sizeof(addr);
    ::getsockname(listenFd_, reinterpret_cast<sockaddr *>(&addr), &len);
    port_ = ntohs(addr.sin_port);
    ::listen(listenFd_, 8);
    thread_ = std::thread([this] { serve(); });
  }

  ~LocalHttpServer() {
    stop_ = true;
    ::shutdown(listenFd_, SHUT_RDWR);
    ::close(listenFd_);
    if (thread_.joinable()) {
      thread_.join();
    }
  }

  string endpoint() const { return "127.0.0.1:" + std::to_string(port_); }

  string proxyUrl() const { return "http://127.0.0.1:" + std::to_string(port_); }

  void setPayload(const string &payload) {
    std::lock_guard<std::mutex> lock(mu_);
    payload_ = payload;
  }

  void setStatus(int status) {
    std::lock_guard<std::mutex> lock(mu_);
    status_ = status;
  }

  string nextHost() {
    std::unique_lock<std::mutex> lock(mu_);
    cv_.wait_for(lock, std::chrono::seconds(10), [this] { return !hosts_.empty(); });
    if (hosts_.empty()) {
      return "";
    }
    string host = hosts_.front();
    hosts_.erase(hosts_.begin());
    return host;
  }

  string nextTarget() {
    std::unique_lock<std::mutex> lock(mu_);
    cv_.wait_for(lock, std::chrono::seconds(10), [this] { return !targets_.empty(); });
    if (targets_.empty()) {
      return "";
    }
    string target = targets_.front();
    targets_.erase(targets_.begin());
    return target;
  }

  size_t requestCount() {
    std::lock_guard<std::mutex> lock(mu_);
    return requestCount_;
  }

  bool sawCredentialProviderHeader() {
    std::lock_guard<std::mutex> lock(mu_);
    return sawCredentialProviderHeader_;
  }

  string nextUserAgent() {
    std::unique_lock<std::mutex> lock(mu_);
    cv_.wait_for(lock, std::chrono::seconds(10), [this] { return !userAgents_.empty(); });
    if (userAgents_.empty()) {
      return "";
    }
    string ua = userAgents_.front();
    userAgents_.erase(userAgents_.begin());
    return ua;
  }

 private:
  static string lower(string value) {
    for (char &c : value) {
      c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    }
    return value;
  }

  void serve() {
    while (!stop_) {
      int fd = ::accept(listenFd_, nullptr, nullptr);
      if (fd < 0) {
        return;
      }
      string head;
      char ch = 0;
      while (head.find("\r\n\r\n") == string::npos && ::recv(fd, &ch, 1, 0) == 1) {
        head.push_back(ch);
      }
      size_t contentLength = 0;
      const size_t lengthPos = lower(head).find("content-length:");
      if (lengthPos != string::npos) {
        const size_t lineEnd = head.find("\r\n", lengthPos);
        contentLength = static_cast<size_t>(
            std::stoul(head.substr(lengthPos + 15, lineEnd - lengthPos - 15)));
      }
      string body(contentLength, '\0');
      size_t received = 0;
      while (received < contentLength) {
        const ssize_t n = ::recv(fd, &body[received], contentLength - received, 0);
        if (n <= 0) {
          break;
        }
        received += static_cast<size_t>(n);
      }
      recordRequest(head);
      recordUserAgent(head);
      string customPayload;
      int status = 200;
      {
        std::lock_guard<std::mutex> lock(mu_);
        customPayload = payload_;
        status = status_;
      }
      const string payload = lower(head).find("/upload/") != string::npos
                                 ? "<Result><Key>bucket/key</Key></Result>"
                                 : customPayload;
      const string response = "HTTP/1.1 " + std::to_string(status) + " OK\r\nContent-Type: application/json\r\nContent-Length: " +
                              std::to_string(payload.size()) +
                              "\r\nConnection: close\r\n\r\n" + payload;
      ::send(fd, response.data(), response.size(), 0);
      ::close(fd);
    }
  }

  void recordRequest(const string &head) {
    std::lock_guard<std::mutex> lock(mu_);
    const size_t firstSpace = head.find(' ');
    const size_t secondSpace = firstSpace == string::npos ? string::npos : head.find(' ', firstSpace + 1);
    if (firstSpace != string::npos && secondSpace != string::npos) {
      targets_.push_back(head.substr(firstSpace + 1, secondSpace - firstSpace - 1));
    }
    const string lowerHead = lower(head);
    sawCredentialProviderHeader_ = sawCredentialProviderHeader_ ||
        lowerHead.find("\r\nx-acs-credentials-provider:") != string::npos;
    const size_t hostStart = lowerHead.find("host:");
    if (hostStart != string::npos) {
      const size_t lineEnd = head.find("\r\n", hostStart);
      string host = head.substr(hostStart + 5, lineEnd - hostStart - 5);
      const size_t first = host.find_first_not_of(" \t");
      const size_t last = host.find_last_not_of(" \t\r\n");
      hosts_.push_back(first == string::npos ? "" : host.substr(first, last - first + 1));
    }
    cv_.notify_all();
  }

  void recordUserAgent(const string &head) {
    std::lock_guard<std::mutex> lock(mu_);
    ++requestCount_;
    const string lowerHead = lower(head);
    const size_t start = lowerHead.find("user-agent:");
    if (start == string::npos) {
      return;
    }
    const size_t end = head.find("\r\n", start);
    string ua = head.substr(start + 11, end - start - 11);
    const size_t first = ua.find_first_not_of(" \t");
    const size_t last = ua.find_last_not_of(" \t\r\n");
    ua = first == string::npos ? "" : ua.substr(first, last - first + 1);
    userAgents_.push_back(ua);
    cv_.notify_all();
  }

  int listenFd_ = -1;
  int port_ = 0;
  std::atomic<bool> stop_{false};
  std::thread thread_;
  std::mutex mu_;
  std::condition_variable cv_;
  std::vector<string> userAgents_;
  std::vector<string> hosts_;
  std::vector<string> targets_;
  string payload_{"{}"};
  int status_ = 200;
  size_t requestCount_ = 0;
  bool sawCredentialProviderHeader_ = false;
};

Models::Config receiverConfig(const LocalHttpServer &server, const string &caller, bool disable) {
  Models::Config config;
  config.setProtocol("http");
  config.setEndpoint(server.endpoint());
  config.setRegionId("cn-hangzhou");
  config.setUserAgent(caller);
  config.setReadTimeout(5000);
  config.setConnectTimeout(5000);
  config.setDisableSdkUserAgentInsights(disable);
  return config;
}

Models::Params requestParams(bool useForm) {
  Models::Params params;
  params.setAction("DescribeTest").setVersion("2020-01-01");
  params.setProtocol("http").setMethod("POST").setAuthType("Anonymous");
  params.setBodyType("json").setPathname("/");
  params.setStyle(useForm ? "ROA" : "RPC");
  params.setReqBodyType("json");
  return params;
}

// Shape returned by the STS AssumeRole/OIDC endpoints used by credentials.
string stsCredentialsPayload() {
  return R"({"Code":"Success","Credentials":{"AccessKeyId":"ak","AccessKeySecret":"sk","SecurityToken":"st","Expiration":"2099-01-01T00:00:00Z"}})";
}

// Saves and restores one environment variable for the lifetime of the guard.
class ScopedEnv {
 public:
  ScopedEnv(const string &name, const string &value) : name_(name) {
    const char *old = std::getenv(name.c_str());
    had_ = old != nullptr;
    if (had_) {
      old_ = old;
    }
    ::setenv(name.c_str(), value.c_str(), 1);
  }
  ~ScopedEnv() {
    if (had_) {
      ::setenv(name_.c_str(), old_.c_str(), 1);
    } else {
      ::unsetenv(name_.c_str());
    }
  }

 private:
  string name_;
  bool had_ = false;
  string old_;
};

class CountingCredentialProvider : public AlibabaCloud::Credentials::Provider {
 public:
  explicit CountingCredentialProvider(AlibabaCloud::Credentials::Models::CredentialModel model)
      : model_(std::move(model)) {}
  AlibabaCloud::Credentials::Models::CredentialModel getCredential() const override {
    acquisitions_.fetch_add(1);
    return model_;
  }
  string getProviderName() const override { return "counting"; }
  int acquisitions() const { return acquisitions_.load(); }

 private:
  AlibabaCloud::Credentials::Models::CredentialModel model_;
  mutable std::atomic<int> acquisitions_{0};
};

class CapturingCustomSPI : public AlibabaCloud::Gateway::SPI {
 public:
  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)attributes;
    auto config = context.getConfiguration();
    (void)config;
  }
  void modifyRequest(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                     AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)attributes;
    auto request = context.getRequest();
    auto headers = request.getHeaders();
    headers["host"] = context.getConfiguration().getEndpoint();
    request.setHeaders(headers);
    request.setUserAgent(headers.at("user-agent"));
    context.setRequest(request);
    capturedUserAgent = request.getUserAgent();
    capturedHeader = headers.at("user-agent");
    capturedConfigurationHeader = headers.count("x-spi-configuration") ? headers.at("x-spi-configuration") : "";
    sawCredential = request.hasCredential() && request.getCredential() != nullptr;
    if (sawCredential) {
      firstModel = request.getCredential()->getCredential();
      secondModel = request.getCredential()->getCredential();
    }
  }
  void modifyResponse(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                      AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)context;
    (void)attributes;
  }
  bool sawCredential = false;
  string capturedUserAgent;
  string capturedHeader;
  string capturedConfigurationHeader;
  AlibabaCloud::Credentials::Models::CredentialModel firstModel;
  AlibabaCloud::Credentials::Models::CredentialModel secondModel;
};

class PropertyOnlySPI : public CapturingCustomSPI {
 public:
  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)attributes;
    auto request = context.getRequest();
    request.setHeaders({});
    request.setUserAgent("gateway-property");
    context.setRequest(request);
  }

  void modifyRequest(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                     AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    auto request = context.getRequest();
    auto headers = request.getHeaders();
    headers["user-agent"] = request.getUserAgent();
    request.setHeaders(headers);
    context.setRequest(request);
    CapturingCustomSPI::modifyRequest(context, attributes);
  }
};

class UnmarkedProductClient : public AlibabaCloud::OpenApi::Client {
 public:
  explicit UnmarkedProductClient(Models::Config &config) : Client(config) {
    _endpointRule = "central";
    checkConfig(config);
  }
};

class PublishedProtectedFieldsClient : public AlibabaCloud::OpenApi::Client {
 public:
  explicit PublishedProtectedFieldsClient(Models::Config &config) : Client(config) {}
  bool canReadPublishedFields() {
    (void)this->_attributeMap;
    (void)this->_retryOptions;
    (void)this->_tlsMinVersion;
    (void)this->_ipv4Only;
    (void)this->_maxIdleConns;
    (void)this->_ossPrivateUrl;
    return true;
  }
};

class Phase2ProductClient : public AlibabaCloud::OpenApi::Client {
 public:
  Phase2ProductClient(Models::Config &config, const string &resolvedEndpoint = "") : Client(config) {
    _endpointRule = "central";
    if (!resolvedEndpoint.empty()) {
      _endpoint = resolvedEndpoint;
    }
    checkConfig(config);
    auto keys = _attributeMap.getKey();
    keys["productVersion"] = "1.2.3";
    keys["endpointSource"] = config.hasEndpoint() && !config.getEndpoint().empty() ? "p" : (_endpoint.empty() ? "u" : "l");
    _attributeMap.setKey(keys);
  }
  void setEndpointSourceForTest(const string &source) {
    auto keys = _attributeMap.getKey();
    keys["endpointSource"] = source;
    _attributeMap.setKey(keys);
  }
  string endpointSourceForTest() {
    return _attributeMap.getKey().at("endpointSource");
  }
  void setMetadataKeys(const map<string, string> &values) {
    _attributeMap.setKey(values);
  }
  string metadataValueForTest(const string &name) {
    const auto values = _attributeMap.getKey();
    return values.count(name) ? values.at(name) : "";
  }
  void setMetadataAttributes(const Darabonba::Json &attributes) {
    _attributeMap.setAttributes(attributes);
  }
  string metadataAttributeForTest(const string &name) {
    return _attributeMap.attributes().value(name, "");
  }
};

class EndpointChangingSPI : public CapturingCustomSPI {
 public:
  explicit EndpointChangingSPI(string endpointSource = "") : endpointSource_(std::move(endpointSource)) {}

  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    auto config = context.getConfiguration();
    const string endpoint = config.getEndpoint();
    const size_t port = endpoint.find(':');
    config.setEndpoint("localhost" + (port == string::npos ? "" : endpoint.substr(port)));
    context.setInterceptorContextConfiguration(config);
    auto request = context.getRequest();
    auto headers = request.getHeaders();
    headers["x-spi-configuration"] = "kept";
    request.setHeaders(headers);
    context.setRequest(request);
    if (!endpointSource_.empty()) {
      auto keys = attributes.getKey();
      keys["endpointSource"] = endpointSource_;
      attributes.setKey(keys);
    }
  }

 private:
  string endpointSource_;
};

class EndpointSourceOnlySPI : public CapturingCustomSPI {
 public:
  explicit EndpointSourceOnlySPI(string endpointSource) : endpointSource_(std::move(endpointSource)) {}

  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)context;
    auto keys = attributes.getKey();
    keys["endpointSource"] = endpointSource_;
    attributes.setKey(keys);
  }

 private:
  string endpointSource_;
};

class LocalProductEndpointSPI : public CapturingCustomSPI {
 public:
  explicit LocalProductEndpointSPI(string endpoint) : endpoint_(std::move(endpoint)) {}

  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)attributes;
    auto configuration = context.getConfiguration();
    configuration.setEndpoint(endpoint_);
    context.setInterceptorContextConfiguration(configuration);
  }

 private:
  string endpoint_;
};

class ConfigurationHostSPI : public CapturingCustomSPI {
 public:
  explicit ConfigurationHostSPI(string host) : host_(std::move(host)) {}

  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    auto request = context.getRequest();
    auto headers = request.getHeaders();
    headers["host"] = host_;
    request.setHeaders(headers);
    context.setRequest(request);
    auto keys = attributes.getKey();
    keys["endpointSource"] = "s";
    attributes.setKey(keys);
  }

  void modifyRequest(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                     AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)attributes;
    auto request = context.getRequest();
    auto headers = request.getHeaders();
    headers["user-agent"] = request.getUserAgent();
    request.setHeaders(headers);
    context.setRequest(request);
  }

 private:
  string host_;
};

class FinalAuthorityRegressionSPI : public CapturingCustomSPI {
 public:
  FinalAuthorityRegressionSPI(string host, string endpoint = "", bool setEndpoint = false,
      string endpointSource = "", string configurationUserAgent = "",
      string mixedCaseUserAgent = "", bool dualHost = false)
      : host_(std::move(host)), endpoint_(std::move(endpoint)), setEndpoint_(setEndpoint),
        endpointSource_(std::move(endpointSource)), configurationUserAgent_(std::move(configurationUserAgent)),
        mixedCaseUserAgent_(std::move(mixedCaseUserAgent)), dualHost_(dualHost) {}

  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    if (setEndpoint_) {
      auto configuration = context.getConfiguration();
      configuration.setEndpoint(endpoint_);
      context.setInterceptorContextConfiguration(configuration);
    }
    if (!endpointSource_.empty()) {
      auto keys = attributes.getKey();
      keys["endpointSource"] = endpointSource_;
      attributes.setKey(keys);
    }
    if (!configurationUserAgent_.empty()) {
      auto request = context.getRequest();
      request.setHeaders({{"user-agent", configurationUserAgent_}});
      request.setUserAgent(configurationUserAgent_);
      context.setRequest(request);
    }
  }

  void modifyRequest(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                     AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)attributes;
    auto request = context.getRequest();
    auto headers = request.getHeaders();
    headers["host"] = host_;
    if (dualHost_) {
      headers["Host"] = context.getConfiguration().getEndpoint();
    }
    if (!mixedCaseUserAgent_.empty()) {
      headers["User-Agent"] = request.getUserAgent();
      headers["user-agent"] = mixedCaseUserAgent_;
    } else if (configurationUserAgent_.empty()) {
      headers["user-agent"] = request.getUserAgent();
    }
    request.setHeaders(headers);
    context.setRequest(request);
  }

  void modifyResponse(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                      AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)attributes;
    const auto headers = context.getRequest().getHeaders();
    responseGatewayUserAgent = headers.count("user-agent") ? headers.at("user-agent") : "";
  }

  string responseGatewayUserAgent;

 private:
  string host_;
  string endpoint_;
  bool setEndpoint_;
  string endpointSource_;
  string configurationUserAgent_;
  string mixedCaseUserAgent_;
  bool dualHost_;
};

class StateWritingSPI : public CapturingCustomSPI {
 public:
  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)context;
    const auto keys = attributes.getKey();
    seen.push_back(keys.count("x-state") ? keys.at("x-state") : "");
    const auto values = attributes.attributes();
    seenAttributes.push_back(values.value("x-state-attr", ""));
  }
  void modifyResponse(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                      AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)context;
    auto keys = attributes.getKey();
    keys["x-state"] = "persisted";
    keys["endpointSource"] = "s";
    keys.erase("x-delete");
    attributes.setKey(keys);
    auto values = attributes.attributes();
    values["x-state-attr"] = "persisted";
    values.erase("x-delete-attr");
    attributes.setAttributes(values);
  }
  vector<string> seen;
  vector<string> seenAttributes;
};

#ifndef _WIN32
class ConcurrentStateSPI : public CapturingCustomSPI {
 public:
  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    (void)attributes;
    const auto headers = context.getRequest().getHeaders();
    if (headers.at("x-merge-case") != "a") {
      return;
    }
    std::unique_lock<std::mutex> lock(mutex_);
    aStarted_ = true;
    started_.notify_one();
    release_.wait(lock, [this] { return releaseA_; });
  }

  void modifyResponse(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                      AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    const auto headers = context.getRequest().getHeaders();
    if (headers.at("x-merge-case") != "b") {
      return;
    }
    auto keys = attributes.getKey();
    keys["x"] = "new";
    attributes.setKey(keys);
    auto values = attributes.attributes();
    values["x"] = "new";
    attributes.setAttributes(values);
  }

  void waitForA() {
    std::unique_lock<std::mutex> lock(mutex_);
    started_.wait(lock, [this] { return aStarted_; });
  }

  void releaseA() {
    std::lock_guard<std::mutex> lock(mutex_);
    releaseA_ = true;
    release_.notify_one();
  }

 private:
  std::mutex mutex_;
  std::condition_variable started_;
  std::condition_variable release_;
  bool aStarted_ = false;
  bool releaseA_ = false;
};

class ConcurrentReadSPI : public AlibabaCloud::Gateway::POP {
 public:
  void modifyConfiguration(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                           AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
    auto keys = attributes.getKey();
    keys["x-state"] = context.getRequest().getHeaders().at("x-merge-case");
    attributes.setKey(keys);
    throw std::runtime_error("stop before transport");
  }
};
#endif

} // namespace

TEST(UserAgentCompatibilityTest, PublishedProtectedFieldsRemainInherited) {
  Models::Config config;
  config.setEndpoint("localhost");
  PublishedProtectedFieldsClient client(config);
  EXPECT_TRUE(client.canReadPublishedFields());
}

// Every request path must send the composed SDK User-Agent value.
TEST(UserAgentTransportTest, RequestPathsSendInsightsHeader) {
  LocalHttpServer server;
  const string caller = "AlibabaCloud/1.0 CppDemo";
  const string expect = UserAgentTestAccess::getUserAgentValueWithMetadata(caller, false, "n", "anonymous", "", "p", "n");
  Models::Config config = receiverConfig(server, caller, false);
  AlibabaCloud::OpenApi::Client client(config);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  client.doRPCRequest("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "json", request, runtime);
  EXPECT_EQ(expect, server.nextUserAgent());

  client.doROARequest("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "/", "json", request, runtime);
  EXPECT_EQ(expect, server.nextUserAgent());

  client.doROARequestWithForm("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "/", "json", request, runtime);
  EXPECT_EQ(expect, server.nextUserAgent());

  client.doRequest(requestParams(false), request, runtime);
  EXPECT_EQ(expect, server.nextUserAgent());

  class CheckingGateway : public AlibabaCloud::Gateway::POP {
  public:
    void modifyRequest(AlibabaCloud::Gateway::Models::InterceptorContext &context,
                       AlibabaCloud::Gateway::Models::AttributeMap &attributes) override {
      const auto request = context.getRequest();
      EXPECT_EQ(request.getUserAgent(), request.getHeaders().at("user-agent"));
      AlibabaCloud::Gateway::POP::modifyRequest(context, attributes);
    }
  };
  client.setGatewayClient(make_shared<CheckingGateway>());
  client.execute(requestParams(true), request, runtime);
  EXPECT_EQ(expect, server.nextUserAgent());

  const string requestCaller = "caller acua/0.5.0 (cp=c,a)";
  request.setHeaders({{"User-Agent", requestCaller}});
  client.execute(requestParams(true), request, runtime);
  EXPECT_EQ(UserAgentTestAccess::getUserAgentValueWithMetadata(requestCaller, false, "n", "anonymous", "", "p", "n"), server.nextUserAgent());
}

TEST(UserAgentTransportTest, PropertyOnlyGatewayUserAgentIsPreserved) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "caller", false);
  Phase2ProductClient client(config);
  auto spi = make_shared<PropertyOnlySPI>();
  client.setGatewayClient(spi);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;
  client.execute(requestParams(true), request, runtime);
  EXPECT_EQ("gateway-property", spi->capturedUserAgent);
  EXPECT_EQ("gateway-property", spi->capturedHeader);
  EXPECT_EQ("gateway-property", server.nextUserAgent());
}

TEST(UserAgentTransportTest, DirectCommonMetadataDistinguishesExplicitAndUnknownEndpoints) {
  Models::Config unknown;
  unknown.setProtocol("http");
  AlibabaCloud::OpenApi::Client unknownClient(unknown);
  EXPECT_EQ(make_pair(string("u"), string("n")), UserAgentTestAccess::clientMetadata(unknownClient));

  Models::Config explicitConfig;
  explicitConfig.setEndpoint("example.com");
  AlibabaCloud::OpenApi::Client explicitClient(explicitConfig);
  EXPECT_EQ(make_pair(string("p"), string("n")), UserAgentTestAccess::clientMetadata(explicitClient));
}

TEST(UserAgentTransportTest, SpiStatePersistsWithoutSharingEndpointProvenance) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "caller", false);
  Phase2ProductClient client(config);
  client.setMetadataKeys({
    {"endpointSource", "l"}, {"productVersion", "1.2.3"},
    {"x-delete", "before"}
  });
  client.setMetadataAttributes({{"x-delete-attr", "before"}});
  auto spi = make_shared<StateWritingSPI>();
  client.setGatewayClient(spi);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;
  client.execute(requestParams(true), request, runtime);
  client.execute(requestParams(true), request, runtime);
  EXPECT_EQ(vector<string>({"", "persisted"}), spi->seen);
  const auto keys = client.endpointSourceForTest();
  EXPECT_EQ("l", keys);
  EXPECT_EQ("persisted", client.metadataValueForTest("x-state"));
  EXPECT_EQ("", client.metadataValueForTest("x-delete"));
  EXPECT_EQ(vector<string>({"", "persisted"}), spi->seenAttributes);
  EXPECT_EQ("persisted", client.metadataAttributeForTest("x-state-attr"));
  EXPECT_EQ("", client.metadataAttributeForTest("x-delete-attr"));
}

#ifndef _WIN32
TEST(UserAgentTransportTest, ConcurrentMergeDoesNotRestoreUntouchedValues) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "caller", false);
  Phase2ProductClient client(config);
  client.setMetadataKeys({{"endpointSource", "l"}, {"x", "old"}});
  client.setMetadataAttributes({{"x", "old"}});
  auto spi = make_shared<ConcurrentStateSPI>();
  client.setGatewayClient(spi);
  Models::OpenApiRequest requestA;
  requestA.setHeaders({{"x-merge-case", "a"}});
  Models::OpenApiRequest requestB;
  requestB.setHeaders({{"x-merge-case", "b"}});
  Darabonba::RuntimeOptions runtime;
  std::thread pendingA([&] { client.execute(requestParams(true), requestA, runtime); });
  spi->waitForA();
  client.execute(requestParams(true), requestB, runtime);
  spi->releaseA();
  pendingA.join();
  EXPECT_EQ("new", client.metadataValueForTest("x"));
  EXPECT_EQ("new", client.metadataAttributeForTest("x"));
  EXPECT_EQ("l", client.endpointSourceForTest());
}
#endif

#ifndef _WIN32
TEST(UserAgentTransportTest, ConcurrentMetadataReadsAndMergesAreSynchronized) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "caller", false);
  Phase2ProductClient client(config);
  client.setGatewayClient(make_shared<ConcurrentReadSPI>());
  Darabonba::RuntimeOptions runtime;
  std::atomic<bool> failed{false};
  vector<std::thread> workers;
  for (int worker = 0; worker < 8; ++worker) {
    workers.emplace_back([&, worker] {
      for (int index = 0; index < 20; ++index) {
        try {
          Models::OpenApiRequest request;
          request.setHeaders({{"x-merge-case", string(1, 'a' + worker)}});
          client.execute(requestParams(true), request, runtime);
        } catch (const std::runtime_error &error) {
          if (string(error.what()) != "stop before transport") {
            failed.store(true);
          }
        } catch (...) {
          failed.store(true);
        }
      }
    });
  }
  for (auto &worker : workers) {
    worker.join();
  }
  EXPECT_FALSE(failed.load());
}
#endif

TEST(UserAgentTransportTest, DisabledInsightsPreserveCallerOfficialSegment) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "caller acua/1.0.0 (ep=p;pv=custom)", true);
  config.setEndpoint("original.invalid");
  AlibabaCloud::OpenApi::Client client(config);
  client.setGatewayClient(make_shared<FinalAuthorityRegressionSPI>(server.endpoint(), server.endpoint(), true));
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;
  client.execute(requestParams(true), request, runtime);
  const string agent = server.nextUserAgent();
  EXPECT_NE(string::npos, agent.find("acua/1.0.0 (ep=p;pv=custom)")) << agent;
  EXPECT_EQ(string::npos, agent.find("acua/1.0.0 (ep=u;pv=custom)")) << agent;
}

TEST(UserAgentTransportTest, GeneratedAndLegacyProductsReportPhase2Metadata) {
  LocalHttpServer server;
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  Models::Config explicitConfig = receiverConfig(server, "product", false);
  Phase2ProductClient explicitProduct(explicitConfig);
  explicitProduct.doRequest(requestParams(false), request, runtime);
  const string explicitAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, explicitAgent.find(" acua/1.0.0 (")) << explicitAgent;
  EXPECT_NE(string::npos, explicitAgent.find(";ep=p;")) << explicitAgent;
  EXPECT_NE(string::npos, explicitAgent.find(";pv=1.2.3;")) << explicitAgent;
  EXPECT_EQ(string::npos, explicitAgent.find("f=")) << explicitAgent;

  Models::Config localConfig = receiverConfig(server, "", false);
  localConfig.deleteEndpoint();
  Phase2ProductClient localProduct(localConfig, server.endpoint());
  localProduct.doRequest(requestParams(false), request, runtime);
  const string localAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, localAgent.find(";ep=l;")) << localAgent;
  EXPECT_NE(string::npos, localAgent.find(";pv=1.2.3;")) << localAgent;

  Models::Config legacyConfig = receiverConfig(server, "", false);
  UnmarkedProductClient legacyProduct(legacyConfig);
  legacyProduct.doRequest(requestParams(false), request, runtime);
  const string legacyAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, legacyAgent.find(" acua/1.0.0 (")) << legacyAgent;
  EXPECT_NE(string::npos, legacyAgent.find(";ep=u;")) << legacyAgent;
  EXPECT_EQ(string::npos, legacyAgent.find("pv=")) << legacyAgent;

  request.setEndpointOverride(server.endpoint());
  legacyProduct.doRequest(requestParams(false), request, runtime);
  const string overrideAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, overrideAgent.find(";ep=p;")) << overrideAgent;
  EXPECT_EQ(string::npos, overrideAgent.find("pv=")) << overrideAgent;
}

TEST(UserAgentTransportTest, ExecuteReportsFinalSpiEndpointSource) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "caller", false);
  AlibabaCloud::OpenApi::Client client(config);
  auto spi = make_shared<EndpointChangingSPI>();
  client.setGatewayClient(spi);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  client.execute(requestParams(true), request, runtime);
  string agent = server.nextUserAgent();
  EXPECT_NE(string::npos, agent.find(" acua/1.0.0 (")) << agent;
  EXPECT_NE(string::npos, agent.find(";ep=u;")) << agent;
  EXPECT_NE(string::npos, agent.find(";pv=n;")) << agent;
  EXPECT_EQ(agent, spi->capturedUserAgent);
  EXPECT_EQ("kept", spi->capturedConfigurationHeader);

  auto explicitSpi = make_shared<EndpointChangingSPI>("s");
  client.setGatewayClient(explicitSpi);
  client.execute(requestParams(true), request, runtime);
  agent = server.nextUserAgent();
  EXPECT_NE(string::npos, agent.find(";ep=s;")) << agent;
  EXPECT_NE(string::npos, agent.find(";pv=n;")) << agent;
  EXPECT_NE(string::npos, agent.find("acuc/0.1 (caller)")) << agent;
  EXPECT_EQ(agent, explicitSpi->capturedUserAgent);
}

TEST(UserAgentTransportTest, ExecuteUsesProductIdAndFinalAuthoritySourceRules) {
  LocalHttpServer server;
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  Models::Config localConfig = receiverConfig(server, "", false);
  localConfig.deleteEndpoint();
  AlibabaCloud::OpenApi::Client localClient(localConfig);
  UserAgentTestAccess::setProductId(localClient, "test");
  localClient.setGatewayClient(make_shared<LocalProductEndpointSPI>(server.endpoint()));
  localClient.execute(requestParams(true), request, runtime);
  const string localAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, localAgent.find(";ep=l;")) << localAgent;

  Models::Config providedConfig = receiverConfig(server, "", false);
  AlibabaCloud::OpenApi::Client providedClient(providedConfig);
  providedClient.setGatewayClient(make_shared<EndpointChangingSPI>("p"));
  providedClient.execute(requestParams(true), request, runtime);
  const string providedAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, providedAgent.find(";ep=p;")) << providedAgent;

  Models::Config unknownConfig = receiverConfig(server, "", false);
  unknownConfig.setEndpoint("original.invalid");
  AlibabaCloud::OpenApi::Client unknownClient(unknownConfig);
  unknownClient.setGatewayClient(make_shared<ConfigurationHostSPI>(server.endpoint()));
  unknownClient.execute(requestParams(true), request, runtime);
  const string unknownAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, unknownAgent.find(";ep=u;")) << unknownAgent;
}

TEST(UserAgentTransportTest, ExecuteUsesEquivalentTransportAuthorityAndPreservesGatewayUserAgent) {
  LocalHttpServer server;
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;
  const string localhost = "localhost" + server.endpoint().substr(server.endpoint().find(':'));

  Models::Config equivalentConfig = receiverConfig(server, "", false);
  equivalentConfig.setEndpoint("original.invalid");
  AlibabaCloud::OpenApi::Client equivalentClient(equivalentConfig);
  string upperLocalhost = localhost;
  transform(upperLocalhost.begin(), upperLocalhost.end(), upperLocalhost.begin(), ::toupper);
  equivalentClient.setGatewayClient(make_shared<FinalAuthorityRegressionSPI>(localhost, upperLocalhost, true, "p"));
  equivalentClient.execute(requestParams(true), request, runtime);
  const string equivalentAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, equivalentAgent.find(";ep=p;")) << equivalentAgent;

  Models::Config emptyConfig = receiverConfig(server, "", false);
  emptyConfig.deleteEndpoint();
  Phase2ProductClient emptyClient(emptyConfig);
  emptyClient.setMetadataKeys({{"endpointSource", "l"}, {"productVersion", "1.2.3"}});
  emptyClient.setGatewayClient(make_shared<FinalAuthorityRegressionSPI>(server.endpoint(), "", true));
  emptyClient.execute(requestParams(true), request, runtime);
  const string emptyAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, emptyAgent.find(";ep=u;")) << emptyAgent;

  Models::Config dualConfig = receiverConfig(server, "", false);
  dualConfig.setEndpoint("original.invalid");
  AlibabaCloud::OpenApi::Client dualClient(dualConfig);
  dualClient.setGatewayClient(make_shared<FinalAuthorityRegressionSPI>(
      server.endpoint(), "stale.invalid", true, "s", "", "", true));
  dualClient.execute(requestParams(true), request, runtime);
  const string dualAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, dualAgent.find(";ep=u;")) << dualAgent;

  const string gatewayUserAgent = "gateway-config acua/1.0.0 (ep=p;pv=n)";
  Models::Config customConfig = receiverConfig(server, "", false);
  customConfig.setEndpoint("original.invalid");
  AlibabaCloud::OpenApi::Client customClient(customConfig);
  customClient.setGatewayClient(make_shared<FinalAuthorityRegressionSPI>(
      server.endpoint(), "", false, "", gatewayUserAgent));
  customClient.execute(requestParams(true), request, runtime);
  EXPECT_EQ(gatewayUserAgent, server.nextUserAgent());

  auto mixedSpi = make_shared<FinalAuthorityRegressionSPI>(
      server.endpoint(), "", false, "", "", gatewayUserAgent);
  AlibabaCloud::OpenApi::Client mixedClient(customConfig);
  mixedClient.setGatewayClient(mixedSpi);
  mixedClient.execute(requestParams(true), request, runtime);
  server.nextUserAgent();
  EXPECT_EQ(gatewayUserAgent, mixedSpi->responseGatewayUserAgent);
}

TEST(UserAgentTransportTest, ExecuteRejectsInheritedLocationSourceWithoutSharedMapMutation) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "caller", false);
  Phase2ProductClient client(config);
  client.setEndpointSourceForTest("s");
  auto spi = make_shared<EndpointChangingSPI>();
  client.setGatewayClient(spi);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  client.execute(requestParams(true), request, runtime);
  const string agent = server.nextUserAgent();
  EXPECT_NE(string::npos, agent.find(";ep=u;")) << agent;
  EXPECT_NE(string::npos, agent.find(";pv=1.2.3;")) << agent;
  EXPECT_EQ("s", client.endpointSourceForTest());

  auto explicitSpi = make_shared<EndpointChangingSPI>("s");
  client.setGatewayClient(explicitSpi);
  client.execute(requestParams(true), request, runtime);
  const string explicitAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, explicitAgent.find(";ep=s;")) << explicitAgent;
  EXPECT_EQ("s", client.endpointSourceForTest());
}

TEST(UserAgentTransportTest, ExecuteUsesOnlyExplicitValidSourceWhenSpiKeepsEndpoint) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "caller", false);
  Phase2ProductClient client(config);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  client.setGatewayClient(make_shared<EndpointSourceOnlySPI>("l"));
  client.execute(requestParams(true), request, runtime);
  const string locationAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, locationAgent.find(";ep=l;")) << locationAgent;
  EXPECT_NE(string::npos, locationAgent.find(";pv=1.2.3;")) << locationAgent;

  client.setGatewayClient(make_shared<EndpointSourceOnlySPI>("inherited"));
  client.execute(requestParams(true), request, runtime);
  const string invalidAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, invalidAgent.find(";ep=u;")) << invalidAgent;

  request.setEndpointOverride(server.endpoint());
  client.setGatewayClient(make_shared<EndpointSourceOnlySPI>("l"));
  client.execute(requestParams(true), request, runtime);
  const string overrideAgent = server.nextUserAgent();
  EXPECT_NE(string::npos, overrideAgent.find(";ep=p;")) << overrideAgent;
}

// execute freezes one credential acquisition before building the UA and hands
// that frozen snapshot to custom SPI gateways, so non-POP gateways can sign and
// report cp from the same snapshot without a second acquisition.
TEST(UserAgentTransportTest, ExecuteWithCustomSpiUsesFrozenCredentialSnapshot) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "CppDemo", false);
  AlibabaCloud::Credentials::Models::CredentialModel model;
  model.setType("sts").setAccessKeyId("snap-ak").setAccessKeySecret("snap-sk")
      .setSecurityToken("snap-token");
  auto provider = make_shared<CountingCredentialProvider>(model);
  config.setCredential(make_shared<AlibabaCloud::Credentials::Client>(provider));
  AlibabaCloud::OpenApi::Client client(config);
  auto spi = make_shared<CapturingCustomSPI>();
  client.setGatewayClient(spi);
  Models::Params params = requestParams(true);
  params.setAuthType("AK");
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  auto result = client.execute(params, request, runtime);
  EXPECT_EQ(200, result.value("statusCode", 0));
  EXPECT_EQ(1, provider->acquisitions());
  EXPECT_TRUE(spi->sawCredential);
  EXPECT_EQ("snap-ak", spi->firstModel.getAccessKeyId());
  EXPECT_EQ("snap-token", spi->secondModel.getSecurityToken());
  const string ua = server.nextUserAgent();
  EXPECT_EQ(spi->capturedUserAgent, ua);
  EXPECT_EQ(spi->capturedHeader, ua);
  EXPECT_NE(string::npos, ua.find(";cp=u,t;")) << ua;
  EXPECT_NE(string::npos, ua.find(";ac=n;")) << ua;
}

// The built-in POP gateway also signs with the frozen execute snapshot exactly
// once and reports its cp on the wire.
TEST(UserAgentTransportTest, ExecuteWithPopUsesFrozenCredentialSnapshot) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "CppDemo", false);
  AlibabaCloud::Credentials::Models::CredentialModel model;
  model.setType("sts").setAccessKeyId("snap-ak").setAccessKeySecret("snap-sk")
      .setSecurityToken("snap-token");
  auto provider = make_shared<CountingCredentialProvider>(model);
  config.setCredential(make_shared<AlibabaCloud::Credentials::Client>(provider));
  AlibabaCloud::OpenApi::Client client(config);
  client.setGatewayClient(make_shared<AlibabaCloud::Gateway::POP>());
  Models::Params params = requestParams(false);
  params.setAuthType("AK");
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  auto result = client.execute(params, request, runtime);
  EXPECT_EQ(200, result.value("statusCode", 0));
  EXPECT_EQ(1, provider->acquisitions());
  const string ua = server.nextUserAgent();
  EXPECT_NE(string::npos, ua.find(";cp=u,t;")) << ua;
  EXPECT_NE(string::npos, ua.find(";ac=n;")) << ua;
}

// Disabling the insights keeps the legacy User-Agent on the wire.
TEST(UserAgentTransportTest, DisabledSwitchSendsLegacyHeader) {
  LocalHttpServer server;
  const string caller = "AlibabaCloud/1.0 CppDemo";
  Models::Config config = receiverConfig(server, caller, true);
  AlibabaCloud::OpenApi::Client client(config);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  client.doRequest(requestParams(false), request, runtime);
  EXPECT_EQ(Utils::getUserAgent(caller), server.nextUserAgent());
}

// Caller content is escaped exactly once on the wire.
TEST(UserAgentTransportTest, CallerContentEscapedOnWire) {
  LocalHttpServer server;
  const string caller = "team/blue (test);a=d 100%\\";
  Models::Config config = receiverConfig(server, caller, false);
  AlibabaCloud::OpenApi::Client client(config);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  client.doRequest(requestParams(false), request, runtime);
  EXPECT_EQ(UserAgentTestAccess::getUserAgentValueWithMetadata(caller, false, "n", "anonymous", "", "p", "n"),
            server.nextUserAgent());
}

// A direct Config access key must report the parameter source and sync entry.
TEST(UserAgentTransportTest, DirectConfigAccessKeyDegradesToType) {
  LocalHttpServer server;
  const string caller = "CppDemo";
  Models::Config config = receiverConfig(server, caller, false);
  config.setAccessKeyId("test-ak");
  config.setAccessKeySecret("test-secret");
  AlibabaCloud::OpenApi::Client client(config);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

#ifdef OPENAPI_TEST_HAS_CREDENTIAL_PATH
  const string expect = UserAgentTestAccess::getUserAgentValueWithMetadata(caller, false, "n", "access_key", "p,a", "p", "n");
  ASSERT_NE(string::npos, expect.find(";ac=n;cp=p,a;")) << expect;
  EXPECT_EQ(string::npos, expect.find("cp=u,a")) << expect;
#else
  const string expect = UserAgentTestAccess::getUserAgentValueWithMetadata(caller, false, "n", "access_key", "", "p", "n");
  ASSERT_NE(string::npos, expect.find(";ac=n;cp=u,a;")) << expect;
  EXPECT_EQ(string::npos, expect.find("cp=p,")) << expect;
#endif

  Models::Params params = requestParams(false);
  params.setAuthType("AK");
  client.doRequest(params, request, runtime);
  EXPECT_EQ(expect, server.nextUserAgent());

  client.doRPCRequest("DescribeTest", "2020-01-01", "http", "POST", "AK", "json", request, runtime);
  EXPECT_EQ(expect, server.nextUserAgent());
}

TEST(UserAgentTransportTest, ReplacedCredentialWithoutProviderNameOmitsDiagnosticHeader) {
  class NamelessProvider : public AlibabaCloud::Credentials::Provider {
   public:
    AlibabaCloud::Credentials::Models::CredentialModel getCredential() const override {
      AlibabaCloud::Credentials::Models::CredentialModel credential;
      credential.setType("access_key");
      credential.setAccessKeyId("ak");
      credential.setAccessKeySecret("secret");
      return credential;
    }

    string getProviderName() const override { return ""; }
  };

  class ClientWithReplacementCredential : public AlibabaCloud::OpenApi::Client {
   public:
    explicit ClientWithReplacementCredential(Models::Config &config) : Client(config) {
      _credential = make_shared<AlibabaCloud::Credentials::Client>(make_shared<NamelessProvider>());
    }
  };

  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "CppDemo", false);
  config.setAccessKeyId("configured-ak");
  config.setAccessKeySecret("configured-secret");
  ClientWithReplacementCredential client(config);
  Models::Params params = requestParams(false);
  params.setAuthType("AK");
  client.doRequest(params, Models::OpenApiRequest(), Darabonba::RuntimeOptions());
  EXPECT_NE(string::npos, server.nextUserAgent().find(";cp=u,a;"));
  EXPECT_FALSE(server.sawCredentialProviderHeader());
}

// An anonymous request reports no credential; injected tokens stay visible.
TEST(UserAgentTransportTest, AnonymousReportsNoCredentialAndInjectedTokens) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "CppDemo", false);
  config.setAccessKeyId("test-ak");
  config.setAccessKeySecret("test-secret");
  AlibabaCloud::OpenApi::Client client(config);
  Darabonba::RuntimeOptions runtime;

  Models::OpenApiRequest request;
  client.doRequest(requestParams(false), request, runtime);
  const string anonymous = server.nextUserAgent();
  EXPECT_NE(string::npos, anonymous.find(";cp=n;")) << anonymous;
  EXPECT_EQ(string::npos, anonymous.find("cp=p")) << anonymous;
  EXPECT_EQ(string::npos, anonymous.find("cp=u")) << anonymous;

  Models::OpenApiRequest bearer;
  bearer.setHeaders(map<string, string>{{"Authorization", "Bearer caller-token"}});
  client.doRequest(requestParams(false), bearer, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";cp=u,b;"));

  Models::OpenApiRequest idToken;
  idToken.setHeaders(map<string, string>{{"x-acs-zero-trust-idtoken", "id-token"}});
  client.doRequest(requestParams(false), idToken, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";cp=u,d;"));
}

namespace {

using CredentialsClient = AlibabaCloud::Credentials::Client;
using CredentialsConfig = AlibabaCloud::Credentials::Models::Config;

shared_ptr<CredentialsClient> credentialClientFrom(shared_ptr<AlibabaCloud::Credentials::Provider> provider) {
  return make_shared<CredentialsClient>(provider);
}

// The final User-Agent must reuse the acquisition path captured by the same
// snapshot that produced the signing material, with no extra acquisition.
string sendWithCredential(const shared_ptr<CredentialsClient> &credential, LocalHttpServer &apiServer) {
  Models::Config config = receiverConfig(apiServer, "CppDemo", false);
  config.setCredential(credential);
  AlibabaCloud::OpenApi::Client client(config);
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;
  Models::Params params = requestParams(false);
  params.setAuthType("AK");
  client.doRequest(params, request, runtime);
  return apiServer.nextUserAgent();
}

} // namespace

// env AK -> AssumeRole: the snapshot reports e,a,r,t.
// These cases need the credentials snapshot API introduced with credentialPath;
// skip them when building against a released credentials package.
#ifdef OPENAPI_TEST_HAS_CREDENTIAL_PATH
TEST(UserAgentTransportTest, SnapshotReportsRamRoleArnEnvironmentAccessKey) {
  LocalHttpServer credentialServer;
  credentialServer.setPayload(stsCredentialsPayload());
  LocalHttpServer apiServer;

  auto inner = make_shared<AlibabaCloud::Credentials::AccessKeyProvider>(
      "test-ak", "test-secret", AlibabaCloud::Credentials::CredentialPath::SOURCE_ENV);
  auto provider = make_shared<AlibabaCloud::Credentials::RamRoleArnProvider>(
      inner, "acs:ram::100:role/demo", "session", nullptr, 3600, "cn-hangzhou",
      "http://" + credentialServer.endpoint(),
      AlibabaCloud::Credentials::StaleValueBehavior::STRICT_,
      make_shared<AlibabaCloud::Credentials::OneCallerBlocksPrefetch>());

  const string ua = sendWithCredential(credentialClientFrom(provider), apiServer);
  EXPECT_NE(string::npos, ua.find(";cp=e,a,r,t;")) << ua;
  EXPECT_EQ(size_t(1), credentialServer.requestCount());
}

// env STS -> AssumeRole keeps the inner type: e,t,r,t.
TEST(UserAgentTransportTest, SnapshotReportsRamRoleArnEnvironmentSts) {
  LocalHttpServer credentialServer;
  credentialServer.setPayload(stsCredentialsPayload());
  LocalHttpServer apiServer;

  auto inner = make_shared<AlibabaCloud::Credentials::StsProvider>(
      "test-ak", "test-secret", "inner-token", AlibabaCloud::Credentials::CredentialPath::SOURCE_ENV);
  auto provider = make_shared<AlibabaCloud::Credentials::RamRoleArnProvider>(
      inner, "acs:ram::100:role/demo", "session", nullptr, 3600, "cn-hangzhou",
      "http://" + credentialServer.endpoint(),
      AlibabaCloud::Credentials::StaleValueBehavior::STRICT_,
      make_shared<AlibabaCloud::Credentials::OneCallerBlocksPrefetch>());

  const string ua = sendWithCredential(credentialClientFrom(provider), apiServer);
  EXPECT_NE(string::npos, ua.find(";cp=e,t,r,t;")) << ua;
  EXPECT_EQ(size_t(1), credentialServer.requestCount());
}

// env OIDC token -> AssumeRoleWithOIDC: e,w,t.
TEST(UserAgentTransportTest, SnapshotReportsOidcRoleArnEnvironmentToken) {
  ScopedEnv oidcToken("ALIBABA_CLOUD_OIDC_TOKEN", "env-oidc-token");
  LocalHttpServer credentialServer;
  credentialServer.setPayload(stsCredentialsPayload());
  LocalHttpServer apiServer;

  auto credentialConfig = make_shared<CredentialsConfig>();
  credentialConfig->setRoleArn("acs:ram::100:role/demo");
  credentialConfig->setOidcProviderArn("acs:ram::100:oidc-provider/demo");
  credentialConfig->setStsEndpoint("http://" + credentialServer.endpoint());
  auto provider = make_shared<AlibabaCloud::Credentials::OIDCRoleArnProvider>(
      credentialConfig, AlibabaCloud::Credentials::StaleValueBehavior::STRICT_,
      make_shared<AlibabaCloud::Credentials::OneCallerBlocksPrefetch>());

  const string ua = sendWithCredential(credentialClientFrom(provider), apiServer);
  EXPECT_NE(string::npos, ua.find(";cp=e,w,t;")) << ua;
  EXPECT_EQ(size_t(1), credentialServer.requestCount());
}
#endif // OPENAPI_TEST_HAS_CREDENTIAL_PATH
#endif

// Product clients reach the upload helper through inheritance.
class OSSPrivateLinkProductClient : public AlibabaCloud::OpenApi::Client {
 public:
  explicit OSSPrivateLinkProductClient(Models::Config &config) : Client(config) {}

  Darabonba::Json upload(const string &url, const string &bucketName, const Darabonba::Json &form,
                         const Darabonba::RuntimeOptions &runtime) {
    return postOSSObjectWithURL(url, bucketName, form, runtime);
  }
  void useGeneratedLocationMetadata() {
    auto keys = _attributeMap.getKey();
    keys["endpointSource"] = "l";
    keys["productVersion"] = "1.2.3";
    _attributeMap.setKey(keys);
  }
};

// OSS PrivateLink upload keeps the caller endpoint as Host and appends the
// bucket to the path; the request must reach exactly one loopback endpoint.
// The baseline URL parsing keeps host and port apart and the Host header only
// carries the host, so the request routes through a local forward proxy to a
// loopback server instead of relying on a non-default URL port.
TEST(OSSPrivateURLTest, PreservesHostAndPathOnWire) {
  LocalHttpServer server;
  server.setPayload("<PostResponse><Key>dir/file.bin</Key></PostResponse>");
  Models::Config config = receiverConfig(server, "CppDemo", false);
  OSSPrivateLinkProductClient client(config);
  client.useGeneratedLocationMetadata();
  Darabonba::Json form = Darabonba::Json::object();
  form["host"] = "oss-cn-hangzhou.aliyuncs.com";
  form["OSSAccessKeyId"] = "test-id";
  form["policy"] = "test-policy";
  form["Signature"] = "test-signature";
  form["key"] = "dir/file.bin";
  form["success_action_status"] = "201";
  Darabonba::RuntimeOptions runtime;
  runtime.setHttpProxy(server.proxyUrl());

  for (const string &prefix : {string(""), string("/"), string("/proxy"), string("/proxy/")}) {
    const string url = "http://oss-private.invalid" + prefix;
    client.upload(url, "test-bucket", form, runtime);
    EXPECT_EQ("oss-private.invalid", server.nextHost());
    const string expect = (prefix == "/" || prefix == "/proxy/")
                              ? prefix + "test-bucket/"
                              : prefix + "/test-bucket/";
    EXPECT_EQ("http://oss-private.invalid" + expect, server.nextTarget());
    const string userAgent = server.nextUserAgent();
    EXPECT_NE(string::npos, userAgent.find(" acua/1.0.0 (")) << userAgent;
    EXPECT_NE(string::npos, userAgent.find(";ep=p;")) << userAgent;
    EXPECT_NE(string::npos, userAgent.find(";pv=1.2.3;")) << userAgent;
  }
  EXPECT_EQ(size_t(4), server.requestCount());
}

// Invalid endpoints fail before any transport call and keep the baseline error.
TEST(OSSPrivateURLTest, InvalidURLsFailBeforeTransport) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "CppDemo", false);
  OSSPrivateLinkProductClient client(config);
  Darabonba::Json form = Darabonba::Json::object();
  form["key"] = "dir/file.bin";
  Darabonba::RuntimeOptions runtime;

  for (const string &url : {string(""), string("example.com"), string("ftp://example.com"),
                            string("http://user@example.com"), string("http://example.com/?a=b"),
                            string("http://example.com?"), string("http://example.com/#fragment")}) {
    try {
      client.upload(url, "test-bucket", form, runtime);
      FAIL() << "expected an invalid URL error for " << url;
    } catch (const AlibabaCloud::OpenApi::Exceptions::ClientException &ex) {
      EXPECT_EQ("InvalidOSSPrivateUrl", ex.code()) << url;
    }
  }
  EXPECT_EQ(size_t(0), server.requestCount());
}

// The OSS error body keeps the baseline mapping of code, status and identifiers.
TEST(OSSPrivateURLTest, ErrorXMLKeepsCodeAndIdentifiers) {
  LocalHttpServer server;
  server.setStatus(403);
  server.setPayload("<Error><Code>AccessDenied</Code><Message>denied</Message>"
                    "<RequestId>req-id</RequestId><HostId>host-id</HostId></Error>");
  Models::Config config = receiverConfig(server, "CppDemo", false);
  OSSPrivateLinkProductClient client(config);
  Darabonba::Json form = Darabonba::Json::object();
  form["key"] = "dir/file.bin";
  Darabonba::RuntimeOptions runtime;
  runtime.setHttpProxy(server.proxyUrl());

  try {
    client.upload("http://oss-private.invalid/errors", "test-bucket", form, runtime);
    FAIL() << "expected the OSS error";
  } catch (const AlibabaCloud::OpenApi::Exceptions::ClientException &ex) {
    EXPECT_EQ("AccessDenied", ex.code());
    EXPECT_EQ("denied", ex.message());
    EXPECT_EQ(int64_t(403), ex.statusCode());
  }
  EXPECT_EQ(size_t(1), server.requestCount());
}

TEST(UserAgentValueTest, MetadataWrappersPreserveFallbacksAndExistingBlocks) {
  map<string, string> headers;
  UserAgentTestAccess::applyUserAgentWithMetadata(
      headers, "client", "configured", false, "n", "access_key", "p,t", "", "");
  EXPECT_EQ(string::npos, headers["user-agent"].find(" acua/1.0.0 ("));

  headers.clear();
  UserAgentTestAccess::applyUserAgentWithMetadata(
      headers, "client acua/1.0.0 (ep=p;pv=1.2.3)", "configured", false, "n", "access_key", "p,t", "s", "2.3.4");
  const auto firstBlock = headers["user-agent"].find(" acua/1.0.0 (");
  EXPECT_NE(string::npos, firstBlock);
  EXPECT_EQ(string::npos, headers["user-agent"].find(" acua/1.0.0 (", firstBlock + 1));
  EXPECT_NE(string::npos, headers["user-agent"].find(";ep=s;"));
  EXPECT_NE(string::npos, headers["user-agent"].find(";d=openapi-core@" EXPECTED_CORE_VERSION ";"));
  EXPECT_NE(string::npos, headers["user-agent"].find(";pv=2.3.4;"));

  headers.clear();
  UserAgentTestAccess::applyUserAgentForAuthTypeWithSnapshotAndMetadata(
      headers, "configured", false, "n", "AK", "access_key", "p,t", "", "");
  EXPECT_EQ(string::npos, headers["user-agent"].find(" acua/1.0.0 ("));

  headers.clear();
  UserAgentTestAccess::applyUserAgentWithMetadata(
      headers, "client", "configured", true, "n", "access_key", "p,t", "p", "n");
  EXPECT_EQ("client", headers["user-agent"]);
}

class MetadataProbeClient : public AlibabaCloud::OpenApi::Client {
 public:
  explicit MetadataProbeClient(Models::Config &config) : Client(config) {}

  void setMetadataKeys(const map<string, string> &keys) {
    _attributeMap.setKey(keys);
  }
};

TEST(UserAgentTransportTest, MetadataUsesOverridesAndOnlyConfirmedValues) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "CppDemo", false);
  MetadataProbeClient client(config);

  client.setMetadataKeys({});
  EXPECT_EQ(make_pair(string("u"), string("")), UserAgentTestAccess::clientMetadata(client));

  client.setMetadataKeys({{"endpointSource", "invalid"}, {"productVersion", ""}});
  EXPECT_EQ(make_pair(string("u"), string("")), UserAgentTestAccess::clientMetadata(client));

  client.setMetadataKeys({{"endpointSource", "s"}, {"productVersion", "1.2.3"}});
  EXPECT_EQ(make_pair(string("s"), string("1.2.3")), UserAgentTestAccess::clientMetadata(client));

  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;
  request.setEndpointOverride(server.endpoint());
  client.doRPCRequest("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "json", request, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=p;"));
}

TEST(UserAgentTransportTest, EveryPublicRequestEntryCarriesConfirmedMetadata) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "CppDemo", false);
  MetadataProbeClient client(config);
  client.setMetadataKeys({{"endpointSource", "s"}, {"productVersion", "1.2.3"}});
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  const auto expectMetadata = [&](const string &agent) {
    EXPECT_NE(string::npos, agent.find(" acua/1.0.0 (")) << agent;
    EXPECT_NE(string::npos, agent.find(";ep=s;")) << agent;
    EXPECT_NE(string::npos, agent.find(";pv=1.2.3;")) << agent;
  };

  client.doRPCRequest("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "json", request, runtime);
  expectMetadata(server.nextUserAgent());
  client.doROARequest("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "/", "json", request, runtime);
  expectMetadata(server.nextUserAgent());
  client.doROARequestWithForm("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "/", "json", request, runtime);
  expectMetadata(server.nextUserAgent());
  client.doRequest(requestParams(false), request, runtime);
  expectMetadata(server.nextUserAgent());
  client.setGatewayClient(make_shared<AlibabaCloud::Gateway::POP>());
  client.execute(requestParams(true), request, runtime);
  expectMetadata(server.nextUserAgent());
  EXPECT_EQ(size_t(5), server.requestCount());
}

TEST(UserAgentTransportTest, MetadataEnumeratesSourceAndOverrideBranches) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "CppDemo", false);
  MetadataProbeClient client(config);
  for (const string &source : {"p", "l", "s", "u", "invalid"}) {
    client.setMetadataKeys({{"endpointSource", source}, {"productVersion", "1.2.3"}});
    Models::OpenApiRequest request;
    Darabonba::RuntimeOptions runtime;
    client.doRPCRequest("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "json", request, runtime);
    const string expected = source == "invalid" ? "u" : source;
    EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=" + expected + ";")) << source;
  }

  client.setMetadataKeys({{"endpointSource", "l"}, {"productVersion", "1.2.3"}});
  Models::OpenApiRequest emptyOverride;
  Darabonba::RuntimeOptions emptyRuntime;
  emptyOverride.setEndpointOverride("");
  client.doRPCRequest("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "json", emptyOverride, emptyRuntime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=l;"));

  Models::OpenApiRequest overrideRequest;
  Darabonba::RuntimeOptions overrideRuntime;
  overrideRequest.setEndpointOverride(server.endpoint());
  client.doRPCRequest("DescribeTest", "2020-01-01", "http", "POST", "Anonymous", "json", overrideRequest, overrideRuntime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=p;"));

  Models::Config emptyEndpoint;
  emptyEndpoint.setEndpoint("");
  MetadataProbeClient emptyClient(emptyEndpoint);
  EXPECT_EQ(make_pair(string("u"), string("n")), UserAgentTestAccess::clientMetadata(emptyClient));
}

TEST(UserAgentTransportTest, PublicEntriesCoverCredentialAndSpiBranches) {
  LocalHttpServer server;
  Models::Config config = receiverConfig(server, "CppDemo", false);
  AlibabaCloud::Credentials::Models::CredentialModel credential;
  credential.setType("access_key");
  credential.setAccessKeyId("ak");
  credential.setAccessKeySecret("secret");
  config.setCredential(make_shared<AlibabaCloud::Credentials::Client>(
      make_shared<CountingCredentialProvider>(credential)));
  MetadataProbeClient client(config);
  client.setMetadataKeys({{"endpointSource", "s"}, {"productVersion", "1.2.3"}});
  Models::OpenApiRequest request;
  Darabonba::RuntimeOptions runtime;

  client.doRPCRequest("DescribeTest", "2020-01-01", "http", "POST", "AK", "json", request, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=s;"));
  client.doROARequest("DescribeTest", "2020-01-01", "http", "POST", "AK", "/", "json", request, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=s;"));
  client.doROARequestWithForm("DescribeTest", "2020-01-01", "http", "POST", "AK", "/", "json", request, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=s;"));
  Models::Params params = requestParams(false);
  params.setAuthType("AK");
  client.doRequest(params, request, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=s;"));

  client.setGatewayClient(make_shared<EndpointChangingSPI>());
  client.execute(requestParams(true), request, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=u;"));

  client.setGatewayClient(make_shared<EndpointSourceOnlySPI>("l"));
  client.execute(requestParams(true), request, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=l;"));

  request.setEndpointOverride(server.endpoint());
  client.setGatewayClient(make_shared<EndpointSourceOnlySPI>("invalid"));
  client.execute(requestParams(true), request, runtime);
  EXPECT_NE(string::npos, server.nextUserAgent().find(";ep=p;"));

  client.setMetadataKeys({{"productVersion", "other"}});
  client.checkConfig(config);
  EXPECT_EQ("other", UserAgentTestAccess::clientMetadata(client).second);
}

TEST(UserAgentValueTest, MetadataWrappersCoverArgumentMatrix) {
  for (const bool disabled : {false, true}) {
    for (const auto &item : vector<pair<string, string>>{{"", ""}, {"l", ""}, {"", "2.3.4"}, {"s", "2.3.4"}}) {
      map<string, string> headers;
      UserAgentTestAccess::applyUserAgentWithMetadata(
          headers, "client acua/0.5.0 (cp=c,a)", "configured", disabled,
          "n", "access_key", "p,t", item.first, item.second);
      if (disabled) {
        EXPECT_EQ("client acua/0.5.0 (cp=c,a)", headers["user-agent"]);
      } else if (item.first.empty() && item.second.empty()) {
        EXPECT_EQ(string::npos, headers["user-agent"].find(" acua/1.0.0 ("));
      } else {
        EXPECT_NE(string::npos, headers["user-agent"].find(" acua/1.0.0 ("));
      }
    }
  }

  for (const string &authType : {"AK", "Anonymous"}) {
    map<string, string> headers;
    UserAgentTestAccess::applyUserAgentForAuthTypeWithSnapshotAndMetadata(
        headers, "configured", false, "n", authType, "access_key", "p,t", "l", "2.3.4");
    EXPECT_NE(string::npos, headers["user-agent"].find(";ep=l;"));
    EXPECT_NE(string::npos, headers["user-agent"].find(";pv=2.3.4;"));
  }

  for (const bool disabled : {false, true}) {
    for (const string &caller : {"", "caller acua/0.5.0 (cp=c,a)", "caller acua/1.0.0 (ep=p;pv=1.2.3)", "bad\tcaller"}) {
      for (const auto &metadata : vector<pair<string, string>>{{"", ""}, {"l", ""}, {"s", "2.3.4"}}) {
        for (const string &authType : {"AK", "Anonymous"}) {
          map<string, string> headers = {{"User-Agent", caller}, {"x-acs-credentials-provider", "cli_profile/static_ak"}};
          UserAgentTestAccess::applyUserAgentWithMetadata(
              headers, "client", "configured", disabled, "n", "access_key", "p,t",
              metadata.first, metadata.second);
          if (disabled) {
            EXPECT_EQ(caller.empty() ? "client" : caller, headers["user-agent"]);
          } else {
            EXPECT_FALSE(headers["user-agent"].empty());
          }
          UserAgentTestAccess::applyUserAgentForAuthTypeWithSnapshotAndMetadata(
              headers, "configured", disabled, "n", authType, "access_key", "p,t",
              metadata.first, metadata.second);
          if (!disabled) {
            EXPECT_FALSE(headers["user-agent"].empty());
          }
        }
      }
    }
  }
}

int main(int argc, char **argv) {
  ::testing::InitGoogleTest(&argc, argv);
  return RUN_ALL_TESTS();
}
