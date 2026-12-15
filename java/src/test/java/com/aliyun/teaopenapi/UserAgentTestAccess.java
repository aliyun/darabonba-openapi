package com.aliyun.teaopenapi;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;

final class UserAgentTestAccess {
    private UserAgentTestAccess() {
    }

    static Map<String, String> officialUserAgentFields() {
        return invoke("officialUserAgentFields", new Class<?>[] {});
    }

    static String detectedAgents(Map<String, String> env) {
        return invoke("detectedAgents", new Class<?>[] {Map.class}, env);
    }

    static String credentialPath(String typeName, String providerName) {
        return invoke("credentialPath", new Class<?>[] {String.class, String.class}, typeName, providerName);
    }

    static String credentialPath(String typeName, String providerName, String credentialPathSnapshot) {
        return invoke("credentialPath", new Class<?>[] {String.class, String.class, String.class}, typeName, providerName, credentialPathSnapshot);
    }

    static String credentialPathFromSnapshot(Object credentialModel) {
        return invoke("credentialPathFromSnapshot", new Class<?>[] {Object.class}, credentialModel);
    }

    static Map<String, String> officialUserAgentFields(String asyncCall, String credentialType, String providerName) {
        return invoke("officialUserAgentFields", new Class<?>[] {String.class, String.class, String.class}, asyncCall, credentialType, providerName);
    }

    static Map<String, String> officialUserAgentFields(String asyncCall, String credentialType, String providerName, String credentialPathSnapshot) {
        return invoke("officialUserAgentFields", new Class<?>[] {String.class, String.class, String.class, String.class}, asyncCall, credentialType, providerName, credentialPathSnapshot);
    }

    static boolean isValidUserAgentText(String value) {
        return invoke("isValidUserAgentText", new Class<?>[] {String.class}, value);
    }

    static String formatUserAgentFields(Map<String, String> fields) {
        return invoke("formatUserAgentFields", new Class<?>[] {Map.class}, fields);
    }

    static String encodeUserAgentCaller(String value) {
        return invoke("encodeUserAgentCaller", new Class<?>[] {String.class}, value);
    }

    @SuppressWarnings("unchecked")
    private static <T> T invoke(String name, Class<?>[] parameterTypes, Object... args) {
        try {
            Method method = Client.class.getDeclaredMethod(name, parameterTypes);
            method.setAccessible(true);
            return (T) method.invoke(null, args);
        } catch (InvocationTargetException exception) {
            throw new AssertionError(exception.getCause());
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }
}
