using System.Collections.Generic;
using AlibabaCloud.GatewaySpi.Models;
using AlibabaCloud.OpenApiClient.Internal;
using Xunit;

namespace OpenApiClientUnitTests
{
    public class UserAgentMapHelpersTest
    {
        [Fact]
        public void CopyAttributeMapPreservesNullAndEmptyMaps()
        {
            var missing = new AttributeMap { Key = null, Attributes = null };
            var missingCopy = UseragentClient.CopyAttributeMap(missing);
            Assert.Null(missingCopy.Key);
            Assert.Null(missingCopy.Attributes);

            var empty = new AttributeMap
            {
                Key = new Dictionary<string, string>(),
                Attributes = new Dictionary<string, object>()
            };
            var emptyCopy = UseragentClient.CopyAttributeMap(empty);
            Assert.NotNull(emptyCopy.Key);
            Assert.Empty(emptyCopy.Key);
            Assert.NotNull(emptyCopy.Attributes);
            Assert.Empty(emptyCopy.Attributes);
            Assert.NotSame(empty.Key, emptyCopy.Key);
            Assert.NotSame(empty.Attributes, emptyCopy.Attributes);

            var source = new AttributeMap
            {
                Key = new Dictionary<string, string> { { "value", "original" } },
                Attributes = new Dictionary<string, object> { { "value", "original" } }
            };
            var copied = UseragentClient.CopyAttributeMap(source);
            copied.Key["value"] = "changed";
            copied.Key["added"] = "new";
            copied.Attributes["value"] = "changed";
            Assert.Equal("original", source.Key["value"]);
            Assert.False(source.Key.ContainsKey("added"));
            Assert.Equal("original", source.Attributes["value"]);
        }

        [Fact]
        public void MergeAttributeMapMergesChangesExceptEndpointSource()
        {
            var source = new AttributeMap
            {
                Key = new Dictionary<string, string>
                {
                    { "endpointSource", "l" }, { "modified", "old" },
                    { "deleted", "remove" }, { "unchanged", "same" }
                },
                Attributes = new Dictionary<string, object>
                {
                    { "modified", "old" }, { "deleted", "remove" }, { "unchanged", "same" }
                }
            };
            var before = UseragentClient.CopyAttributeMap(source);
            var request = UseragentClient.CopyAttributeMap(source);
            request.Key["endpointSource"] = "p";
            request.Key["modified"] = "new";
            request.Key["added"] = "added";
            request.Key.Remove("deleted");
            request.Attributes["modified"] = "new";
            request.Attributes["added"] = "added";
            request.Attributes.Remove("deleted");

            UseragentClient.MergeAttributeMap(source, before, request);
            Assert.Equal("l", source.Key["endpointSource"]);
            Assert.Equal("new", source.Key["modified"]);
            Assert.Equal("added", source.Key["added"]);
            Assert.False(source.Key.ContainsKey("deleted"));
            Assert.Equal("same", source.Key["unchanged"]);
            Assert.Equal("new", source.Attributes["modified"]);
            Assert.Equal("added", source.Attributes["added"]);
            Assert.False(source.Attributes.ContainsKey("deleted"));
            Assert.Equal("same", source.Attributes["unchanged"]);
        }
    }
}
