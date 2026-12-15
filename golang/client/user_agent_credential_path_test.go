package client

import (
	"strings"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
	"github.com/aliyun/credentials-go/credentials"
)

// providerPathCredential reports an acquisition path from the provider object,
// mirroring a credential package that caches the last acquisition. cp must not
// be reconstructed from it: the path belongs to whichever request acquired the
// credential last, not necessarily the one being signed.
type providerPathCredential struct {
	typ          string
	providerName string
	path         string
	models       int
}

func (c *providerPathCredential) GetAccessKeyId() (*string, error)     { return dara.String("ak"), nil }
func (c *providerPathCredential) GetAccessKeySecret() (*string, error) { return dara.String("sk"), nil }
func (c *providerPathCredential) GetSecurityToken() (*string, error) {
	return dara.String("token"), nil
}
func (c *providerPathCredential) GetBearerToken() *string { return dara.String("") }
func (c *providerPathCredential) GetType() *string        { return dara.String(c.typ) }

func (c *providerPathCredential) GetCredential() (*credentials.CredentialModel, error) {
	c.models++
	return &credentials.CredentialModel{
		AccessKeyId:     dara.String("ak"),
		AccessKeySecret: dara.String("sk"),
		SecurityToken:   dara.String("token"),
		Type:            dara.String(c.typ),
		ProviderName:    dara.String(c.providerName),
	}, nil
}

func (c *providerPathCredential) GetCredentialPath() *string { return dara.String(c.path) }

// TestUserAgentCredentialPathIgnoresProviderLastPath pins the review repro: a
// provider that remembers "e,a,r,t" from an earlier acquisition must not leak
// that path into this request. Without a path on the signing model cp degrades
// to the credential type.
func TestUserAgentCredentialPathIgnoresProviderLastPath(t *testing.T) {
	cases := []struct {
		name         string
		credential   *providerPathCredential
		expectCP     string
		expectModels int
	}{
		{"env AK assumed role", &providerPathCredential{typ: "sts", providerName: "ram_role_arn/default/env", path: "e,a,r,t"}, "cp=u,t", 1},
		{"env STS assumed role", &providerPathCredential{typ: "sts", providerName: "ram_role_arn/default/env", path: "e,t,r,t"}, "cp=u,t", 1},
		{"direct OIDC keeps action", &providerPathCredential{typ: "sts", providerName: "oidc_role_arn", path: "e,w,t"}, "cp=u,t", 1},
	}
	for _, c := range cases {
		t.Run(c.name, func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newUATestClient(t, server.endpoint(), "", nil)
			client.Credential = c.credential

			if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
				t.Fatal(err)
			}
			recorded := server.recorded()
			if len(recorded) != 1 || len(recorded[0]) != 1 {
				t.Fatalf("got %d requests with %q", len(recorded), recorded)
			}
			got := recorded[0][0]
			if !strings.Contains(got, c.expectCP) {
				t.Fatalf("got User-Agent %q, want %q", got, c.expectCP)
			}
			if strings.Contains(got, "cp="+c.credential.path) {
				t.Fatalf("provider last path leaked into cp: %q", got)
			}
			if c.credential.models != c.expectModels {
				t.Fatalf("credential acquisitions = %d, want %d", c.credential.models, c.expectModels)
			}
		})
	}
}

// callerDiagnosticHeaderCredential signs with access_key and the caller also
// sets x-acs-credentials-provider. That header is caller-controlled and must
// not select the cp chain.
func TestUserAgentCallerDiagnosticHeaderIsNotAuthoritative(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)
	credential := &providerPathCredential{typ: "access_key", providerName: "static_ak", path: "p,a"}
	client.Credential = credential

	request := CreateOpenApiRequest()
	request.Headers = map[string]*string{"x-acs-credentials-provider": dara.String("static_ak")}
	if _, err := client.CallApi(uaTestParams(), request, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	recorded := server.recorded()
	if len(recorded) != 1 || len(recorded[0]) != 1 {
		t.Fatalf("got %d requests with %q", len(recorded), recorded)
	}
	got := recorded[0][0]
	if !strings.Contains(got, "cp=u,a") {
		t.Fatalf("cp must degrade to the credential type: %q", got)
	}
	if strings.Contains(got, "cp=p,a") {
		t.Fatalf("caller diagnostic header leaked into cp: %q", got)
	}
}

// legacyCredentialPath implements the credential interface without the
// optional path getter, as older or custom providers do.
type legacyCredentialPath struct {
	typ          string
	providerName string
}

func (c *legacyCredentialPath) GetAccessKeyId() (*string, error)     { return dara.String("ak"), nil }
func (c *legacyCredentialPath) GetAccessKeySecret() (*string, error) { return dara.String("sk"), nil }
func (c *legacyCredentialPath) GetSecurityToken() (*string, error)   { return dara.String("token"), nil }
func (c *legacyCredentialPath) GetBearerToken() *string              { return dara.String("") }
func (c *legacyCredentialPath) GetType() *string                     { return dara.String(c.typ) }

func (c *legacyCredentialPath) GetCredential() (*credentials.CredentialModel, error) {
	return &credentials.CredentialModel{
		AccessKeyId:     dara.String("ak"),
		AccessKeySecret: dara.String("sk"),
		SecurityToken:   dara.String("token"),
		Type:            dara.String(c.typ),
		ProviderName:    dara.String(c.providerName),
	}, nil
}

func TestUserAgentCredentialPathFallsBackForLegacyCredential(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)
	client.Credential = &legacyCredentialPath{typ: "sts", providerName: "ram_role_arn/env"}

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	recorded := server.recorded()
	if len(recorded) != 1 || len(recorded[0]) != 1 {
		t.Fatalf("got %d requests with %q", len(recorded), recorded)
	}
	// Without a reported snapshot the assume-role start material is unknown, so
	// cp reports the credential type only instead of the malformed "e,r,t".
	if !strings.Contains(recorded[0][0], "cp=u,t") {
		t.Fatalf("legacy fallback must report the type only: %q", recorded[0][0])
	}
	if strings.Contains(recorded[0][0], "cp=e,r,t") {
		t.Fatalf("legacy fallback guessed a malformed chain: %q", recorded[0][0])
	}
}

// TestAnonymousEntryIgnoresConfiguredProviderPath covers the review repro: a
// client configured with a reporting STS provider, on an Anonymous entry that
// authenticates only with caller-injected material, must report that material
// and must not acquire or report the configured provider.
func TestAnonymousEntryIgnoresConfiguredProviderPath(t *testing.T) {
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
			client := newUATestClient(t, server.endpoint(), "", nil)
			credential := &providerPathCredential{typ: "sts", providerName: "ram_role_arn/default/env", path: "e,t"}
			client.Credential = credential

			params := uaTestParams()
			params.AuthType = dara.String("Anonymous")
			request := CreateOpenApiRequest()
			request.Headers = tc.headers

			if _, err := client.CallApi(params, request, CreateRuntimeOptions()); err != nil {
				t.Fatal(err)
			}
			recorded := server.recorded()
			if len(recorded) != 1 || len(recorded[0]) != 1 {
				t.Fatalf("got %d requests with %q", len(recorded), recorded)
			}
			got := recorded[0][0]
			if !strings.Contains(got, tc.expectCP) {
				t.Fatalf("got User-Agent %q, want %q", got, tc.expectCP)
			}
			if strings.Contains(got, "cp=e,t") {
				t.Fatalf("anonymous entry leaked the configured provider path: %q", got)
			}
			if credential.models != 0 {
				t.Fatalf("anonymous entry acquired the configured credential %d times", credential.models)
			}
		})
	}
}
