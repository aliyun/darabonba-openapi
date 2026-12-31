package com.aliyun.teaopenapi;

import com.aliyun.tea.*;
import com.aliyun.tea.interceptor.*;
import com.aliyun.tea.utils.AttributeMap;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teaopenapi.models.GlobalParameters;
import com.aliyun.teaopenapi.models.OpenApiRequest;
import com.aliyun.teaopenapi.models.Params;
import com.aliyun.teautil.models.*;
import com.github.tomakehurst.wiremock.junit.WireMockRule;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;

public class ClientTest {
    @Rule
    public WireMockRule wireMock = new WireMockRule();

    private static String credentialBlock() throws Exception {
        // credentials-java 1.0.8 reports the static parameter source plus the
        // STS material (p,t); artifacts predating the snapshot field report
        // nothing and the UA degrades to the actual type (u,t). Both are
        // correct for their producer, so the stub follows the resolved jar.
        String snapshot = null;
        try {
            com.aliyun.credentials.models.CredentialModel.class.getField("credentialPath");
            snapshot = "p,t";
        } catch (NoSuchFieldException ignored) {
            // Older released artifact without the snapshot field.
        }
        java.util.Map<String, String> fields = UserAgentTestAccess.officialUserAgentFields("n", "sts", "static_sts", snapshot);
        fields.put("ep", "p");
        fields.put("pv", "n");
        return " " + Client.ACUA_PHASE2_PREFIX + " (" + UserAgentTestAccess.formatUserAgentFields(fields) + ")";
    }

    private static String officialBlock() throws Exception {
        java.util.Map<String, String> fields = UserAgentTestAccess.officialUserAgentFields("n", "anonymous", null);
        fields.put("ep", "p");
        fields.put("pv", "n");
        return " " + Client.ACUA_PHASE2_PREFIX + " (" + UserAgentTestAccess.formatUserAgentFields(fields) + ")";
    }

    @Test
    public void testConfig() throws Exception {
        GlobalParameters globalParameters = GlobalParameters.build(TeaConverter.buildMap(
                new TeaPair("headers", TeaConverter.buildMap(
                        new TeaPair("global-key", "global-value")
                )),
                new TeaPair("queries", TeaConverter.buildMap(
                        new TeaPair("global-query", "global-value")
                ))
        ));
        Config config = Config.build(TeaConverter.buildMap(
                new TeaPair("endpoint", "config.endpoint"),
                new TeaPair("endpointType", "public"),
                new TeaPair("network", "config.network"),
                new TeaPair("suffix", "config.suffix"),
                new TeaPair("protocol", "config.protocol"),
                new TeaPair("method", "config.method"),
                new TeaPair("regionId", "config.regionId"),
                new TeaPair("userAgent", "config.userAgent"),
                new TeaPair("readTimeout", 3000),
                new TeaPair("connectTimeout", 3000),
                new TeaPair("callTimeout", 5000),
                new TeaPair("httpProxy", "config.httpProxy"),
                new TeaPair("httpsProxy", "config.httpsProxy"),
                new TeaPair("noProxy", "config.noProxy"),
                new TeaPair("socks5Proxy", "config.socks5Proxy"),
                new TeaPair("socks5NetWork", "config.socks5NetWork"),
                new TeaPair("maxIdleConns", 128),
                new TeaPair("signatureVersion", "config.signatureVersion"),
                new TeaPair("signatureAlgorithm", "config.signatureAlgorithm"),
                new TeaPair("globalParameters", globalParameters),
                new TeaPair("key", "config.key"),
                new TeaPair("cert", "config.cert"),
                new TeaPair("ca", "config.ca"),
                new TeaPair("disableHttp2", false),
                new TeaPair("returnErrorResponse", true),
                new TeaPair("tlsMinVersion", "config.tlsMinVersion"),
                new TeaPair("enableUsageDataCollection", true)
        ));
        com.aliyun.credentials.models.Config creConfig = com.aliyun.credentials.models.Config.build(TeaConverter.buildMap(
                new TeaPair("accessKeyId", "accessKeyId"),
                new TeaPair("accessKeySecret", "accessKeySecret"),
                new TeaPair("securityToken", "securityToken"),
                new TeaPair("type", "sts")
        ));
        com.aliyun.credentials.Client credential = new com.aliyun.credentials.Client(creConfig);
        config.credential = credential;
        Client client = new Client(config);
        Assert.assertEquals("accessKeyId", client.getAccessKeyId());
        Assert.assertEquals("accessKeySecret", client.getAccessKeySecret());
        Assert.assertEquals("securityToken", client.getSecurityToken());
        Assert.assertEquals("sts", client.getType());

        creConfig = com.aliyun.credentials.models.Config.build(TeaConverter.buildMap(
                new TeaPair("bearerToken", "token"),
                new TeaPair("type", "bearer")
        ));
        credential = new com.aliyun.credentials.Client(creConfig);
        config.credential = credential;
        client = new Client(config);
        Assert.assertNull(client.getAccessKeyId());
        Assert.assertNull(client.getAccessKeySecret());
        Assert.assertNull(client.getSecurityToken());
        Assert.assertEquals("token", client.getBearerToken());
        Assert.assertEquals("bearer", client.getType());

        config.accessKeyId = "ak";
        config.accessKeySecret = "secret";
        config.securityToken = "token";
        config.type = "sts";
        client = new Client(config);
        Assert.assertEquals("ak", client.getAccessKeyId());
        Assert.assertEquals("secret", client.getAccessKeySecret());
        Assert.assertEquals("token", client.getSecurityToken());
        Assert.assertEquals("sts", client.getType());

        config.bearerToken = "token";
        config.type = "bearer";
        config.accessKeyId = "";
        config.accessKeySecret = "";
        config.securityToken = "";
        client = new Client(config);
        Assert.assertEquals(null, client.getAccessKeyId());
        Assert.assertEquals(null, client.getAccessKeySecret());
        Assert.assertEquals(null, client.getSecurityToken());
        Assert.assertEquals("bearer", client.getType());
        Assert.assertEquals("token", client.getBearerToken());

        config.bearerToken = "";
        config.type = "";
        config.accessKeyId = "";
        config.accessKeySecret = "";
        config.securityToken = "";
        config.credential = null;
        client = new Client(config);
        Assert.assertEquals("", client.getAccessKeyId());
        Assert.assertEquals("", client.getAccessKeySecret());
        Assert.assertEquals("", client.getSecurityToken());
        Assert.assertEquals("", client.getType());
        Assert.assertEquals("", client.getBearerToken());

        Assert.assertNull(client._spi);
        Assert.assertNull(client._endpointRule);
        Assert.assertNull(client._endpointMap);
        Assert.assertNull(client._productId);
        Assert.assertEquals("config.endpoint", client._endpoint);
        Assert.assertEquals("public", client._endpointType);
        Assert.assertEquals("config.network", client._network);
        Assert.assertEquals("config.suffix", client._suffix);
        Assert.assertEquals("config.protocol", client._protocol);
        Assert.assertEquals("config.method", client._method);
        Assert.assertEquals("config.regionId", client._regionId);
        Assert.assertEquals("config.userAgent", client._userAgent);
        Assert.assertEquals(3000, (int) client._readTimeout);
        Assert.assertEquals(3000, (int) client._connectTimeout);
        Assert.assertEquals(5000, (int) client._callTimeout);
        Assert.assertEquals("config.httpProxy", client._httpProxy);
        Assert.assertEquals("config.httpsProxy", client._httpsProxy);
        Assert.assertEquals("config.noProxy", client._noProxy);
        Assert.assertEquals("config.socks5Proxy", client._socks5Proxy);
        Assert.assertEquals("config.socks5NetWork", client._socks5NetWork);
        Assert.assertEquals(128, (int) client._maxIdleConns);
        Assert.assertEquals("config.signatureVersion", client._signatureVersion);
        Assert.assertEquals("config.signatureAlgorithm", client._signatureAlgorithm);
        Assert.assertEquals("global-value", client._globalParameters.getHeaders().get("global-key"));
        Assert.assertEquals("global-value", client._globalParameters.getQueries().get("global-query"));
        Assert.assertEquals("config.key", client._key);
        Assert.assertEquals("config.cert", client._cert);
        Assert.assertEquals("config.ca", client._ca);
        Assert.assertEquals(false, client._disableHttp2);
        Assert.assertEquals(true, client._returnErrorResponse);
        Assert.assertTrue(client._enableUsageDataCollection);
        Assert.assertEquals("config.tlsMinVersion", client._tlsMinVersion);

        client.addRequestInterceptor(new RequestInterceptor() {
            @Override
            public TeaRequest modifyRequest(InterceptorContext interceptorContext, AttributeMap attributeMap) {
                return interceptorContext.teaRequest();
            }
        });
        client.addResponseInterceptor(new ResponseInterceptor() {
            @Override
            public TeaResponse modifyResponse(InterceptorContext interceptorContext, AttributeMap attributeMap) {
                return interceptorContext.teaResponse();
            }
        });
        client.addRuntimeOptionsInterceptor(new RuntimeOptionsInterceptor() {
            @Override
            public Map<String, Object> modifyRuntimeOptions(InterceptorContext interceptorContext, AttributeMap attributeMap) {
                return interceptorContext.runtimeOptions();
            }
        });
        Field field = Client.class.getDeclaredField("interceptorChain");
        field.setAccessible(true);
        Assert.assertTrue(field.get(client) instanceof InterceptorChain);
    }

    public static Config createConfig() throws Exception {
        GlobalParameters globalParameters = GlobalParameters.build(TeaConverter.buildMap(
                new TeaPair("headers", TeaConverter.buildMap(
                        new TeaPair("global-key", "global-value")
                )),
                new TeaPair("queries", TeaConverter.buildMap(
                        new TeaPair("global-query", "global-value")
                ))
        ));
        Config config = Config.build(TeaConverter.buildMap(
                new TeaPair("accessKeyId", "ak"),
                new TeaPair("accessKeySecret", "secret"),
                new TeaPair("securityToken", "token"),
                new TeaPair("type", "sts"),
                new TeaPair("userAgent", "config.userAgent"),
                new TeaPair("readTimeout", 3000),
                new TeaPair("connectTimeout", 3000),
                new TeaPair("maxIdleConns", 128),
                new TeaPair("signatureVersion", "config.signatureVersion"),
                new TeaPair("signatureAlgorithm", "ACS3-HMAC-SHA256"),
                new TeaPair("globalParameters", globalParameters),
                new TeaPair("disableHttp2", true),
                new TeaPair("tlsMinVersion", "TLSv1.2")
        ));
        return config;
    }

    public static Config createBearerTokenConfig() throws Exception {
        com.aliyun.credentials.models.Config creConfig = com.aliyun.credentials.models.Config.build(TeaConverter.buildMap(
                new TeaPair("bearerToken", "token"),
                new TeaPair("type", "bearer")
        ));
        com.aliyun.credentials.Client credential = new com.aliyun.credentials.Client(creConfig);
        Config config = Config.build(TeaConverter.buildMap(
                new TeaPair("credential", credential)
        ));
        return config;
    }

    public static Config createAnonymousConfig() throws Exception {
        return new Config();
    }

    public static RuntimeOptions createRuntimeOptions() throws Exception {
        ExtendsParameters extendsParameters = ExtendsParameters.build(TeaConverter.buildMap(
                new TeaPair("headers", TeaConverter.buildMap(
                        new TeaPair("extends-key", "extends-value")
                )),
                new TeaPair("queries", TeaConverter.buildMap(
                        new TeaPair("extends-key", "extends-value")
                ))
        ));
        RuntimeOptions runtime = RuntimeOptions.build(TeaConverter.buildMap(
                new TeaPair("readTimeout", 4000),
                new TeaPair("connectTimeout", 4000),
                new TeaPair("maxIdleConns", 100),
                new TeaPair("autoretry", true),
                new TeaPair("maxAttempts", 1),
                new TeaPair("backoffPolicy", "no"),
                new TeaPair("backoffPeriod", 1),
                new TeaPair("ignoreSSL", true),
                new TeaPair("extendsParameters", extendsParameters)
        ));
        return runtime;
    }

    public static OpenApiRequest createOpenApiRequest() throws Exception {
        java.util.Map<String, Object> query = new java.util.HashMap<>();
        query.put("key1", "value");
        query.put("key2", 1);
        query.put("key3", true);
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("key1", "value");
        body.put("key2", 1);
        body.put("key3", true);
        java.util.Map<String, String> headers = TeaConverter.buildMap(
                new TeaPair("for-test", "sdk")
        );
        OpenApiRequest req = OpenApiRequest.build(TeaConverter.buildMap(
                new TeaPair("headers", headers),
                new TeaPair("query", com.aliyun.openapiutil.Client.query(query)),
                new TeaPair("body", com.aliyun.openapiutil.Client.parseToMap(body))
        ));
        return req;
    }

    @Test
    public void testCallApiForRPCWithV2Sign_AK_Form() throws Exception {
        StringBuilder requestBody = new StringBuilder();
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        for (String key : ((java.util.Map<String, Object>) request.body).keySet()) {
            requestBody.append(key).append("=").append(((Map<?, ?>) request.body).get(key));
            requestBody.append("&");
        }
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(anyUrl()).withRequestBody(equalTo(requestBody.deleteCharAt(requestBody.length() - 1).toString()))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withQueryParam("global-query", equalTo("global-value"))
                .withQueryParam("extends-key", equalTo("extends-value"))
                .withQueryParam("Action", equalTo("TestAPI"))
                .withQueryParam("Version", equalTo("2022-06-01"))
                .withQueryParam("AccessKeyId", equalTo("ak"))
                .withQueryParam("SecurityToken", equalTo("token"))
                .withQueryParam("SignatureVersion", equalTo("1.0"))
                .withQueryParam("SignatureMethod", equalTo("HMAC-SHA256"))
                .withQueryParam("Format", equalTo("json"))
                .withQueryParam("Timestamp", matching(".+"))
                .withQueryParam("SignatureNonce", matching(".+"))
                .withQueryParam("Signature", matching(".+"))
                .withHeader("global-key", equalTo("global-value"))
                .withHeader("extends-key", equalTo("extends-value"))
                .withHeader("host", matching("localhost:[0-9]+"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("user-agent", equalTo(com.aliyun.teautil.Common.getUserAgent(null) + credentialBlock() + " acuc/0.1 (config.userAgent)"))
                .withHeader("content-type", equalTo("application/x-www-form-urlencoded"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("ClassId"));
        Assert.assertEquals(123L, ((Map) result.get("body")).get("UserId"));
        Assert.assertEquals(200, result.get("statusCode"));

        // bearer token
        config = ClientTest.createBearerTokenConfig();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        stubFor(post(anyUrl())
                .withQueryParam("Action", equalTo("TestAPI"))
                .withQueryParam("Version", equalTo("2022-06-01"))
                .withQueryParam("Format", equalTo("json"))
                .withQueryParam("BearerToken", equalTo("token"))
                .withQueryParam("SignatureType", equalTo("BEARERTOKEN"))
                // .withHeader("authorization", equalTo("bearer token"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals(200, result.get("statusCode"));

        // Anonymous error
        config = ClientTest.createAnonymousConfig();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        try {
            client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", e.getMessage());
            Assert.assertEquals("InvalidCredentials", e.getCode());
        }
    }

    @Test
    public void testCallApiDirectConfigAccessKeyReportsParameterPath() throws Exception {
        Config config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        config.securityToken = null;
        config.type = null;
        config.userAgent = "example";
        Client client = new Client(config);
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(anyUrl()).willReturn(aResponse().withStatus(200)
                .withBody("{\"AppId\":\"test\"}")
                .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        client.callApi(params, ClientTest.createOpenApiRequest(), ClientTest.createRuntimeOptions());
        List<com.github.tomakehurst.wiremock.verification.LoggedRequest> sent = wireMock.findAll(postRequestedFor(anyUrl()));
        Assert.assertEquals(1, sent.size());
        String ua = sent.get(0).getHeader("user-agent");
        String expectedCp;
        try {
            com.aliyun.credentials.models.CredentialModel.class.getField("credentialPath");
            expectedCp = "p,a";
        } catch (NoSuchFieldException ignored) {
            expectedCp = "u,a";
        }
        Assert.assertTrue("expected cp=" + expectedCp + " and ac=n, got: " + ua,
                ua.contains(";ac=n;cp=" + expectedCp + ";"));
        Assert.assertTrue("expected acuc caller block, got: " + ua, ua.contains("acuc/0.1 (example)"));
        Assert.assertFalse("direct Config AK must not degrade to a bare cp=u: " + ua, ua.contains("cp=u;"));
    }

    @Test
    public void testCallApiAnonymousDirectConfigAccessKeyReportsNoCredential() throws Exception {
        Config config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        config.securityToken = null;
        config.type = null;
        config.userAgent = "example";
        Client client = new Client(config);
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(anyUrl()).willReturn(aResponse().withStatus(200)
                .withBody("{\"AppId\":\"test\"}")
                .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        client.callApi(params, ClientTest.createOpenApiRequest(), ClientTest.createRuntimeOptions());
        List<com.github.tomakehurst.wiremock.verification.LoggedRequest> sent = wireMock.findAll(postRequestedFor(anyUrl()));
        Assert.assertEquals(1, sent.size());
        String ua = sent.get(0).getHeader("user-agent");
        Assert.assertTrue("expected cp=n and ac=n, got: " + ua, ua.contains(";ac=n;cp=n;"));
        Assert.assertTrue("expected acuc caller block, got: " + ua, ua.contains("acuc/0.1 (example)"));
        Assert.assertFalse("anonymous must not report parameter path: " + ua, ua.contains("cp=p"));
        Assert.assertFalse("anonymous must not report credential path: " + ua, ua.contains("cp=u"));
    }

    private Params anonymousParams() throws Exception {
        return Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
    }

    private Client anonymousClient() throws Exception {
        Config config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        config.securityToken = null;
        config.type = null;
        config.userAgent = "example";
        return new Client(config);
    }

    @Test
    public void testCallApiAnonymousReportsInjectedBearer() throws Exception {
        Client client = anonymousClient();
        stubFor(post(anyUrl()).willReturn(aResponse().withStatus(200)
                .withBody("{\"AppId\":\"test\"}")
                .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        request.headers.put("Authorization", "Bearer token-value");
        client.callApi(anonymousParams(), request, ClientTest.createRuntimeOptions());
        String ua = wireMock.findAll(postRequestedFor(anyUrl())).get(0).getHeader("user-agent");
        Assert.assertTrue("expected injected bearer cp=u,b, got: " + ua, ua.contains(";cp=u,b;"));
    }

    @Test
    public void testCallApiAnonymousReportsInjectedIdToken() throws Exception {
        Client client = anonymousClient();
        stubFor(post(anyUrl()).willReturn(aResponse().withStatus(200)
                .withBody("{\"AppId\":\"test\"}")
                .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        request.headers.put("x-acs-zero-trust-idtoken", "id-token-value");
        client.callApi(anonymousParams(), request, ClientTest.createRuntimeOptions());
        String ua = wireMock.findAll(postRequestedFor(anyUrl())).get(0).getHeader("user-agent");
        Assert.assertTrue("expected injected id token cp=u,d, got: " + ua, ua.contains(";cp=u,d;"));
    }

    @Test
    public void testCallApiForRPCWithV2Sign_Anonymous_JSON() throws Exception {
        StringBuilder requestBody = new StringBuilder();
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        for (String key : ((java.util.Map<String, Object>) request.body).keySet()) {
            requestBody.append(key).append("=").append(((Map<?, ?>) request.body).get(key));
            requestBody.append("&");
        }
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "json"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(anyUrl()).withRequestBody(equalTo(requestBody.deleteCharAt(requestBody.length() - 1).toString()))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withQueryParam("global-query", equalTo("global-value"))
                .withQueryParam("extends-key", equalTo("extends-value"))
                .withQueryParam("Action", equalTo("TestAPI"))
                .withQueryParam("Version", equalTo("2022-06-01"))
                .withQueryParam("Format", equalTo("json"))
                .withQueryParam("Timestamp", matching(".+"))
                .withQueryParam("SignatureNonce", matching(".+"))
                .withHeader("global-key", equalTo("global-value"))
                .withHeader("extends-key", equalTo("extends-value"))
                .withHeader("host", matching("localhost:[0-9]+"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("user-agent", equalTo(com.aliyun.teautil.Common.getUserAgent(null) + officialBlock() + " acuc/0.1 (config.userAgent)"))
                .withHeader("content-type", equalTo("application/x-www-form-urlencoded"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("ClassId"));
        Assert.assertEquals(123L, ((Map) result.get("body")).get("UserId"));
        Assert.assertEquals(200, result.get("statusCode"));
    }

    @Test
    public void testCallApiWithRuntimeDomain() throws Exception {
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "original-endpoint.example.com";
        Client client = new Client(config);
        
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        runtime.domain = "localhost:" + wireMock.port();
        
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTP"),
                new TeaPair("pathname", "/"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        
        // Verify that the request is actually sent to the address specified in the domain (localhost:port)
        stubFor(post(anyUrl())
                .withQueryParam("Action", equalTo("TestAPI"))
                .withQueryParam("Version", equalTo("2022-06-01"))
                .withQueryParam("AccessKeyId", equalTo("ak"))
                .withQueryParam("SecurityToken", equalTo("token"))
                .withQueryParam("SignatureVersion", equalTo("1.0"))
                .withQueryParam("SignatureMethod", equalTo("HMAC-SHA256"))
                .withQueryParam("Format", equalTo("json"))
                .withQueryParam("Timestamp", matching(".+"))
                .withQueryParam("SignatureNonce", matching(".+"))
                .withQueryParam("Signature", matching(".+"))
                .withHeader("host", equalTo("original-endpoint.example.com"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "TEST-REQUEST-ID-WITH-DOMAIN")));
        
        Map<String, ?> result = client.callApi(params, request, runtime);
        
        Assert.assertEquals(200, result.get("statusCode"));
        Assert.assertEquals("TEST-REQUEST-ID-WITH-DOMAIN", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        
        verify(postRequestedFor(urlMatching("/\\?.*"))
                .withHeader("host", equalTo("original-endpoint.example.com")));
    }

    @Test
    public void testCallApiForROAWithV2Sign_AK_Form() throws Exception {
        StringBuilder requestBody = new StringBuilder();
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        for (String key : ((java.util.Map<String, Object>) request.body).keySet()) {
            requestBody.append(key).append("=").append(((Map<?, ?>) request.body).get(key));
            requestBody.append("&");
        }
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(urlMatching("/test\\?.+")).withRequestBody(equalTo(requestBody.deleteCharAt(requestBody.length() - 1).toString()))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withQueryParam("global-query", equalTo("global-value"))
                .withQueryParam("extends-key", equalTo("extends-value"))
                .withHeader("global-key", equalTo("global-value"))
                .withHeader("extends-key", equalTo("extends-value"))
                .withHeader("for-test", matching("sdk"))
                .withHeader("date", matching(".+"))
                .withHeader("host", matching("localhost:[0-9]+"))
                .withHeader("accept", equalTo("application/json"))
                .withHeader("x-acs-signature-nonce", matching(".+"))
                .withHeader("x-acs-signature-method", equalTo("HMAC-SHA256"))
                .withHeader("x-acs-signature-version", equalTo("1.0"))
                .withHeader("x-acs-accesskey-id", equalTo("ak"))
                .withHeader("x-acs-security-token", equalTo("token"))
                .withHeader("authorization", matching("acs ak:.+"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("user-agent", equalTo(com.aliyun.teautil.Common.getUserAgent(null) + credentialBlock() + " acuc/0.1 (config.userAgent)"))
                .withHeader("content-type", equalTo("application/x-www-form-urlencoded"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("ClassId"));
        Assert.assertEquals(123L, ((Map) result.get("body")).get("UserId"));
        Assert.assertEquals(200, result.get("statusCode"));

        // bearer token
        config = ClientTest.createBearerTokenConfig();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        stubFor(post(anyUrl())
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("accept", equalTo("application/json"))
                .withHeader("x-acs-bearer-token", equalTo("token"))
                .withHeader("x-acs-signature-type", equalTo("BEARERTOKEN"))
                // .withHeader("authorization", equalTo("bearer token"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals(200, result.get("statusCode"));

        // Anonymous error
        config = ClientTest.createAnonymousConfig();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        try {
            client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", e.getMessage());
            Assert.assertEquals("InvalidCredentials", e.getCode());
        }

        params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "json"),
                new TeaPair("bodyType", "json")
        ));
        // bearer token
        config = ClientTest.createBearerTokenConfig();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        stubFor(post(anyUrl())
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("accept", equalTo("application/json"))
                .withHeader("x-acs-bearer-token", equalTo("token"))
                .withHeader("x-acs-signature-type", equalTo("BEARERTOKEN"))
                // .withHeader("authorization", equalTo("bearer token"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals(200, result.get("statusCode"));

        // Anonymous error
        config = ClientTest.createAnonymousConfig();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        try {
            client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", e.getMessage());
            Assert.assertEquals("InvalidCredentials", e.getCode());
        }
    }

    @Test
    public void testCallApiForROAWithV2Sign_Anonymous_JSON() throws Exception {
        String requestBody = "{\"key1\":\"value\",\"key2\":1,\"key3\":true}";
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "json"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(urlMatching("/test\\?.+")).withRequestBody(equalToJson(requestBody))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withQueryParam("global-query", equalTo("global-value"))
                .withQueryParam("extends-key", equalTo("extends-value"))
                .withHeader("global-key", equalTo("global-value"))
                .withHeader("extends-key", equalTo("extends-value"))
                .withHeader("for-test", matching("sdk"))
                .withHeader("date", matching(".+"))
                .withHeader("host", matching("localhost:[0-9]+"))
                .withHeader("accept", equalTo("application/json"))
                .withHeader("x-acs-signature-nonce", matching(".+"))
                .withHeader("x-acs-signature-method", equalTo("HMAC-SHA256"))
                .withHeader("x-acs-signature-version", equalTo("1.0"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("user-agent", equalTo(com.aliyun.teautil.Common.getUserAgent(null) + officialBlock() + " acuc/0.1 (config.userAgent)"))
                .withHeader("content-type", equalTo("application/json; charset=UTF-8"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("ClassId"));
        Assert.assertEquals(123L, ((Map) result.get("body")).get("UserId"));
        Assert.assertEquals(200, result.get("statusCode"));
    }

    @Test
    public void testCallApiWithRuntimeDomainForROA() throws Exception {
        String requestBody = "{\"key1\":\"value\",\"key2\":1,\"key3\":true}";
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.signatureAlgorithm = "v2";
        config.endpoint = "original-roa-endpoint.example.com";
        Client client = new Client(config);
        
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        runtime.domain = "localhost:" + wireMock.port();
        
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTP"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "json"),
                new TeaPair("bodyType", "json")
        ));
        
        // Verify request is actually sent to the address specified by the domain.
        stubFor(post(urlMatching("/test\\?.+")).withRequestBody(equalToJson(requestBody))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withHeader("host", equalTo("original-roa-endpoint.example.com"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("accept", equalTo("application/json"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "TEST-ROA-REQUEST-ID-WITH-DOMAIN")));
        
        Map<String, ?> result = client.callApi(params, request, runtime);
        
        Assert.assertEquals(200, result.get("statusCode"));
        Assert.assertEquals("TEST-ROA-REQUEST-ID-WITH-DOMAIN", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        
        verify(postRequestedFor(urlMatching("/test\\?.*"))
                .withHeader("host", equalTo("original-roa-endpoint.example.com")));
    }

    @Test
    public void testCallApiForRPCWithV3Sign_AK_Form() throws Exception {
        StringBuilder requestBody = new StringBuilder();
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        for (String key : ((java.util.Map<String, Object>) request.body).keySet()) {
            requestBody.append(key).append("=").append(((Map<?, ?>) request.body).get(key));
            requestBody.append("&");
        }
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(anyUrl()).withRequestBody(equalTo(requestBody.deleteCharAt(requestBody.length() - 1).toString()))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withQueryParam("global-query", equalTo("global-value"))
                .withQueryParam("extends-key", equalTo("extends-value"))
                .withHeader("global-key", equalTo("global-value"))
                .withHeader("extends-key", equalTo("extends-value"))
                .withHeader("for-test", matching("sdk"))
                .withHeader("host", matching("localhost:[0-9]+"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("x-acs-date", matching(".+"))
                .withHeader("x-acs-signature-nonce", matching(".+"))
                .withHeader("x-acs-content-sha256", matching(".+"))
                .withHeader("accept", matching("application/json"))
                .withHeader("x-acs-accesskey-id", equalTo("ak"))
                .withHeader("x-acs-security-token", equalTo("token"))
                .withHeader("x-acs-credentials-provider", equalTo("static_sts"))
                .withHeader("Authorization", matching("ACS3-HMAC-SHA256 Credential=ak,SignedHeaders=content-type;host;" +
                        "x-acs-accesskey-id;x-acs-action;x-acs-content-sha256;x-acs-credentials-provider;x-acs-date;x-acs-security-token;" +
                        "x-acs-signature-nonce;x-acs-version,Signature=.+"))
                .withHeader("user-agent", equalTo(com.aliyun.teautil.Common.getUserAgent(null) + credentialBlock() + " acuc/0.1 (config.userAgent)"))
                .withHeader("content-type", equalTo("application/x-www-form-urlencoded"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("ClassId"));
        Assert.assertEquals(123L, ((Map) result.get("body")).get("UserId"));
        Assert.assertEquals(200, result.get("statusCode"));

        // bearer token
        config = ClientTest.createBearerTokenConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        stubFor(post(anyUrl())
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("accept", equalTo("application/json"))
                .withHeader("x-acs-bearer-token", equalTo("token"))
                .withQueryParam("SignatureType", equalTo("BEARERTOKEN"))
                // .withHeader("authorization", equalTo("bearer token"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals(200, result.get("statusCode"));

        // Anonymous error
        config = ClientTest.createAnonymousConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        try {
            client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", e.getMessage());
            Assert.assertEquals("InvalidCredentials", e.getCode());
        }
    }

    @Test
    public void testCallApiForRPCWithV3Sign_Anonymous_JSON() throws Exception {
        String requestBody = "{\"key1\":\"value\",\"key2\":1,\"key3\":true}";
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "json"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(anyUrl()).withRequestBody(equalToJson(requestBody))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withQueryParam("global-query", equalTo("global-value"))
                .withQueryParam("extends-key", equalTo("extends-value"))
                .withHeader("global-key", equalTo("global-value"))
                .withHeader("extends-key", equalTo("extends-value"))
                .withHeader("for-test", matching("sdk"))
                .withHeader("host", matching("localhost:[0-9]+"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("x-acs-date", matching(".+"))
                .withHeader("x-acs-signature-nonce", matching(".+"))
                .withHeader("x-acs-content-sha256", matching(".+"))
                .withHeader("accept", matching("application/json"))
                .withHeader("user-agent", equalTo(com.aliyun.teautil.Common.getUserAgent(null) + officialBlock() + " acuc/0.1 (config.userAgent)"))
                .withHeader("content-type", equalTo("application/json; charset=UTF-8"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("ClassId"));
        Assert.assertEquals(123L, ((Map) result.get("body")).get("UserId"));
        Assert.assertEquals(200, result.get("statusCode"));
    }

    @Test
    public void testCallApiWithRuntimeDomainForV3Sign() throws Exception {
        String requestBody = "{\"key1\":\"value\",\"key2\":1,\"key3\":true}";
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.endpoint = "original-v3-endpoint.example.com";
        Client client = new Client(config);
        
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        // Set the domain to point to the WireMock server.
        runtime.domain = "localhost:" + wireMock.port();
        
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTP"),
                new TeaPair("pathname", "/"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "json"),
                new TeaPair("bodyType", "json")
        ));
        
        stubFor(post(anyUrl()).withRequestBody(equalToJson(requestBody))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withHeader("host", equalTo("original-v3-endpoint.example.com"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("x-acs-date", matching(".+"))
                .withHeader("x-acs-signature-nonce", matching(".+"))
                .withHeader("x-acs-content-sha256", matching(".+"))
                .withHeader("Authorization", matching("ACS3-HMAC-SHA256 Credential=ak,SignedHeaders=.+,Signature=.+"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "TEST-V3-REQUEST-ID-WITH-DOMAIN")));
        
        Map<String, ?> result = client.callApi(params, request, runtime);
        
        Assert.assertEquals(200, result.get("statusCode"));
        Assert.assertEquals("TEST-V3-REQUEST-ID-WITH-DOMAIN", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        
        // verify the host header shows the original endpoint.
        verify(postRequestedFor(urlMatching("/\\?.*"))
                .withHeader("host", equalTo("original-v3-endpoint.example.com")));
    }

    @Test
    public void testCallApiForROAWithV3Sign_AK_Form() throws Exception {
        StringBuilder requestBody = new StringBuilder();
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        for (String key : ((java.util.Map<String, Object>) request.body).keySet()) {
            requestBody.append(key).append("=").append(((Map<?, ?>) request.body).get(key));
            requestBody.append("&");
        }
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(urlMatching("/test\\?.+")).withRequestBody(equalTo(requestBody.deleteCharAt(requestBody.length() - 1).toString()))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withQueryParam("global-query", equalTo("global-value"))
                .withQueryParam("extends-key", equalTo("extends-value"))
                .withHeader("global-key", equalTo("global-value"))
                .withHeader("extends-key", equalTo("extends-value"))
                .withHeader("for-test", matching("sdk"))
                .withHeader("host", matching("localhost:[0-9]+"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("x-acs-date", matching(".+"))
                .withHeader("x-acs-signature-nonce", matching(".+"))
                .withHeader("x-acs-content-sha256", matching(".+"))
                .withHeader("accept", matching("application/json"))
                .withHeader("x-acs-accesskey-id", equalTo("ak"))
                .withHeader("x-acs-security-token", equalTo("token"))
                .withHeader("x-acs-credentials-provider", equalTo("static_sts"))
                .withHeader("Authorization", matching("ACS3-HMAC-SHA256 Credential=ak,SignedHeaders=content-type;host;" +
                        "x-acs-accesskey-id;x-acs-action;x-acs-content-sha256;x-acs-credentials-provider;x-acs-date;x-acs-security-token;" +
                        "x-acs-signature-nonce;x-acs-version,Signature=.+"))
                .withHeader("user-agent", equalTo(com.aliyun.teautil.Common.getUserAgent(null) + credentialBlock() + " acuc/0.1 (config.userAgent)"))
                .withHeader("content-type", equalTo("application/x-www-form-urlencoded"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("ClassId"));
        Assert.assertEquals(123L, ((Map) result.get("body")).get("UserId"));
        Assert.assertEquals(200, result.get("statusCode"));

        // bearer token
        config = ClientTest.createBearerTokenConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        stubFor(post(anyUrl())
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("accept", equalTo("application/json"))
                .withHeader("x-acs-bearer-token", equalTo("token"))
                .withHeader("x-acs-signature-type", equalTo("BEARERTOKEN"))
                // .withHeader("authorization", equalTo("bearer token"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals(200, result.get("statusCode"));

        // Anonymous error
        config = ClientTest.createAnonymousConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        try {
            client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", e.getMessage());
            Assert.assertEquals("InvalidCredentials", e.getCode());
        }
    }

    @Test
    public void testCallApiForROAWithV3Sign_Anonymous_JSON() throws Exception {
        String requestBody = "{\"key1\":\"value\",\"key2\":1,\"key3\":true}";
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "json"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(urlMatching("/test\\?.+")).withRequestBody(equalToJson(requestBody))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withQueryParam("global-query", equalTo("global-value"))
                .withQueryParam("extends-key", equalTo("extends-value"))
                .withHeader("global-key", equalTo("global-value"))
                .withHeader("extends-key", equalTo("extends-value"))
                .withHeader("for-test", matching("sdk"))
                .withHeader("host", matching("localhost:[0-9]+"))
                .withHeader("x-acs-version", equalTo("2022-06-01"))
                .withHeader("x-acs-action", equalTo("TestAPI"))
                .withHeader("x-acs-date", matching(".+"))
                .withHeader("x-acs-signature-nonce", matching(".+"))
                .withHeader("x-acs-content-sha256", matching(".+"))
                .withHeader("accept", matching("application/json"))
                .withHeader("user-agent", equalTo(com.aliyun.teautil.Common.getUserAgent(null) + officialBlock() + " acuc/0.1 (config.userAgent)"))
                .withHeader("content-type", equalTo("application/json; charset=UTF-8"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("ClassId"));
        Assert.assertEquals(123L, ((Map) result.get("body")).get("UserId"));
        Assert.assertEquals(200, result.get("statusCode"));
    }

    @Test
    public void testResponseBodyType() throws Exception {
        StringBuilder requestBody = new StringBuilder();
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        for (String key : ((java.util.Map<String, Object>) request.body).keySet()) {
            requestBody.append(key).append("=").append(((Map<?, ?>) request.body).get(key));
            requestBody.append("&");
        }
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(urlMatching("/test\\?.+"))
                .withRequestBody(equalTo(requestBody.deleteCharAt(requestBody.length() - 1).toString()))
                .withQueryParam("key1", equalTo("value"))
                .withQueryParam("key2", equalTo("1"))
                .withQueryParam("key3", equalTo("true"))
                .withQueryParam("global-query", equalTo("global-value"))
                .withQueryParam("extends-key", equalTo("extends-value"))
                .withHeader("content-type", equalTo("application/x-www-form-urlencoded"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("AppId"));
        Assert.assertEquals("test", ((Map) result.get("body")).get("ClassId"));
        Assert.assertEquals(123L, ((Map) result.get("body")).get("UserId"));
        Assert.assertEquals(200, result.get("statusCode"));

        params.bodyType = "array";
        responseBody = "[\"AppId\", \"ClassId\", \"UserId\"]";
        stubFor(post(urlMatching("/test\\?.+"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("AppId", ((List) result.get("body")).get(0));
        Assert.assertEquals("ClassId", ((List) result.get("body")).get(1));
        Assert.assertEquals("UserId", ((List) result.get("body")).get(2));
        Assert.assertEquals(200, result.get("statusCode"));

        params.bodyType = "string";
        result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("[\"AppId\", \"ClassId\", \"UserId\"]", result.get("body"));
        Assert.assertEquals(200, result.get("statusCode"));

        params.bodyType = "byte";
        stubFor(post(urlMatching("/test\\?.+"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody.getBytes("UTF-8"))
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals("[\"AppId\", \"ClassId\", \"UserId\"]", new String((byte[]) result.get("body"), "UTF-8"));
        Assert.assertEquals(200, result.get("statusCode"));

        responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
                ", \"Description\":\"error description\", \"AccessDeniedDetail\":{}}";
        stubFor(post(urlMatching("/test\\?.+"))
                .willReturn(aResponse().withStatus(400).withBody(responseBody.getBytes("UTF-8"))
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        try {
            result = client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", e.getMessage());
            Assert.assertEquals("error code", e.getCode());
            Assert.assertEquals(400, (int) e.getStatusCode());
            Assert.assertEquals("null", e.getDetail());
            Assert.assertNull(e.getAccessDeniedDetail().get("test"));
        }

        responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
                ", \"Description\":\"error description\", \"AccessDeniedDetail\":{}, \"accessDeniedDetail\":{\"test\": 0}}";
        stubFor(post(urlMatching("/test\\?.+"))
                .willReturn(aResponse().withStatus(400).withBody(responseBody.getBytes("UTF-8"))
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        try {
            result = client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", e.getMessage());
            Assert.assertEquals("error code", e.getCode());
            Assert.assertEquals(400, (int) e.getStatusCode());
            Assert.assertEquals("null", e.getDetail());
            Assert.assertNull(e.getAccessDeniedDetail().get("test"));
        }

        responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
                ", \"Description\":\"error description\", \"accessDeniedDetail\":{\"test\": 0}}";
        stubFor(post(urlMatching("/test\\?.+"))
                .willReturn(aResponse().withStatus(400).withBody(responseBody.getBytes("UTF-8"))
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        try {
            result = client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", e.getMessage());
            Assert.assertEquals("error code", e.getCode());
            Assert.assertEquals(400, (int) e.getStatusCode());
            Assert.assertEquals("null", e.getDetail());
            Assert.assertEquals(0L, (long) e.getAccessDeniedDetail().get("test"));
        }

        responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
                ", \"Description\":\"error description\", \"Detail\":\"error detail\", \"AccessDeniedDetail\":{}}";
        stubFor(post(urlMatching("/test\\?.+"))
                .willReturn(aResponse().withStatus(400).withBody(responseBody.getBytes("UTF-8"))
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        try {
            result = client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", e.getMessage());
            Assert.assertEquals("error code", e.getCode());
            Assert.assertEquals(400, (int) e.getStatusCode());
            Assert.assertEquals("error detail", e.getDetail());
        }

        responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
                ", \"Description\":\"error description\", \"Detail\":\"pascal detail\", \"detail\":\"camel detail\"}";
        stubFor(post(urlMatching("/test\\?.+"))
                .willReturn(aResponse().withStatus(400).withBody(responseBody.getBytes("UTF-8"))
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        try {
            result = client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", e.getMessage());
            Assert.assertEquals("error code", e.getCode());
            Assert.assertEquals(400, (int) e.getStatusCode());
            Assert.assertEquals("pascal detail", e.getDetail());
        }

        responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
                ", \"Description\":\"error description\", \"detail\":\"camel detail\"}";
        stubFor(post(urlMatching("/test\\?.+"))
                .willReturn(aResponse().withStatus(400).withBody(responseBody.getBytes("UTF-8"))
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));
        try {
            result = client.callApi(params, request, runtime);
        } catch (TeaException e) {
            Assert.assertEquals("code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", e.getMessage());
            Assert.assertEquals("error code", e.getCode());
            Assert.assertEquals(400, (int) e.getStatusCode());
            Assert.assertEquals("camel detail", e.getDetail());
        }

    }
    
    public static Params createCallApiParams(String style, String reqBodyType) throws Exception {
        return Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", style),
                new TeaPair("reqBodyType", reqBodyType),
                new TeaPair("bodyType", "json")
        ));
    }

    public static void assertErrorResponse(Map<String, ?> result) {
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("headers")).get("x-acs-request-id"));
        Assert.assertEquals(400, result.get("statusCode"));
        Assert.assertEquals("error code", ((Map) result.get("body")).get("Code"));
        Assert.assertEquals("error message", ((Map) result.get("body")).get("Message"));
        Assert.assertEquals("A45EE076-334D-5012-9746-A8F828D20FD4", ((Map) result.get("body")).get("RequestId"));
    }

    public static void assertErrorResponseException(TeaException e) {
        Assert.assertEquals("code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", e.getMessage());
        Assert.assertEquals("error code", e.getCode());
        Assert.assertEquals(400, (int) e.getStatusCode());
    }

    public static void assertThrowErrorResponse(Client client, Params params, OpenApiRequest request, RuntimeOptions runtime) throws Exception {
        try {
            client.callApi(params, request, runtime);
            Assert.fail();
        } catch (TeaException e) {
            ClientTest.assertErrorResponseException(e);
        }
    }

    @Test
    public void testReturnErrorResponse() throws Exception {
        String responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"}";
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        Params params = ClientTest.createCallApiParams("RPC", "json");
        Config config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();

        stubFor(post(anyUrl())
                .willReturn(aResponse().withStatus(400).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));

        Client client = new Client(config);
        ClientTest.assertThrowErrorResponse(client, params, request, runtime);

        config.returnErrorResponse = true;
        client = new Client(config);
        Map<String, ?> result = client.callApi(params, request, runtime);
        ClientTest.assertErrorResponse(result);

        config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        config.signatureAlgorithm = "v2";
        config.returnErrorResponse = true;
        client = new Client(config);

        params = ClientTest.createCallApiParams("RPC", "json");
        result = client.callApi(params, request, runtime);
        ClientTest.assertErrorResponse(result);

        params = ClientTest.createCallApiParams("ROA", "json");
        result = client.callApi(params, request, runtime);
        ClientTest.assertErrorResponse(result);

        params = ClientTest.createCallApiParams("ROA", "formData");
        result = client.callApi(params, request, runtime);
        ClientTest.assertErrorResponse(result);
    }

    @Test
    public void testRuntimeReturnErrorResponsePriority() throws Exception {
        String responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"}";
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        OpenApiRequest request = ClientTest.createOpenApiRequest();
        Params params = ClientTest.createCallApiParams("RPC", "json");
        Config config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();

        stubFor(post(anyUrl())
                .willReturn(aResponse().withStatus(400).withBody(responseBody)
                        .withHeader("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")));

        runtime.returnErrorResponse = true;
        Client client = new Client(config);
        Map<String, ?> result = client.callApi(params, request, runtime);
        ClientTest.assertErrorResponse(result);

        config.signatureAlgorithm = "v2";
        client = new Client(config);

        params = ClientTest.createCallApiParams("RPC", "json");
        result = client.callApi(params, request, runtime);
        ClientTest.assertErrorResponse(result);

        params = ClientTest.createCallApiParams("ROA", "json");
        result = client.callApi(params, request, runtime);
        ClientTest.assertErrorResponse(result);

        params = ClientTest.createCallApiParams("ROA", "formData");
        result = client.callApi(params, request, runtime);
        ClientTest.assertErrorResponse(result);

        runtime.returnErrorResponse = false;
        config = ClientTest.createConfig();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        config.returnErrorResponse = true;
        client = new Client(config);

        params = ClientTest.createCallApiParams("RPC", "json");
        ClientTest.assertThrowErrorResponse(client, params, request, runtime);
    }

    @Test
    public void testRequestBodyType() throws Exception {
        String responseBody = "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}";
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        Client client = new Client(config);

        // formData
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "AK"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("key1", "value");
        body.put("key2", 1);
        body.put("key3", true);
        OpenApiRequest request = OpenApiRequest.build(TeaConverter.buildMap(
                new TeaPair("body", com.aliyun.openapiutil.Client.parseToMap(body))
        ));
        StringBuilder requestBody = new StringBuilder();
        for (String key : ((java.util.Map<String, Object>) request.body).keySet()) {
            requestBody.append(key).append("=").append(((Map<?, ?>) request.body).get(key));
            requestBody.append("&");
        }
        stubFor(post(urlMatching("/test\\?.+"))
                .withRequestBody(equalTo(requestBody.deleteCharAt(requestBody.length() - 1).toString()))
                .withHeader("content-type", equalTo("application/x-www-form-urlencoded"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)));
        Map<String, ?> result = client.callApi(params, request, runtime);
        Assert.assertEquals(200, result.get("statusCode"));

        // json
        params.setReqBodyType("json");
        stubFor(post(urlMatching("/test\\?.+")).withRequestBody(equalToJson("{\"key1\":\"value\",\"key2\":1,\"key3\":true}"))
                .withHeader("content-type", equalTo("application/json; charset=UTF-8"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals(200, result.get("statusCode"));

        // byte
        params.setReqBodyType("byte");
        request = OpenApiRequest.build(TeaConverter.buildMap(
                new TeaPair("body", com.aliyun.teautil.Common.toBytes("test byte"))
        ));
        stubFor(post(urlMatching("/test\\?.+")).withRequestBody(equalTo("test byte"))
                .withHeader("content-type", equalTo("application/json; charset=UTF-8;"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals(200, result.get("statusCode"));

        // stream
        params.setReqBodyType("binary");
        request = OpenApiRequest.build(TeaConverter.buildMap(
                new TeaPair("stream", new ByteArrayInputStream("test byte".getBytes("UTF-8")))
        ));
        stubFor(post(urlMatching("/test\\?.+")).withRequestBody(equalTo("test byte"))
                .withHeader("content-type", equalTo("application/octet-stream"))
                .willReturn(aResponse().withStatus(200).withBody(responseBody)));
        result = client.callApi(params, request, runtime);
        Assert.assertEquals(200, result.get("statusCode"));

    }

    @Test
    public void testRetryWithError() throws Exception {
        Config config = ClientTest.createConfig();
        RuntimeOptions runtime = ClientTest.createRuntimeOptions();
        runtime.autoretry = true;
        runtime.maxAttempts = 2;
        runtime.backoffPolicy = "fix";
        runtime.backoffPeriod = 1;
        runtime.connectTimeout = 10;
        runtime.readTimeout = 10;
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        config.signatureAlgorithm = "v2";
        Client client = new Client(config);
        OpenApiRequest request = ClientTest.createOpenApiRequest();

        // formData
        Params params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "RPC"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));

        stubFor(post(anyUrl())
                .willReturn(aResponse().withFixedDelay(5000)));
        try {
            client.callApi(params, request, runtime);
            Assert.fail();
        } catch (Exception e) {
            Assert.assertTrue(e.getMessage().contains("timeout") || e.getMessage().contains("connect timed out") || e.getMessage().contains("Read timed out"));
        }

        config.signatureAlgorithm = null;
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(anyUrl())
                .willReturn(aResponse().withFixedDelay(5000)));
        try {
            client.callApi(params, request, runtime);
            Assert.fail();
        } catch (Exception e) {
            Assert.assertTrue(e.getMessage().contains("timeout") || e.getMessage().contains("connect timed out") || e.getMessage().contains("Read timed out"));
        }

        config.signatureAlgorithm = null;
        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "json"),
                new TeaPair("bodyType", "json")
        ));
        stubFor(post(anyUrl())
                .willReturn(aResponse().withFixedDelay(5000)));
        try {
            client.callApi(params, request, runtime);
            Assert.fail();
        } catch (Exception e) {
            Assert.assertTrue(e.getMessage().contains("timeout") || e.getMessage().contains("connect timed out") || e.getMessage().contains("Read timed out"));
        }
        params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));

        stubFor(post(anyUrl())
                .willReturn(aResponse().withFixedDelay(5000)));
        try {
            client.callApi(params, request, runtime);
            Assert.fail();
        } catch (Exception e) {
            Assert.assertTrue(e.getMessage().contains("timeout") || e.getMessage().contains("connect timed out") || e.getMessage().contains("Read timed out"));
        }

        config.endpoint = "localhost:" + wireMock.port();
        client = new Client(config);
        client._productId = "test";
        // Use a minimal SPI stub instead of gateway-pop to avoid pulling bcprov-jdk15on into SCA.
        client.setGatewayClient(new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(com.aliyun.gateway.spi.models.InterceptorContext context,
                                            com.aliyun.gateway.spi.models.AttributeMap attributeMap) {
            }

            @Override
            public void modifyRequest(com.aliyun.gateway.spi.models.InterceptorContext context,
                                      com.aliyun.gateway.spi.models.AttributeMap attributeMap) {
                if (context.request.headers == null) {
                    context.request.headers = new java.util.HashMap<String, String>();
                }
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(com.aliyun.gateway.spi.models.InterceptorContext context,
                                       com.aliyun.gateway.spi.models.AttributeMap attributeMap) {
            }
        });
        params = Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "formData"),
                new TeaPair("bodyType", "json")
        ));

        stubFor(post(anyUrl())
                .willReturn(aResponse().withFixedDelay(5000)));
        try {
            client.execute(params, request, runtime);
            Assert.fail();
        } catch (Exception e) {
            Assert.assertTrue(e.getMessage().contains("timeout") || e.getMessage().contains("connect timed out") || e.getMessage().contains("Read timed out"));
        }
    }

    @Test
    public void testEndpointSuffix() throws Exception {
        Config config = new Config();
        config.endpoint = "example.com";
        config.setEndpointSuffix("aliyuncs.alibaba");
        Assert.assertEquals("aliyuncs.alibaba", config.getEndpointSuffix());
        Client client = new Client(config);
        Assert.assertEquals("aliyuncs.alibaba", client._endpointSuffix);

        final com.aliyun.gateway.spi.models.AttributeMap original = new com.aliyun.gateway.spi.models.AttributeMap();
        original.key = new java.util.HashMap<String, String>();
        original.key.put("kept", "yes");
        client._attributeMap = original;

        final java.util.Map<String, String> seen = new java.util.HashMap<String, String>();
        final java.util.List<com.aliyun.gateway.spi.models.AttributeMap> seenMaps = new java.util.ArrayList<com.aliyun.gateway.spi.models.AttributeMap>();
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(com.aliyun.gateway.spi.models.InterceptorContext context, com.aliyun.gateway.spi.models.AttributeMap attributeMap) {
                seen.clear();
                if (attributeMap.key != null) {
                    seen.putAll(attributeMap.key);
                }
                seenMaps.add(attributeMap);
            }

            @Override
            public void modifyRequest(com.aliyun.gateway.spi.models.InterceptorContext context, com.aliyun.gateway.spi.models.AttributeMap attributeMap) throws Exception {
                throw new RuntimeException("stop-suffix");
            }

            @Override
            public void modifyResponse(com.aliyun.gateway.spi.models.InterceptorContext context, com.aliyun.gateway.spi.models.AttributeMap attributeMap) {
            }
        };
        RuntimeOptions runtime = createRuntimeOptions();
        runtime.autoretry = false;
        runtime.maxAttempts = 1;
        try {
            client.execute(paramsFromSuffixTest(), createOpenApiRequest(), runtime);
            Assert.fail();
        } catch (Exception e) {
            Assert.assertTrue(e.getMessage() != null && e.getMessage().contains("stop-suffix"));
        }
        Assert.assertEquals("aliyuncs.alibaba", seen.get("endpointSuffix"));
        Assert.assertEquals("yes", seen.get("kept"));
        Assert.assertEquals("yes", original.key.get("kept"));
        Assert.assertNull(original.key.get("endpointSuffix"));
        Assert.assertTrue(seenMaps.get(0) != original);

        original.key.put("endpointSuffix", "aliyuncs.com");
        seen.clear();
        try {
            client.execute(paramsFromSuffixTest(), createOpenApiRequest(), runtime);
            Assert.fail();
        } catch (Exception e) {
            Assert.assertTrue(e.getMessage() != null && e.getMessage().contains("stop-suffix"));
        }
        Assert.assertEquals("aliyuncs.com", seen.get("endpointSuffix"));
        Assert.assertTrue(seenMaps.get(seenMaps.size() - 1) != original);
        original.key.put("endpointSuffix", " \t\r\n");
        try {
            client.execute(paramsFromSuffixTest(), createOpenApiRequest(), runtime);
            Assert.fail();
        } catch (Exception e) {
            Assert.assertTrue(e.getMessage() != null && e.getMessage().contains("stop-suffix"));
        }
        Assert.assertEquals("aliyuncs.alibaba", seen.get("endpointSuffix"));
        Assert.assertEquals(" \t\r\n", original.key.get("endpointSuffix"));
        Assert.assertTrue(seenMaps.get(seenMaps.size() - 1) != original);
        original.key.remove("endpointSuffix");

        seen.clear();
        client._endpointSuffix = "";
        try {
            client.execute(paramsFromSuffixTest(), createOpenApiRequest(), runtime);
            Assert.fail();
        } catch (Exception e) {
            Assert.assertTrue(e.getMessage() != null && e.getMessage().contains("stop-suffix"));
        }
        Assert.assertEquals("yes", seen.get("kept"));
        Assert.assertNull(seen.get("endpointSuffix"));

        Config envConfig = new Config();
        envConfig.endpoint = "example.com";
        Client fromEnv = new Client(envConfig) {
            @Override
            String endpointSuffixFromEnv() {
                return "from-override";
            }
        };
        Assert.assertEquals("from-override", fromEnv._endpointSuffix);
        Config configured = new Config();
        configured.endpoint = "example.com";
        configured.endpointSuffix = "aliyuncs.alibaba";
        Client configWins = new Client(configured) {
            @Override
            String endpointSuffixFromEnv() {
                return "from-override";
            }
        };
        Assert.assertEquals("aliyuncs.alibaba", configWins._endpointSuffix);
    }

    private static Params paramsFromSuffixTest() throws Exception {
        return Params.build(TeaConverter.buildMap(
                new TeaPair("action", "TestAPI"),
                new TeaPair("version", "2022-06-01"),
                new TeaPair("protocol", "HTTPS"),
                new TeaPair("pathname", "/test"),
                new TeaPair("method", "POST"),
                new TeaPair("authType", "Anonymous"),
                new TeaPair("style", "ROA"),
                new TeaPair("reqBodyType", "json"),
                new TeaPair("bodyType", "json")
        ));
    }
}
