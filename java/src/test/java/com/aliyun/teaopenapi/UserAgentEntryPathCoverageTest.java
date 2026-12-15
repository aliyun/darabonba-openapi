package com.aliyun.teaopenapi;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Test;

import com.aliyun.credentials.models.CredentialModel;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teaopenapi.models.OpenApiRequest;
import com.aliyun.teaopenapi.models.Params;
import com.aliyun.teautil.models.RuntimeOptions;
import com.github.tomakehurst.wiremock.junit.WireMockRule;

import static com.github.tomakehurst.wiremock.client.WireMock.absent;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;

/**
 * Covers the branches reachable only through a direct-configured credential
 * whose snapshot carries no provider name, through credential snapshot
 * producers without the optional accessor/field, and through defensive header
 * scans. The fixtures are local: WireMock serves the HTTP responses and the
 * credential models are plain test classes, so results do not depend on which
 * credentials-java artifact is resolved.
 */
public class UserAgentEntryPathCoverageTest {

    @ClassRule
    public static WireMockRule wireMock = new WireMockRule();

    /** A credentials client that returns one fixed snapshot. */
    private static final class FixedCredential extends com.aliyun.credentials.Client {
        private final CredentialModel model;

        FixedCredential(CredentialModel model) {
            super();
            this.model = model;
        }

        @Override
        public CredentialModel getCredential() {
            return model;
        }
    }

    /** Public accessor, String result. */
    public static class GetterStringModel {
        public String getCredentialPath() {
            return "e,a,r,t";
        }
    }

    /** Public accessor with a non-String result falls through to the field. */
    public static class GetterNonStringModel {
        public String credentialPath = "c,a";

        public Integer getCredentialPath() {
            return Integer.valueOf(1);
        }
    }

    /** Public field only. */
    public static class FieldOnlyModel {
        public String credentialPath = "e,w,t";
    }

    /** Neither accessor nor field. */
    public static class OpaqueModel {
    }

    private static RuntimeOptions runtime() {
        RuntimeOptions runtime = new RuntimeOptions();
        runtime.autoretry = false;
        runtime.maxAttempts = 1;
        return runtime;
    }

    private static Client directClient(CredentialModel model) throws Exception {
        Config config = new Config();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        config.accessKeyId = "ak";
        config.accessKeySecret = "secret";
        config.userAgent = "config.userAgent";
        config.readTimeout = 3000;
        config.connectTimeout = 3000;
        config.disableHttp2 = true;
        Client client = new Client(config);
        client._credential = new FixedCredential(model);
        return client;
    }

    private static Params params(String style) {
        Params params = new Params();
        params.action = "Test";
        params.version = "2020-01-01";
        params.protocol = "HTTP";
        params.pathname = "/roa";
        params.method = "GET";
        params.authType = "AK";
        params.style = style;
        params.reqBodyType = "json";
        params.bodyType = "string";
        return params;
    }

    @Test
    public void entryPathsKeepProviderHeaderAbsentWhenAkSnapshotHasNone() throws Exception {
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = directClient(CredentialModel.builder()
                .type("access_key")
                .accessKeyId("ak")
                .accessKeySecret("secret")
                .build());
        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "AK", "string",
                new OpenApiRequest(), runtime());
        client.doROARequest("Test", "2020-01-01", "HTTP", "GET", "AK", "/roa", "string",
                new OpenApiRequest(), runtime());
        client.doROARequestWithForm("Test", "2020-01-01", "HTTP", "GET", "AK", "/roa-form", "string",
                new OpenApiRequest(), runtime());
        client.doRequest(params("RPC"), new OpenApiRequest(), runtime());
        verify(4, anyRequestedFor(anyUrl())
                .withHeader("x-acs-credentials-provider", absent())
                .withHeader("user-agent", containing("cp=u,a;")));
    }

    @Test
    public void entryPathsKeepProviderHeaderAbsentWhenStsSnapshotHasNone() throws Exception {
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = directClient(CredentialModel.builder()
                .type("sts")
                .accessKeyId("ak")
                .accessKeySecret("secret")
                .securityToken("token")
                .build());
        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "AK", "string",
                new OpenApiRequest(), runtime());
        client.doROARequest("Test", "2020-01-01", "HTTP", "GET", "AK", "/roa", "string",
                new OpenApiRequest(), runtime());
        client.doROARequestWithForm("Test", "2020-01-01", "HTTP", "GET", "AK", "/roa-form", "string",
                new OpenApiRequest(), runtime());
        client.doRequest(params("ROA"), new OpenApiRequest(), runtime());
        verify(4, anyRequestedFor(anyUrl())
                .withHeader("x-acs-credentials-provider", absent())
                .withHeader("user-agent", containing("cp=u,t;")));
    }

    @Test
    public void snapshotPathWinsAndProviderNamesAreNotEncoded() {
        Assert.assertEquals("e,a,r,t", UserAgentTestAccess.credentialPath("sts", "static_sts", "e,a,r,t"));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", "env/static_sts", "  "));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", "ram_role_arn/env", null));
        Assert.assertEquals("u", UserAgentTestAccess.credentialPath(null, null, null));
    }

    @Test
    public void snapshotReflectionCoversAccessorAndFallbacks() {
        Assert.assertEquals("e,a,r,t", UserAgentTestAccess.credentialPathFromSnapshot(new GetterStringModel()));
        Assert.assertEquals("c,a", UserAgentTestAccess.credentialPathFromSnapshot(new GetterNonStringModel()));
        Assert.assertEquals("e,w,t", UserAgentTestAccess.credentialPathFromSnapshot(new FieldOnlyModel()));
        Assert.assertNull(UserAgentTestAccess.credentialPathFromSnapshot(new OpaqueModel()));
        Assert.assertNull(UserAgentTestAccess.credentialPathFromSnapshot(new Object()));
        Assert.assertNull(UserAgentTestAccess.credentialPathFromSnapshot(null));
    }

    private static Method privateMethod(String name, Class<?>... types) throws Exception {
        Method method = Client.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method;
    }

    @Test
    public void applyUserAgentScanSkipsNullKeysAndEmptyValues() throws Exception {
        Client client = new Client(new Config());
        Method apply = privateMethod("applyUserAgent", Map.class, String.class,
                String.class, Boolean.class, String.class, String.class);
        Map<String, String> headers = new HashMap<String, String>();
        headers.put(null, "ignored");
        headers.put("x-acs-credentials-provider", "");
        headers.put("User-Agent", null);
        apply.invoke(client, headers, "plain-client", "configured", Boolean.FALSE, "n", null);
        Assert.assertTrue(headers.get("user-agent").endsWith(" acuc/0.1 (plain-client)"));

        Map<String, String> disabled = new HashMap<String, String>();
        disabled.put(null, "ignored");
        apply.invoke(client, disabled, "client", "configured", Boolean.TRUE, "n", null);
        Assert.assertEquals("client", disabled.get("user-agent"));
    }

    @Test
    public void credentialTypeForAuthTypeScansAnonymousHeaders() throws Exception {
        Client client = new Client(new Config());
        Method type = privateMethod("credentialTypeForAuthType", Map.class, String.class, String.class);

        Assert.assertEquals("anonymous", type.invoke(client, null, "Anonymous", null));

        Map<String, String> sparse = new HashMap<String, String>();
        sparse.put(null, "ignored");
        sparse.put("empty", "");
        Assert.assertEquals("anonymous", type.invoke(client, sparse, "Anonymous", null));

        Map<String, String> idToken = new HashMap<String, String>();
        idToken.put("X-Acs-Zero-Trust-Idtoken", "token");
        Assert.assertEquals("id_token", type.invoke(client, idToken, "Anonymous", null));

        Map<String, String> bearer = new HashMap<String, String>();
        bearer.put("Authorization", "Bearer abc");
        Assert.assertEquals("bearer", type.invoke(client, bearer, "Anonymous", null));

        Map<String, String> basic = new HashMap<String, String>();
        basic.put("authorization", "Basic abc");
        Assert.assertEquals("anonymous", type.invoke(client, basic, "Anonymous", null));

        Assert.assertEquals("bearer", type.invoke(client, new HashMap<String, String>(), "AK", "bearer"));
    }

    @Test
    public void formatUserAgentFieldsSkipsNullValueAndInvalidOrder() {
        Map<String, String> nullValue = new LinkedHashMap<String, String>();
        nullValue.put("l", null);
        nullValue.put("d", "0.3.21");
        Assert.assertEquals("d=0.3.21", UserAgentTestAccess.formatUserAgentFields(nullValue));

        Map<String, String> invalidOnly = new LinkedHashMap<String, String>();
        invalidOnly.put("l", "bad\tvalue");
        Assert.assertEquals("", UserAgentTestAccess.formatUserAgentFields(invalidOnly));

        Map<String, String> invalidAfterValid = new LinkedHashMap<String, String>();
        invalidAfterValid.put("d", "0.3.21");
        invalidAfterValid.put("l", "bad\tvalue");
        Assert.assertEquals("d=0.3.21", UserAgentTestAccess.formatUserAgentFields(invalidAfterValid));

        Map<String, String> validAfterInvalid = new LinkedHashMap<String, String>();
        validAfterInvalid.put("l", "bad\tvalue");
        validAfterInvalid.put("d", "0.3.21");
        Assert.assertEquals("d=0.3.21", UserAgentTestAccess.formatUserAgentFields(validAfterInvalid));
    }

    @Test
    public void encodeUserAgentCallerCoversReservedAndAscii() {
        Assert.assertEquals("a%25b%28c%29d%5Ce", UserAgentTestAccess.encodeUserAgentCaller("a%b(c)d\\e"));
        Assert.assertEquals("plain/1.0", UserAgentTestAccess.encodeUserAgentCaller("plain/1.0"));
        Assert.assertEquals("", UserAgentTestAccess.encodeUserAgentCaller(null));
    }
}
