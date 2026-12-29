<?php

namespace Darabonba\OpenApi\Tests;

use Darabonba\OpenApi\OpenApiClient;
use Darabonba\OpenApi\Utils;
use Darabonba\OpenApi\Internal\UseragentClient;

use Darabonba\OpenApi\Models\Config;
use Darabonba\OpenApi\Models\Params;
use Darabonba\OpenApi\Models\GlobalParameters;
use AlibabaCloud\Dara\Models\RuntimeOptions;
use AlibabaCloud\Dara\Models\ExtendsParameters;
use Darabonba\OpenApi\Models\OpenApiRequest;
use Darabonba\OpenApi\Exceptions\ThrottlingException;
use AlibabaCloud\Credentials\Credential;
use AlibabaCloud\Dara\Exception\DaraUnableRetryException;
use AlibabaCloud\Dara\RetryPolicy\RetryCondition;
use PHPUnit\Framework\TestCase;
use AlibabaCloud\Dara\RetryPolicy\RetryOptions;

class ExtraStubGateway extends \Darabonba\GatewaySpi\Client
{
    public function modifyConfiguration($context, $attributeMap)
    {
        $context->request->protocol = 'HTTP';
        if ($context->request->headers === null) {
            $context->request->headers = [];
        }
        $context->request->headers['host'] = $context->configuration->endpoint;
    }

    public function modifyRequest($context, $attributeMap)
    {
    }

    public function modifyResponse($context, $attributeMap)
    {
    }
}

/**
 * Gateway stub that signs with the request credential, like the POP gateway,
 * and forwards the SDK-supplied User-Agent.
 */
class SigningStubGateway extends \Darabonba\GatewaySpi\Client
{
    public $signed = [];

    public function modifyConfiguration($context, $attributeMap)
    {
        $context->request->protocol = 'HTTP';
        if ($context->request->headers === null) {
            $context->request->headers = [];
        }
        $context->request->headers['host'] = $context->configuration->endpoint;
    }

    public function modifyRequest($context, $attributeMap)
    {
        if ($context->request->authType !== 'Anonymous') {
            $this->signed[] = $context->request->credential->getCredential();
        }
        $context->request->headers['user-agent'] = $context->request->userAgent;
    }

    public function modifyResponse($context, $attributeMap)
    {
    }
}

class PropertyOnlyGateway extends SigningStubGateway
{
    public $seen = [];

    public function modifyConfiguration($context, $attributeMap)
    {
        $context->request->protocol = 'HTTP';
        $context->request->headers = [];
        $context->request->userAgent = 'gateway-property';
    }

    public function modifyRequest($context, $attributeMap)
    {
        $this->seen[] = $context->request->userAgent;
        $context->request->headers['host'] = $context->configuration->endpoint;
        $context->request->headers['user-agent'] = $context->request->userAgent;
    }
}

class Phase2UnmarkedClient extends OpenApiClient
{
}

class Phase2EndpointStubGateway extends SigningStubGateway
{
    private $endpointSource;

    public function __construct($endpointSource = null)
    {
        $this->endpointSource = $endpointSource;
    }

    public function modifyConfiguration($context, $attributeMap)
    {
        $context->request->protocol = 'HTTP';
        $context->configuration->endpoint = 'spi-endpoint.invalid';
        $context->request->headers['host'] = '127.0.0.1:8000';
        if ($this->endpointSource !== null) {
            if ($attributeMap->key === null) {
                $attributeMap->key = [];
            }
            $attributeMap->key['endpointSource'] = $this->endpointSource;
        }
    }
}

/**
 * Credential model carrying the path reported by one acquisition snapshot.
 */
class Phase2SuffixStateGateway extends SigningStubGateway
{
    public $seen = [];

    public function modifyConfiguration($context, $attributeMap)
    {
        parent::modifyConfiguration($context, $attributeMap);
        if ($attributeMap->key['endpointSuffix'] !== 'example.net') {
            throw new \RuntimeException('missing endpoint suffix');
        }
        $this->seen[] = isset($attributeMap->key['x-spi-state']) ? $attributeMap->key['x-spi-state'] : null;
        $attributeMap->key['x-spi-state'] = 'persisted';
    }
}

class Phase2FinalAuthorityStubGateway extends SigningStubGateway
{
    private $endpoint;
    private $endpointSource;
    private $host;
    private $keepHost;

    public function __construct($endpoint, $endpointSource, $host = null, $keepHost = false)
    {
        $this->endpoint = $endpoint;
        $this->endpointSource = $endpointSource;
        $this->host = $host;
        $this->keepHost = $keepHost;
    }

    public function modifyConfiguration($context, $attributeMap)
    {
        $context->request->protocol = 'HTTP';
        if ($this->endpoint !== null) {
            $context->configuration->endpoint = $this->endpoint;
        }
        if ($this->endpointSource !== null) {
            $attributeMap->key['endpointSource'] = $this->endpointSource;
        }
        if ($this->host !== null) {
            $context->request->headers['host'] = $this->host;
        }
    }

    public function modifyRequest($context, $attributeMap)
    {
        if (!$this->keepHost) {
            $context->request->headers['host'] = $context->configuration->endpoint;
        }
        $context->request->headers['user-agent'] = $context->request->userAgent;
    }
}

class Phase2FinalAuthorityRegressionGateway extends SigningStubGateway
{
    private $host;
    private $endpoint;
    private $setEndpoint;
    private $endpointSource;
    private $configurationUserAgent;
    private $mixedCaseUserAgent;
    public $responseGatewayUserAgent;

    public function __construct($host, $endpoint = null, $setEndpoint = false, $endpointSource = null,
        $configurationUserAgent = null, $mixedCaseUserAgent = null)
    {
        $this->host = $host;
        $this->endpoint = $endpoint;
        $this->setEndpoint = $setEndpoint;
        $this->endpointSource = $endpointSource;
        $this->configurationUserAgent = $configurationUserAgent;
        $this->mixedCaseUserAgent = $mixedCaseUserAgent;
    }

    public function modifyConfiguration($context, $attributeMap)
    {
        $context->request->protocol = 'HTTP';
        if ($this->setEndpoint) {
            $context->configuration->endpoint = $this->endpoint;
        }
        if ($this->endpointSource !== null) {
            $attributeMap->key['endpointSource'] = $this->endpointSource;
        }
        if ($this->configurationUserAgent !== null) {
            $context->request->headers = ['user-agent' => $this->configurationUserAgent];
            $context->request->userAgent = $this->configurationUserAgent;
        }
    }

    public function modifyRequest($context, $attributeMap)
    {
        $context->request->headers['host'] = $this->host;
        if ($this->mixedCaseUserAgent !== null) {
            $context->request->headers = [
                'User-Agent' => $this->mixedCaseUserAgent,
                'user-agent' => $context->request->userAgent,
                'host' => $this->host,
            ];
        } elseif ($this->configurationUserAgent === null) {
            $context->request->headers['user-agent'] = $context->request->userAgent;
        }
    }

    public function modifyResponse($context, $attributeMap)
    {
        $this->responseGatewayUserAgent = isset($context->request->headers['User-Agent']) ?
            $context->request->headers['User-Agent'] : null;
    }
}

class EmptyKeyGateway extends Phase2FinalAuthorityRegressionGateway
{
    public function modifyConfiguration($context, $attributeMap)
    {
        parent::modifyConfiguration($context, $attributeMap);
        $attributeMap->key = null;
    }

    public function modifyRequest($context, $attributeMap)
    {
        parent::modifyRequest($context, $attributeMap);
        $attributeMap->key = null;
    }
}

class SnapshotCredentialModel
{
    public $accessKeyId = 'snapshot-ak';
    public $accessKeySecret = 'snapshot-secret';
    public $securityToken = 'snapshot-token';
    public $bearerToken;
    public $type = 'sts';
    public $providerName;
    public $credentialPath;

    public function __construct($credentialPath, $providerName)
    {
        $this->credentialPath = $credentialPath;
        $this->providerName = $providerName;
    }
}

class CountingPackageCredential extends \AlibabaCloud\Credentials\Credential
{
    public $acquisitions = 0;

    public function getCredential()
    {
        $this->acquisitions++;
        return parent::getCredential();
    }
}

/**
 * Credential stub that counts how often the SDK acquires a snapshot.
 */
class CustomCredentialWithoutSnapshot
{
    public $name = 'custom-credential';
}

class CapturingCredentialGateway extends ExtraStubGateway
{
    public $credential = null;

    public function modifyRequest($context, $attributeMap)
    {
        $this->credential = $context->request->credential;
    }
}

class SnapshotCredential
{
    public $acquisitions = 0;

    private $model;

    public function __construct($credentialPath, $providerName)
    {
        $this->model = new SnapshotCredentialModel($credentialPath, $providerName);
    }

    public function getCredential()
    {
        $this->acquisitions++;
        return $this->model;
    }
}

/**
 * @internal
 */
class OpenApiClientTest extends TestCase
{
    private function invokeUserAgentHelper($name)
    {
        $method = new \ReflectionMethod(UseragentClient::class, $name);
        $method->setAccessible(true);
        return $method->invokeArgs(null, array_slice(func_get_args(), 1));
    }


    /**
     * @var resource
     */
    private $pid = 0;
    private static $serverStarted = false;
    private static $serverPid = 0;
    private static $throttlingServerStarted = false;
    private static $throttlingServerProcess = null;
    private static $throttlingServerPort = 0;

    /**
     * Ensure throttling mock server is running on a dynamic local port.
     */
    private static function ensureThrottlingMockServer()
    {
        if (self::$throttlingServerStarted && self::isThrottlingMockServerReady()) {
            return;
        }

        self::stopThrottlingMockServer();

        $server = __DIR__ . '/Mock/ThrottlingMockServer.php';
        $descriptors = [
            0 => ['pipe', 'r'],
            1 => ['file', '/dev/null', 'w'],
            2 => ['file', '/dev/null', 'w'],
        ];
        $process = proc_open('php ' . escapeshellarg($server), $descriptors, $pipes);
        if (!is_resource($process)) {
            throw new \RuntimeException('Failed to start throttling mock server process');
        }
        fclose($pipes[0]);
        self::$throttlingServerProcess = $process;

        $deadline = microtime(true) + 10;
        while (microtime(true) < $deadline) {
            if (self::isThrottlingMockServerReady()) {
                self::$throttlingServerStarted = true;
                register_shutdown_function(array(__CLASS__, 'stopThrottlingMockServer'));
                return;
            }
            usleep(100000);
        }

        self::stopThrottlingMockServer();
        throw new \RuntimeException('Failed to start throttling mock server');
    }

    private static function isThrottlingMockServerReady()
    {
        $portFile = __DIR__ . '/Mock/throttling-mock-port.txt';
        if (!file_exists($portFile)) {
            return false;
        }

        $port = (int) trim((string) file_get_contents($portFile));
        if ($port <= 0) {
            return false;
        }

        $connection = @fsockopen('127.0.0.1', $port, $errno, $errstr, 0.2);
        if ($connection === false) {
            return false;
        }

        fclose($connection);
        self::$throttlingServerPort = $port;
        return true;
    }

    private static function getThrottlingEndpoint()
    {
        self::ensureThrottlingMockServer();
        return '127.0.0.1:' . self::$throttlingServerPort;
    }

    private static function getResponseHeader($headers, $name)
    {
        if (!is_array($headers)) {
            return null;
        }
        $want = strtolower($name);
        foreach ($headers as $key => $value) {
            if (strtolower($key) !== $want) {
                continue;
            }
            if (is_array($value)) {
                return isset($value[0]) ? $value[0] : null;
            }

            return $value;
        }

        return null;
    }

    public static function stopThrottlingMockServer()
    {
        if (is_resource(self::$throttlingServerProcess)) {
            @proc_terminate(self::$throttlingServerProcess);
            @proc_close(self::$throttlingServerProcess);
            self::$throttlingServerProcess = null;
        }

        $portFile = __DIR__ . '/Mock/throttling-mock-port.txt';
        if (file_exists($portFile)) {
            @unlink($portFile);
        }

        self::$throttlingServerStarted = false;
        self::$throttlingServerPort = 0;
    }

    private static function resetThrottlingMockState($throttleCount, $retryAfterMS = 1)
    {
        $stateFile = __DIR__ . '/Mock/throttling-mock-state.json';
        file_put_contents($stateFile, json_encode([
            'throttleCount' => $throttleCount,
            'retryAfterMS' => $retryAfterMS,
            'requestCount' => 0,
            'retryAttempts' => [],
            'retryDelays' => [],
        ]));
    }

    private static function readThrottlingMockState()
    {
        $stateFile = __DIR__ . '/Mock/throttling-mock-state.json';
        return json_decode(file_get_contents($stateFile), true);
    }

    private static function createThrottlingRetryOptions()
    {
        return new RetryOptions([
            'retryable' => true,
            'maxAttempts' => 3,
            'retryCondition' => [new RetryCondition([
                'maxAttempts' => 3,
                'errorCode' => ['Throttling', 'Throttling.User', 'Throttling.Api'],
                'maxDelay' => 60000,
            ])],
        ]);
    }

    private static function createListProductQuotasParams()
    {
        return new Params([
            'action' => 'ListProductQuotas',
            'version' => '2020-05-10',
            'protocol' => 'HTTPS',
            'pathname' => '/',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'RPC',
            'reqBodyType' => 'formData',
            'bodyType' => 'json',
        ]);
    }

    private static function createListProductQuotasRequest()
    {
        return new OpenApiRequest([
            'body' => Utils::parseToMap([
                'ProductCode' => 'Ecs',
            ]),
        ]);
    }


    /**
     * Ensure Mock Server is running (PHP 5.6-8.1 compatible)
     */
    private static function ensureMockServer()
    {
        if (self::$serverStarted) {
            return;
        }
        // 启动 Mock 服务器
        $server = __DIR__ . '/Mock/MockServer.php';
        $command = "php " . escapeshellarg($server) . " > /dev/null 2>&1 & echo $!";
        $output = shell_exec($command);
        self::$serverPid = (int)trim($output);
        self::$serverStarted = true;
        // 等待服务器启动并验证
        sleep(2); // 增加等待时间确保服务器完全启动
        // 注册关闭钩子
        register_shutdown_function(array(__CLASS__, 'stopMockServer'));
    }

    /**
     * Stop Mock Server
     */
    public static function stopMockServer()
    {
        if (self::$serverStarted && self::$serverPid > 0) {
            shell_exec('kill ' . self::$serverPid);
            self::$serverStarted = false;
        }
    }

    /**
     * @before
     */
    protected function initialize()
    {
        // Mock 服务器已在 setUpBeforeClass 中启动
    }

    /**
     * @after
     */
    protected function cleanup()
    {
        // Mock 服务器会在 tearDownAfterClass 中关闭
    }

    public function testConfig()
    {
        $globalParameters = new GlobalParameters([
            "headers" => [
                "global-key" => "global-value"
            ],
            "queries" => [
                "global-query" => "global-value"
            ]
        ]);
        $config = new Config([
            "endpoint" => "config.endpoint",
            "endpointType" => "regional",
            "network" => "config.network",
            "suffix" => "config.suffix",
            "protocol" => "config.protocol",
            "method" => "config.method",
            "regionId" => "config.regionId",
            "userAgent" => "config.userAgent",
            "readTimeout" => 3000,
            "connectTimeout" => 3000,
            "httpProxy" => "config.httpProxy",
            "httpsProxy" => "config.httpsProxy",
            "noProxy" => "config.noProxy",
            "socks5Proxy" => "config.socks5Proxy",
            "socks5NetWork" => "config.socks5NetWork",
            "maxIdleConns" => 128,
            "signatureVersion" => "config.signatureVersion",
            "signatureAlgorithm" => "config.signatureAlgorithm",
            "globalParameters" => $globalParameters
        ]);
        $creConfig = new \AlibabaCloud\Credentials\Credential\Config([
            "accessKeyId" => "accessKeyId",
            "accessKeySecret" => "accessKeySecret",
            "securityToken" => "securityToken",
            "type" => "sts"
        ]);
        $credential = new Credential($creConfig);
        $config->credential = $credential;
        $client = new OpenApiClient($config);
        $this->assertInstanceOf(OpenApiClient::class, $client);

        $config->accessKeyId = "ak";
        $config->accessKeySecret = "secret";
        $config->securityToken = "token";
        $config->type = "sts";
        $client = new OpenApiClient($config);
        $this->assertInstanceOf(OpenApiClient::class, $client);
    }

    /**
     * @return Config
     */
    public static function createConfig()
    {
        $globalParameters = new GlobalParameters([
            "headers" => [
                "global-key" => "global-value"
            ],
            "queries" => [
                "global-query" => "global-value"
            ]
        ]);
        $config = new Config([
            "accessKeyId" => "ak",
            "accessKeySecret" => "secret",
            "securityToken" => "token",
            "type" => "sts",
            "userAgent" => "config.userAgent",
            "readTimeout" => 3000,
            "connectTimeout" => 3000,
            "maxIdleConns" => 128,
            "signatureVersion" => "config.signatureVersion",
            "signatureAlgorithm" => "ACS3-HMAC-SHA256",
            "globalParameters" => $globalParameters
        ]);
        return $config;
    }

    /**
     * @return RuntimeOptions
     */
    public static function createRuntimeOptions()
    {
        $runtime = new RuntimeOptions([
            "readTimeout" => 4000,
            "connectTimeout" => 4000,
            "maxIdleConns" => 100,
            "autoretry" => true,
            "backoffPolicy" => "no",
            "backoffPeriod" => 1,
            "ignoreSSL" => true,
            "retryOptions" => new RetryOptions([
                "retryable" => false,
                "retryCondition" => [new RetryCondition([
                    "retryOnNonIdempotent" => true,
                    "retryOnThrottling" => true
                ])]
            ]),
            "extendsParameters" => new ExtendsParameters([
                "headers" => [
                    "extends-key" => "extends-value"
                ],
            ])
        ]);
        return $runtime;
    }

    /**
     * @return OpenApiRequest
     */
    public static function createOpenApiRequest()
    {
        $query = [];
        $query["key1"] = "value";
        $query["key2"] = 1;
        $query["key3"] = true;
        $body = [];
        $body["key1"] = "value";
        $body["key2"] = 1;
        $body["key3"] = true;
        $headers = [
            "for-test" => "sdk"
        ];
        $req = new OpenApiRequest([
            "headers" => $headers,
            "query" => Utils::query($query),
            "body" => Utils::parseToMap($body)
        ]);
        return $req;
    }

    public function testUserAgentDefaultGeneratesInsights()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $config->userAgent = "example";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/sse",
            "method" => "POST",
            "authType" => "AK",
            "style" => "ROA",
            "reqBodyType" => "json",
            "bodyType" => "sse"
        ]);
        $credentialPath = class_exists('AlibabaCloud\\Credentials\\Utils\\CredentialPath') ? 'p,t' : null;
        $expected = UseragentClient::getUserAgentValue('example', false, 'n', 'sts', 'static_sts', $credentialPath, 'p', 'n');
        $seen = false;
        foreach ($client->callSSEApi($params, $request, $runtime) as $event) {
            $wire = self::getResponseHeader($event->headers, 'user-agent');
            $this->assertEquals($expected, $wire);
            $this->assertSame(1, substr_count($wire, 'example'));
            $seen = true;
        }
        $this->assertTrue($seen);
    }

    public function testUserAgentInvalidCallerIsDiscardedButRequestStillSent()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $config->userAgent = "broken\tagent";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/sse",
            "method" => "POST",
            "authType" => "AK",
            "style" => "ROA",
            "reqBodyType" => "json",
            "bodyType" => "sse"
        ]);
        $seen = false;
        foreach ($client->callSSEApi($params, $request, $runtime) as $event) {
            $credentialPath = class_exists('AlibabaCloud\\Credentials\\Utils\\CredentialPath') ? 'p,t' : null;
            $expected = UseragentClient::getUserAgentValue('', false, 'n', 'sts', 'static_sts', $credentialPath, 'p', 'n');
            $this->assertEquals($expected, self::getResponseHeader($event->headers, 'user-agent'));
            $seen = true;
        }
        $this->assertTrue($seen);
    }

    public function testUserAgentDisableSwitchKeepsLegacyPrefix()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $config->userAgent = "CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)";
        $config->disableSdkUserAgentInsights = true;
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/sse",
            "method" => "POST",
            "authType" => "AK",
            "style" => "ROA",
            "reqBodyType" => "json",
            "bodyType" => "sse"
        ]);
        $seen = false;
        foreach ($client->callSSEApi($params, $request, $runtime) as $event) {
            $this->assertEquals(
                Utils::getUserAgent("CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)"),
                self::getResponseHeader($event->headers, 'user-agent')
            );
            $seen = true;
        }
        $this->assertTrue($seen);
        $requestWithCaller = self::createOpenApiRequest();
        $requestWithCaller->headers['user-agent'] = 'request-caller';
        $seen = false;
        foreach ($client->callSSEApi($params, $requestWithCaller, $runtime) as $event) {
            $this->assertEquals(
                Utils::getUserAgent('request-caller'),
                self::getResponseHeader($event->headers, 'user-agent')
            );
            $seen = true;
        }
        $this->assertTrue($seen);
    }

    private function checkWireContains($needle, $haystack)
    {
        $this->assertTrue(strpos($haystack, $needle) !== false, 'expected "' . $needle . '" in "' . $haystack . '"');
    }

    private function checkWireNotContains($needle, $haystack)
    {
        $this->assertTrue(strpos($haystack, $needle) === false, 'did not expect "' . $needle . '" in "' . $haystack . '"');
    }

    public function testUserAgentPhase2AllRequestPaths()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = '127.0.0.1:8000';
        $client = new OpenApiClient($config);
        $runtime = self::createRuntimeOptions();
        $params = new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/',
            'method' => 'POST',
            'authType' => 'Anonymous',
            'style' => 'ROA',
            'reqBodyType' => 'json',
            'bodyType' => 'json',
        ]);
        $wires = [];
        $response = $client->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'json', self::createOpenApiRequest(), $runtime);
        $wires[] = self::getResponseHeader($response['headers'], 'user-agent');
        $response = $client->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/', 'json', self::createOpenApiRequest(), $runtime);
        $wires[] = self::getResponseHeader($response['headers'], 'user-agent');
        $response = $client->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/', 'json', self::createOpenApiRequest(), $runtime);
        $wires[] = self::getResponseHeader($response['headers'], 'user-agent');
        $response = $client->doRequest($params, self::createOpenApiRequest(), $runtime);
        $wires[] = self::getResponseHeader($response['headers'], 'user-agent');
        $response = $client->callApi($params, self::createOpenApiRequest(), $runtime);
        $wires[] = self::getResponseHeader($response['headers'], 'user-agent');
        $params->bodyType = 'sse';
        $params->pathname = '/sse';
        foreach ($client->callSSEApi($params, self::createOpenApiRequest(), $runtime) as $event) {
            $wires[] = self::getResponseHeader($event->headers, 'user-agent');
        }
        $this->assertTrue(count($wires) >= 6);
        foreach ($wires as $wire) {
            $this->checkWireContains(' acua/1.0.0 (', $wire);
            $this->checkWireContains(';ep=p;', $wire);
            $this->checkWireContains(';pv=n;', $wire);
            $this->checkWireNotContains('acua/0.5.0', $wire);
        }
    }

    public function testUserAgentPhase2SubclassAndEndpointMetadata()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = '127.0.0.1:8000';
        $unmarked = new Phase2UnmarkedClient($config);
        $response = $unmarked->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'json', self::createOpenApiRequest(), self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(' acua/1.0.0 (', $wire);
        $this->checkWireContains(';ep=u;', $wire);
        $this->checkWireNotContains(';pv=', $wire);

        $request = self::createOpenApiRequest();
        $request->endpointOverride = '127.0.0.1:8000';
        $response = $unmarked->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'json', $request, self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ep=p;', $wire);
        $this->checkWireNotContains(';pv=', $wire);

        $generated = new Phase2UnmarkedClient(new Config(['protocol' => 'HTTP']));
        $endpoint = new \ReflectionProperty(OpenApiClient::class, '_endpoint');
        $endpoint->setAccessible(true);
        $endpoint->setValue($generated, '127.0.0.1:8000');
        $attributes = new \ReflectionProperty(OpenApiClient::class, '_attributeMap');
        $attributes->setAccessible(true);
        $map = new \Darabonba\GatewaySpi\Models\AttributeMap([]);
        $map->key = ['productVersion' => '1.2.3', 'endpointSource' => 'l'];
        $attributes->setValue($generated, $map);
        $response = $generated->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'json', self::createOpenApiRequest(), self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ep=l;', $wire);
        $this->checkWireContains(';pv=1.2.3;', $wire);

        $metadataMethod = new \ReflectionMethod(OpenApiClient::class, 'userAgentMetadata');
        $metadataMethod->setAccessible(true);
        $direct = new OpenApiClient(new Config([]));
        $this->assertSame(['endpointSource' => 'u', 'productVersion' => 'n'], $metadataMethod->invoke($direct, null));
        $this->assertSame(['endpointSource' => 'u', 'productVersion' => null], $metadataMethod->invoke($unmarked, null));
    }

    public function testUserAgentEndpointSourceUpdateKeepsOtherFields()
    {
        $headers = ['User-Agent' => 'caller acua/1.0.0 (ep=p;pv=1.2.3)', 'x-other' => 'unchanged'];
        UseragentClient::applyUserAgentEndpointSource($headers, 'l');
        $this->assertSame('caller acua/1.0.0 (ep=l;pv=1.2.3)', $headers['User-Agent']);
        $this->assertSame('unchanged', $headers['x-other']);
        UseragentClient::applyUserAgentEndpointSource($headers, 'invalid');
        $this->assertSame('caller acua/1.0.0 (ep=l;pv=1.2.3)', $headers['User-Agent']);

        $client = new Phase2UnmarkedClient(new Config([]));
        $rule = new \ReflectionProperty(OpenApiClient::class, '_endpointRule');
        $rule->setAccessible(true);
        $rule->setValue($client, 'central');
        $metadata = new \ReflectionMethod(OpenApiClient::class, 'userAgentMetadata');
        $metadata->setAccessible(true);
        $this->assertSame('l', $metadata->invoke($client, null)['endpointSource']);

        $source = new \Darabonba\GatewaySpi\Models\AttributeMap([]);
        $source->key = ['endpointSource' => 'l', 'x-state' => 'before', 'x-delete' => 'before'];
        $source->attributes = ['x-delete-attr' => 'before'];
        $copy = new \ReflectionMethod(OpenApiClient::class, 'copyAttributeMap');
        $copy->setAccessible(true);
        $before = $copy->invoke($client, $source);
        $request = $copy->invoke($client, $source);
        $request->key['x-state'] = 'after';
        $request->key['endpointSource'] = 's';
        unset($request->key['x-delete']);
        $request->attributes = ['x-state-attr' => 'after'];
        $merge = new \ReflectionMethod(OpenApiClient::class, 'mergeAttributeMap');
        $merge->setAccessible(true);
        $merge->invoke($client, $source, $before, $request);
        $this->assertSame('after', $source->key['x-state']);
        $this->assertArrayNotHasKey('x-delete', $source->key);
        $this->assertSame('l', $source->key['endpointSource']);
        $this->assertSame('after', $source->attributes['x-state-attr']);
        $this->assertArrayNotHasKey('x-delete-attr', $source->attributes);

        $source->key = ['endpointSource' => 'l', 'x' => 'old'];
        $source->attributes = ['x' => 'old'];
        $beforeA = $copy->invoke($client, $source);
        $requestA = $copy->invoke($client, $source);
        $beforeB = $copy->invoke($client, $source);
        $requestB = $copy->invoke($client, $source);
        $requestB->key['x'] = 'new';
        $requestB->attributes['x'] = 'new';
        $merge->invoke($client, $source, $beforeB, $requestB);
        $merge->invoke($client, $source, $beforeA, $requestA);
        $this->assertSame('new', $source->key['x']);
        $this->assertSame('new', $source->attributes['x']);
        $this->assertSame('l', $source->key['endpointSource']);
    }

    public function testUserAgentPhase2SpiEndpointChanges()
    {
        self::ensureMockServer();
        $params = new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/',
            'method' => 'POST',
            'authType' => 'Anonymous',
            'style' => 'RPC',
            'reqBodyType' => 'formData',
            'bodyType' => 'json',
        ]);
        foreach ([[null, 'u'], ['p', 'u'], ['s', 'u']] as $case) {
            $config = self::createConfig();
            $config->protocol = 'HTTP';
            $config->endpoint = '127.0.0.1:8000';
            $client = new OpenApiClient($config);
            $client->setGatewayClient(new Phase2EndpointStubGateway($case[0]));
            $response = $client->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
            $wire = self::getResponseHeader($response['headers'], 'user-agent');
            $this->checkWireContains(' acua/1.0.0 (', $wire);
            $this->checkWireContains(';ep=' . $case[1] . ';', $wire);
            $this->checkWireContains(';pv=n;', $wire);
        }

        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = 'configured-endpoint.invalid';
        $client = new OpenApiClient($config);
        $client->setGatewayClient(new SigningStubGateway());
        $request = self::createOpenApiRequest();
        $request->endpointOverride = '127.0.0.1:8000';
        $response = $client->execute($params, $request, self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ep=p;', $wire);
        $this->checkWireContains(';pv=n;', $wire);
    }

    public function testPropertyOnlyGatewayUserAgentIsPreserved()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = '127.0.0.1:8000';
        $client = new OpenApiClient($config);
        $gateway = new PropertyOnlyGateway();
        $client->setGatewayClient($gateway);
        $params = new Params([
            'action' => 'TestAPI', 'version' => '2022-06-01', 'protocol' => 'HTTPS',
            'pathname' => '/', 'method' => 'POST', 'authType' => 'Anonymous',
            'style' => 'RPC', 'reqBodyType' => 'formData', 'bodyType' => 'json',
        ]);
        $response = $client->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $this->assertSame('gateway-property', self::getResponseHeader($response['headers'], 'user-agent'));
        $this->assertSame(['gateway-property'], $gateway->seen);
    }

    public function testUserAgentFinalAuthoritySourceRules()
    {
        self::ensureMockServer();
        $params = new Params([
            'action' => 'TestAPI', 'version' => '2022-06-01', 'protocol' => 'HTTPS',
            'pathname' => '/', 'method' => 'POST', 'authType' => 'Anonymous',
            'style' => 'RPC', 'reqBodyType' => 'formData', 'bodyType' => 'json',
        ]);

        $product = new OpenApiClient(new Config(['protocol' => 'HTTP']));
        $productId = new \ReflectionProperty(OpenApiClient::class, '_productId');
        $productId->setAccessible(true);
        $productId->setValue($product, 'test');
        $product->setGatewayClient(new Phase2FinalAuthorityStubGateway('127.0.0.1:8000', null));
        $response = $product->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ep=l;', $wire);

        $provided = new OpenApiClient(new Config(['protocol' => 'HTTP', 'endpoint' => 'original.invalid']));
        $provided->setGatewayClient(new Phase2FinalAuthorityStubGateway('127.0.0.1:8000', 'p'));
        $response = $provided->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ep=p;', $wire);

        $unknown = new OpenApiClient(new Config(['protocol' => 'HTTP', 'endpoint' => 'original.invalid']));
        $unknown->setGatewayClient(new Phase2FinalAuthorityStubGateway(null, 's', '127.0.0.1:8000', true));
        $response = $unknown->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ep=u;', $wire);
    }

    public function testUserAgentFinalAuthorityEquivalenceAndGatewayOwnership()
    {
        self::ensureMockServer();
        $params = new Params([
            'action' => 'TestAPI', 'version' => '2022-06-01', 'protocol' => 'HTTPS',
            'pathname' => '/', 'method' => 'POST', 'authType' => 'Anonymous',
            'style' => 'RPC', 'reqBodyType' => 'formData', 'bodyType' => 'json',
        ]);
        $attributes = new \ReflectionProperty(OpenApiClient::class, '_attributeMap');
        $attributes->setAccessible(true);

        $equivalent = new OpenApiClient(new Config(['protocol' => 'HTTP', 'endpoint' => 'original.invalid']));
        $equivalent->setGatewayClient(new Phase2FinalAuthorityRegressionGateway(
            'localhost:8000', 'LOCALHOST:8000', true, 'p'));
        $response = $equivalent->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $this->checkWireContains(';ep=p;', self::getResponseHeader($response['headers'], 'user-agent'));

        $empty = new OpenApiClient(new Config(['protocol' => 'HTTP']));
        $attributes->getValue($empty)->key['endpointSource'] = 'l';
        $empty->setGatewayClient(new Phase2FinalAuthorityRegressionGateway(
            '127.0.0.1:8000', null, true));
        $response = $empty->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $this->checkWireContains(';ep=u;', self::getResponseHeader($response['headers'], 'user-agent'));

        $gatewayUserAgent = 'gateway-config acua/1.0.0 (ep=p;pv=n)';
        $configured = new OpenApiClient(new Config(['protocol' => 'HTTP', 'endpoint' => 'original.invalid']));
        $configured->setGatewayClient(new Phase2FinalAuthorityRegressionGateway(
            '127.0.0.1:8000', null, false, null, $gatewayUserAgent));
        $response = $configured->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $this->assertSame($gatewayUserAgent, self::getResponseHeader($response['headers'], 'user-agent'));

        $mixedGateway = new Phase2FinalAuthorityRegressionGateway(
            '127.0.0.1:8000', null, false, null, null, $gatewayUserAgent);
        $mixed = new OpenApiClient(new Config(['protocol' => 'HTTP', 'endpoint' => 'original.invalid']));
        $attributes->getValue($mixed)->key['endpointSource'] = 'p';
        $mixed->setGatewayClient($mixedGateway);
        $mixed->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $this->assertSame($gatewayUserAgent, $mixedGateway->responseGatewayUserAgent);
    }

    public function testUserAgentSuffixOverlayMergesStateWithoutPersistingDefault()
    {
        self::ensureMockServer();
        $params = new Params([
            'action' => 'TestAPI', 'version' => '2022-06-01', 'protocol' => 'HTTPS',
            'pathname' => '/', 'method' => 'POST', 'authType' => 'Anonymous',
            'style' => 'RPC', 'reqBodyType' => 'formData', 'bodyType' => 'json',
        ]);
        $client = new OpenApiClient(new Config([
            'protocol' => 'HTTP', 'endpoint' => '127.0.0.1:8000', 'endpointSuffix' => 'example.net'
        ]));
        $gateway = new Phase2SuffixStateGateway();
        $client->setGatewayClient($gateway);
        $client->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $client->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $this->assertSame([null, 'persisted'], $gateway->seen);
        $attributes = new \ReflectionProperty(OpenApiClient::class, '_attributeMap');
        $attributes->setAccessible(true);
        $this->assertArrayNotHasKey('endpointSuffix', $attributes->getValue($client)->key);
    }

    public function testUserAgentEmptySpiKeyDoesNotBlockRequest()
    {
        self::ensureMockServer();
        $params = new Params([
            'action' => 'TestAPI', 'version' => '2022-06-01', 'protocol' => 'HTTPS',
            'pathname' => '/', 'method' => 'POST', 'authType' => 'Anonymous',
            'style' => 'RPC', 'reqBodyType' => 'formData', 'bodyType' => 'json',
        ]);
        $client = new OpenApiClient(new Config([
            'protocol' => 'HTTP', 'endpoint' => '127.0.0.1:8000'
        ]));
        $client->setGatewayClient(new EmptyKeyGateway('127.0.0.1:8000'));
        $response = $client->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $this->assertSame(200, $response['statusCode']);
    }

    public function testUserAgentDisabledInsightsPreserveCallerOfficialSegment()
    {
        self::ensureMockServer();
        $params = new Params([
            'action' => 'TestAPI', 'version' => '2022-06-01', 'protocol' => 'HTTPS',
            'pathname' => '/', 'method' => 'POST', 'authType' => 'Anonymous',
            'style' => 'RPC', 'reqBodyType' => 'formData', 'bodyType' => 'json',
        ]);
        $client = new OpenApiClient(new Config([
            'protocol' => 'HTTP', 'endpoint' => 'original.invalid',
            'disableSdkUserAgentInsights' => true,
            'userAgent' => 'caller acua/1.0.0 (ep=p;pv=custom)'
        ]));
        $client->setGatewayClient(new Phase2FinalAuthorityRegressionGateway(
            '127.0.0.1:8000', '127.0.0.1:8000', true
        ));
        $response = $client->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains('acua/1.0.0 (ep=p;pv=custom)', $wire);
        $this->checkWireNotContains('acua/1.0.0 (ep=u;pv=custom)', $wire);
    }

    public function testUserAgentSpiLocationIsRequestScopedAndDoesNotLeak()
    {
        self::ensureMockServer();
        $params = new Params([
            'action' => 'TestAPI', 'version' => '2022-06-01', 'protocol' => 'HTTPS',
            'pathname' => '/', 'method' => 'POST', 'authType' => 'Anonymous',
            'style' => 'RPC', 'reqBodyType' => 'formData', 'bodyType' => 'json',
        ]);
        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = '127.0.0.1:8000';
        $client = new OpenApiClient($config);
        $attributes = new \ReflectionProperty(OpenApiClient::class, '_attributeMap');
        $attributes->setAccessible(true);
        $map = $attributes->getValue($client);
        $map->key['endpointSource'] = 's';
        $client->setGatewayClient(new Phase2EndpointStubGateway());
        $response = $client->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ep=u;', $wire);
        $this->assertSame('s', $map->key['endpointSource']);

        $map->key['endpointSource'] = 'l';
        $map->key['productVersion'] = '1.2.3';
        $client->setGatewayClient(new Phase2EndpointStubGateway('s'));
        $response = $client->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ep=u;', $wire);
        $this->assertSame('l', $map->key['endpointSource']);
        $client->setGatewayClient(new SigningStubGateway());
        $response = $client->execute($params, self::createOpenApiRequest(), self::createRuntimeOptions());
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ep=l;', $wire);
        $this->checkWireContains(';pv=1.2.3;', $wire);
    }

    public function testUserAgentDirectConfigAkEntryDegradesToType()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $config->securityToken = null;
        $config->type = null;
        $config->userAgent = "example";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/",
            "method" => "POST",
            "authType" => "AK",
            "style" => "RPC",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(' acua/1.0.0 (', $wire);
        $this->checkWireContains(';ep=p;', $wire);
        $this->checkWireContains(';pv=n;', $wire);
        // Released credential packages omit the acquisition path, so cp is the
        // type; the candidate package reports the caller parameter source.
        if (class_exists('AlibabaCloud\\Credentials\\Utils\\CredentialPath')) {
            $this->checkWireContains(';ac=n;cp=p,a;d=openapi-core@' . UseragentClient::OPENAPI_CORE_VERSION . ';', $wire);
            $this->checkWireNotContains('cp=u,a', $wire);
        } else {
            $this->checkWireContains(';ac=n;cp=u,a;d=openapi-core@' . UseragentClient::OPENAPI_CORE_VERSION . ';', $wire);
            $this->checkWireNotContains('cp=p,a', $wire);
        }
        $this->checkWireContains('acuc/0.1 (example)', $wire);
        $this->assertSame(1, substr_count($wire, 'example'));
    }

    public function testUserAgentAnonymousIgnoresConfiguredCredential()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $config->userAgent = "example";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/",
            "method" => "POST",
            "authType" => "Anonymous",
            "style" => "RPC",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ac=n;cp=n;', $wire);
        $this->checkWireNotContains('cp=p', $wire);
        $this->checkWireNotContains('cp=u', $wire);
    }

    public function testUserAgentAnonymousReportsInjectedBearerToken()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $request->headers['Authorization'] = 'Bearer caller-token';
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/",
            "method" => "POST",
            "authType" => "Anonymous",
            "style" => "RPC",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';cp=u,b;', $wire);
    }

    public function testUserAgentAnonymousReportsIdToken()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $request->headers['x-acs-zero-trust-idtoken'] = 'id-token';
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/",
            "method" => "POST",
            "authType" => "Anonymous",
            "style" => "RPC",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';cp=u,d;', $wire);
    }

    /**
     * Call the mock server with a credential stub whose snapshot carries a
     * credential path (or null when the provider cannot report one).
     *
     * @param string|null $credentialPath
     * @param string      $providerName
     * @return array
     */
    private function callApiWithSnapshotPath($credentialPath, $providerName)
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $config->accessKeyId = null;
        $config->accessKeySecret = null;
        $config->securityToken = null;
        $credential = new SnapshotCredential($credentialPath, $providerName);
        $config->credential = $credential;
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/",
            "method" => "POST",
            "authType" => "AK",
            "style" => "RPC",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        return [$response, $credential];
    }

    public function testUserAgentSnapshotCredentialExposesLegacyAccessors()
    {
        $model = new SnapshotCredentialModel('e,a,r,t', 'env/ram_role_arn');
        $snapshot = new \Darabonba\OpenApi\Internal\UserAgentSnapshotCredential($model);
        $this->assertSame($model, $snapshot->getCredential());
        $this->assertSame('sts', $snapshot->getType());
        $this->assertSame('snapshot-ak', $snapshot->getAccessKeyId());
        $this->assertSame('snapshot-secret', $snapshot->getAccessKeySecret());
        $this->assertSame('snapshot-token', $snapshot->getSecurityToken());
        $this->assertNull($snapshot->getBearerToken());
    }

    public function testUserAgentUsesCredentialPathFromSigningSnapshot()
    {
        $vectors = [
            ['e,a,r,t', 'env/ram_role_arn'],
            ['e,t,r,t', 'env/ram_role_arn'],
            ['e,w,t', 'env/oidc_role_arn'],
        ];
        foreach ($vectors as $vector) {
            list($response, $credential) = $this->callApiWithSnapshotPath($vector[0], $vector[1]);
            $wire = self::getResponseHeader($response['headers'], 'user-agent');
            $this->checkWireContains(';ac=n;cp=' . $vector[0] . ';d=openapi-core@' . UseragentClient::OPENAPI_CORE_VERSION . ';', $wire);
            $this->assertSame(1, $credential->acquisitions, 'expected one acquisition for cp=' . $vector[0]);
        }
    }

    public function testExecuteAcceptsCustomCredentialWithoutGetCredential()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = '127.0.0.1:8000';
        $config->accessKeyId = null;
        $config->accessKeySecret = null;
        $config->securityToken = null;
        $custom = new CustomCredentialWithoutSnapshot();
        $config->credential = $custom;
        $client = new OpenApiClient($config);
        $gateway = new CapturingCredentialGateway();
        $client->setGatewayClient($gateway);
        $response = $client->execute(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'RPC',
            'reqBodyType' => 'formData',
            'bodyType' => 'json',
        ]), self::createOpenApiRequest(), self::createRuntimeOptions());
        $this->assertSame(200, $response['statusCode']);
        $this->assertSame($custom, $gateway->credential);
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains('acua/1.0.0', $wire);
        $this->checkWireContains(';ep=p;', $wire);
        $this->checkWireContains(';pv=n;', $wire);
    }

    public function testRealCredentialPackageFeedsOneSnapshotToSigningAndUserAgent()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = '127.0.0.1:8000';
        $config->accessKeyId = null;
        $config->accessKeySecret = null;
        $config->securityToken = null;
        $credentialConfig = new \AlibabaCloud\Credentials\Credential\Config([
            'type' => 'access_key',
            'accessKeyId' => 'package-ak',
            'accessKeySecret' => 'package-secret',
        ]);
        $config->credential = new CountingPackageCredential($credentialConfig);
        $client = new OpenApiClient($config);
        $gateway = new SigningStubGateway();
        $client->setGatewayClient($gateway);
        $response = $client->execute(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'RPC',
            'reqBodyType' => 'formData',
            'bodyType' => 'json',
        ]), self::createOpenApiRequest(), self::createRuntimeOptions());
        $this->assertSame(1, $config->credential->acquisitions);
        $this->assertCount(1, $gateway->signed);
        $signed = $gateway->signed[0];
        if (!property_exists($signed, 'credentialPath') || $signed->credentialPath === null) {
            $this->markTestSkipped('installed credentials package predates credentialPath');
        }
        $this->assertSame('package-ak', $signed->getAccessKeyId());
        $this->assertSame('p,a', $signed->credentialPath);
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';cp=p,a;', $wire);
    }

    public function testSpiExecuteReportsSigningSnapshot()
    {
        self::ensureMockServer();
        $vectors = [
            ['e,w,t', 'oidc_role_arn', 'AK', 'n'],
            [null, 'env/ram_role_arn', 'AK', 'n'],
            ['e,w,t', 'oidc_role_arn', 'Anonymous', 'n'],
        ];
        foreach ($vectors as $vector) {
            $config = self::createConfig();
            $runtime = self::createRuntimeOptions();
            $config->protocol = 'HTTP';
            $config->endpoint = '127.0.0.1:8000';
            $config->accessKeyId = null;
            $config->accessKeySecret = null;
            $config->securityToken = null;
            $credential = new SnapshotCredential($vector[0], $vector[1]);
            $config->credential = $credential;
            $client = new OpenApiClient($config);
            $gateway = new SigningStubGateway();
            $client->setGatewayClient($gateway);
            $response = $client->execute(new Params([
                'action' => 'TestAPI',
                'version' => '2022-06-01',
                'protocol' => 'HTTPS',
                'pathname' => '/',
                'method' => 'POST',
                'authType' => $vector[2],
                'style' => 'RPC',
                'reqBodyType' => 'formData',
                'bodyType' => 'json',
            ]), self::createOpenApiRequest(), $runtime);
            $wire = self::getResponseHeader($response['headers'], 'user-agent');
            $expectedCp = $vector[2] === 'Anonymous' ? 'n' : ($vector[0] === null ? 'u,t' : $vector[0]);
            $this->checkWireContains(';ac=' . $vector[3] . ';cp=' . $expectedCp . ';', $wire);
            if ($vector[2] === 'Anonymous') {
                $this->assertSame(0, $credential->acquisitions);
                $this->assertCount(0, $gateway->signed);
            } else {
                $this->assertSame(1, $credential->acquisitions);
                $this->assertCount(1, $gateway->signed);
            }
        }
    }

    public function testUserAgentDegradesToTypeWithoutSnapshotPath()
    {
        // Provider-name inference is gone: an sts credential without a
        // credentialPath reports the actual auth type, not env/static_sts.
        list($response, $credential) = $this->callApiWithSnapshotPath(null, 'env/static_sts');
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';ac=n;cp=u,t;d=openapi-core@' . UseragentClient::OPENAPI_CORE_VERSION . ';', $wire);
        $this->assertFalse(strpos($wire, 'cp=e,t'));
        $this->assertSame(1, $credential->acquisitions);

        list($response, $credential) = $this->callApiWithSnapshotPath(null, 'env/ram_role_arn');
        $wire = self::getResponseHeader($response['headers'], 'user-agent');
        $this->checkWireContains(';cp=u,t;', $wire);
        $this->assertFalse(strpos($wire, 'cp=e,r,t'));
        $this->assertSame(1, $credential->acquisitions);
    }

    public function testCallApiForRPCWithV2Sign_AK_Form()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->signatureAlgorithm = "v2";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/",
            "method" => "POST",
            "authType" => "AK",
            "style" => "RPC",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
        if (is_array($response) && isset($response['AppId'])) {
            $this->assertEquals('test', $response['AppId']);
        }
    }

    public function testCallApiForRPCWithV2Sign_Anonymous_JSON()
    {
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->signatureAlgorithm = "v2";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/",
            "method" => "POST",
            "authType" => "Anonymous",
            "style" => "RPC",
            "reqBodyType" => "json",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
        if (is_array($response) && isset($response['AppId'])) {
            $this->assertEquals('test', $response['AppId']);
        }
    }

    public function testCallApiForROAWithV2Sign_HTTPS_AK_Form()
    {
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->signatureAlgorithm = "v2";
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/test",
            "method" => "POST",
            "authType" => "AK",
            "style" => "ROA",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
        if (is_array($response) && isset($response['AppId'])) {
            $this->assertEquals('test', $response['AppId']);
        }
    }

    public function testCallApiForROAWithV2Sign_Anonymous_JSON()
    {
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->signatureAlgorithm = "v2";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/test",
            "method" => "POST",
            "authType" => "Anonymous",
            "style" => "ROA",
            "reqBodyType" => "json",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
        if (is_array($response) && isset($response['AppId'])) {
            $this->assertEquals('test', $response['AppId']);
        }
    }

    public function testCallApiForRPCWithV3Sign_AK_Form()
    {
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/",
            "method" => "POST",
            "authType" => "AK",
            "style" => "RPC",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
        if (is_array($response) && isset($response['AppId'])) {
            $this->assertEquals('test', $response['AppId']);
        }
    }

    public function testCallApiForRPCWithV3Sign_Anonymous_JSON()
    {
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/",
            "method" => "POST",
            "authType" => "Anonymous",
            "style" => "RPC",
            "reqBodyType" => "json",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
        if (is_array($response) && isset($response['AppId'])) {
            $this->assertEquals('test', $response['AppId']);
        }
    }

    public function testCallApiForROAWithV3Sign_AK_Form()
    {
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/test",
            "method" => "POST",
            "authType" => "AK",
            "style" => "ROA",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
        if (is_array($response) && isset($response['AppId'])) {
            $this->assertEquals('test', $response['AppId']);
        }
    }

    public function testCallApiForROAWithV3Sign_Anonymous_JSON()
    {
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/test",
            "method" => "POST",
            "authType" => "Anonymous",
            "style" => "ROA",
            "reqBodyType" => "json",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
        if (is_array($response) && isset($response['AppId'])) {
            $this->assertEquals('test', $response['AppId']);
        }
    }

    public function testResponseBodyType()
    {
        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/test",
            "method" => "POST",
            "authType" => "AK",
            "style" => "ROA",
            "reqBodyType" => "formData",
            "bodyType" => "json"
        ]);
        $response = $client->callApi($params, $request, $runtime);
        $this->assertTrue(is_array($response));

        $params->bodyType = "array";
        $request->headers['bodytype'] = 'array';
        $response = $client->callApi($params, $request, $runtime);
        $this->assertTrue(is_array($response));
        // Mock server returns ["AppId", "ClassId", "UserId"] for array type
        $this->assertNotEmpty($response);

        $params->bodyType = "string";
        $request->headers['bodytype'] = 'string';
        $response = $client->callApi($params, $request, $runtime);
        // For string type, check if response body exists
        $this->assertNotEmpty($response);
        if (is_array($response) && isset($response['body'])) {
            $this->assertTrue(is_string($response['body']));
        }

        $params->bodyType = "byte";
        $request->headers['bodytype'] = 'byte';
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
    }

    public function testMockServerReadsFragmentedSSERequest()
    {
        self::ensureMockServer();
        $socket = stream_socket_client('tcp://127.0.0.1:8000', $errno, $errstr, 5);
        $this->assertTrue(is_resource($socket), $errstr);
        stream_set_timeout($socket, 5);
        $body = '{"key":"value"}';
        $padding = str_repeat('x', 2048);
        $request = "POST /sse HTTP/1.1\r\nHost: 127.0.0.1:8000\r\n" .
            "Content-Type: application/json\r\nContent-Length: " . strlen($body) . "\r\n" .
            "for-test: sdk\r\nX-Padding: " . $padding . "\r\n\r\n" . $body;
        try {
            fwrite($socket, substr($request, 0, 64));
            usleep(50000);
            fwrite($socket, substr($request, 64));
            $response = stream_get_contents($socket);
        } finally {
            fclose($socket);
        }
        $parts = explode("\r\n\r\n", $response, 2);
        $this->assertCount(2, $parts);
        $this->assertSame(1, preg_match_all('/^Content-Type:/mi', $parts[0], $matches));
        $this->assertSame(0, preg_match('/^Content-Length:/mi', $parts[0]));
        $this->assertTrue(strpos($parts[0], 'text/event-stream;charset=UTF-8') !== false);
        $this->assertTrue(strpos($parts[0], $padding) !== false);
        $this->assertSame(5, substr_count($parts[1], 'event: flow'));
    }

    public function testCallSSEApiWithSignV3()
    {
        $this->assertCallSSEApiWithSignV3Once();
    }

    private function assertCallSSEApiWithSignV3Once()
    {
        self::ensureMockServer();

        // 额外等待确保 Mock 服务器完全启动 (for CI environments)
        usleep(500000); // 0.5秒

        $config = self::createConfig();
        $runtime = self::createRuntimeOptions();
        $config->protocol = "HTTP";
        $config->endpoint = "127.0.0.1:8000";
        $client = new OpenApiClient($config);
        $request = self::createOpenApiRequest();
        $params = new Params([
            "action" => "TestAPI",
            "version" => "2022-06-01",
            "protocol" => "HTTPS",
            "pathname" => "/sse",
            "method" => "POST",
            "authType" => "AK",
            "style" => "ROA",
            "reqBodyType" => "json",
            "bodyType" => "sse"
        ]);
        $response = $client->callSSEApi($params, $request, $runtime);

        $events = [];

        // SSE events are typically separated by double newline
        foreach ($response as $event) {
            $this->assertEquals(200, $event->statusCode);
            $headers = $event->headers;
            // Header map casing differs across PHP/Guzzle; look up case-insensitively.
            $this->assertEquals(
                'text/event-stream;charset=UTF-8',
                self::getResponseHeader($headers, 'Content-Type')
            );
            $this->assertEquals('sdk', self::getResponseHeader($headers, 'for-test'));
            $userAgentArray = explode(' ', self::getResponseHeader($headers, 'user-agent'));
            $this->assertEquals('acuc/0.1', implode(' ', array_slice($userAgentArray, -2, 1)));
            $this->assertEquals('(config.userAgent)', end($userAgentArray));
            $this->assertEquals('global-value', self::getResponseHeader($headers, 'global-key'));
            $this->assertEquals('extends-value', self::getResponseHeader($headers, 'extends-key'));
            $this->assertNotEmpty(self::getResponseHeader($headers, 'x-acs-signature-nonce'));
            $this->assertNotEmpty(self::getResponseHeader($headers, 'x-acs-date'));
            $this->assertEquals('application/json', self::getResponseHeader($headers, 'accept'));
            $event = $event->event->toArray();
            $events[] = json_decode($event['data'], true);
        }
        $expectedEvents = [
            ['count' => 0],
            ['count' => 1],
            ['count' => 2],
            ['count' => 3],
            ['count' => 4],
        ];
        $this->assertCount(5, $events);
        $this->assertEquals($expectedEvents, $events);
    }

    public function testThrottlingBackoffRetryListProductQuotas()
    {
        self::ensureThrottlingMockServer();
        self::resetThrottlingMockState(2, 1000);

        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = self::getThrottlingEndpoint();
        $config->retryOptions = self::createThrottlingRetryOptions();
        $client = new OpenApiClient($config);
        $runtime = self::createRuntimeOptions();

        $start = microtime(true);
        $response = $client->callApi(
            self::createListProductQuotasParams(),
            self::createListProductQuotasRequest(),
            $runtime
        );
        $elapsed = (microtime(true) - $start) * 1000;

        $this->assertEquals(200, $response['statusCode']);
        $headers = $response['headers'];
        $this->assertEquals('ProductCode=Ecs', self::getResponseHeader($headers, 'raw-body'));
        $this->assertEquals('ListProductQuotas', self::getResponseHeader($headers, 'x-acs-action'));
        $this->assertEquals('2020-05-10', self::getResponseHeader($headers, 'x-acs-version'));
        $this->assertEquals('A45EE076-334D-5012-9746-A8F828D20FD4', $response['body']['RequestId']);

        $state = self::readThrottlingMockState();
        $this->assertEquals(3, $state['requestCount']);
        $this->assertEquals('', $state['retryAttempts'][0]);
        $this->assertEquals('1', $state['retryAttempts'][1]);
        $this->assertEquals('2', $state['retryAttempts'][2]);
        $this->assertEquals('', $state['retryDelays'][0]);
        $this->assertEquals('1000', $state['retryDelays'][1]);
        $this->assertEquals('1000', $state['retryDelays'][2]);
        $this->assertGreaterThanOrEqual(1800, $elapsed);
    }

    public function testThrottlingBackoffRetryListProductQuotasExhausted()
    {
        self::ensureThrottlingMockServer();
        self::resetThrottlingMockState(2, 1);

        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = self::getThrottlingEndpoint();
        $config->retryOptions = new RetryOptions([
            'retryable' => true,
            'maxAttempts' => 2,
            'retryCondition' => [new RetryCondition([
                'maxAttempts' => 2,
                'errorCode' => ['Throttling', 'Throttling.User', 'Throttling.Api'],
                'maxDelay' => 60000,
            ])],
        ]);
        $client = new OpenApiClient($config);
        $runtime = self::createRuntimeOptions();

        try {
            $client->callApi(
                self::createListProductQuotasParams(),
                self::createListProductQuotasRequest(),
                $runtime
            );
            $this->fail('Expected throttling retry to be exhausted');
        } catch (DaraUnableRetryException $e) {
            $this->assertInstanceOf(ThrottlingException::class, $e->getLastException());
            $this->assertEquals('Throttling', $e->getLastException()->code);
        }

        $state = self::readThrottlingMockState();
        $this->assertEquals(2, $state['requestCount']);
    }

    public function testCallApiErrorsXmlEmptyAndDirectMethods()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = '127.0.0.1:8000';
        $client = new OpenApiClient($config);
        $runtime = self::createRuntimeOptions();
        $params = new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'ROA',
            'reqBodyType' => 'json',
            'bodyType' => 'json',
        ]);

        $errorTypes = ['error', 'error1', 'error2', 'xml', 'serverError'];
        foreach ($errorTypes as $bodyType) {
            $request = self::createOpenApiRequest();
            $request->headers['bodytype'] = $bodyType;
            try {
                $client->callApi($params, $request, $runtime);
                $this->fail('expected error for bodytype ' . $bodyType);
            } catch (\Exception $e) {
                $this->assertNotEmpty($e->getMessage());
            }
        }

        $request = self::createOpenApiRequest();
        $params->bodyType = 'binary';
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);
        $params->bodyType = 'none';
        $response = $client->callApi($params, $request, $runtime);
        $this->assertNotEmpty($response);

        $v2Config = self::createConfig();
        $v2Config->protocol = 'HTTP';
        $v2Config->signatureAlgorithm = 'v2';
        $v2Config->endpoint = '127.0.0.1:8000';
        $v2Client = new OpenApiClient($v2Config);
        $emptyParams = new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/empty',
            'method' => 'POST',
            'authType' => 'Anonymous',
            'style' => 'ROA',
            'reqBodyType' => 'json',
            'bodyType' => 'json',
        ]);
        $response = $v2Client->callApi($emptyParams, self::createOpenApiRequest(), $runtime);
        $this->assertTrue(isset($response['headers']));
        $emptyParams->reqBodyType = 'formData';
        $response = $v2Client->callApi($emptyParams, self::createOpenApiRequest(), $runtime);
        $this->assertTrue(isset($response['headers']));

        $failParams = new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'Anonymous',
            'style' => 'ROA',
            'reqBodyType' => 'json',
            'bodyType' => 'json',
        ]);
        $failRequest = self::createOpenApiRequest();
        $failRequest->headers['bodytype'] = 'serverError';
        try {
            $v2Client->callApi($failParams, $failRequest, $runtime);
            $this->fail('expected ROA json server error');
        } catch (\Exception $e) {
            $this->assertNotEmpty($e->getMessage());
        }
        $failParams->reqBodyType = 'formData';
        try {
            $v2Client->callApi($failParams, $failRequest, $runtime);
            $this->fail('expected ROA form server error');
        } catch (\Exception $e) {
            $this->assertNotEmpty($e->getMessage());
        }
        $failParams->style = 'RPC';
        $failParams->pathname = '/';
        try {
            $v2Client->callApi($failParams, $failRequest, $runtime);
            $this->fail('expected RPC server error');
        } catch (\Exception $e) {
            $this->assertNotEmpty($e->getMessage());
        }

        $bearer = new OpenApiClient(new Config([
            'bearerToken' => 'token',
            'endpoint' => '127.0.0.1:8000',
            'protocol' => 'HTTP',
        ]));
        $this->assertEquals('token', $bearer->getBearerToken());
        $this->assertEquals('bearer', $bearer->getType());
        $response = $bearer->callApi(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'ROA',
            'reqBodyType' => 'json',
            'bodyType' => 'json',
        ]), self::createOpenApiRequest(), $runtime);
        $this->assertNotEmpty($response);

        $directRequest = self::createOpenApiRequest();
        $this->assertNotEmpty($client->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'json', $directRequest, $runtime));
        $this->assertNotEmpty($client->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', 'json', $directRequest, $runtime));
        $this->assertNotEmpty($client->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', 'json', $directRequest, $runtime));
        $this->assertNotEmpty($client->doRequest(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'Anonymous',
            'style' => 'RPC',
            'reqBodyType' => 'json',
            'bodyType' => 'string',
        ]), $directRequest, $runtime));

        $client->setGatewayClient(null);
        $execConfig = self::createConfig();
        $execConfig->protocol = 'HTTP';
        $execConfig->endpoint = '127.0.0.1:8000';
        $execConfig->signatureVersion = 'v4';
        $execClient = new OpenApiClient($execConfig);
        $execClient->setGatewayClient(new ExtraStubGateway());
        $execClient->setRpcHeaders(['rpc-exec' => '1']);
        $response = $execClient->callApi(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'Anonymous',
            'style' => 'RPC',
            'reqBodyType' => 'json',
            'bodyType' => 'json',
        ]), self::createOpenApiRequest(), $runtime);
        $this->assertNotEmpty($response);
        $this->assertNotEmpty($execClient->execute(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'Anonymous',
            'style' => 'RPC',
            'reqBodyType' => 'json',
            'bodyType' => 'json',
        ]), self::createOpenApiRequest(), $runtime));
    }

    public function testDirectBodyTypesAndRequestBodies()
    {
        self::ensureMockServer();
        $config = self::createConfig();
        $config->protocol = 'HTTP';
        $config->endpoint = '127.0.0.1:8000';
        $client = new OpenApiClient($config);
        $runtime = self::createRuntimeOptions();
        $request = self::createOpenApiRequest();

        foreach (array('json', 'string', 'byte', 'none') as $bodyType) {
            $this->assertNotEmpty($client->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', $bodyType, $request, $runtime));
            $this->assertNotEmpty($client->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', $bodyType, $request, $runtime));
            $this->assertNotEmpty($client->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', $bodyType, $request, $runtime));
        }

        $formReq = self::createOpenApiRequest();
        $this->assertNotEmpty($client->doRequest(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'ROA',
            'reqBodyType' => 'formData',
            'bodyType' => 'array',
        ]), $formReq, $runtime));

        $v2Config = self::createConfig();
        $v2Config->protocol = 'HTTP';
        $v2Config->signatureAlgorithm = 'v2';
        $v2Config->endpoint = '127.0.0.1:8000';
        $v2 = new OpenApiClient($v2Config);
        $this->assertNotEmpty($v2->callApi(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/',
            'method' => 'POST',
            'authType' => 'Anonymous',
            'style' => 'RPC',
            'reqBodyType' => 'json',
            'bodyType' => 'string',
        ]), $request, $runtime));
        $this->assertNotEmpty($v2->callApi(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'ROA',
            'reqBodyType' => 'json',
            'bodyType' => 'none',
        ]), $request, $runtime));
        $this->assertNotEmpty($v2->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'none', $request, $runtime));
        $this->assertNotEmpty($v2->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/empty', 'json', $request, $runtime));
        $this->assertNotEmpty($v2->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/empty', 'json', $request, $runtime));
        $this->assertNotEmpty($v2->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', 'json', $request, $runtime));
        $this->assertNotEmpty($v2->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', 'string', $request, $runtime));
        $this->assertNotEmpty($v2->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', '/test', 'string', $request, $runtime));
        $this->assertNotEmpty($v2->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', '/test', 'json', $request, $runtime));
        $this->assertNotEmpty($v2->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', '/test', 'byte', $request, $runtime));
        $this->assertNotEmpty($v2->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', '/test', 'json', $request, $runtime));
        $this->assertNotEmpty($v2->callApi(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'RPC',
            'reqBodyType' => 'formData',
            'bodyType' => 'json',
        ]), $request, $runtime));
        $this->assertNotEmpty($v2->callApi(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'ROA',
            'reqBodyType' => 'json',
            'bodyType' => 'json',
        ]), $request, $runtime));
        $this->assertNotEmpty($v2->callApi(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'ROA',
            'reqBodyType' => 'formData',
            'bodyType' => 'json',
        ]), $request, $runtime));

        $client->setRpcHeaders(array('rpc-key' => 'rpc-value'));
        $this->assertNotEmpty($client->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'json', $request, $runtime));

        $xmlRequest = self::createOpenApiRequest();
        $xmlRequest->headers['bodytype'] = 'xml';
        try {
            $client->doRequest(new Params([
                'action' => 'TestAPI',
                'version' => '2022-06-01',
                'protocol' => 'HTTPS',
                'pathname' => '/test',
                'method' => 'POST',
                'authType' => 'Anonymous',
                'style' => 'ROA',
                'reqBodyType' => 'json',
                'bodyType' => 'json',
            ]), $xmlRequest, $runtime);
            $this->fail('expected xml error');
        } catch (\Exception $e) {
            $this->assertNotEmpty($e->getMessage());
        }
        try {
            $client->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', 'json', $xmlRequest, $runtime);
        } catch (\Exception $e) {
            $this->assertNotEmpty($e->getMessage());
        }
        try {
            $client->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', 'json', $xmlRequest, $runtime);
        } catch (\Exception $e) {
            $this->assertNotEmpty($e->getMessage());
        }
        try {
            $client->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'json', $xmlRequest, $runtime);
        } catch (\Exception $e) {
            $this->assertNotEmpty($e->getMessage());
        }

        $execConfig = self::createConfig();
        $execConfig->protocol = 'HTTP';
        $execConfig->endpoint = '127.0.0.1:8000';
        $execConfig->signatureVersion = 'v4';
        $execClient = new OpenApiClient($execConfig);
        $execClient->setGatewayClient(new ExtraStubGateway());
        $hostReq = self::createOpenApiRequest();
        $hostReq->hostMap = array('region' => 'cn-hangzhou');
        $hostReq->endpointOverride = '127.0.0.1:8000';
        foreach (array('json', 'string', 'byte', 'none', 'array') as $execBodyType) {
            $this->assertNotEmpty($execClient->execute(new Params([
                'action' => 'TestAPI',
                'version' => '2022-06-01',
                'protocol' => 'HTTPS',
                'pathname' => '/test',
                'method' => 'POST',
                'authType' => 'AK',
                'style' => 'RPC',
                'reqBodyType' => 'formData',
                'bodyType' => $execBodyType,
            ]), $hostReq, $runtime));
        }

        $sm3Config = self::createConfig();
        $sm3Config->protocol = 'HTTP';
        $sm3Config->endpoint = '127.0.0.1:8000';
        $sm3Config->signatureAlgorithm = 'ACS3-HMAC-SM3';
        $sm3 = new OpenApiClient($sm3Config);
        $this->assertNotEmpty($sm3->callApi(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'RPC',
            'reqBodyType' => 'formData',
            'bodyType' => 'json',
        ]), $request, $runtime));

        $bearer = new OpenApiClient(new Config([
            'bearerToken' => 'token',
            'endpoint' => '127.0.0.1:8000',
            'protocol' => 'HTTP',
        ]));
        $this->assertNotEmpty($bearer->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', 'json', $request, $runtime));
        $this->assertNotEmpty($bearer->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', '/test', 'json', $request, $runtime));
        $this->assertNotEmpty($bearer->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', '/test', 'json', $request, $runtime));
        $this->assertNotEmpty($bearer->doRequest(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'AK',
            'style' => 'ROA',
            'reqBodyType' => 'json',
            'bodyType' => 'json',
        ]), $request, $runtime));
        $emptyRoa = $client->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/empty', 'json', $request, $runtime);
        $this->assertTrue(isset($emptyRoa['headers']));
        $plainReq = new OpenApiRequest();
        $emptyPlain = $client->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/empty', 'json', $plainReq, $runtime);
        $this->assertTrue(isset($emptyPlain['headers']));
        $emptyForm = $client->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/empty', 'json', $plainReq, $runtime);
        $this->assertTrue(isset($emptyForm['headers']));
        $arrayReq = new OpenApiRequest(array(
            'headers' => array('bodytype' => 'array'),
        ));
        $this->assertNotEmpty($client->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'array', $arrayReq, $runtime));
        $this->assertNotEmpty($client->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', 'array', $arrayReq, $runtime));
        $this->assertNotEmpty($client->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', 'array', $arrayReq, $runtime));
        $this->assertNotEmpty($client->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', 'binary', $request, $runtime));
        $this->assertNotEmpty($client->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', 'binary', $request, $runtime));
        $this->assertNotEmpty($client->doROARequestWithForm('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'Anonymous', '/test', 'binary', $request, $runtime));
        $this->assertNotEmpty($client->doRequest(new Params([
            'action' => 'TestAPI',
            'version' => '2022-06-01',
            'protocol' => 'HTTPS',
            'pathname' => '/test',
            'method' => 'POST',
            'authType' => 'Anonymous',
            'style' => 'ROA',
            'reqBodyType' => 'json',
            'bodyType' => 'binary',
        ]), $request, $runtime));
        $noCred = new OpenApiClient(new Config([
            'endpoint' => '127.0.0.1:8000',
            'protocol' => 'HTTP',
        ]));
        try {
            $noCred->doRPCRequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', 'json', $request, $runtime);
            $this->fail('expected missing credential');
        } catch (\Exception $e) {
            $this->assertNotEmpty($e->getMessage());
        }
        try {
            $noCred->doROARequest('TestAPI', '2022-06-01', 'HTTPS', 'POST', 'AK', '/test', 'json', $request, $runtime);
            $this->fail('expected missing credential');
        } catch (\Exception $e) {
            $this->assertNotEmpty($e->getMessage());
        }
    }

    public function testEndpointSuffix()
    {
        putenv('ALIBABA_CLOUD_ENDPOINT_SUFFIX=example.com');
        try {
            $fromEnv = new OpenApiClient(new Config([
                'endpoint' => 'example.com',
            ]));
            $build = new \ReflectionMethod(OpenApiClient::class, 'attributeMapWithEndpointSuffix');
            $build->setAccessible(true);
            $mapped = $build->invoke($fromEnv);
            $this->assertEquals('example.com', $mapped->key['endpointSuffix']);

            $explicit = new OpenApiClient(new Config([
                'endpoint' => 'example.com',
                'endpointSuffix' => 'example.net',
            ]));
            $property = new \ReflectionProperty(OpenApiClient::class, '_attributeMap');
            $property->setAccessible(true);
            $original = new \Darabonba\GatewaySpi\Models\AttributeMap([]);
            $original->key = array('signatureTypePrefix' => 'ACS4-');
            $property->setValue($explicit, $original);
            $mapped = $build->invoke($explicit);
            $this->assertEquals('example.net', $mapped->key['endpointSuffix']);
            $this->assertEquals('ACS4-', $mapped->key['signatureTypePrefix']);
            $this->assertFalse(isset($original->key['endpointSuffix']));
            foreach (array('', " \t\r\n", 'caller.example') as $value) {
                $original->key['endpointSuffix'] = $value;
                $original->attributes = array('kept' => 'value');
                $mapped = $build->invoke($explicit);
                $this->assertEquals(trim($value) === '' ? 'example.net' : $value, $mapped->key['endpointSuffix']);
                $this->assertEquals($value, $original->key['endpointSuffix']);
                $this->assertEquals('value', $mapped->attributes['kept']);
                if (trim($value) === '') {
                    $mapped->attributes['kept'] = 'changed';
                    $this->assertEquals('value', $original->attributes['kept']);
                    $this->assertNotSame($original, $mapped);
                } else {
                    $this->assertSame($original, $mapped);
                }
            }
            $restored = Config::fromMap(array('endpointSuffix' => 'example.net'));
            $this->assertEquals('example.net', $restored->endpointSuffix);
            $this->assertEquals('example.net', $restored->toMap()['endpointSuffix']);
        } finally {
            putenv('ALIBABA_CLOUD_ENDPOINT_SUFFIX');
        }

        $bare = new OpenApiClient(new Config([
            'endpoint' => 'example.com',
        ]));
        $build = new \ReflectionMethod(OpenApiClient::class, 'attributeMapWithEndpointSuffix');
        $build->setAccessible(true);
        $mapped = $build->invoke($bare);
        $this->assertTrue($mapped->key === null || !isset($mapped->key['endpointSuffix']));
    }

    public function testEndpointSuffixAllRequestPaths()
    {
        $seen = [];
        $stack = \GuzzleHttp\HandlerStack::create(function ($request, array $options) use (&$seen) {
            $seen[] = $request->getUri()->getHost();
            return new \GuzzleHttp\Promise\FulfilledPromise(new \GuzzleHttp\Psr7\Response(200, [], ''));
        });
        \AlibabaCloud\Dara\Dara::config(['handler' => $stack]);
        try {
            foreach (['doRPCRequest', 'doROARequest', 'doROARequestWithForm', 'doRequest', 'callApi', 'callSSEApi'] as $method) {
                foreach ([
                    ['ecs.aliyuncs.com', '', 'ecs.aliyuncs.alibaba'],
                    ['ecs.aliyuncs.com', 'oss-cn-hangzhou.aliyuncs.com', 'oss-cn-hangzhou.aliyuncs.alibaba'],
                    ['ecs.aliyun.com', '', 'ecs.aliyun.com'],
                    ['ecs.aliyuncs.alibaba', '', 'ecs.aliyuncs.alibaba'],
                ] as $item) {
                    $client = new OpenApiClient(new Config(['endpoint' => $item[0], 'endpointSuffix' => 'aliyuncs.alibaba']));
                    $request = new OpenApiRequest(['endpointOverride' => $item[1]]);
                    $runtime = new RuntimeOptions(['autoretry' => false, 'maxAttempts' => 1]);
                    $params = new Params(['action' => 'Test', 'version' => '2020-01-01', 'protocol' => 'HTTPS', 'method' => 'GET', 'pathname' => '/', 'authType' => 'Anonymous', 'style' => 'ROA', 'reqBodyType' => 'json', 'bodyType' => 'string']);
                    $seen = [];
                    if ($method === 'doRPCRequest') {
                        $client->doRPCRequest('Test', '2020-01-01', 'HTTPS', 'GET', 'Anonymous', 'string', $request, $runtime);
                    } elseif ($method === 'doROARequest' || $method === 'doROARequestWithForm') {
                        $client->$method('Test', '2020-01-01', 'HTTPS', 'GET', 'Anonymous', '/', 'string', $request, $runtime);
                    } elseif ($method === 'callSSEApi') {
                        foreach ($client->callSSEApi($params, $request, $runtime) as $event) { }
                    } else {
                        $client->$method($params, $request, $runtime);
                    }
                    $this->assertSame([$item[2]], $seen, $method);
                }
            }
        } finally {
            \AlibabaCloud\Dara\Dara::config([]);
        }
    }

    public function testRequestEndpointSuffix()
    {
        $resolve = new \ReflectionMethod(OpenApiClient::class, 'endpointForRequest');
        $resolve->setAccessible(true);
        $client = new OpenApiClient(new Config(['endpoint' => 'ecs.aliyuncs.com', 'endpointSuffix' => ' ALIYUNCS.ALIBABA ']));
        $request = new OpenApiRequest([]);
        $this->assertEquals('ecs.aliyuncs.alibaba', $resolve->invoke($client, $request));
        foreach (array(
            'oss-cn-hangzhou.aliyuncs.com' => 'oss-cn-hangzhou.aliyuncs.alibaba',
            'ecs.aliyun.com' => 'ecs.aliyun.com',
            'ecs.aliyuncs.alibaba' => 'ecs.aliyuncs.alibaba',
        ) as $endpoint => $expected) {
            $request->endpointOverride = $endpoint;
            $this->assertEquals($expected, $resolve->invoke($client, $request));
        }
        $attributes = new \ReflectionProperty(OpenApiClient::class, '_attributeMap');
        $attributes->setAccessible(true);
        $map = new \Darabonba\GatewaySpi\Models\AttributeMap([]);
        $map->key = array('endpointSuffix' => 'aliyuncs.com');
        $attributes->setValue($client, $map);
        $request->endpointOverride = '';
        $this->assertEquals('ecs.aliyuncs.com', $resolve->invoke($client, $request));
        $map->key['endpointSuffix'] = 'evil.com';
        $this->assertEquals('ecs.evil.com', $resolve->invoke($client, $request));
    }

    public function testIpv4OnlyIsPassedToRuntime()
    {
        $resolves = [];
        $stack = \GuzzleHttp\HandlerStack::create(function ($request, array $options) use (&$resolves) {
            $resolves[] = isset($options['force_ip_resolve']) ? $options['force_ip_resolve'] : null;
            return new \GuzzleHttp\Promise\FulfilledPromise(new \GuzzleHttp\Psr7\Response(
                200,
                ['Content-Type' => 'application/json'],
                '{"RequestId":"ipv4-only"}'
            ));
        });
        \AlibabaCloud\Dara\Dara::config(['handler' => $stack]);

        $spi = new Ipv4OnlyStubGateway();

        $paths = [
            ['ACS3-HMAC-SHA256', null, 'RPC', 'formData', false],
            ['v2', null, 'RPC', 'formData', false],
            ['v2', null, 'ROA', 'json', false],
            ['v2', null, 'ROA', 'formData', false],
            ['ACS3-HMAC-SHA256', 'v4', 'RPC', 'formData', true],
        ];
        // [Config.ipv4Only, expected force_ip_resolve] — ipv4Only is Client Config only
        $settings = [
            [null, null],
            [true, 'v4'],
            [false, null],
        ];
        try {
            foreach ($paths as $path) {
                list($algorithm, $signatureVersion, $style, $reqBodyType, $gateway) = $path;
                foreach ($settings as $setting) {
                    list($configIpv4Only, $expected) = $setting;
                    $config = self::createConfig();
                    $config->protocol = 'HTTP';
                    $config->endpoint = 'ecs.aliyuncs.com';
                    $config->signatureAlgorithm = $algorithm;
                    $config->signatureVersion = $signatureVersion;
                    $config->ipv4Only = $configIpv4Only;
                    $client = new OpenApiClient($config);
                    if ($gateway) {
                        $client->setGatewayClient($spi);
                    }
                    $runtime = self::createRuntimeOptions();
                    $params = new Params([
                        'action' => 'TestAPI',
                        'version' => '2022-06-01',
                        'protocol' => 'HTTP',
                        'pathname' => '/',
                        'method' => 'POST',
                        'authType' => 'AK',
                        'style' => $style,
                        'reqBodyType' => $reqBodyType,
                        'bodyType' => 'json',
                    ]);

                    $resolves = [];
                    $client->callApi($params, self::createOpenApiRequest(), $runtime);
                    $this->assertSame([$expected], $resolves, json_encode([$path, $setting]));
                }
            }
        } finally {
            \AlibabaCloud\Dara\Dara::config([]);
        }
    }
}

class Ipv4OnlyStubGateway extends \Darabonba\GatewaySpi\Client
{
    public function modifyConfiguration($context, $attributeMap)
    {
    }

    public function modifyRequest($context, $attributeMap)
    {
        $context->request->headers['host'] = 'ecs.aliyuncs.com';
    }

    public function modifyResponse($context, $attributeMap)
    {
        $context->response->deserializedBody = (string) $context->response->body;
    }
}
