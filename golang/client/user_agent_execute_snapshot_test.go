package client

import (
	"context"
	"errors"
	"strings"
	"testing"

	spi "github.com/alibabacloud-go/alibabacloud-gateway-spi/client"
	"github.com/alibabacloud-go/tea/dara"
	"github.com/aliyun/credentials-go/credentials"
)

// snapshotModelCredential reports a credential type without an acquisition
// path, matching released credential packages and custom providers.
type snapshotModelCredential struct {
	typ          string
	providerName string
	models       int
}

func (c *snapshotModelCredential) GetAccessKeyId() (*string, error) { return dara.String("ak"), nil }
func (c *snapshotModelCredential) GetAccessKeySecret() (*string, error) {
	return dara.String("sk"), nil
}
func (c *snapshotModelCredential) GetSecurityToken() (*string, error) {
	return dara.String("token"), nil
}
func (c *snapshotModelCredential) GetBearerToken() *string { return dara.String("") }
func (c *snapshotModelCredential) GetType() *string        { return dara.String(c.typ) }

func (c *snapshotModelCredential) GetCredential() (*credentials.CredentialModel, error) {
	c.models++
	return &credentials.CredentialModel{
		AccessKeyId:     dara.String("ak"),
		AccessKeySecret: dara.String("sk"),
		SecurityToken:   dara.String("token"),
		Type:            dara.String(c.typ),
		ProviderName:    dara.String(c.providerName),
	}, nil
}

// uaSigningSPI mimics the POP gateway: it acquires the credential at the
// signing point, writes the diagnostic provider header, then forwards the
// request-level User-Agent into the outgoing headers.
type uaSigningSPI struct {
	signingModels []*credentials.CredentialModel
}

func (m *uaSigningSPI) ModifyConfiguration(*spi.InterceptorContext, *spi.AttributeMap) error {
	return nil
}

func (m *uaSigningSPI) ModifyRequest(context *spi.InterceptorContext, _ *spi.AttributeMap) error {
	if !strings.EqualFold(strings.TrimSpace(dara.StringValue(context.Request.AuthType)), "Anonymous") {
		model, err := context.Request.Credential.GetCredential()
		if err != nil {
			return err
		}
		m.signingModels = append(m.signingModels, model)
		if model.ProviderName != nil {
			context.Request.Headers["x-acs-credentials-provider"] = model.ProviderName
		}
	}
	// The POP gateway resolves the host/path during signing and forwards the
	// request-level User-Agent into the outgoing headers.
	context.Request.Headers["host"] = context.Configuration.Endpoint
	context.Request.Pathname = dara.String("/")
	context.Request.Headers["user-agent"] = context.Request.UserAgent
	return nil
}

func (m *uaSigningSPI) ModifyResponse(*spi.InterceptorContext, *spi.AttributeMap) error {
	return nil
}

func newExecuteUATestClient(t *testing.T, endpoint string) *Client {
	t.Helper()
	client := newUATestClient(t, endpoint, "", nil)
	client.Spi = &uaSigningSPI{}
	return client
}

func uaExecuteParams(endpoint string) *Params {
	return uaTestParams()
}

// TestExecuteSharesOneAcquisitionWithSigning pins the acquisition contract: the
// SPI signing point and the User-Agent block read the same result, so the
// provider is acquired exactly once per request.
func TestExecuteSharesOneAcquisitionWithSigning(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newExecuteUATestClient(t, server.endpoint())
	credential := &snapshotModelCredential{typ: "sts", providerName: "ram_role_arn/default/env"}
	client.Credential = credential

	if _, err := client.Execute(uaExecuteParams(server.endpoint()), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	recorded := server.recorded()
	if len(recorded) != 1 || len(recorded[0]) != 1 {
		t.Fatalf("got %d requests with %q", len(recorded), recorded)
	}
	if credential.models != 1 {
		t.Fatalf("credential acquisitions = %d, want 1", credential.models)
	}
	signing := client.Spi.(*uaSigningSPI).signingModels
	if len(signing) != 1 || dara.StringValue(signing[0].Type) != "sts" {
		t.Fatalf("gateway must sign with the frozen snapshot, got %#v", signing)
	}
}

// TestExecuteFallsBackToTypeWithoutSnapshot keeps old credential packages and
// custom providers working: no path means cp degrades to the type only.
func TestExecuteFallsBackToTypeWithoutSnapshot(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newExecuteUATestClient(t, server.endpoint())
	credential := &snapshotModelCredential{typ: "sts", providerName: "ram_role_arn/default/env"}
	client.Credential = credential

	if _, err := client.Execute(uaExecuteParams(server.endpoint()), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	got := server.recorded()[0][0]
	if !strings.Contains(got, "cp=u,t") {
		t.Fatalf("missing snapshot must degrade to the type: %q", got)
	}
	if strings.Contains(got, "cp=e,r,t") {
		t.Fatalf("missing snapshot must not guess a chain: %q", got)
	}
	if credential.models != 1 {
		t.Fatalf("credential acquisitions = %d, want 1", credential.models)
	}
}

// TestExecuteWithCtxSharesOneAcquisitionWithSigning mirrors the context entry.
func TestExecuteWithCtxSharesOneAcquisitionWithSigning(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newExecuteUATestClient(t, server.endpoint())
	credential := &snapshotModelCredential{typ: "sts", providerName: "ram_role_arn/default/env"}
	client.Credential = credential

	request := &OpenApiRequest{Headers: map[string]*string{"User-Agent": dara.String("context-caller/1")}}
	if _, err := client.ExecuteWithCtx(context.Background(), uaExecuteParams(server.endpoint()), request, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	if ua := server.recorded()[0][0]; !strings.Contains(ua, " acuc/0.1 (context-caller/1)") {
		t.Fatalf("request-level caller User-Agent was not preserved: %q", ua)
	}
	if credential.models != 1 {
		t.Fatalf("credential acquisitions = %d, want 1", credential.models)
	}
	if len(client.Spi.(*uaSigningSPI).signingModels) != 1 {
		t.Fatalf("context entry must hand the snapshot to the gateway")
	}
}

// TestExecuteAnonymousUsesCallerMaterial covers the anonymous POP entry: the
// configured provider must not be acquired and cp follows the injected token.
func TestExecuteAnonymousUsesCallerMaterial(t *testing.T) {
	cases := []struct {
		name     string
		headers  map[string]*string
		expectCP string
	}{
		{"injected bearer", map[string]*string{"Authorization": dara.String("Bearer caller-token")}, "cp=u,b"},
		{"injected id token", map[string]*string{"x-acs-zero-trust-idtoken": dara.String("id-token")}, "cp=u,d"},
		{"truly anonymous", map[string]*string{}, "cp=n"},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newExecuteUATestClient(t, server.endpoint())
			credential := &snapshotModelCredential{typ: "sts", providerName: "ram_role_arn/default/env"}
			client.Credential = credential
			params := uaExecuteParams(server.endpoint())
			params.AuthType = dara.String("Anonymous")
			request := CreateOpenApiRequest()
			request.Headers = tc.headers

			if _, err := client.Execute(params, request, CreateRuntimeOptions()); err != nil {
				t.Fatal(err)
			}
			got := server.recorded()[0][0]
			if !strings.Contains(got, tc.expectCP) {
				t.Fatalf("got User-Agent %q, want %q", got, tc.expectCP)
			}
			if credential.models != 0 {
				t.Fatalf("anonymous entry acquired the configured credential %d times", credential.models)
			}
		})
	}
}

// failingSnapshotCredential reports an acquisition error so the entry points
// must stop before the gateway signs anything.
type failingSnapshotCredential struct {
	snapshotModelCredential
}

func (c *failingSnapshotCredential) GetCredential() (*credentials.CredentialModel, error) {
	return nil, errors.New("credential acquisition failed")
}

func TestExecuteStopsWhenSnapshotAcquisitionFails(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newExecuteUATestClient(t, server.endpoint())
	client.Credential = &failingSnapshotCredential{}

	if _, err := client.Execute(uaExecuteParams(server.endpoint()), &OpenApiRequest{}, CreateRuntimeOptions()); err == nil || !strings.Contains(err.Error(), "credential acquisition failed") {
		t.Fatalf("Execute error = %v, want acquisition failure", err)
	}
	if got := len(server.recorded()); got != 0 {
		t.Fatalf("gateway sent %d requests after acquisition failure", got)
	}
	if got := len(client.Spi.(*uaSigningSPI).signingModels); got != 0 {
		t.Fatalf("gateway signed %d times after acquisition failure", got)
	}
}

func TestExecuteWithCtxStopsWhenSnapshotAcquisitionFails(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newExecuteUATestClient(t, server.endpoint())
	client.Credential = &failingSnapshotCredential{}

	if _, err := client.ExecuteWithCtx(context.Background(), uaExecuteParams(server.endpoint()), &OpenApiRequest{}, CreateRuntimeOptions()); err == nil || !strings.Contains(err.Error(), "credential acquisition failed") {
		t.Fatalf("ExecuteWithCtx error = %v, want acquisition failure", err)
	}
	if got := len(server.recorded()); got != 0 {
		t.Fatalf("gateway sent %d requests after acquisition failure", got)
	}
	if got := len(client.Spi.(*uaSigningSPI).signingModels); got != 0 {
		t.Fatalf("gateway signed %d times after acquisition failure", got)
	}
}
