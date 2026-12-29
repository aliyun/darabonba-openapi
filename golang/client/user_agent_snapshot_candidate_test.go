//go:build credentialpath
// +build credentialpath

package client

import (
	"strings"
	"sync"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
	"github.com/aliyun/credentials-go/credentials"
)

// These tests require the credentials package that reports credentialPath on
// the acquisition model (the candidate credentials-go build). Run with
// -tags credentialpath and a replace to that build. The released package omits
// the field, so the default build covers the degradation path instead.

type snapshotCredential struct {
	typ    string
	paths  []string
	mu     sync.Mutex
	models int
}

func (c *snapshotCredential) nextPath() string {
	c.mu.Lock()
	defer c.mu.Unlock()
	path := c.paths[c.models%len(c.paths)]
	c.models++
	return path
}

func (c *snapshotCredential) model() *credentials.CredentialModel {
	return &credentials.CredentialModel{
		AccessKeyId:     dara.String("ak"),
		AccessKeySecret: dara.String("sk"),
		SecurityToken:   dara.String("token"),
		Type:            dara.String(c.typ),
		ProviderName:    dara.String("ram_role_arn/default/env"),
		CredentialPath:  dara.String(c.nextPath()),
	}
}

func (c *snapshotCredential) GetCredential() (*credentials.CredentialModel, error) {
	return c.model(), nil
}

func (c *snapshotCredential) GetAccessKeyId() (*string, error)     { return dara.String("ak"), nil }
func (c *snapshotCredential) GetAccessKeySecret() (*string, error) { return dara.String("sk"), nil }
func (c *snapshotCredential) GetSecurityToken() (*string, error)   { return dara.String("token"), nil }
func (c *snapshotCredential) GetBearerToken() *string              { return dara.String("") }
func (c *snapshotCredential) GetType() *string                     { return dara.String(c.typ) }
func (c *snapshotCredential) acquisitions() int {
	c.mu.Lock()
	defer c.mu.Unlock()
	return c.models
}

// TestUserAgentCredentialPathFromAcquisitionSnapshot proves cp comes from the
// model that signed the request, one acquisition per request.
func TestUserAgentCredentialPathFromAcquisitionSnapshot(t *testing.T) {
	cases := []struct {
		name     string
		path     string
		expectCP string
	}{
		{"env AK assumed role", "e,a,r,t", "cp=e,a,r,t"},
		{"env STS assumed role", "e,t,r,t", "cp=e,t,r,t"},
		{"direct OIDC keeps action", "e,w,t", "cp=e,w,t"},
	}
	for _, c := range cases {
		t.Run(c.name, func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newUATestClient(t, server.endpoint(), "", nil)
			credential := &snapshotCredential{typ: "sts", paths: []string{c.path}}
			client.Credential = credential

			if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
				t.Fatal(err)
			}
			recorded := server.recorded()
			if len(recorded) != 1 || len(recorded[0]) != 1 {
				t.Fatalf("got %d requests with %q", len(recorded), recorded)
			}
			if !strings.Contains(recorded[0][0], c.expectCP) {
				t.Fatalf("got User-Agent %q, want %q", recorded[0][0], c.expectCP)
			}
			if got := credential.acquisitions(); got != 1 {
				t.Fatalf("acquisitions = %d, want 1", got)
			}
		})
	}
}

// TestUserAgentSnapshotFollowsEachRequest rotates the acquisition path on one
// shared client between sequential calls; each UA must carry the path of its own
// acquisition rather than the provider's most recent path.
func TestUserAgentSnapshotFollowsEachRequest(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)
	client.Credential = &snapshotCredential{typ: "sts", paths: []string{"e,a,r,t", "e,t,r,t"}}

	for i := 0; i < 2; i++ {
		if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
			t.Fatal(err)
		}
	}
	recorded := server.recorded()
	if len(recorded) != 2 {
		t.Fatalf("got %d requests", len(recorded))
	}
	for i, want := range []string{"cp=e,a,r,t", "cp=e,t,r,t"} {
		if !strings.Contains(recorded[i][0], want) {
			t.Fatalf("request %d got %q, want %q", i, recorded[i][0], want)
		}
	}
}

// TestUserAgentSnapshotIsolatedAcrossClients runs distinct clients concurrently
// and checks every request reports its own acquisition path.
func TestUserAgentSnapshotIsolatedAcrossClients(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	const n = 8
	var wg sync.WaitGroup
	errs := make(chan error, n)
	for i := 0; i < n; i++ {
		wg.Add(1)
		go func(i int) {
			defer wg.Done()
			client := newUATestClient(t, server.endpoint(), "", nil)
			client.Credential = &snapshotCredential{typ: "access_key", paths: []string{"p,a"}}
			if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
				errs <- err
			}
		}(i)
	}
	wg.Wait()
	close(errs)
	for err := range errs {
		t.Fatal(err)
	}
	recorded := server.recorded()
	if len(recorded) != n {
		t.Fatalf("got %d requests, want %d", len(recorded), n)
	}
	for _, headers := range recorded {
		if !strings.Contains(headers[0], "cp=p,a") {
			t.Fatalf("request lost its snapshot path: %q", headers[0])
		}
	}
}

// With the candidate credentials package the direct-config acquisition reports
// its parameter path, and cp keeps it.
func assertDirectSTSPath(t *testing.T, userAgent string) {
	t.Helper()
	if !strings.Contains(userAgent, "cp=p,t") {
		t.Fatalf("direct Config STS must report the parameter path: %q", userAgent)
	}
}

func assertDirectAccessKeyPath(t *testing.T, userAgent string) {
	t.Helper()
	if !strings.Contains(userAgent, ";ac=n;cp=p,a;") || !strings.Contains(userAgent, "d=openapi-core@u") || !strings.Contains(userAgent, "l=Go/") {
		t.Fatalf("direct Config AK must report the parameter path: %q", userAgent)
	}
}
