package client

import (
	"context"
	"errors"
	"strings"
	"sync/atomic"
	"testing"

	spi "github.com/alibabacloud-go/alibabacloud-gateway-spi/client"
	"github.com/alibabacloud-go/tea/dara"
	credentials "github.com/aliyun/credentials-go/credentials"
)

// retryableSnapshotFailureCredential reports an acquisition failure whose name the
// retry policy can match, so the failure path is exercised across attempts.
type retryableSnapshotFailureCredential struct {
	acquisitions int32
}

func (c *retryableSnapshotFailureCredential) acquire() (*credentials.CredentialModel, error) {
	atomic.AddInt32(&c.acquisitions, 1)
	return nil, &ClientError{
		Name:    dara.String("SnapshotAcquisitionFailure"),
		Message: dara.String("sentinel credential acquisition failure"),
	}
}

func (c *retryableSnapshotFailureCredential) GetCredential() (*credentials.CredentialModel, error) {
	return c.acquire()
}
func (c *retryableSnapshotFailureCredential) GetType() *string                 { return dara.String("sts") }
func (c *retryableSnapshotFailureCredential) GetAccessKeyId() (*string, error) { return nil, nil }
func (c *retryableSnapshotFailureCredential) GetAccessKeySecret() (*string, error) {
	return nil, nil
}
func (c *retryableSnapshotFailureCredential) GetSecurityToken() (*string, error) { return nil, nil }
func (c *retryableSnapshotFailureCredential) GetBearerToken() *string            { return nil }

// countingSPI records how far the interceptor chain ran.
type countingSPI struct {
	configuration  int32
	modifyRequest  int32
	modifyResponse int32
}

func (m *countingSPI) ModifyConfiguration(*spi.InterceptorContext, *spi.AttributeMap) error {
	atomic.AddInt32(&m.configuration, 1)
	return nil
}

func (m *countingSPI) ModifyRequest(*spi.InterceptorContext, *spi.AttributeMap) error {
	atomic.AddInt32(&m.modifyRequest, 1)
	return nil
}

func (m *countingSPI) ModifyResponse(*spi.InterceptorContext, *spi.AttributeMap) error {
	atomic.AddInt32(&m.modifyResponse, 1)
	return nil
}

func (m *countingSPI) calls() int32 {
	return atomic.LoadInt32(&m.configuration) + atomic.LoadInt32(&m.modifyRequest) + atomic.LoadInt32(&m.modifyResponse)
}

func snapshotRetryOptions(maxAttempts int) *dara.RetryOptions {
	return &dara.RetryOptions{
		Retryable: true,
		RetryCondition: []*dara.RetryCondition{
			{Exception: []string{"SnapshotAcquisitionFailure"}, MaxAttempts: maxAttempts},
		},
	}
}

func assertSnapshotFailure(t *testing.T, result map[string]interface{}, err error, wantAttempts int32, credential *retryableSnapshotFailureCredential, gateway *countingSPI, server *uaRecordingServer) {
	t.Helper()
	if err == nil {
		t.Fatal("expected the credential acquisition error")
	}
	if !strings.Contains(err.Error(), "sentinel credential acquisition failure") {
		t.Fatalf("error = %v, want the SDK wrapper around the acquisition error", err)
	}
	if len(result) != 0 {
		t.Fatalf("result = %#v, want empty", result)
	}
	if got := atomic.LoadInt32(&credential.acquisitions); got != wantAttempts {
		t.Fatalf("acquisitions = %d, want %d (one per allowed attempt)", got, wantAttempts)
	}
	if got := gateway.calls(); got != 0 {
		t.Fatalf("interceptor calls = %d, want 0 (failure must skip the SPI chain)", got)
	}
	if got := len(server.recorded()); got != 0 {
		t.Fatalf("HTTP requests = %d, want 0", got)
	}
}

// TestExecuteCredentialFailureSkipsInterceptorAndHTTP restores the SPI failure
// semantics: the acquisition error becomes the request error, the interceptor
// chain and the HTTP call are never reached, and the retry policy decides the
// number of acquisitions.
func TestExecuteCredentialFailureSkipsInterceptorAndHTTP(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)
	gateway := &countingSPI{}
	client.Spi = gateway
	client.RetryOptions = snapshotRetryOptions(3)
	credential := &retryableSnapshotFailureCredential{}
	client.Credential = credential

	result, err := client.Execute(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
	assertSnapshotFailure(t, result, err, 3, credential, gateway, server)
}

// TestExecuteWithCtxCredentialFailure mirrors the context entry.
func TestExecuteWithCtxCredentialFailure(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)
	gateway := &countingSPI{}
	client.Spi = gateway
	client.RetryOptions = snapshotRetryOptions(2)
	credential := &retryableSnapshotFailureCredential{}
	client.Credential = credential

	result, err := client.ExecuteWithCtx(context.Background(), uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
	assertSnapshotFailure(t, result, err, 2, credential, gateway, server)
}

// TestExecuteCredentialFailureRawError keeps the unwrapped error available when
// SDK error wrapping is disabled.
func TestExecuteCredentialFailureRawError(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)
	gateway := &countingSPI{}
	client.Spi = gateway
	client.DisableSDKError = dara.Bool(true)
	credential := &retryableSnapshotFailureCredential{}
	client.Credential = credential

	result, err := client.Execute(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
	if err == nil || !strings.Contains(err.Error(), "sentinel credential acquisition failure") {
		t.Fatalf("error = %v, want the raw acquisition failure", err)
	}
	var clientErr *ClientError
	if !errors.As(err, &clientErr) || dara.StringValue(clientErr.Name) != "SnapshotAcquisitionFailure" {
		t.Fatalf("error = %#v, want the original acquisition error", err)
	}
	if len(result) != 0 {
		t.Fatalf("result = %#v, want empty", result)
	}
	if got := atomic.LoadInt32(&credential.acquisitions); got != 1 {
		t.Fatalf("acquisitions = %d, want 1 without a retry policy", got)
	}
	if got := gateway.calls(); got != 0 {
		t.Fatalf("interceptor calls = %d, want 0", got)
	}
	if got := len(server.recorded()); got != 0 {
		t.Fatalf("HTTP requests = %d, want 0", got)
	}
}

// TestRPCRequestCredentialFailure keeps the non-SPI sync path on the same
// error/retry contract: no HTTP request and one acquisition per attempt.
func TestRPCRequestCredentialFailure(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)
	client.RetryOptions = snapshotRetryOptions(3)
	credential := &retryableSnapshotFailureCredential{}
	client.Credential = credential

	result, err := client.DoRPCRequest(
		dara.String("Test"), dara.String("2020-05-10"), dara.String("HTTP"), dara.String("POST"),
		dara.String("AK"), dara.String("formData"),
		&OpenApiRequest{}, CreateRuntimeOptions())
	if err == nil || !strings.Contains(err.Error(), "sentinel credential acquisition failure") {
		t.Fatalf("error = %v, want the acquisition failure", err)
	}
	if len(result) != 0 {
		t.Fatalf("result = %#v, want empty", result)
	}
	if got := atomic.LoadInt32(&credential.acquisitions); got != 3 {
		t.Fatalf("acquisitions = %d, want 3", got)
	}
	if got := len(server.recorded()); got != 0 {
		t.Fatalf("HTTP requests = %d, want 0", got)
	}
}

// TestExecuteAnonymousSkipsFailingCredential proves the anonymous path does not
// acquire the configured provider, so a failing provider cannot break it.
func TestExecuteAnonymousSkipsFailingCredential(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)
	gateway := &uaSigningSPI{}
	client.Spi = gateway
	credential := &retryableSnapshotFailureCredential{}
	client.Credential = credential

	params := uaTestParams()
	params.AuthType = dara.String("Anonymous")
	if _, err := client.Execute(params, &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	if got := atomic.LoadInt32(&credential.acquisitions); got != 0 {
		t.Fatalf("acquisitions = %d, want 0 for anonymous requests", got)
	}
	if got := len(server.recorded()); got != 1 {
		t.Fatalf("HTTP requests = %d, want 1", got)
	}
}
