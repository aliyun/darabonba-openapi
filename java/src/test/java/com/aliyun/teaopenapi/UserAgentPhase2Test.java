package com.aliyun.teaopenapi;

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

/** Fixed phase-two assertions at the real request entries, using only a local server. */
public class UserAgentPhase2Test {

    @Rule
    public WireMockRule wireMock = new WireMockRule(wireMockConfig().dynamicPort());

    @Rule
    public WireMockRule secondWireMock = new WireMockRule(wireMockConfig().dynamicPort());

    /** Simulates a newly generated OpenAPI subclass after its endpoint init statements. */
    private static final class GeneratedClient extends Client {
        GeneratedClient(Config config, String resolvedEndpoint, String productVersion) throws Exception {
            super(config);
            this._endpoint = resolvedEndpoint;
            if (this._attributeMap != null) {
                if (this._attributeMap.key == null) {
                    this._attributeMap.key = new java.util.HashMap<String, String>();
                }
                this._attributeMap.key.put("productVersion", productVersion);
                String source = !com.aliyun.teautil.Common.empty(config.endpoint) ? "p"
                        : (!com.aliyun.teautil.Common.empty(this._endpoint) ? "l" : "u");
                this._attributeMap.key.put("endpointSource", source);
            }
        }
    }

    /** Simulates a generated constructor that copies config.endpoint without local metadata. */
    private static final class DirectCopiedEndpointClient extends Client {
        DirectCopiedEndpointClient(Config config) throws Exception {
            super(config);
            if (this._attributeMap != null) {
                this._attributeMap.key.put("productVersion", "9.9.9");
                this._attributeMap.key.put("endpointSource",
                        !com.aliyun.teautil.Common.empty(config.endpoint) ? "p" : "u");
            }
            this._endpoint = config.endpoint;
        }
    }

    /** Simulates a generated subclass compiled before phase-two metadata existed. */
    private static final class LegacyGeneratedClient extends Client {
        LegacyGeneratedClient(Config config) throws Exception {
            super(config);
        }
    }

    private static final class SecondConfigClient extends Client {
        public String _endpoint;

        SecondConfigClient(Config base, Config other) throws Exception {
            super(base);
            this._endpoint = other.endpoint;
            super._endpoint = this._endpoint;
            if (this._attributeMap != null) {
                this._attributeMap.key.put("productVersion", "9.9.9");
                this._attributeMap.key.put("endpointSource",
                        !com.aliyun.teautil.Common.empty(this._endpoint) ? "p" : "u");
            }
        }
    }

    private static final class RoutingSpi extends com.aliyun.gateway.spi.Client {
        private final String localEndpoint;
        private final String changedEndpoint;
        private final String endpointSource;
        private String configurationUserAgent;
        private String userAgent;
        private final boolean readOnlyHeaders;
        private java.util.Map<String, String> suppliedHeaders;

        RoutingSpi(String localEndpoint, String changedEndpoint, String endpointSource) throws Exception {
            this(localEndpoint, changedEndpoint, endpointSource, false);
        }

        RoutingSpi(String localEndpoint, String changedEndpoint, String endpointSource,
                boolean readOnlyHeaders) throws Exception {
            super();
            this.localEndpoint = localEndpoint;
            this.changedEndpoint = changedEndpoint;
            this.endpointSource = endpointSource;
            this.readOnlyHeaders = readOnlyHeaders;
        }

        @Override
        public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
            configurationUserAgent = context.request.userAgent;
            if (changedEndpoint != null) {
                context.configuration.endpoint = changedEndpoint;
            }
            if (endpointSource != null) {
                attributeMap.key.put("endpointSource", endpointSource);
            }
        }

        @Override
        public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
            userAgent = context.request.userAgent;
            if (readOnlyHeaders) {
                java.util.Map<String, String> headers = new java.util.HashMap<String, String>(context.request.headers);
                headers.put("host", localEndpoint);
                suppliedHeaders = java.util.Collections.unmodifiableMap(headers);
                context.request.headers = suppliedHeaders;
            } else {
                context.request.headers.put("host", localEndpoint);
            }
        }

        @Override
        public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
        }
    }

    private static final class LocationSpi extends com.aliyun.gateway.spi.Client {
        private final String firstEndpoint;
        private final String secondEndpoint;
        private int attempts;

        LocationSpi(String firstEndpoint, String secondEndpoint) throws Exception {
            super();
            this.firstEndpoint = firstEndpoint;
            this.secondEndpoint = secondEndpoint;
        }

        @Override
        public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
            Assert.assertNotNull("UA must remain visible before modifyConfiguration", context.request.userAgent);
            context.configuration.endpoint = attempts == 0 ? firstEndpoint : secondEndpoint;
            attributeMap.key.put("endpointSource", "s");
        }

        @Override
        public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
            Assert.assertNotNull("UA must remain visible before modifyRequest", context.request.userAgent);
            context.request.headers.put("host", attempts == 0 ? firstEndpoint : secondEndpoint);
            attempts++;
        }

        @Override
        public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) throws Exception {
            if (attempts == 1) {
                throw new com.aliyun.tea.TeaRetryableException(new java.net.SocketTimeoutException("local retry"));
            }
        }
    }

    private String localEndpoint() {
        return "localhost:" + wireMock.port();
    }

    private String secondLocalEndpoint() {
        return "localhost:" + secondWireMock.port();
    }

    private Config config(boolean configuredEndpoint) {
        Config config = new Config();
        config.protocol = "HTTP";
        config.endpoint = configuredEndpoint ? localEndpoint() : null;
        config.readTimeout = 3000;
        config.connectTimeout = 3000;
        config.disableHttp2 = true;
        return config;
    }

    private static RuntimeOptions runtime() {
        RuntimeOptions runtime = new RuntimeOptions();
        runtime.autoretry = false;
        runtime.maxAttempts = 1;
        return runtime;
    }

    private static Params params(String style) {
        Params params = new Params();
        params.action = "Test";
        params.version = "2020-01-01";
        params.protocol = "HTTP";
        params.pathname = "/test";
        params.method = "GET";
        params.authType = "Anonymous";
        params.style = style;
        params.reqBodyType = "json";
        params.bodyType = "string";
        return params;
    }

    private String lastWireUserAgent() {
        List<LoggedRequest> requests = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertFalse("expected a local request", requests.isEmpty());
        return requests.get(requests.size() - 1).getHeader("user-agent");
    }

    private static void assertPhase2(String wire, String endpointSource, String productVersion) {
        Assert.assertTrue(wire, wire.contains(" acua/1.0.0 ("));
        Assert.assertTrue(wire, wire.contains(";d=openapi-core@" + System.getProperty("expected.core.version") + ";"));
        Assert.assertTrue(wire, wire.contains(";ep=" + endpointSource + ";"));
        if (productVersion == null) {
            Assert.assertFalse(wire, wire.contains("pv="));
        } else {
            Assert.assertTrue(wire, wire.contains(";pv=" + productVersion));
        }
        Assert.assertFalse(wire, wire.contains(" acua/0.5.0 ("));
        Assert.assertFalse("no paginator or waiter was found; f must be omitted", wire.contains(";f="));
        Assert.assertEquals(wire, 1, wire.split("acua/1\\.0\\.0", -1).length - 1);
    }

    @Test
    public void exactDirectClientUsesNAndConfiguredOrUnknownEndpoint() throws Exception {
        Client configured = new Client(config(true));
        Assert.assertEquals("n", configured._attributeMap.key.get("productVersion"));
        Assert.assertEquals("p", configured._attributeMap.key.get("endpointSource"));

        Client unknown = new Client(config(false));
        Assert.assertEquals("n", unknown._attributeMap.key.get("productVersion"));
        Assert.assertEquals("u", unknown._attributeMap.key.get("endpointSource"));

        GeneratedClient generated = new GeneratedClient(config(true), localEndpoint(), "1.2.3");
        Assert.assertEquals("1.2.3", generated._attributeMap.key.get("productVersion"));
        Assert.assertNotEquals("n", generated._attributeMap.key.get("productVersion"));
    }

    @Test
    public void executeRpcRoaRoaFormAndDoRequestEmitPhase2Metadata() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        GeneratedClient client = new GeneratedClient(config(false), localEndpoint(), "1.2.3");
        OpenApiRequest request = new OpenApiRequest();

        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string", request, runtime());
        assertPhase2(lastWireUserAgent(), "l", "1.2.3");
        client.doROARequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "/roa", "string", request, runtime());
        assertPhase2(lastWireUserAgent(), "l", "1.2.3");
        client.doROARequestWithForm("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "/roa-form", "string", request, runtime());
        assertPhase2(lastWireUserAgent(), "l", "1.2.3");
        client.doRequest(params("RPC"), request, runtime());
        assertPhase2(lastWireUserAgent(), "l", "1.2.3");

        RoutingSpi spi = new RoutingSpi(localEndpoint(), null, null);
        client._spi = spi;
        client.execute(params("RPC"), request, runtime());
        assertPhase2(lastWireUserAgent(), "l", "1.2.3");
        Assert.assertEquals(lastWireUserAgent(), spi.userAgent);
        Assert.assertEquals("SPI configuration timing must remain compatible", spi.userAgent, spi.configurationUserAgent);
    }

    @Test
    public void requestEndpointOverrideAlwaysStartsAsProvided() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        GeneratedClient client = new GeneratedClient(config(false), localEndpoint(), "1.2.3");
        OpenApiRequest request = new OpenApiRequest();
        request.endpointOverride = localEndpoint();
        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string", request, runtime());
        assertPhase2(lastWireUserAgent(), "p", "1.2.3");
    }

    @Test
    public void directConfigEndpointCopyKeepsProvidedSourceOnActualRequest() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        DirectCopiedEndpointClient client = new DirectCopiedEndpointClient(config(true));

        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string",
                new OpenApiRequest(), runtime());

        assertPhase2(lastWireUserAgent(), "p", "9.9.9");
    }

    @Test
    public void secondExplicitConfigSynchronizesSourceButFinalHostStillWins() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        SecondConfigClient client = new SecondConfigClient(config(false), config(true));

        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string",
                new OpenApiRequest(), runtime());
        assertPhase2(lastWireUserAgent(), "p", "9.9.9");
        Assert.assertEquals(1, wireMock.findAll(anyRequestedFor(anyUrl())).size());

        client._spi = new RoutingSpi(secondLocalEndpoint(), null, null);
        client.execute(params("RPC"), new OpenApiRequest(), runtime());
        List<LoggedRequest> redirected = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, redirected.size());
        assertPhase2(redirected.get(0).getHeader("user-agent"), "u", "9.9.9");
    }

    @Test
    public void generatedEndpointFieldsKeepLegacyReflectionContract() throws Exception {
        Assert.assertEquals(Client.class, LegacyGeneratedClient.class.getField("_endpoint").getDeclaringClass());
        try {
            LegacyGeneratedClient.class.getDeclaredField("_endpoint");
            Assert.fail("inherited-only product must not declare a replacement field");
        } catch (NoSuchFieldException expected) {
            Assert.assertNotNull(expected);
        }

        java.lang.reflect.Field redeclared = SecondConfigClient.class.getField("_endpoint");
        Assert.assertEquals(SecondConfigClient.class, redeclared.getDeclaringClass());
        Assert.assertEquals(redeclared, SecondConfigClient.class.getDeclaredField("_endpoint"));
        SecondConfigClient client = new SecondConfigClient(config(false), config(true));
        Assert.assertEquals(localEndpoint(), redeclared.get(client));
        Assert.assertEquals("generated assignment must synchronize the parent request field",
                redeclared.get(client), ((Client) client)._endpoint);
        redeclared.set(client, "reflection.invalid");
        Assert.assertEquals("reflection.invalid", redeclared.get(client));
        Assert.assertEquals("reflective writes remain specific to the legacy declared field",
                localEndpoint(), ((Client) client)._endpoint);
    }

    @Test
    public void unmarkedGeneratedPathsUseUnknownEndpointAndOmitProductVersion() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        LegacyGeneratedClient client = new LegacyGeneratedClient(config(true));
        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string", new OpenApiRequest(), runtime());
        assertPhase2(lastWireUserAgent(), "u", null);
        client.doRequest(params("RPC"), new OpenApiRequest(), runtime());
        assertPhase2(lastWireUserAgent(), "u", null);
    }

    @Test
    public void missingAttributeMapUsesUnknownMetadataWithoutLeakingIntoSpi() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        LegacyGeneratedClient client = new LegacyGeneratedClient(config(true));
        client._attributeMap = null;
        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string", new OpenApiRequest(), runtime());
        assertPhase2(lastWireUserAgent(), "u", null);

        client._attributeMap = null;
        client._spi = new RoutingSpi(localEndpoint(), null, null);
        client.execute(params("RPC"), new OpenApiRequest(), runtime());
        assertPhase2(lastWireUserAgent(), "u", null);
    }

    @Test
    public void finalSpiHostChangeIsUnknownAndDoesNotReuseLocationSource() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));

        Client changed = new Client(config(true));
        changed._spi = new RoutingSpi(secondLocalEndpoint(), null, null);
        changed.execute(params("RPC"), new OpenApiRequest(), runtime());
        List<LoggedRequest> redirected = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, redirected.size());
        Assert.assertEquals(secondLocalEndpoint(), redirected.get(0).getHeader("Host"));
        assertPhase2(redirected.get(0).getHeader("user-agent"), "u", "n");
        Assert.assertEquals(0, wireMock.findAll(anyRequestedFor(anyUrl())).size());

        Client mismatchedLocation = new Client(config(false));
        mismatchedLocation._spi = new RoutingSpi(localEndpoint(), secondLocalEndpoint(), "s");
        mismatchedLocation.execute(params("RPC"), new OpenApiRequest(), runtime());
        assertPhase2(lastWireUserAgent(), "u", "n");

        Client invalidSource = new Client(config(true));
        invalidSource._spi = new RoutingSpi(localEndpoint(), null, "invalid");
        OpenApiRequest invalidOverride = new OpenApiRequest();
        invalidOverride.endpointOverride = localEndpoint();
        invalidSource.execute(params("RPC"), invalidOverride, runtime());
        assertPhase2(lastWireUserAgent(), "p", "n");
    }

    @Test
    public void readOnlySpiHeadersAreCopiedBeforeFinalUserAgentCorrection() throws Exception {
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(true));
        RoutingSpi spi = new RoutingSpi(secondLocalEndpoint(), null, null, true);
        client._spi = spi;

        client.execute(params("RPC"), new OpenApiRequest(), runtime());

        List<LoggedRequest> redirected = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, redirected.size());
        String wire = redirected.get(0).getHeader("user-agent");
        assertPhase2(wire, "u", "n");
        Assert.assertTrue(spi.userAgent.contains(";ep=p;"));
        Assert.assertEquals(spi.userAgent, spi.suppliedHeaders.get("user-agent"));
        Assert.assertFalse(wire.equals(spi.suppliedHeaders.get("user-agent")));
    }

    @Test
    public void popStyleLocalRuleResolutionStaysLocal() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        client._productId = "test";
        client._spi = new RoutingSpi(localEndpoint(), localEndpoint(), null);
        client.execute(params("RPC"), new OpenApiRequest(), runtime());
        assertPhase2(lastWireUserAgent(), "l", "n");
    }

    @Test
    public void locationRetryAndNextOverrideUseIndependentAttempts() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        GeneratedClient client = new GeneratedClient(config(false), "original.invalid", "1.2.3");
        LocationSpi location = new LocationSpi(localEndpoint(), secondLocalEndpoint());
        client._spi = location;
        RuntimeOptions retry = runtime();
        retry.autoretry = true;
        retry.maxAttempts = 2;
        retry.backoffPolicy = "no";

        client.execute(params("RPC"), new OpenApiRequest(), retry);

        List<LoggedRequest> first = wireMock.findAll(anyRequestedFor(anyUrl()));
        List<LoggedRequest> second = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, first.size());
        Assert.assertEquals(1, second.size());
        Assert.assertEquals(localEndpoint(), first.get(0).getHeader("Host"));
        Assert.assertEquals(secondLocalEndpoint(), second.get(0).getHeader("Host"));
        assertPhase2(first.get(0).getHeader("user-agent"), "s", "1.2.3");
        assertPhase2(second.get(0).getHeader("user-agent"), "s", "1.2.3");
        Assert.assertEquals(2, location.attempts);
        Assert.assertEquals("l", client._attributeMap.key.get("endpointSource"));

        OpenApiRequest override = new OpenApiRequest();
        override.endpointOverride = localEndpoint();
        client._spi = new RoutingSpi(localEndpoint(), null, null);
        client.execute(params("RPC"), override, runtime());
        first = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(2, first.size());
        assertPhase2(first.get(1).getHeader("user-agent"), "p", "1.2.3");
        Assert.assertEquals(1, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
    }

    @Test
    public void requestMetadataHelpersHandleNullAndCustomSpiBoundaries() throws Exception {
        Client client = new Client(config(false));
        java.lang.reflect.Method restore = Client.class.getDeclaredMethod("restoreEndpointSource", java.util.Map.class, String.class);
        restore.setAccessible(true);
        java.util.Map<String, String> restored = new java.util.HashMap<String, String>();
        restore.invoke(null, restored, "u");
        Assert.assertEquals("u", restored.get("endpointSource"));

        java.lang.reflect.Method copy = Client.class.getDeclaredMethod("copyAttributeMap", AttributeMap.class);
        copy.setAccessible(true);
        AttributeMap original = new AttributeMap();
        java.util.Map<String, Object> originalAttributes = new java.util.HashMap<String, Object>();
        originalAttributes.put("cache", "kept");
        original.attributes = originalAttributes;
        AttributeMap copied = (AttributeMap) copy.invoke(null, original);
        Assert.assertNotSame(original, copied);
        Assert.assertNotNull(copied.key);
        Assert.assertEquals("kept", copied.attributes.get("cache"));

        java.lang.reflect.Method merge = Client.class.getDeclaredMethod("mergeAttributeMap",
                AttributeMap.class, AttributeMap.class, AttributeMap.class);
        merge.setAccessible(true);
        AttributeMap nullMaps = new AttributeMap();
        merge.invoke(null, nullMaps, new AttributeMap(), new AttributeMap());
        Assert.assertTrue(nullMaps.key.isEmpty());
        AttributeMap beforeDeletion = new AttributeMap();
        beforeDeletion.key = new java.util.HashMap<String, String>();
        beforeDeletion.key.put("delete", "before");
        java.util.Map<String, Object> beforeDeletionAttributes = new java.util.HashMap<String, Object>();
        beforeDeletionAttributes.put("delete", "before");
        beforeDeletion.attributes = beforeDeletionAttributes;
        AttributeMap deletionRequest = new AttributeMap();
        merge.invoke(null, nullMaps, beforeDeletion, deletionRequest);
        Assert.assertFalse(nullMaps.attributes.containsKey("delete"));

        java.lang.reflect.Method header = Client.class.getDeclaredMethod("headerValue", java.util.Map.class, String.class);
        header.setAccessible(true);
        Assert.assertNull(header.invoke(null, null, "host"));
        java.util.Map<String, String> unusualHeaders = new java.util.HashMap<String, String>();
        unusualHeaders.put(null, "null-key");
        Assert.assertNull(header.invoke(null, unusualHeaders, "host"));

        java.lang.reflect.Method resolve = Client.class.getDeclaredMethod("executeEndpointSource",
                OpenApiRequest.class, String.class, String.class, String.class, String.class, String.class);
        resolve.setAccessible(true);
        OpenApiRequest request = new OpenApiRequest();
        Assert.assertEquals("u", resolve.invoke(client, request, null, "u", null, null, null));
        client._endpointMap = new java.util.HashMap<String, String>();
        Assert.assertEquals("u", resolve.invoke(client, request, null, "u", "other.invalid", null, "other.invalid"));
        client._endpointMap.put(null, "other.invalid");
        Assert.assertEquals("l", resolve.invoke(client, request, null, "u", "other.invalid", null, "other.invalid"));
        Assert.assertEquals("u", resolve.invoke(client, request, "old.invalid", "l", "new.invalid", null, "new.invalid"));
        Assert.assertEquals("p", resolve.invoke(client, request, "explicit.invalid", "p",
                "explicit.invalid", null, "explicit.invalid"));
        request.endpointOverride = "override.aliyuncs.com";
        Assert.assertEquals("p", resolve.invoke(client, request, "override.aliyuncs.com", "p",
                "suggested.invalid", "s", "override.aliyuncs.com"));
        Assert.assertEquals("u", resolve.invoke(client, request, "override.example.net", "p",
                "override.example.net", "p", "override.example.net"));
        request.endpointOverride = null;
        Assert.assertEquals("u", resolve.invoke(client, request, "explicit.invalid", "p",
                "other.invalid", null, "other.invalid"));
        client._endpointRule = "central";
        client._endpointMap = null;
        Assert.assertEquals("l", resolve.invoke(client, request, null, "u", "other.invalid", "u", "other.invalid"));
        Assert.assertEquals("u", resolve.invoke(client, request, "explicit.invalid", null,
                "explicit.invalid", null, "explicit.invalid"));

        java.lang.reflect.Method update = Client.class.getDeclaredMethod("updatePreparedUserAgentEndpoint",
                InterceptorContext.InterceptorContextRequest.class, String.class, String.class);
        update.setAccessible(true);
        update.invoke(null, new Object[] { null, "prepared", "u" });
        InterceptorContext.InterceptorContextRequest context = new InterceptorContext.InterceptorContextRequest();
        context.headers = new java.util.HashMap<String, String>();
        context.headers.put("user-agent", "spi-custom");
        update.invoke(null, context, "prepared", "u");
        Assert.assertEquals("spi-custom", context.headers.get("user-agent"));

        String prepared = "base acua/1.0.0 (a=r;ep=p)";
        context.headers.clear();
        context.headers.put("User-Agent", prepared);
        context.userAgent = "spi-owned";
        update.invoke(null, context, prepared, "u");
        Assert.assertEquals("base acua/1.0.0 (a=r;ep=u)", context.headers.get("User-Agent"));
        Assert.assertNull(context.headers.get("user-agent"));
        Assert.assertEquals("spi-owned", context.userAgent);
        update.invoke(null, context, "base acua/1.0.0 (a=r;ep=u)", "u");
        Assert.assertEquals("base acua/1.0.0 (a=r;ep=u)", context.headers.get("User-Agent"));
        update.invoke(null, context, null, "u");
        update.invoke(null, context, prepared, "invalid");
        context.headers.clear();
        context.headers.put("user-agent", prepared);
        context.headers.put("User-Agent", prepared);
        update.invoke(null, context, prepared, "u");
        Assert.assertEquals(2, context.headers.size());
    }

    @Test
    public void internalMetadataHelpersRejectInvalidSourceAndAllowVersionOnlyInput() throws Exception {
        Client client = new Client(config(true));
        java.lang.reflect.Method assemble = Client.class.getDeclaredMethod("assembleUserAgentValueWithMetadata",
                String.class, String.class, String.class, String.class, String.class, String.class);
        assemble.setAccessible(true);
        String value = (String) assemble.invoke(client, "", "n", "anonymous", null, "invalid", null);
        Assert.assertTrue(value, value.contains(";ep=u;"));

        java.lang.reflect.Method apply = Client.class.getDeclaredMethod("applyUserAgentWithMetadata",
                java.util.Map.class, String.class, String.class, Boolean.class, String.class, String.class,
                String.class, String.class, String.class);
        apply.setAccessible(true);
        java.util.Map<String, String> headers = new java.util.HashMap<String, String>();
        apply.invoke(client, headers, "", "", false, "n", "anonymous", null, null, "1.2.3");
        Assert.assertTrue(headers.get("user-agent"), headers.get("user-agent").contains(";pv=1.2.3"));
    }
}
