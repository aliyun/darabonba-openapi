package com.aliyun.teaopenapi;

import com.aliyun.credentials.models.CredentialModel;
import com.aliyun.gateway.spi.models.AttributeMap;
import com.aliyun.gateway.spi.models.InterceptorContext;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teaopenapi.models.OpenApiRequest;
import com.aliyun.teaopenapi.models.Params;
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
 * Verifies the execute entry (including the default v4 callApi route) applies
 * the SDK User-Agent and freezes one credential snapshot for both UA and SPI.
 */
public class ExecuteUserAgentTest {

    @Rule
    public WireMockRule wireMock = new WireMockRule(wireMockConfig().dynamicPort());

    private static final class CountingCredential extends com.aliyun.credentials.Client {
        private final CredentialModel model;
        private int calls;

        CountingCredential(CredentialModel model) {
            super();
            this.model = model;
        }

        @Override
        public CredentialModel getCredential() {
            calls++;
            return model;
        }
    }

    private static final class CaptureSpi extends com.aliyun.gateway.spi.Client {
        String userAgent;
        String headerUserAgent;
        CredentialModel firstModel;
        CredentialModel secondModel;
        String credentialType;

        CaptureSpi() throws Exception {
            super();
        }

        @Override
        public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
        }

        @Override
        public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
            userAgent = context.request.userAgent;
            headerUserAgent = context.request.headers.get("user-agent");
            if (context.request.credential != null) {
                credentialType = context.request.credential.getType();
                firstModel = context.request.credential.getCredential();
                secondModel = context.request.credential.getCredential();
            }
            context.request.headers.put("host", context.configuration.endpoint);
        }

        @Override
        public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
        }
    }

    private static final class RedirectSpi extends com.aliyun.gateway.spi.Client {
        private final String endpoint;
        private String userAgent;
        private String headerUserAgent;

        RedirectSpi(String endpoint) throws Exception {
            super();
            this.endpoint = endpoint;
        }

        @Override
        public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
        }

        @Override
        public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
            userAgent = context.request.userAgent;
            headerUserAgent = context.request.headers.get("user-agent");
            context.request.headers.put("host", endpoint);
        }

        @Override
        public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
        }
    }

    private static CredentialModel stsModel() {
        return CredentialModel.builder()
                .accessKeyId("ak")
                .accessKeySecret("secret")
                .securityToken("token")
                .type("sts")
                .providerName("static_sts")
                .credentialPath("p,t")
                .build();
    }

    private Config config(String userAgent, Boolean disableInsights, com.aliyun.credentials.Client credential) {
        Config config = new Config();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        config.userAgent = userAgent;
        config.disableSdkUserAgentInsights = disableInsights;
        config.signatureVersion = "v4";
        config.readTimeout = 3000;
        config.connectTimeout = 3000;
        config.disableHttp2 = true;
        config.credential = credential;
        return config;
    }

    private static Params params(String authType) {
        Params params = new Params();
        params.action = "Test";
        params.version = "2020-01-01";
        params.protocol = "HTTP";
        params.pathname = "/test";
        params.method = "POST";
        params.authType = authType;
        params.style = "RPC";
        params.reqBodyType = "json";
        params.bodyType = "json";
        return params;
    }

    private static RuntimeOptions runtime() {
        RuntimeOptions runtime = new RuntimeOptions();
        runtime.autoretry = false;
        runtime.maxAttempts = 1;
        return runtime;
    }

    private String lastWireUserAgent() {
        List<LoggedRequest> requests = findAll(anyRequestedFor(anyUrl()));
        Assert.assertFalse("expected the client to send a request", requests.isEmpty());
        return requests.get(requests.size() - 1).getHeader("user-agent");
    }

    @Test
    public void executeAppliesUserAgentAndFreezesSingleCredentialSnapshot() throws Exception {
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        CountingCredential credential = new CountingCredential(stsModel());
        Client client = new Client(config("config.userAgent", null, credential));
        CaptureSpi spi = new CaptureSpi();
        client._spi = spi;

        client.callApi(params("AK"), new OpenApiRequest(), runtime());

        Assert.assertEquals("execute must acquire the signing credential once", 1, credential.calls);
        Assert.assertNotNull("execute must build a User-Agent for the SPI", spi.userAgent);
        Assert.assertEquals(spi.userAgent, spi.headerUserAgent);
        Assert.assertEquals("sts", spi.credentialType);
        Assert.assertSame("the SPI must receive the same snapshot model", spi.firstModel, spi.secondModel);

        String wire = lastWireUserAgent();
        Assert.assertEquals(spi.userAgent, wire);
        Assert.assertTrue(wire.startsWith(com.aliyun.teautil.Common.getUserAgent(null) + " " + Client.ACUA_PHASE2_PREFIX + " ("));
        Assert.assertTrue(wire.contains(";cp=p,t;"));
        Assert.assertTrue(wire.contains(";ep=p;"));
        Assert.assertTrue(wire.contains(";pv=n"));
        Assert.assertFalse(wire.contains(";f="));
        Assert.assertTrue(wire.endsWith(" " + Client.ACUC_PREFIX + " (config.userAgent)"));
        Assert.assertFalse(wire.contains(" cp=u"));
    }

    @Test
    public void executeAnonymousStillAppliesUserAgentWithoutCredential() throws Exception {
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config("anon-caller", null, null));
        CaptureSpi spi = new CaptureSpi();
        client._spi = spi;

        client.execute(params("Anonymous"), new OpenApiRequest(), runtime());

        String wire = lastWireUserAgent();
        Assert.assertEquals(spi.userAgent, wire);
        Assert.assertNull(spi.credentialType);
        Assert.assertTrue(wire.contains(";cp=n;"));
        Assert.assertTrue(wire.endsWith(" " + Client.ACUC_PREFIX + " (anon-caller)"));
    }

    @Test
    public void executeRespectsDisabledInsightsLegacyPrefix() throws Exception {
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        CountingCredential credential = new CountingCredential(stsModel());
        Client client = new Client(config("caller acua/1.0.0 (l=Java)", Boolean.TRUE, credential));
        CaptureSpi spi = new CaptureSpi();
        client._spi = spi;

        client.execute(params("AK"), new OpenApiRequest(), runtime());

        String wire = lastWireUserAgent();
        Assert.assertEquals(spi.userAgent, wire);
        Assert.assertEquals(com.aliyun.teautil.Common.getUserAgent("caller acua/1.0.0 (l=Java)"), wire);
        Assert.assertEquals(1, credential.calls);
    }

    @Test
    public void executeDisabledInsightsDoesNotRewriteCallerAfterSpiRedirectsHost() throws Exception {
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        CountingCredential credential = new CountingCredential(stsModel());
        String caller = "caller acua/1.0.0 (l=Java;ep=p)";
        Client client = new Client(config(caller, Boolean.TRUE, credential));
        RedirectSpi spi = new RedirectSpi("127.0.0.1:" + wireMock.port());
        client._spi = spi;

        client.execute(params("AK"), new OpenApiRequest(), runtime());

        String expected = com.aliyun.teautil.Common.getUserAgent(caller);
        List<LoggedRequest> redirected = findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, redirected.size());
        Assert.assertEquals("127.0.0.1:" + wireMock.port(), redirected.get(0).getHeader("host"));
        Assert.assertEquals(expected, redirected.get(0).getHeader("user-agent"));
        Assert.assertEquals(expected, spi.userAgent);
        Assert.assertEquals(expected, spi.headerUserAgent);
        Assert.assertEquals(1, credential.calls);
    }
}
