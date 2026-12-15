package com.aliyun.teaopenapi;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import org.junit.Assert;
import org.junit.Test;

import com.aliyun.teaopenapi.models.Config;

public class UserAgentHelperBranchTest {

    private static Client directClient() throws Exception {
        Map<String, Object> values = new HashMap<String, Object>();
        values.put("accessKeyId", "ak");
        values.put("accessKeySecret", "secret");
        values.put("securityToken", "token");
        values.put("type", "sts");
        values.put("userAgent", "config.userAgent");
        Config config = Config.build(values);
        return new Client(config);
    }

    private static Method privateMethod(String name, Class<?>... types) throws Exception {
        Method method = Client.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method;
    }

    @Test
    public void credentialPathAcceptsOnlyRegisteredSourcesTypesAndActions() {
        for (String invalid : new String[]{"p", "p,,t", "p,t,", "x,foo,t", "c,t,r,a", "p,t;sg=1", "p,t\n"}) {
            Assert.assertEquals(invalid, "u,t", UserAgentTestAccess.credentialPath("sts", null, invalid));
        }
        for (String valid : new String[]{"c,t,r,t,r,t", "e,o,w,t", "c,o,oi", "x,a", "k,q,a", "p,v,b", "u,g,t"}) {
            Assert.assertEquals(valid, valid, UserAgentTestAccess.credentialPath("sts", null, valid));
        }
    }

    @Test
    public void testCredentialPathAndChainEdgeCodes() {
        Assert.assertEquals("u,d", UserAgentTestAccess.credentialPath("id_token", null));
        Assert.assertEquals("u", UserAgentTestAccess.credentialPath("unknown_xyz", null));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", "credentials_uri"));
        Assert.assertEquals("u,t", UserAgentTestAccess.credentialPath("sts", "external/uri"));
        Assert.assertEquals("u", UserAgentTestAccess.credentialPath("unknown_xyz", "static_ak"));
        Assert.assertEquals("u,d", UserAgentTestAccess.credentialPath("id_token", "static_ak"));
    }

    @Test
    public void testApplyUserAgentPrefersRequestLevelCaller() throws Exception {
        Client client = directClient();
        Map<String, String> headers = new HashMap<String, String>();
        headers.put("x-acs-credentials-provider", "cli_profile/static_ak");
        headers.put("user-agent", "caller/1.0");
        String clientValue = com.aliyun.teautil.Common.getUserAgent(null) + " acua/0.5.0 (ac=n;cp=u)";
        Method apply = privateMethod("applyUserAgent", Map.class, String.class, String.class, Boolean.class, String.class, String.class);
        apply.invoke(client, headers, clientValue, "config.userAgent", Boolean.FALSE, "n", "access_key");
        String wire = headers.get("user-agent");
        Assert.assertTrue(wire.contains("acuc/0.1 (caller/1.0)"));
        Assert.assertTrue(wire.contains("cp=u,a"));
    }

    @Test
    public void testApplyUserAgentDisableKeepsCallerVerbatim() throws Exception {
        Client client = directClient();
        Map<String, String> headers = new HashMap<String, String>();
        headers.put("user-agent", "caller/1.0");
        Method apply = privateMethod("applyUserAgent", Map.class, String.class, String.class, Boolean.class, String.class, String.class);
        apply.invoke(client, headers, "sdk-default", "config.userAgent", Boolean.TRUE, "n", null);
        Assert.assertEquals(com.aliyun.teautil.Common.getUserAgent("caller/1.0"), headers.get("user-agent"));
    }

    @Test
    public void testApplyUserAgentEncodesPlainClientValueAsCallerText() throws Exception {
        Client client = directClient();
        Map<String, String> headers = new HashMap<String, String>();
        headers.put("user-agent", "sdk-default");
        Method apply = privateMethod("applyUserAgent", Map.class, String.class, String.class, Boolean.class, String.class, String.class);
        apply.invoke(client, headers, "sdk-default", "config.userAgent", Boolean.FALSE, "n", null);
        Assert.assertTrue(headers.get("user-agent").endsWith(" acuc/0.1 (sdk-default)"));
    }
}
