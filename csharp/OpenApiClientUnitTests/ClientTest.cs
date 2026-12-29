using AlibabaCloud.OpenApiClient.Internal;
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using AlibabaCloud.OpenApiClient;
using AlibabaCloud.OpenApiClient.Exceptions;
using AlibabaCloud.OpenApiClient.Models;
using Darabonba.Models;
using OpenApiClientUnitTests.Mock;
using Xunit;
using TeaRuntimeOptions = AlibabaCloud.TeaUtil.Models.RuntimeOptions;

namespace OpenApiClientUnitTests
{
    public class ClientTest
    {
        private static readonly string Block =
            " " + UseragentClient.UserAgentAcuaPhase2Prefix + " (" + UseragentClient.FormatUserAgentFields(
                new Dictionary<string, string>(UseragentClient.OfficialUserAgentFields("n", "sts", "static_sts", "p,t"))
                {
                    { "ep", "u" }
                }) + ")";
        private const string RequestId = "A45EE076-334D-5012-9746-A8F828D20FD4";
        private const string InvalidCredentialsMessage =
            "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.";

        [Fact]
        public void DefaultAnyPreservesGeneratedUploadOptions()
        {
            var runtime = new TeaRuntimeOptions();
            Assert.False((bool)Client.DefaultAny(runtime.IgnoreSSL, false));
            runtime.IgnoreSSL = true;
            Assert.True((bool)Client.DefaultAny(runtime.IgnoreSSL, false));
            runtime.IgnoreSSL = false;
            Assert.False((bool)Client.DefaultAny(runtime.IgnoreSSL, true));
        }

        [Fact]
        public void DefaultAnyOnlySubstitutesNull()
        {
            var fallback = new object();
            Assert.Same(fallback, Client.DefaultAny(inputValue: null, defaultValue: fallback));
            Assert.Null(Client.DefaultAny(null, null));
            foreach (var value in new object[] { false, 0, "", new List<object>() })
            {
                Assert.Same(value, Client.DefaultAny(value, fallback));
            }
        }

        [Fact]
        public void TestUserAgentDefaultGeneratesInsights()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                config.UserAgent = "example";
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/",
                    Method = "POST",
                    AuthType = "AK",
                    Style = "RPC",
                    ReqBodyType = "formData",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                var headers = TestFixtures.GetHeaders(result);
                var wire = TestFixtures.GetHeader(headers, "user-agent");
                Assert.Equal(Utils.GetUserAgent("") + Block + " acuc/0.1 (example)", wire);
            }
        }

        [Fact]
        public void TestUserAgentDirectConfigAccessKeyReportsCredentialPath()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                config.SecurityToken = null;
                config.Type = null;
                config.UserAgent = "example";
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/",
                    Method = "POST",
                    AuthType = "AK",
                    Style = "RPC",
                    ReqBodyType = "formData",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.True(wire.Contains(";ac=n;cp=u,a;") || wire.Contains(";ac=n;cp=p,a;"), wire);
                Assert.Contains("acuc/0.1 (example)", wire);
                Assert.DoesNotContain("static_ak", wire);
            }
        }

        [Fact]
        public async Task LegacyCallApiOverloadsForwardRuntimeHeaders()
        {
            using (var server = new MockHttpServer())
            {
                var config = new Config { Protocol = "HTTP", Endpoint = server.Endpoint };
                var client = new AlibabaCloud.OpenApiClient.Client(config);
                Func<Params, OpenApiRequest, TeaRuntimeOptions, Dictionary<string, object>> call = client.CallApi;
                Func<Params, OpenApiRequest, TeaRuntimeOptions, Task<Dictionary<string, object>>> callAsync = client.CallApiAsync;
                var runtime = new TeaRuntimeOptions
                {
                    ExtendsParameters = new AlibabaCloud.TeaUtil.Models.ExtendsParameters
                    {
                        Headers = new Dictionary<string, string> { { "x-legacy-runtime", "forwarded" } }
                    }
                };
                var parameters = new Params
                {
                    Action = "TestAPI", Version = "2022-06-01", Pathname = "/", Method = "GET",
                    Protocol = "HTTP", AuthType = "Anonymous", Style = "RPC", BodyType = "json"
                };
                var request = new OpenApiRequest();
                var syncResult = call(parameters, request, runtime);
                var asyncResult = await callAsync(parameters, request, runtime);
                Assert.Equal("forwarded", TestFixtures.GetHeader(TestFixtures.GetHeaders(syncResult), "x-legacy-runtime"));
                Assert.Equal("forwarded", TestFixtures.GetHeader(TestFixtures.GetHeaders(asyncResult), "x-legacy-runtime"));
            }
        }

        [Fact]
        public void TestUserAgentDisableSwitchSendsVerbatim()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                config.UserAgent = "CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)";
                config.DisableSdkUserAgentInsights = true;
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/",
                    Method = "POST",
                    AuthType = "AK",
                    Style = "RPC",
                    ReqBodyType = "formData",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                var headers = TestFixtures.GetHeaders(result);
                Assert.Equal(Utils.GetUserAgent("CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)"),
                    TestFixtures.GetHeader(headers, "user-agent"));

                var callerRequest = TestFixtures.CreateOpenApiRequest();
                callerRequest.Headers["user-agent"] = "request-caller";
                var callerResult = client.CallApi(parameters, callerRequest, runtime);
                var callerHeaders = TestFixtures.GetHeaders(callerResult);
                Assert.Equal(Utils.GetUserAgent("request-caller"),
                    TestFixtures.GetHeader(callerHeaders, "user-agent"));
            }
        }

        [Fact]
        public void TestConfigExposesInsightsSwitchNotOfficialFields()
        {
            Assert.Null(typeof(Config).GetProperty("OfficialUserAgentFields"));
            Assert.Null(typeof(Config).GetProperty("DisableUserAgentConcat"));
            var config = new Config { DisableSdkUserAgentInsights = true };
            Assert.True(config.DisableSdkUserAgentInsights);
        }

        [Fact]
        public void TestCallApiForRPCWithV2Sign_AK_Form()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/",
                    Method = "POST",
                    AuthType = "AK",
                    Style = "RPC",
                    ReqBodyType = "formData",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                var headers = TestFixtures.GetHeaders(result);
                Assert.Equal("key1=value&key2=1&key3=True", headers["raw-body"]);
                TestFixtures.AssertQueryContains(headers["raw-query"],
                    "AccessKeyId=ak", "Action=TestAPI", "Format=json", "SecurityToken=token",
                    "SignatureMethod=HMAC-SHA1", "SignatureVersion=1.0", "Version=2022-06-01",
                    "extends-key=extends-value", "global-query=global-value", "key1=value", "key2=1", "key3=True");
                Assert.Contains("Signature=", headers["raw-query"]);
                Assert.Contains("SignatureNonce=", headers["raw-query"]);
                Assert.Contains("Timestamp=", headers["raw-query"]);
                Assert.Contains("acuc/0.1 (config.userAgent)", TestFixtures.GetHeader(headers, "user-agent"));
                Assert.Equal("global-value", TestFixtures.GetHeader(headers, "global-key"));
                Assert.Equal("2022-06-01", TestFixtures.GetHeader(headers, "x-acs-version"));
                Assert.Equal("TestAPI", TestFixtures.GetHeader(headers, "x-acs-action"));
                Assert.Equal(RequestId, TestFixtures.GetHeader(headers, "x-acs-request-id"));

                var body = TestFixtures.GetBodyMap(result);
                Assert.Equal("test", body["AppId"]);
                Assert.Equal("test", body["ClassId"]);
                Assert.Equal(200, TestFixtures.GetStatusCode(result));

                config = TestFixtures.CreateBearerTokenConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                result = client.CallApi(parameters, request, runtime);
                headers = TestFixtures.GetHeaders(result);
                TestFixtures.AssertQueryContains(headers["raw-query"],
                    "Action=TestAPI", "BearerToken=token", "Format=json", "SignatureType=BEARERTOKEN", "Version=2022-06-01",
                    "extends-key=extends-value", "key1=value", "key2=1", "key3=True");

                config = TestFixtures.CreateAnonymousConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                var ex = Assert.Throws<ClientException>(() => client.CallApi(parameters, request, runtime));
                Assert.Equal("InvalidCredentials", ex.Code);
                Assert.Equal(InvalidCredentialsMessage, ex.Message);
            }
        }

        [Fact]
        public void TestCallApiForRPCWithV2Sign_Anonymous_JSON()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/",
                    Method = "POST",
                    AuthType = "Anonymous",
                    Style = "RPC",
                    ReqBodyType = "json",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                var headers = TestFixtures.GetHeaders(result);
                Assert.Equal("key1=value&key2=1&key3=True", headers["raw-body"]);
                TestFixtures.AssertQueryContains(headers["raw-query"],
                    "Action=TestAPI", "Format=json", "Version=2022-06-01",
                    "extends-key=extends-value", "global-query=global-value", "key1=value", "key2=1", "key3=True");
                Assert.Contains("SignatureNonce=", headers["raw-query"]);
                Assert.Contains("Timestamp=", headers["raw-query"]);
                Assert.Contains("acuc/0.1 (config.userAgent)", TestFixtures.GetHeader(headers, "user-agent"));
                Assert.Equal("global-value", TestFixtures.GetHeader(headers, "global-key"));
                Assert.Equal("extends-value", TestFixtures.GetHeader(headers, "extends-key"));
                Assert.Equal(RequestId, TestFixtures.GetHeader(headers, "x-acs-request-id"));
                Assert.Equal(200, TestFixtures.GetStatusCode(result));

                client.SetRpcHeaders(new Dictionary<string, string> { { "extends-key", "test" } });
                result = client.CallApi(parameters, request, runtime);
                headers = TestFixtures.GetHeaders(result);
                Assert.Equal("test", headers["extends-key"]);
            }
        }

        [Fact]
        public void TestCallApiForROAWithV2Sign_HTTPS_AK_Form()
        {
            using (var server = new MockHttpServer())
            {
                server.PathContent["/test"] = "json";
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/test",
                    Method = "POST",
                    AuthType = "AK",
                    Style = "ROA",
                    ReqBodyType = "formData",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                var headers = TestFixtures.GetHeaders(result);
                Assert.Equal("key1=value&key2=1&key3=True", headers["raw-body"]);
                TestFixtures.AssertQueryContains(headers["raw-query"],
                    "extends-key=extends-value", "global-query=global-value", "key1=value", "key2=1", "key3=True");
                Assert.Contains("acuc/0.1 (config.userAgent)", TestFixtures.GetHeader(headers, "user-agent"));
                Assert.Contains("acs ak:", TestFixtures.GetHeader(headers, "authorization"));
                Assert.Equal("sdk", TestFixtures.GetHeader(headers, "for-test"));
                Assert.Equal("application/json", TestFixtures.GetHeader(headers, "accept"));
                Assert.Equal("HMAC-SHA1", TestFixtures.GetHeader(headers, "x-acs-signature-method"));
                Assert.Equal("ak", TestFixtures.GetHeader(headers, "x-acs-accesskey-id"));
                Assert.Equal("token", TestFixtures.GetHeader(headers, "x-acs-security-token"));
                Assert.Equal(200, TestFixtures.GetStatusCode(result));

                client.SetRpcHeaders(new Dictionary<string, string> { { "extends-key", "test" } });
                result = client.CallApi(parameters, request, runtime);
                headers = TestFixtures.GetHeaders(result);
                Assert.Equal("extends-value", headers["extends-key"]);

                config = TestFixtures.CreateBearerTokenConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                result = client.CallApi(parameters, request, runtime);
                headers = TestFixtures.GetHeaders(result);
                Assert.Equal("token", headers["x-acs-bearer-token"]);
                Assert.Equal("BEARERTOKEN", headers["x-acs-signature-type"]);

                config = TestFixtures.CreateAnonymousConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                var ex = Assert.Throws<ClientException>(() => client.CallApi(parameters, request, runtime));
                Assert.Equal("InvalidCredentials", ex.Code);

                parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/test",
                    Method = "POST",
                    AuthType = "AK",
                    Style = "ROA",
                    ReqBodyType = "json",
                    BodyType = "json"
                };
                config = TestFixtures.CreateBearerTokenConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                result = client.CallApi(parameters, request, runtime);
                Assert.Equal(200, TestFixtures.GetStatusCode(result));

                config = TestFixtures.CreateAnonymousConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                Assert.Throws<ClientException>(() => client.CallApi(parameters, request, runtime));
            }
        }

        [Fact]
        public void TestCallApiForROAWithV2Sign_Anonymous_JSON()
        {
            using (var server = new MockHttpServer())
            {
                server.PathContent["/test"] = "json";
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.SignatureAlgorithm = "v2";
                config.Endpoint = server.Endpoint;
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/test",
                    Method = "POST",
                    AuthType = "Anonymous",
                    Style = "ROA",
                    ReqBodyType = "json",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                var headers = TestFixtures.GetHeaders(result);
                Assert.Equal("{\"key1\":\"value\",\"key2\":1,\"key3\":true}", headers["raw-body"]);
                Assert.Equal(RequestId, headers["x-acs-request-id"]);
                Assert.Equal(200, TestFixtures.GetStatusCode(result));
            }
        }

        [Fact]
        public void TestCallApiForRPCWithV3Sign_AK_Form()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/",
                    Method = "POST",
                    AuthType = "AK",
                    Style = "RPC",
                    ReqBodyType = "formData",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                var headers = TestFixtures.GetHeaders(result);
                Assert.Equal("key1=value&key2=1&key3=True", headers["raw-body"]);
                Assert.Equal("sdk", headers["for-test"]);
                Assert.Equal("ak", headers["x-acs-accesskey-id"]);
                Assert.Matches(new Regex("ACS3-HMAC-SHA256 Credential=ak,.+Signature=.+"), TestFixtures.GetHeader(headers, "Authorization"));
                Assert.Equal(200, TestFixtures.GetStatusCode(result));

                config = TestFixtures.CreateBearerTokenConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                result = client.CallApi(parameters, request, runtime);
                Assert.Equal(200, TestFixtures.GetStatusCode(result));

                config = TestFixtures.CreateAnonymousConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                Assert.Throws<ClientException>(() => client.CallApi(parameters, request, runtime));
            }
        }

        [Fact]
        public void TestCallApiForRPCWithV3Sign_Anonymous_JSON()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/",
                    Method = "POST",
                    AuthType = "Anonymous",
                    Style = "RPC",
                    ReqBodyType = "json",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                var headers = TestFixtures.GetHeaders(result);
                Assert.Equal("{\"key1\":\"value\",\"key2\":1,\"key3\":true}", headers["raw-body"]);
                TestFixtures.AssertQueryContains(headers["raw-query"], "Format=json", "key1=value", "key2=1", "key3=True");
                Assert.Equal("TestAPI", TestFixtures.GetHeader(headers, "x-acs-action"));
                Assert.Equal("2022-06-01", TestFixtures.GetHeader(headers, "x-acs-version"));
                Assert.Equal(200, TestFixtures.GetStatusCode(result));
            }
        }

        [Fact]
        public void TestCallApiForROAWithV3Sign_AK_Form()
        {
            using (var server = new MockHttpServer())
            {
                server.PathContent["/test"] = "json";
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/test",
                    Method = "POST",
                    AuthType = "AK",
                    Style = "ROA",
                    ReqBodyType = "formData",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                Assert.Equal(200, TestFixtures.GetStatusCode(result));

                config = TestFixtures.CreateBearerTokenConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                result = client.CallApi(parameters, request, runtime);
                Assert.Equal(200, TestFixtures.GetStatusCode(result));

                config = TestFixtures.CreateAnonymousConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                client = new TestClient(config);
                Assert.Throws<ClientException>(() => client.CallApi(parameters, request, runtime));
            }
        }

        [Fact]
        public void TestCallApiForROAWithV3Sign_Anonymous_JSON()
        {
            using (var server = new MockHttpServer())
            {
                server.PathContent["/test"] = "json";
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                var runtime = TestFixtures.CreateRuntimeOptions();
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                var parameters = new Params
                {
                    Action = "TestAPI",
                    Version = "2022-06-01",
                    Protocol = "HTTPS",
                    Pathname = "/test",
                    Method = "POST",
                    AuthType = "Anonymous",
                    Style = "RPC",
                    ReqBodyType = "json",
                    BodyType = "json"
                };

                var result = client.CallApi(parameters, request, runtime);
                Assert.Equal(200, TestFixtures.GetStatusCode(result));
            }
        }
    }
}
