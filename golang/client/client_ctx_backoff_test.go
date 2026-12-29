package client

import (
	"context"
	"errors"
	"net/http"
	"net/http/httptest"
	"strconv"
	"strings"
	"sync/atomic"
	"testing"
	"time"

	spi "github.com/alibabacloud-go/alibabacloud-gateway-spi/client"
	"github.com/alibabacloud-go/tea/dara"
	"github.com/alibabacloud-go/tea/tea"
)

// serverErrorRetryHandler returns HTTP 503 with a JSON body. When failures is negative it
// always fails; otherwise only the first `failures` requests fail.
type serverErrorRetryHandler struct {
	failures   int
	retryAfter int
	requests   int32
}

func (handler *serverErrorRetryHandler) ServeHTTP(w http.ResponseWriter, req *http.Request) {
	attempt := atomic.AddInt32(&handler.requests, 1)
	w.Header().Set("Content-Type", "application/json")
	if handler.retryAfter > 0 {
		w.Header().Set("x-acs-retry-after", strconv.Itoa(handler.retryAfter))
	}
	if handler.failures < 0 || int(attempt) <= handler.failures {
		w.WriteHeader(http.StatusServiceUnavailable)
		_, _ = w.Write([]byte(`{"Code":"ServiceUnavailable","Message":"retry later"}`))
		return
	}
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write([]byte(`{"ok":true}`))
}

func (handler *serverErrorRetryHandler) requestCount() int {
	return int(atomic.LoadInt32(&handler.requests))
}

// serverErrorRetryOptions mirrors the retry configuration from the workitem: a fixed
// backoff for the ServerError path with a matching error code and a capped delay.
func serverErrorRetryOptions(maxAttempts, period, maxDelay int) *dara.RetryOptions {
	return &dara.RetryOptions{
		Retryable:   true,
		MaxAttempts: maxAttempts,
		RetryCondition: []*dara.RetryCondition{
			{
				MaxAttempts: maxAttempts,
				MaxDelay:    maxDelay,
				Exception:   []string{"ServerError"},
				ErrorCode:   []string{"ServiceUnavailable"},
				Backoff:     &dara.FixedBackoffPolicy{Period: period},
			},
		},
	}
}

func newBackoffContextClient(t *testing.T, endpoint string, retryOptions *dara.RetryOptions) *Client {
	t.Helper()
	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(endpoint)
	config.RetryOptions = retryOptions
	client, err := NewClient(config)
	if err != nil {
		t.Fatalf("NewClient failed: %v", err)
	}
	return client
}

func backoffRetryParams() *Params {
	return &Params{
		Action:   tea.String("TestAPI"),
		Version:  tea.String("2022-06-01"),
		Protocol: tea.String("HTTP"),
		Pathname: tea.String("/"),
		Method:   tea.String("POST"),
		AuthType: tea.String("Anonymous"),
		Style:    tea.String("ROA"),
	}
}

// newBackoffServer returns the server without registering cleanup: the module
// CI matrix includes go1.13, where testing.T.Cleanup does not exist, so callers
// close the server with defer.
func newBackoffServer(t *testing.T, handler http.Handler) *httptest.Server {
	t.Helper()
	return httptest.NewServer(handler)
}

func TestDoRequestWithCtx_BackoffHonorsContextDeadline(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 1000, 1000))

	ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
	defer cancel()

	start := time.Now()
	_, err := client.DoRequestWithCtx(ctx, backoffRetryParams(), &OpenApiRequest{}, &dara.RuntimeOptions{})
	elapsed := time.Since(start)

	if !errors.Is(err, context.DeadlineExceeded) {
		t.Fatalf("expected context.DeadlineExceeded, got %v", err)
	}
	if elapsed >= 500*time.Millisecond {
		t.Fatalf("backoff did not honor context deadline: elapsed=%v", elapsed)
	}
	if count := handler.requestCount(); count != 1 {
		t.Fatalf("expected exactly 1 request before deadline, got %d", count)
	}
}

func TestDoRequestWithCtx_BackoffHonorsManualCancel(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(3, 1000, 1000))

	ctx, cancel := context.WithCancel(context.Background())
	go func() {
		time.Sleep(100 * time.Millisecond)
		cancel()
	}()
	defer cancel()

	start := time.Now()
	_, err := client.DoRequestWithCtx(ctx, backoffRetryParams(), &OpenApiRequest{}, &dara.RuntimeOptions{})
	elapsed := time.Since(start)

	if !errors.Is(err, context.Canceled) {
		t.Fatalf("expected context.Canceled, got %v", err)
	}
	if elapsed >= 600*time.Millisecond {
		t.Fatalf("backoff did not honor manual cancel: elapsed=%v", elapsed)
	}
	if count := handler.requestCount(); count != 1 {
		t.Fatalf("expected exactly 1 request before cancel, got %d", count)
	}
}

func TestDoRequestWithCtx_AlreadyCanceledContextSkipsRequest(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 1000, 1000))

	ctx, cancel := context.WithCancel(context.Background())
	cancel()

	start := time.Now()
	_, err := client.DoRequestWithCtx(ctx, backoffRetryParams(), &OpenApiRequest{}, &dara.RuntimeOptions{})
	elapsed := time.Since(start)

	if !errors.Is(err, context.Canceled) {
		t.Fatalf("expected context.Canceled, got %v", err)
	}
	if elapsed >= 100*time.Millisecond {
		t.Fatalf("already canceled context should return immediately: elapsed=%v", elapsed)
	}
	if count := handler.requestCount(); count != 0 {
		t.Fatalf("already canceled context must not send requests, got %d", count)
	}
}

func TestDoRequestWithCtx_BackoffCompletesWhenContextHasBudget(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: 1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 200, 1000))

	ctx, cancel := context.WithTimeout(context.Background(), 3*time.Second)
	defer cancel()

	start := time.Now()
	_, err := client.DoRequestWithCtx(ctx, backoffRetryParams(), &OpenApiRequest{}, &dara.RuntimeOptions{})
	elapsed := time.Since(start)

	if err != nil {
		t.Fatalf("expected retry to succeed, got %v", err)
	}
	if count := handler.requestCount(); count != 2 {
		t.Fatalf("expected 2 requests with sufficient budget, got %d", count)
	}
	if elapsed < 200*time.Millisecond {
		t.Fatalf("expected full 200ms backoff before retry, elapsed=%v", elapsed)
	}
}

func TestDoRequestWithCtx_LargeRetryAfterHonorsContextDeadline(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1, retryAfter: 1200}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 1000, 60000))

	ctx, cancel := context.WithTimeout(context.Background(), 500*time.Millisecond)
	defer cancel()

	start := time.Now()
	_, err := client.DoRequestWithCtx(ctx, backoffRetryParams(), &OpenApiRequest{}, &dara.RuntimeOptions{})
	elapsed := time.Since(start)

	if !errors.Is(err, context.DeadlineExceeded) {
		t.Fatalf("expected context.DeadlineExceeded, got %v", err)
	}
	if elapsed >= 1000*time.Millisecond {
		t.Fatalf("retry-after wait did not honor context deadline: elapsed=%v", elapsed)
	}
	if count := handler.requestCount(); count != 1 {
		t.Fatalf("expected exactly 1 request before deadline, got %d", count)
	}
}

func TestCallApiWithCtx_BackoffHonorsContextDeadline(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String(strings.TrimPrefix(server.URL, "http://"))
	config.RetryOptions = serverErrorRetryOptions(2, 1000, 1000)
	client, err := NewClient(config)
	if err != nil {
		t.Fatalf("NewClient failed: %v", err)
	}

	ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
	defer cancel()

	start := time.Now()
	_, callErr := client.CallApiWithCtx(ctx, backoffRetryParams(), &OpenApiRequest{}, &dara.RuntimeOptions{})
	elapsed := time.Since(start)

	if !errors.Is(callErr, context.DeadlineExceeded) {
		t.Fatalf("expected context.DeadlineExceeded, got %v", callErr)
	}
	if elapsed >= 500*time.Millisecond {
		t.Fatalf("CallApiWithCtx backoff did not honor context deadline: elapsed=%v", elapsed)
	}
}

func TestDoRequest_NonCtxBackoffStillSleeps(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: 1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 200, 1000))

	start := time.Now()
	_, err := client.DoRequest(backoffRetryParams(), &OpenApiRequest{}, &dara.RuntimeOptions{})
	elapsed := time.Since(start)

	if err != nil {
		t.Fatalf("expected non-ctx retry to succeed, got %v", err)
	}
	if count := handler.requestCount(); count != 2 {
		t.Fatalf("expected 2 requests on non-ctx channel, got %d", count)
	}
	if elapsed < 200*time.Millisecond {
		t.Fatalf("non-ctx channel must keep sleeping the full backoff, elapsed=%v", elapsed)
	}
}

func TestDoRequestWithCtx_RepeatedCancellationDoesNotAccumulateWait(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 1000, 1000))

	start := time.Now()
	for i := 0; i < 20; i++ {
		ctx, cancel := context.WithTimeout(context.Background(), 10*time.Millisecond)
		_, err := client.DoRequestWithCtx(ctx, backoffRetryParams(), &OpenApiRequest{}, &dara.RuntimeOptions{})
		cancel()
		if !errors.Is(err, context.DeadlineExceeded) {
			t.Fatalf("iteration %d: expected context.DeadlineExceeded, got %v", i, err)
		}
	}
	if elapsed := time.Since(start); elapsed >= 5*time.Second {
		t.Fatalf("repeated canceled calls did not return promptly: elapsed=%v", elapsed)
	}
}

// assertCtxBackoffHonored verifies the shared contract used by the remaining
// WithCtx channels: a 1000ms fixed backoff interrupted by a 100ms context
// deadline must return promptly with DeadlineExceeded after a single request.
func assertCtxBackoffHonored(t *testing.T, err error, handler *serverErrorRetryHandler, elapsed time.Duration) {
	t.Helper()
	if !errors.Is(err, context.DeadlineExceeded) {
		t.Fatalf("expected context.DeadlineExceeded, got %v", err)
	}
	if elapsed >= 500*time.Millisecond {
		t.Fatalf("backoff did not honor context deadline: elapsed=%v", elapsed)
	}
	if count := handler.requestCount(); count != 1 {
		t.Fatalf("expected exactly 1 request before deadline, got %d", count)
	}
}

func TestDoRPCRequestWithCtx_BackoffHonorsContextDeadline(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 1000, 1000))

	ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
	defer cancel()

	start := time.Now()
	_, err := client.DoRPCRequestWithCtx(ctx, tea.String("TestAPI"), tea.String("2022-06-01"),
		tea.String("HTTP"), tea.String("POST"), tea.String("Anonymous"), tea.String("json"),
		&OpenApiRequest{}, &dara.RuntimeOptions{})
	assertCtxBackoffHonored(t, err, handler, time.Since(start))
}

func TestDoROARequestWithCtx_BackoffHonorsContextDeadline(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 1000, 1000))

	ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
	defer cancel()

	start := time.Now()
	_, err := client.DoROARequestWithCtx(ctx, tea.String("TestAPI"), tea.String("2022-06-01"),
		tea.String("HTTP"), tea.String("POST"), tea.String("Anonymous"), tea.String("/test"), tea.String("json"),
		&OpenApiRequest{}, &dara.RuntimeOptions{})
	assertCtxBackoffHonored(t, err, handler, time.Since(start))
}

func TestDoROAFormRequestWithCtx_BackoffHonorsContextDeadline(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 1000, 1000))

	ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
	defer cancel()

	start := time.Now()
	_, err := client.DoROAFormRequestWithCtx(ctx, tea.String("TestAPI"), tea.String("2022-06-01"),
		tea.String("HTTP"), tea.String("POST"), tea.String("Anonymous"), tea.String("/test"), tea.String("json"),
		&OpenApiRequest{}, &dara.RuntimeOptions{})
	assertCtxBackoffHonored(t, err, handler, time.Since(start))
}

func TestExecuteWithCtx_BackoffHonorsContextDeadline(t *testing.T) {
	handler := &serverErrorRetryHandler{failures: -1}
	server := newBackoffServer(t, handler)
	defer server.Close()
	client := newBackoffContextClient(t, strings.TrimPrefix(server.URL, "http://"),
		serverErrorRetryOptions(2, 1000, 1000))

	// The gateway-pop response handler turns HTTP 5xx into an error that does not
	// implement dara.BaseError, so it never reaches the retryable branch. Drive the
	// retryable error through the SPI interceptor instead.
	client.Spi = &retryableResponseSPI{}

	params := backoffRetryParams()
	params.ReqBodyType = tea.String("formData")
	params.BodyType = tea.String("byte")

	ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
	defer cancel()

	start := time.Now()
	_, err := client.ExecuteWithCtx(ctx, params, &OpenApiRequest{}, &dara.RuntimeOptions{})
	assertCtxBackoffHonored(t, err, handler, time.Since(start))
}

// retryableResponseSPI returns a retryable ServerError from ModifyResponse.
type retryableResponseSPI struct{}

func (spiImpl *retryableResponseSPI) ModifyConfiguration(context *spi.InterceptorContext, attributeMap *spi.AttributeMap) error {
	if context.Request.Headers == nil {
		context.Request.Headers = make(map[string]*string)
	}
	context.Request.Headers["host"] = dara.String(dara.StringValue(context.Configuration.Endpoint))
	return nil
}

func (spiImpl *retryableResponseSPI) ModifyRequest(context *spi.InterceptorContext, attributeMap *spi.AttributeMap) error {
	return nil
}

func (spiImpl *retryableResponseSPI) ModifyResponse(context *spi.InterceptorContext, attributeMap *spi.AttributeMap) error {
	return &ServerError{
		Name: dara.String("ServerError"),
		Code: dara.String("ServiceUnavailable"),
	}
}

// transportFailureHTTPClient injects a retryable transport-layer failure. The SSE
// retry loop takes its exception from the transport error branch, so this drives the
// backoff without reading or pre-seeding the caller-owned _yieldErr channel, which
// keeps the case valid for both the current loop and the private retry channel
// introduced by the concurrent SSE change. A retryable HTTP 5xx cannot be used here:
// tea v1.5.4 ShouldRetry panics on the *dara.SDKError built by
// callSSEApiWithCtx_opResponse because its embedded BaseError is nil (pre-existing
// upstream defect, reproducible on the untouched baseline).
type transportFailureHTTPClient struct {
	requests int32
}

func (c *transportFailureHTTPClient) Call(req *http.Request, transport *http.Transport) (*http.Response, error) {
	if atomic.AddInt32(&c.requests, 1) == 1 {
		return nil, &ServerError{Name: dara.String("ServerError"), Code: dara.String("ServiceUnavailable")}
	}
	// Reaching a second attempt means the backoff slept past the context deadline.
	return nil, errors.New("transport failure: connection reset by peer")
}

func (c *transportFailureHTTPClient) requestCount() int {
	return int(atomic.LoadInt32(&c.requests))
}

func TestCallSSEApiWithCtx_BackoffHonorsContextDeadline(t *testing.T) {
	fakeClient := &transportFailureHTTPClient{}
	config := CreateConfig()
	config.Protocol = tea.String("HTTP")
	config.Endpoint = tea.String("127.0.0.1:1")
	config.RetryOptions = serverErrorRetryOptions(2, 1000, 1000)
	config.HttpClient = fakeClient
	client, err := NewClient(config)
	if err != nil {
		t.Fatalf("NewClient failed: %v", err)
	}

	params := backoffRetryParams()
	params.Style = tea.String("RPC")
	params.ReqBodyType = tea.String("formData")
	params.BodyType = tea.String("json")
	params.Method = tea.String("GET")

	ctx, cancel := context.WithTimeout(context.Background(), 100*time.Millisecond)
	defer cancel()

	events := make(chan *SSEResponse, 1)
	yieldErr := make(chan error, 2)

	start := time.Now()
	go client.CallSSEApiWithCtx(ctx, params, &OpenApiRequest{}, &dara.RuntimeOptions{}, events, yieldErr)
	for range events {
	}
	var errs []error
	for err := range yieldErr {
		errs = append(errs, err)
	}
	elapsed := time.Since(start)

	sawDeadline := false
	for _, err := range errs {
		if errors.Is(err, context.DeadlineExceeded) {
			sawDeadline = true
		}
	}
	if !sawDeadline {
		t.Fatalf("expected context.DeadlineExceeded from SSE backoff, got %v", errs)
	}
	if elapsed >= 500*time.Millisecond {
		t.Fatalf("SSE backoff did not honor context deadline: elapsed=%v", elapsed)
	}
	if count := fakeClient.requestCount(); count != 1 {
		t.Fatalf("expected exactly 1 transport attempt before deadline, got %d", count)
	}
}
