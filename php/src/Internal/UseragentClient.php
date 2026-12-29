<?php

namespace Darabonba\OpenApi\Internal;

use Darabonba\GatewaySpi\Models\AttributeMap;
use Darabonba\OpenApi\Utils;

/** @internal */
final class UseragentClient
{
  /** Fallback for source checkouts without a verifiable Composer release. */
  const OPENAPI_CORE_VERSION = 'u';

  /**
   * Copy request-scoped SPI state without sharing its key or attributes
   * containers. PHP arrays use copy-on-write; null remains distinct from [].
   */
  static public function copyAttributeMap($source)
  {
    $copy = new AttributeMap([]);
    $copy->key = is_null($source->key) ? null : $source->key;
    $copy->attributes = is_null($source->attributes) ? null : $source->attributes;
    return $copy;
  }

  /** Merge non-UA SPI changes while keeping endpointSource request-scoped. */
  static public function mergeAttributeMap($source, $before, $request)
  {
    if (!is_array($source->key)) {
      $source->key = [];
    }
    $beforeKey = is_array($before->key) ? $before->key : [];
    $requestKey = is_array($request->key) ? $request->key : [];
    foreach ($beforeKey as $key => $value) {
      if ($key !== 'endpointSource' && !array_key_exists($key, $requestKey)) {
        unset($source->key[$key]);
      }
    }
    foreach ($requestKey as $key => $value) {
      if ($key !== 'endpointSource' &&
          (!array_key_exists($key, $beforeKey) || $value !== $beforeKey[$key])) {
        $source->key[$key] = $value;
      }
    }
    if (!is_null($source->attributes) || !is_null($request->attributes)) {
      $source->attributes = is_null($source->attributes) ? [] : $source->attributes;
      $beforeAttributes = is_array($before->attributes) ? $before->attributes : [];
      $requestAttributes = is_array($request->attributes) ? $request->attributes : [];
      foreach ($beforeAttributes as $key => $value) {
        if (!array_key_exists($key, $requestAttributes)) {
          unset($source->attributes[$key]);
        }
      }
      foreach ($requestAttributes as $key => $value) {
        if (!array_key_exists($key, $beforeAttributes) || $value !== $beforeAttributes[$key]) {
          $source->attributes[$key] = $value;
        }
      }
    }
  }

  private static function releaseVersion($version)
  {
    if (!is_string($version)) {
      return null;
    }
    $version = preg_replace('/^v/', '', trim($version));
    if (strpos($version, '+no-version-set') !== false || substr($version, -4) === '-dev') {
      return null;
    }
    return preg_match('/^[0-9]+(?:\.[0-9]+)*(?:-[0-9a-zA-Z.-]+)?(?:\+[0-9a-zA-Z.-]+)?$/D', $version) ? $version : null;
  }

  private static function openApiCoreVersion()
  {
    if (class_exists('Composer\\InstalledVersions') &&
        \Composer\InstalledVersions::isInstalled('alibabacloud/openapi-core')) {
      $version = self::releaseVersion(\Composer\InstalledVersions::getPrettyVersion('alibabacloud/openapi-core'));
      if ($version !== null) {
        return $version;
      }
    }
    $installed = self::openApiCoreVersionFromInstalledJson();
    return $installed === null ? self::OPENAPI_CORE_VERSION : $installed;
  }

  /**
   * Reads the package version from composer/installed.json. Composer 2 wraps the
   * list in a "packages" key while Composer 1 stores the list at the top level.
   */
  private static function openApiCoreVersionFromInstalledJson()
  {
    $sourceDirectory = dirname(__DIR__);
    $candidates = [
      dirname(dirname(dirname($sourceDirectory))) . '/composer/installed.json',
      dirname($sourceDirectory) . '/vendor/composer/installed.json',
      getcwd() . '/vendor/composer/installed.json',
    ];
    foreach ($candidates as $file) {
      if (!is_file($file) || !is_readable($file)) {
        continue;
      }
      $data = json_decode(file_get_contents($file), true);
      if (!is_array($data)) {
        continue;
      }
      $version = self::openApiCoreVersionFromInstalledData($data);
      if ($version !== null) {
        return $version;
      }
    }
    return null;
  }

  /**
   * Extracts the release version of this package from decoded installed.json.
   */
  private static function openApiCoreVersionFromInstalledData($data)
  {
    $packages = isset($data['packages']) ? $data['packages'] : $data;
    if (!is_array($packages)) {
      return null;
    }
    foreach ($packages as $package) {
      if (!is_array($package) || !isset($package['name']) ||
          strtolower($package['name']) !== 'alibabacloud/openapi-core') {
        continue;
      }
      $version = isset($package['pretty_version']) ? $package['pretty_version'] :
        (isset($package['version']) ? $package['version'] : null);
      $release = self::releaseVersion($version);
      if ($release !== null) {
        return $release;
      }
    }
    return null;
  }

  /**
   * Official insights fields this SDK can confirm on its own.
   */
  const ACUA_PREFIX = 'acua/0.5.0';

  const ACUA_PHASE2_PREFIX = 'acua/1.0.0';

  const ACUC_PREFIX = 'acuc/0.1';

  private static $agentRules = [
    'AUGMENT_AGENT' => 'a', 'CLAUDECODE' => 'b', 'CLAUDE_CODE' => 'b',
    'CURSOR_AGENT' => 'c', 'CODEX_SHELL' => 'd', 'CODEX_SANDBOX' => 'd',
    'ANTIGRAVITY_AGENT' => 'e', 'AMP_CURRENT_THREAD_ID' => 'f',
    'DSH_SHELL' => 'h', 'MAVIS_SESSION_TRANSFER_CLIENT' => 'i',
    'GEMINI_CLI' => 'j', 'HERMES_AGENT' => 'k', 'CLINE_ACTIVE' => 'l',
    'KIMI_AGENT_CLIENT_ID' => 'm', 'ALIBABA_CLOUD_OPEN_AGENT' => 'n',
    'OPENCODE' => 'o', 'OPENCODE_CLIENT' => 'o', 'PI_CODING_AGENT' => 'p',
    'QODER_AGENT' => 'q',
    'QODER_CLI' => 'r', 'QODERCN_CLI' => 'r', 'QWENPAW_LOG_LEVEL' => 's',
    'TRAE_BRAND_NAME' => 't', 'KIRO_SESSION_ID' => 'v',
    'WORKBUDDY_APP_NAME' => 'w', 'COPILOT_CLI' => 'x',
    'QWENWORK_BASE_URL' => 'y', 'QODERWORK_EXECUTION_ENV' => 'y',
    'ZCODE_APP_VERSION' => 'z',
  ];

  private static function hasAgentValue($value)
  {
    // Unicode White_Space as used by the CLI. Invalid UTF-8 is also nonempty.
    return preg_match('/\A[\x{0009}-\x{000D}\x{0085}\p{Z}]*\z/u', (string) $value) !== 1;
  }

  private static function detectedAgents()
  {
    $codes = [];
    foreach (self::$agentRules as $env => $code) {
      if (!self::hasAgentValue(getenv($env))) {
        continue;
      }
      $codes[$code] = true;
    }
    if (count($codes) === 0) {
      return self::hasAgentValue(getenv('AGENT')) ? 'g' : 'u';
    }
    $list = array_keys($codes);
    sort($list, SORT_STRING);
    return implode(',', $list);
  }

  /**
   * Read the credential path reported with the acquisition snapshot that
   * produced the credential model. Older credential libraries and custom
   * providers do not expose it; cp then degrades to the actual auth type.
   */
  private static function credentialPathFromSnapshot($credentialModel)
  {
    if (!is_object($credentialModel)) {
      return null;
    }
    if (!isset($credentialModel->credentialPath)) {
      return null;
    }
    $path = $credentialModel->credentialPath;
    if (!is_string($path)) {
      return null;
    }
    return $path === '' ? null : $path;
  }

  private static function credentialPath($typeName, $providerName, $snapshotPath = null)
  {
    if ($typeName === 'anonymous' || $typeName === 'none') {
      return 'n';
    }
    if (is_string($snapshotPath) && preg_match('/\A(?:[nu]|(?:[pecsxu],o|[pejsciokhxmu]),(?:(?:oi|[atbdyz])|(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))(?:,(?:[fwrl],t|v,[tb]|q,a|g,(?:oi|[atbdyz])))*)\z/', $snapshotPath)) {
      return $snapshotPath;
    }
    // Only an acquisition snapshot path is trusted. Provider names - from a
    // merged diagnostic header or a legacy model - are never encoded, because
    // reconstructing a chain from them reports steps that did not happen.
    $mapping = [
      'access_key' => 'u,a', 'sts' => 'u,t', 'bearer' => 'u,b', 'id_token' => 'u,d',
      'ecs_ram_role' => 'i,f,t', 'instance' => 'i,f,t', 'instance_metadata' => 'i,f,t',
      'ram_role_arn' => 'u,r,t', 'oidc_role_arn' => 'u,w,t', 'rsa_key_pair' => 'u,q,a',
      'credentials_uri' => 'h,t', 'credential_uri' => 'h,t',
      'cloud_sso' => 'u,l,t', 'oauth' => 'u,v,t',
    ];
    if ($typeName === 'anonymous' || $typeName === 'none') {
      return 'n';
    }
    if ($typeName !== null && isset($mapping[$typeName])) {
      return $mapping[$typeName];
    }
    return 'u';
  }

  /**
   * The synchronous PHP client resolves the DSL sentinel to a sync entry.
   */
  static private function resolveAsyncCall($asyncCall)
  {
    if ($asyncCall === 'a') {
      return 'n';
    }
    return $asyncCall === null || $asyncCall === '' ? 'u' : $asyncCall;
  }

  private static function officialUserAgentFields($asyncCall = 'u', $credentialType = null, $providerName = null,
    $credentialPath = null)
  {
    return [
      'l' => 'PHP/' . PHP_VERSION,
      'd' => 'openapi-core@' . self::openApiCoreVersion(),
      'sg' => '2',
      'a' => self::detectedAgents(),
      'ac' => self::resolveAsyncCall($asyncCall),
      'cp' => self::credentialPath($credentialType, $providerName, $credentialPath),
    ];
  }

  /**
   * Build the User-Agent value written to the request header. When disableSdkUserAgentInsights
   * is true the legacy getUserAgent output (existing prefix plus the caller string) is returned
   * verbatim. Otherwise the SDK keeps its default prefix and, only when it owns non-empty
   * official fields, appends an "the ACUA segment" segment with ascending ASCII keys,
   * followed by an "acuc/0.1 (...)" caller segment when the caller string is not empty.
   *
   * @param string $userAgent
   * @param bool $disableSdkUserAgentInsights
   * @return string
   */
  static public function getUserAgentValue($userAgent, $disableSdkUserAgentInsights = null,
    $asyncCall = 'u', $credentialType = null, $providerName = null, $credentialPath = null,
    $endpointSource = null, $productVersion = null)
  {
    if ($disableSdkUserAgentInsights) {
      return Utils::getUserAgent($userAgent);
    }
    $officialFields = self::officialUserAgentFields($asyncCall, $credentialType, $providerName, $credentialPath);
    $prefix = self::ACUA_PREFIX;
    if ($endpointSource !== null || $productVersion !== null) {
      $officialFields['ep'] = in_array($endpointSource, ['p', 'l', 's', 'u'], true) ? $endpointSource : 'u';
      if (!empty($productVersion)) {
        $officialFields['pv'] = $productVersion;
      }
      $prefix = self::ACUA_PHASE2_PREFIX;
    }
    $result = Utils::getUserAgent(null);
    $fields = self::formatUserAgentFields($officialFields);
    if ($fields !== '') {
      $result .= ' ' . $prefix . ' (' . $fields . ')';
    }
    if (!empty($userAgent) && self::isValidUserAgentText($userAgent)) {
      $result .= ' ' . self::ACUC_PREFIX . ' (' . self::encodeUserAgentCaller($userAgent) . ')';
    }
    return $result;
  }

  /**
   * Resolve the credential type reported as cp for the request auth type.
   * An anonymous request that carries no authentication material reports
   * "anonymous"; a caller injected token keeps its actual type.
   */
  private static function credentialTypeForAuthType($headers, $authType, $credentialType)
  {
    if ($authType !== 'Anonymous') {
      return $credentialType;
    }
    if (is_array($headers)) {
      foreach ($headers as $key => $value) {
        if (!is_string($value) || $value === '') {
          continue;
        }
        $lower = strtolower($key);
        if ($lower === 'x-acs-zero-trust-idtoken') {
          return 'id_token';
        }
        if ($lower === 'authorization' && stripos($value, 'bearer ') === 0) {
          return 'bearer';
        }
      }
    }
    return 'anonymous';
  }

  static public function credentialSnapshotType($credentialModel)
  {
    if (is_object($credentialModel) && isset($credentialModel->type)) {
      return $credentialModel->type;
    }
    return '';
  }

  static public function credentialModelPath($credentialModel)
  {
    $path = self::credentialPathFromSnapshot($credentialModel);
    return $path === null ? '' : $path;
  }

  static public function credentialSnapshot($credential, $authType = null)
  {
    if ($credential === null || $authType === 'Anonymous') {
      return $credential;
    }
    if (!is_object($credential) || !method_exists($credential, 'getCredential')) {
      return $credential;
    }
    return new UserAgentSnapshotCredential($credential->getCredential());
  }

  static public function applyUserAgentForAuthTypeWithSnapshot(&$headers, $userAgent,
    $disableSdkUserAgentInsights, $asyncCall, $authType, $credentialType = null, $credentialPath = null,
    $endpointSource = null, $productVersion = null)
  {
    $legacy = $disableSdkUserAgentInsights ? Utils::getUserAgent($userAgent) : null;
    self::applyUserAgent($headers, $legacy, $userAgent, $disableSdkUserAgentInsights, $asyncCall,
      self::credentialTypeForAuthType($headers, $authType, $credentialType),
      $authType === 'Anonymous' ? null : $credentialPath, $endpointSource, $productVersion);
  }

  static public function applyUserAgentEndpointSource(&$headers, $endpointSource)
  {
    if (!is_array($headers) || !in_array($endpointSource, ['p', 'l', 's', 'u'], true)) {
      return;
    }
    foreach ($headers as $key => $value) {
      if (is_string($value) && strtolower($key) === 'user-agent') {
        $headers[$key] = preg_replace('/(acua\/1\.0\.0 \((?:[^)]*?;)?)ep=[plsu](?=[;)])/',
          '${1}ep=' . $endpointSource, $value, 1);
      }
    }
  }

  private static function getUserAgentValueWithSnapshot($userAgent, $disableSdkUserAgentInsights,
    $asyncCall, $credentialType = null, $credentialPath = null)
  {
    return self::getUserAgentValue($userAgent, $disableSdkUserAgentInsights, $asyncCall, $credentialType, null,
      $credentialPath);
  }

  private static function applyUserAgent(&$headers, $clientUserAgentValue, $configuredUserAgent,
    $disableSdkUserAgentInsights, $asyncCall, $credentialType = null, $credentialPath = null,
    $endpointSource = null, $productVersion = null)
  {
    if ($headers === null) {
      return;
    }
    if ($credentialType === 'anonymous' || $credentialType === 'none') {
      // Anonymous requests must not reuse a snapshot path from another call.
      $credentialPath = null;
    }
    // x-acs-credentials-provider is a caller-visible diagnostic header. It is
    // never read back into cp: provider names do not describe the path that
    // actually produced the signing material.
    $providerName = null;
    $caller = null;
    foreach (array_keys($headers) as $key) {
      if (strtolower($key) === 'user-agent') {
        $value = $headers[$key];
        if (!empty($value) && $value !== $clientUserAgentValue) {
          $caller = $value;
        }
        unset($headers[$key]);
      }
    }
    if ($disableSdkUserAgentInsights) {
      $headers['user-agent'] = $caller === null ? $clientUserAgentValue : Utils::getUserAgent($caller);
      return;
    }
    $effective = $caller !== null && self::isValidUserAgentText($caller) ? $caller : $configuredUserAgent;
    $headers['user-agent'] = self::getUserAgentValue($effective, false, $asyncCall, $credentialType, $providerName,
      $credentialPath, $endpointSource, $productVersion);
  }

  /**
   * Official keys whose values are comma separated lists; the commas are
   * structural and stay literal while each element is encoded as text.
   */
  private static $userAgentListFields = array('a' => true, 'f' => true, 'cp' => true);

  /**
   * Official keys whose values are single enum codes; unrepresentable text is
   * reported as the unknown code "u".
   */
  private static $userAgentEnumFields = array('sg' => true, 'cs' => true, 'cm' => true, 'ac' => true, 'ep' => true);

  /**
   * Report whether text can be written into a User-Agent segment: it must be
   * valid UTF-8 and must not contain Unicode control characters.
   *
   * @param string $value
   * @return bool
   */
  private static function isValidUserAgentText($value)
  {
    $matched = preg_match('/[\x{0000}-\x{001F}\x{007F}-\x{009F}]/u', (string)$value);
    return $matched === 0;
  }

  /**
   * Encode one official field by type. Returns array($encoded, $ok); $ok is false
   * when the text cannot be reported so the caller can apply the field convention.
   *
   * @param string $key
   * @param string $value
   * @return array
   */
  private static function encodeUserAgentOfficialValue($key, $value)
  {
    if (isset(self::$userAgentListFields[$key])) {
      $parts = explode(',', $value);
      foreach ($parts as $part) {
        if (!self::isValidUserAgentText($part)) {
          return array('', false);
        }
      }
      $encoded = array();
      foreach ($parts as $part) {
        $encoded[] = self::encodeUserAgentFieldValue($part);
      }
      return array(implode(',', $encoded), true);
    }
    if (!self::isValidUserAgentText($value)) {
      return array('', false);
    }
    return array(self::encodeUserAgentFieldValue($value), true);
  }

  /**
   * Escape caller text for acuc: only % ( ) backslash are escaped, other printable
   * ASCII stays literal, everything else is percent-encoded per UTF-8 byte once from
   * the original characters.
   *
   * @param string $value
   * @return string
   */
  private static function encodeUserAgentCaller($value)
  {
    $chars = preg_split('//u', $value, -1, PREG_SPLIT_NO_EMPTY);
    if ($chars === false) {
      $chars = str_split($value);
    }
    $result = '';
    foreach ($chars as $char) {
      switch ($char) {
        case '%':
          $result .= '%25';
          break;
        case '(':
          $result .= '%28';
          break;
        case ')':
          $result .= '%29';
          break;
        case '\\':
          $result .= '%5C';
          break;
        default:
          $code = ord($char[0]);
          if (strlen($char) === 1 && $code >= 0x20 && $code <= 0x7e) {
            $result .= $char;
          } else {
            foreach (str_split($char) as $byte) {
              $result .= sprintf('%%%02X', ord($byte));
            }
          }
      }
    }
    return $result;
  }

  /**
   * Format official fields with ascending ASCII keys. Empty keys or values are
   * skipped so no empty block is written.
   *
   * @param array $fields
   * @return string
   */
  private static function formatUserAgentFields($fields)
  {
    $keys = [];
    foreach ($fields as $key => $value) {
      if ($key !== '' && $value !== null && $value !== '') {
        $keys[] = (string)$key;
      }
    }
    sort($keys, SORT_STRING);
    $pairs = [];
    foreach ($keys as $key) {
      list($encoded, $ok) = self::encodeUserAgentOfficialValue($key, $fields[$key]);
      if (!$ok) {
        if (isset(self::$userAgentEnumFields[$key])) {
          $encoded = 'u';
        } else {
          continue;
        }
      }
      $pairs[] = $key . '=' . $encoded;
    }
    return implode(';', $pairs);
  }

  /**
   * Escape an official field value: ASCII letters, digits and ._~:/+@- stay
   * literal, every other UTF-8 byte becomes uppercase %HH.
   *
   * @param string $value
   * @return string
   */
  private static function encodeUserAgentFieldValue($value)
  {
    $value = (string)$value;
    $result = '';
    $length = strlen($value);
    for ($i = 0; $i < $length; $i++) {
      $byte = $value[$i];
      $code = ord($byte);
      $alnum = ($code >= 0x61 && $code <= 0x7a) || ($code >= 0x41 && $code <= 0x5a) ||
        ($code >= 0x30 && $code <= 0x39);
      if ($alnum || strpos('._~:/+@-', $byte) !== false) {
        $result .= $byte;
      } else {
        $result .= sprintf('%%%02X', $code);
      }
    }
    return $result;
  }
}
