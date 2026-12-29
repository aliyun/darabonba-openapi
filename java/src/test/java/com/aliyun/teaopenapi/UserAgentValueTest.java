package com.aliyun.teaopenapi;

import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teaopenapi.models.OpenApiRequest;
import com.aliyun.teautil.models.RuntimeOptions;
import com.github.tomakehurst.wiremock.junit.WireMockRule;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.findAll;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

/**
 * User-Agent behaviour is asserted through the Client request entry: every case drives a
 * real request into a WireMock server and reads the user-agent header that actually went
 * on the wire. No direct helper call and no reflection on the private formatter.
 */
public class UserAgentValueTest {

    @Rule
    public WireMockRule wireMock = new WireMockRule(wireMockConfig().dynamicPort());

    private static String base() throws Exception {
        return com.aliyun.teautil.Common.getUserAgent(null);
    }

    private static String block() throws Exception {
        return phase2Block("p", "n");
    }

    private static String phase2Block(String endpointSource, String productVersion) throws Exception {
        java.util.Map<String, String> fields = UserAgentTestAccess.officialUserAgentFields("n", "anonymous", null);
        fields.put("ep", endpointSource);
        if (productVersion != null) {
            fields.put("pv", productVersion);
        }
        return " " + Client.ACUA_PHASE2_PREFIX + " (" + UserAgentTestAccess.formatUserAgentFields(fields) + ")";
    }

    private static String insights(String caller) throws Exception {
        return base() + block() + " acuc/0.1 (" + caller + ")";
    }

    private static String unmarkedSubclassInsights(String caller) throws Exception {
        return base() + phase2Block("u", null) + " acuc/0.1 (" + caller + ")";
    }

    private Config config(String userAgent) throws Exception {
        Config config = new Config()
                .setAccessKeyId("ak")
                .setAccessKeySecret("secret")
                .setEndpoint("localhost:" + wireMock.port())
                .setProtocol("HTTP")
                .setUserAgent(userAgent);
        return config;
    }

    private static String sentUserAgent(Client client) throws Exception {
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        OpenApiRequest request = new OpenApiRequest();
        RuntimeOptions runtime = new RuntimeOptions();
        runtime.autoretry = false;
        runtime.maxAttempts = 1;
        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string", request, runtime);
        List<LoggedRequest> requests = findAll(anyRequestedFor(anyUrl()));
        Assert.assertFalse("expected the client to send a request", requests.isEmpty());
        return requests.get(requests.size() - 1).getHeader("user-agent");
    }

    @Test
    public void defaultPathAppendsOfficialFields() throws Exception {
        String wire = sentUserAgent(new Client(config("example")));
        Assert.assertEquals(insights("example"), wire);
        Assert.assertTrue("default path must carry real official fields",
                wire.contains("d=openapi-core@" + Client.OPENAPI_CORE_VERSION));
        Assert.assertFalse("d must not carry a leading v", wire.contains("openapi-core@v"));
    }

    @Test
    public void officialDReportsRealCoreVersionWithoutLeadingV() throws Exception {
        String wire = sentUserAgent(new Client(config("example")));
        String version = System.getProperty("expected.core.version");
        Assert.assertNotNull(version);
        Assert.assertEquals(version, Client.OPENAPI_CORE_VERSION);
        Assert.assertEquals("openapi-core@" + version, UserAgentTestAccess.officialUserAgentFields().get("d"));
        Assert.assertTrue(wire, wire.contains(";d=openapi-core@" + version + ";"));
        Assert.assertFalse(wire.contains("openapi-core@v"));
    }

    @Test
    public void optionalCoreMetadataMustBeIsolatedAndSafe() {
        Assert.assertEquals("1.2.3-SNAPSHOT", versionFrom("sdk.project.version=v1.2.3-SNAPSHOT"));
        Assert.assertEquals("u", versionFrom(null));
        Assert.assertEquals("u", versionFrom("sdk.project.version=${project.version}"));
        Assert.assertEquals("u", versionFrom("sdk.project.version=1.2.3;pv=other"));
        Assert.assertEquals("u", versionFrom("sdk.project.version=\\uXXXX"));
        Assert.assertEquals("u", Client.loadCoreVersion(new ClassLoader(null) {
            @Override
            public java.io.InputStream getResourceAsStream(String name) {
                throw new SecurityException("resource access denied");
            }
        }));
    }

    private static String versionFrom(final String content) {
        return Client.loadCoreVersion(new ClassLoader(null) {
            @Override
            public java.io.InputStream getResourceAsStream(String name) {
                Assert.assertEquals("com/aliyun/teaopenapi/sdk-ua/core.properties", name);
                return content == null ? null
                        : new java.io.ByteArrayInputStream(content.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            }
        });
    }

    @Test
    public void explicitFalseSwitchAlsoGeneratesInsights() throws Exception {
        String wire = sentUserAgent(new Client(config("example")
                .setDisableSdkUserAgentInsights(Boolean.FALSE)));
        Assert.assertEquals(insights("example"), wire);
    }

    @Test
    public void emptyUserAgentKeepsPrefixAndOfficialFields() throws Exception {
        Assert.assertEquals(base() + block(), sentUserAgent(new Client(config(""))));
    }

    @Test
    public void callerContentKeepsSpacesAndLiterals() throws Exception {
        String wire = sentUserAgent(new Client(config("two  words")));
        Assert.assertEquals(insights("two  words"), wire);
    }

    @Test
    public void callerContentIsEscapedOnWire() throws Exception {
        Assert.assertEquals(insights("team/blue %28test%29;a=d"),
                sentUserAgent(new Client(config("team/blue (test);a=d"))));
        Assert.assertEquals(insights("100%25"),
                sentUserAgent(new Client(config("100%"))));
        Assert.assertEquals(insights("a%5Cb"),
                sentUserAgent(new Client(config("a\\b"))));
        Assert.assertEquals(insights("CLI/3 %28a%28b%29c%29%5C"),
                sentUserAgent(new Client(config("CLI/3 (a(b)c)\\"))));
    }

    @Test
    public void callerContentIsEncodedExactlyOnce() throws Exception {
        Assert.assertEquals(insights("a%2528b%2529"),
                sentUserAgent(new Client(config("a%28b%29"))));
    }

    @Test
    public void officialFieldsUseSpecifiedEncoding() throws Exception {
        Assert.assertEquals("", UserAgentTestAccess.formatUserAgentFields(new java.util.HashMap<String, String>()));
        java.util.Map<String, String> emptyValue = new java.util.HashMap<String, String>();
        emptyValue.put("l", "");
        Assert.assertEquals("", UserAgentTestAccess.formatUserAgentFields(emptyValue));
        java.util.Map<String, String> skipped = new java.util.LinkedHashMap<String, String>();
        skipped.put("", "v");
        skipped.put("nil", null);
        Assert.assertEquals("", UserAgentTestAccess.formatUserAgentFields(skipped));
        java.util.Map<String, String> fields = new java.util.LinkedHashMap<String, String>();
        fields.put("sg", "2");
        fields.put("l", "Java/1.2");
        fields.put("x", "x;y");
        fields.put("pct", "x%3By");
        fields.put("space", "a b");
        fields.put("brace", "a{b}");
        Assert.assertEquals("brace=a%7Bb%7D;l=Java/1.2;pct=x%253By;sg=2;space=a%20b;x=x%3By",
                UserAgentTestAccess.formatUserAgentFields(fields));
    }

    @Test
    public void callerEncodingCoversUnicodeAndControls() throws Exception {
        Assert.assertEquals("%E8%AE%A1%E5%88%92/1", UserAgentTestAccess.encodeUserAgentCaller("\u8ba1\u5212/1"));
        Assert.assertEquals("A-Z_0.9~:/+@-", UserAgentTestAccess.encodeUserAgentCaller("A-Z_0.9~:/+@-"));
        Assert.assertEquals("", UserAgentTestAccess.encodeUserAgentCaller(null));
        Assert.assertEquals("%F0%9F%98%80", UserAgentTestAccess.encodeUserAgentCaller("\uD83D\uDE00"));
    }

    @Test
    public void invalidCallerIsDiscardedButRequestStillSent() throws Exception {
        Assert.assertEquals(base() + block(), sentUserAgent(new Client(config("a\tb"))));
        Assert.assertEquals(base() + block(), sentUserAgent(new Client(config("\uD800"))));
        Assert.assertEquals(base() + block(), sentUserAgent(new Client(config("broken\nagent"))));
    }

    @Test
    public void textValidationDistinguishesLegalPairsFromLoneSurrogates() {
        Assert.assertTrue(UserAgentTestAccess.isValidUserAgentText("\uD83D\uDE00"));
        Assert.assertFalse(UserAgentTestAccess.isValidUserAgentText("\uD83Dx"));
        Assert.assertFalse(UserAgentTestAccess.isValidUserAgentText("\uDE00"));
    }

    @Test
    public void omittedFieldRemovesTrailingSeparator() throws Exception {
        java.util.Map<String, String> fields = new java.util.LinkedHashMap<String, String>();
        fields.put("a", "b");
        fields.put("z", "bad\tvalue");
        Assert.assertEquals("a=b", UserAgentTestAccess.formatUserAgentFields(fields));
    }

    @Test
    public void officialListFieldsKeepStructuralCommas() throws Exception {
        Assert.assertEquals("a=b,c", UserAgentTestAccess.formatUserAgentFields(fields("a", "b,c")));
        Assert.assertEquals("a=c,b", UserAgentTestAccess.formatUserAgentFields(fields("a", "c,b")));
        Assert.assertEquals("f=p,q", UserAgentTestAccess.formatUserAgentFields(fields("f", "p,q")));
        Assert.assertEquals("cp=c,a,r,t,r,t", UserAgentTestAccess.formatUserAgentFields(fields("cp", "c,a,r,t,r,t")));
        Assert.assertEquals("cp=x,y,x", UserAgentTestAccess.formatUserAgentFields(fields("cp", "x,y,x")));
        Assert.assertEquals("a=b%252Cc,d", UserAgentTestAccess.formatUserAgentFields(fields("a", "b%2Cc,d")));
        Assert.assertEquals("a=b%20c,d%3Be", UserAgentTestAccess.formatUserAgentFields(fields("a", "b c,d;e")));
        Assert.assertEquals("g=x%3By", UserAgentTestAccess.formatUserAgentFields(fields("g", "x;y")));
    }

    @Test
    public void officialTextEncodingCoversNonAsciiAndInvalidValues() throws Exception {
        Assert.assertEquals("l=%E8%AE%A1%E5%88%92/1",
                UserAgentTestAccess.formatUserAgentFields(fields("l", "\u8ba1\u5212/1")));
        Assert.assertEquals("", UserAgentTestAccess.formatUserAgentFields(fields("l", "Go\t1")));
        Assert.assertEquals("", UserAgentTestAccess.formatUserAgentFields(fields("a", "b\tc")));
        Assert.assertEquals("", UserAgentTestAccess.formatUserAgentFields(fields("cp", "c,a\t")));
        Assert.assertEquals("", UserAgentTestAccess.formatUserAgentFields(fields("s", "\uD800")));
        Assert.assertEquals("sg=u", UserAgentTestAccess.formatUserAgentFields(fields("sg", "2\t")));
        Assert.assertEquals("cs=u", UserAgentTestAccess.formatUserAgentFields(fields("cs", "Cloud\tSSO")));
        Assert.assertEquals("cm=u", UserAgentTestAccess.formatUserAgentFields(fields("cm", "1\n")));
        Assert.assertEquals("ac=u", UserAgentTestAccess.formatUserAgentFields(fields("ac", "1\u007f")));
        Assert.assertEquals("ep=u", UserAgentTestAccess.formatUserAgentFields(fields("ep", "p\t")));
    }

    private static java.util.Map<String, String> fields(String key, String value) {
        java.util.Map<String, String> fields = new java.util.LinkedHashMap<String, String>();
        fields.put(key, value);
        return fields;
    }

    private static String sentRoaUserAgent(Client client, boolean form) throws Exception {
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        OpenApiRequest request = new OpenApiRequest();
        RuntimeOptions runtime = new RuntimeOptions();
        runtime.autoretry = false;
        runtime.maxAttempts = 1;
        if (form) {
            client.doROARequestWithForm("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "/roa-form", "json", request, runtime);
        } else {
            client.doROARequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "/roa", "json", request, runtime);
        }
        List<LoggedRequest> requests = findAll(anyRequestedFor(anyUrl()));
        Assert.assertFalse("expected the client to send a request", requests.isEmpty());
        return requests.get(requests.size() - 1).getHeader("user-agent");
    }

    @Test
    public void rpcAndRoaUseTheSameConfiguredUserAgent() throws Exception {
        Client client = new Client(config("config.userAgent"));
        String expected = insights("config.userAgent");
        Assert.assertEquals(expected, sentUserAgent(client));
        Assert.assertEquals(expected, sentRoaUserAgent(client, false));
        Assert.assertEquals(expected, sentRoaUserAgent(client, true));
    }

    @Test
    public void rpcAndRoaUseTheSameOverriddenUserAgentWithInsightsEnabled() throws Exception {
        Client client = new Client(config("config.userAgent").setDisableSdkUserAgentInsights(Boolean.FALSE)) {
            @Override
            public String getUserAgent() {
                return "custom-legacy/1";
            }
        };
        String expected = unmarkedSubclassInsights("custom-legacy/1");
        Assert.assertEquals(expected, sentUserAgent(client));
        Assert.assertEquals(expected, sentRoaUserAgent(client, false));
        Assert.assertEquals(expected, sentRoaUserAgent(client, true));
    }

    @Test
    public void rpcAndRoaUseTheSameOverriddenUserAgentWithInsightsDisabled() throws Exception {
        Client client = new Client(config("config.userAgent").setDisableSdkUserAgentInsights(Boolean.TRUE)) {
            @Override
            public String getUserAgent() {
                return "custom-legacy/1";
            }
        };
        Assert.assertEquals("custom-legacy/1", sentUserAgent(client));
        Assert.assertEquals("custom-legacy/1", sentRoaUserAgent(client, false));
        Assert.assertEquals("custom-legacy/1", sentRoaUserAgent(client, true));
    }

    @Test
    public void disableSwitchKeepsLegacyPrefixAndCallerOnce() throws Exception {
        String sample = "CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)";
        String wire = sentUserAgent(new Client(config(sample)
                .setDisableSdkUserAgentInsights(Boolean.TRUE)));
        Assert.assertEquals(com.aliyun.teautil.Common.getUserAgent(sample), wire);
        Assert.assertTrue(wire.endsWith(sample));
        Assert.assertEquals(1, wire.split("acua/1.0.0", -1).length - 1);
        Assert.assertEquals(com.aliyun.teautil.Common.getUserAgent("plain-agent"),
                sentUserAgent(new Client(config("plain-agent")
                        .setDisableSdkUserAgentInsights(Boolean.TRUE))));
    }

    @Test
    public void overriddenGetUserAgentBecomesCallerTextByDefault() throws Exception {
        Client client = new Client(config("example")) {
            @Override
            public String getUserAgent() {
                return "custom-legacy/1";
            }
        };
        Assert.assertTrue(sentUserAgent(client).endsWith(" acuc/0.1 (custom-legacy/1)"));
    }

    @Test
    public void disabledSwitchKeepsOverridableGetUserAgentContract() throws Exception {
        Config cfg = config("verbatim-value").setDisableSdkUserAgentInsights(Boolean.TRUE);
        Client client = new Client(cfg) {
            @Override
            public String getUserAgent() {
                return "custom-legacy/1";
            }
        };
        Assert.assertEquals("custom-legacy/1", sentUserAgent(client));
        Client plain = new Client(config("verbatim-value").setDisableSdkUserAgentInsights(Boolean.TRUE));
        Assert.assertEquals(com.aliyun.teautil.Common.getUserAgent("verbatim-value"),
                sentUserAgent(plain));
    }

    @Test
    public void disabledSwitchRequestCallerKeepsLegacyPrefix() throws Exception {
        Client client = new Client(config("configured")
                .setDisableSdkUserAgentInsights(Boolean.TRUE));
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        OpenApiRequest request = new OpenApiRequest();
        request.headers = new java.util.HashMap<String, String>();
        request.headers.put("user-agent", "request-caller");
        RuntimeOptions runtime = new RuntimeOptions();
        runtime.autoretry = false;
        runtime.maxAttempts = 1;
        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string", request, runtime);
        List<LoggedRequest> requests = findAll(anyRequestedFor(anyUrl()));
        Assert.assertFalse("expected the client to send a request", requests.isEmpty());
        Assert.assertEquals(com.aliyun.teautil.Common.getUserAgent("request-caller"),
                requests.get(requests.size() - 1).getHeader("user-agent"));
    }

    @Test
    public void rpcHeadersBranchSendsInsightsUserAgent() throws Exception {
        Client client = new Client(config("example"));
        java.util.Map<String, String> rpcHeaders = new java.util.HashMap<String, String>();
        rpcHeaders.put("rpc-header", "v");
        client.setRpcHeaders(rpcHeaders);
        Assert.assertEquals(insights("example"), sentUserAgent(client));
    }

    @Test
    public void configAccessorsExposeSwitch() throws Exception {
        Config config = new Config().setDisableSdkUserAgentInsights(Boolean.TRUE);
        Assert.assertEquals(Boolean.TRUE, config.getDisableSdkUserAgentInsights());
        Assert.assertEquals(Boolean.TRUE, config.disableSdkUserAgentInsights);
        Config parsed = Config.build(com.aliyun.tea.TeaConverter.buildMap(
                new com.aliyun.tea.TeaPair("disableSdkUserAgentInsights", true)));
        Assert.assertEquals(Boolean.TRUE, parsed.disableSdkUserAgentInsights);
    }

    @Test
    public void configDoesNotExposeOfficialFields() throws Exception {
        for (java.lang.reflect.Field field : Config.class.getFields()) {
            Assert.assertNotEquals("officialUserAgentFields", field.getName());
            Assert.assertNotEquals("disableUserAgentConcat", field.getName());
        }
    }

    @Test
    public void credentialPathFallsBackToActualTypeNotProviderName() {
        Assert.assertEquals("u,a", UserAgentTestAccess.credentialPath("access_key", "cli_profile/static_ak"));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", "env/static_sts"));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", "ecs_ram_role"));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", "env/oidc_role_arn"));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", null));
        Assert.assertEquals("n", UserAgentTestAccess.credentialPath("anonymous", null));
        Assert.assertEquals("u", UserAgentTestAccess.credentialPath(null, null));
    }

    @Test
    public void officialFieldsReportAsyncCallAndCredentialPath() {
        java.util.Map<String, String> fields = UserAgentTestAccess.officialUserAgentFields("n", "sts", "static_sts");
        Assert.assertEquals("n", fields.get("ac"));
        Assert.assertEquals("u,t", fields.get("cp"));
        Assert.assertEquals("y", UserAgentTestAccess.officialUserAgentFields("y", null, null).get("ac"));
        Assert.assertEquals("n", UserAgentTestAccess.officialUserAgentFields("n", "anonymous", "").get("cp"));
        Assert.assertEquals("u,d", UserAgentTestAccess.officialUserAgentFields("n", "id_token", "").get("cp"));
    }
}
