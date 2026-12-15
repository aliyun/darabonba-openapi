package com.aliyun.teaopenapi;

import com.aliyun.credentials.models.CredentialModel;
import com.aliyun.teaopenapi.models.Config;
import com.github.tomakehurst.wiremock.junit.WireMockRule;
import org.junit.Assert;
import org.junit.Assume;
import org.junit.ClassRule;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;

/**
 * Verifies that the outgoing User-Agent {@code cp} field is taken from the
 * credential path reported by the same acquisition snapshot that signed the
 * request. Each case drives a real local HTTP request through WireMock; no
 * cloud endpoint is contacted.
 *
 * <p>The 1.x line resolves credentials-java 1.0.8, which may predate the
 * optional {@code credentialPath} accessor. The snapshot is therefore built and
 * read reflectively: on an artifact that already carries the field these cases
 * run, and on an older artifact the SDK keeps the provider-name fallback and
 * the snapshot cases are skipped explicitly instead of failing.</p>
 */
public class UserAgentCredentialPathTest {

    /**
     * One class-scoped server keeps the SDK's keep-alive connection valid across
     * cases, so a real request maps to exactly one credential acquisition and an
     * extra acquisition would be observable.
     */
    @ClassRule
    public static WireMockRule wireMock = new WireMockRule();

    /** A credentials client that returns one fixed snapshot and records how many
     * times it is asked for it, so a second acquisition per request is observable. */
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

    private static void setSnapshotPath(CredentialModel.Builder builder, String credentialPath) throws Exception {
        Method setter;
        try {
            setter = CredentialModel.Builder.class.getMethod("credentialPath", String.class);
        } catch (NoSuchMethodException e) {
            // The resolved credentials-java artifact predates the optional field.
            Assume.assumeTrue("resolved credentials-java has no credentialPath; SDK uses the actual-type fallback", false);
            return;
        }
        setter.invoke(builder, credentialPath);
    }

    private static CredentialModel stsModel(String providerName, String credentialPath) throws Exception {
        CredentialModel.Builder builder = CredentialModel.builder()
                .accessKeyId("ak")
                .accessKeySecret("sk")
                .securityToken("token")
                .type("sts")
                .providerName(providerName);
        setSnapshotPath(builder, credentialPath);
        return builder.build();
    }

    /** Builds the model without touching the optional setter so the legacy
     * provider-name inference can be asserted on every credentials-java line. */
    private static CredentialModel legacyStsModel(String providerName) {
        return CredentialModel.builder()
                .accessKeyId("ak")
                .accessKeySecret("sk")
                .securityToken("token")
                .type("sts")
                .providerName(providerName)
                .build();
    }

    private Client clientWith(CountingCredential credential) throws Exception {
        Config config = new Config();
        config.protocol = "HTTP";
        config.endpoint = "localhost:" + wireMock.port();
        config.userAgent = "config.userAgent";
        config.credential = credential;
        config.readTimeout = 3000;
        config.connectTimeout = 3000;
        config.disableHttp2 = true;
        return new Client(config);
    }

    private void stubRpc() {
        stubFor(post(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")
                .withHeader("x-acs-request-id", "id")));
    }

    private void callRpc(Client client, String authType) throws Exception {
        client.doRPCRequest("TestAPI", "2022-06-01", "HTTP", "POST", authType, "json",
                ClientTest.createOpenApiRequest(), ClientTest.createRuntimeOptions());
    }

    private void assertCpOnWire(String providerName, String snapshotPath, String expectedCp) throws Exception {
        CountingCredential credential = new CountingCredential(stsModel(providerName, snapshotPath));
        Client client = clientWith(credential);
        stubRpc();
        callRpc(client, "AK");
        // The provider name deliberately infers a different source, so a match
        // proves the snapshot path drove cp.
        verify(postRequestedFor(anyUrl())
                .withHeader("user-agent", containing("cp=" + expectedCp + ";")));
        Assert.assertEquals("credential acquisitions", 1, credential.calls);
    }

    @Test
    public void envAkAssumeRoleSnapshotReportsEART() throws Exception {
        assertCpOnWire("static_sts", "e,a,r,t", "e,a,r,t");
    }

    @Test
    public void envStsAssumeRoleSnapshotReportsETRT() throws Exception {
        assertCpOnWire("static_sts", "e,t,r,t", "e,t,r,t");
    }

    @Test
    public void directOidcSnapshotKeepsAction() throws Exception {
        assertCpOnWire("static_sts", "e,w,t", "e,w,t");
    }

    @Test
    public void emptySnapshotFallsBackToActualType() throws Exception {
        CountingCredential credential = new CountingCredential(stsModel("env/static_sts", "  "));
        Client client = clientWith(credential);
        stubRpc();
        callRpc(client, "AK");
        verify(postRequestedFor(anyUrl())
                .withHeader("user-agent", containing("cp=u,t;")));
        Assert.assertEquals("credential acquisitions", 1, credential.calls);
    }

    @Test
    public void legacyProviderWithoutSnapshotFallsBackToType() throws Exception {
        CountingCredential credential = new CountingCredential(legacyStsModel("ram_role_arn/env"));
        Client client = clientWith(credential);
        stubRpc();
        callRpc(client, "AK");
        verify(postRequestedFor(anyUrl())
                .withHeader("user-agent", containing("cp=u,t;")));
        Assert.assertEquals("credential acquisitions", 1, credential.calls);
    }

    @Test
    public void anonymousIgnoresSnapshotAndAcquiresNothing() throws Exception {
        CountingCredential credential = new CountingCredential(stsModel("static_sts", "e,a,r,t"));
        Client client = clientWith(credential);
        stubRpc();
        callRpc(client, "Anonymous");
        verify(postRequestedFor(anyUrl())
                .withHeader("user-agent", containing("cp=n;")));
        Assert.assertEquals("credential acquisitions", 0, credential.calls);
    }

    @Test
    public void roaPathConsumesSnapshotToo() throws Exception {
        CountingCredential credential = new CountingCredential(stsModel("oidc_role_arn", "e,w,t"));
        Client client = clientWith(credential);
        stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200).withBody("{}")
                .withHeader("x-acs-request-id", "id")));
        client.doROARequest("TestAPI", "2022-06-01", "HTTP", "GET", "AK", "/roa", "json",
                ClientTest.createOpenApiRequest(), ClientTest.createRuntimeOptions());
        verify(anyRequestedFor(anyUrl())
                .withHeader("user-agent", containing("cp=e,w,t;")));
        Assert.assertEquals("credential acquisitions", 1, credential.calls);
    }

    @Test
    public void snapshotPreferenceIsVisibleThroughPublicHelper() throws Exception {
        Assert.assertEquals("e,a,r,t", UserAgentTestAccess.credentialPath("sts", "static_sts", "e,a,r,t"));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", "env/static_sts", "  "));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", "ram_role_arn/env", null));
    }

    /** Mirrors a credentials-java line that exposes the optional accessor. */
    public static final class SnapshotWithGetter {
        public String credentialPath = "e,a,r,t";

        public String getCredentialPath() {
            return credentialPath;
        }
    }

    /** Mirrors a producer that only carries the public field. */
    public static final class SnapshotWithFieldOnly {
        public String credentialPath = "e,t,r,t";
    }

    /** Mirrors an older producer without the optional field at all. */
    public static final class SnapshotWithoutPath {
    }

    @Test
    public void snapshotReaderPrefersGetterThenFieldAndToleratesOlderProducers() {
        Assert.assertEquals("e,a,r,t", UserAgentTestAccess.credentialPathFromSnapshot(new SnapshotWithGetter()));
        Assert.assertEquals("e,t,r,t", UserAgentTestAccess.credentialPathFromSnapshot(new SnapshotWithFieldOnly()));
        Assert.assertNull(UserAgentTestAccess.credentialPathFromSnapshot(new SnapshotWithoutPath()));
        Assert.assertNull(UserAgentTestAccess.credentialPathFromSnapshot(null));
    }

}
