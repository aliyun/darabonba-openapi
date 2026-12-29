package client

import (
	"bufio"
	"context"
	"fmt"
	"github.com/alibabacloud-go/darabonba-openapi/v2/internal/useragent"
	"net"
	"net/http"
	"net/http/httptest"
	"strings"
	"sync"
	"testing"
	"time"

	spi "github.com/alibabacloud-go/alibabacloud-gateway-spi/client"
	openapiutil "github.com/alibabacloud-go/darabonba-openapi/v2/utils"
	"github.com/alibabacloud-go/tea/dara"
)

type uaRecordingServer struct {
	*httptest.Server
	mu       sync.Mutex
	uas      [][]string
	statuses []int
}

func headerValues(h http.Header, name string) []string {
	var values []string
	for key, v := range h {
		if strings.EqualFold(key, name) {
			values = append(values, v...)
		}
	}
	return values
}

func newUARecordingServer(statuses ...int) *uaRecordingServer {
	rec := &uaRecordingServer{statuses: statuses}
	rec.Server = httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		rec.mu.Lock()
		rec.uas = append(rec.uas, headerValues(r.Header, "User-Agent"))
		attempt := len(rec.uas) - 1
		rec.mu.Unlock()

		status := http.StatusOK
		if len(rec.statuses) > 0 {
			if attempt < len(rec.statuses) {
				status = rec.statuses[attempt]
			} else {
				status = rec.statuses[len(rec.statuses)-1]
			}
		}
		w.Header().Set("Content-Type", "application/json")
		if status == http.StatusTooManyRequests {
			w.Header().Set("x-acs-retry-after", "1")
		}
		w.WriteHeader(status)
		fmt.Fprint(w, `{"Code":"TestCode","Message":"test"}`)
	}))
	return rec
}

func (rec *uaRecordingServer) endpoint() string {
	return strings.TrimPrefix(rec.URL, "http://")
}

func (rec *uaRecordingServer) recorded() [][]string {
	rec.mu.Lock()
	defer rec.mu.Unlock()
	out := make([][]string, len(rec.uas))
	for i, v := range rec.uas {
		out[i] = append([]string(nil), v...)
	}
	return out
}

func uaTestParams() *Params {
	return &Params{
		Action: dara.String("Test"), Version: dara.String("2020-05-10"),
		Protocol: dara.String("HTTP"), Pathname: dara.String("/"),
		Method: dara.String("POST"), AuthType: dara.String("AK"), Style: dara.String("RPC"),
		ReqBodyType: dara.String("formData"), BodyType: dara.String("json"),
	}
}

func newUATestClient(t *testing.T, endpoint string, userAgent string, disableInsights *bool) *Client {
	t.Helper()
	config := CreateConfig()
	config.Protocol = dara.String("HTTP")
	config.Endpoint = dara.String(endpoint)
	config.UserAgent = dara.String(userAgent)
	config.DisableSdkUserAgentInsights = disableInsights
	client, err := NewClient(config)
	if err != nil {
		t.Fatal(err)
	}
	return client
}

func assertSingleUserAgent(t *testing.T, values []string, want string) {
	t.Helper()
	if len(values) != 1 {
		t.Fatalf("got %d User-Agent values %q, want exactly 1", len(values), values)
	}
	if values[0] != want {
		t.Fatalf("got User-Agent %q, want %q", values[0], want)
	}
}

// legacyPrefix is the reference computed by the pre-existing SDK algorithm.
func legacyPrefix() string {
	return dara.StringValue(openapiutil.GetUserAgent(nil))
}

// insightsPrefix is the default prefix plus the official acua block the SDK
// reports for this request (no caller segment).
func insightsPrefix() string {
	return dara.StringValue(useragent.GetUserAgentValue(nil, nil))
}

// requestInsightsPrefix is the block this client sends for a synchronous entry:
// ac=n and the credential type/path of the same acquisition the entry signs with.
func requestInsightsPrefix(client *Client) string {
	model, err := client.Credential.GetCredential()
	if err != nil {
		return ""
	}
	headers := map[string]*string{}
	endpointSource, productVersion := client.userAgentMetadata(nil)
	useragent.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(headers, nil, nil, dara.String("n"), dara.String("AK"), model.Type, useragent.CredentialModelPath(model), endpointSource, productVersion)
	return dara.StringValue(headers["user-agent"])
}

func TestUserAgentDefaultKeepsPrefixAndInsights(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "config.userAgent", nil)

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}

	recorded := server.recorded()
	if len(recorded) != 1 {
		t.Fatalf("got %d requests, want 1", len(recorded))
	}
	want := requestInsightsPrefix(client) + " acuc/0.1 (config.userAgent)"
	assertSingleUserAgent(t, recorded[0], want)
	if !strings.HasPrefix(want, "AlibabaCloud (") {
		t.Fatalf("reference user agent lost its shape: %q", want)
	}
}

func TestUserAgentEscapesCallerOnce(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "team/blue (test);a=d 100%\\", nil)

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}

	want := requestInsightsPrefix(client) + " acuc/0.1 (team/blue %28test%29;a=d 100%25%5C)"
	assertSingleUserAgent(t, server.recorded()[0], want)
}

func TestUserAgentInvalidCallerStillSendsBusinessRequest(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "broken\tagent", nil)

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatalf("business request must still be sent: %v", err)
	}

	recorded := server.recorded()
	if len(recorded) != 1 {
		t.Fatalf("got %d requests, want 1", len(recorded))
	}
	assertSingleUserAgent(t, recorded[0], requestInsightsPrefix(client))
}

func TestUserAgentDefaultOfficialOnlyWithoutCaller(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}

	assertSingleUserAgent(t, server.recorded()[0], requestInsightsPrefix(client))
}

func TestUserAgentDisabledKeepsPrefixAndAppendsCaller(t *testing.T) {
	full := "CLI/3 acua/0.0.8 (sg=2) acuc/0.1 (two  words)"
	plain := "aliyun-cli-custom/9.9"
	cases := map[string]struct{ caller, want string }{
		"structured": {full, legacyPrefix() + " " + full},
		"plain":      {plain, legacyPrefix() + " " + plain},
	}
	for name, tc := range cases {
		t.Run(name, func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newUATestClient(t, server.endpoint(), tc.caller, dara.Bool(true))

			if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
				t.Fatal(err)
			}

			recorded := server.recorded()
			if len(recorded) != 1 {
				t.Fatalf("got %d requests, want 1", len(recorded))
			}
			assertSingleUserAgent(t, recorded[0], tc.want)
			if strings.Count(recorded[0][0], tc.caller) != 1 {
				t.Fatalf("caller value written %d times: %q", strings.Count(recorded[0][0], tc.caller), recorded[0][0])
			}
		})
	}
}

func TestUserAgentDisabledWithEmptyCallerKeepsPrefix(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", dara.Bool(true))

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}

	assertSingleUserAgent(t, server.recorded()[0], legacyPrefix())
}

func TestUserAgentClientsIsolated(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	insightsClient := newUATestClient(t, server.endpoint(), "client-a", nil)
	plainClient := newUATestClient(t, server.endpoint(), "client-b", dara.Bool(true))

	params := uaTestParams()
	for _, c := range []*Client{insightsClient, plainClient, insightsClient} {
		if _, err := c.CallApi(params, &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
			t.Fatal(err)
		}
	}

	recorded := server.recorded()
	if len(recorded) != 3 {
		t.Fatalf("got %d requests, want 3", len(recorded))
	}
	assertSingleUserAgent(t, recorded[0], requestInsightsPrefix(insightsClient)+" acuc/0.1 (client-a)")
	assertSingleUserAgent(t, recorded[1], legacyPrefix()+" client-b")
	assertSingleUserAgent(t, recorded[2], requestInsightsPrefix(insightsClient)+" acuc/0.1 (client-a)")
}

func TestUserAgentRetryConsistent(t *testing.T) {
	server := newUARecordingServer(http.StatusServiceUnavailable, http.StatusServiceUnavailable, http.StatusOK)
	defer server.Close()
	config := CreateConfig()
	config.Protocol = dara.String("HTTP")
	config.Endpoint = dara.String(server.endpoint())
	config.UserAgent = dara.String("retry-agent/1.0")
	config.DisableSdkUserAgentInsights = dara.Bool(true)
	config.RetryOptions = &dara.RetryOptions{
		Retryable: true,
		RetryCondition: []*dara.RetryCondition{
			{Exception: []string{"ServerError"}, MaxAttempts: 3},
		},
	}
	client, err := NewClient(config)
	if err != nil {
		t.Fatal(err)
	}

	runtime := CreateRuntimeOptions()
	runtime.Autoretry = dara.Bool(true)
	runtime.MaxAttempts = dara.Int(3)
	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, runtime); err != nil {
		t.Fatal(err)
	}

	recorded := server.recorded()
	if len(recorded) != 3 {
		t.Fatalf("got %d attempts, want 3", len(recorded))
	}
	want := legacyPrefix() + " retry-agent/1.0"
	for i, values := range recorded {
		if len(values) != 1 || values[0] != want {
			t.Fatalf("attempt %d got User-Agent %q, want exactly one %q", i, values, want)
		}
	}
}

func TestUserAgentEmptyValues(t *testing.T) {
	t.Run("default switch unset keeps official insights", func(t *testing.T) {
		server := newUARecordingServer()
		defer server.Close()
		client := newUATestClient(t, server.endpoint(), "", nil)
		if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
			t.Fatal(err)
		}
		assertSingleUserAgent(t, server.recorded()[0], requestInsightsPrefix(client))
	})

	t.Run("insights disabled empty value keeps only prefix", func(t *testing.T) {
		server := newUARecordingServer()
		defer server.Close()
		client := newUATestClient(t, server.endpoint(), "", dara.Bool(true))
		if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
			t.Fatal(err)
		}
		assertSingleUserAgent(t, server.recorded()[0], legacyPrefix())
	})
}

func TestDoRequestAppliesCredentialUserAgent(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "client/1", nil)

	params := uaTestParams()
	params.Style = dara.String("ROA")
	params.Pathname = dara.String("/test")
	request := CreateOpenApiRequest()
	request.Headers = map[string]*string{"User-Agent": dara.String("request-caller acua/0.5.0 (cp=n;sg=1)")}

	if _, err := client.DoRequest(params, request, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}

	recorded := server.recorded()
	if len(recorded) != 1 || len(recorded[0]) != 1 {
		t.Fatalf("got User-Agent values %q, want exactly one", recorded)
	}
	got := recorded[0][0]
	if !strings.Contains(got, "acuc/0.1 (request-caller acua/0.5.0 %28cp=n;sg=1%29)") {
		t.Fatalf("request caller missing: %q", got)
	}
	if !strings.Contains(got, "ac=n") {
		t.Fatalf("sync entry not reported: %q", got)
	}
	assertDirectSTSPath(t, got)
}

func TestUserAgentDirectConfigAccessKeyDegradesToType(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	config := CreateConfig()
	config.Protocol = dara.String("HTTP")
	config.Endpoint = dara.String(server.endpoint())
	config.AccessKeyId = dara.String("test-ak")
	config.AccessKeySecret = dara.String("test-secret")
	config.SecurityToken = nil
	config.Type = nil
	config.UserAgent = dara.String("example")
	client, err := NewClient(config)
	if err != nil {
		t.Fatal(err)
	}

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}

	recorded := server.recorded()
	if len(recorded) != 1 {
		t.Fatalf("got %d requests, want 1", len(recorded))
	}
	if len(recorded[0]) != 1 {
		t.Fatalf("got %d User-Agent values %q, want exactly 1", len(recorded[0]), recorded[0])
	}
	got := recorded[0][0]
	for _, want := range []string{
		" acua/1.0.0 (",
		";ac=n;cp=", "d=openapi-core@u;", "l=Go/",
		";sg=2) acuc/0.1 (example)",
	} {
		if !strings.Contains(got, want) {
			t.Fatalf("User-Agent %q missing %q", got, want)
		}
	}
	assertDirectAccessKeyPath(t, got)
	if strings.Contains(got, "ac=y") {
		t.Fatalf("direct Config AK must report a sync entry: %q", got)
	}
}

func TestUserAgentAnonymousIgnoresConfiguredCredential(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	config := CreateConfig()
	config.Protocol = dara.String("HTTP")
	config.Endpoint = dara.String(server.endpoint())
	config.AccessKeyId = dara.String("test-ak")
	config.AccessKeySecret = dara.String("test-secret")
	config.UserAgent = dara.String("example")
	client, err := NewClient(config)
	if err != nil {
		t.Fatal(err)
	}

	params := uaTestParams()
	params.AuthType = dara.String("Anonymous")
	if _, err := client.CallApi(params, &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}

	got := server.recorded()[0][0]
	for _, want := range []string{";ac=n;cp=n;", ";sg=2) acuc/0.1 (example)"} {
		if !strings.Contains(got, want) {
			t.Fatalf("anonymous request must report no credential, got %q", got)
		}
	}
	if strings.Contains(got, "cp=p") || strings.Contains(got, "cp=u") {
		t.Fatalf("configured but unused credential leaked into cp: %q", got)
	}
}

func TestUserAgentAnonymousReportsInjectedBearer(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "example", nil)

	params := uaTestParams()
	params.AuthType = dara.String("Anonymous")
	request := CreateOpenApiRequest()
	request.Headers = map[string]*string{"Authorization": dara.String("Bearer caller-token")}
	if _, err := client.CallApi(params, request, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}

	got := server.recorded()[0][0]
	if !strings.Contains(got, ";cp=u,b;") {
		t.Fatalf("injected bearer token must be reported, got %q", got)
	}
}

func TestUserAgentAnonymousReportsIdToken(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "example", nil)

	params := uaTestParams()
	params.AuthType = dara.String("Anonymous")
	request := CreateOpenApiRequest()
	request.Headers = map[string]*string{"x-acs-zero-trust-idtoken": dara.String("id-token")}
	if _, err := client.CallApi(params, request, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}

	got := server.recorded()[0][0]
	if !strings.Contains(got, ";cp=u,d;") {
		t.Fatalf("injected id token must be reported, got %q", got)
	}
}

func TestUserAgentInvalidValueKeepsHTTPStackValidation(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "broken\nuser-agent", dara.Bool(true))

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err == nil {
		t.Fatal("expected the HTTP stack to reject an invalid User-Agent header")
	}
	if recorded := server.recorded(); len(recorded) != 0 {
		t.Fatalf("invalid request reached the server: %q", recorded)
	}
}

// The DSL writes the async-call sentinel for entries that are emitted as both
// sync and async in other languages. Go has only the synchronous Execute, so
// the outgoing ac must stay n.
type uaCaptureSPI struct {
	userAgent       string
	headerUserAgent string
}

func (m *uaCaptureSPI) ModifyConfiguration(*spi.InterceptorContext, *spi.AttributeMap) error {
	return nil
}

func (m *uaCaptureSPI) ModifyRequest(ctx *spi.InterceptorContext, _ *spi.AttributeMap) error {
	m.userAgent = dara.StringValue(ctx.Request.UserAgent)
	m.headerUserAgent = dara.StringValue(ctx.Request.Headers["user-agent"])
	return nil
}

func (m *uaCaptureSPI) ModifyResponse(*spi.InterceptorContext, *spi.AttributeMap) error {
	return nil
}

func TestUserAgentExecuteReportsSyncEntry(t *testing.T) {
	config := CreateConfig()
	config.Protocol = dara.String("HTTP")
	config.Endpoint = dara.String("127.0.0.1:1")
	client, err := NewClient(config)
	if err != nil {
		t.Fatal(err)
	}
	captured := &uaCaptureSPI{}
	client.Spi = captured

	params := coverageParams("RPC", "json", "json", "/test", "Anonymous")
	request := &OpenApiRequest{Headers: map[string]*string{"User-Agent": dara.String("caller acua/0.5.0 (cp=c,a)")}}
	_, _ = client.Execute(params, request, CreateRuntimeOptions())

	got := captured.userAgent
	if got == "" {
		t.Fatal("Execute did not build a User-Agent")
	}
	if captured.headerUserAgent != got {
		t.Fatalf("SPI header and UserAgent diverged: %q vs %q", captured.headerUserAgent, got)
	}
	if !strings.Contains(got, ";ac=n;") {
		t.Fatalf("Execute must report a synchronous entry: %q", got)
	}
	if strings.Contains(got, "ac=y") {
		t.Fatalf("Execute must not report ac=y on Go: %q", got)
	}
	if !strings.Contains(got, ";cp=n;") || !strings.Contains(got, "acuc/0.1 (caller acua/0.5.0 %28cp=c,a%29)") ||
		strings.Count(got, " acua/1.0.0 (") != 1 {
		t.Fatalf("SPI must isolate the caller header: %q", got)
	}
}

type uaEndpointChangeSPI struct {
	uaCaptureSPI
	locationSource bool
}

func (m *uaEndpointChangeSPI) ModifyConfiguration(ctx *spi.InterceptorContext, attributes *spi.AttributeMap) error {
	ctx.Configuration.Endpoint = dara.String("changed.endpoint")
	if m.locationSource {
		attributes.Key["endpointSource"] = dara.String("s")
	}
	return nil
}

func TestUserAgentExecuteUsesFinalUnknownOrLocationSource(t *testing.T) {
	for _, tc := range []struct {
		name           string
		locationSource bool
		expected       string
	}{
		{name: "unknown final source", expected: "ep=u"},
		{name: "location final source", locationSource: true, expected: "ep=s"},
	} {
		t.Run(tc.name, func(t *testing.T) {
			config := CreateConfig()
			config.Protocol = dara.String("HTTP")
			config.Endpoint = dara.String("127.0.0.1:1")
			client, err := NewClient(config)
			if err != nil {
				t.Fatal(err)
			}
			captured := &uaEndpointChangeSPI{locationSource: tc.locationSource}
			client.Spi = captured

			_, _ = client.Execute(coverageParams("RPC", "json", "json", "/test", "Anonymous"), &OpenApiRequest{}, CreateRuntimeOptions())
			_, _ = client.ExecuteWithCtx(context.Background(), coverageParams("RPC", "json", "json", "/test", "Anonymous"), &OpenApiRequest{}, CreateRuntimeOptions())
			if !strings.Contains(captured.userAgent, tc.expected) {
				t.Fatalf("final endpoint source must be %q: %q", tc.expected, captured.userAgent)
			}
		})
	}
}

func TestUserAgentDoRequestWithCtxWebSocketAppliesSDKUserAgent(t *testing.T) {
	listener, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	defer listener.Close()

	handshake := make(chan string, 1)
	go func() {
		conn, acceptErr := listener.Accept()
		if acceptErr != nil {
			handshake <- ""
			return
		}
		defer conn.Close()
		reader := bufio.NewReader(conn)
		var raw strings.Builder
		for {
			line, readErr := reader.ReadString('\n')
			raw.WriteString(line)
			if readErr != nil || line == "\r\n" || line == "\n" {
				break
			}
		}
		handshake <- raw.String()
	}()

	config := CreateConfig()
	config.Protocol = dara.String("ws")
	config.Endpoint = dara.String(listener.Addr().String())
	config.UserAgent = dara.String("ctx-ws-config/1")
	client, err := NewClient(config)
	if err != nil {
		t.Fatal(err)
	}
	params := &Params{
		Action:               dara.String("TestWS"),
		Version:              dara.String("2020-05-10"),
		Protocol:             dara.String("ws"),
		Pathname:             dara.String("/ws"),
		Method:               dara.String("GET"),
		AuthType:             dara.String("Anonymous"),
		Style:                dara.String("RPC"),
		ReqBodyType:          dara.String("json"),
		BodyType:             dara.String("json"),
		WebsocketSubProtocol: dara.String("general"),
	}
	runtime := CreateRuntimeOptions()
	runtime.ConnectTimeout = dara.Int(500)
	runtime.ReadTimeout = dara.Int(500)
	runtime.MaxAttempts = dara.Int(1)
	runtime.WebSocketHandler = &dara.AbstractWebSocketHandler{}
	if _, err := client.DoRequestWithCtx(context.Background(), params, CreateOpenApiRequest(), runtime); err == nil {
		t.Fatal("expected websocket handshake to fail against the stub listener")
	}

	var raw string
	select {
	case raw = <-handshake:
	case <-time.After(5 * time.Second):
		t.Fatal("timed out waiting for the websocket handshake")
	}
	var gotValues []string
	for _, line := range strings.Split(raw, "\n") {
		if idx := strings.Index(line, ":"); idx > 0 && strings.EqualFold(strings.TrimSpace(line[:idx]), "user-agent") {
			gotValues = append(gotValues, strings.TrimSpace(line[idx+1:]))
		}
	}
	expectedHeaders := map[string]*string{}
	endpointSource, productVersion := client.userAgentMetadata(nil)
	useragent.ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(expectedHeaders, client.UserAgent, client.DisableSdkUserAgentInsights, dara.String("n"), params.AuthType, useragent.CredentialSnapshotType(nil), useragent.CredentialModelPath(nil), endpointSource, productVersion)
	assertSingleUserAgent(t, gotValues, dara.StringValue(expectedHeaders["user-agent"]))
	if !strings.Contains(gotValues[0], " acuc/0.1 (ctx-ws-config/1)") {
		t.Fatalf("ctx websocket User-Agent lost the caller segment: %q", gotValues[0])
	}
}
