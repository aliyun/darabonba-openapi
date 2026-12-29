#include <gtest/gtest.h>
#include <alibabacloud/Utils.hpp>
#include <map>
#include <string>

namespace AlibabaCloud {
namespace OpenApi {
namespace Utils {

class UserAgentMapHelpersTestAccess : public Utils {
public:
  using Utils::copyAttributeMap;
  using Utils::mergeAttributeMap;
};

} // namespace Utils
} // namespace OpenApi
} // namespace AlibabaCloud

using namespace std;
using AlibabaCloud::OpenApi::Utils::UserAgentMapHelpersTestAccess;
using json = nlohmann::json;

TEST(UserAgentMapHelpersTest, CopyPreservesMissingAndEmptyMaps) {
  AlibabaCloud::Gateway::Models::AttributeMap missing;
  auto missingCopy = UserAgentMapHelpersTestAccess::copyAttributeMap(missing);
  EXPECT_FALSE(missingCopy.hasKey());
  EXPECT_FALSE(missingCopy.hasAttributes());

  AlibabaCloud::Gateway::Models::AttributeMap empty;
  empty.setKey(map<string, string>());
  empty.setAttributes(json::object());
  auto emptyCopy = UserAgentMapHelpersTestAccess::copyAttributeMap(empty);
  EXPECT_TRUE(emptyCopy.hasKey());
  EXPECT_TRUE(emptyCopy.getKey().empty());
  EXPECT_TRUE(emptyCopy.hasAttributes());
  EXPECT_TRUE(emptyCopy.attributes().empty());

  AlibabaCloud::Gateway::Models::AttributeMap source;
  source.setKey({{"value", "original"}});
  source.setAttributes(json{{"value", "original"}});
  auto copied = UserAgentMapHelpersTestAccess::copyAttributeMap(source);
  auto copiedKeys = copied.getKey();
  copiedKeys["value"] = "changed";
  copiedKeys["added"] = "new";
  copied.setKey(copiedKeys);
  copied.attributes()["value"] = "changed";
  EXPECT_EQ("original", source.getKey().at("value"));
  EXPECT_EQ(0u, source.getKey().count("added"));
  EXPECT_EQ("original", source.attributes().at("value"));
}

TEST(UserAgentMapHelpersTest, MergeChangesExceptEndpointSource) {
  AlibabaCloud::Gateway::Models::AttributeMap source;
  source.setKey({
      {"endpointSource", "l"}, {"modified", "old"},
      {"deleted", "remove"}, {"unchanged", "same"},
  });
  source.setAttributes(json{
      {"modified", "old"}, {"deleted", "remove"}, {"unchanged", "same"},
  });
  auto before = UserAgentMapHelpersTestAccess::copyAttributeMap(source);
  auto request = UserAgentMapHelpersTestAccess::copyAttributeMap(source);
  auto requestKeys = request.getKey();
  requestKeys["endpointSource"] = "p";
  requestKeys["modified"] = "new";
  requestKeys["added"] = "added";
  requestKeys.erase("deleted");
  request.setKey(requestKeys);
  request.attributes()["modified"] = "new";
  request.attributes()["added"] = "added";
  request.attributes().erase("deleted");

  UserAgentMapHelpersTestAccess::mergeAttributeMap(source, before, request);
  const auto mergedKeys = source.getKey();
  EXPECT_EQ("l", mergedKeys.at("endpointSource"));
  EXPECT_EQ("new", mergedKeys.at("modified"));
  EXPECT_EQ("added", mergedKeys.at("added"));
  EXPECT_EQ(0u, mergedKeys.count("deleted"));
  EXPECT_EQ("same", mergedKeys.at("unchanged"));
  EXPECT_EQ("new", source.attributes().at("modified"));
  EXPECT_EQ("added", source.attributes().at("added"));
  EXPECT_EQ(0u, source.attributes().count("deleted"));
  EXPECT_EQ("same", source.attributes().at("unchanged"));
}
