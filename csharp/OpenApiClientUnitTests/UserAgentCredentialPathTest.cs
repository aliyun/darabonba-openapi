using AlibabaCloud.OpenApiClient.Internal;
using System.Threading.Tasks;
using AlibabaCloud.OpenApiClient;
using AlibabaCloud.OpenApiClient.Models;
using Aliyun.Credentials.Models;
using Aliyun.Credentials.Provider;
using OpenApiClientUnitTests.Mock;
using Xunit;
using Config = AlibabaCloud.OpenApiClient.Models.Config;
using CredentialModel = Aliyun.Credentials.Models.CredentialModel;

namespace OpenApiClientUnitTests
{
    /// <summary>
    /// Exercises the User-Agent cp field through the real request path: the path
    /// reported by the credential snapshot that signs the request must win, empty
    /// snapshots degrade to the actual auth type, anonymous requests report
    /// cp=n and every request acquires the credential exactly once.
    /// </summary>
    internal sealed class PathCredentialModel : CredentialModel
    {
        public string CredentialPath { get; set; }
    }

    public class UserAgentCredentialPathTest
    {
        [Theory]
        [InlineData("e,a,r,t")]
        [InlineData("e,t,r,t")]
        [InlineData("e,w,t")]
        public void RpcrequestReportsSnapshotCredentialPath(string credentialPath)
        {
            using (var server = new MockHttpServer())
            {
                var provider = new SnapshotCredentialProvider(Credential("sts", credentialPath, "ram_role_arn/env"));
                var client = CreateClient(server, provider);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(
                    client.CallApi(RpcParameters("AK"), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())),
                    "user-agent");

                Assert.Contains("cp=" + credentialPath, wire);
                Assert.DoesNotContain("cp=u", wire);
                Assert.Contains("acuc/0.1 (example)", wire);
                Assert.Equal(1, provider.Calls);
            }
        }

        [Fact]
        public void RoaRequestReportsSnapshotCredentialPath()
        {
            using (var server = new MockHttpServer())
            {
                server.PathContent["/test"] = "json";
                var provider = new SnapshotCredentialProvider(Credential("sts", "e,w,t", "oidc_role_arn/env"));
                var client = CreateClient(server, provider);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(
                    client.CallApi(RoaParameters("AK"), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())),
                    "user-agent");

                Assert.Contains("cp=e,w,t", wire);
                Assert.Equal(1, provider.Calls);
            }
        }

        [Theory]
        [InlineData(null)]
        [InlineData("")]
        [InlineData("   ")]
        public void EmptySnapshotDegradesToType(string snapshot)
        {
            using (var server = new MockHttpServer())
            {
                var provider = new SnapshotCredentialProvider(Credential("sts", snapshot, "ram_role_arn/env"));
                var client = CreateClient(server, provider);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(
                    client.CallApi(RpcParameters("AK"), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())),
                    "user-agent");

                Assert.Contains("cp=u,t", wire);
                Assert.DoesNotContain("cp=e,r,t", wire);
                Assert.Equal(1, provider.Calls);
            }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task ReplacedCredentialWithoutProviderNameOmitsDiagnosticHeader(bool asyncCall)
        {
            using (var server = new MockHttpServer())
            {
                var config = new Config
                {
                    Protocol = "HTTP",
                    SignatureAlgorithm = "v2",
                    Endpoint = server.Endpoint,
                    AccessKeyId = "configured-ak",
                    AccessKeySecret = "configured-secret"
                };
                var provider = new SnapshotCredentialProvider(Credential("sts", null, null));
                var client = new ClientWithReplacementCredential(config, new Aliyun.Credentials.Client(provider));
                var parameters = RpcParameters("AK");
                var request = TestFixtures.CreateOpenApiRequest();
                var runtime = TestFixtures.CreateRuntimeOptions();
                var result = asyncCall
                    ? await client.CallApiAsync(parameters, request, runtime)
                    : client.CallApi(parameters, request, runtime);

                var headers = TestFixtures.GetHeaders(result);
                Assert.Null(TestFixtures.GetHeader(headers, "x-acs-credentials-provider"));
                Assert.Contains("cp=u,t", TestFixtures.GetHeader(headers, "user-agent"));
                Assert.Equal(1, provider.Calls);
            }
        }

        [Fact]
        public void AnonymousRequestReportsCpWithoutAcquisition()
        {
            using (var server = new MockHttpServer())
            {
                var provider = new SnapshotCredentialProvider(Credential("sts", "e,a,r,t", "ram_role_arn/env"));
                var client = CreateClient(server, provider);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(
                    client.CallApi(RpcParameters("Anonymous"), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())),
                    "user-agent");

                Assert.Contains("cp=n", wire);
                Assert.DoesNotContain("cp=e,a,r,t", wire);
                Assert.Equal(0, provider.Calls);
            }
        }

        [Fact]
        public void SnapshotPathWinsAndEmptyDegradesToType()
        {
            Assert.Equal("e,a,r,t", UseragentClient.UserAgentCredentialPathWithSnapshot("sts", "ram_role_arn/env", "e,a,r,t"));
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPathWithSnapshot("sts", "ram_role_arn/env", " e,a,r,t "));
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPathWithSnapshot("sts", "ram_role_arn/env", " "));
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPathWithSnapshot("sts", "ram_role_arn/env", null));
            Assert.Equal("u,a", UseragentClient.UserAgentCredentialPathWithSnapshot("access_key", "static_ak", null));
            Assert.Equal("n", UseragentClient.UserAgentCredentialPathWithSnapshot("anonymous", null, null));
            Assert.Equal("n", UseragentClient.UserAgentCredentialPathWithSnapshot("anonymous", "ram_role_arn/env", "e,a,r,t"));
        }

        [Fact]
        public async Task AsyncCallApiReportsSnapshotCredentialPathOnce()
        {
            using (var server = new MockHttpServer())
            {
                var provider = new SnapshotCredentialProvider(Credential("sts", "e,w,t", "oidc_role_arn/env"));
                var client = CreateClient(server, provider);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(
                    await client.CallApiAsync(RpcParameters("AK"), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())),
                    "user-agent");

                Assert.Contains("ac=y;cp=e,w,t", wire);
                Assert.Equal(1, provider.Calls);
            }
        }

        [Fact]
        public async Task AsyncAnonymousRequestReportsCpWithoutAcquisition()
        {
            using (var server = new MockHttpServer())
            {
                var provider = new SnapshotCredentialProvider(Credential("sts", "e,w,t", "oidc_role_arn/env"));
                var client = CreateClient(server, provider);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(
                    await client.CallApiAsync(RpcParameters("Anonymous"), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())),
                    "user-agent");

                Assert.Contains("ac=y;cp=n", wire);
                Assert.Equal(0, provider.Calls);
            }
        }

        [Fact]
        public void V4ExecuteReportsSnapshotCredentialPath()
        {
            using (var server = new MockHttpServer())
            {
                var provider = new SnapshotCredentialProvider(Credential("sts", "e,a,r,t", "ram_role_arn/env"));
                var client = CreateV4Client(server, provider);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(
                    client.CallApi(RpcParameters("AK"), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())),
                    "user-agent");

                Assert.Contains("ac=n;cp=e,a,r,t", wire);
                Assert.Equal(1, provider.Calls);
            }
        }

        [Fact]
        public async Task V4ExecuteAsyncReportsSnapshotCredentialPathOnce()
        {
            using (var server = new MockHttpServer())
            {
                var provider = new SnapshotCredentialProvider(Credential("sts", "e,a,r,t", "ram_role_arn/env"));
                var client = CreateV4Client(server, provider);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(
                    await client.CallApiAsync(RpcParameters("AK"), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())),
                    "user-agent");

                Assert.Contains("ac=y;cp=e,a,r,t", wire);
                Assert.Equal(1, provider.Calls);
            }
        }

        [Fact]
        public void V4ExecuteAnonymousReportsCpWithoutAcquisition()
        {
            using (var server = new MockHttpServer())
            {
                var provider = new SnapshotCredentialProvider(Credential("sts", "e,a,r,t", "ram_role_arn/env"));
                var client = CreateV4Client(server, provider);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(
                    client.CallApi(RpcParameters("Anonymous"), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())),
                    "user-agent");

                Assert.Contains("ac=n;cp=n", wire);
                Assert.DoesNotContain("cp=e,a,r,t", wire);
                Assert.Equal(0, provider.Calls);
            }
        }

        [Fact]
        public void SnapshotHelpersReadFrozenClientWithoutExtraAcquisition()
        {
            var provider = new SnapshotCredentialProvider(Credential("sts", "e,w,t", "oidc_role_arn/env"));
            var credential = new Aliyun.Credentials.Client(provider);

            Assert.Null(UseragentClient.CredentialPathOf(null));
            Assert.Equal("", UseragentClient.CredentialSnapshotType(null));
            Assert.Equal("", UseragentClient.CredentialSnapshotType(new object()));
            Assert.Equal("e,w,t", UseragentClient.CredentialPathOf(Credential("sts", "e,w,t", "oidc_role_arn/env")));
            Assert.Equal("sts", UseragentClient.CredentialSnapshotType(Credential("sts", "e,w,t", "oidc_role_arn/env")));

            var snapshot = UseragentClient.CredentialSnapshot(credential, "AK");
            Assert.Equal(1, provider.Calls);
            Assert.Equal("e,w,t", UseragentClient.CredentialPathOf(snapshot));
            Assert.Equal("sts", UseragentClient.CredentialSnapshotType(snapshot));
            Assert.Equal(1, provider.Calls);
        }

        [Fact]
        public void SnapshotAsyncHelperReturnsFrozenClientOnce()
        {
            var provider = new SnapshotCredentialProvider(Credential("sts", "e,a,r,t", "ram_role_arn/env"));
            var credential = new Aliyun.Credentials.Client(provider);

            var snapshot = UseragentClient.CredentialSnapshotAsync(credential, "AK").GetAwaiter().GetResult();
            Assert.Equal("e,a,r,t", UseragentClient.CredentialPathOf(snapshot));
            Assert.Equal(1, provider.Calls);

            var anonymous = UseragentClient.CredentialSnapshotAsync(credential, "Anonymous").GetAwaiter().GetResult();
            Assert.Same(credential, anonymous);
            Assert.Equal(1, provider.Calls);
        }

        private static CredentialModel Credential(string type, string credentialPath, string providerName)
        {
            return new PathCredentialModel
            {
                AccessKeyId = "ak",
                AccessKeySecret = "secret",
                SecurityToken = "token",
                Type = type,
                ProviderName = providerName,
                CredentialPath = credentialPath
            };
        }

        private static Client CreateClient(MockHttpServer server, SnapshotCredentialProvider provider)
        {
            var config = new Config
            {
                Protocol = "HTTP",
                SignatureAlgorithm = "v2",
                Endpoint = server.Endpoint,
                UserAgent = "example",
                Credential = new Aliyun.Credentials.Client(provider)
            };
            return new TestClient(config);
        }

        private static Client CreateV4Client(MockHttpServer server, SnapshotCredentialProvider provider)
        {
            var config = new Config
            {
                Protocol = "HTTP",
                SignatureVersion = "v4",
                SignatureAlgorithm = "ACS3-HMAC-SHA256",
                Endpoint = server.Endpoint,
                UserAgent = "example",
                Credential = new Aliyun.Credentials.Client(provider)
            };
            var client = new TestClient(config)
            {
                ProductId = "test",
                AttributeMap = new AlibabaCloud.GatewaySpi.Models.AttributeMap()
            };
            client.SetGatewayClient(new AlibabaCloud.GatewayPop.Client());
            return client;
        }

        private static Params RpcParameters(string authType)
        {
            return new Params
            {
                Action = "TestAPI",
                Version = "2022-06-01",
                Protocol = "HTTPS",
                Pathname = "/",
                Method = "POST",
                AuthType = authType,
                Style = "RPC",
                ReqBodyType = "formData",
                BodyType = "json"
            };
        }

        private static Params RoaParameters(string authType)
        {
            return new Params
            {
                Action = "TestAPI",
                Version = "2022-06-01",
                Protocol = "HTTPS",
                Pathname = "/test",
                Method = "POST",
                AuthType = authType,
                Style = "ROA",
                ReqBodyType = "json",
                BodyType = "json"
            };
        }

        private sealed class ClientWithReplacementCredential : Client
        {
            public ClientWithReplacementCredential(Config config, Aliyun.Credentials.Client credential) : base(config)
            {
                _credential = credential;
            }
        }

        /// <summary>
        /// Returns one immutable snapshot and counts how often the SDK acquires it.
        /// </summary>
        private sealed class SnapshotCredentialProvider : IAlibabaCloudCredentialsProvider
        {
            private readonly CredentialModel _model;

            public SnapshotCredentialProvider(CredentialModel model)
            {
                _model = model;
            }

            public int Calls { get; private set; }

            public CredentialModel GetCredentials()
            {
                Calls++;
                return _model;
            }

            public Task<CredentialModel> GetCredentialsAsync()
            {
                Calls++;
                return Task.FromResult(_model);
            }

            public string GetProviderName()
            {
                return _model.ProviderName;
            }
        }
    }
}
