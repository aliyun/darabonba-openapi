using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.Linq;
using System.Reflection;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using AlibabaCloud.GatewaySpi.Models;
using Aliyun.Credentials;
using Aliyun.Credentials.Models;
using Aliyun.Credentials.Provider;
using CredentialClient = Aliyun.Credentials.Client;

namespace AlibabaCloud.OpenApiClient.Internal
{
    internal static class UseragentClient
    {
        internal static readonly string OpenApiCoreVersion = ReadCoreVersion();

        private static string ReadCoreVersion()
        {
            var attribute = (AssemblyInformationalVersionAttribute)Attribute.GetCustomAttribute(
                typeof(UseragentClient).Assembly, typeof(AssemblyInformationalVersionAttribute));
            return attribute == null || String.IsNullOrEmpty(attribute.InformationalVersion)
                ? "u" : attribute.InformationalVersion;
        }

        private static readonly object AttributeMapLock = new object();

        internal static AttributeMap CopyAttributeMap(AttributeMap source)
        {
            lock (AttributeMapLock)
            {
                return new AttributeMap
                {
                    Key = source.Key == null ? null : new Dictionary<string, string>(source.Key),
                    Attributes = source.Attributes == null ? null : new Dictionary<string, object>(source.Attributes)
                };
            }
        }

        internal static void MergeAttributeMap(AttributeMap source, AttributeMap before, AttributeMap request)
        {
            lock (AttributeMapLock)
            {
                source.Key = source.Key ?? new Dictionary<string, string>();
                var beforeKeys = before.Key ?? new Dictionary<string, string>();
                var requestKeys = request.Key ?? new Dictionary<string, string>();
                foreach (var key in beforeKeys.Keys)
                {
                    if (key != "endpointSource" && !requestKeys.ContainsKey(key))
                    {
                        source.Key.Remove(key);
                    }
                }
                foreach (var pair in requestKeys)
                {
                    string beforeValue;
                    if (pair.Key != "endpointSource" &&
                        (!beforeKeys.TryGetValue(pair.Key, out beforeValue) || pair.Value != beforeValue))
                    {
                        source.Key[pair.Key] = pair.Value;
                    }
                }
                if (source.Attributes != null || request.Attributes != null)
                {
                    source.Attributes = source.Attributes ?? new Dictionary<string, object>();
                    var beforeAttributes = before.Attributes ?? new Dictionary<string, object>();
                    var requestAttributes = request.Attributes ?? new Dictionary<string, object>();
                    foreach (var key in beforeAttributes.Keys)
                    {
                        if (!requestAttributes.ContainsKey(key))
                        {
                            source.Attributes.Remove(key);
                        }
                    }
                    foreach (var pair in requestAttributes)
                    {
                        object beforeValue;
                        if (!beforeAttributes.TryGetValue(pair.Key, out beforeValue) || !object.Equals(pair.Value, beforeValue))
                        {
                            source.Attributes[pair.Key] = pair.Value;
                        }
                    }
                }
            }
        }

        internal const string UserAgentAcuaPrefix = "acua/0.5.0";

        internal const string UserAgentAcuaPhase2Prefix = "acua/1.0.0";

        internal const string UserAgentAcucPrefix = "acuc/0.1";

        private static readonly string[][] UserAgentAgentRules = new string[][]
        {
            new string[] { "AUGMENT_AGENT", "a" },
            new string[] { "CLAUDECODE", "b" },
            new string[] { "CLAUDE_CODE", "b" },
            new string[] { "CURSOR_AGENT", "c" },
            new string[] { "CODEX_SHELL", "d" },
            new string[] { "CODEX_SANDBOX", "d" },
            new string[] { "ANTIGRAVITY_AGENT", "e" },
            new string[] { "AMP_CURRENT_THREAD_ID", "f" },
            new string[] { "DSH_SHELL", "h" },
            new string[] { "MAVIS_SESSION_TRANSFER_CLIENT", "i" },
            new string[] { "GEMINI_CLI", "j" },
            new string[] { "HERMES_AGENT", "k" },
            new string[] { "CLINE_ACTIVE", "l" },
            new string[] { "KIMI_AGENT_CLIENT_ID", "m" },
            new string[] { "ALIBABA_CLOUD_OPEN_AGENT", "n" },
            new string[] { "OPENCODE", "o" },
            new string[] { "OPENCODE_CLIENT", "o" },
            new string[] { "PI_CODING_AGENT", "p" },
            new string[] { "QODER_AGENT", "q" },
            new string[] { "QODER_CLI", "r" },
            new string[] { "QODERCN_CLI", "r" },
            new string[] { "QWENPAW_LOG_LEVEL", "s" },
            new string[] { "TRAE_BRAND_NAME", "t" },
            new string[] { "KIRO_SESSION_ID", "v" },
            new string[] { "WORKBUDDY_APP_NAME", "w" },
            new string[] { "COPILOT_CLI", "x" },
            new string[] { "QWENWORK_BASE_URL", "y" },
            new string[] { "QODERWORK_EXECUTION_ENV", "y" },
            new string[] { "ZCODE_APP_VERSION", "z" },
        };

        internal static string DetectedUserAgentAgents()
        {
            return DetectedUserAgentAgents(Environment.GetEnvironmentVariable);
        }

        internal static string DetectedUserAgentAgents(Func<string, string> getEnvironmentVariable)
        {
            var codes = new List<string>();
            foreach (var rule in UserAgentAgentRules)
            {
                if (string.IsNullOrWhiteSpace(getEnvironmentVariable(rule[0])))
                {
                    continue;
                }
                if (!codes.Contains(rule[1]))
                {
                    codes.Add(rule[1]);
                }
            }
            if (codes.Count == 0)
            {
                return string.IsNullOrWhiteSpace(getEnvironmentVariable("AGENT")) ? "u" : "g";
            }
            codes.Sort(StringComparer.Ordinal);
            return string.Join(",", codes);
        }

        /// <summary>
        /// Resolve the credential type reported as cp for the request auth type.
        /// An anonymous request that carries no authentication material reports
        /// "anonymous"; a caller injected token keeps its actual type.
        /// </summary>
        internal static string CredentialTypeForAuthType(IDictionary<string, string> headers, string authType, string credentialType)
        {
            if (authType != "Anonymous")
            {
                return credentialType;
            }
            if (headers != null)
            {
                foreach (var entry in headers)
                {
                    if (string.IsNullOrEmpty(entry.Value))
                    {
                        continue;
                    }
                    var key = (entry.Key ?? "").ToLowerInvariant();
                    if (key == "x-acs-zero-trust-idtoken")
                    {
                        return "id_token";
                    }
                    if (key == "authorization" && entry.Value.StartsWith("bearer ", StringComparison.OrdinalIgnoreCase))
                    {
                        return "bearer";
                    }
                }
            }
            return "anonymous";
        }

        /// <summary>
        /// Prefer the acquisition path reported by the same credential snapshot that
        /// signs this request. An empty or missing snapshot path degrades to the
        /// actual auth type; provider names are never encoded into cp.
        /// </summary>
        internal static string CredentialPathOf(object credentialModel)
        {
            if (credentialModel == null)
            {
                return null;
            }
            var credentialClient = credentialModel as CredentialClient;
            if (credentialClient != null)
            {
                // A frozen client handed back by CredentialSnapshot serves the
                // model acquired once for this request; reading it adds no call.
                credentialModel = credentialClient.GetCredential();
            }
            if (credentialModel == null)
            {
                return null;
            }
            var property = credentialModel.GetType().GetProperty("CredentialPath");
            return property == null ? null : property.GetValue(credentialModel) as string;
        }

        private static readonly System.Text.RegularExpressions.Regex CredentialPathPattern =
            new System.Text.RegularExpressions.Regex(@"\A(?:[nu]|(?:[pecsxu],o|[pejsciokhxmu]),(?:(?:oi|[atbdyz])|(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))(?:,(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))*)\z");

        internal static string UserAgentCredentialPathWithSnapshot(string typeName, string providerName, string credentialPath)
        {
            if (typeName == "anonymous" || typeName == "none")
            {
                return "n";
            }
            if (credentialPath != null && CredentialPathPattern.IsMatch(credentialPath))
            {
                return credentialPath;
            }
            return UserAgentCredentialPath(typeName ?? "", providerName ?? "");
        }

        internal static string UserAgentCredentialPath(string typeName, string providerName)
        {
            // Only an acquisition snapshot path is trusted. Provider names - from
            // a merged diagnostic header or a legacy model - are never encoded,
            // because a reconstructed chain reports steps that did not happen.
            switch (typeName)
            {
                case "access_key": return "u,a";
                case "sts": return "u,t";
                case "bearer": return "u,b";
                case "id_token": return "u,d";
                case "ecs_ram_role":
                case "instance":
                case "instance_metadata": return "i,f,t";
                case "ram_role_arn": return "u,r,t";
                case "oidc_role_arn": return "u,w,t";
                case "rsa_key_pair": return "u,q,a";
                case "credentials_uri":
                case "credential_uri": return "h,t";
                case "cloud_sso": return "u,l,t";
                case "oauth": return "u,v,t";
                case "anonymous":
                case "none": return "n";
            }
            return "u";
        }

        internal static IDictionary<string, string> OfficialUserAgentFields(string asyncCall, string credentialType, string providerName)
        {
            return OfficialUserAgentFields(asyncCall, credentialType, providerName, null);
        }

        /// <summary>
        /// Resolve the DSL sentinel "a" from the entry the caller actually
        /// invoked. Async members compile to a state machine whose declaring
        /// type carries the source method name ("&lt;CallApiAsync&gt;d__12").
        /// </summary>
        private static string ResolveAsyncCall(string asyncCall)
        {
            if (asyncCall != "a")
            {
                return string.IsNullOrEmpty(asyncCall) ? "u" : asyncCall;
            }
            var trace = new StackTrace(1, false);
            for (var i = 0; i < trace.FrameCount; i++)
            {
                var frame = trace.GetFrame(i);
                if (frame == null)
                {
                    continue;
                }
                var method = frame.GetMethod();
                if (method == null)
                {
                    continue;
                }
                var type = method.DeclaringType;
                if (type == typeof(UseragentClient))
                {
                    continue;
                }
                var name = method.Name;
                if (name == "MoveNext" && type != null)
                {
                    var typeName = type.Name;
                    var open = typeName.IndexOf('<');
                    var close = typeName.IndexOf('>');
                    if (open >= 0 && close > open)
                    {
                        name = typeName.Substring(open + 1, close - open - 1);
                    }
                }
                return name.EndsWith("Async", StringComparison.Ordinal) ? "y" : "n";
            }
            return "n";
        }

        internal static IDictionary<string, string> OfficialUserAgentFields(string asyncCall, string credentialType,
            string providerName, string credentialPath)
        {
            return new Dictionary<string, string>
            {
                { "l", "C#/" + Environment.Version.ToString() },
                { "d", "openapi-core@" + OpenApiCoreVersion },
                { "sg", "2" },
                { "a", DetectedUserAgentAgents() },
                { "ac", ResolveAsyncCall(asyncCall) },
                { "cp", UserAgentCredentialPathWithSnapshot(credentialType ?? "", providerName ?? "", credentialPath) },
            };
        }

        internal static IDictionary<string, string> UserAgentOfficialFields
        {
            get { return OfficialUserAgentFields("u", null, null); }
        }

        /// <summary>
        /// Official keys whose values are comma separated lists; the commas are
        /// structural and stay literal while each element is encoded as text.
        /// </summary>
        private static readonly HashSet<string> UserAgentListFields =
            new HashSet<string> { "a", "f", "cp" };

        /// <summary>
        /// Official keys whose values are single enum codes; unrepresentable text
        /// is reported as the unknown code "u".
        /// </summary>
        private static readonly HashSet<string> UserAgentEnumFields =
            new HashSet<string> { "sg", "cs", "cm", "ac" };

        internal static string GetUserAgentValue(string userAgent, bool? disableSdkUserAgentInsights)
        {
            return GetUserAgentValue(userAgent, disableSdkUserAgentInsights, "u", null, null);
        }

        internal static string GetUserAgentValue(string userAgent, bool? disableSdkUserAgentInsights,
            string asyncCall, string credentialType, string providerName)
        {
            return GetUserAgentValue(userAgent, disableSdkUserAgentInsights, asyncCall, credentialType, providerName, null);
        }

        internal static string GetUserAgentValue(string userAgent, bool? disableSdkUserAgentInsights,
            string asyncCall, string credentialType, string providerName, string credentialPath)
        {
            return BuildUserAgent(userAgent, disableSdkUserAgentInsights, UserAgentAcuaPrefix,
                OfficialUserAgentFields(asyncCall, credentialType, providerName, credentialPath));
        }

        internal static string GetUserAgentValueWithMetadata(string userAgent, bool? disableSdkUserAgentInsights,
            string asyncCall, string credentialType, string credentialPath, string endpointSource, string productVersion)
        {
            var officialFields = OfficialUserAgentFields(asyncCall, credentialType, null, credentialPath);
            officialFields["ep"] = endpointSource == "p" || endpointSource == "l" || endpointSource == "s" || endpointSource == "u"
                ? endpointSource : "u";
            if (!string.IsNullOrEmpty(productVersion))
            {
                officialFields["pv"] = productVersion;
            }
            return BuildUserAgent(userAgent, disableSdkUserAgentInsights, UserAgentAcuaPhase2Prefix, officialFields);
        }

        private static string BuildUserAgent(string userAgent, bool? disableSdkUserAgentInsights,
            string prefix, IDictionary<string, string> officialFields)
        {
            if (disableSdkUserAgentInsights == true)
            {
                return Utils.GetUserAgent(userAgent);
            }
            var result = Utils.GetDefaultUserAgent();
            var fields = FormatUserAgentFields(officialFields);
            if (!string.IsNullOrEmpty(fields))
            {
                result += " " + prefix + " (" + fields + ")";
            }
            if (!string.IsNullOrEmpty(userAgent) && IsValidUserAgentText(userAgent))
            {
                result += " " + UserAgentAcucPrefix + " (" + EncodeUserAgentCaller(userAgent) + ")";
            }
            return result;
        }

        internal static string CredentialSnapshotType(object credential)
        {
            if (credential == null)
            {
                return "";
            }
            var credentialModel = credential as CredentialModel;
            if (credentialModel != null)
            {
                return credentialModel.Type ?? "";
            }
            var credentialClient = credential as CredentialClient;
            if (credentialClient != null)
            {
                var acquired = credentialClient.GetCredential();
                return acquired == null || acquired.Type == null ? "" : acquired.Type;
            }
            return "";
        }

        internal static string CredentialModelPath(object credentialModel)
        {
            return CredentialPathOf(credentialModel) ?? "";
        }

        internal static CredentialClient CredentialSnapshot(CredentialClient credential, string authType)
        {
            CredentialModel ignored;
            return CredentialSnapshot(credential, authType, out ignored);
        }

        internal static Task<CredentialClient> CredentialSnapshotAsync(CredentialClient credential, string authType)
        {
            return Task.FromResult(CredentialSnapshot(credential, authType));
        }

        internal static CredentialClient CredentialSnapshot(CredentialClient credential, string authType, out CredentialModel credentialModel)
        {
            credentialModel = null;
            if (credential == null || authType == "Anonymous")
            {
                return credential;
            }
            credentialModel = credential.GetCredential();
            return new CredentialClient(new FrozenUserAgentCredentialProvider(credentialModel));
        }

        private sealed class FrozenUserAgentCredentialProvider : IAlibabaCloudCredentialsProvider
        {
            private readonly CredentialModel _model;

            public FrozenUserAgentCredentialProvider(CredentialModel model)
            {
                _model = model;
            }

            public CredentialModel GetCredentials()
            {
                return _model;
            }

            public Task<CredentialModel> GetCredentialsAsync()
            {
                return Task.FromResult(_model);
            }

            public string GetProviderName()
            {
                return _model == null ? null : _model.ProviderName;
            }
        }

        internal static void ApplyUserAgentForAuthTypeWithSnapshot(IDictionary<string, string> headers,
            string userAgent, bool? disableSdkUserAgentInsights, string asyncCall, string authType,
            string credentialType, string credentialPath)
        {
            ApplyUserAgent(headers, disableSdkUserAgentInsights == true ? Utils.GetUserAgent(userAgent) : null, userAgent,
                disableSdkUserAgentInsights, asyncCall, CredentialTypeForAuthType(headers, authType, credentialType),
                credentialPath);
        }

        internal static void ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(IDictionary<string, string> headers,
            string userAgent, bool? disableSdkUserAgentInsights, string asyncCall, string authType,
            string credentialType, string credentialPath, string endpointSource, string productVersion)
        {
            ApplyUserAgent(headers, disableSdkUserAgentInsights == true ? Utils.GetUserAgent(userAgent) : null, userAgent,
                disableSdkUserAgentInsights, asyncCall, CredentialTypeForAuthType(headers, authType, credentialType),
                credentialPath, endpointSource, productVersion);
        }

        private static readonly Regex UserAgentEndpointSourceRegex = new Regex(
            "(acua/1\\.0\\.0 \\((?:[^)]*?;)?)ep=[plsu]([;)])", RegexOptions.Compiled | RegexOptions.CultureInvariant);

        internal static void ApplyUserAgentEndpointSource(IDictionary<string, string> headers, string endpointSource)
        {
            if (headers == null || (endpointSource != "p" && endpointSource != "l" && endpointSource != "s" && endpointSource != "u"))
            {
                return;
            }
            foreach (var key in new List<string>(headers.Keys))
            {
                if (key.ToLowerInvariant() == "user-agent" && headers[key] != null)
                {
                    headers[key] = UserAgentEndpointSourceRegex.Replace(headers[key], "$1ep=" + endpointSource + "$2");
                }
            }
        }

        internal static string GetUserAgentValueWithSnapshot(string userAgent, bool? disableSdkUserAgentInsights,
            string asyncCall, string credentialType, string credentialPath)
        {
            return GetUserAgentValue(userAgent, disableSdkUserAgentInsights, asyncCall, credentialType, null,
                credentialPath);
        }

        /// <summary>
        /// Rewrite the request User-Agent so the official block reflects the credential
        /// actually in use, matching the other languages' applyUserAgent entry.
        /// </summary>
        internal static void ApplyUserAgent(IDictionary<string, string> headers, string clientUserAgentValue,
            string configuredUserAgent, bool? disableSdkUserAgentInsights, string asyncCall, string credentialType)
        {
            ApplyUserAgent(headers, clientUserAgentValue, configuredUserAgent, disableSdkUserAgentInsights,
                asyncCall, credentialType, null);
        }

        internal static void ApplyUserAgent(IDictionary<string, string> headers, string clientUserAgentValue,
            string configuredUserAgent, bool? disableSdkUserAgentInsights, string asyncCall, string credentialType,
            string credentialPath)
        {
            ApplyUserAgent(headers, clientUserAgentValue, configuredUserAgent, disableSdkUserAgentInsights,
                asyncCall, credentialType, credentialPath, null, null);
        }

        private static void ApplyUserAgent(IDictionary<string, string> headers, string clientUserAgentValue,
            string configuredUserAgent, bool? disableSdkUserAgentInsights, string asyncCall, string credentialType,
            string credentialPath, string endpointSource, string productVersion)
        {
            if (headers == null)
            {
                return;
            }
            if (credentialType == "anonymous" || credentialType == "none")
            {
                // Anonymous requests must not reuse a snapshot path from another call.
                credentialPath = null;
            }
            // x-acs-credentials-provider is a caller-visible diagnostic header. It
            // is never read back into cp: provider names do not describe the path
            // that actually produced the signing material.
            string providerName = null;
            string caller = null;
            var userAgentKeys = new List<string>();
            var headerKeys = new List<string>(headers.Keys);
            foreach (var key in headerKeys)
            {
                if (key.ToLowerInvariant() == "user-agent")
                {
                    var value = headers[key];
                    if (!string.IsNullOrEmpty(value) && value != clientUserAgentValue)
                    {
                        caller = value;
                    }
                    userAgentKeys.Add(key);
                }
            }
            foreach (var key in userAgentKeys)
            {
                headers.Remove(key);
            }
            if (disableSdkUserAgentInsights == true)
            {
                headers["user-agent"] = caller == null ? clientUserAgentValue : Utils.GetUserAgent(caller);
                return;
            }
            var effective = caller != null && IsValidUserAgentText(caller) ? caller : configuredUserAgent;
            headers["user-agent"] = endpointSource == null && productVersion == null
                ? GetUserAgentValue(effective, false, asyncCall, credentialType, providerName, credentialPath)
                : GetUserAgentValueWithMetadata(effective, false, asyncCall, credentialType, credentialPath,
                    endpointSource, productVersion);
        }

        /// <summary>
        /// Report whether text can be written into a User-Agent segment: it must
        /// not contain Unicode control characters or unpaired surrogates.
        /// </summary>
        internal static bool IsValidUserAgentText(string value)
        {
            for (var i = 0; i < value.Length; i++)
            {
                if (char.IsHighSurrogate(value[i]))
                {
                    if (i + 1 >= value.Length || !char.IsLowSurrogate(value[i + 1]))
                    {
                        return false;
                    }
                    i++;
                    continue;
                }
                if (char.IsLowSurrogate(value[i]))
                {
                    return false;
                }
                if (char.GetUnicodeCategory(value[i]) == UnicodeCategory.Control)
                {
                    return false;
                }
            }
            return true;
        }

        /// <summary>
        /// Encode one official field by type. Returns null when the text cannot be
        /// reported so the caller can apply the field convention.
        /// </summary>
        private static string EncodeUserAgentOfficialValue(string key, string value)
        {
            if (UserAgentListFields.Contains(key))
            {
                var parts = value.Split(',');
                foreach (var part in parts)
                {
                    if (!IsValidUserAgentText(part))
                    {
                        return null;
                    }
                }
                return string.Join(",", parts.Select(EncodeUserAgentFieldValue));
            }
            if (!IsValidUserAgentText(value))
            {
                return null;
            }
            return EncodeUserAgentFieldValue(value);
        }

        internal static string FormatUserAgentFields(IDictionary<string, string> fields)
        {
            var keys = new List<string>(fields.Keys);
            keys.Sort(StringComparer.Ordinal);
            var pairs = new List<string>();
            foreach (var key in keys)
            {
                var value = fields[key];
                if (string.IsNullOrEmpty(key) || string.IsNullOrEmpty(value))
                {
                    continue;
                }
                var encoded = EncodeUserAgentOfficialValue(key, value);
                if (encoded == null)
                {
                    if (UserAgentEnumFields.Contains(key))
                    {
                        pairs.Add(key + "=u");
                    }
                    continue;
                }
                pairs.Add(key + "=" + encoded);
            }
            return string.Join(";", pairs);
        }

        internal static string EncodeUserAgentCaller(string value)
        {
            if (value == null)
            {
                return "";
            }
            var sb = new StringBuilder();
            for (var i = 0; i < value.Length; i++)
            {
                var codePoint = (int)value[i];
                if (char.IsHighSurrogate(value[i]) && i + 1 < value.Length && char.IsLowSurrogate(value[i + 1]))
                {
                    codePoint = char.ConvertToUtf32(value[i], value[i + 1]);
                    i++;
                }
                else if (char.IsSurrogate(value[i]))
                {
                    codePoint = 0xFFFD;
                }
                if (codePoint == '%')
                {
                    sb.Append("%25");
                }
                else if (codePoint == '(')
                {
                    sb.Append("%28");
                }
                else if (codePoint == ')')
                {
                    sb.Append("%29");
                }
                else if (codePoint == '\\')
                {
                    sb.Append("%5C");
                }
                else if (codePoint >= 0x20 && codePoint <= 0x7E)
                {
                    sb.Append((char)codePoint);
                }
                else
                {
                    AppendPercentBytes(sb, char.ConvertFromUtf32(codePoint));
                }
            }
            return sb.ToString();
        }

        private static string EncodeUserAgentFieldValue(string value)
        {
            var sb = new StringBuilder();
            var bytes = Encoding.UTF8.GetBytes(value);
            foreach (var b in bytes)
            {
                var code = b;
                if (IsUserAgentFieldLiteral(code))
                {
                    sb.Append((char)code);
                }
                else
                {
                    sb.Append('%').Append(code.ToString("X2", CultureInfo.InvariantCulture));
                }
            }
            return sb.ToString();
        }

        private static bool IsUserAgentFieldLiteral(int code)
        {
            if (code >= 'a' && code <= 'z') return true;
            if (code >= 'A' && code <= 'Z') return true;
            if (code >= '0' && code <= '9') return true;
            return "._~:/+@-".IndexOf((char)code) >= 0;
        }

        private static void AppendPercentBytes(StringBuilder sb, string text)
        {
            var bytes = Encoding.UTF8.GetBytes(text);
            foreach (var b in bytes)
            {
                sb.Append('%').Append(((int)b).ToString("X2", CultureInfo.InvariantCulture));
            }
        }
    }
}
