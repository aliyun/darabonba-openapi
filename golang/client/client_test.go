package client

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"io/ioutil"
	"net"
	"net/http"
	"net/http/httptest"
	"regexp"
	"strconv"
	"strings"
	"testing"
	"time"

	pop "github.com/alibabacloud-go/alibabacloud-gateway-pop/client"
	openapiutil "github.com/alibabacloud-go/darabonba-openapi/v2/utils"
	websocketutils "github.com/alibabacloud-go/darabonba-openapi/v2/websocketUtils"
	util "github.com/alibabacloud-go/tea-utils/v2/service"
	"github.com/alibabacloud-go/tea/dara"
	"github.com/alibabacloud-go/tea/tea"
	tea_util "github.com/alibabacloud-go/tea/utils"
	credential "github.com/aliyun/credentials-go/credentials"
)

type mockHandler struct {
	content string
}

// throttlingMockHandler simulates quotas ListProductQuotas throttling with x-acs-retry-after.
type throttlingMockHandler struct {
	throttleCount int
	retryAfterMS  int
	requestCount  int
	retryAttempts []string
	retryDelays   []string
}

func (mock *throttlingMockHandler) ServeHTTP(w http.ResponseWriter, req *http.Request) {
	mock.requestCount++
	mock.retryAttempts = append(mock.retryAttempts, req.Header.Get("x-acs-retry-attempts"))
	mock.retryDelays = append(mock.retryDelays, req.Header.Get("x-acs-retry-delay"))

	if req.Header != nil {
		nv := 0
		for k, vv := range req.Header {
			if k != "Content-Length" {
				nv += len(vv)
			}
		}
		sv := make([]string, nv)
		for k, vv := range req.Header {
			if k != "Content-Length" {
				n := copy(sv, vv)
				w.Header()[k] = sv[:n:n]
				sv = sv[n:]
			}
		}
	}
	w.Header().Set("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")
	body, _ := util.ReadAsString(req.Body)
	w.Header().Set("raw-body", tea.StringValue(body))

	if mock.requestCount <= mock.throttleCount {
		w.Header().Set("x-acs-retry-after", strconv.Itoa(mock.retryAfterMS))
		responseBody := "{\"Code\":\"Throttling\",\"Message\":\"Request was denied due to user flow control.\",\"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"}"
		w.WriteHeader(400)
		w.Write([]byte(responseBody))
		return
	}

	responseBody := "{\"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\",\"Quotas\":[]}"
	w.WriteHeader(200)
	w.Write([]byte(responseBody))
}

// errorCode is optional; when empty defaults to Throttling.
type retryAfterOnlyMockHandler struct {
	errorCode    string
	retryAfterMS int
	withHeader   bool
	requestCount int
}

func (mock *retryAfterOnlyMockHandler) ServeHTTP(w http.ResponseWriter, req *http.Request) {
	mock.requestCount++
	w.Header().Set("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")
	if mock.withHeader {
		w.Header().Set("x-acs-retry-after", strconv.Itoa(mock.retryAfterMS))
	}
	code := mock.errorCode
	if code == "" {
		code = "Throttling"
	}
	responseBody := fmt.Sprintf(`{"Code":"%s","Message":"denied","RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4"}`, code)
	w.WriteHeader(400)
	w.Write([]byte(responseBody))
}

func (mock *mockHandler) handleSSE(w http.ResponseWriter, req *http.Request) {
	headers := map[string]string{
		"Content-Type":  "text/event-stream",
		"Cache-Control": "no-cache",
		"Connection":    "keep-alive",
	}
	w.WriteHeader(200)
	for key, value := range headers {
		w.Header().Set(key, value)
	}

	flusher, ok := w.(http.Flusher)
	if !ok {
		http.Error(w, "Streaming not supported", http.StatusInternalServerError)
		return
	}

	count := 0
	ticker := time.NewTicker(100 * time.Millisecond)
	defer ticker.Stop()

	for range ticker.C {
		if count >= 5 {
			break
		}

		_, err := fmt.Fprintf(w, "data: %s\nevent: flow\nid: sse-test\nretry: 3\n:heartbeat\n\n", fmt.Sprintf(`{"count": %d}`, count))
		if err != nil {
			fmt.Println("Error writing to client:", err)
			break
		}

		flusher.Flush()
		count++
	}

	// Ensure any buffered data is sent to client before closing
	flusher.Flush()
}

func (mock *mockHandler) ServeHTTP(w http.ResponseWriter, req *http.Request) {
	if req.URL.Path == "/sse" {
		mock.handleSSE(w, req)
		return
	}

	if req.Header != nil {
		nv := 0
		for k, vv := range req.Header {
			if k != "Content-Length" {
				nv += len(vv)
			}
		}
		sv := make([]string, nv)
		for k, vv := range req.Header {
			if k != "Content-Length" {
				n := copy(sv, vv)
				w.Header()[k] = sv[:n:n]
				sv = sv[n:]
			}
		}
	}
	w.Header().Set("raw-query", req.URL.RawQuery)
	body, _ := util.ReadAsString(req.Body)
	w.Header().Set("raw-body", tea.StringValue(body))
	w.Header().Set("x-acs-request-id", "A45EE076-334D-5012-9746-A8F828D20FD4")
	responseBody := "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}"
	switch mock.content {
	case "array":
		responseBody = "[\"AppId\", \"ClassId\", \"UserId\"]"
		w.WriteHeader(200)
		w.Write([]byte(responseBody))
	case "error":
		responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
			", \"Description\":\"error description\", \"AccessDeniedDetail\":{}}"
		w.WriteHeader(400)
		w.Write([]byte(responseBody))
	case "error1":
		responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
			", \"Description\":\"error description\", \"AccessDeniedDetail\":{}, \"accessDeniedDetail\":{\"test\": 1, \"test1\": \"str\"}}"
		w.WriteHeader(400)
		w.Write([]byte(responseBody))
	case "error2":
		responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
			", \"Description\":\"error description\", \"accessDeniedDetail\":{\"test\": 1, \"test1\": \"str\"}}"
		w.WriteHeader(400)
		w.Write([]byte(responseBody))
	case "serverError":
		responseBody = "{\"Code\":\"error code\", \"Message\":\"error message\", \"RequestId\":\"A45EE076-334D-5012-9746-A8F828D20FD4\"" +
			", \"Description\":\"error description\", \"accessDeniedDetail\":{\"test\": 1, \"test1\": \"str\"}}"
		w.WriteHeader(500)
		w.Write([]byte(responseBody))
	default:
		w.WriteHeader(200)
		w.Write([]byte(responseBody))
	}
}

func startMockHTTPServer(handler http.Handler) (*httptest.Server, string) {
	server := httptest.NewServer(handler)
	endpoint := strings.TrimPrefix(server.URL, "http://")
	return server, endpoint
}

func TestConfig(t *testing.T) {
	globalParameters := &GlobalParameters{
		Headers: map[string]*string{
			"global-key": tea.String("global-value"),
		},
		Queries: map[string]*string{
			"global-query": tea.String("global-value"),
		},
	}
	globalParameters.String()
	globalParameters.GoString()
	config := &Config{
		Endpoint:           tea.String("config.endpoint"),
		EndpointType:       tea.String("public"),
		Network:            tea.String("config.network"),
		Suffix:             tea.String("config.suffix"),
		Protocol:           tea.String("config.protocol"),
		Method:             tea.String("config.method"),
		RegionId:           tea.String("config.regionId"),
		UserAgent:          tea.String("config.userAgent"),
		ReadTimeout:        tea.Int(3000),
		ConnectTimeout:     tea.Int(3000),
		HttpProxy:          tea.String("config.httpProxy"),
		HttpsProxy:         tea.String("config.httpsProxy"),
		NoProxy:            tea.String("config.noProxy"),
		Socks5Proxy:        tea.String("config.socks5Proxy"),
		Socks5NetWork:      tea.String("config.socks5NetWork"),
		MaxIdleConns:       tea.Int(128),
		SignatureVersion:   tea.String("config.signatureVersion"),
		SignatureAlgorithm: tea.String("config.signatureAlgorithm"),
		GlobalParameters:   globalParameters,
		Key:                tea.String("config.key"),
		Cert:               tea.String("config.cert"),
		Ca:                 tea.String("config.ca"),
	}
	config.SetEndpoint("config.endpoint")
	config.SetEndpointType("public")
	config.SetNetwork("config.network")
	config.SetSuffix("config.suffix")
	config.SetProtocol("config.protocol")
	config.SetMethod("config.method")
	config.SetRegionId("config.regionId")
	config.SetUserAgent("config.userAgent")
	config.SetReadTimeout(3000)
	config.SetConnectTimeout(3000)
	config.SetHttpProxy("config.httpProxy")
	config.SetHttpsProxy("config.httpsProxy")
	config.SetNoProxy("config.noProxy")
	config.SetSocks5Proxy("config.socks5Proxy")
	config.SetSocks5NetWork("config.socks5NetWork")
	config.SetMaxIdleConns(128)
	config.SetSignatureVersion("config.signatureVersion")
	config.SetSignatureAlgorithm("config.signatureAlgorithm")
	config.SetGlobalParameters(globalParameters)
	config.SetKey("config.key")
	config.SetCert("config.cert")
	config.SetCa("config.ca")
	config.SetOpenPlatformEndpoint("openPlatform.aliyuncs.com")
	config.SetDisableHttp2(true)
	config.SetIpv4Only(true)
	tea_util.AssertEqual(t, true, tea.BoolValue(config.GetIpv4Only()))

	creConfig := &credential.Config{
		AccessKeyId:     tea.String("accessKeyId"),
		AccessKeySecret: tea.String("accessKeySecret"),
		SecurityToken:   tea.String("securityToken"),
		Type:            tea.String("sts"),
	}
	cred, _err := credential.NewCredential(creConfig)
	tea_util.AssertNil(t, _err)

	config.SetCredential(cred)
	config.String()
	config.GoString()
	client, _err := NewClient(nil)
	tea_util.AssertNotNil(t, _err)
	_err = client.CheckConfig(&Config{})
	tea_util.AssertNotNil(t, _err)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	ak, _ := client.GetAccessKeyId()
	tea_util.AssertEqual(t, "accessKeyId", tea.StringValue(ak))
	sk, _ := client.GetAccessKeySecret()
	tea_util.AssertEqual(t, "accessKeySecret", tea.StringValue(sk))
	token, _ := client.GetSecurityToken()
	tea_util.AssertEqual(t, "securityToken", tea.StringValue(token))
	ty, _ := client.GetType()
	tea_util.AssertEqual(t, "sts", tea.StringValue(ty))

	// bearer token
	creConfig = &credential.Config{
		BearerToken: tea.String("token"),
		Type:        tea.String("bearer"),
	}
	cred, _err = credential.NewCredential(creConfig)
	tea_util.AssertNil(t, _err)

	config.Credential = cred
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	ak, _ = client.GetAccessKeyId()
	tea_util.AssertEqual(t, "", tea.StringValue(ak))
	sk, _ = client.GetAccessKeySecret()
	tea_util.AssertEqual(t, "", tea.StringValue(sk))
	token, _ = client.GetSecurityToken()
	tea_util.AssertEqual(t, "", tea.StringValue(token))
	bearer, _ := client.GetBearerToken()
	tea_util.AssertEqual(t, "token", tea.StringValue(bearer))
	ty, _ = client.GetType()
	tea_util.AssertEqual(t, "bearer", tea.StringValue(ty))

	config.SetAccessKeyId("ak")
	config.SetAccessKeySecret("secret")
	config.SetSecurityToken("token")
	config.SetType("sts")
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	ak, _ = client.GetAccessKeyId()
	tea_util.AssertEqual(t, "ak", tea.StringValue(ak))
	sk, _ = client.GetAccessKeySecret()
	tea_util.AssertEqual(t, "secret", tea.StringValue(sk))
	token, _ = client.GetSecurityToken()
	tea_util.AssertEqual(t, "token", tea.StringValue(token))
	ty, _ = client.GetType()
	tea_util.AssertEqual(t, "sts", tea.StringValue(ty))

	config.SetType("bearer")
	config.SetBearerToken("token")
	config.AccessKeyId = nil
	config.AccessKeySecret = nil
	config.SecurityToken = nil
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	token, _ = client.GetBearerToken()
	tea_util.AssertEqual(t, "token", tea.StringValue(token))
	ty, _ = client.GetType()
	tea_util.AssertEqual(t, "bearer", tea.StringValue(ty))

	config.AccessKeyId = tea.String("ak")
	config.AccessKeySecret = tea.String("secret")
	config.Type = tea.String("access_key")
	config.SecurityToken = nil
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	ak, _ = client.GetAccessKeyId()
	tea_util.AssertEqual(t, "ak", tea.StringValue(ak))
	sk, _ = client.GetAccessKeySecret()
	tea_util.AssertEqual(t, "secret", tea.StringValue(sk))
	ty, _ = client.GetType()
	tea_util.AssertEqual(t, "access_key", tea.StringValue(ty))
	tea_util.AssertNil(t, client.Spi)
	tea_util.AssertNil(t, client.EndpointRule)
	tea_util.AssertNil(t, client.EndpointMap)
	tea_util.AssertNil(t, client.ProductId)
	tea_util.AssertEqual(t, "config.endpoint", tea.StringValue(client.Endpoint))
	tea_util.AssertEqual(t, "public", tea.StringValue(client.EndpointType))
	tea_util.AssertEqual(t, "config.network", tea.StringValue(client.Network))
	tea_util.AssertEqual(t, "config.suffix", tea.StringValue(client.Suffix))
	tea_util.AssertEqual(t, "config.protocol", tea.StringValue(client.Protocol))
	tea_util.AssertEqual(t, "config.method", tea.StringValue(client.Method))
	tea_util.AssertEqual(t, "config.regionId", tea.StringValue(client.RegionId))
	tea_util.AssertEqual(t, "config.userAgent", tea.StringValue(client.UserAgent))
	tea_util.AssertEqual(t, 3000, tea.IntValue(client.ReadTimeout))
	tea_util.AssertEqual(t, 3000, tea.IntValue(client.ConnectTimeout))
	tea_util.AssertEqual(t, "config.httpProxy", tea.StringValue(client.HttpProxy))
	tea_util.AssertEqual(t, "config.httpsProxy", tea.StringValue(client.HttpsProxy))
	tea_util.AssertEqual(t, "config.noProxy", tea.StringValue(client.NoProxy))
	tea_util.AssertEqual(t, "config.socks5Proxy", tea.StringValue(client.Socks5Proxy))
	tea_util.AssertEqual(t, "config.socks5NetWork", tea.StringValue(client.Socks5NetWork))
	tea_util.AssertEqual(t, 128, tea.IntValue(client.MaxIdleConns))
	tea_util.AssertEqual(t, "config.signatureVersion", tea.StringValue(client.SignatureVersion))
	tea_util.AssertEqual(t, "config.signatureAlgorithm", tea.StringValue(client.SignatureAlgorithm))
	tea_util.AssertEqual(t, "global-value", tea.StringValue(client.GlobalParameters.Headers["global-key"]))
	tea_util.AssertEqual(t, "global-value", tea.StringValue(client.GlobalParameters.Queries["global-query"]))
	tea_util.AssertEqual(t, "config.key", tea.StringValue(client.Key))
	tea_util.AssertEqual(t, "config.cert", tea.StringValue(client.Cert))
	tea_util.AssertEqual(t, "config.ca", tea.StringValue(client.Ca))
	tea_util.AssertEqual(t, true, tea.BoolValue(client.DisableHttp2))
	tea_util.AssertEqual(t, true, tea.BoolValue(client.Ipv4Only))

	globalParameters.SetHeaders(map[string]*string{
		"global-key": tea.String("test"),
	})
	globalParameters.SetQueries(map[string]*string{
		"global-query": tea.String("test"),
	})
	tea_util.AssertEqual(t, "test", tea.StringValue(client.GlobalParameters.Headers["global-key"]))
	tea_util.AssertEqual(t, "test", tea.StringValue(client.GlobalParameters.Queries["global-query"]))
	_err = client.CheckConfig(config)
	tea_util.AssertNil(t, _err)
}

func TestOpenApiRequest(t *testing.T) {
	query := map[string]*string{
		"key": tea.String("value"),
	}
	body := map[string]interface{}{
		"key": tea.String("value"),
	}
	headers := map[string]*string{
		"key": tea.String("value"),
	}
	hostMap := map[string]*string{
		"key": tea.String("value"),
	}
	req := &OpenApiRequest{}
	req.SetQuery(query)
	req.SetBody(body)
	req.SetHeaders(headers)
	req.SetHostMap(hostMap)
	req.SetEndpointOverride("test")
	req.SetStream(strings.NewReader("test"))
	req.GoString()
	req.String()

	tea_util.AssertEqual(t, "value", tea.StringValue(req.Headers["key"]))
	tea_util.AssertEqual(t, "value", tea.StringValue(req.Query["key"]))
	tea_util.AssertEqual(t, body, req.Body)
	tea_util.AssertEqual(t, "test", tea.StringValue(req.EndpointOverride))
	tea_util.AssertEqual(t, "value", tea.StringValue(req.HostMap["key"]))
	byt, _ := ioutil.ReadAll(req.Stream)
	tea_util.AssertEqual(t, "test", string(byt))
}

func TestParams(t *testing.T) {
	params := &Params{}
	params.SetAction("test")
	params.SetVersion("test")
	params.SetProtocol("test")
	params.SetPathname("test")
	params.SetMethod("test")
	params.SetAuthType("test")
	params.SetBodyType("test")
	params.SetReqBodyType("test")
	params.SetStyle("test")
	params.GoString()
	params.String()

	tea_util.AssertEqual(t, "test", tea.StringValue(params.Action))
	tea_util.AssertEqual(t, "test", tea.StringValue(params.Version))
	tea_util.AssertEqual(t, "test", tea.StringValue(params.Protocol))
	tea_util.AssertEqual(t, "test", tea.StringValue(params.Pathname))
	tea_util.AssertEqual(t, "test", tea.StringValue(params.Method))
	tea_util.AssertEqual(t, "test", tea.StringValue(params.AuthType))
	tea_util.AssertEqual(t, "test", tea.StringValue(params.BodyType))
	tea_util.AssertEqual(t, "test", tea.StringValue(params.ReqBodyType))
	tea_util.AssertEqual(t, "test", tea.StringValue(params.Style))
}

func CreateConfig() (_result *Config) {
	globalParameters := &GlobalParameters{
		Headers: map[string]*string{
			"global-key": tea.String("global-value"),
		},
		Queries: map[string]*string{
			"global-query": tea.String("global-value"),
		},
	}
	config := &Config{
		AccessKeyId:        tea.String("ak"),
		AccessKeySecret:    tea.String("secret"),
		SecurityToken:      tea.String("token"),
		Type:               tea.String("sts"),
		UserAgent:          tea.String("config.userAgent"),
		ReadTimeout:        tea.Int(3000),
		ConnectTimeout:     tea.Int(3000),
		MaxIdleConns:       tea.Int(128),
		SignatureVersion:   tea.String("config.signatureVersion"),
		SignatureAlgorithm: tea.String("ACS3-HMAC-SHA256"),
		GlobalParameters:   globalParameters,
	}
	_result = config
	return _result
}

func CreateBearerTokenConfig() (_result *Config) {
	creConfig := &credential.Config{
		BearerToken: tea.String("token"),
		Type:        tea.String("bearer"),
	}
	cred, _err := credential.NewCredential(creConfig)
	if _err != nil {
		return nil
	}
	config := &Config{
		Credential: cred,
	}
	_result = config
	return _result
}

func CreateAnonymousConfig() (_result *Config) {
	return &Config{}
}

func CreateRuntimeOptions() (_result *util.RuntimeOptions) {
	extendsParameters := &util.ExtendsParameters{
		Headers: map[string]*string{
			"extends-key": tea.String("extends-value"),
		},
		Queries: map[string]*string{
			"extends-key": tea.String("extends-value"),
		},
	}
	runtime := &util.RuntimeOptions{
		ReadTimeout:       tea.Int(4000),
		ConnectTimeout:    tea.Int(4000),
		MaxIdleConns:      tea.Int(100),
		Autoretry:         tea.Bool(true),
		MaxAttempts:       tea.Int(1),
		BackoffPolicy:     tea.String("no"),
		BackoffPeriod:     tea.Int(1),
		IgnoreSSL:         tea.Bool(true),
		ExtendsParameters: extendsParameters,
	}
	_result = runtime
	return _result
}

func CreateOpenApiRequest() (_result *OpenApiRequest) {
	query := map[string]interface{}{}
	query["key1"] = tea.String("value")
	query["key2"] = tea.Int(1)
	query["key3"] = tea.Bool(true)
	body := map[string]interface{}{}
	body["key1"] = tea.String("value")
	body["key2"] = tea.Int(1)
	body["key3"] = tea.Bool(true)
	headers := map[string]*string{
		"for-test": tea.String("sdk"),
	}
	req := &OpenApiRequest{
		Headers: headers,
		Query:   openapiutil.Query(query),
		Body:    openapiutil.ParseToMap(body),
	}
	_result = req
	return _result
}

func TestCallApiForRPCWithV2Sign_AK_Form(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "key1=value&key2=1&key3=true", headers["raw-body"])
	regx, _ := regexp.Compile("AccessKeyId=ak&Action=TestAPI&Format=json&SecurityToken=token&Signature=.+" +
		"&SignatureMethod=HMAC-SHA1&SignatureNonce=.+&SignatureVersion=1.0&Timestamp=.+&Version=2022-06-01" +
		"&extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=true")
	str, _ := util.AssertAsString(headers["raw-query"])
	find := regx.FindAllString(tea.StringValue(str), -1)
	tea_util.AssertNotNil(t, find)
	str, _ = util.AssertAsString(headers["user-agent"])
	has := strings.Contains(tea.StringValue(str), "TeaDSL/2 acua/0.5.0 (") && strings.Contains(tea.StringValue(str), " acuc/0.1 (config.userAgent)")
	tea_util.AssertEqual(t, true, has)
	tea_util.AssertEqual(t, "global-value", headers["global-key"])
	tea_util.AssertEqual(t, "2022-06-01", headers["x-acs-version"])
	tea_util.AssertEqual(t, "TestAPI", headers["x-acs-action"])
	tea_util.AssertEqual(t, "application/x-www-form-urlencoded", headers["content-type"])
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", headers["x-acs-request-id"])

	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	// bearer token
	config = CreateBearerTokenConfig()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	regx, _ = regexp.Compile("Action=TestAPI&BearerToken=token&Format=json" +
		"&SignatureNonce=.+&SignatureType=BEARERTOKEN&Timestamp=.+&Version=2022-06-01" +
		"&extends-key=extends-value&key1=value&key2=1&key3=true")
	str, _ = util.AssertAsString(headers["raw-query"])
	find = regx.FindAllString(tea.StringValue(str), -1)
	tea_util.AssertNotNil(t, find)
	// tea_util.AssertEqual(t, "bearer token", headers["authorization"])

	// Anonymous error
	config = CreateAnonymousConfig()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	_, _err = client.CallApi(params, request, runtime)
	err := _err.(*tea.SDKError)
	tea_util.AssertEqual(t, "InvalidCredentials", tea.StringValue(err.Code))
	tea_util.AssertEqual(t, "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", tea.StringValue(err.Message))
	client.DisableSDKError = tea.Bool(true)
	_, _err = client.CallApi(params, request, runtime)
	err2 := _err.(*ClientError)
	tea_util.AssertEqual(t, "InvalidCredentials", tea.StringValue(err2.GetCode()))
	tea_util.AssertEqual(t, "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", err2.Error())
}

func TestCallApiForRPCWithV2Sign_Anonymous_JSON(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("Anonymous"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("json"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "key1=value&key2=1&key3=true", headers["raw-body"])
	regx, _ := regexp.Compile("Action=TestAPI&Format=json&SignatureNonce=.+&Timestamp=.+&Version=2022-06-01" +
		"&extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=true")
	str, _ := util.AssertAsString(headers["raw-query"])
	find := regx.FindAllString(tea.StringValue(str), -1)
	tea_util.AssertNotNil(t, find)
	str, _ = util.AssertAsString(headers["user-agent"])
	has := strings.Contains(tea.StringValue(str), "TeaDSL/2 acua/0.5.0 (") && strings.Contains(tea.StringValue(str), " acuc/0.1 (config.userAgent)")
	tea_util.AssertEqual(t, true, has)
	tea_util.AssertEqual(t, "global-value", headers["global-key"])
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])
	tea_util.AssertEqual(t, "2022-06-01", headers["x-acs-version"])
	tea_util.AssertEqual(t, "TestAPI", headers["x-acs-action"])
	tea_util.AssertEqual(t, "application/x-www-form-urlencoded", headers["content-type"])
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", headers["x-acs-request-id"])

	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	client.SetRpcHeaders(map[string]*string{
		"extends-key": tea.String("test"),
	})
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", headers["extends-key"])
}

func TestCallApiForROAWithV2Sign_HTTPS_AK_Form(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/test", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "key1=value&key2=1&key3=true", headers["raw-body"])
	tea_util.AssertEqual(t, "extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=true", headers["raw-query"])
	str, _ := util.AssertAsString(headers["user-agent"])
	has := strings.Contains(tea.StringValue(str), "TeaDSL/2 acua/0.5.0 (") && strings.Contains(tea.StringValue(str), " acuc/0.1 (config.userAgent)")
	tea_util.AssertEqual(t, true, has)
	str, _ = util.AssertAsString(headers["authorization"])
	has = strings.Contains(tea.StringValue(str), "acs ak:")
	tea_util.AssertEqual(t, true, has)
	tea_util.AssertEqual(t, "global-value", headers["global-key"])
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])
	tea_util.AssertEqual(t, "sdk", headers["for-test"])
	tea_util.AssertNotNil(t, headers["date"])
	tea_util.AssertEqual(t, "application/json", headers["accept"])
	tea_util.AssertNotNil(t, headers["x-acs-signature-nonce"])
	tea_util.AssertEqual(t, "HMAC-SHA1", headers["x-acs-signature-method"])
	tea_util.AssertEqual(t, "1.0", headers["x-acs-signature-version"])
	tea_util.AssertEqual(t, "ak", headers["x-acs-accesskey-id"])
	tea_util.AssertEqual(t, "token", headers["x-acs-security-token"])
	tea_util.AssertEqual(t, "2022-06-01", headers["x-acs-version"])
	tea_util.AssertEqual(t, "TestAPI", headers["x-acs-action"])
	tea_util.AssertEqual(t, "application/x-www-form-urlencoded", headers["content-type"])
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", headers["x-acs-request-id"])

	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	client.SetRpcHeaders(map[string]*string{
		"extends-key": tea.String("test"),
	})
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])

	// bearer token
	config = CreateBearerTokenConfig()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	// tea_util.AssertEqual(t, "bearer token", headers["authorization"])
	tea_util.AssertEqual(t, "token", headers["x-acs-bearer-token"])
	tea_util.AssertEqual(t, "BEARERTOKEN", headers["x-acs-signature-type"])

	// Anonymous error
	config = CreateAnonymousConfig()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	_, _err = client.CallApi(params, request, runtime)
	err := _err.(*tea.SDKError)
	tea_util.AssertEqual(t, "InvalidCredentials", tea.StringValue(err.Code))
	tea_util.AssertEqual(t, "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", tea.StringValue(err.Message))

	params = &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("json"),
		BodyType:    tea.String("json"),
	}
	// bearer token
	config = CreateBearerTokenConfig()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	// tea_util.AssertEqual(t, "bearer token", headers["authorization"])
	tea_util.AssertEqual(t, "token", headers["x-acs-bearer-token"])
	tea_util.AssertEqual(t, "BEARERTOKEN", headers["x-acs-signature-type"])

	// Anonymous error
	config = CreateAnonymousConfig()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	_, _err = client.CallApi(params, request, runtime)
	err = _err.(*tea.SDKError)
	tea_util.AssertEqual(t, "InvalidCredentials", tea.StringValue(err.Code))
	tea_util.AssertEqual(t, "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", tea.StringValue(err.Message))

}

func TestCallApiForROAWithV2Sign_Anonymous_JSON(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/test", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("Anonymous"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("json"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"key1\":\"value\",\"key2\":1,\"key3\":true}", headers["raw-body"])
	tea_util.AssertEqual(t, "extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=true", headers["raw-query"])
	str, _ := util.AssertAsString(headers["user-agent"])
	has := strings.Contains(tea.StringValue(str), "TeaDSL/2 acua/0.5.0 (") && strings.Contains(tea.StringValue(str), " acuc/0.1 (config.userAgent)")
	tea_util.AssertEqual(t, true, has)
	tea_util.AssertEqual(t, "global-value", headers["global-key"])
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])
	tea_util.AssertEqual(t, "sdk", headers["for-test"])
	tea_util.AssertNotNil(t, headers["date"])
	tea_util.AssertEqual(t, "application/json", headers["accept"])
	tea_util.AssertNotNil(t, headers["x-acs-signature-nonce"])
	tea_util.AssertEqual(t, "HMAC-SHA1", headers["x-acs-signature-method"])
	tea_util.AssertEqual(t, "1.0", headers["x-acs-signature-version"])
	tea_util.AssertEqual(t, "2022-06-01", headers["x-acs-version"])
	tea_util.AssertEqual(t, "TestAPI", headers["x-acs-action"])
	tea_util.AssertEqual(t, "application/json; charset=utf-8", headers["content-type"])
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", headers["x-acs-request-id"])

	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	client.SetRpcHeaders(map[string]*string{
		"extends-key": tea.String("test"),
	})
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])
}

func TestCallApiForRPCWithV3Sign_AK_Form(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "key1=value&key2=1&key3=true", headers["raw-body"])
	tea_util.AssertEqual(t, "extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=true", headers["raw-query"])
	str, _ := util.AssertAsString(headers["user-agent"])
	has := strings.Contains(tea.StringValue(str), "TeaDSL/2 acua/0.5.0 (") && strings.Contains(tea.StringValue(str), " acuc/0.1 (config.userAgent)")
	tea_util.AssertEqual(t, true, has)
	str, _ = util.AssertAsString(headers["authorization"])
	has = strings.Contains(tea.StringValue(str), "ACS3-HMAC-SHA256 Credential=ak,"+
		"SignedHeaders=content-type;host;x-acs-accesskey-id;x-acs-action;x-acs-content-sha256;x-acs-credentials-provider;x-acs-date;x-acs-security-token;"+
		"x-acs-signature-nonce;x-acs-version,Signature=")
	tea_util.AssertEqual(t, true, has)
	tea_util.AssertEqual(t, "sdk", headers["for-test"])
	tea_util.AssertEqual(t, "global-value", headers["global-key"])
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])
	tea_util.AssertNotNil(t, headers["x-acs-date"])
	tea_util.AssertEqual(t, "application/json", headers["accept"])
	tea_util.AssertNotNil(t, headers["x-acs-signature-nonce"])
	tea_util.AssertNotNil(t, headers["x-acs-content-sha256"])
	tea_util.AssertEqual(t, "ak", headers["x-acs-accesskey-id"])
	tea_util.AssertEqual(t, "token", headers["x-acs-security-token"])
	tea_util.AssertEqual(t, "2022-06-01", headers["x-acs-version"])
	tea_util.AssertEqual(t, "TestAPI", headers["x-acs-action"])
	tea_util.AssertEqual(t, "application/x-www-form-urlencoded", headers["content-type"])
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", headers["x-acs-request-id"])
	tea_util.AssertEqual(t, "static_sts", headers["x-acs-credentials-provider"])

	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	client.SetRpcHeaders(map[string]*string{
		"extends-key": tea.String("test"),
	})
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", headers["extends-key"])

	// bearer token
	config = CreateBearerTokenConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	// tea_util.AssertEqual(t, "bearer token", headers["authorization"])
	tea_util.AssertEqual(t, "token", headers["x-acs-bearer-token"])
	tea_util.AssertEqual(t, "SignatureType=BEARERTOKEN&extends-key=extends-value&key1=value&key2=1&key3=true", headers["raw-query"])

	// Anonymous error
	config = CreateAnonymousConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	_, _err = client.CallApi(params, request, runtime)
	err := _err.(*tea.SDKError)
	tea_util.AssertEqual(t, "InvalidCredentials", tea.StringValue(err.Code))
	tea_util.AssertEqual(t, "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", tea.StringValue(err.Message))
}

func TestCallApiForRPCWithV3Sign_Anonymous_JSON(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("Anonymous"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("json"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"key1\":\"value\",\"key2\":1,\"key3\":true}", headers["raw-body"])
	tea_util.AssertEqual(t, "Format=json&extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=true", headers["raw-query"])
	str, _ := util.AssertAsString(headers["user-agent"])
	has := strings.Contains(tea.StringValue(str), "TeaDSL/2 acua/0.5.0 (") && strings.Contains(tea.StringValue(str), " acuc/0.1 (config.userAgent)")
	tea_util.AssertEqual(t, true, has)
	tea_util.AssertEqual(t, "sdk", headers["for-test"])
	tea_util.AssertEqual(t, "global-value", headers["global-key"])
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])
	tea_util.AssertNotNil(t, headers["x-acs-date"])
	tea_util.AssertEqual(t, "application/json", headers["accept"])
	tea_util.AssertNotNil(t, headers["x-acs-signature-nonce"])
	tea_util.AssertNotNil(t, headers["x-acs-content-sha256"])
	tea_util.AssertEqual(t, "2022-06-01", headers["x-acs-version"])
	tea_util.AssertEqual(t, "TestAPI", headers["x-acs-action"])
	tea_util.AssertEqual(t, "application/json; charset=utf-8", headers["content-type"])
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", headers["x-acs-request-id"])

	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	client.SetRpcHeaders(map[string]*string{
		"extends-key": tea.String("test"),
	})
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", headers["extends-key"])
}

func TestCallApiForROAWithV3Sign_AK_Form(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/test", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "key1=value&key2=1&key3=true", headers["raw-body"])
	tea_util.AssertEqual(t, "extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=true", headers["raw-query"])
	str, _ := util.AssertAsString(headers["user-agent"])
	has := strings.Contains(tea.StringValue(str), "TeaDSL/2 acua/0.5.0 (") && strings.Contains(tea.StringValue(str), " acuc/0.1 (config.userAgent)")
	tea_util.AssertEqual(t, true, has)
	str, _ = util.AssertAsString(headers["authorization"])
	has = strings.Contains(tea.StringValue(str), "ACS3-HMAC-SHA256 Credential=ak,"+
		"SignedHeaders=content-type;host;x-acs-accesskey-id;x-acs-action;x-acs-content-sha256;x-acs-credentials-provider;x-acs-date;x-acs-security-token;"+
		"x-acs-signature-nonce;x-acs-version,Signature=")
	tea_util.AssertEqual(t, true, has)
	tea_util.AssertEqual(t, "sdk", headers["for-test"])
	tea_util.AssertEqual(t, "global-value", headers["global-key"])
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])
	tea_util.AssertNotNil(t, headers["x-acs-date"])
	tea_util.AssertEqual(t, "application/json", headers["accept"])
	tea_util.AssertNotNil(t, headers["x-acs-signature-nonce"])
	tea_util.AssertNotNil(t, headers["x-acs-content-sha256"])
	tea_util.AssertEqual(t, "ak", headers["x-acs-accesskey-id"])
	tea_util.AssertEqual(t, "token", headers["x-acs-security-token"])
	tea_util.AssertEqual(t, "2022-06-01", headers["x-acs-version"])
	tea_util.AssertEqual(t, "TestAPI", headers["x-acs-action"])
	tea_util.AssertEqual(t, "application/x-www-form-urlencoded", headers["content-type"])
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", headers["x-acs-request-id"])
	tea_util.AssertEqual(t, "static_sts", headers["x-acs-credentials-provider"])

	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	client.SetRpcHeaders(map[string]*string{
		"extends-key": tea.String("test"),
	})
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])

	// bearer token
	config = CreateBearerTokenConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	// tea_util.AssertEqual(t, "bearer token", headers["authorization"])
	tea_util.AssertEqual(t, "token", headers["x-acs-bearer-token"])
	tea_util.AssertEqual(t, "BEARERTOKEN", headers["x-acs-signature-type"])

	// Anonymous error
	config = CreateAnonymousConfig()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err = NewClient(config)
	tea_util.AssertNil(t, _err)
	_, _err = client.CallApi(params, request, runtime)
	err := _err.(*tea.SDKError)
	tea_util.AssertEqual(t, "InvalidCredentials", tea.StringValue(err.Code))
	tea_util.AssertEqual(t, "Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.", tea.StringValue(err.Message))
}

func TestCallApiForROAWithV3Sign_Anonymous_JSON(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/test", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("Anonymous"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("json"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"key1\":\"value\",\"key2\":1,\"key3\":true}", headers["raw-body"])
	tea_util.AssertEqual(t, "extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=true", headers["raw-query"])
	str, _ := util.AssertAsString(headers["user-agent"])
	has := strings.Contains(tea.StringValue(str), "TeaDSL/2 acua/0.5.0 (") && strings.Contains(tea.StringValue(str), " acuc/0.1 (config.userAgent)")
	tea_util.AssertEqual(t, true, has)
	tea_util.AssertEqual(t, "sdk", headers["for-test"])
	tea_util.AssertEqual(t, "global-value", headers["global-key"])
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])
	tea_util.AssertNotNil(t, headers["x-acs-date"])
	tea_util.AssertEqual(t, "application/json", headers["accept"])
	tea_util.AssertNotNil(t, headers["x-acs-signature-nonce"])
	tea_util.AssertNotNil(t, headers["x-acs-content-sha256"])
	tea_util.AssertEqual(t, "2022-06-01", headers["x-acs-version"])
	tea_util.AssertEqual(t, "TestAPI", headers["x-acs-action"])
	tea_util.AssertEqual(t, "application/json; charset=utf-8", headers["content-type"])
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", headers["x-acs-request-id"])

	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	client.SetRpcHeaders(map[string]*string{
		"extends-key": tea.String("test"),
	})
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "extends-value", headers["extends-key"])
}

func TestResponseBodyType(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/test", &mockHandler{content: "json"})
	mux.Handle("/testArray", &mockHandler{content: "array"})
	mux.Handle("/testError", &mockHandler{content: "error"})
	mux.Handle("/testError1", &mockHandler{content: "error1"})
	mux.Handle("/testError2", &mockHandler{content: "error2"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	params.BodyType = tea.String("array")
	params.Pathname = tea.String("/testArray")
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	bodyArray, _err := util.AssertAsArray(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "AppId", bodyArray[0])
	tea_util.AssertEqual(t, "ClassId", bodyArray[1])
	tea_util.AssertEqual(t, "UserId", bodyArray[2])
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	params.BodyType = tea.String("string")
	params.Pathname = tea.String("/test")
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	bodyStr, _err := util.AssertAsString(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}", tea.StringValue(bodyStr))
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	params.BodyType = tea.String("binary")
	params.Pathname = tea.String("/test")
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	bodyStr, _err = util.ReadAsString(result["body"].(io.Reader))
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}", tea.StringValue(bodyStr))

	params.Pathname = tea.String("/testError")
	tryErr := func() (_e error) {
		defer func() {
			if r := tea.Recover(recover()); r != nil {
				_e = r
			}
		}()
		_, _err = client.CallApi(params, request, runtime)
		if _err != nil {
			return _err
		}
		return nil
	}()

	tea_util.AssertNotNil(t, tryErr)
	err := tryErr.(*tea.SDKError)
	tea_util.AssertEqual(t, "code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err.Message))

	tea_util.AssertEqual(t, 400, tea.IntValue(err.StatusCode))
	tea_util.AssertNil(t, err.AccessDeniedDetail["test"])

	params.Pathname = tea.String("/testError1")
	tryErr = func() (_e error) {
		defer func() {
			if r := tea.Recover(recover()); r != nil {
				_e = r
			}
		}()
		_, _err = client.CallApi(params, request, runtime)
		if _err != nil {
			return _err
		}
		return nil
	}()

	tea_util.AssertNotNil(t, tryErr)
	err = tryErr.(*tea.SDKError)
	tea_util.AssertEqual(t, "code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err.Message))

	tea_util.AssertEqual(t, 400, tea.IntValue(err.StatusCode))
	tea_util.AssertNil(t, err.AccessDeniedDetail["test"])

	params.Pathname = tea.String("/testError2")
	tryErr = func() (_e error) {
		defer func() {
			if r := tea.Recover(recover()); r != nil {
				_e = r
			}
		}()
		_, _err = client.CallApi(params, request, runtime)
		if _err != nil {
			return _err
		}
		return nil
	}()

	tea_util.AssertNotNil(t, tryErr)
	err = tryErr.(*tea.SDKError)
	tea_util.AssertEqual(t, "code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err.Message))

	tea_util.AssertEqual(t, 400, tea.IntValue(err.StatusCode))
	accessDeniedDetail := err.AccessDeniedDetail["test"].(json.Number)
	accessDeniedDetailNum, _ := accessDeniedDetail.Int64()
	accessDeniedDetailStr := err.AccessDeniedDetail["test1"]
	tea_util.AssertEqual(t, int64(1), accessDeniedDetailNum)
	tea_util.AssertEqual(t, "str", accessDeniedDetailStr)
}

func TestRequestBodyType(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/test", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	// formData
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	body := map[string]interface{}{}
	body["key1"] = tea.String("value")
	body["key2"] = tea.Int(1)
	body["key3"] = tea.Bool(true)
	request := &OpenApiRequest{
		Body: openapiutil.ParseToMap(body),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "key1=value&key2=1&key3=true", headers["raw-body"])
	tea_util.AssertEqual(t, "application/x-www-form-urlencoded", headers["content-type"])

	// json
	params.ReqBodyType = tea.String("json")
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"key1\":\"value\",\"key2\":1,\"key3\":true}", headers["raw-body"])
	tea_util.AssertEqual(t, "application/json; charset=utf-8", headers["content-type"])

	// byte
	params.ReqBodyType = tea.String("byte")
	byteBody := util.ToBytes(tea.String("test byte"))
	request = &OpenApiRequest{
		Body: byteBody,
	}
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test byte", headers["raw-body"])
	tea_util.AssertEqual(t, "text/plain; charset=utf-8", headers["content-type"])

	// stream
	params.ReqBodyType = tea.String("binary")
	streamBody := strings.NewReader("test byte")
	request = &OpenApiRequest{
		Stream: streamBody,
	}
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)

	headers, _err = util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test byte", headers["raw-body"])
	tea_util.AssertEqual(t, "application/octet-stream", headers["content-type"])
}

func TestResponseBodyTypeRPC(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/", &mockHandler{content: "string"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}

	params.BodyType = tea.String("string")
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	bodyStr, _err := util.AssertAsString(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}", tea.StringValue(bodyStr))
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	params.BodyType = tea.String("binary")
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	bodyStr, _err = util.ReadAsString(result["body"].(io.Reader))
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}", tea.StringValue(bodyStr))
}

func TestResponseBodyTypeROA(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/test", &mockHandler{content: "json"})
	mux.Handle("/testArray", &mockHandler{content: "array"})
	mux.Handle("/testError", &mockHandler{content: "error"})
	mux.Handle("/testError1", &mockHandler{content: "error1"})
	mux.Handle("/testError2", &mockHandler{content: "error2"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	result, _err := client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	body, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "test", body["AppId"])
	tea_util.AssertEqual(t, "test", body["ClassId"])
	tea_util.AssertEqual(t, "123", body["UserId"].(json.Number).String())
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	params.BodyType = tea.String("array")
	params.Pathname = tea.String("/testArray")
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	bodyArray, _err := util.AssertAsArray(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "AppId", bodyArray[0])
	tea_util.AssertEqual(t, "ClassId", bodyArray[1])
	tea_util.AssertEqual(t, "UserId", bodyArray[2])
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	params.BodyType = tea.String("string")
	params.Pathname = tea.String("/test")
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	bodyStr, _err := util.AssertAsString(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}", tea.StringValue(bodyStr))
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	params.BodyType = tea.String("binary")
	params.Pathname = tea.String("/test")
	result, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNil(t, _err)
	bodyStr, _err = util.ReadAsString(result["body"].(io.Reader))
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "{\"AppId\":\"test\", \"ClassId\":\"test\", \"UserId\":123}", tea.StringValue(bodyStr))

	params.Pathname = tea.String("/testError")
	tryErr := func() (_e error) {
		defer func() {
			if r := tea.Recover(recover()); r != nil {
				_e = r
			}
		}()
		_, _err = client.CallApi(params, request, runtime)
		if _err != nil {
			return _err
		}
		return nil
	}()

	tea_util.AssertNotNil(t, tryErr)
	err := tryErr.(*tea.SDKError)
	tea_util.AssertEqual(t, "code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err.Message))

	tea_util.AssertEqual(t, 400, tea.IntValue(err.StatusCode))
	tea_util.AssertNil(t, err.AccessDeniedDetail["test"])

	params.Pathname = tea.String("/testError1")
	tryErr = func() (_e error) {
		defer func() {
			if r := tea.Recover(recover()); r != nil {
				_e = r
			}
		}()
		_, _err = client.CallApi(params, request, runtime)
		if _err != nil {
			return _err
		}
		return nil
	}()

	tea_util.AssertNotNil(t, tryErr)
	err = tryErr.(*tea.SDKError)
	tea_util.AssertEqual(t, "code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err.Message))

	tea_util.AssertEqual(t, 400, tea.IntValue(err.StatusCode))
	tea_util.AssertNil(t, err.AccessDeniedDetail["test"])

	params.Pathname = tea.String("/testError2")
	tryErr = func() (_e error) {
		defer func() {
			if r := tea.Recover(recover()); r != nil {
				_e = r
			}
		}()
		_, _err = client.CallApi(params, request, runtime)
		if _err != nil {
			return _err
		}
		return nil
	}()

	tea_util.AssertNotNil(t, tryErr)
	err = tryErr.(*tea.SDKError)
	tea_util.AssertEqual(t, "code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err.Message))

	tea_util.AssertEqual(t, 400, tea.IntValue(err.StatusCode))
	accessDeniedDetail, _ := err.AccessDeniedDetail["test"].(json.Number)
	accessDeniedDetailNum, _ := accessDeniedDetail.Int64()
	tea_util.AssertEqual(t, int64(1), accessDeniedDetailNum)
	tea_util.AssertEqual(t, "str", err.AccessDeniedDetail["test1"])
}

func TestRetryWithError(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/", &mockHandler{content: "serverError"})
	mux.Handle("/test", &mockHandler{content: "serverError"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	runtime.Autoretry = tea.Bool(true)
	runtime.MaxAttempts = tea.Int(3)
	runtime.BackoffPolicy = tea.String("fix")
	runtime.BackoffPeriod = tea.Int(1)

	config.Protocol = tea.String("HTTP")
	config.SignatureAlgorithm = tea.String("v2")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()

	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("Anonymous"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	_, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNotNil(t, _err)
	err := _err.(*tea.SDKError)
	tea_util.AssertEqual(t, "code: 500, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err.Message))
	client.DisableSDKError = tea.Bool(true)
	_, _err = client.CallApi(params, request, runtime)
	err2 := _err.(*ServerError)
	tea_util.AssertEqual(t, 500, tea.IntValue(err2.GetStatusCode()))
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err2.GetRequestId()))
	tea_util.AssertEqual(t, "code: 500, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", err2.Error())

	client.DisableSDKError = tea.Bool(false)
	params = &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("Anonymous"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	_, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNotNil(t, _err)
	err = _err.(*tea.SDKError)
	tea_util.AssertEqual(t, "code: 500, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err.Message))

	params = &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("Anonymous"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("json"),
		BodyType:    tea.String("json"),
	}
	_, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNotNil(t, _err)
	err = _err.(*tea.SDKError)
	tea_util.AssertEqual(t, "code: 500, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4", tea.StringValue(err.Message))

	params = &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("Anonymous"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("json"),
		BodyType:    tea.String("json"),
	}
	client.ProductId = tea.String("test")
	gatewayClient, _err := pop.NewClient()
	tea_util.AssertNil(t, _err)
	client.SetGatewayClient(gatewayClient)
	_, _err = client.Execute(params, request, runtime)
	tea_util.AssertNotNil(t, _err)

	params = &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/test"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("Anonymous"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("json"),
		BodyType:    tea.String("binary"),
	}
	result, _err := client.Execute(params, request, runtime)
	tea_util.AssertNotNil(t, _err)
	tea_util.AssertNil(t, result["body"])
}

func TestCallSSeApiWithV3Sign_AK_Form(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/sse", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()
	config := CreateConfig()
	runtime := CreateRuntimeOptions()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	request := CreateOpenApiRequest()
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/sse"),
		Method:      tea.String("GET"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}

	// fmt.Println("response:", result)
	// fmt.Println("response error:", _err)
	// tea_util.AssertNil(t, _err)
	events := []*dara.SSEEvent{}

	result := make(chan *SSEResponse, 1)
	yieldErr := make(chan error, 1)
	go client.CallSSEApi(params, request, runtime, result, yieldErr)

	for resp := range result {
		events = append(events, resp.Event)
	}

	_err = <-yieldErr
	tea_util.AssertNil(t, _err)

	// for _err = range yieldErr {
	// 	tea_util.AssertNil(t, _err)
	// }
	tea_util.AssertEqual(t, len(events), 5)

	for index, event := range events {
		data := fmt.Sprintf(`{"count": %d}`, index)
		tea_util.AssertEqual(t, data, tea.StringValue(event.Data))
		tea_util.AssertEqual(t, "sse-test", tea.StringValue(event.Id))
		tea_util.AssertEqual(t, "flow", tea.StringValue(event.Event))
	}
}

func createThrottlingRetryOptions() *dara.RetryOptions {
	return &dara.RetryOptions{
		Retryable:   true,
		MaxAttempts: 3,
		RetryCondition: []*dara.RetryCondition{
			{
				MaxAttempts: 3,
				ErrorCode:   []string{"Throttling", "Throttling.User", "Throttling.Api"},
				MaxDelay:    60000,
			},
		},
	}
}

func TestThrottlingBackoffRetry_ListProductQuotas(t *testing.T) {
	const retryAfterMS = 100
	handler := &throttlingMockHandler{
		throttleCount: 2,
		retryAfterMS:  retryAfterMS,
	}
	server := httptest.NewServer(handler)
	defer server.Close()

	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	config.RetryOptions = createThrottlingRetryOptions()
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)

	body := map[string]interface{}{
		"ProductCode": tea.String("Ecs"),
	}
	request := &OpenApiRequest{
		Body: openapiutil.ParseToMap(body),
	}
	params := &Params{
		Action:      tea.String("ListProductQuotas"),
		Version:     tea.String("2020-05-10"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	runtime := CreateRuntimeOptions()

	start := time.Now()
	result, _err := client.CallApi(params, request, runtime)
	elapsed := time.Since(start)
	tea_util.AssertNil(t, _err)

	tea_util.AssertEqual(t, 3, handler.requestCount)
	tea_util.AssertEqual(t, "", handler.retryAttempts[0])
	tea_util.AssertEqual(t, "1", handler.retryAttempts[1])
	tea_util.AssertEqual(t, "2", handler.retryAttempts[2])
	tea_util.AssertEqual(t, "", handler.retryDelays[0])
	tea_util.AssertEqual(t, "100", handler.retryDelays[1])
	tea_util.AssertEqual(t, "100", handler.retryDelays[2])
	// 期望 sleep 单位为毫秒：2 次重试 * 100ms ≈ 200ms。
	// 下限 150ms 容忍调度抖动；上限 5s 防御回归（若 Sleep 又被误当成秒，则会 ≈200s）。
	if elapsed < 150*time.Millisecond {
		t.Fatalf("expected throttling backoff delay >= 150ms, elapsed %v", elapsed)
	}
	if elapsed > 5*time.Second {
		t.Fatalf("throttling backoff suspiciously slow, elapsed %v (sleep unit regression?)", elapsed)
	}

	headers, _err := util.AssertAsMap(result["headers"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "ProductCode=Ecs", headers["raw-body"])
	tea_util.AssertEqual(t, "ListProductQuotas", headers["x-acs-action"])
	tea_util.AssertEqual(t, "2020-05-10", headers["x-acs-version"])
	tea_util.AssertEqual(t, "200", result["statusCode"].(json.Number).String())

	respBody, _err := util.AssertAsMap(result["body"])
	tea_util.AssertNil(t, _err)
	tea_util.AssertEqual(t, "A45EE076-334D-5012-9746-A8F828D20FD4", respBody["RequestId"])
}

func TestThrottlingBackoffRetry_ListProductQuotasExhausted(t *testing.T) {
	handler := &throttlingMockHandler{
		throttleCount: 3,
		retryAfterMS:  1,
	}
	server := httptest.NewServer(handler)
	defer server.Close()

	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	config.RetryOptions = createThrottlingRetryOptions()
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	client.DisableSDKError = tea.Bool(true)

	body := map[string]interface{}{
		"ProductCode": tea.String("Ecs"),
	}
	request := &OpenApiRequest{
		Body: openapiutil.ParseToMap(body),
	}
	params := &Params{
		Action:      tea.String("ListProductQuotas"),
		Version:     tea.String("2020-05-10"),
		Protocol:    tea.String("HTTPS"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	runtime := CreateRuntimeOptions()

	_, _err = client.CallApi(params, request, runtime)
	tea_util.AssertNotNil(t, _err)
	throttlingErr, ok := _err.(*ThrottlingError)
	if !ok {
		t.Fatalf("expected ThrottlingError, got %T", _err)
	}
	tea_util.AssertEqual(t, "Throttling", tea.StringValue(throttlingErr.Code))
	tea_util.AssertEqual(t, 3, handler.requestCount)
}

func TestThrottlingDetectedByRetryAfterHeader_NotByErrorCode(t *testing.T) {
	handler := &retryAfterOnlyMockHandler{
		errorCode:    "ServiceUnavailable",
		retryAfterMS: 250,
		withHeader:   true,
	}
	server := httptest.NewServer(handler)
	defer server.Close()

	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	client.DisableSDKError = tea.Bool(true)

	params := &Params{
		Action:      tea.String("ListProductQuotas"),
		Version:     tea.String("2020-05-10"),
		Protocol:    tea.String("HTTP"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	request := &OpenApiRequest{
		Body: openapiutil.ParseToMap(map[string]interface{}{"ProductCode": tea.String("Ecs")}),
	}
	_, _err = client.CallApi(params, request, CreateRuntimeOptions())
	tea_util.AssertNotNil(t, _err)
	throttlingErr, ok := _err.(*ThrottlingError)
	if !ok {
		t.Fatalf("expected ThrottlingError for x-acs-retry-after, got %T: %v", _err, _err)
	}
	tea_util.AssertEqual(t, "ServiceUnavailable", tea.StringValue(throttlingErr.Code))
	tea_util.AssertEqual(t, int64(250), tea.Int64Value(throttlingErr.RetryAfter))
}

func TestThrottlingDetectedByRetryAfterHeader_DoRPCRequestV2(t *testing.T) {
	handler := &retryAfterOnlyMockHandler{
		errorCode:    "ServiceUnavailable",
		retryAfterMS: 180,
		withHeader:   true,
	}
	server := httptest.NewServer(handler)
	defer server.Close()

	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	config.SignatureAlgorithm = tea.String("v2")
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	client.DisableSDKError = tea.Bool(true)

	params := &Params{
		Action:      tea.String("ListProductQuotas"),
		Version:     tea.String("2020-05-10"),
		Protocol:    tea.String("HTTP"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	request := &OpenApiRequest{
		Body: openapiutil.ParseToMap(map[string]interface{}{"ProductCode": tea.String("Ecs")}),
	}
	_, _err = client.CallApi(params, request, CreateRuntimeOptions())
	tea_util.AssertNotNil(t, _err)
	throttlingErr, ok := _err.(*ThrottlingError)
	if !ok {
		t.Fatalf("expected ThrottlingError via DoRPCRequest, got %T: %v", _err, _err)
	}
	tea_util.AssertEqual(t, "ServiceUnavailable", tea.StringValue(throttlingErr.Code))
	tea_util.AssertEqual(t, int64(180), tea.Int64Value(throttlingErr.RetryAfter))
}

func TestThrottlingDetectedByRetryAfterHeader_WithCtx(t *testing.T) {
	handler := &retryAfterOnlyMockHandler{
		errorCode:    "TooManyRequests",
		retryAfterMS: 90,
		withHeader:   true,
	}
	server := httptest.NewServer(handler)
	defer server.Close()

	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	client.DisableSDKError = tea.Bool(true)

	params := &Params{
		Action:      tea.String("ListProductQuotas"),
		Version:     tea.String("2020-05-10"),
		Protocol:    tea.String("HTTP"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	request := &OpenApiRequest{
		Body: openapiutil.ParseToMap(map[string]interface{}{"ProductCode": tea.String("Ecs")}),
	}
	_, _err = client.CallApiWithCtx(context.Background(), params, request, CreateRuntimeOptions())
	tea_util.AssertNotNil(t, _err)
	throttlingErr, ok := _err.(*ThrottlingError)
	if !ok {
		t.Fatalf("expected ThrottlingError via CallApiWithCtx, got %T: %v", _err, _err)
	}
	tea_util.AssertEqual(t, "TooManyRequests", tea.StringValue(throttlingErr.Code))
	tea_util.AssertEqual(t, int64(90), tea.Int64Value(throttlingErr.RetryAfter))
}

func TestThrottlingDetectedByRetryAfterHeader_DoRPCWithCtxV2(t *testing.T) {
	handler := &retryAfterOnlyMockHandler{
		errorCode:    "ServiceUnavailable",
		retryAfterMS: 70,
		withHeader:   true,
	}
	server := httptest.NewServer(handler)
	defer server.Close()

	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	config.SignatureAlgorithm = tea.String("v2")
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	client.DisableSDKError = tea.Bool(true)

	params := &Params{
		Action:      tea.String("ListProductQuotas"),
		Version:     tea.String("2020-05-10"),
		Protocol:    tea.String("HTTP"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	request := &OpenApiRequest{
		Body: openapiutil.ParseToMap(map[string]interface{}{"ProductCode": tea.String("Ecs")}),
	}
	_, _err = client.CallApiWithCtx(context.Background(), params, request, CreateRuntimeOptions())
	tea_util.AssertNotNil(t, _err)
	throttlingErr, ok := _err.(*ThrottlingError)
	if !ok {
		t.Fatalf("expected ThrottlingError via DoRPCRequestWithCtx, got %T: %v", _err, _err)
	}
	tea_util.AssertEqual(t, int64(70), tea.Int64Value(throttlingErr.RetryAfter))
}

func TestThrottlingDetectedByRetryAfterHeader_DoROARequest(t *testing.T) {
	handler := &retryAfterOnlyMockHandler{
		errorCode:    "ServiceUnavailable",
		retryAfterMS: 60,
		withHeader:   true,
	}
	server := httptest.NewServer(handler)
	defer server.Close()

	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	config.SignatureAlgorithm = tea.String("v2")
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	client.DisableSDKError = tea.Bool(true)

	params := &Params{
		Action:      tea.String("GetFoo"),
		Version:     tea.String("2020-05-10"),
		Protocol:    tea.String("HTTP"),
		Pathname:    tea.String("/foo"),
		Method:      tea.String("GET"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("json"),
		BodyType:    tea.String("json"),
	}
	request := &OpenApiRequest{}
	_, _err = client.CallApi(params, request, CreateRuntimeOptions())
	tea_util.AssertNotNil(t, _err)
	throttlingErr, ok := _err.(*ThrottlingError)
	if !ok {
		t.Fatalf("expected ThrottlingError via DoROARequest, got %T: %v", _err, _err)
	}
	tea_util.AssertEqual(t, int64(60), tea.Int64Value(throttlingErr.RetryAfter))

	_, _err = client.CallApiWithCtx(context.Background(), params, request, CreateRuntimeOptions())
	tea_util.AssertNotNil(t, _err)
	throttlingErr, ok = _err.(*ThrottlingError)
	if !ok {
		t.Fatalf("expected ThrottlingError via DoROARequestWithCtx, got %T: %v", _err, _err)
	}
	tea_util.AssertEqual(t, int64(60), tea.Int64Value(throttlingErr.RetryAfter))
}

func TestThrottlingDetectedByRetryAfterHeader_DoROAForm(t *testing.T) {
	handler := &retryAfterOnlyMockHandler{
		errorCode:    "ServiceUnavailable",
		retryAfterMS: 55,
		withHeader:   true,
	}
	server := httptest.NewServer(handler)
	defer server.Close()

	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	config.SignatureAlgorithm = tea.String("v2")
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	client.DisableSDKError = tea.Bool(true)

	params := &Params{
		Action:      tea.String("PostFoo"),
		Version:     tea.String("2020-05-10"),
		Protocol:    tea.String("HTTP"),
		Pathname:    tea.String("/foo"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	request := &OpenApiRequest{
		Body: openapiutil.ParseToMap(map[string]interface{}{"ProductCode": tea.String("Ecs")}),
	}
	_, _err = client.CallApi(params, request, CreateRuntimeOptions())
	tea_util.AssertNotNil(t, _err)
	throttlingErr, ok := _err.(*ThrottlingError)
	if !ok {
		t.Fatalf("expected ThrottlingError via DoROARequestWithForm, got %T: %v", _err, _err)
	}
	tea_util.AssertEqual(t, int64(55), tea.Int64Value(throttlingErr.RetryAfter))

	_, _err = client.CallApiWithCtx(context.Background(), params, request, CreateRuntimeOptions())
	tea_util.AssertNotNil(t, _err)
	throttlingErr, ok = _err.(*ThrottlingError)
	if !ok {
		t.Fatalf("expected ThrottlingError via DoROAFormRequestWithCtx, got %T: %v", _err, _err)
	}
	tea_util.AssertEqual(t, int64(55), tea.Int64Value(throttlingErr.RetryAfter))
}

func TestNoThrottlingWithoutRetryAfterHeader(t *testing.T) {
	handler := &retryAfterOnlyMockHandler{
		errorCode:  "Throttling",
		withHeader: false,
	}
	server := httptest.NewServer(handler)
	defer server.Close()

	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	client, _err := NewClient(config)
	tea_util.AssertNil(t, _err)
	client.DisableSDKError = tea.Bool(true)

	params := &Params{
		Action:      tea.String("ListProductQuotas"),
		Version:     tea.String("2020-05-10"),
		Protocol:    tea.String("HTTP"),
		Pathname:    tea.String("/"),
		Method:      tea.String("POST"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("RPC"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}
	request := &OpenApiRequest{
		Body: openapiutil.ParseToMap(map[string]interface{}{"ProductCode": tea.String("Ecs")}),
	}
	_, _err = client.CallApi(params, request, CreateRuntimeOptions())
	tea_util.AssertNotNil(t, _err)
	if _, ok := _err.(*ThrottlingError); ok {
		t.Fatalf("did not expect ThrottlingError without x-acs-retry-after, got %T", _err)
	}
	if _, ok := _err.(*ClientError); !ok {
		t.Fatalf("expected ClientError without x-acs-retry-after, got %T", _err)
	}
}

// ipv4OnlyProbeHttpClient records whether the transport built by dara restricts dialing to IPv4.
type ipv4OnlyProbeHttpClient struct {
	ipv4Only []bool
}

func (c *ipv4OnlyProbeHttpClient) Call(request *http.Request, transport *http.Transport) (*http.Response, error) {
	ctx, cancel := context.WithTimeout(context.Background(), time.Second)
	defer cancel()
	conn, err := transport.DialContext(ctx, "tcp", "[::1]:1")
	if conn != nil {
		conn.Close()
	}
	c.ipv4Only = append(c.ipv4Only, err != nil && strings.Contains(err.Error(), "tcp4"))
	return (&http.Client{Transport: transport}).Do(request)
}

func TestIpv4OnlyRuntime(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()

	newParams := func(style, reqBodyType string) *Params {
		return &Params{
			Action:      tea.String("TestAPI"),
			Version:     tea.String("2022-06-01"),
			Protocol:    tea.String("HTTP"),
			Pathname:    tea.String("/"),
			Method:      tea.String("POST"),
			AuthType:    tea.String("AK"),
			Style:       tea.String(style),
			ReqBodyType: tea.String(reqBodyType),
			BodyType:    tea.String("json"),
		}
	}
	cases := []struct {
		name               string
		signatureAlgorithm string
		params             *Params
	}{
		{"DoRequest", "ACS3-HMAC-SHA256", newParams("RPC", "formData")},
		{"DoRPCRequest", "v2", newParams("RPC", "formData")},
		{"DoROARequest", "v2", newParams("ROA", "json")},
		{"DoROARequestWithForm", "v2", newParams("ROA", "formData")},
	}
	settings := []struct {
		config   *bool
		expected bool
	}{
		{nil, false},
		{tea.Bool(true), true},
		{tea.Bool(false), false},
	}
	for _, c := range cases {
		for _, s := range settings {
			for _, withCtx := range []bool{false, true} {
				probe := &ipv4OnlyProbeHttpClient{}
				config := CreateConfig()
				config.Protocol = tea.String("HTTP")
				config.Endpoint = tea.String(endpoint)
				config.SignatureAlgorithm = tea.String(c.signatureAlgorithm)
				config.HttpClient = probe
				config.Ipv4Only = s.config
				client, _err := NewClient(config)
				tea_util.AssertNil(t, _err)
				runtime := CreateRuntimeOptions()
				if withCtx {
					_, _err = client.CallApiWithCtx(context.Background(), c.params, CreateOpenApiRequest(), runtime)
				} else {
					_, _err = client.CallApi(c.params, CreateOpenApiRequest(), runtime)
				}
				tea_util.AssertNil(t, _err)
				if len(probe.ipv4Only) != 1 || probe.ipv4Only[0] != s.expected {
					t.Fatalf("%s (withCtx=%v, config=%v): expected ipv4Only=%v, got %v",
						c.name, withCtx, tea.BoolValue(s.config), s.expected, probe.ipv4Only)
				}
			}
		}
	}
}

func TestIpv4OnlyExecuteAndSSEWithCtx(t *testing.T) {
	mux := http.NewServeMux()
	mux.Handle("/sse", &mockHandler{content: "json"})
	server, endpoint := startMockHTTPServer(mux)
	defer server.Close()

	newClient := func(probe *ipv4OnlyProbeHttpClient) *Client {
		config := CreateConfig()
		config.Protocol = tea.String("HTTP")
		config.Endpoint = tea.String(endpoint)
		config.HttpClient = probe
		config.SetIpv4Only(true)
		client, _err := NewClient(config)
		tea_util.AssertNil(t, _err)
		return client
	}
	params := &Params{
		Action:      tea.String("TestAPI"),
		Version:     tea.String("2022-06-01"),
		Protocol:    tea.String("HTTP"),
		Pathname:    tea.String("/sse"),
		Method:      tea.String("GET"),
		AuthType:    tea.String("AK"),
		Style:       tea.String("ROA"),
		ReqBodyType: tea.String("formData"),
		BodyType:    tea.String("json"),
	}

	probe := &ipv4OnlyProbeHttpClient{}
	client := newClient(probe)
	gatewayClient, _err := pop.NewClient()
	tea_util.AssertNil(t, _err)
	client.SetGatewayClient(gatewayClient)
	client.ProductId = tea.String("test")
	client.ExecuteWithCtx(context.Background(), params, CreateOpenApiRequest(), CreateRuntimeOptions())
	if len(probe.ipv4Only) == 0 || !probe.ipv4Only[0] {
		t.Fatalf("ExecuteWithCtx: expected IPv4-only transport, got %v", probe.ipv4Only)
	}

	probe = &ipv4OnlyProbeHttpClient{}
	client = newClient(probe)
	result := make(chan *SSEResponse, 1)
	yieldErr := make(chan error, 1)
	go client.CallSSEApiWithCtx(context.Background(), params, CreateOpenApiRequest(), CreateRuntimeOptions(), result, yieldErr)
	for range result {
	}
	tea_util.AssertNil(t, <-yieldErr)
	if len(probe.ipv4Only) != 1 || !probe.ipv4Only[0] {
		t.Fatalf("CallSSEApiWithCtx: expected IPv4-only transport, got %v", probe.ipv4Only)
	}
}

func TestIpv4OnlyWebSocket(t *testing.T) {
	listener, err := net.Listen("tcp6", "[::1]:0")
	if err != nil {
		t.Skip("IPv6 loopback is not available")
	}
	defer listener.Close()
	go func() {
		for {
			conn, err := listener.Accept()
			if err != nil {
				return
			}
			conn.Close()
		}
	}()

	params := &Params{
		Action:               tea.String("TestAPI"),
		Version:              tea.String("2022-06-01"),
		Protocol:             tea.String("ws"),
		Pathname:             tea.String("/ws"),
		Method:               tea.String("GET"),
		AuthType:             tea.String("Anonymous"),
		Style:                tea.String("RPC"),
		ReqBodyType:          tea.String("json"),
		BodyType:             tea.String("json"),
		WebsocketSubProtocol: tea.String(websocketutils.SubProtocolGeneral),
	}
	for _, ipv4Only := range []bool{false, true} {
		for _, withCtx := range []bool{false, true} {
			config := CreateConfig()
			config.Endpoint = tea.String(listener.Addr().String())
			config.SetIpv4Only(ipv4Only)
			client, _err := NewClient(config)
			tea_util.AssertNil(t, _err)
			runtime := CreateRuntimeOptions()
			runtime.WebSocketHandler = &dara.AbstractWebSocketHandler{}
			if withCtx {
				_, _err = client.DoRequestWithCtx(context.Background(), params, CreateOpenApiRequest(), runtime)
			} else {
				_, _err = client.DoRequest(params, CreateOpenApiRequest(), runtime)
			}
			tea_util.AssertNotNil(t, _err)
			// an IPv6 literal can only be rejected before connecting when dialing is restricted to tcp4
			rejected := strings.Contains(_err.Error(), "tcp4")
			if rejected != ipv4Only {
				t.Fatalf("withCtx=%v ipv4Only=%v: unexpected websocket error %v", withCtx, ipv4Only, _err)
			}
		}
	}
}
