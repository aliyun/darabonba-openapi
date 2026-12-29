package com.aliyun.teaopenapi;

import com.aliyun.gateway.spi.models.AttributeMap;
import com.aliyun.gateway.spi.models.InterceptorContext;
import com.aliyun.tea.TeaRequest;
import com.aliyun.tea.interceptor.RequestInterceptor;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teaopenapi.models.OpenApiRequest;
import com.aliyun.teaopenapi.models.Params;
import com.aliyun.teautil.models.RuntimeOptions;
import com.github.tomakehurst.wiremock.junit.WireMockRule;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.findAll;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

public class UserAgentCompatibilityTest {

    @Rule
    public WireMockRule wireMock = new WireMockRule(wireMockConfig().dynamicPort());

    @Rule
    public WireMockRule secondWireMock = new WireMockRule(wireMockConfig().dynamicPort());

    private static final class CountingClient extends Client {
        private int environmentReads;

        CountingClient(Config config) throws Exception {
            super(config);
        }

        @Override
        String endpointSuffixFromEnv() {
            environmentReads++;
            return null;
        }
    }

    private static final class FirstCopyActionMap extends LinkedHashMap<String, String> {
        private Runnable firstCopyAction;
        private boolean nested;

        @Override
        public java.util.Set<Map.Entry<String, String>> entrySet() {
            Runnable action = firstCopyAction;
            if (action != null && !nested) {
                firstCopyAction = null;
                nested = true;
                try {
                    action.run();
                } finally {
                    nested = false;
                }
            }
            return super.entrySet();
        }
    }

    private String localEndpoint() {
        return "localhost:" + wireMock.port();
    }

    private String secondLocalEndpoint() {
        return "localhost:" + secondWireMock.port();
    }

    private Config config(boolean disabled) {
        Config config = new Config();
        config.protocol = "HTTP";
        config.endpoint = localEndpoint();
        config.readTimeout = 3000;
        config.connectTimeout = 3000;
        config.disableHttp2 = true;
        config.disableSdkUserAgentInsights = disabled;
        return config;
    }

    private static RuntimeOptions runtime() {
        RuntimeOptions runtime = new RuntimeOptions();
        runtime.autoretry = false;
        runtime.maxAttempts = 1;
        return runtime;
    }

    private static Params params() {
        Params params = new Params();
        params.action = "Test";
        params.version = "2020-01-01";
        params.protocol = "HTTP";
        params.pathname = "/test";
        params.method = "GET";
        params.authType = "Anonymous";
        params.style = "RPC";
        params.reqBodyType = "json";
        params.bodyType = "string";
        return params;
    }

    private static com.aliyun.gateway.spi.Client hostRoutingSpi() throws Exception {
        return new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
    }

    private static TeaRequest replacementRequest(TeaRequest original, String host, Integer port) {
        TeaRequest replacement = new TeaRequest();
        replacement.protocol = original.protocol;
        replacement.method = original.method;
        replacement.pathname = original.pathname;
        replacement.query = original.query;
        replacement.body = original.body;
        replacement.headers = new HashMap<String, String>(original.headers);
        replacement.headers.put("host", host);
        replacement.port = port;
        return replacement;
    }

    private static void addReplacementInterceptor(final Client client, final String host, final Integer port,
            final java.util.concurrent.atomic.AtomicBoolean active) {
        client.addRequestInterceptor(new RequestInterceptor() {
            @Override
            public TeaRequest modifyRequest(com.aliyun.tea.interceptor.InterceptorContext context,
                    com.aliyun.tea.utils.AttributeMap attributes) {
                if (!active.get()) {
                    return context.teaRequest();
                }
                return replacementRequest(context.teaRequest(), host, port);
            }
        });
    }

    @Test
    public void readOnlyAttributeKeySupportsExecuteAndDisabled() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        for (boolean disabled : new boolean[]{false, true}) {
            Client client = new Client(config(disabled));
            Map<String, String> original = Collections.singletonMap("existing", "kept");
            client._attributeMap.key = original;
            client._spi = hostRoutingSpi();

            Object status = client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode");

            Assert.assertEquals(200, status);
            Assert.assertSame(original, client._attributeMap.key);
            Assert.assertEquals("kept", client._attributeMap.key.get("existing"));
            Assert.assertFalse(client._attributeMap.key.containsKey("endpointSource"));
        }
        Assert.assertEquals(2, wireMock.findAll(anyRequestedFor(anyUrl())).size());
    }

    @Test
    public void readOnlyAttributeKeyAllowsRequestLocalSpiSource() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        Map<String, String> original = Collections.singletonMap("existing", "kept");
        client._attributeMap.key = original;
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                attributeMap.key.put("endpointSource", "s");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };

        client.execute(params(), new OpenApiRequest(), runtime());

        List<LoggedRequest> requests = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, requests.size());
        Assert.assertTrue(requests.get(0).getHeader("user-agent").contains(";ep=s;"));
        Assert.assertSame(original, client._attributeMap.key);
        Assert.assertEquals("kept", client._attributeMap.key.get("existing"));
    }

    @Test
    public void spiCanReplaceAttributeKeyWithReadOnlyMap() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Map<String, String> replacement = Collections.unmodifiableMap(new HashMap<String, String>(
                Collections.singletonMap("endpointSource", "s")));
        Client client = new Client(config(false));
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                attributeMap.key = replacement;
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };

        Object status = client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode");

        Assert.assertEquals(200, status);
        Assert.assertNotSame(replacement, client._attributeMap.key);
        Assert.assertEquals("p", client._attributeMap.key.get("endpointSource"));
        Assert.assertTrue(wireMock.findAll(anyRequestedFor(anyUrl())).get(0)
                .getHeader("user-agent").contains(";ep=s;"));
    }

    @Test
    public void disabledExecuteDoesNotExposeRequestMetadataInSharedAttributes() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(true));
        client._attributeMap.key.put("endpointSource", "l");
        final String[] observed = new String[1];
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                observed[0] = attributeMap.key.get("endpointSource");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        OpenApiRequest request = new OpenApiRequest();
        request.endpointOverride = localEndpoint();

        client.execute(params(), request, runtime());

        Assert.assertEquals("l", observed[0]);
        Assert.assertEquals("l", client._attributeMap.key.get("endpointSource"));
    }

    @Test
    public void legacyRequestsResolveEndpointOncePerAttemptIncludingDisabled() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        CountingClient client = new CountingClient(config(false));
        client.environmentReads = 0;
        OpenApiRequest request = new OpenApiRequest();

        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string", request, runtime());
        Assert.assertEquals(1, client.environmentReads);
        client.environmentReads = 0;
        client.doROARequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "/roa", "string", request, runtime());
        Assert.assertEquals(1, client.environmentReads);
        client.environmentReads = 0;
        client.doROARequestWithForm("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "/form", "string", request, runtime());
        Assert.assertEquals(1, client.environmentReads);
        client.environmentReads = 0;
        client.doRequest(params(), request, runtime());
        Assert.assertEquals(1, client.environmentReads);

        CountingClient disabled = new CountingClient(config(true));
        disabled.environmentReads = 0;
        disabled.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string", request, runtime());
        Assert.assertEquals(1, disabled.environmentReads);

        CountingClient execute = new CountingClient(config(false));
        execute.environmentReads = 0;
        execute._spi = hostRoutingSpi();
        execute.execute(params(), request, runtime());
        Assert.assertEquals(1, execute.environmentReads);
    }

    @Test
    public void legacyRetryResolvesEndpointOncePerAttempt() throws Exception {
        wireMock.stubFor(any(anyUrl()).inScenario("retry")
                .whenScenarioStateIs(com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED)
                .willReturn(aResponse().withFault(com.github.tomakehurst.wiremock.http.Fault.EMPTY_RESPONSE))
                .willSetStateTo("recovered"));
        wireMock.stubFor(any(anyUrl()).inScenario("retry").whenScenarioStateIs("recovered")
                .willReturn(aResponse().withStatus(200).withBody("{}")));
        CountingClient client = new CountingClient(config(false));
        client.environmentReads = 0;
        RuntimeOptions retry = runtime();
        retry.autoretry = true;
        retry.maxAttempts = 2;
        retry.backoffPolicy = "no";

        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string",
                new OpenApiRequest(), retry);

        Assert.assertEquals(2, client.environmentReads);
        Assert.assertEquals(2, wireMock.findAll(anyRequestedFor(anyUrl())).size());
    }

    @Test
    public void spiReadOnlyReplacementSurvivesModifyRequestFailure() throws Exception {
        final Map<String, String> replacement = Collections.singletonMap("spiState", "kept");
        final RuntimeException expected = new RuntimeException("expected");
        Client client = new Client(config(false));
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                attributeMap.key = replacement;
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                throw expected;
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };

        try {
            client.execute(params(), new OpenApiRequest(), runtime());
            Assert.fail("modifyRequest failure should propagate");
        } catch (RuntimeException error) {
            Assert.assertSame(expected, error);
        }
        Assert.assertNotSame(replacement, client._attributeMap.key);
        Assert.assertEquals("kept", client._attributeMap.key.get("spiState"));
        Assert.assertEquals("p", client._attributeMap.key.get("endpointSource"));
    }

    @Test
    public void spiCopiedAttributeKeyDoesNotRetainRequestSource() throws Exception {
        for (final boolean readOnly : new boolean[]{false, true}) {
            wireMock.resetAll();
            secondWireMock.resetAll();
            wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
            secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
            Client client = new Client(config(false));
            client._attributeMap.key.put("endpointSource", "l");
            final java.util.concurrent.atomic.AtomicReference<Map<String, String>> replacement =
                    new java.util.concurrent.atomic.AtomicReference<Map<String, String>>();
            client._spi = new com.aliyun.gateway.spi.Client() {
                @Override
                public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                    Map<String, String> copied = new HashMap<String, String>(attributeMap.key);
                    copied.put("spiState", "kept");
                    Map<String, String> selected = readOnly ? Collections.unmodifiableMap(copied) : copied;
                    replacement.set(selected);
                    attributeMap.key = selected;
                }

                @Override
                public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                    context.request.headers.put("host", context.configuration.endpoint);
                }

                @Override
                public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
                }
            };
            OpenApiRequest override = new OpenApiRequest();
            override.endpointOverride = secondLocalEndpoint();

            Object spi = client.execute(params(), override, runtime()).get("statusCode");
            Object next = client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous",
                    "string", new OpenApiRequest(), runtime()).get("statusCode");

            Assert.assertEquals(200, spi);
            Assert.assertEquals(200, next);
            Assert.assertNotSame(replacement.get(), client._attributeMap.key);
            Assert.assertEquals("kept", client._attributeMap.key.get("spiState"));
            Assert.assertEquals("l", client._attributeMap.key.get("endpointSource"));
            List<LoggedRequest> local = wireMock.findAll(anyRequestedFor(anyUrl()));
            List<LoggedRequest> rerouted = secondWireMock.findAll(anyRequestedFor(anyUrl()));
            Assert.assertEquals(1, local.size());
            Assert.assertEquals(1, rerouted.size());
            Assert.assertTrue(rerouted.get(0).getHeader("user-agent").contains(";ep=p;"));
            Assert.assertTrue(local.get(0).getHeader("user-agent").contains(";ep=l;"));
        }
    }

    @Test
    public void spiReadOnlyViewUpdateReplacesRememberedRequestSource() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        client._attributeMap.key.put("endpointSource", "l");
        final Map<String, String> backing = new HashMap<String, String>();
        final Map<String, String> view = Collections.unmodifiableMap(backing);
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                backing.putAll(attributeMap.key);
                attributeMap.key = view;
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
                backing.put("endpointSource", "s");
            }
        };
        OpenApiRequest override = new OpenApiRequest();
        override.endpointOverride = secondLocalEndpoint();

        Object spi = client.execute(params(), override, runtime()).get("statusCode");
        Object next = client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous",
                "string", new OpenApiRequest(), runtime()).get("statusCode");

        Assert.assertEquals(200, spi);
        Assert.assertEquals(200, next);
        Assert.assertNotSame(view, client._attributeMap.key);
        Assert.assertEquals("l", client._attributeMap.key.get("endpointSource"));
        List<LoggedRequest> local = wireMock.findAll(anyRequestedFor(anyUrl()));
        List<LoggedRequest> rerouted = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, local.size());
        Assert.assertEquals(1, rerouted.size());
        Assert.assertTrue(rerouted.get(0).getHeader("user-agent").contains(";ep=p;"));
        Assert.assertTrue(local.get(0).getHeader("user-agent").contains(";ep=l;"));

        backing.put("endpointSource", "p");
        Object last = client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous",
                "string", new OpenApiRequest(), runtime()).get("statusCode");

        Assert.assertEquals(200, last);
        Assert.assertNotSame(view, client._attributeMap.key);
        Assert.assertEquals("l", client._attributeMap.key.get("endpointSource"));
        local = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(2, local.size());
        Assert.assertEquals(1, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
        Assert.assertTrue(local.get(1).getHeader("user-agent").contains(";ep=l;"));
    }

    @Test
    public void spiReadOnlyViewDetachmentInvalidatesRememberedRequestSource() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        client._attributeMap.key.put("endpointSource", "l");
        final Map<String, String> backing = new HashMap<String, String>();
        final Map<String, String> view = Collections.unmodifiableMap(backing);
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                backing.putAll(attributeMap.key);
                attributeMap.key = view;
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        OpenApiRequest override = new OpenApiRequest();
        override.endpointOverride = secondLocalEndpoint();
        Assert.assertEquals(200, client.execute(params(), override, runtime()).get("statusCode"));

        Map<String, String> intermediate = new HashMap<String, String>();
        intermediate.put("endpointSource", "s");
        client._attributeMap.key = intermediate;
        Object interim = client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous",
                "string", new OpenApiRequest(), runtime()).get("statusCode");
        backing.put("endpointSource", "p");
        client._attributeMap.key = view;
        Object last = client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous",
                "string", new OpenApiRequest(), runtime()).get("statusCode");

        Assert.assertEquals(200, interim);
        Assert.assertEquals(200, last);
        Assert.assertSame(view, client._attributeMap.key);
        List<LoggedRequest> local = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(2, local.size());
        Assert.assertEquals(1, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
        Assert.assertTrue(local.get(0).getHeader("user-agent").contains(";ep=s;"));
        Assert.assertTrue(local.get(1).getHeader("user-agent").contains(";ep=p;"));
    }

    @Test
    public void spiNullAttributeContainerInvalidatesRememberedRequestSource() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        client._attributeMap.key.put("endpointSource", "l");
        final Map<String, String> backing = new HashMap<String, String>();
        final Map<String, String> view = Collections.unmodifiableMap(backing);
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                backing.putAll(attributeMap.key);
                attributeMap.key = view;
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        OpenApiRequest override = new OpenApiRequest();
        override.endpointOverride = secondLocalEndpoint();
        Assert.assertEquals(200, client.execute(params(), override, runtime()).get("statusCode"));

        AttributeMap saved = client._attributeMap;
        client._attributeMap = null;
        Object interim = client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous",
                "string", new OpenApiRequest(), runtime()).get("statusCode");
        backing.put("endpointSource", "p");
        client._attributeMap = saved;
        client._attributeMap.key = view;
        Object last = client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous",
                "string", new OpenApiRequest(), runtime()).get("statusCode");

        Assert.assertEquals(200, interim);
        Assert.assertEquals(200, last);
        Assert.assertSame(view, client._attributeMap.key);
        List<LoggedRequest> local = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(2, local.size());
        Assert.assertEquals(1, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
        Assert.assertTrue(local.get(0).getHeader("user-agent").contains(";ep=u;"));
        Assert.assertTrue(local.get(1).getHeader("user-agent").contains(";ep=p;"));
    }

    @Test
    public void concurrentExecuteDoesNotLeakOverrideSourceIntoLegacyRequest() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        final CountDownLatch injected = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        Map<String, String> key = new ConcurrentHashMap<String, String>();
        key.put("endpointSource", "l");
        key.put("productVersion", "n");
        client._attributeMap.key = key;
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                injected.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("Timed out waiting to release SPI request");
                    }
                } catch (InterruptedException error) {
                    throw new AssertionError(error);
                }
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            OpenApiRequest override = new OpenApiRequest();
            override.endpointOverride = secondLocalEndpoint();
            final OpenApiRequest firstRequest = override;
            Future<java.util.Map<String, ?>> first = executor.submit(
                    new java.util.concurrent.Callable<java.util.Map<String, ?>>() {
                        @Override
                        public java.util.Map<String, ?> call() throws Exception {
                            return client.execute(params(), firstRequest, runtime());
                        }
                    });
            Assert.assertTrue("SPI request did not inject its source", injected.await(5, TimeUnit.SECONDS));
            Future<java.util.Map<String, ?>> second = executor.submit(
                    new java.util.concurrent.Callable<java.util.Map<String, ?>>() {
                        @Override
                        public java.util.Map<String, ?> call() throws Exception {
                            return client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous",
                                    "string", new OpenApiRequest(), runtime());
                        }
                    });
            release.countDown();
            Assert.assertEquals(200, first.get(5, TimeUnit.SECONDS).get("statusCode"));
            Assert.assertEquals(200, second.get(5, TimeUnit.SECONDS).get("statusCode"));
        } finally {
            release.countDown();
            executor.shutdownNow();
        }

        List<LoggedRequest> legacy = wireMock.findAll(anyRequestedFor(anyUrl()));
        List<LoggedRequest> spi = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, legacy.size());
        Assert.assertEquals(1, spi.size());
        Assert.assertTrue(legacy.get(0).getHeader("user-agent").contains(";ep=l;"));
        Assert.assertTrue(spi.get(0).getHeader("user-agent").contains(";ep=p;"));
    }

    private static void awaitConcurrentCallback(String callback, CountDownLatch entered,
            CountDownLatch completed) {
        entered.countDown();
        try {
            if (!entered.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError(callback + " was serialized by the shared AttributeMap monitor");
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new AssertionError(error);
        }
        completed.countDown();
    }

    @Test
    public void concurrentSpiCallbacksEnterAndCompleteWithoutSharedMonitorSerialization() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        client._attributeMap.key = new ConcurrentHashMap<String, String>(client._attributeMap.key);
        final CountDownLatch configurationEntered = new CountDownLatch(2);
        final CountDownLatch configurationCompleted = new CountDownLatch(2);
        final CountDownLatch requestEntered = new CountDownLatch(2);
        final CountDownLatch requestCompleted = new CountDownLatch(2);
        final CountDownLatch responseEntered = new CountDownLatch(2);
        final CountDownLatch responseCompleted = new CountDownLatch(2);
        final java.util.concurrent.atomic.AtomicInteger configurationCallbackIds =
                new java.util.concurrent.atomic.AtomicInteger();
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                awaitConcurrentCallback("modifyConfiguration", configurationEntered, configurationCompleted);
                attributeMap.key.put("configurationCallback" + configurationCallbackIds.incrementAndGet(),
                        "completed");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
                awaitConcurrentCallback("modifyRequest", requestEntered, requestCompleted);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
                awaitConcurrentCallback("modifyResponse", responseEntered, responseCompleted);
            }
        };
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<java.util.Map<String, ?>> first = executor.submit(
                    new java.util.concurrent.Callable<java.util.Map<String, ?>>() {
                        @Override
                        public java.util.Map<String, ?> call() throws Exception {
                            return client.execute(params(), new OpenApiRequest(), runtime());
                        }
                    });
            Future<java.util.Map<String, ?>> second = executor.submit(
                    new java.util.concurrent.Callable<java.util.Map<String, ?>>() {
                        @Override
                        public java.util.Map<String, ?> call() throws Exception {
                            return client.execute(params(), new OpenApiRequest(), runtime());
                        }
                    });
            Assert.assertEquals(200, first.get(10, TimeUnit.SECONDS).get("statusCode"));
            Assert.assertEquals(200, second.get(10, TimeUnit.SECONDS).get("statusCode"));
            Assert.assertEquals("both modifyConfiguration callbacks must complete", 0,
                    configurationCompleted.getCount());
            Assert.assertEquals("both modifyRequest callbacks must complete", 0, requestCompleted.getCount());
            Assert.assertEquals("both modifyResponse callbacks must complete", 0, responseCompleted.getCount());
            Assert.assertEquals("completed", client._attributeMap.key.get("configurationCallback1"));
            Assert.assertEquals("completed", client._attributeMap.key.get("configurationCallback2"));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void concurrentExecuteKeepsRequestSourcesIsolated() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        client._spi = hostRoutingSpi();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        final CountDownLatch ready = new CountDownLatch(2);
        final CountDownLatch start = new CountDownLatch(1);
        try {
            Future<java.util.Map<String, ?>> first = executor.submit(
                    new java.util.concurrent.Callable<java.util.Map<String, ?>>() {
                        @Override
                        public java.util.Map<String, ?> call() throws Exception {
                            ready.countDown();
                            start.await();
                            return client.execute(params(), new OpenApiRequest(), runtime());
                        }
                    });
            Future<java.util.Map<String, ?>> second = executor.submit(
                    new java.util.concurrent.Callable<java.util.Map<String, ?>>() {
                        @Override
                        public java.util.Map<String, ?> call() throws Exception {
                            ready.countDown();
                            start.await();
                            OpenApiRequest override = new OpenApiRequest();
                            override.endpointOverride = secondLocalEndpoint();
                            return client.execute(params(), override, runtime());
                        }
                    });
            ready.await();
            start.countDown();
            Assert.assertEquals(200, first.get().get("statusCode"));
            Assert.assertEquals(200, second.get().get("statusCode"));
        } finally {
            executor.shutdownNow();
        }

        List<LoggedRequest> first = wireMock.findAll(anyRequestedFor(anyUrl()));
        List<LoggedRequest> second = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, first.size());
        Assert.assertEquals(1, second.size());
        Assert.assertTrue(first.get(0).getHeader("user-agent").contains(";ep=p;"));
        Assert.assertTrue(second.get(0).getHeader("user-agent").contains(";ep=p;"));
    }

    @Test
    public void initialAttributeSnapshotsCannotClaimAnInterleavedWrite() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        final FirstCopyActionMap original = new FirstCopyActionMap();
        original.put("x", "old");
        original.put("productVersion", "n");
        original.put("endpointSource", "l");
        client._attributeMap.key = original;
        final java.util.concurrent.atomic.AtomicBoolean nestedC =
                new java.util.concurrent.atomic.AtomicBoolean();
        original.firstCopyAction = new Runnable() {
            @Override
            public void run() {
                try {
                    OpenApiRequest request = new OpenApiRequest();
                    request.headers = Collections.singletonMap("x-snapshot-case", "B");
                    Assert.assertEquals(200, client.execute(params(), request, runtime()).get("statusCode"));
                } catch (Exception error) {
                    throw new RuntimeException(error);
                }
            }
        };
        client._spi = new com.aliyun.gateway.spi.Client() {
            private String marker(InterceptorContext context) {
                return context.request.headers.get("x-snapshot-case");
            }

            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                String marker = marker(context);
                if ("B".equals(marker) || "C".equals(marker)) {
                    attributeMap.key.put("x", marker);
                } else if ("A".equals(marker) && nestedC.compareAndSet(false, true)) {
                    try {
                        OpenApiRequest request = new OpenApiRequest();
                        request.headers = Collections.singletonMap("x-snapshot-case", "C");
                        Assert.assertEquals(200, client.execute(params(), request, runtime()).get("statusCode"));
                    } catch (Exception error) {
                        throw new RuntimeException(error);
                    }
                }
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        OpenApiRequest request = new OpenApiRequest();
        request.headers = Collections.singletonMap("x-snapshot-case", "A");

        Assert.assertEquals(200, client.execute(params(), request, runtime()).get("statusCode"));

        Assert.assertEquals("A did not change x, so the later C write must survive",
                "C", client._attributeMap.key.get("x"));
        Assert.assertEquals(3, wireMock.findAll(anyRequestedFor(anyUrl())).size());
    }

    @Test
    public void interleavedRequestsMergeOnlyTheirOwnChangesAndSources() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        client._attributeMap.key.put("endpointSource", "l");
        client._attributeMap.key.put("x", "old");
        Map<String, Object> initialAttributes = new HashMap<String, Object>();
        initialAttributes.put("x", "old");
        client._attributeMap.attributes = initialAttributes;
        final CountDownLatch aStarted = new CountDownLatch(1);
        final CountDownLatch bCompleted = new CountDownLatch(1);
        client._spi = new com.aliyun.gateway.spi.Client() {
            private boolean isA(InterceptorContext context) {
                return "A".equals(context.request.headers.get("x-merge-case"));
            }

            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                if (isA(context)) {
                    attributeMap.key.put("x", "A");
                    ((Map<String, Object>) attributeMap.attributes).put("x", "A");
                    attributeMap.key.put("endpointSource", "p");
                    aStarted.countDown();
                } else {
                    attributeMap.key.put("x", "B");
                    ((Map<String, Object>) attributeMap.attributes).put("x", "B");
                    attributeMap.key.put("endpointSource", "l");
                }
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
                if (isA(context)) {
                    try {
                        if (!bCompleted.await(5, TimeUnit.SECONDS)) {
                            throw new AssertionError("request B did not complete");
                        }
                    } catch (InterruptedException error) {
                        throw new AssertionError(error);
                    }
                } else {
                    bCompleted.countDown();
                }
            }
        };
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            OpenApiRequest requestA = new OpenApiRequest();
            requestA.endpointOverride = secondLocalEndpoint();
            requestA.headers = Collections.singletonMap("x-merge-case", "A");
            final OpenApiRequest firstRequest = requestA;
            Future<java.util.Map<String, ?>> first = executor.submit(
                    new java.util.concurrent.Callable<java.util.Map<String, ?>>() {
                        @Override
                        public java.util.Map<String, ?> call() throws Exception {
                            return client.execute(params(), firstRequest, runtime());
                        }
                    });
            Assert.assertTrue(aStarted.await(5, TimeUnit.SECONDS));
            long deadline = System.currentTimeMillis() + 5000;
            while (!"A".equals(client._attributeMap.key.get("x")) && System.currentTimeMillis() < deadline) {
                Thread.yield();
            }
            Assert.assertEquals("A", client._attributeMap.key.get("x"));
            OpenApiRequest requestB = new OpenApiRequest();
            requestB.headers = Collections.singletonMap("x-merge-case", "B");
            Assert.assertEquals(200, client.execute(params(), requestB, runtime()).get("statusCode"));
            Assert.assertEquals(200, first.get(5, TimeUnit.SECONDS).get("statusCode"));
        } finally {
            executor.shutdownNow();
        }
        Assert.assertEquals("B", client._attributeMap.key.get("x"));
        Assert.assertEquals("B", client._attributeMap.attributes.get("x"));
        Assert.assertEquals("l", client._attributeMap.key.get("endpointSource"));
        Assert.assertTrue(secondWireMock.findAll(anyRequestedFor(anyUrl())).get(0)
                .getHeader("user-agent").contains(";ep=p;"));
        Assert.assertTrue(wireMock.findAll(anyRequestedFor(anyUrl())).get(0)
                .getHeader("user-agent").contains(";ep=l;"));
    }

    @Test
    public void readOnlyKeyKeepsChangedAttributesAcrossFailureAndNextRequest() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final RuntimeException expected = new RuntimeException("expected");
        final Client client = new Client(config(false));
        client._attributeMap.key = Collections.singletonMap("existing", "kept");
        Map<String, Object> initialAttributes = new HashMap<String, Object>();
        initialAttributes.put("delete", "before");
        client._attributeMap.attributes = initialAttributes;
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                attributeMap.key.put("spiState", "after");
                ((Map<String, Object>) attributeMap.attributes).put("state", "after");
                attributeMap.attributes.remove("delete");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                throw expected;
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        try {
            client.execute(params(), new OpenApiRequest(), runtime());
            Assert.fail("modifyRequest failure should propagate");
        } catch (RuntimeException error) {
            Assert.assertSame(expected, error);
        }
        Assert.assertEquals("kept", client._attributeMap.key.get("existing"));
        Assert.assertEquals("after", client._attributeMap.key.get("spiState"));
        Assert.assertSame(initialAttributes, client._attributeMap.attributes);
        Assert.assertEquals("after", initialAttributes.get("state"));
        Assert.assertFalse(client._attributeMap.attributes.containsKey("delete"));
        Assert.assertFalse(client._attributeMap.key.containsKey("endpointSource"));

        client._spi = hostRoutingSpi();
        Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));
        Assert.assertEquals("after", client._attributeMap.key.get("spiState"));
        Assert.assertEquals("after", client._attributeMap.attributes.get("state"));
    }

    @Test
    public void explicitSourceAndCaseDistinctUserAgentsUseFinalAuthority() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        final Map<String, String> finalHeaders = new HashMap<String, String>();
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                attributeMap.key.put("endpointSource", "l");
                context.request.headers.put("User-Agent", "spi-owned");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
                finalHeaders.putAll(context.request.headers);
            }
        };

        Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));
        Assert.assertTrue(finalHeaders.get("user-agent").contains(";ep=l;"));
        Assert.assertEquals("spi-owned", finalHeaders.get("User-Agent"));
        Assert.assertEquals("p", client._attributeMap.key.get("endpointSource"));
    }

    @Test
    public void readOnlyAttributesStillAllowRequestLocalChanges() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        Map<String, Object> backing = new HashMap<String, Object>();
        backing.put("existing", "kept");
        Map<String, Object> readOnly = Collections.unmodifiableMap(backing);
        client._attributeMap.attributes = readOnly;
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                ((Map<String, Object>) attributeMap.attributes).put("state", "after");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };

        Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));

        Assert.assertNotSame(readOnly, client._attributeMap.attributes);
        Assert.assertEquals("kept", backing.get("existing"));
        Assert.assertFalse(backing.containsKey("state"));
        Assert.assertEquals("after", client._attributeMap.attributes.get("state"));
    }

    @Test
    public void reverseCaseUserAgentsKeepSpiEntryOnTheWire() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        final Map<String, String> finalHeaders = new HashMap<String, String>();
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                attributeMap.key.put("endpointSource", "l");
                String sdk = context.request.headers.remove("user-agent");
                context.request.headers.put("User-Agent", sdk);
                context.request.headers.put("user-agent", "spi-owned");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
                finalHeaders.putAll(context.request.headers);
            }
        };

        Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));

        Assert.assertTrue(finalHeaders.get("User-Agent").contains(";ep=l;"));
        Assert.assertEquals("spi-owned", finalHeaders.get("user-agent"));
        List<LoggedRequest> requests = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, requests.size());
        String wireHeaders = requests.get(0).getHeaders().toString();
        Assert.assertTrue("the SPI entry must survive the real HTTP transport", wireHeaders.contains("spi-owned"));
    }

    @Test
    public void mutableAttributeKeyRetainsIdentityAcrossFailure() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        final Map<String, String> original = new HashMap<String, String>();
        original.put("existing", "kept");
        client._attributeMap.key = original;
        final RuntimeException expected = new RuntimeException("expected");
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                attributeMap.key.put("spiState", "after");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                throw expected;
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        try {
            client.execute(params(), new OpenApiRequest(), runtime());
            Assert.fail("modifyRequest failure should propagate");
        } catch (RuntimeException error) {
            Assert.assertSame(expected, error);
        }

        Assert.assertSame(original, client._attributeMap.key);
        Assert.assertEquals("after", original.get("spiState"));
        original.put("later", "visible");
        client._spi = hostRoutingSpi();
        Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));
        Assert.assertEquals("visible", client._attributeMap.key.get("later"));
    }

    @Test
    public void twoRequestInterceptorsObserveUaBeforeOneFinalCalibration() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        client._spi = hostRoutingSpi();
        final java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(true);
        final String[] secondObservation = new String[1];
        client.addRequestInterceptor(new RequestInterceptor() {
            @Override
            public TeaRequest modifyRequest(com.aliyun.tea.interceptor.InterceptorContext context,
                    com.aliyun.tea.utils.AttributeMap attributes) {
                if (active.get()) {
                    context.teaRequest().headers.put("host", secondLocalEndpoint());
                }
                return context.teaRequest();
            }
        });
        client.addRequestInterceptor(new RequestInterceptor() {
            @Override
            public TeaRequest modifyRequest(com.aliyun.tea.interceptor.InterceptorContext context,
                    com.aliyun.tea.utils.AttributeMap attributes) {
                if (active.get()) {
                    secondObservation[0] = context.teaRequest().headers.get("user-agent");
                }
                return context.teaRequest();
            }
        });
        try {
            Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));
        } finally {
            active.set(false);
        }

        Assert.assertTrue(secondObservation[0], secondObservation[0].contains(";ep=p;"));
        List<LoggedRequest> redirected = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, redirected.size());
        Assert.assertTrue(redirected.get(0).getHeader("user-agent").contains(";ep=u;"));
    }

    @Test
    public void ordinaryRpcDisabledInsightsDoNotCalibrateCallerAfterRedirect() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        String caller = "caller acua/1.0.0 (pv=custom;ep=p)";
        Config config = config(true);
        config.userAgent = caller;
        final Client client = new Client(config);
        OpenApiRequest override = new OpenApiRequest();
        override.endpointOverride = localEndpoint();
        RuntimeOptions runtime = runtime();
        runtime.domain = secondLocalEndpoint();
        client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string",
                override, runtime);

        List<LoggedRequest> redirected = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, redirected.size());
        Assert.assertEquals(com.aliyun.teautil.Common.getUserAgent(caller), redirected.get(0).getHeader("user-agent"));
    }

    @Test
    public void ordinaryRpcWithoutPreparedUserAgentSkipsFinalCalibration() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        TeaRequest teaRequest = new TeaRequest();
        teaRequest.protocol = "http";
        teaRequest.method = "GET";
        teaRequest.pathname = "/";
        teaRequest.headers = new HashMap<String, String>();
        teaRequest.headers.put("host", localEndpoint());
        Map<String, Object> runtime = new HashMap<String, Object>();
        runtime.put("readTimeout", 3000);
        runtime.put("connectTimeout", 3000);
        runtime.put("disableHttp2", true);
        java.lang.reflect.Method action = Client.class.getDeclaredMethod("doActionWithUserAgent",
                TeaRequest.class, OpenApiRequest.class, Map.class, String.class);
        action.setAccessible(true);
        com.aliyun.tea.TeaResponse response = (com.aliyun.tea.TeaResponse) action.invoke(client,
                teaRequest, new OpenApiRequest(), runtime, localEndpoint());
        Assert.assertEquals(200, response.statusCode);
    }

    @Test
    public void originalOverrideWinsWhenSpiRedirectIsNotAdopted() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                context.configuration.endpoint = secondLocalEndpoint();
                attributeMap.key.put("endpointSource", "s");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", localEndpoint());
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        OpenApiRequest override = new OpenApiRequest();
        override.endpointOverride = localEndpoint();

        Assert.assertEquals(200, client.execute(params(), override, runtime()).get("statusCode"));

        List<LoggedRequest> original = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, original.size());
        Assert.assertTrue(original.get(0).getHeader("user-agent").contains(";ep=p;"));
        Assert.assertEquals(0, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
    }

    @Test
    public void nullAttributeValueDoesNotMaskSpiFailureForConcurrentMap() throws Exception {
        final Client client = new Client(config(false));
        client._attributeMap.key = new ConcurrentHashMap<String, String>();
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                attributeMap.key.put("nullable", null);
                throw new IllegalStateException("spi-boom");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };

        Exception error = null;
        try {
            client.execute(params(), new OpenApiRequest(), runtime());
        } catch (Exception actual) {
            error = actual;
        }
        Assert.assertNotNull(error);
        Assert.assertEquals("spi-boom", error.getMessage());
        Assert.assertTrue(client._attributeMap.key.containsKey("nullable"));
        Assert.assertNull(client._attributeMap.key.get("nullable"));
    }

    @Test
    public void nullAttributeValueDoesNotMaskSpiFailureForConcurrentAttributes() throws Exception {
        final Client client = new Client(config(false));
        client._attributeMap.attributes = new ConcurrentHashMap<String, Object>();
        final IllegalStateException expected = new IllegalStateException("spi-attributes-boom");
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                ((Map<String, Object>) attributeMap.attributes).put("nullable", null);
                throw expected;
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };

        try {
            client.execute(params(), new OpenApiRequest(), runtime());
            Assert.fail("modifyConfiguration failure should propagate");
        } catch (Exception error) {
            Assert.assertSame("SPI failure must survive finally attribute merging", expected, error);
        }
        Assert.assertTrue(client._attributeMap.attributes.containsKey("nullable"));
        Assert.assertNull(client._attributeMap.attributes.get("nullable"));
    }

    @Test
    public void ordinaryRpcInterceptorRedirectCalibratesEndpointSource() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        final java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(true);
        client.addRequestInterceptor(new RequestInterceptor() {
            @Override
            public TeaRequest modifyRequest(com.aliyun.tea.interceptor.InterceptorContext context,
                    com.aliyun.tea.utils.AttributeMap attributes) {
                if (active.get()) {
                    context.teaRequest().headers.put("host", secondLocalEndpoint());
                }
                return context.teaRequest();
            }
        });
        try {
            client.doRPCRequest("Test", "2020-01-01", "HTTP", "GET", "Anonymous", "string",
                    new OpenApiRequest(), runtime());
        } finally {
            active.set(false);
        }

        List<LoggedRequest> redirected = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, redirected.size());
        Assert.assertTrue(redirected.get(0).getHeader("user-agent").contains(";ep=u;"));
    }

    @Test
    public void spiExplicitSourceAppliesToAdoptedOverrideReplacement() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
                context.configuration.endpoint = secondLocalEndpoint();
                attributeMap.key.put("endpointSource", "s");
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        OpenApiRequest override = new OpenApiRequest();
        override.endpointOverride = localEndpoint();

        Assert.assertEquals(200, client.execute(params(), override, runtime()).get("statusCode"));

        List<LoggedRequest> redirected = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, redirected.size());
        Assert.assertTrue(redirected.get(0).getHeader("user-agent").contains(";ep=s;"));
    }

    @Test
    public void teaRequestInterceptorRedirectUsesUnknownEndpointSource() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        client._spi = hostRoutingSpi();
        final java.util.concurrent.atomic.AtomicBoolean active =
                new java.util.concurrent.atomic.AtomicBoolean(true);
        client.addRequestInterceptor(new RequestInterceptor() {
            @Override
            public TeaRequest modifyRequest(com.aliyun.tea.interceptor.InterceptorContext context,
                    com.aliyun.tea.utils.AttributeMap attributes) {
                if (active.get()) {
                    context.teaRequest().headers.put("host", secondLocalEndpoint());
                }
                return context.teaRequest();
            }
        });
        try {
            Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));
        } finally {
            active.set(false);
        }

        Assert.assertEquals(0, wireMock.findAll(anyRequestedFor(anyUrl())).size());
        List<LoggedRequest> redirected = secondWireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, redirected.size());
        Assert.assertTrue(redirected.get(0).getHeader("user-agent").contains(";ep=u;"));
    }

    @Test
    public void replacementTeaRequestPreservesTeaTransportAndEndpointSource() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        client._spi = hostRoutingSpi();
        java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(true);
        addReplacementInterceptor(client, secondLocalEndpoint(), null, active);
        try {
            Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));
        } finally {
            active.set(false);
        }

        Assert.assertEquals(0, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
        List<LoggedRequest> original = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, original.size());
        Assert.assertTrue(original.get(0).getHeader("user-agent").contains(";ep=p;"));
    }

    @Test
    public void replacementTeaRequestKeepsProvidedSourceForSameHost() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        client._spi = hostRoutingSpi();
        java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(true);
        addReplacementInterceptor(client, localEndpoint(), null, active);
        try {
            Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));
        } finally {
            active.set(false);
        }

        List<LoggedRequest> requests = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, requests.size());
        Assert.assertTrue(requests.get(0).getHeader("user-agent").contains(";ep=p;"));
        Assert.assertEquals(0, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
    }

    @Test
    public void replacementTeaRequestRuntimeDomainTakesPrecedenceOverChangedHost() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        client._spi = hostRoutingSpi();
        java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(true);
        addReplacementInterceptor(client, secondLocalEndpoint(), null, active);
        RuntimeOptions runtime = runtime();
        runtime.domain = localEndpoint();
        try {
            Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime).get("statusCode"));
        } finally {
            active.set(false);
        }

        List<LoggedRequest> requests = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, requests.size());
        Assert.assertTrue(requests.get(0).getHeader("user-agent").contains(";ep=p;"));
        Assert.assertEquals(0, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
    }

    @Test
    public void replacementTeaRequestDoesNotChangeOriginalPort() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        final Client client = new Client(config(false));
        client._spi = hostRoutingSpi();
        final int originalPort = wireMock.port();
        final java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(true);
        client.addRequestInterceptor(new RequestInterceptor() {
            @Override
            public TeaRequest modifyRequest(com.aliyun.tea.interceptor.InterceptorContext context,
                    com.aliyun.tea.utils.AttributeMap attributes) {
                if (active.get()) {
                    context.teaRequest().port = originalPort;
                }
                return context.teaRequest();
            }
        });
        addReplacementInterceptor(client, secondLocalEndpoint(), secondWireMock.port(), active);
        RuntimeOptions runtime = runtime();
        runtime.domain = "localhost";
        try {
            Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime).get("statusCode"));
        } finally {
            active.set(false);
        }

        Assert.assertEquals(0, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
        List<LoggedRequest> original = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, original.size());
        Assert.assertTrue(original.get(0).getHeader("user-agent").contains(";ep=p;"));
    }

    @Test
    public void replacementTeaRequestDoesNotOverwriteCustomGatewayUserAgent() throws Exception {
        wireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        secondWireMock.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")));
        Client client = new Client(config(false));
        client._spi = new com.aliyun.gateway.spi.Client() {
            @Override
            public void modifyConfiguration(InterceptorContext context, AttributeMap attributeMap) {
            }

            @Override
            public void modifyRequest(InterceptorContext context, AttributeMap attributeMap) {
                context.request.headers.put("host", context.configuration.endpoint);
                context.request.headers.put("user-agent", "gateway-custom");
            }

            @Override
            public void modifyResponse(InterceptorContext context, AttributeMap attributeMap) {
            }
        };
        java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(true);
        addReplacementInterceptor(client, secondLocalEndpoint(), null, active);
        try {
            Assert.assertEquals(200, client.execute(params(), new OpenApiRequest(), runtime()).get("statusCode"));
        } finally {
            active.set(false);
        }

        Assert.assertEquals(0, secondWireMock.findAll(anyRequestedFor(anyUrl())).size());
        List<LoggedRequest> original = wireMock.findAll(anyRequestedFor(anyUrl()));
        Assert.assertEquals(1, original.size());
        Assert.assertEquals("gateway-custom", original.get(0).getHeader("user-agent"));
    }

    @Test
    public void requestInterceptorExceptionPropagatesBeforeReplacementCalibration() throws Exception {
        final Client client = new Client(config(false));
        client._spi = hostRoutingSpi();
        final RuntimeException expected = new RuntimeException("interceptor-boom");
        final java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(true);
        client.addRequestInterceptor(new RequestInterceptor() {
            @Override
            public TeaRequest modifyRequest(com.aliyun.tea.interceptor.InterceptorContext context,
                    com.aliyun.tea.utils.AttributeMap attributes) {
                if (active.get()) {
                    throw expected;
                }
                return context.teaRequest();
            }
        });
        try {
            client.execute(params(), new OpenApiRequest(), runtime());
            Assert.fail("request interceptor failure should propagate");
        } catch (RuntimeException actual) {
            Assert.assertSame(expected, actual);
        } finally {
            active.set(false);
        }
        Assert.assertEquals(0, wireMock.findAll(anyRequestedFor(anyUrl())).size());
    }
}
