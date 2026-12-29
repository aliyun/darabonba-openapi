using AlibabaCloud.OpenApiClient.Internal;
using System;
using System.Collections.Generic;
using System.Reflection;
using System.Threading.Tasks;
using AlibabaCloud.GatewaySpi.Models;
using AlibabaCloud.OpenApiClient;
using AlibabaCloud.OpenApiClient.Models;
using OpenApiClientUnitTests.Mock;
using Xunit;

namespace OpenApiClientUnitTests
{
    public class UserAgentValueTest
    {
        private static readonly string Default = Utils.GetUserAgent(null);
        private static readonly string Block =
            " " + UseragentClient.UserAgentAcuaPrefix + " (" + UseragentClient.FormatUserAgentFields(UseragentClient.UserAgentOfficialFields) + ")";

        private static string BlockWith(string asyncCall)
        {
            var fields = UseragentClient.OfficialUserAgentFields(asyncCall, "anonymous", null);
            fields["ep"] = "u";
            return " " + UseragentClient.UserAgentAcuaPhase2Prefix + " (" +
                UseragentClient.FormatUserAgentFields(fields) + ")";
        }

        [Fact]
        public void OfficialFieldsCarryRealVersionWithoutLeadingV()
        {
            Assert.Equal("openapi-core@" + UseragentClient.OpenApiCoreVersion, UseragentClient.UserAgentOfficialFields["d"]);
            Assert.DoesNotContain("@v", UseragentClient.UserAgentOfficialFields["d"]);
            var outValue = UseragentClient.GetUserAgentValue("", null);
            Assert.Contains("d=openapi-core@" + UseragentClient.OpenApiCoreVersion, outValue);
            Assert.DoesNotContain("openapi-core@v", outValue);
        }

        [Fact]
        public void DefaultIncludesOfficialBlockAndAppendsCallerSegment()
        {
            Assert.Equal(Default + Block + " acuc/0.1 (example)", UseragentClient.GetUserAgentValue("example", null));
            Assert.Equal(Default + Block + " acuc/0.1 (example)", UseragentClient.GetUserAgentValue("example", false));
            Assert.Contains("acua/", UseragentClient.GetUserAgentValue("example", null));
        }

        [Fact]
        public void DefaultEmptyCallerKeepsPrefixAndOfficialBlock()
        {
            Assert.Equal(Default + Block, UseragentClient.GetUserAgentValue("", null));
            Assert.Equal(Default + Block, UseragentClient.GetUserAgentValue(null, false));
        }

        [Fact]
        public void DefaultKeepsCallerSpacesAndLiterals()
        {
            Assert.Equal(Default + Block + " acuc/0.1 (two  words)",
                UseragentClient.GetUserAgentValue("two  words", false));
        }

        [Fact]
        public void DefaultEscapesCallerContentOnWire()
        {
            Assert.Equal(Default + Block + " acuc/0.1 (team/blue %28test%29;a=d)",
                UseragentClient.GetUserAgentValue("team/blue (test);a=d", false));
            Assert.Equal(Default + Block + " acuc/0.1 (100%25)", UseragentClient.GetUserAgentValue("100%", false));
            Assert.Equal(Default + Block + " acuc/0.1 (a%5Cb)", UseragentClient.GetUserAgentValue("a\\b", false));
            Assert.Equal(Default + Block + " acuc/0.1 (%E8%AE%A1%E5%88%92/1)", UseragentClient.GetUserAgentValue("\u8ba1\u5212/1", false));
        }

        [Fact]
        public void DefaultEncodesCallerExactlyOnce()
        {
            Assert.Equal(Default + Block + " acuc/0.1 (a%2528b%2529)",
                UseragentClient.GetUserAgentValue("a%28b%29", false));
        }

        [Fact]
        public void AgentRulesFollowCliDetection()
        {
            var env = new Dictionary<string, string>
            {
                { "AUGMENT_AGENT", " 1 " },
                { "ALIBABA_CLOUD_OPEN_AGENT", "0" }
            };
            System.Func<string, string> read = key => env.TryGetValue(key, out var value) ? value : null;
            Assert.Equal("a,n", UseragentClient.DetectedUserAgentAgents(read));
            foreach (var value in new[] { "true", "2", "1", "\uFEFF" })
            {
                env["COPILOT_CLI"] = value;
                Assert.Equal("a,n,x", UseragentClient.DetectedUserAgentAgents(read));
            }
            env.Clear();
            env["COPILOT_CLI"] = "\u3000";
            env["AGENT"] = "\u0085";
            env["QODER_WORK_INTEGRATION_PRODUCT"] = "1";
            Assert.Equal("u", UseragentClient.DetectedUserAgentAgents(read));
            env["AGENT"] = "my-agent";
            Assert.Equal("g", UseragentClient.DetectedUserAgentAgents(read));
        }

        [Fact]
        public void CredentialPathDegradesToActualTypeWithoutSnapshot()
        {
            // Provider names are never encoded: without a signing snapshot the
            // same auth type always reports the same path.
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPath("sts", "static_sts"));
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPath("sts", "env/static_sts"));
            Assert.Equal("u,a", UseragentClient.UserAgentCredentialPath("access_key", "cli_profile/static_ak"));
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPath("sts", "ecs_ram_role"));
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPath("sts", "instance_metadata"));
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPath("sts", "env/oidc_role_arn"));
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPath("sts", null));
            Assert.Equal("n", UseragentClient.UserAgentCredentialPath("anonymous", null));
            Assert.Equal("u", UseragentClient.UserAgentCredentialPath(null, null));
            Assert.Equal("u,t", UseragentClient.OfficialUserAgentFields("n", "sts", "static_sts")["cp"]);
            Assert.Equal("e,a,r,t", UseragentClient.OfficialUserAgentFields("n", "sts", "env/ram_role_arn", "e,a,r,t")["cp"]);
        }

        [Fact]
        public void ApplyUserAgentNeverReadsProviderHeader()
        {
            string built = UseragentClient.GetUserAgentValue("example", false, "n", "sts", null);
            var headers = new Dictionary<string, string>
            {
                { "user-agent", built },
                { "x-acs-credentials-provider", "static_sts" }
            };
            UseragentClient.ApplyUserAgent(headers, built, "configured/1", false, "n", "sts");
            Assert.Contains("cp=u,t", headers["user-agent"]);
            Assert.DoesNotContain("cp=p,t", headers["user-agent"]);
            Assert.Equal("static_sts", headers["x-acs-credentials-provider"]);
            Assert.EndsWith(" acuc/0.1 (configured/1)", headers["user-agent"]);

            var callerHeaders = new Dictionary<string, string> { { "user-agent", "caller/1" } };
            UseragentClient.ApplyUserAgent(callerHeaders, built, "configured/1", false, "n", "sts");
            Assert.Contains("cp=u,t", callerHeaders["user-agent"]);
            Assert.EndsWith(" acuc/0.1 (caller/1)", callerHeaders["user-agent"]);
        }

        [Fact]
        public void OfficialFieldsUseSpecifiedEncoding()
        {
            Assert.Equal("", UseragentClient.FormatUserAgentFields(new Dictionary<string, string>()));
            Assert.Equal("", UseragentClient.FormatUserAgentFields(new Dictionary<string, string> { { "l", "" } }));
            var fields = new Dictionary<string, string>
            {
                { "sg", "2" },
                { "l", "CSharp/1.2" },
                { "x", "x;y" },
                { "pct", "x%3By" },
                { "space", "a b" }
            };
            Assert.Equal("l=CSharp/1.2;pct=x%253By;sg=2;space=a%20b;x=x%3By",
                UseragentClient.FormatUserAgentFields(fields));
        }

        [Fact]
        public void CallerEncodingCoversUnicodeAndControls()
        {
            Assert.Equal("%E8%AE%A1%E5%88%92/1", UseragentClient.EncodeUserAgentCaller("\u8ba1\u5212/1"));
            Assert.Equal("A-Z_0.9~:/+@-", UseragentClient.EncodeUserAgentCaller("A-Z_0.9~:/+@-"));
            Assert.Equal("", UseragentClient.EncodeUserAgentCaller(null));
            Assert.Equal("%F0%9F%98%80", UseragentClient.EncodeUserAgentCaller("\uD83D\uDE00"));
        }

        [Fact]
        public void InvalidCallerTextIsDiscardedBeforeAcuc()
        {
            Assert.Equal(Default + Block, UseragentClient.GetUserAgentValue("a\tb", false));
            Assert.Equal(Default + Block, UseragentClient.GetUserAgentValue("a\u0000b", false));
            Assert.Equal(Default + Block, UseragentClient.GetUserAgentValue("a\u007fb", false));
            Assert.Equal(Default + Block, UseragentClient.GetUserAgentValue("\uD800", false));
            Assert.Equal(Default + Block, UseragentClient.GetUserAgentValue("\uDE00", false));
            Assert.Equal(Default + Block, UseragentClient.GetUserAgentValue("broken\nagent", false));
            Assert.Equal(Default + Block + " acuc/0.1 (%F0%9F%98%80)",
                UseragentClient.GetUserAgentValue("\uD83D\uDE00", false));
        }

        [Fact]
        public void ListFieldsKeepStructuralCommas()
        {
            Assert.Equal("a=b,c", UseragentClient.FormatUserAgentFields(Fields("a", "b,c")));
            Assert.Equal("a=c,b", UseragentClient.FormatUserAgentFields(Fields("a", "c,b")));
            Assert.Equal("f=p,q", UseragentClient.FormatUserAgentFields(Fields("f", "p,q")));
            Assert.Equal("cp=c,a,r,t,r,t", UseragentClient.FormatUserAgentFields(Fields("cp", "c,a,r,t,r,t")));
            Assert.Equal("cp=x,y,x", UseragentClient.FormatUserAgentFields(Fields("cp", "x,y,x")));
            Assert.Equal("a=b%252Cc,d", UseragentClient.FormatUserAgentFields(Fields("a", "b%2Cc,d")));
            Assert.Equal("a=b%20c,d%3Be", UseragentClient.FormatUserAgentFields(Fields("a", "b c,d;e")));
            Assert.Equal("g=x%3By", UseragentClient.FormatUserAgentFields(Fields("g", "x;y")));
        }

        [Fact]
        public void OfficialTextEncodingCoversNonAsciiAndInvalidValues()
        {
            Assert.Equal("l=%E8%AE%A1%E5%88%92/1", UseragentClient.FormatUserAgentFields(Fields("l", "\u8ba1\u5212/1")));
            Assert.Equal("", UseragentClient.FormatUserAgentFields(Fields("l", "Go\t1")));
            Assert.Equal("", UseragentClient.FormatUserAgentFields(Fields("a", "b\tc")));
            Assert.Equal("", UseragentClient.FormatUserAgentFields(Fields("cp", "c,a\t")));
            Assert.Equal("", UseragentClient.FormatUserAgentFields(Fields("s", "\uD800")));
            Assert.Equal("sg=u", UseragentClient.FormatUserAgentFields(Fields("sg", "2\t")));
            Assert.Equal("cs=u", UseragentClient.FormatUserAgentFields(Fields("cs", "Cloud\tSSO")));
            Assert.Equal("cm=u", UseragentClient.FormatUserAgentFields(Fields("cm", "1\n")));
            Assert.Equal("ac=u", UseragentClient.FormatUserAgentFields(Fields("ac", "1\u007f")));
        }

        private static Dictionary<string, string> Fields(string key, string value)
        {
            return new Dictionary<string, string> { { key, value } };
        }

        [Fact]
        public void EmptyFieldKeysAreSkipped()
        {
            var fields = new Dictionary<string, string> { { "", "v" }, { "k", "" } };
            Assert.Equal("", UseragentClient.FormatUserAgentFields(fields));
        }

        [Fact]
        public void DisableReturnsLegacyUserAgentWithPrefix()
        {
            Assert.Equal(Utils.GetUserAgent("example"), UseragentClient.GetUserAgentValue("example", true));
            Assert.Equal(Utils.GetUserAgent(null), UseragentClient.GetUserAgentValue("", true));
        }

        [Fact]
        public void DisableKeepsFullCallerStringOnce()
        {
            string sample = "CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)";
            string wire = UseragentClient.GetUserAgentValue(sample, true);
            Assert.Equal(Utils.GetUserAgent(sample), wire);
            Assert.EndsWith(sample, wire);
        }

        [Fact]
        public void InvalidConfiguredUserAgentIsDiscardedButRequestStillSent()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                config.UserAgent = "broken\tagent";
                var client = new TestClient(config);
                var result = client.DoRPCRequest("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                string wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Equal(Default + BlockWith("n"), wire);
            }
        }

        [Fact]
        public async Task RpcHeadersBranchSendsInsightsUserAgent()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                config.UserAgent = "example";
                var client = new TestClient(config);
                client.SetRpcHeaders(new Dictionary<string, string> { { "rpc-header", "v" } });
                var result = client.DoRPCRequest("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                string wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Equal(Default + BlockWith("n") + " acuc/0.1 (example)", wire);

                client.SetRpcHeaders(new Dictionary<string, string> { { "rpc-header", "v" } });
                result = await client.DoRPCRequestAsync("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Equal(Default + BlockWith("y") + " acuc/0.1 (example)", wire);
            }
        }

        [Fact]
        public void AnonymousIgnoresConfiguredCredentialInUserAgent()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                config.UserAgent = "example";
                var client = new TestClient(config);
                var result = client.DoRPCRequest("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                string wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";cp=n;", wire);
                Assert.DoesNotContain("cp=p", wire);
                Assert.DoesNotContain("cp=u", wire);
            }
        }

        [Fact]
        public void AnonymousReportsInjectedBearerAndIdToken()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateConfig();
                config.Protocol = "HTTP";
                config.Endpoint = server.Endpoint;
                var client = new TestClient(config);

                var bearer = TestFixtures.CreateOpenApiRequest();
                bearer.Headers["Authorization"] = "Bearer caller-token";
                var result = client.DoRPCRequest("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    bearer, TestFixtures.CreateRuntimeOptions());
                Assert.Contains(";cp=u,b;", TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent"));

                var idToken = TestFixtures.CreateOpenApiRequest();
                idToken.Headers["x-acs-zero-trust-idtoken"] = "id-token";
                result = client.DoRPCRequest("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    idToken, TestFixtures.CreateRuntimeOptions());
                Assert.Contains(";cp=u,d;", TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent"));
            }
        }

        [Fact]
        public void CredentialTypeForAuthTypeResolvesAnonymousAndTokens()
        {
            Assert.Equal("sts", UseragentClient.CredentialTypeForAuthType(new Dictionary<string, string>(), "AK", "sts"));
            Assert.Equal("anonymous", UseragentClient.CredentialTypeForAuthType(new Dictionary<string, string>(), "Anonymous", "sts"));
            Assert.Equal("anonymous", UseragentClient.CredentialTypeForAuthType(new Dictionary<string, string> { { "Authorization", "Basic abc" } }, "Anonymous", null));
            Assert.Equal("bearer", UseragentClient.CredentialTypeForAuthType(new Dictionary<string, string> { { "Authorization", "Bearer token" } }, "Anonymous", null));
            Assert.Equal("id_token", UseragentClient.CredentialTypeForAuthType(new Dictionary<string, string> { { "x-acs-zero-trust-idtoken", "id" } }, "Anonymous", null));
            Assert.Equal("u,d", UseragentClient.UserAgentCredentialPath("id_token", null));
        }

        [Fact]
        public void AgentCodesFallBackToGenericThenUnknown()
        {
            string[] names =
            {
                "AUGMENT_AGENT", "CLAUDECODE", "CLAUDE_CODE", "CURSOR_AGENT", "CODEX_SHELL",
                "CODEX_SANDBOX", "ANTIGRAVITY_AGENT", "AMP_CURRENT_THREAD_ID", "DSH_SHELL",
                "MAVIS_SESSION_TRANSFER_CLIENT", "GEMINI_CLI", "HERMES_AGENT", "CLINE_ACTIVE",
                "KIMI_AGENT_CLIENT_ID", "ALIBABA_CLOUD_OPEN_AGENT", "OPENCODE", "OPENCODE_CLIENT",
                "PI_CODING_AGENT", "QODER_AGENT", "QODER_CLI",
                "QODERCN_CLI", "QWENPAW_LOG_LEVEL", "TRAE_BRAND_NAME", "KIRO_SESSION_ID",
                "WORKBUDDY_APP_NAME", "COPILOT_CLI", "QWENWORK_BASE_URL",
                "QODERWORK_EXECUTION_ENV", "ZCODE_APP_VERSION", "AGENT"
            };
            var saved = new Dictionary<string, string>();
            foreach (var name in names)
            {
                saved[name] = System.Environment.GetEnvironmentVariable(name);
            }
            try
            {
                foreach (var name in names)
                {
                    System.Environment.SetEnvironmentVariable(name, null);
                }
                Assert.Equal("u", UseragentClient.DetectedUserAgentAgents());
                System.Environment.SetEnvironmentVariable("AGENT", "claude-code");
                Assert.Equal("g", UseragentClient.DetectedUserAgentAgents());
            }
            finally
            {
                foreach (var name in names)
                {
                    System.Environment.SetEnvironmentVariable(name, saved[name]);
                }
            }
        }

        [Fact]
        public void CredentialPathValidatesTheWireGrammar()
        {
            foreach (var invalid in new[] { "p", "p,,t", "p,t,", "x,foo,t", "c,t,r,a", "p,t;sg=1", "p,t\n" })
            {
                Assert.Equal("u,t", UseragentClient.UserAgentCredentialPathWithSnapshot("sts", null, invalid));
            }
            foreach (var path in new[] { "c,t,r,t,r,t", "e,o,w,t", "c,o,oi", "x,a", "k,q,a", "p,v,b", "u,g,t" })
            {
                Assert.Equal(path, UseragentClient.UserAgentCredentialPathWithSnapshot("sts", null, path));
            }
        }

        [Fact]
        public void CredentialPathFallsBackPerCredentialType()
        {
            Assert.Equal("u,a", UseragentClient.UserAgentCredentialPath("access_key", null));
            Assert.Equal("u,t", UseragentClient.UserAgentCredentialPath("sts", null));
            Assert.Equal("u,b", UseragentClient.UserAgentCredentialPath("bearer", null));
            Assert.Equal("i,f,t", UseragentClient.UserAgentCredentialPath("ecs_ram_role", null));
            Assert.Equal("i,f,t", UseragentClient.UserAgentCredentialPath("instance", null));
            Assert.Equal("i,f,t", UseragentClient.UserAgentCredentialPath("instance_metadata", null));
            Assert.Equal("u,r,t", UseragentClient.UserAgentCredentialPath("ram_role_arn", null));
            Assert.Equal("u,w,t", UseragentClient.UserAgentCredentialPath("oidc_role_arn", null));
            Assert.Equal("u,q,a", UseragentClient.UserAgentCredentialPath("rsa_key_pair", null));
            Assert.Equal("h,t", UseragentClient.UserAgentCredentialPath("credentials_uri", null));
            Assert.Equal("h,t", UseragentClient.UserAgentCredentialPath("credential_uri", null));
            Assert.Equal("u,l,t", UseragentClient.UserAgentCredentialPath("cloud_sso", null));
            Assert.Equal("u,v,t", UseragentClient.UserAgentCredentialPath("oauth", null));
            Assert.Equal("n", UseragentClient.UserAgentCredentialPath("none", null));
            Assert.Equal("u", UseragentClient.UserAgentCredentialPath("custom", null));
        }

        [Fact]
        public void OfficialFieldsTreatMissingAsyncCallAsUnknown()
        {
            Assert.Equal("u", UseragentClient.OfficialUserAgentFields(null, null, null)["ac"]);
            Assert.Equal("u", UseragentClient.OfficialUserAgentFields("", null, null)["cp"]);
        }

        [Fact]
        public void ApplyUserAgentHandlesMissingHeadersAndClientValues()
        {
            UseragentClient.ApplyUserAgent(null, "client/1", "configured/1", false, "n", "sts");

            var emptyCaller = new Dictionary<string, string> { { "user-agent", "" } };
            UseragentClient.ApplyUserAgent(emptyCaller, "client/1", "configured/1", false, "n", "sts");
            Assert.EndsWith(" acuc/0.1 (configured/1)", emptyCaller["user-agent"]);

            var noClient = new Dictionary<string, string>();
            UseragentClient.ApplyUserAgent(noClient, "", "configured/1", false, "n", "sts");
            Assert.EndsWith(" acuc/0.1 (configured/1)", noClient["user-agent"]);

            var invalidCaller = new Dictionary<string, string> { { "user-agent", "bad\u0001caller" } };
            UseragentClient.ApplyUserAgent(invalidCaller, "client/1", "configured/1", false, "n", "sts");
            Assert.EndsWith(" acuc/0.1 (configured/1)", invalidCaller["user-agent"]);

            var disabled = new Dictionary<string, string> { { "user-agent", "" } };
            UseragentClient.ApplyUserAgent(disabled, "client/1", "configured/1", true, "n", "sts");
            Assert.Equal("client/1", disabled["user-agent"]);

            var disabledCaller = new Dictionary<string, string> { { "user-agent", "request-caller" } };
            UseragentClient.ApplyUserAgent(disabledCaller, "client/1", "configured/1", true, "n", "sts");
            Assert.Equal(Utils.GetUserAgent("request-caller"), disabledCaller["user-agent"]);
        }

        [Fact]
        public void CallerEncodingReplacesUnpairedSurrogates()
        {
            Assert.Equal("%EF%BF%BD", UseragentClient.EncodeUserAgentCaller("\uD800"));
            Assert.Equal("%EF%BF%BD", UseragentClient.EncodeUserAgentCaller("\uDE00"));
            Assert.Equal("%01", UseragentClient.EncodeUserAgentCaller("\u0001"));
            Assert.Equal("%7F", UseragentClient.EncodeUserAgentCaller("\u007F"));
            Assert.Equal("A", UseragentClient.EncodeUserAgentCaller("A"));
        }

        [Fact]
        public void Phase2MetadataIsOptionalAndPreservesCallerAndCredentialFields()
        {
            var headers = new Dictionary<string, string> { { "User-Agent", "caller-ua" } };
            UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(headers, "configured", false,
                "n", "AK", "sts", "p,t", "l", "1.2.3");
            Assert.Single(headers);
            var wire = headers["user-agent"];
            Assert.Contains(" acua/1.0.0 (", wire);
            Assert.Contains(";ac=n;", wire);
            Assert.Contains(";cp=p,t;", wire);
            Assert.Contains(";ep=l;", wire);
            Assert.Contains(";pv=1.2.3;", wire);
            Assert.DoesNotContain("f=", wire);
            Assert.EndsWith(" acuc/0.1 (caller-ua)", wire);

            var legacy = new Dictionary<string, string>();
            UseragentClient.ApplyUserAgentForAuthTypeWithSnapshot(legacy, "configured", false,
                "n", "AK", "sts", "p,t");
            Assert.Contains(" acua/0.5.0 (", legacy["user-agent"]);
            Assert.DoesNotContain("ep=", legacy["user-agent"]);
            Assert.DoesNotContain("pv=", legacy["user-agent"]);

            var disabled = new Dictionary<string, string> { { "User-Agent", "caller-ua" } };
            UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(disabled, "configured", true,
                "n", "AK", "sts", "p,t", "l", "1.2.3");
            Assert.Equal(Utils.GetUserAgent("caller-ua"), disabled["user-agent"]);

            var unknown = new Dictionary<string, string>();
            UseragentClient.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(unknown, "", false,
                "n", "Anonymous", null, null, "invalid", "");
            Assert.Contains("acua/1.0.0", unknown["user-agent"]);
            Assert.Contains(";ep=u;", unknown["user-agent"]);
            Assert.DoesNotContain("pv=", unknown["user-agent"]);
        }

        [Fact]
        public void ConstructorMetadataDistinguishesDirectAndUnmarkedClients()
        {
            var direct = AttributeMapOf(new Client(new Config { Endpoint = "explicit.example" }));
            Assert.Equal("n", direct.Key["productVersion"]);
            Assert.Equal("p", direct.Key["endpointSource"]);

            direct = AttributeMapOf(new Client(new Config()));
            Assert.Equal("n", direct.Key["productVersion"]);
            Assert.Equal("u", direct.Key["endpointSource"]);

            var unmarked = new TestClient(new Config { Endpoint = "explicit.example" });
            Assert.NotNull(unmarked.AttributeMap);
            Assert.NotNull(unmarked.AttributeMap.Key);
            Assert.Empty(unmarked.AttributeMap.Key);
        }

        [Fact]
        public async Task DirectAndGeneratedRequestsEmitPhase2Metadata()
        {
            using (var server = new MockHttpServer())
            {
                var directConfig = TestFixtures.CreateAnonymousConfig();
                directConfig.Protocol = "HTTP";
                directConfig.Endpoint = server.Endpoint;
                directConfig.UserAgent = "direct-caller";
                var direct = new Client(directConfig);
                var directResult = direct.DoRPCRequest("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var directWire = TestFixtures.GetHeader(TestFixtures.GetHeaders(directResult), "user-agent");
                Assert.Contains("acua/1.0.0", directWire);
                Assert.Contains(";ac=n;", directWire);
                var release = typeof(Client).Assembly.GetCustomAttribute<AssemblyInformationalVersionAttribute>();
                Assert.NotNull(release);
                Assert.Contains(";d=openapi-core@" + release.InformationalVersion + ";", directWire);
                Assert.Contains(";ep=p;", directWire);
                Assert.Contains(";pv=n;", directWire);
                Assert.DoesNotContain("f=", directWire);
                Assert.EndsWith(" acuc/0.1 (direct-caller)", directWire);

                var generatedConfig = TestFixtures.CreateAnonymousConfig();
                generatedConfig.Protocol = "HTTP";
                generatedConfig.Endpoint = server.Endpoint;
                generatedConfig.UserAgent = "product-caller";
                var generated = new GeneratedProductClient(generatedConfig, null);
                var generatedResult = generated.DoRPCRequest("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var generatedWire = TestFixtures.GetHeader(TestFixtures.GetHeaders(generatedResult), "user-agent");
                Assert.Contains("acua/1.0.0", generatedWire);
                Assert.Contains(";ac=n;", generatedWire);
                Assert.Contains(";ep=p;", generatedWire);
                Assert.Contains(";pv=1.2.3;", generatedWire);
                Assert.EndsWith(" acuc/0.1 (product-caller)", generatedWire);

                generatedResult = await generated.DoRPCRequestAsync("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                generatedWire = TestFixtures.GetHeader(TestFixtures.GetHeaders(generatedResult), "user-agent");
                Assert.Contains("acua/1.0.0", generatedWire);
                Assert.Contains(";ac=y;", generatedWire);
                Assert.Contains(";ep=p;", generatedWire);
                Assert.Contains(";pv=1.2.3;", generatedWire);
            }
        }

        [Fact]
        public void GeneratedProductUsesResolvedLocalEndpoint()
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateAnonymousConfig();
                config.Protocol = "HTTP";
                var client = new GeneratedProductClient(config, server.Endpoint);
                var result = client.DoRPCRequest("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=l;", wire);
                Assert.Contains(";pv=1.2.3;", wire);
            }
        }

        [Theory]
        [InlineData(false, "u")]
        [InlineData(true, "p")]
        public void UnmarkedSubclassOmitsVersionAndHonorsRequestEndpointOverride(bool overrideEndpoint, string expectedSource)
        {
            using (var server = new MockHttpServer())
            {
                var config = TestFixtures.CreateAnonymousConfig();
                config.Protocol = "HTTP";
                config.Endpoint = overrideEndpoint ? null : server.Endpoint;
                var client = new TestClient(config);
                var request = TestFixtures.CreateOpenApiRequest();
                request.EndpointOverride = overrideEndpoint ? server.Endpoint : null;
                var result = client.DoRPCRequest("TestAPI", "2022-06-01", "HTTPS", "POST", "Anonymous", "json",
                    request, TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains("acua/1.0.0", wire);
                Assert.Contains(";ep=" + expectedSource + ";", wire);
                Assert.DoesNotContain("pv=", wire);
            }
        }

        [Fact]
        public async Task SpiFinalEndpointIsUnknownUnlessExplicitlySpiSourced()
        {
            using (var server = new MockHttpServer())
            {
                var directConfig = SpiConfig(null);
                var direct = new Client(directConfig);
                direct.SetGatewayClient(new EndpointChangingSpi(server.Endpoint, null));
                var directResult = direct.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var directWire = TestFixtures.GetHeader(TestFixtures.GetHeaders(directResult), "user-agent");
                Assert.Contains("acua/1.0.0", directWire);
                Assert.Contains(";ac=n;", directWire);
                Assert.Contains(";ep=u;", directWire);
                Assert.Contains(";pv=n;", directWire);

                var generatedConfig = SpiConfig("initial.invalid");
                generatedConfig.UserAgent = "configured";
                var generated = new GeneratedProductClient(generatedConfig, null);
                generated.SetGatewayClient(new EndpointChangingSpi(server.Endpoint, "s"));
                var request = TestFixtures.CreateOpenApiRequest();
                request.Headers["User-Agent"] = "request-caller";
                var generatedResult = await generated.CallApiAsync(RpcParameters(), request, TestFixtures.CreateRuntimeOptions());
                var generatedWire = TestFixtures.GetHeader(TestFixtures.GetHeaders(generatedResult), "user-agent");
                Assert.Contains(";ac=y;", generatedWire);
                Assert.Contains(";ep=s;", generatedWire);
                Assert.Contains(";pv=1.2.3;", generatedWire);
                Assert.EndsWith(" acuc/0.1 (request-caller)", generatedWire);
                Assert.Equal(1, generatedWire.Split(new[] { "acua/1.0.0" }, StringSplitOptions.None).Length - 1);
                Assert.Equal(1, generatedWire.Split(new[] { "acuc/0.1" }, StringSplitOptions.None).Length - 1);
            }
        }

        [Fact]
        public async Task SpiLocationSourceIsRequestScopedAndDoesNotLeak()
        {
            using (var server = new MockHttpServer())
            {
                var staleClient = new Client(SpiConfig("initial.invalid"));
                var staleMap = AttributeMapOf(staleClient);
                staleMap.Key["endpointSource"] = "s";
                staleClient.SetGatewayClient(new EndpointChangingSpi(server.Endpoint, null));
                var result = staleClient.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=u;", wire);
                Assert.Equal("s", staleMap.Key["endpointSource"]);

                var client = new Client(SpiConfig(server.Endpoint));
                var map = AttributeMapOf(client);
                map.Key["endpointSource"] = "l";
                map.Key["productVersion"] = "1.2.3";
                client.SetGatewayClient(new EndpointChangingSpi(server.Endpoint, "s"));
                result = await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=s;", wire);
                Assert.Equal("l", map.Key["endpointSource"]);
                client.SetGatewayClient(new EndpointChangingSpi(server.Endpoint, null));
                result = await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=l;", wire);
                Assert.Contains(";pv=1.2.3;", wire);
            }
        }

        [Theory]
        [InlineData(false, false, false)]
        [InlineData(false, true, false)]
        [InlineData(true, false, false)]
        [InlineData(true, true, false)]
        [InlineData(false, false, true)]
        [InlineData(false, true, true)]
        [InlineData(true, false, true)]
        [InlineData(true, true, true)]
        public async Task SpiCallbacksPreserveStateAndTolerateRebuiltHeaders(bool runAsync, bool clearHeaders, bool sourceOnRequest)
        {
            using (var server = new MockHttpServer())
            {
                var client = new Client(SpiConfig(server.Endpoint));
                var map = AttributeMapOf(client);
                map.Key["endpointSource"] = "l";
                map.Attributes = new Dictionary<string, object> { { "x-delete-attr", "before" } };
                var spi = new CallbackStateSpi(clearHeaders, sourceOnRequest);
                client.SetGatewayClient(spi);
                for (var index = 0; index < 2; index++)
                {
                    var result = runAsync
                        ? await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                        : client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                    var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                    Assert.Contains("acua/1.0.0", wire);
                    Assert.Contains(";ep=l;", wire);
                }
                Assert.Equal(new[] { (string)null, "persisted" }, spi.SeenState);
                Assert.Equal(2, spi.ConfigurationAgents.Count);
                Assert.All(spi.ConfigurationAgents, value => Assert.Contains("acua/1.0.0", value));
                Assert.Equal("persisted", map.Key["x-spi-state"]);
                Assert.Equal("l", map.Key["endpointSource"]);
                Assert.Equal(new[] { (string)null, "persisted" }, spi.SeenAttributes);
                Assert.Equal("persisted", map.Attributes["x-state-attr"]);
                Assert.False(map.Attributes.ContainsKey("x-delete-attr"));
            }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task RequestHostChangeCalibratesOnlySdkEndpointSource(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                var client = new Client(SpiConfig("original.invalid"));
                client.SetGatewayClient(new RequestHostChangingSpi(server.Endpoint));
                var result = runAsync
                    ? await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains("acua/1.0.0", wire);
                Assert.Contains(";ep=u;", wire);
                Assert.Contains(";pv=n;", wire);
            }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task ConfigurationHostMismatchIsUnknown(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                var client = new Client(SpiConfig("original.invalid"));
                client.SetGatewayClient(new ConfigurationHostChangingSpi(server.Endpoint));
                var result = runAsync
                    ? await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=u;", wire);
            }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task FinalAuthorityEquivalenceAndEmptyConfigurationAreCalibrated(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                var host = server.Endpoint;
                var equivalentEndpoint = server.Endpoint.Replace("127.0.0.1", "127.0.0.1.");
                var equivalent = new Client(SpiConfig("original.invalid"));
                equivalent.SetGatewayClient(new FinalAuthorityRegressionSpi(host, equivalentEndpoint, true, "p"));
                var result = runAsync
                    ? await equivalent.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : equivalent.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=p;", wire);

                var empty = new Client(SpiConfig(null));
                AttributeMapOf(empty).Key["endpointSource"] = "l";
                empty.SetGatewayClient(new FinalAuthorityRegressionSpi(server.Endpoint, null, true, null));
                result = runAsync
                    ? await empty.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : empty.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=u;", wire);
            }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task GatewayUserAgentOwnershipSurvivesBothCallbackStages(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                const string gatewayUserAgent = "gateway-config acua/1.0.0 (ep=p;pv=n)";
                var configured = new Client(SpiConfig("original.invalid"));
                configured.SetGatewayClient(new FinalAuthorityRegressionSpi(
                    server.Endpoint, null, false, null, gatewayUserAgent));
                var result = runAsync
                    ? await configured.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : configured.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Equal(gatewayUserAgent, wire);

                var mixedSpi = new FinalAuthorityRegressionSpi(
                    server.Endpoint, null, false, null, null, gatewayUserAgent);
                var mixed = new Client(SpiConfig("original.invalid"));
                AttributeMapOf(mixed).Key["endpointSource"] = "p";
                mixed.SetGatewayClient(mixedSpi);
                result = runAsync
                    ? await mixed.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : mixed.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                Assert.Equal(gatewayUserAgent, mixedSpi.ResponseGatewayUserAgent);
            }
        }

        [Fact]
        public async Task ProductIdOnlyLocalEndpointAndExplicitProvidedSourceArePreserved()
        {
            using (var server = new MockHttpServer())
            {
                var local = new Client(SpiConfig(null));
                typeof(Client).GetField("_productId", BindingFlags.Instance | BindingFlags.NonPublic).SetValue(local, "test");
                local.SetGatewayClient(new EndpointChangingSpi(server.Endpoint, null));
                var result = await local.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=l;", wire);

                var provided = new Client(SpiConfig("original.invalid"));
                provided.SetGatewayClient(new EndpointChangingSpi(server.Endpoint, "p"));
                result = await provided.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=p;", wire);
            }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task InterleavedResponseMergeDoesNotReplayRequestChanges(bool failResponse)
        {
            using (var server = new MockHttpServer())
            {
                server.BlockRequestHeaderValue = "a";
                var client = new Client(SpiConfig(server.Endpoint));
                var map = AttributeMapOf(client);
                map.Key["x"] = "old";
                map.Attributes = new Dictionary<string, object> { { "x", "old" } };
                client.SetGatewayClient(new InterleavedMergeSpi(failResponse));
                var requestA = TestFixtures.CreateOpenApiRequest();
                requestA.Headers["x-merge-case"] = "a";
                var requestB = TestFixtures.CreateOpenApiRequest();
                requestB.Headers["x-merge-case"] = "b";
                var runtime = TestFixtures.CreateRuntimeOptions();
                runtime.Autoretry = false;
                var pendingA = client.CallApiAsync(RpcParameters(), requestA, runtime);
                var blocked = await Task.Run(() => server.BlockedRequest.Wait(TimeSpan.FromSeconds(10)));
                Assert.True(blocked, "request A did not reach the controlled loopback wait");
                await client.CallApiAsync(RpcParameters(), requestB, runtime);
                Assert.Equal("B", map.Key["x"]);
                server.ReleaseBlockedRequest.Set();
                if (failResponse)
                {
                    await Assert.ThrowsAnyAsync<Exception>(() => pendingA);
                }
                else
                {
                    await pendingA;
                }
                Assert.Equal("B", map.Key["x"]);
                Assert.Equal("B", map.Attributes["x"]);
                Assert.Equal("p", map.Key["endpointSource"]);
            }
        }

        private sealed class FinalAuthorityRegressionSpi : AlibabaCloud.GatewaySpi.Client
        {
            private readonly string _host;
            private readonly string _endpoint;
            private readonly bool _setEndpoint;
            private readonly string _source;
            private readonly string _configurationUserAgent;
            private readonly string _mixedCaseUserAgent;
            public string ResponseGatewayUserAgent { get; private set; }

            public FinalAuthorityRegressionSpi(string host, string endpoint, bool setEndpoint, string source,
                string configurationUserAgent = null, string mixedCaseUserAgent = null)
            {
                _host = host;
                _endpoint = endpoint;
                _setEndpoint = setEndpoint;
                _source = source;
                _configurationUserAgent = configurationUserAgent;
                _mixedCaseUserAgent = mixedCaseUserAgent;
            }

            private void Configuration(InterceptorContext context, AttributeMap attributeMap)
            {
                if (_setEndpoint)
                {
                    context.Configuration.Endpoint = _endpoint;
                }
                if (_source != null)
                {
                    attributeMap.Key["endpointSource"] = _source;
                }
                if (_configurationUserAgent != null)
                {
                    context.Request.Headers = new Dictionary<string, string>
                    {
                        { "user-agent", _configurationUserAgent }
                    };
                    context.Request.UserAgent = _configurationUserAgent;
                }
            }

            private void Request(InterceptorContext context)
            {
                context.Request.Headers["host"] = _host;
                if (_mixedCaseUserAgent != null)
                {
                    context.Request.Headers = new Dictionary<string, string>
                    {
                        { "User-Agent", _mixedCaseUserAgent },
                        { "user-agent", context.Request.UserAgent },
                        { "host", _host }
                    };
                }
                else if (_configurationUserAgent == null)
                {
                    context.Request.Headers["user-agent"] = context.Request.UserAgent;
                }
            }

            private void Response(InterceptorContext context)
            {
                ResponseGatewayUserAgent = context.Request.Headers.TryGetValue("User-Agent", out var value) ? value : null;
            }

            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { Configuration(context, attributeMap); }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { Configuration(context, attributeMap); return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { Response(context); }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { Response(context); return Task.FromResult(true); }
        }

        private sealed class ConfigurationHostChangingSpi : AlibabaCloud.GatewaySpi.Client
        {
            private readonly string _host;
            public ConfigurationHostChangingSpi(string host) { _host = host; }
            private void Configuration(InterceptorContext context, AttributeMap attributeMap)
            {
                context.Request.Headers["host"] = _host;
                attributeMap.Key["endpointSource"] = "s";
            }
            private static void Request(InterceptorContext context)
            {
                context.Request.Headers["user-agent"] = context.Request.UserAgent;
            }
            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { Configuration(context, attributeMap); }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { Configuration(context, attributeMap); return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { return Task.FromResult(true); }
        }

        private sealed class InterleavedMergeSpi : AlibabaCloud.GatewaySpi.Client
        {
            private readonly bool _failResponse;
            public InterleavedMergeSpi(bool failResponse) { _failResponse = failResponse; }
            private static void Request(InterceptorContext context, AttributeMap attributeMap)
            {
                var marker = context.Request.Headers["x-merge-case"].ToUpperInvariant();
                attributeMap.Key["x"] = marker;
                attributeMap.Key["key-" + marker] = marker;
                attributeMap.Attributes["x"] = marker;
                context.Request.Headers["host"] = context.Configuration.Endpoint;
                context.Request.Headers["user-agent"] = context.Request.UserAgent;
            }
            private void Response(InterceptorContext context)
            {
                if (_failResponse && context.Request.Headers["x-merge-case"] == "a")
                {
                    throw new InvalidOperationException("response boom");
                }
            }
            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context, attributeMap); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context, attributeMap); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { Response(context); }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { Response(context); return Task.FromResult(true); }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task CaseInsensitiveTransportHostIsUsedForCalibration(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                var client = new Client(SpiConfig("original.invalid"));
                client.SetGatewayClient(new CaseInsensitiveHostChangingSpi(server.Endpoint));
                var result = runAsync
                    ? await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains(";ep=u;", wire);
            }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task DisabledInsightsNeverCalibrateCallerOwnedOfficialSegment(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                var config = SpiConfig("original.invalid");
                config.DisableSdkUserAgentInsights = true;
                config.UserAgent = "caller acua/1.0.0 (ep=p;pv=custom)";
                var client = new Client(config);
                client.SetGatewayClient(new FinalAuthorityRegressionSpi(server.Endpoint, server.Endpoint, true, null));
                var result = runAsync
                    ? await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Contains("acua/1.0.0 (ep=p;pv=custom)", wire);
                Assert.DoesNotContain("acua/1.0.0 (ep=u;pv=custom)", wire);
            }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task EmptySpiKeyDoesNotBlockSyncOrAsyncRequests(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                var client = new Client(SpiConfig(server.Endpoint));
                client.SetGatewayClient(new EmptyKeySpi());
                var result = runAsync
                    ? await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                Assert.Equal(200, Convert.ToInt32(result["statusCode"]));
            }
        }

        [Fact]
        public void MetadataHelpersCoverNullMapsAndLocalRules()
        {
            var client = new Client(SpiConfig(null));
            var field = typeof(Client).GetField("_attributeMap", BindingFlags.Instance | BindingFlags.NonPublic);
            var sourceMethod = typeof(Client).GetMethod("UserAgentEndpointSource", BindingFlags.Instance | BindingFlags.NonPublic);
            var versionMethod = typeof(Client).GetMethod("UserAgentProductVersion", BindingFlags.Instance | BindingFlags.NonPublic);
            field.SetValue(client, null);
            Assert.Equal("u", sourceMethod.Invoke(client, new object[] { null }));
            Assert.Null(versionMethod.Invoke(client, null));

            var map = new AttributeMap { Attributes = new Dictionary<string, object>() };
            field.SetValue(client, map);
            Assert.Equal("u", sourceMethod.Invoke(client, new object[] { null }));
            Assert.Null(versionMethod.Invoke(client, null));
            map.Key = new Dictionary<string, string> { { "endpointSource", "s" }, { "productVersion", "1.2.3" } };
            Assert.Equal("s", sourceMethod.Invoke(client, new object[] { null }));
            Assert.Equal("1.2.3", versionMethod.Invoke(client, null));

            Action<string, object> setField = (name, value) => typeof(Client).GetField(name, BindingFlags.Instance | BindingFlags.NonPublic).SetValue(client, value);
            setField("_endpoint", null);
            map.Key["endpointSource"] = "u";
            setField("_productId", "product");
            Assert.Equal("l", sourceMethod.Invoke(client, new object[] { null }));
            setField("_productId", null);
            setField("_endpointRule", "rule");
            Assert.Equal("l", sourceMethod.Invoke(client, new object[] { null }));
            setField("_endpointRule", null);
            var endpointMap = new Dictionary<string, string>();
            setField("_endpointMap", endpointMap);
            Assert.Equal("u", sourceMethod.Invoke(client, new object[] { null }));
            endpointMap.Add("region", "endpoint");
            Assert.Equal("l", sourceMethod.Invoke(client, new object[] { null }));

            var merge = typeof(Client).GetMethod("MergeAttributeMap", BindingFlags.Static | BindingFlags.NonPublic);
            var before = new AttributeMap { Key = null, Attributes = new Dictionary<string, object>() };
            var request = new AttributeMap
            {
                Key = new Dictionary<string, string> { { "x", "merged" } },
                Attributes = new Dictionary<string, object>()
            };
            merge.Invoke(null, new object[] { map, before, request });
            Assert.Equal("merged", map.Key["x"]);
        }

        [Fact]
        public async Task MetadataReadUsesSharedMapMergeLock()
        {
            var client = new Client(SpiConfig("configured.invalid"));
            var mergeLock = typeof(Client).GetField("AttributeMapMergeLock", BindingFlags.Static | BindingFlags.NonPublic).GetValue(null);
            var read = typeof(Client).GetMethod("UserAgentProductVersion", BindingFlags.Instance | BindingFlags.NonPublic);
            Task reading;
            lock (mergeLock)
            {
                reading = Task.Run(() => read.Invoke(client, null));
                Assert.False(reading.Wait(100));
            }
            await reading;
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task ConcurrentMetadataReadsAndMergesAreSynchronized(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                var client = new Client(SpiConfig(server.Endpoint));
                client.SetGatewayClient(new InterleavedMergeSpi(false));
                var tasks = new List<Task>();
                foreach (var marker in new[] { "a", "b" })
                {
                    for (var index = 0; index < 10; index++)
                    {
                        tasks.Add(Task.Run(async () =>
                        {
                            var request = TestFixtures.CreateOpenApiRequest();
                            request.Headers["x-merge-case"] = marker;
                            if (runAsync)
                            {
                                await client.CallApiAsync(RpcParameters(), request, TestFixtures.CreateRuntimeOptions());
                            }
                            else
                            {
                                client.CallApi(RpcParameters(), request, TestFixtures.CreateRuntimeOptions());
                            }
                        }));
                    }
                }
                await Task.WhenAll(tasks);
                var map = AttributeMapOf(client);
                Assert.Equal("A", map.Key["key-A"]);
                Assert.Equal("B", map.Key["key-B"]);
            }
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task SuffixOverlayMergesStateWithoutPersistingDefault(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                var config = SpiConfig(server.Endpoint);
                config.EndpointSuffix = "example.net";
                var client = new Client(config);
                var map = AttributeMapOf(client);
                var spi = new CallbackStateSpi(false, false);
                client.SetGatewayClient(spi);
                for (var index = 0; index < 2; index++)
                {
                    if (runAsync)
                    {
                        await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                    }
                    else
                    {
                        client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                    }
                }
                Assert.Equal(new[] { (string)null, "persisted" }, spi.SeenState);
                Assert.Equal("persisted", map.Key["x-spi-state"]);
                Assert.False(map.Key.ContainsKey("endpointSuffix"));
            }
        }

        private sealed class CallbackStateSpi : AlibabaCloud.GatewaySpi.Client
        {
            private readonly bool _clearHeaders;
            private readonly bool _sourceOnRequest;
            public List<string> SeenState { get; } = new List<string>();
            public List<string> SeenAttributes { get; } = new List<string>();
            public List<string> ConfigurationAgents { get; } = new List<string>();

            public CallbackStateSpi(bool clearHeaders, bool sourceOnRequest)
            {
                _clearHeaders = clearHeaders;
                _sourceOnRequest = sourceOnRequest;
            }

            private void Configuration(InterceptorContext context, AttributeMap attributeMap)
            {
                ConfigurationAgents.Add(context.Request.UserAgent);
                Assert.Equal(context.Request.UserAgent, context.Request.Headers["user-agent"]);
                SeenState.Add(attributeMap.Key.TryGetValue("x-spi-state", out var state) ? state : null);
                SeenAttributes.Add(attributeMap.Attributes.TryGetValue("x-state-attr", out var attribute) ? attribute as string : null);
                if (_clearHeaders)
                {
                    context.Request.Headers = new Dictionary<string, string>();
                }
            }

            private void Request(InterceptorContext context, AttributeMap attributeMap)
            {
                context.Request.Headers = context.Request.Headers ?? new Dictionary<string, string>();
                context.Request.Headers["host"] = context.Configuration.Endpoint;
                context.Request.Headers["user-agent"] = context.Request.UserAgent;
                if (_sourceOnRequest)
                {
                    attributeMap.Key["endpointSource"] = "s";
                }
            }

            private void Response(AttributeMap attributeMap)
            {
                attributeMap.Key["x-spi-state"] = "persisted";
                attributeMap.Key["endpointSource"] = "s";
                attributeMap.Attributes["x-state-attr"] = "persisted";
                attributeMap.Attributes.Remove("x-delete-attr");
            }

            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { Configuration(context, attributeMap); }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { Configuration(context, attributeMap); return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context, attributeMap); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context, attributeMap); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { Response(attributeMap); }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { Response(attributeMap); return Task.FromResult(true); }
        }

        private sealed class EmptyKeySpi : AlibabaCloud.GatewaySpi.Client
        {
            private static void Clear(AttributeMap attributeMap)
            {
                attributeMap.Key = null;
            }
            private static void Request(InterceptorContext context)
            {
                context.Request.Headers["host"] = context.Configuration.Endpoint;
                context.Request.Headers["user-agent"] = context.Request.UserAgent;
            }
            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { Clear(attributeMap); }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { Clear(attributeMap); return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context); Clear(attributeMap); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context); Clear(attributeMap); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { Clear(attributeMap); }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { Clear(attributeMap); return Task.FromResult(true); }
        }

        private sealed class CaseInsensitiveHostChangingSpi : AlibabaCloud.GatewaySpi.Client
        {
            private readonly string _host;
            public CaseInsensitiveHostChangingSpi(string host) { _host = host; }
            private void Request(InterceptorContext context)
            {
                context.Request.Headers = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase)
                {
                    { "Host", _host },
                    { "User-Agent", context.Request.UserAgent }
                };
            }
            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { return Task.FromResult(true); }
        }

        private sealed class RequestHostChangingSpi : AlibabaCloud.GatewaySpi.Client
        {
            private readonly string _host;
            public RequestHostChangingSpi(string host) { _host = host; }
            private void Request(InterceptorContext context)
            {
                context.Request.Headers["host"] = _host;
                context.Request.Headers["user-agent"] = context.Request.UserAgent;
            }
            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { return Task.FromResult(true); }
        }

        [Theory]
        [InlineData(false, false)]
        [InlineData(false, true)]
        [InlineData(true, false)]
        [InlineData(true, true)]
        public async Task SpiFailuresRestoreSharedEndpointSource(bool runAsync, bool requestFailure)
        {
            var client = new Client(SpiConfig("configured.invalid"));
            var map = AttributeMapOf(client);
            map.Key["endpointSource"] = "l";
            map.Key["x"] = "old";
            map.Attributes = new Dictionary<string, object> { { "x", "old" } };
            client.SetGatewayClient(new ThrowingSpi(requestFailure));
            var runtime = TestFixtures.CreateRuntimeOptions();
            runtime.Autoretry = false;
            var error = runAsync
                ? await Record.ExceptionAsync(() => client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), runtime))
                : Record.Exception(() => client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), runtime));
            Assert.NotNull(error);
            Assert.Contains("boom", error.Message);
            Assert.Equal("l", map.Key["endpointSource"]);
            Assert.Equal("changed", map.Key["x"]);
            Assert.Equal("changed", map.Attributes["x"]);
        }

        [Fact]
        public void MergeAttributeMapDoesNotRestoreUntouchedConcurrentValues()
        {
            var source = new AttributeMap
            {
                Key = new Dictionary<string, string> { { "endpointSource", "l" }, { "x", "old" } },
                Attributes = new Dictionary<string, object> { { "x", "old" } }
            };
            var copy = typeof(Client).GetMethod("CopyAttributeMap", BindingFlags.Static | BindingFlags.NonPublic);
            var beforeA = (AttributeMap)copy.Invoke(null, new object[] { source });
            var requestA = (AttributeMap)copy.Invoke(null, new object[] { source });
            var beforeB = (AttributeMap)copy.Invoke(null, new object[] { source });
            var requestB = (AttributeMap)copy.Invoke(null, new object[] { source });
            requestB.Key["x"] = "new";
            requestB.Attributes["x"] = "new";
            var merge = typeof(Client).GetMethod("MergeAttributeMap", BindingFlags.Static | BindingFlags.NonPublic);
            merge.Invoke(null, new object[] { source, beforeB, requestB });
            merge.Invoke(null, new object[] { source, beforeA, requestA });
            Assert.Equal("new", source.Key["x"]);
            Assert.Equal("new", source.Attributes["x"]);
            Assert.Equal("l", source.Key["endpointSource"]);
        }

        [Theory]
        [InlineData(false)]
        [InlineData(true)]
        public async Task PropertyOnlyGatewayUserAgentIsPreserved(bool runAsync)
        {
            using (var server = new MockHttpServer())
            {
                var client = new Client(SpiConfig(server.Endpoint));
                var gateway = new PropertyUserAgentSpi();
                client.SetGatewayClient(gateway);
                var result = runAsync
                    ? await client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions())
                    : client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), TestFixtures.CreateRuntimeOptions());
                var wire = TestFixtures.GetHeader(TestFixtures.GetHeaders(result), "user-agent");
                Assert.Equal("gateway-property", wire);
                Assert.Single(gateway.Seen);
            }
        }

        [Theory]
        [InlineData(false, false)]
        [InlineData(false, true)]
        [InlineData(true, false)]
        [InlineData(true, true)]
        public async Task SpiCanClearAttributesWithoutMaskingCallbackFailure(bool runAsync, bool throwOnRequest)
        {
            using (var server = new MockHttpServer())
            {
                var client = new Client(SpiConfig(server.Endpoint));
                var map = AttributeMapOf(client);
                map.Attributes = new Dictionary<string, object> { { "request-key", "old" } };
                client.SetGatewayClient(new NullAttributesSpi(throwOnRequest));
                var runtime = TestFixtures.CreateRuntimeOptions();
                runtime.Autoretry = false;
                var error = runAsync
                    ? await Record.ExceptionAsync(() => client.CallApiAsync(RpcParameters(), TestFixtures.CreateOpenApiRequest(), runtime))
                    : Record.Exception(() => client.CallApi(RpcParameters(), TestFixtures.CreateOpenApiRequest(), runtime));
                if (throwOnRequest)
                {
                    Assert.NotNull(error);
                    Assert.Contains("original callback failure", error.Message);
                }
                else
                {
                    Assert.Null(error);
                }
                Assert.False(map.Attributes.ContainsKey("request-key"));
            }
        }

        [Fact]
        public void MergeAttributeMapTreatsNullAttributesAsDeletionAndKeepsConcurrentKeys()
        {
            var source = new AttributeMap
            {
                Key = new Dictionary<string, string>(),
                Attributes = new Dictionary<string, object> { { "request-key", "old" }, { "concurrent", "new" } }
            };
            var before = new AttributeMap
            {
                Key = new Dictionary<string, string>(),
                Attributes = new Dictionary<string, object> { { "request-key", "old" } }
            };
            var request = new AttributeMap { Key = new Dictionary<string, string>(), Attributes = null };
            var merge = typeof(Client).GetMethod("MergeAttributeMap", BindingFlags.Static | BindingFlags.NonPublic);
            merge.Invoke(null, new object[] { source, before, request });
            Assert.False(source.Attributes.ContainsKey("request-key"));
            Assert.Equal("new", source.Attributes["concurrent"]);
        }

        [Fact]
        public void EndpointSourceHelpersCoverLocalRulesAndGuardInputs()
        {
            var headers = new Dictionary<string, string> { { "User-Agent", "caller acua/1.0.0 (ep=p;pv=1.2.3)" } };
            UseragentClient.ApplyUserAgentEndpointSource(headers, "l");
            Assert.Equal("caller acua/1.0.0 (ep=l;pv=1.2.3)", headers["User-Agent"]);
            UseragentClient.ApplyUserAgentEndpointSource(headers, "invalid");
            Assert.Equal("caller acua/1.0.0 (ep=l;pv=1.2.3)", headers["User-Agent"]);
            UseragentClient.ApplyUserAgentEndpointSource(null, "u");

            var requestHeader = typeof(Client).GetMethod("RequestHeader", BindingFlags.Static | BindingFlags.NonPublic);
            Assert.Null(requestHeader.Invoke(null, new object[] { null, "host" }));
            var applySource = typeof(Client).GetMethod("ApplyUserAgentEndpointSource", BindingFlags.Static | BindingFlags.NonPublic);
            applySource.Invoke(null, new object[] { null, "expected", "u" });
            var mismatched = new InterceptorContext.InterceptorContextRequest
            {
                Headers = headers,
                UserAgent = "different"
            };
            applySource.Invoke(null, new object[] { mismatched, "expected", "u" });

            var client = new Client(SpiConfig("configured.invalid"));
            var map = AttributeMapOf(client);
            map.Key.Remove("endpointSource");
            typeof(Client).GetField("_endpoint", BindingFlags.Instance | BindingFlags.NonPublic).SetValue(client, null);
            typeof(Client).GetField("_endpointRule", BindingFlags.Instance | BindingFlags.NonPublic).SetValue(client, "central");
            var sourceMethod = typeof(Client).GetMethod("UserAgentEndpointSource", BindingFlags.Instance | BindingFlags.NonPublic);
            Assert.Equal("l", sourceMethod.Invoke(client, new object[] { TestFixtures.CreateOpenApiRequest() }));
            var spiMethod = typeof(Client).GetMethod("UserAgentEndpointSourceForSpi", BindingFlags.Instance | BindingFlags.NonPublic);
            map.Key["endpointSource"] = "invalid";
            Assert.Equal("u", spiMethod.Invoke(client, new object[] { TestFixtures.CreateOpenApiRequest(), map, "a", "a", "u" }));
            map.Key.Remove("endpointSource");
            Assert.Equal("l", spiMethod.Invoke(client, new object[] { TestFixtures.CreateOpenApiRequest(), map, "a", "b", "l" }));
        }

        private sealed class ThrowingSpi : AlibabaCloud.GatewaySpi.Client
        {
            private readonly bool _requestFailure;
            public ThrowingSpi(bool requestFailure) { _requestFailure = requestFailure; }
            private void Configuration(AttributeMap attributeMap)
            {
                if (!_requestFailure)
                {
                    attributeMap.Key["x"] = "changed";
                    attributeMap.Attributes["x"] = "changed";
                    throw new InvalidOperationException("configuration boom");
                }
            }
            private void Request(InterceptorContext context, AttributeMap attributeMap)
            {
                if (_requestFailure)
                {
                    attributeMap.Key["x"] = "changed";
                    attributeMap.Attributes["x"] = "changed";
                    throw new InvalidOperationException("request boom");
                }
                context.Request.Headers["host"] = context.Configuration.Endpoint;
                context.Request.Headers["user-agent"] = context.Request.UserAgent;
            }
            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { Configuration(attributeMap); }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { Configuration(attributeMap); return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context, attributeMap); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context, attributeMap); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { return Task.FromResult(true); }
        }

        private sealed class PropertyUserAgentSpi : AlibabaCloud.GatewaySpi.Client
        {
            public List<string> Seen { get; } = new List<string>();
            private void Configuration(InterceptorContext context)
            {
                context.Request.Headers = new Dictionary<string, string>();
                context.Request.UserAgent = "gateway-property";
            }
            private void Request(InterceptorContext context)
            {
                Seen.Add(context.Request.UserAgent);
                context.Request.Headers["host"] = context.Configuration.Endpoint;
                context.Request.Headers["user-agent"] = context.Request.UserAgent;
            }
            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { Configuration(context); }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { Configuration(context); return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { return Task.FromResult(true); }
        }

        private sealed class NullAttributesSpi : AlibabaCloud.GatewaySpi.Client
        {
            private readonly bool _throwOnRequest;
            public NullAttributesSpi(bool throwOnRequest) { _throwOnRequest = throwOnRequest; }
            private void Configuration(AttributeMap attributeMap)
            {
                attributeMap.Attributes = null;
            }
            private void Request(InterceptorContext context, AttributeMap attributeMap)
            {
                attributeMap.Attributes = null;
                if (_throwOnRequest)
                {
                    throw new InvalidOperationException("original callback failure");
                }
                context.Request.Headers["host"] = context.Configuration.Endpoint;
                context.Request.Headers["user-agent"] = context.Request.UserAgent;
            }
            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap) { Configuration(attributeMap); }
            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap) { Configuration(attributeMap); return Task.FromResult(true); }
            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap) { Request(context, attributeMap); }
            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap) { Request(context, attributeMap); return Task.FromResult(true); }
            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap) { attributeMap.Attributes = null; }
            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap) { attributeMap.Attributes = null; return Task.FromResult(true); }
        }

        private static AttributeMap AttributeMapOf(Client client)
        {
            var field = typeof(Client).GetField("_attributeMap", BindingFlags.Instance | BindingFlags.NonPublic);
            return (AttributeMap)field.GetValue(client);
        }

        private static Config SpiConfig(string endpoint)
        {
            var config = TestFixtures.CreateAnonymousConfig();
            config.Protocol = "HTTP";
            config.Endpoint = endpoint;
            config.SignatureVersion = "v4";
            config.SignatureAlgorithm = "ACS3-HMAC-SHA256";
            return config;
        }

        private static Params RpcParameters()
        {
            return new Params
            {
                Action = "TestAPI",
                Version = "2022-06-01",
                Protocol = "HTTPS",
                Pathname = "/",
                Method = "POST",
                AuthType = "Anonymous",
                Style = "RPC",
                ReqBodyType = "formData",
                BodyType = "json"
            };
        }

        private sealed class GeneratedProductClient : Client
        {
            public GeneratedProductClient(Config config, string resolvedEndpoint) : base(config)
            {
                if (string.IsNullOrEmpty(_endpoint))
                {
                    _endpoint = resolvedEndpoint;
                }
                if (_attributeMap != null)
                {
                    if (_attributeMap.Key == null)
                    {
                        _attributeMap.Key = new Dictionary<string, string>();
                    }
                    _attributeMap.Key["productVersion"] = "1.2.3";
                    if (!string.IsNullOrEmpty(config.Endpoint))
                    {
                        _attributeMap.Key["endpointSource"] = "p";
                    }
                    else if (!string.IsNullOrEmpty(_endpoint))
                    {
                        _attributeMap.Key["endpointSource"] = "l";
                    }
                    else
                    {
                        _attributeMap.Key["endpointSource"] = "u";
                    }
                }
            }
        }

        private sealed class EndpointChangingSpi : AlibabaCloud.GatewaySpi.Client
        {
            private readonly string _finalEndpoint;
            private readonly string _endpointSource;

            public EndpointChangingSpi(string finalEndpoint, string endpointSource)
            {
                _finalEndpoint = finalEndpoint;
                _endpointSource = endpointSource;
            }

            private void ChangeConfiguration(InterceptorContext context, AttributeMap attributeMap)
            {
                context.Configuration.Endpoint = _finalEndpoint;
                if (_endpointSource != null)
                {
                    if (attributeMap.Key == null)
                    {
                        attributeMap.Key = new Dictionary<string, string>();
                    }
                    attributeMap.Key["endpointSource"] = _endpointSource;
                }
            }

            public void ModifyConfiguration(InterceptorContext context, AttributeMap attributeMap)
            {
                ChangeConfiguration(context, attributeMap);
            }

            public Task ModifyConfigurationAsync(InterceptorContext context, AttributeMap attributeMap)
            {
                ChangeConfiguration(context, attributeMap);
                return Task.FromResult(true);
            }

            public void ModifyRequest(InterceptorContext context, AttributeMap attributeMap)
            {
                context.Request.Headers["host"] = context.Configuration.Endpoint;
                context.Request.Headers["user-agent"] = context.Request.UserAgent;
            }

            public Task ModifyRequestAsync(InterceptorContext context, AttributeMap attributeMap)
            {
                ModifyRequest(context, attributeMap);
                return Task.FromResult(true);
            }

            public void ModifyResponse(InterceptorContext context, AttributeMap attributeMap)
            {
            }

            public Task ModifyResponseAsync(InterceptorContext context, AttributeMap attributeMap)
            {
                return Task.FromResult(true);
            }
        }
    }
}
