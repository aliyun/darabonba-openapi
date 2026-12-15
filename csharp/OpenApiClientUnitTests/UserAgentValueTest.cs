using AlibabaCloud.OpenApiClient.Internal;
using System.Collections.Generic;
using System.Threading.Tasks;
using AlibabaCloud.OpenApiClient;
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
            return " " + UseragentClient.UserAgentAcuaPrefix + " (" +
                UseragentClient.FormatUserAgentFields(UseragentClient.OfficialUserAgentFields(asyncCall, "anonymous", null)) + ")";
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
    }
}
