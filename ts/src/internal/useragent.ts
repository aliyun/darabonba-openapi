import Credential from '@alicloud/credentials';
import * as $SPI from '@alicloud/gateway-spi';
import LegacyUtils from '../utils';

// Both src/internal and dist/internal resolve the package that owns this module.
function coreVersion(): string {
  try {
    const version = require('../../package.json').version;
    if (typeof version === 'string' && /^[0-9][0-9A-Za-z.+_-]{0,127}$/.test(version)) {
      return version;
    }
  } catch {
    // A repackaged client can omit its manifest.
  }
  return 'u';
}

const OPENAPI_CORE_VERSION = coreVersion();

// Official insights fields this SDK can confirm on its own. `d` carries the real
// OpenAPI core version without a leading "v". Dimensions the static helper
// cannot observe are reported with the unknown code "u". Callers cannot inject
// entries.
const ACUA_PREFIX = 'acua/0.5.0';
const ACUA_PHASE2_PREFIX = 'acua/1.0.0';
const ACUC_PREFIX = 'acuc/0.1';

const AGENT_RULES: [string, string][] = [
  ['AUGMENT_AGENT', 'a'], ['CLAUDECODE', 'b'], ['CLAUDE_CODE', 'b'],
  ['CURSOR_AGENT', 'c'], ['CODEX_SHELL', 'd'], ['CODEX_SANDBOX', 'd'],
  ['ANTIGRAVITY_AGENT', 'e'], ['AMP_CURRENT_THREAD_ID', 'f'],
  ['DSH_SHELL', 'h'], ['MAVIS_SESSION_TRANSFER_CLIENT', 'i'],
  ['GEMINI_CLI', 'j'], ['HERMES_AGENT', 'k'], ['CLINE_ACTIVE', 'l'],
  ['KIMI_AGENT_CLIENT_ID', 'm'], ['ALIBABA_CLOUD_OPEN_AGENT', 'n'],
  ['OPENCODE', 'o'], ['OPENCODE_CLIENT', 'o'], ['PI_CODING_AGENT', 'p'],
  ['QODER_AGENT', 'q'],
  ['QODER_CLI', 'r'], ['QODERCN_CLI', 'r'], ['QWENPAW_LOG_LEVEL', 's'],
  ['TRAE_BRAND_NAME', 't'], ['KIRO_SESSION_ID', 'v'],
  ['WORKBUDDY_APP_NAME', 'w'], ['COPILOT_CLI', 'x'],
  ['QWENWORK_BASE_URL', 'y'], ['QODERWORK_EXECUTION_ENV', 'y'],
  ['ZCODE_APP_VERSION', 'z'],
];

// Unicode White_Space used by the CLI. JavaScript trim also treats U+FEFF as
// whitespace and leaves U+0085 untouched.
const AGENT_NON_SPACE = /[^\u0009-\u000D\u0020\u0085\u00A0\u1680\u2000-\u200A\u2028\u2029\u202F\u205F\u3000]/;

function detectedAgents(): string {
  const codes: string[] = [];
  for (const [env, code] of AGENT_RULES) {
    if (!AGENT_NON_SPACE.test(process.env[env] || '')) {
      continue;
    }
    if (codes.indexOf(code) === -1) {
      codes.push(code);
    }
  }
  if (!codes.length) {
    return AGENT_NON_SPACE.test(process.env['AGENT'] || '') ? 'g' : 'u';
  }
  return codes.sort().join(',');
}

function credentialPath(typeName: string): string {
  const mapping: { [key: string]: string } = {
    'access_key': 'u,a',
    'sts': 'u,t',
    'bearer': 'u,b',
    'id_token': 'u,d',
    'ecs_ram_role': 'i,f,t',
    'instance': 'i,f,t',
    'instance_metadata': 'i,f,t',
    'ram_role_arn': 'u,r,t',
    'oidc_role_arn': 'u,w,t',
    'rsa_key_pair': 'u,q,a',
    'credentials_uri': 'h,t',
    'credential_uri': 'h,t',
    'cloud_sso': 'u,l,t',
    'oauth': 'u,v,t',
  };
  if (typeName === 'anonymous' || typeName === 'none') {
    return 'n';
  }
  return mapping[typeName] || 'u';
}

/**
 * Only the credential path reported with the same acquisition snapshot that
 * signs this request is trusted. Provider names - from a merged diagnostic
 * header or a legacy model - are never encoded, because reconstructing a chain
 * from them reports steps that did not happen (for example "e,r,t").
 */
function credentialPathWithSnapshot(typeName: string, providerName: string, snapshot?: string): string {
  if (typeName === 'anonymous' || typeName === 'none') {
    return 'n';
  }
  if (typeof snapshot === 'string' && CREDENTIAL_PATH_PATTERN.test(snapshot)) {
    return snapshot;
  }
  return credentialPath(typeName || '');
}

const CREDENTIAL_PATH_PATTERN = /^(?:[nu]|(?:[pecsxu],o|[pejsciokhxmu]),(?:(?:oi|[atbdyz])|(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))(?:,(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))*)(?![\s\S])/;

const USER_AGENT_FIELD_LITERALS = 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789._~:/+@-';

/** @internal */
export default class UserAgent {
  private static readonly USER_AGENT_CORE_VERSION = OPENAPI_CORE_VERSION;

  static copyAttributeMap(source: $SPI.AttributeMap): $SPI.AttributeMap {
    const sourceKey: any = source.key;
    const sourceAttributes: any = source.attributes;
    const copied = new $SPI.AttributeMap({});
    copied.key = sourceKey === undefined || sourceKey === null ? sourceKey : { ...sourceKey };
    copied.attributes = sourceAttributes === undefined || sourceAttributes === null
      ? sourceAttributes : { ...sourceAttributes };
    return copied;
  }

  static mergeAttributeMap(source: $SPI.AttributeMap, before: $SPI.AttributeMap, request: $SPI.AttributeMap): void {
    const keys = source.key || {};
    const beforeKeys = before.key || {};
    const requestKeys = request.key || {};
    for (const key of Object.keys(beforeKeys)) {
      if (key !== 'endpointSource' && !Object.prototype.hasOwnProperty.call(requestKeys, key)) {
        delete keys[key];
      }
    }
    for (const key of Object.keys(requestKeys)) {
      if (key !== 'endpointSource' &&
          (!Object.prototype.hasOwnProperty.call(beforeKeys, key) || requestKeys[key] !== beforeKeys[key])) {
        keys[key] = requestKeys[key];
      }
    }
    source.key = keys;
    if (source.attributes != null || request.attributes != null) {
      const attributes = source.attributes || {};
      const beforeAttributes = before.attributes || {};
      const requestAttributes = request.attributes || {};
      for (const key of Object.keys(beforeAttributes)) {
        if (!Object.prototype.hasOwnProperty.call(requestAttributes, key)) {
          delete attributes[key];
        }
      }
      for (const key of Object.keys(requestAttributes)) {
        if (!Object.prototype.hasOwnProperty.call(beforeAttributes, key) ||
            requestAttributes[key] !== beforeAttributes[key]) {
          attributes[key] = requestAttributes[key];
        }
      }
      source.attributes = attributes;
    }
  }

  private static officialUserAgentFields(asyncCall: string = 'u', credentialType?: string, providerName?: string,
    credentialPathValue?: string): { [key: string]: string } {
    return {
      l: `Node.js/${process.version}`,
      d: `openapi-core@${OPENAPI_CORE_VERSION}`,
      sg: '2',
      a: detectedAgents(),
      ac: asyncCall === 'a' ? 'y' : (asyncCall || 'u'),
      cp: credentialPathWithSnapshot(credentialType || '', providerName || '', credentialPathValue),
    };
  }

  /**
   * Build the User-Agent value written to the request header. When
   * disableSdkUserAgentInsights is true the legacy default prefix is kept and the caller
   * supplied userAgent is appended verbatim, without any new detection, parsing,
   * encoding or wrapping. Otherwise the SDK keeps its default prefix and, only when it
   * owns non-empty official fields, appends an the ACUA segment with
   * ascending ASCII keys, followed by an "acuc/0.1 (...)" caller segment when userAgent
   * is non-empty.
   */
  static getUserAgentValue(userAgent: string, disableSdkUserAgentInsights?: boolean,
    asyncCall: string = 'u', credentialType?: string, providerName?: string,
    credentialPathValue?: string): string {
    return UserAgent.buildUserAgent(userAgent, disableSdkUserAgentInsights, ACUA_PREFIX,
      UserAgent.officialUserAgentFields(asyncCall, credentialType, providerName, credentialPathValue));
  }

  private static getUserAgentValueWithMetadata(userAgent: string, disableSdkUserAgentInsights?: boolean,
    asyncCall: string = 'u', credentialType?: string, credentialPathValue?: string,
    endpointSource?: string, productVersion?: string): string {
    const officialFields = UserAgent.officialUserAgentFields(asyncCall, credentialType, undefined, credentialPathValue);
    officialFields.ep = endpointSource || 'u';
    if (productVersion) {
      officialFields.pv = productVersion;
    }
    return UserAgent.buildUserAgent(userAgent, disableSdkUserAgentInsights, ACUA_PHASE2_PREFIX, officialFields);
  }

  private static buildUserAgent(userAgent: string, disableSdkUserAgentInsights: boolean,
    prefix: string, officialFields: { [key: string]: string }): string {
    if (disableSdkUserAgentInsights) {
      return LegacyUtils.getUserAgent(userAgent);
    }
    let result = LegacyUtils.getUserAgent('');
    const fields = UserAgent.formatUserAgentFields(officialFields);
    if (fields) {
      result += ` ${prefix} (${fields})`;
    }
    if (userAgent && userAgent.length && UserAgent.isValidUserAgentText(userAgent)) {
      result += ` ${ACUC_PREFIX} (${UserAgent.encodeUserAgentCaller(userAgent)})`;
    }
    return result;
  }

  static applyUserAgent(headers: { [key: string]: string }, clientUserAgentValue: string,
    configuredUserAgent: string, disableSdkUserAgentInsights?: boolean, asyncCall: string = 'u',
    credential?: Credential | { type?: string; getType?: () => string }, authType?: string, credentialPathValue?: string,
    endpointSource?: string, productVersion?: string): void {
    if (!headers) {
      return;
    }
    // x-acs-credentials-provider is a caller-visible diagnostic header. It is
    // never read back: only the signing snapshot path selects cp.
    const providerName: string | undefined = undefined;
    // Anonymous requests must not reuse a snapshot path from another call; only
    // the authenticated path reported with this acquisition is trusted.
    const snapshotPath = authType === 'Anonymous' ? undefined : credentialPathValue;
    let caller: string | undefined;
    const userAgentKeys: string[] = [];
    for (const key of Object.keys(headers)) {
      if (key.toLowerCase() === 'user-agent') {
        userAgentKeys.push(key);
        const value = headers[key];
        if (value && value !== clientUserAgentValue) {
          caller = value;
        }
      }
    }
    const setUserAgent = (value: string): void => {
      if (userAgentKeys.length === 0) {
        headers['user-agent'] = value;
        return;
      }
      for (const key of userAgentKeys) {
        headers[key] = value;
      }
    };
    if (disableSdkUserAgentInsights) {
      setUserAgent(caller === undefined ? clientUserAgentValue : LegacyUtils.getUserAgent(caller));
      return;
    }
    const effective = caller !== undefined && UserAgent.isValidUserAgentText(caller) ? caller : configuredUserAgent;
    const credentialType = UserAgent.credentialTypeForAuthType(headers, authType, credential);
    if (endpointSource == null && productVersion == null) {
      setUserAgent(UserAgent.getUserAgentValue(effective, false, asyncCall,
        credentialType, providerName, snapshotPath));
      return;
    }
    setUserAgent(UserAgent.getUserAgentValueWithMetadata(effective, false, asyncCall,
      credentialType, snapshotPath, endpointSource, productVersion));
  }

  static credentialSnapshotType(credentialModel: any): string {
    return UserAgent.credentialTypeOf(credentialModel) || '';
  }

  static credentialModelPath(credentialModel: any): string {
    if (!credentialModel) {
      return '';
    }
    return credentialModel.credentialPath || '';
  }

  static async credentialSnapshot(credential: Credential, authType?: string): Promise<Credential> {
    if (!credential || authType === 'Anonymous') {
      return credential;
    }
    const model: any = await credential.getCredential();
    return <any>{
      type: model.type,
      credentialPath: model.credentialPath,
      getType: () => String(model.type || ''),
      getBearerToken: () => model.bearerToken,
      getAccessKeyId: async () => model.accessKeyId,
      getAccessKeySecret: async () => model.accessKeySecret,
      getSecurityToken: async () => model.securityToken,
      getCredential: async () => model,
    };
  }

  static applyUserAgentForAuthTypeWithSnapshot(headers: { [key: string]: string }, userAgent: string,
    disableSdkUserAgentInsights?: boolean, asyncCall: string = 'u', authType?: string,
    credentialType?: string, credentialPathValue?: string, endpointSource?: string, productVersion?: string): void {
    const legacy = disableSdkUserAgentInsights ? LegacyUtils.getUserAgent(userAgent) : '';
    UserAgent.applyUserAgent(headers, legacy, userAgent, disableSdkUserAgentInsights, asyncCall,
      { type: credentialType }, authType, credentialPathValue, endpointSource, productVersion);
  }

  /** Update only this SDK's phase2 endpoint field, leaving caller and other segments untouched. */
  static applyUserAgentEndpointSource(headers: { [key: string]: string }, endpointSource: string): void {
    if (!headers || ['p', 'l', 's', 'u'].indexOf(endpointSource) === -1) {
      return;
    }
    for (const key of Object.keys(headers)) {
      if (key.toLowerCase() === 'user-agent' && typeof headers[key] === 'string') {
        headers[key] = headers[key].replace(
          /(acua\/1\.0\.0 \((?:[^)]*?;)?)ep=[plsu](?=[;)])/, `$1ep=${endpointSource}`);
      }
    }
  }

  private static getUserAgentValueWithSnapshot(userAgent: string, disableSdkUserAgentInsights?: boolean,
    asyncCall: string = 'u', credentialType?: string, credentialPathValue?: string): string {
    return UserAgent.getUserAgentValue(userAgent, disableSdkUserAgentInsights, asyncCall, credentialType,
      undefined, credentialPathValue);
  }

  /**
   * Resolve the credential type reported as cp for the request auth type. An
   * anonymous request that carries no authentication material reports
   * "anonymous"; a caller injected token keeps its actual type.
   */
  private static credentialTypeForAuthType(headers: { [key: string]: string }, authType?: string,
    credential?: Credential | string | { type?: string; getType?: () => string }): string | undefined {
    if (authType !== 'Anonymous') {
      return UserAgent.credentialTypeOf(credential);
    }
    if (headers) {
      for (const key of Object.keys(headers)) {
        const value = headers[key];
        if (!value) {
          continue;
        }
        const lower = key.toLowerCase();
        if (lower === 'x-acs-zero-trust-idtoken') {
          return 'id_token';
        }
        if (lower === 'authorization' && value.toLowerCase().indexOf('bearer ') === 0) {
          return 'bearer';
        }
      }
    }
    return 'anonymous';
  }

  private static credentialTypeOf(credential?: Credential | string | { type?: string; getType?: () => string }): string | undefined {
    if (!credential) {
      return undefined;
    }
    if (typeof credential === 'string') {
      return credential;
    }
    const type = (credential as { type?: string }).type;
    if (type) {
      return type;
    }
    try {
      return (credential as Credential).getType();
    } catch (e) {
      return undefined;
    }
  }

  /**
   * Official keys whose values are comma separated lists; the commas are
   * structural and stay literal while each element is encoded as text.
   */
  private static readonly USER_AGENT_LIST_FIELDS = ['a', 'f', 'cp'];

  /**
   * Official keys whose values are single enum codes; unrepresentable text is
   * reported as the unknown code 'u'.
   */
  private static readonly USER_AGENT_ENUM_FIELDS = ['sg', 'cs', 'cm', 'ac', 'ep'];

  /**
   * Report whether text can be written into a User-Agent segment: it must not
   * contain Unicode control characters or unpaired surrogates.
   */
  private static isValidUserAgentText(value: string): boolean {
    for (const ch of value) {
      const code = ch.codePointAt(0) as number;
      if (code >= 0xD800 && code <= 0xDFFF) {
        return false;
      }
      if (code <= 0x1F || (code >= 0x7F && code <= 0x9F)) {
        return false;
      }
    }
    return true;
  }

  /**
   * Encode one official field by type. Returns null when the text cannot be
   * reported so the caller can apply the field convention.
   */
  private static encodeUserAgentOfficialValue(key: string, value: string): string | null {
    if (UserAgent.USER_AGENT_LIST_FIELDS.indexOf(key) !== -1) {
      const parts = value.split(',');
      if (!parts.every((part) => UserAgent.isValidUserAgentText(part))) {
        return null;
      }
      return parts.map((part) => UserAgent.encodeUserAgentFieldValue(part)).join(',');
    }
    if (!UserAgent.isValidUserAgentText(value)) {
      return null;
    }
    return UserAgent.encodeUserAgentFieldValue(value);
  }

  private static formatUserAgentFields(fields: { [key: string]: string }): string {
    const keys = Object.keys(fields)
      .filter((key) => key && fields[key])
      .sort();
    const pairs: string[] = [];
    for (const key of keys) {
      const encoded = UserAgent.encodeUserAgentOfficialValue(key, fields[key]);
      if (encoded === null) {
        if (UserAgent.USER_AGENT_ENUM_FIELDS.indexOf(key) !== -1) {
          pairs.push(`${key}=u`);
        }
        continue;
      }
      pairs.push(`${key}=${encoded}`);
    }
    return pairs.join(';');
  }

  private static encodeUserAgentCaller(value: string): string {
    let out = '';
    for (const ch of value) {
      if (ch === '%') {
        out += '%25';
      } else if (ch === '(') {
        out += '%28';
      } else if (ch === ')') {
        out += '%29';
      } else if (ch === '\\') {
        out += '%5C';
      } else if (ch >= ' ' && ch <= '~') {
        out += ch;
      } else {
        out += UserAgent.percentBytes(ch);
      }
    }
    return out;
  }

  private static encodeUserAgentFieldValue(value: string): string {
    let out = '';
    for (const byte of Buffer.from(value, 'utf8')) {
      const ch = String.fromCharCode(byte);
      out += USER_AGENT_FIELD_LITERALS.indexOf(ch) !== -1 ? ch : UserAgent.percentByte(byte);
    }
    return out;
  }

  private static percentBytes(value: string): string {
    let out = '';
    for (const byte of Buffer.from(value, 'utf8')) {
      out += UserAgent.percentByte(byte);
    }
    return out;
  }

  private static percentByte(byte: number): string {
    return '%' + byte.toString(16).toUpperCase().padStart(2, '0');
  }
}
