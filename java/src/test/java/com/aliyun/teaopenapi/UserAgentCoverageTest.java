package com.aliyun.teaopenapi;

import org.junit.Assert;
import org.junit.Test;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

public class UserAgentCoverageTest {

    @Test
    public void detectedAgentsReadsTheProvidedEnvironment() {
        Map<String, String> empty = new HashMap<String, String>();
        Assert.assertEquals("u", UserAgentTestAccess.detectedAgents(empty));

        Map<String, String> generic = new HashMap<String, String>();
        generic.put("AGENT", "1");
        Assert.assertEquals("g", UserAgentTestAccess.detectedAgents(generic));

        Map<String, String> blank = new HashMap<String, String>();
        blank.put("AGENT", "  ");
        Assert.assertEquals("u", UserAgentTestAccess.detectedAgents(blank));

        Map<String, String> copilotOff = new HashMap<String, String>();
        copilotOff.put("COPILOT_CLI", "0");
        Assert.assertEquals("x", UserAgentTestAccess.detectedAgents(copilotOff));

        Map<String, String> copilotOn = new HashMap<String, String>();
        copilotOn.put("COPILOT_CLI", "1");
        Assert.assertEquals("x", UserAgentTestAccess.detectedAgents(copilotOn));

        Map<String, String> copilotTwo = new HashMap<String, String>();
        copilotTwo.put("COPILOT_CLI", "2");
        Assert.assertEquals("x", UserAgentTestAccess.detectedAgents(copilotTwo));

        Map<String, String> copilotBlank = new HashMap<String, String>();
        copilotBlank.put("COPILOT_CLI", "   ");
        Assert.assertEquals("u", UserAgentTestAccess.detectedAgents(copilotBlank));
        copilotBlank.put("COPILOT_CLI", "\u3000");
        copilotBlank.put("AGENT", "\u0085");
        Assert.assertEquals("u", UserAgentTestAccess.detectedAgents(copilotBlank));
        copilotBlank.put("COPILOT_CLI", "\u001c");
        Assert.assertEquals("x", UserAgentTestAccess.detectedAgents(copilotBlank));

        Map<String, String> qoderWorkOnly = new HashMap<String, String>();
        qoderWorkOnly.put("QODER_WORK_INTEGRATION_PRODUCT", "1");
        Assert.assertEquals("u", UserAgentTestAccess.detectedAgents(qoderWorkOnly));
        qoderWorkOnly.put("AGENT", "my-agent");
        Assert.assertEquals("g", UserAgentTestAccess.detectedAgents(qoderWorkOnly));

        Map<String, String> agentWithBlankValue = new HashMap<String, String>();
        agentWithBlankValue.put("QODER_CLI", "   ");
        Assert.assertEquals("u", UserAgentTestAccess.detectedAgents(agentWithBlankValue));

        Map<String, String> many = new HashMap<String, String>();
        many.put("QODER_AGENT", "1");
        many.put("CLAUDECODE", "1");
        many.put("OPENCODE", "1");
        many.put("OPENCODE_CLIENT", "1");
        Assert.assertEquals("b,o,q", UserAgentTestAccess.detectedAgents(many));
    }

    @Test
    public void formatUserAgentFieldsSkipsEmptyAndDropsInvalidUnknownValues() {
        Map<String, String> emptyValue = new HashMap<String, String>();
        emptyValue.put("a", "");
        emptyValue.put("l", "Java/1.8");
        Assert.assertEquals("l=Java/1.8", UserAgentTestAccess.formatUserAgentFields(emptyValue));

        Map<String, String> onlyInvalid = new HashMap<String, String>();
        onlyInvalid.put("zz", "\u0001");
        Assert.assertEquals("", UserAgentTestAccess.formatUserAgentFields(onlyInvalid));

        Map<String, String> invalidAfterValid = new HashMap<String, String>();
        invalidAfterValid.put("l", "Java/1.8");
        invalidAfterValid.put("zz", "\u0001");
        Assert.assertEquals("l=Java/1.8", UserAgentTestAccess.formatUserAgentFields(invalidAfterValid));
    }

    @Test
    public void callerEncodingPercentEncodesNonAscii() {
        Assert.assertEquals("", UserAgentTestAccess.encodeUserAgentCaller(null));
        Assert.assertEquals("%C3%A9", UserAgentTestAccess.encodeUserAgentCaller("\u00e9"));
    }

    @Test
    public void credentialPathFallsBackPerType() {
        Assert.assertEquals("u,a", UserAgentTestAccess.credentialPath("access_key", null));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", ""));
        Assert.assertEquals("u,b", UserAgentTestAccess.credentialPath("bearer", null));
        Assert.assertEquals("i,f,t", UserAgentTestAccess.credentialPath("ecs_ram_role", null));
        Assert.assertEquals("i,f,t", UserAgentTestAccess.credentialPath("instance", null));
        Assert.assertEquals("i,f,t", UserAgentTestAccess.credentialPath("instance_metadata", null));
        Assert.assertEquals("u,r,t", UserAgentTestAccess.credentialPath("ram_role_arn", null));
        Assert.assertEquals("u,w,t", UserAgentTestAccess.credentialPath("oidc_role_arn", null));
        Assert.assertEquals("u,q,a", UserAgentTestAccess.credentialPath("rsa_key_pair", null));
        Assert.assertEquals("h,t", UserAgentTestAccess.credentialPath("credentials_uri", null));
        Assert.assertEquals("h,t", UserAgentTestAccess.credentialPath("credential_uri", null));
        Assert.assertEquals("u,l,t", UserAgentTestAccess.credentialPath("cloud_sso", null));
        Assert.assertEquals("u,v,t", UserAgentTestAccess.credentialPath("oauth", null));
        Assert.assertEquals("n", UserAgentTestAccess.credentialPath("anonymous", null));
        Assert.assertEquals("n", UserAgentTestAccess.credentialPath("none", null));
        Assert.assertEquals("u", UserAgentTestAccess.credentialPath("custom", null));
        Assert.assertEquals("u", UserAgentTestAccess.credentialPath(null, null));
    }

    @Test
    public void officialFieldsReportAsyncCallAndCredentialPath() {
        Map<String, String> fields = UserAgentTestAccess.officialUserAgentFields("y", "sts", "static_sts");
        Assert.assertEquals("y", fields.get("ac"));
        Assert.assertEquals("u,t", fields.get("cp"));
        Assert.assertEquals("u", UserAgentTestAccess.officialUserAgentFields("", null, null).get("ac"));
        Assert.assertEquals("u", UserAgentTestAccess.officialUserAgentFields(null, null, null).get("ac"));
    }

    // The 1.x line is the SDK V1 entry, so the generation field must report sg=1
    // (it previously reported sg=2, which claims SDK V2).
    @Test
    public void officialFieldsReportSdkV1Generation() {
        Assert.assertEquals("1", UserAgentTestAccess.officialUserAgentFields().get("sg"));
        Assert.assertEquals("1", UserAgentTestAccess.officialUserAgentFields("n", "anonymous", null).get("sg"));
        Assert.assertTrue(UserAgentTestAccess.formatUserAgentFields(UserAgentTestAccess.officialUserAgentFields("y", "sts", "static_sts"))
                .contains("sg=1"));
    }

    @Test
    public void applyUserAgentPreservesRewritesAndFallsBack() throws Exception {
        Client client = new Client(new com.aliyun.teaopenapi.models.Config());
        Method apply = Client.class.getDeclaredMethod("applyUserAgent", Map.class, String.class,
                String.class, Boolean.class, String.class, String.class);
        apply.setAccessible(true);
        apply.invoke(client, null, "caller", "configured", Boolean.FALSE, "n", null);

        Map<String, String> plain = new HashMap<String, String>();
        apply.invoke(client, plain, "plain-client", "configured", Boolean.FALSE, "n", null);
        Assert.assertTrue(plain.get("user-agent").endsWith(" acuc/0.1 (plain-client)"));

        Map<String, String> withProvider = new HashMap<String, String>();
        withProvider.put("x-acs-credentials-provider", "cli_profile/static_ak");
        withProvider.put("User-Agent", "request-caller");
        apply.invoke(client, withProvider, "client", "configured", Boolean.FALSE, "n", "access_key");
        Assert.assertTrue(withProvider.get("user-agent").contains("cp=u,a"));
        Assert.assertTrue(withProvider.get("user-agent").contains("acuc/0.1 (request-caller)"));
        Assert.assertNull(withProvider.get("User-Agent"));

        Map<String, String> invalid = new HashMap<String, String>();
        invalid.put("uSeR-aGeNt", "bad\tcaller");
        apply.invoke(client, invalid, "client", "configured", Boolean.FALSE, "n", null);
        Assert.assertTrue(invalid.get("user-agent").contains("acuc/0.1 (configured)"));

        String built = com.aliyun.teautil.Common.getUserAgent(null) + " " + Client.ACUA_PREFIX + " (l=Java)";
        Map<String, String> rewritten = new HashMap<String, String>();
        rewritten.put("user-agent", built);
        apply.invoke(client, rewritten, built, "caller-raw", Boolean.FALSE, "n", null);
        Assert.assertTrue(rewritten.get("user-agent").endsWith("acua/0.5.0 %28l=Java%29)"));

        Map<String, String> disabledCaller = new HashMap<String, String>();
        disabledCaller.put("user-agent", "request-caller");
        apply.invoke(client, disabledCaller, "client", "configured", Boolean.TRUE, "n", null);
        Assert.assertEquals(com.aliyun.teautil.Common.getUserAgent("request-caller"), disabledCaller.get("user-agent"));

        Map<String, String> disabledClient = new HashMap<String, String>();
        apply.invoke(client, disabledClient, "client", "configured", Boolean.TRUE, "n", null);
        Assert.assertEquals("client", disabledClient.get("user-agent"));
    }
}
