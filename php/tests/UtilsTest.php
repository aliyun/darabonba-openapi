<?php

namespace Darabonba\OpenApi\Tests;

use Darabonba\OpenApi\Utils;
use Darabonba\OpenApi\Internal\UseragentClient;
use Darabonba\OpenApi\Sm3;
use Darabonba\OpenApi\Models\Config;
use AlibabaCloud\Dara\Request;
use AlibabaCloud\Dara\Util\BytesUtil;
use PHPUnit\Framework\TestCase;

/**
 * @internal
 */
class UtilsTest extends TestCase
{
    private function invokeUserAgentHelper($name)
    {
        return $this->invokeUserAgentMethod($name, array_slice(func_get_args(), 1));
    }

    private function invokeUserAgentMethod($name, array $arguments)
    {
        $method = new \ReflectionMethod(UseragentClient::class, $name);
        $method->setAccessible(true);
        return $method->invokeArgs(null, $arguments);
    }

    /**
     * Test getEndpoint function
     */
    public function testGetEndpoint()
    {
        // Test internal endpoint
        $endpoint = Utils::getEndpoint('ecs.aliyuncs.com', false, 'internal');
        $this->assertEquals('ecs-internal.aliyuncs.com', $endpoint);

        // Test accelerate endpoint
        $endpoint = Utils::getEndpoint('oss.aliyuncs.com', true, 'accelerate');
        $this->assertEquals('oss-accelerate.aliyuncs.com', $endpoint);

        // Test normal endpoint
        $endpoint = Utils::getEndpoint('ecs.aliyuncs.com', false, 'public');
        $this->assertEquals('ecs.aliyuncs.com', $endpoint);

        // Test accelerate without flag
        $endpoint = Utils::getEndpoint('oss.aliyuncs.com', false, 'accelerate');
        $this->assertEquals('oss.aliyuncs.com', $endpoint);
    }

    /**
     * Test getThrottlingTimeLeft function
     */
    public function testGetThrottlingTimeLeft()
    {
        // Test with retry-after header
        $headers = array(
            'x-acs-retry-after' => '5'
        );
        $timeLeft = Utils::getThrottlingTimeLeft($headers);
        $this->assertEquals(5, $timeLeft);

        // Guzzle response headers are arrays
        $headers = array(
            'x-acs-retry-after' => array('5')
        );
        $timeLeft = Utils::getThrottlingTimeLeft($headers);
        $this->assertEquals(5, $timeLeft);

        // Test with empty headers
        $headers = array();
        $timeLeft = Utils::getThrottlingTimeLeft($headers);
        $this->assertNull($timeLeft);

        // Zero / empty / negative are not usable backoff values
        $headers = array('x-acs-retry-after' => '0');
        $timeLeft = Utils::getThrottlingTimeLeft($headers);
        $this->assertNull($timeLeft);

        $headers = array('x-acs-retry-after' => '');
        $timeLeft = Utils::getThrottlingTimeLeft($headers);
        $this->assertNull($timeLeft);

        $headers = array('x-acs-retry-after' => '-1');
        $timeLeft = Utils::getThrottlingTimeLeft($headers);
        $this->assertNull($timeLeft);

        // Test with invalid value
        $headers = array('x-acs-retry-after' => 'Invalid');
        $timeLeft = Utils::getThrottlingTimeLeft($headers);
        $this->assertNull($timeLeft);
    }

    /**
     * Test hash function
     */
    public function testHash()
    {
        // Test SHA256
        $data = 'test message';
        $bytes = BytesUtil::from($data);
        $result = Utils::hash($bytes, 'ACS3-HMAC-SHA256');

        $this->checkInternalType('string', $result);
        $this->assertEquals(32, strlen($result)); // SHA256 produces 32 bytes

        // Test SM3
        $result = Utils::hash($bytes, 'ACS3-HMAC-SM3');
        $this->checkInternalType('string', $result);
        $this->assertEquals(32, strlen($result)); // SM3 produces 32 bytes

        // Test default case
        $result = Utils::hash($bytes, 'UNKNOWN');
        $this->checkInternalType('array', $result);
        $this->assertEmpty($result);
    }

    /**
     * Test getNonce function
     */
    public function testGetNonce()
    {
        $nonce1 = Utils::getNonce();
        $nonce2 = Utils::getNonce();

        $this->checkInternalType('string', $nonce1);
        $this->checkInternalType('string', $nonce2);
        $this->assertEquals(32, strlen($nonce1));
        $this->assertEquals(32, strlen($nonce2));
        $this->assertNotEquals($nonce1, $nonce2); // Should be unique
    }

    /**
     * Test getTimestamp function
     */
    public function testGetTimestamp()
    {
        $timestamp = Utils::getTimestamp();

        $this->checkInternalType('string', $timestamp);
        // Format: 2023-12-26T10:30:00Z
        $this->checkRegExp('/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z$/', $timestamp);
    }

    /**
     * Test getDateUTCString function
     */
    public function testGetDateUTCString()
    {
        $dateString = Utils::getDateUTCString();

        $this->checkInternalType('string', $dateString);
        // Format: Mon, 26 Dec 2023 10:30:00 GMT
        $this->checkRegExp('/^\w{3}, \d{2} \w{3} \d{4} \d{2}:\d{2}:\d{2} \w+$/', $dateString);
    }

    /**
     * Test getROASignature function
     */
    public function testGetROASignature()
    {
        $stringToSign = "GET\n\n\n\nTue, 26 Dec 2023 10:30:00 GMT\n/test";
        $secret = "test-secret";

        $signature = Utils::getROASignature($stringToSign, $secret);

        $this->checkInternalType('string', $signature);
        $this->assertNotEmpty($signature);
    }

    /**
     * Test getRPCSignature function
     */
    public function testGetRPCSignature()
    {
        $signedParams = array(
            'Action' => 'DescribeInstances',
            'Version' => '2014-05-26',
            'Timestamp' => '2023-12-26T10:30:00Z'
        );
        $method = 'GET';
        $secret = 'test-secret';

        $signature = Utils::getRPCSignature($signedParams, $method, $secret);

        $this->checkInternalType('string', $signature);
        $this->assertNotEmpty($signature);
    }

    /**
     * Test toForm function
     */
    public function testToForm()
    {
        $filter = array(
            'key1' => 'value1',
            'key2' => 'value2',
            'nested' => array('key3' => 'value3')
        );

        $result = Utils::toForm($filter);

        $this->checkInternalType('string', $result);
        $this->checkStringContains('key1=value1', $result);
        $this->checkStringContains('key2=value2', $result);

        // Test with null
        $result = Utils::toForm(null);
        $this->assertEquals('', $result);
    }

    /**
     * Test query function
     */
    public function testQuery()
    {
        $filter = array(
            'key1' => 'value1',
            'key2' => 'value2',
            '_private' => 'ignore',
            'nested' => array('key3' => 'value3')
        );

        $result = Utils::query($filter);

        $this->checkInternalType('array', $result);
        $this->assertArrayHasKey('key1', $result);
        $this->assertArrayHasKey('key2', $result);
        $this->assertArrayNotHasKey('_private', $result);

        // Test with null
        $result = Utils::query(null);
        $this->checkInternalType('array', $result);
        $this->assertEmpty($result);
    }

    /**
     * Test arrayToStringWithSpecifiedStyle function
     */
    public function testArrayToStringWithSpecifiedStyle()
    {
        $array = array('a', 'b', 'c');

        // Test simple style (comma-separated)
        $result = Utils::arrayToStringWithSpecifiedStyle($array, 'prefix', 'simple');
        $this->assertEquals('a,b,c', $result);

        // Test spaceDelimited style
        $result = Utils::arrayToStringWithSpecifiedStyle($array, 'prefix', 'spaceDelimited');
        $this->assertEquals('a b c', $result);

        // Test pipeDelimited style
        $result = Utils::arrayToStringWithSpecifiedStyle($array, 'prefix', 'pipeDelimited');
        $this->assertEquals('a|b|c', $result);

        // Test json style
        $result = Utils::arrayToStringWithSpecifiedStyle($array, 'prefix', 'json');
        $this->checkStringContains('a', $result);
        $this->checkStringContains('b', $result);

        // Test with null
        $result = Utils::arrayToStringWithSpecifiedStyle(null, 'prefix', 'simple');
        $this->assertEquals('', $result);
    }

    /**
     * Test parseToMap function
     */
    public function testParseToMap()
    {
        $input = array(
            'key1' => 'value1',
            'key2' => array('nested' => 'value2')
        );

        $result = Utils::parseToMap($input);

        $this->checkInternalType('array', $result);
        $this->assertEquals('value1', $result['key1']);
        $this->checkInternalType('array', $result['key2']);

        // Test with null
        $result = Utils::parseToMap(null);
        $this->checkInternalType('array', $result);
        // parseToMap(null) returns array() from parse function
        $this->assertTrue(is_array($result));
    }

    /**
     * Test getUserAgent function
     */
    public function testGetUserAgent()
    {
        // Test with custom user agent
        $userAgent = Utils::getUserAgent('MyApp/1.0');

        $this->checkInternalType('string', $userAgent);
        $this->checkStringContains('AlibabaCloud', $userAgent);
        $this->checkStringContains('PHP/', $userAgent);
        $this->checkStringContains('MyApp/1.0', $userAgent);

        // Test with empty user agent
        $userAgent = Utils::getUserAgent('');
        $this->checkStringContains('AlibabaCloud', $userAgent);
        $this->assertFalse(strpos($userAgent, 'MyApp') !== false);
    }

    /**
     * Test toArray function
     */
    public function testToArray()
    {
        $input = array(
            'key1' => 'value1',
            'key2' => array('nested' => 'value2')
        );

        $result = Utils::toArray($input);

        $this->checkInternalType('array', $result);
        $this->assertEquals($input, $result);

        // Test with non-array
        $result = Utils::toArray('string');
        $this->assertEquals('string', $result);
    }

    /**
     * Test stringifyMapValue function
     */
    public function testStringifyMapValue()
    {
        $map = array(
            'int' => 123,
            'bool' => true,
            'null' => null,
            'string' => 'test'
        );

        $result = Utils::stringifyMapValue($map);

        $this->checkInternalType('array', $result);
        $this->assertEquals('123', $result['int']);
        $this->assertEquals('true', $result['bool']);
        $this->assertEquals('', $result['null']);
        $this->assertEquals('test', $result['string']);

        // Test with null
        $result = Utils::stringifyMapValue(null);
        $this->checkInternalType('array', $result);
        $this->assertEmpty($result);
    }

    /**
     * Test getEndpointRules function
     */
    public function testGetEndpointRules()
    {
        // Test regional endpoint
        $result = Utils::getEndpointRules('ecs', 'cn-hangzhou', 'regional', '');
        $this->assertEquals('ecs.cn-hangzhou.aliyuncs.com', $result);

        // Test non-regional endpoint
        $result = Utils::getEndpointRules('oss', '', 'public', '');
        $this->assertEquals('oss.aliyuncs.com', $result);

        // Test with vpc network
        $result = Utils::getEndpointRules('ecs', 'cn-beijing', 'regional', 'vpc');
        $this->assertEquals('ecs-vpc.cn-beijing.aliyuncs.com', $result);

        // Test with internal network
        $result = Utils::getEndpointRules('rds', 'cn-shanghai', 'regional', 'internal');
        $this->assertEquals('rds-internal.cn-shanghai.aliyuncs.com', $result);

        // Test with public network (should be ignored)
        $result = Utils::getEndpointRules('ecs', 'cn-hangzhou', 'regional', 'public');
        $this->assertEquals('ecs.cn-hangzhou.aliyuncs.com', $result);
    }

    /**
     * Test getEndpointRules with missing regionId
     */
    public function testGetEndpointRulesThrowsException()
    {
        try {
            Utils::getEndpointRules('ecs', '', 'regional', '');
            $this->fail('Expected RuntimeException was not thrown');
        } catch (\RuntimeException $e) {
            $this->checkStringContains('RegionId is empty', $e->getMessage());
        }
    }

    /**
     * Test getProductEndpoint function
     */
    public function testGetProductEndpoint()
    {
        // Test with provided endpoint
        $result = Utils::getProductEndpoint('ecs', 'cn-hangzhou', 'regional', '', null, array(), 'custom.endpoint.com');
        $this->assertEquals('custom.endpoint.com', $result);

        // Test with endpoint map
        $endpointMap = array('cn-hangzhou' => 'map.endpoint.com');
        $result = Utils::getProductEndpoint('ecs', 'cn-hangzhou', 'regional', '', null, $endpointMap, null);
        $this->assertEquals('map.endpoint.com', $result);

        // Test fallback to getEndpointRules
        $result = Utils::getProductEndpoint('ecs', 'cn-hangzhou', 'regional', '', null, array(), null);
        $this->assertEquals('ecs.cn-hangzhou.aliyuncs.com', $result);
    }

    /**
     * Test sign function
     */
    public function testSign()
    {
        $secret = 'test-secret';
        $str = 'test-string';

        // Test HMAC-SHA256
        $result = Utils::sign($secret, $str, 'ACS3-HMAC-SHA256');
        $this->checkInternalType('string', $result);
        $this->assertEquals(32, strlen($result));

        // Test HMAC-SM3
        $result = Utils::sign($secret, $str, 'ACS3-HMAC-SM3');
        $this->checkInternalType('string', $result);
    }

    /**
     * Test getStringToSign function
     */
    public function testGetStringToSign()
    {
        $request = new Request();
        $request->method = 'GET';
        $request->pathname = '/test';
        $request->query = array('key' => 'value');
        $request->headers = array(
            'accept' => 'application/json',
            'content-type' => 'application/json',
            'date' => 'Tue, 26 Dec 2023 10:30:00 GMT',
            'x-acs-custom' => 'custom-value'
        );

        $result = Utils::getStringToSign($request);

        $this->checkInternalType('string', $result);
        $this->checkStringContains('GET', $result);
        $this->checkStringContains('/test', $result);
        $this->checkStringContains('x-acs-custom', $result);
    }

    /**
     * Test getAuthorization function
     */
    public function testGetAuthorization()
    {
        $request = new Request();
        $request->method = 'GET';
        $request->pathname = '/test';
        $request->query = array('key' => 'value');
        $request->headers = array(
            'host' => 'test.aliyuncs.com',
            'content-type' => 'application/json',
            'x-acs-custom' => 'custom-value'
        );

        $result = Utils::getAuthorization(
            $request,
            'ACS3-HMAC-SHA256',
            'payload-hash',
            'test-ak',
            'test-sk'
        );

        $this->checkInternalType('string', $result);
        $this->checkStringContains('ACS3-HMAC-SHA256', $result);
        $this->checkStringContains('Credential=test-ak', $result);
        $this->checkStringContains('SignedHeaders=', $result);
        $this->checkStringContains('Signature=', $result);
    }

    /**
     * Test Sm3 class
     */
    public function testSm3()
    {
        $sm3 = new Sm3();

        // Test known value
        $result = $sm3->sign('abc');
        $this->assertEquals('66c7f0f462eeedd9d1f2d46bdc10e4e24167c4875cf2f7a2297da02b8f4ba8e0', $result);

        // Test another value
        $result = $sm3->sign('test');
        $this->checkInternalType('string', $result);
        $this->assertEquals(64, strlen($result)); // Hex string of 32 bytes
    }

    /**
     * Helper method for string contains assertion (cross-version compatibility)
     */
    private function checkStringContains($needle, $haystack, $message = '')
    {
        if (method_exists($this, 'assertStringContainsString')) {
            $this->assertStringContainsString($needle, $haystack, $message);
        } else {
            // Fallback for older PHPUnit
            $this->assertContains($needle, $haystack, $message);
        }
    }

    /**
     * Helper method for PHP 5.5 compatibility
     * assertInternalType was deprecated in PHPUnit 8
     */
    private function checkInternalType($type, $value, $message = '')
    {
        if (method_exists($this, 'assertIsString') && $type === 'string') {
            $this->assertIsString($value, $message);
        } elseif (method_exists($this, 'assertIsArray') && $type === 'array') {
            $this->assertIsArray($value, $message);
        } elseif (method_exists($this, 'assertIsInt') && $type === 'int') {
            $this->assertIsInt($value, $message);
        } else {
            // Fallback for older PHPUnit - use parent method or assertTrue
            if (method_exists('PHPUnit_Framework_Assert', 'assertInternalType')) {
                parent::assertInternalType($type, $value, $message);
            } else {
                $typeMap = array(
                    'string' => 'is_string',
                    'array' => 'is_array',
                    'int' => 'is_int',
                    'integer' => 'is_int',
                    'bool' => 'is_bool',
                    'boolean' => 'is_bool'
                );
                if (isset($typeMap[$type])) {
                    $this->assertTrue(call_user_func($typeMap[$type], $value), $message);
                }
            }
        }
    }

    /**
     * Helper method for PHP 5.5 compatibility
     * assertRegExp was deprecated in PHPUnit 9
     */
    private function checkRegExp($pattern, $string, $message = '')
    {
        if (method_exists($this, 'assertMatchesRegularExpression')) {
            $this->assertMatchesRegularExpression($pattern, $string, $message);
        } else {
            // Fallback for older PHPUnit - use assertTrue with preg_match
            $this->assertTrue((bool) preg_match($pattern, $string), $message);
        }
    }

    public function testMapToFlatStyle()
    {
        // Test null
        $this->assertNull(Utils::mapToFlatStyle(null));

        // Test primitive values
        $this->assertEquals('test', Utils::mapToFlatStyle('test'));
        $this->assertEquals(123, Utils::mapToFlatStyle(123));
        $this->assertEquals(true, Utils::mapToFlatStyle(true));

        // Test plain array (associative array)
        $plainMap = [
            'key1' => 'value1',
            'key2' => 'value2'
        ];
        $flatMap = Utils::mapToFlatStyle($plainMap);
        $this->assertEquals('value1', $flatMap['#4#key1']);
        $this->assertEquals('value2', $flatMap['#4#key2']);

        // Test nested array
        $nestedMap = [
            'outerKey' => [
                'innerKey' => 'innerValue'
            ]
        ];
        $flatNestedMap = Utils::mapToFlatStyle($nestedMap);
        $this->assertEquals('innerValue', $flatNestedMap['#8#outerKey']['#8#innerKey']);

        // Test indexed array (list)
        $arr = ['item1', 'item2'];
        $flatArr = Utils::mapToFlatStyle($arr);
        $this->assertEquals('item1', $flatArr[0]);
        $this->assertEquals('item2', $flatArr[1]);

        // Test indexed array with associative array elements
        $arrWithDict = [
            ['key' => 'value']
        ];
        $flatArrWithDict = Utils::mapToFlatStyle($arrWithDict);
        $this->assertEquals('value', $flatArrWithDict[0]['#3#key']);

        // Test with nested structures
        $complexMap = [
            'name' => 'testName',
            'tags' => [
                'tagKey' => 'tagValue'
            ]
        ];
        $flatComplexMap = Utils::mapToFlatStyle($complexMap);
        $this->assertEquals('testName', $flatComplexMap['#4#name']);
        $this->assertEquals('tagValue', $flatComplexMap['#4#tags']['#6#tagKey']);
    }

    /**
     * Shared acceptance vectors for the User-Agent value builder.
     */
    public function testGetUserAgentValue()
    {
        $default = Utils::getUserAgent(null);
        $block = ' ' . UseragentClient::ACUA_PREFIX . ' (' . $this->invokeUserAgentHelper('formatUserAgentFields', $this->invokeUserAgentHelper('officialUserAgentFields')) . ')';
        $insights = $default . $block;

        // The default path keeps the prefix and appends the official block with the
        // real core version (no leading v) in the d field.
        $this->checkStringContains('d=openapi-core@' . UseragentClient::OPENAPI_CORE_VERSION, $insights);
        $this->assertTrue(strpos($insights, 'openapi-core@v') === false);
        $this->assertEquals($insights, UseragentClient::getUserAgentValue('', null));
        $this->assertEquals($insights, UseragentClient::getUserAgentValue(null, false));

        // Caller content is escaped inside the acuc segment only.
        $this->assertEquals(
            $insights . ' acuc/0.1 (team/blue %28test%29;a=d)',
            UseragentClient::getUserAgentValue('team/blue (test);a=d', null)
        );
        $this->assertEquals(
            $insights . ' acuc/0.1 (example)',
            UseragentClient::getUserAgentValue('example', false)
        );

        // Percent, backslash, consecutive spaces and plus handling.
        $cases = [
            '100%' => '100%25',
            'a\\b' => 'a%5Cb',
            'two  spaces' => 'two  spaces',
            'a+b/c=d' => 'a+b/c=d',
            'CLI/3 (a(b)c)\\' => 'CLI/3 %28a%28b%29c%29%5C',
            '计划/1' => '%E8%AE%A1%E5%88%92/1',
        ];
        foreach ($cases as $raw => $escaped) {
            $this->assertEquals($insights . ' acuc/0.1 (' . $escaped . ')',
                UseragentClient::getUserAgentValue($raw, null), $raw);
        }

        // Encoding happens once from the original characters.
        $this->assertEquals($insights . ' acuc/0.1 (a%2528b%2529)',
            UseragentClient::getUserAgentValue('a%28b%29', null));

        // Disabled insights returns the legacy getUserAgent output verbatim.
        $this->assertEquals(Utils::getUserAgent('example'), UseragentClient::getUserAgentValue('example', true));
        $this->assertEquals($default, UseragentClient::getUserAgentValue('', true));

        // Disabled insights keeps the full caller string once, after the legacy prefix.
        $sample = 'CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)';
        $this->assertEquals($default . ' ' . $sample, UseragentClient::getUserAgentValue($sample, true));
        $this->assertSame(1, substr_count(UseragentClient::getUserAgentValue($sample, true), 'acua/1.0.0'));
    }

    public function testUserAgentPhase2Metadata()
    {
        $legacy = UseragentClient::getUserAgentValue('caller', false, 'n', 'anonymous');
        $this->assertTrue(strpos($legacy, ' acua/0.5.0 (') !== false);
        $this->assertFalse(strpos($legacy, ';ep='));
        $this->assertFalse(strpos($legacy, ';pv='));

        $value = UseragentClient::getUserAgentValue('caller', false, 'n', 'anonymous', null, null, 'l', '1.2.3');
        $this->assertTrue(strpos($value, ' acua/1.0.0 (') !== false);
        $this->assertTrue(strpos($value, ';cp=n;') !== false);
        $this->assertTrue(strpos($value, ';ep=l;') !== false);
        $this->assertTrue(strpos($value, ';pv=1.2.3;') !== false);
        $this->assertTrue(strpos($value, ' acuc/0.1 (caller)') !== false);

        $unknown = UseragentClient::getUserAgentValue('', false, 'n', 'anonymous', null, null, 'invalid', 'u');
        $this->assertTrue(strpos($unknown, ';ep=u;') !== false);
        $this->assertTrue(strpos($unknown, ';pv=u;') !== false);

        $withoutVersion = UseragentClient::getUserAgentValue('', false, 'n', 'anonymous', null, null, 'p');
        $this->assertTrue(strpos($withoutVersion, ' acua/1.0.0 (') !== false);
        $this->assertTrue(strpos($withoutVersion, ';ep=p;') !== false);
        $this->assertFalse(strpos($withoutVersion, ';pv='));

        $disabled = UseragentClient::getUserAgentValue('caller', true, 'n', 'anonymous', null, null, 'p', 'n');
        $this->assertSame(Utils::getUserAgent('caller'), $disabled);

        $headers = ['User-Agent' => 'request-caller'];
        UseragentClient::applyUserAgentForAuthTypeWithSnapshot(
            $headers, 'configured', false, 'n', 'Anonymous', null, null, 's', '2.3.4'
        );
        $this->assertTrue(strpos($headers['user-agent'], ' acua/1.0.0 (') !== false);
        $this->assertTrue(strpos($headers['user-agent'], ';cp=n;') !== false);
        $this->assertTrue(strpos($headers['user-agent'], ';ep=s;') !== false);
        $this->assertTrue(strpos($headers['user-agent'], ';pv=2.3.4;') !== false);
        $this->assertTrue(strpos($headers['user-agent'], ' acuc/0.1 (request-caller)') !== false);

        $headers = ['User-Agent' => 'request-caller'];
        UseragentClient::applyUserAgentForAuthTypeWithSnapshot(
            $headers, 'configured', true, 'n', 'Anonymous', null, null, 's', '2.3.4'
        );
        $this->assertSame(Utils::getUserAgent('request-caller'), $headers['user-agent']);
    }

    private static $agentEnvKeys = [
        'AUGMENT_AGENT', 'CLAUDECODE', 'CLAUDE_CODE', 'CURSOR_AGENT', 'CODEX_SHELL',
        'CODEX_SANDBOX', 'ANTIGRAVITY_AGENT', 'AMP_CURRENT_THREAD_ID', 'DSH_SHELL',
        'MAVIS_SESSION_TRANSFER_CLIENT', 'GEMINI_CLI', 'HERMES_AGENT', 'CLINE_ACTIVE',
        'KIMI_AGENT_CLIENT_ID', 'ALIBABA_CLOUD_OPEN_AGENT', 'OPENCODE', 'OPENCODE_CLIENT',
        'PI_CODING_AGENT', 'QODER_AGENT', 'QODER_CLI',
        'QODERCN_CLI', 'QWENPAW_LOG_LEVEL', 'TRAE_BRAND_NAME', 'KIRO_SESSION_ID',
        'WORKBUDDY_APP_NAME', 'COPILOT_CLI', 'QWENWORK_BASE_URL', 'QODERWORK_EXECUTION_ENV',
        'ZCODE_APP_VERSION', 'AGENT',
    ];

    public function testUserAgentAgentRulesSharedVectors()
    {
        $saved = [];
        foreach (self::$agentEnvKeys as $key) {
            $saved[$key] = getenv($key);
            putenv($key);
        }
        try {
            $vectors = [
                [[], 'u'],
                [['QWENWORK_BASE_URL' => '   ', 'AGENT' => '  '], 'u'],
                [['COPILOT_CLI' => "\xE3\x80\x80", 'AGENT' => "\xC2\x85"], 'u'],
                [['COPILOT_CLI' => "\xEF\xBB\xBF"], 'x'],
                [['AGENT' => 'my-agent'], 'g'],
                [['QODER_AGENT' => '1', 'CURSOR_AGENT' => '1'], 'c,q'],
                [['CODEX_SHELL' => '1', 'CODEX_SANDBOX' => '1'], 'd'],
                [['QODER_CLI' => '1', 'AGENT' => 'my-agent'], 'r'],
                [['ALIBABA_CLOUD_OPEN_AGENT' => '0'], 'n'],
                [['ALIBABA_CLOUD_OPEN_AGENT' => 'true'], 'n'],
                [['ALIBABA_CLOUD_OPEN_AGENT' => '1'], 'n'],
                [['ALIBABA_CLOUD_OPEN_AGENT' => ' 1 '], 'n'],
                [['COPILOT_CLI' => 'true'], 'x'],
                [['COPILOT_CLI' => '1'], 'x'],
                [['COPILOT_CLI' => '2'], 'x'],
                [['COPILOT_CLI' => '   '], 'u'],
                [['QODER_WORK_INTEGRATION_PRODUCT' => '1'], 'u'],
                [['QODER_WORK_INTEGRATION_PRODUCT' => '1', 'AGENT' => 'my-agent'], 'g'],
                [['QWENWORK_BASE_URL' => 'https://qwen', 'QODERWORK_EXECUTION_ENV' => 'prod'], 'y'],
            ];
            foreach ($vectors as $vector) {
                list($env, $want) = $vector;
                foreach (self::$agentEnvKeys as $key) {
                    putenv($key);
                }
                foreach ($env as $key => $value) {
                    putenv($key . '=' . $value);
                }
                $fields = $this->invokeUserAgentHelper('officialUserAgentFields');
                $this->assertEquals($want, $fields['a'], json_encode($env));
            }
        } finally {
            foreach (self::$agentEnvKeys as $key) {
                if ($saved[$key] === false) {
                    putenv($key);
                } else {
                    putenv($key . '=' . $saved[$key]);
                }
            }
        }
    }

    public function testUserAgentFieldFormatting()
    {
        $this->assertSame('', $this->invokeUserAgentHelper('formatUserAgentFields', []));
        $this->assertSame('', $this->invokeUserAgentHelper('formatUserAgentFields', ['l' => '']));
        $this->assertSame('a=x;l=Go/1.23;sg=2',
            $this->invokeUserAgentHelper('formatUserAgentFields', ['sg' => '2', 'l' => 'Go/1.23', 'a' => 'x']));
        $this->assertSame('a=x;l=Go/1.23;sg=2',
            $this->invokeUserAgentHelper('formatUserAgentFields', ['a' => 'x', 'l' => 'Go/1.23', 'sg' => '2']));
        $this->assertSame('x=x%3By', $this->invokeUserAgentHelper('formatUserAgentFields', ['x' => 'x;y']));
        $this->assertSame('x=x%253By', $this->invokeUserAgentHelper('formatUserAgentFields', ['x' => 'x%3By']));
        $this->assertSame('x=a%20b', $this->invokeUserAgentHelper('formatUserAgentFields', ['x' => 'a b']));
        $this->assertSame('x=A-Z_0.9~:/+@-', $this->invokeUserAgentHelper('formatUserAgentFields', ['x' => 'A-Z_0.9~:/+@-']));
    }

    public function testUserAgentInvalidCallerIsDiscarded()
    {
        $default = Utils::getUserAgent(null) . ' ' . UseragentClient::ACUA_PREFIX . ' (' .
            $this->invokeUserAgentHelper('formatUserAgentFields', $this->invokeUserAgentHelper('officialUserAgentFields')) . ')';
        foreach (["a\tb", "a\x00b", "a\x7fb", "a\nb", "broken\xffagent"] as $raw) {
            $this->assertSame($default, UseragentClient::getUserAgentValue($raw, null), bin2hex($raw));
        }
    }

    public function testUserAgentListFieldsKeepStructuralCommas()
    {
        $this->assertSame('a=b,c', $this->invokeUserAgentHelper('formatUserAgentFields', ['a' => 'b,c']));
        $this->assertSame('a=c,b', $this->invokeUserAgentHelper('formatUserAgentFields', ['a' => 'c,b']));
        $this->assertSame('f=p,q', $this->invokeUserAgentHelper('formatUserAgentFields', ['f' => 'p,q']));
        $this->assertSame('cp=c,a,r,t,r,t',
            $this->invokeUserAgentHelper('formatUserAgentFields', ['cp' => 'c,a,r,t,r,t']));
        $this->assertSame('cp=x,y,x', $this->invokeUserAgentHelper('formatUserAgentFields', ['cp' => 'x,y,x']));
        $this->assertSame('a=b%252Cc,d', $this->invokeUserAgentHelper('formatUserAgentFields', ['a' => 'b%2Cc,d']));
        $this->assertSame('a=b%20c,d%3Be', $this->invokeUserAgentHelper('formatUserAgentFields', ['a' => 'b c,d;e']));
        $this->assertSame('g=x%3By', $this->invokeUserAgentHelper('formatUserAgentFields', ['g' => 'x;y']));
    }

    public function testUserAgentCredentialTypeForAuthType()
    {
        $this->assertSame('access_key',
            $this->invokeUserAgentHelper('credentialTypeForAuthType', [], 'AK', 'access_key'));
        $this->assertSame('anonymous',
            $this->invokeUserAgentHelper('credentialTypeForAuthType', [], 'Anonymous', null));
        $this->assertSame('anonymous',
            $this->invokeUserAgentHelper('credentialTypeForAuthType', ['authorization' => 'Basic abc'], 'Anonymous', null));
        $this->assertSame('bearer',
            $this->invokeUserAgentHelper('credentialTypeForAuthType', ['Authorization' => 'Bearer token'], 'Anonymous', null));
        $this->assertSame('id_token',
            $this->invokeUserAgentHelper('credentialTypeForAuthType', ['x-acs-zero-trust-idtoken' => 'id-token'], 'Anonymous', null));
        $this->assertSame('cp=u,d', $this->invokeUserAgentHelper('formatUserAgentFields', ['cp' => $this->invokeUserAgentHelper('officialUserAgentFields', 'n', 'id_token')['cp']]));
    }

    public function testUserAgentOfficialTextEncodingAndInvalidValues()
    {
        // Literal UTF-8 bytes keep this file valid on PHP 5.6, where \u{} escapes do not exist.
        $this->assertSame('l=%E8%AE%A1%E5%88%92/1',
            $this->invokeUserAgentHelper('formatUserAgentFields', ['l' => "\xe8\xae\xa1\xe5\x88\x92/1"]));
        $this->assertSame('', $this->invokeUserAgentHelper('formatUserAgentFields', ['l' => "Go\t1"]));
        $this->assertSame('', $this->invokeUserAgentHelper('formatUserAgentFields', ['a' => "b\tc"]));
        $this->assertSame('', $this->invokeUserAgentHelper('formatUserAgentFields', ['cp' => "c,a\t"]));
        $this->assertSame('', $this->invokeUserAgentHelper('formatUserAgentFields', ['s' => "\xed\xa0\x80"]));
        $this->assertSame('sg=u', $this->invokeUserAgentHelper('formatUserAgentFields', ['sg' => "2\t"]));
        $this->assertSame('cs=u', $this->invokeUserAgentHelper('formatUserAgentFields', ['cs' => "Cloud\tSSO"]));
        $this->assertSame('cm=u', $this->invokeUserAgentHelper('formatUserAgentFields', ['cm' => "1\n"]));
        $this->assertSame('ac=u', $this->invokeUserAgentHelper('formatUserAgentFields', ['ac' => "1\x7f"]));
    }

    public function testDisableSdkUserAgentInsightsConfigRoundTrip()
    {
        $config = new Config(array('disableSdkUserAgentInsights' => true));
        $map = $config->toMap();
        $this->assertArrayHasKey('disableSdkUserAgentInsights', $map);
        $this->assertTrue($map['disableSdkUserAgentInsights']);

        $restored = Config::fromMap($map);
        $this->assertTrue($restored->disableSdkUserAgentInsights);

        $plain = new Config(array());
        $this->assertArrayNotHasKey('disableSdkUserAgentInsights', $plain->toMap());
    }

    public function testConfigDoesNotExposeOfficialUserAgentFields()
    {
        $plain = new Config(array());
        $this->assertArrayNotHasKey('officialUserAgentFields', $plain->toMap());
        $this->assertFalse(property_exists($plain, 'officialUserAgentFields'));
    }

    public function testCredentialPathDegradesToActualTypeWithoutSnapshot()
    {
        $m = new \ReflectionMethod(UseragentClient::class, 'credentialPath');
        $m->setAccessible(true);
        // Provider names are never encoded; the same type always reports the
        // same path when the signing snapshot has no credentialPath.
        $cases = [
            ['cli_profile/static_ak', 'access_key', 'u,a'],
            ['env/static_sts', 'sts', 'u,t'],
            ['ecs_ram_role', 'sts', 'u,t'],
            ['env/oidc_role_arn', 'sts', 'u,t'],
            ['cli_profile/static_ak/ram_role_arn/ram_role_arn', 'sts', 'u,t'],
            ['static_ak', 'access_key', 'u,a'],
            [null, 'sts', 'u,t'],
            ['acceptance-file', 'rsa_key_pair', 'u,q,a'],
        ];
        foreach ($cases as $case) {
            list($provider, $type, $want) = $case;
            $this->assertSame($want, $m->invoke(null, $type, $provider), $provider . '/' . $type);
        }
        $this->assertSame('n', $m->invoke(null, 'anonymous', 'env/static_sts'));
        $this->assertSame('u', $m->invoke(null, null, null));
        $this->assertSame('n', $m->invoke(null, 'anonymous', 'env/static_sts', 'e,a,r,t'));
        $this->assertSame('e,a,r,t', $m->invoke(null, 'sts', 'env/ram_role_arn', 'e,a,r,t'));
    }

    /**
     * The d field carries the installed package release without a leading v;
     * a source checkout without metadata must not claim a specific release.
     */
    public function testCoreVersionComesFromPackageMetadata()
    {
        $fields = $this->invokeUserAgentHelper('officialUserAgentFields');
        $this->assertSame(0, strpos($fields['d'], 'openapi-core@'));
        $this->assertSame('u', UseragentClient::OPENAPI_CORE_VERSION);
        $this->assertSame('openapi-core@u', $fields['d']);
    }

    public function testComposerReleaseChangesWithoutChangingClient()
    {
        if (!method_exists('Composer\\Autoload\\ClassLoader', 'getRegisteredLoaders')) {
            $this->markTestSkipped('Multiple registered vendor directories require Composer 2');
        }
        // A separate loader exercises Composer 2 without modifying the project's vendor tree.
        foreach (['v1.0.13' => '1.0.13', 'v1.0.91-beta.1' => '1.0.91-beta.1', 'dev-main' => 'u'] as $value => $expected) {
            $vendor = sys_get_temp_dir() . '/openapi-version-' . uniqid();
            mkdir($vendor . '/composer', 0777, true);
            $file = $vendor . '/composer/installed.php';
            $data = ['versions' => ['alibabacloud/openapi-core' => ['pretty_version' => $value]]];
            file_put_contents($file, '<?php return ' . var_export($data, true) . ';');
            $loader = new \Composer\Autoload\ClassLoader($vendor);
            $loader->register(true);
            try {
                $header = UseragentClient::getUserAgentValue('', null);
                $this->assertSame(1, substr_count($header, 'd=openapi-core@' . $expected . ';'), $header);
            } finally {
                $loader->unregister();
                unlink($file);
                rmdir($vendor . '/composer');
                rmdir($vendor);
            }
        }
    }

    public function testCoreVersionUsesInstalledJsonOrUnknown()
    {
        $tmp = sys_get_temp_dir() . '/openapi-core-version-' . uniqid();
        mkdir($tmp . '/vendor/composer', 0777, true);
        file_put_contents($tmp . '/vendor/composer/installed.json', 'not json');
        $cwd = getcwd();
        try {
            chdir($tmp);
            $fields = $this->invokeUserAgentHelper('officialUserAgentFields');
            $this->assertSame('openapi-core@u', $fields['d']);
            file_put_contents($tmp . '/vendor/composer/installed.json', json_encode([
                'packages' => [[
                    'name' => 'alibabacloud/openapi-core',
                    'version' => 'v1.0.99',
                    'pretty_version' => 'v1.0.99',
                ]],
            ]));
            $fields = $this->invokeUserAgentHelper('officialUserAgentFields');
            $this->assertSame('openapi-core@1.0.99', $fields['d']);
            $this->checkStringContains('d=openapi-core@1.0.99;', UseragentClient::getUserAgentValue('', null));
            file_put_contents($tmp . '/vendor/composer/installed.json', json_encode([[
                'name' => 'alibabacloud/openapi-core', 'version' => 'v1.1.0-rc.1',
            ]]));
            $this->checkStringContains('d=openapi-core@1.1.0-rc.1;', UseragentClient::getUserAgentValue('', null));
            unlink($tmp . '/vendor/composer/installed.json');
            $fields = $this->invokeUserAgentHelper('officialUserAgentFields');
            $this->assertSame('openapi-core@u', $fields['d']);
        } catch (\Exception $e) {
            chdir($cwd);
            throw $e;
        }
        chdir($cwd);
        @rmdir($tmp . '/vendor/composer');
        @rmdir($tmp . '/vendor');
        @rmdir($tmp);
    }

    /**
     * Composer 2 stores packages under "packages"; Composer 1 stores the list
     * at the top level. Both must report the real release without a leading v.
     */
    public function testInstalledJsonVersionParsing()
    {
        $method = new \ReflectionMethod(UseragentClient::class, 'openApiCoreVersionFromInstalledData');
        $method->setAccessible(true);
        foreach (['1.0;pv=other', '1.0-dev', '', 'v', 'dev-main', '1.x-dev'] as $invalid) {
            $this->assertNull($method->invoke(null, [['name' => 'alibabacloud/openapi-core', 'version' => $invalid]]));
        }
        $package = ['name' => 'alibabacloud/openapi-core', 'version' => 'v1.0.12'];
        $this->assertSame('1.0.12', $method->invoke(null, ['packages' => [$package]]));
        $this->assertSame('1.0.12', $method->invoke(null, [$package]));
        $this->assertSame('1.0.12', $method->invoke(null, ['packages' => [[
            'name' => 'alibabacloud/openapi-core',
            'version' => '1.0.12',
            'pretty_version' => 'v1.0.12',
        ]]]));
        $this->assertNull($method->invoke(null, ['packages' => [[
            'name' => 'alibabacloud/openapi-core',
            'version' => 'dev-master',
        ]]]));
        $this->assertNull($method->invoke(null, ['packages' => [[
            'name' => 'alibabacloud/openapi-core',
            'version' => '1.0.12+no-version-set',
        ]]]));
        $this->assertNull($method->invoke(null, ['packages' => [[
            'name' => 'alibabacloud/credentials',
            'version' => '1.2.2',
        ]]]));
        $this->assertNull($method->invoke(null, ['packages' => 'not-a-list']));
        $this->assertNull($method->invoke(null, ['packages' => [[
            'name' => 'alibabacloud/openapi-core',
            'version' => 1012,
        ]]]));
    }

    public function testCredentialPathValidatesTheWireGrammar()
    {
        foreach (['p', 'p,,t', 'p,t,', 'x,foo,t', 'c,t,r,a', 'p,t;sg=1', "p,t\n"] as $invalid) {
            self::assertSame('u,t', $this->invokeUserAgentHelper('officialUserAgentFields', 'n', 'sts', null, $invalid)['cp'], $invalid);
        }
        foreach (['c,t,r,t,r,t', 'e,o,w,t', 'c,o,oi', 'x,a', 'k,q,a', 'p,v,b', 'u,g,t'] as $path) {
            self::assertSame($path, $this->invokeUserAgentHelper('officialUserAgentFields', 'n', 'sts', null, $path)['cp']);
        }
    }

    public function testOfficialFieldsReportAsyncCallAndCredentialPath()
    {
        $this->assertSame('n', $this->invokeUserAgentHelper('officialUserAgentFields', 'n', 'sts', 'static_sts')['ac']);
        $this->assertSame('y', $this->invokeUserAgentHelper('officialUserAgentFields', 'y')['ac']);
        $this->assertSame('u,t', $this->invokeUserAgentHelper('officialUserAgentFields', 'n', 'sts', 'static_sts')['cp']);
        $this->assertSame('n', $this->invokeUserAgentHelper('officialUserAgentFields', 'n', 'anonymous', '')['cp']);
        $this->assertSame('u,t', $this->invokeUserAgentHelper('officialUserAgentFields', 'n', 'sts', 'env/ram_role_arn')['cp']);
        $this->assertSame('e,a,r,t', $this->invokeUserAgentHelper('officialUserAgentFields', 'n', 'sts', 'env/ram_role_arn', 'e,a,r,t')['cp']);
    }

    public function testApplyUserAgentPrefersRequestCallerAndFallsBack()
    {
        $client = UseragentClient::getUserAgentValue('configured', false, 'n', 'sts', 'static_sts');
        $headers = ['user-agent' => 'request-agent', 'x-acs-credentials-provider' => 'static_sts'];
        $this->invokeUserAgentMethod('applyUserAgent', [&$headers, $client, 'configured', false, 'n', 'sts']);
        $this->assertSame(UseragentClient::getUserAgentValue('request-agent', false, 'n', 'sts', 'static_sts'), $headers['user-agent']);
        $this->assertSame('static_sts', $headers['x-acs-credentials-provider']);
        $this->assertFalse(strpos($headers['user-agent'], 'cp=e,t'));

        $headers = ['user-agent' => "bad\tagent"];
        $this->invokeUserAgentMethod('applyUserAgent', [&$headers, $client, 'configured', false, 'n', 'sts']);
        $this->assertSame(UseragentClient::getUserAgentValue('configured', false, 'n', 'sts', null), $headers['user-agent']);

        $headers = ['user-agent' => 'request-agent'];
        $this->invokeUserAgentMethod('applyUserAgent', [&$headers, $client, 'configured', true, 'n', 'sts']);
        $this->assertSame(Utils::getUserAgent('request-agent'), $headers['user-agent']);
    }

    public function testSnapshotContractHelpers()
    {
        $model = new \stdClass();
        $model->type = 'access_key';
        $model->credentialPath = 'p,t';
        $this->assertSame('access_key', UseragentClient::credentialSnapshotType($model));
        $this->assertSame('', UseragentClient::credentialSnapshotType(null));
        $this->assertSame('p,t', UseragentClient::credentialModelPath($model));
        $this->assertSame('', UseragentClient::credentialModelPath(null));

        $credential = new SnapshotHelperCredential();
        $snapshot = UseragentClient::credentialSnapshot($credential, 'AK');
        $this->assertNotSame($credential, $snapshot);
        $this->assertSame('sts', $snapshot->getCredential()->type);
        $this->assertSame($credential, UseragentClient::credentialSnapshot($credential, 'Anonymous'));

        $headers = ['user-agent' => 'caller-ua'];
        UseragentClient::applyUserAgentForAuthTypeWithSnapshot($headers, 'configured', false, 'n', 'AK', 'access_key', 'p,t');
        $this->assertCount(1, $headers);
        $this->assertTrue(strpos($headers['user-agent'], 'cp=p,t') !== false);
        $this->assertTrue(strpos($headers['user-agent'], 'acuc/0.1 (caller-ua)') !== false);
        $this->assertTrue(strpos($this->invokeUserAgentHelper('getUserAgentValueWithSnapshot', 'configured', false, 'n', 'sts', 'p,t'),
            'cp=p,t') !== false);
    }

    public function testAsyncCallSentinelResolvesToSyncEntry()
    {
        $this->assertSame('n', $this->invokeUserAgentHelper('officialUserAgentFields', 'a')['ac']);
        $this->assertSame('n', $this->invokeUserAgentHelper('officialUserAgentFields', 'n')['ac']);
        $this->assertSame('y', $this->invokeUserAgentHelper('officialUserAgentFields', 'y')['ac']);
        $this->assertSame('u', $this->invokeUserAgentHelper('officialUserAgentFields', '')['ac']);
    }
}


class SnapshotHelperCredential
{
    public function getCredential()
    {
        $model = new \stdClass();
        $model->type = 'sts';
        return $model;
    }
}
