package client

import (
	"fmt"
	"net/http"
	"net/http/httptest"
	"strings"
	"sync"
	"testing"

	pop "github.com/alibabacloud-go/alibabacloud-gateway-pop/client"
	"github.com/alibabacloud-go/tea/dara"
	"github.com/aliyun/credentials-go/credentials"
)

// liveGetterCredential models a provider whose deprecated getters would acquire
// again: they are the only place the second, live material is visible. A frozen
// snapshot must never reach them.
type liveGetterCredential struct {
	model   *credentials.CredentialModel
	gets    int
	legacy  int
	liveAK  string
	liveSK  string
	liveTok string
	liveB   string
}

func (c *liveGetterCredential) GetCredential() (*credentials.CredentialModel, error) {
	c.gets++
	return c.model, nil
}

func (c *liveGetterCredential) GetType() *string {
	c.legacy++
	return dara.String("bearer")
}

func (c *liveGetterCredential) GetAccessKeyId() (*string, error) {
	c.legacy++
	return dara.String(c.liveAK), nil
}

func (c *liveGetterCredential) GetAccessKeySecret() (*string, error) {
	c.legacy++
	return dara.String(c.liveSK), nil
}

func (c *liveGetterCredential) GetSecurityToken() (*string, error) {
	c.legacy++
	return dara.String(c.liveTok), nil
}

func (c *liveGetterCredential) GetBearerToken() *string {
	c.legacy++
	return dara.String(c.liveB)
}

type recordedRequest struct {
	userAgent     string
	authorization string
	bearerToken   string
}

type popRecordingServer struct {
	*httptest.Server
	mu   sync.Mutex
	seen []recordedRequest
}

func newPOPRecordingServer(t *testing.T) *popRecordingServer {
	t.Helper()
	rec := &popRecordingServer{}
	rec.Server = httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		rec.mu.Lock()
		rec.seen = append(rec.seen, recordedRequest{
			userAgent:     r.Header.Get("User-Agent"),
			authorization: r.Header.Get("Authorization"),
			bearerToken:   r.Header.Get("x-acs-bearer-token"),
		})
		rec.mu.Unlock()
		w.Header().Set("Content-Type", "application/json")
		fmt.Fprint(w, `{"RequestId":"test"}`)
	}))
	return rec
}

func (s *popRecordingServer) endpoint() string {
	return strings.TrimPrefix(s.URL, "http://")
}

func (s *popRecordingServer) recorded() []recordedRequest {
	s.mu.Lock()
	defer s.mu.Unlock()
	return append([]recordedRequest(nil), s.seen...)
}

func newRealPOPClient(t *testing.T, endpoint string, credential *liveGetterCredential) *Client {
	t.Helper()
	client := newUATestClient(t, endpoint, "", nil)
	client.ProductId = dara.String("Ecs")
	client.RegionId = dara.String("cn-hangzhou")
	client.SignatureAlgorithm = dara.String("ACS4-HMAC-SHA256")
	client.Credential = credential
	gateway, err := pop.NewClient()
	if err != nil {
		t.Fatal(err)
	}
	client.Spi = gateway
	return client
}

func executeWithRealPOP(t *testing.T, source *liveGetterCredential) *popRecordingServer {
	t.Helper()
	server := newPOPRecordingServer(t)
	client := newRealPOPClient(t, server.endpoint(), source)
	params := uaTestParams()
	params.Action = dara.String("DescribeRegions")
	params.Version = dara.String("2014-05-26")
	params.Method = dara.String("GET")
	if _, err := client.Execute(params, &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	if source.gets != 1 {
		t.Fatalf("snapshot acquisitions = %d, want 1", source.gets)
	}
	if source.legacy != 0 {
		t.Fatalf("gateway read live getters %d times, want 0", source.legacy)
	}
	return server
}

// TestRealPOPSignsWithFrozenAccessKeySnapshot verifies against the real POP
// gateway that the request that reaches the wire is signed by the same
// acquisition reported in the User-Agent, not by a second set of getters.
func TestRealPOPSignsWithFrozenAccessKeySnapshot(t *testing.T) {
	source := &liveGetterCredential{
		model: &credentials.CredentialModel{
			AccessKeyId:     dara.String("snapshot-ak"),
			AccessKeySecret: dara.String("snapshot-sk"),
			SecurityToken:   dara.String("snapshot-token"),
			Type:            dara.String("sts"),
		},
		liveAK: "live-ak", liveSK: "live-sk", liveTok: "live-token",
	}
	server := executeWithRealPOP(t, source)
	defer server.Close()
	seen := server.recorded()
	if len(seen) != 1 {
		t.Fatalf("got %d requests, want 1", len(seen))
	}
	if !strings.HasPrefix(seen[0].authorization, "ACS4-HMAC-SHA256 Credential=snapshot-ak/") {
		t.Fatalf("authorization did not sign with the snapshot: %q", seen[0].authorization)
	}
	if strings.Contains(seen[0].authorization, "live-ak") {
		t.Fatalf("authorization leaked live material: %q", seen[0].authorization)
	}
	if !strings.Contains(seen[0].userAgent, "cp=u,t") {
		t.Fatalf("User-Agent did not report the signed type: %q", seen[0].userAgent)
	}
}

// TestRealPOPBearerUsesFrozenSnapshot covers the legacy bearer getter the POP
// gateway also calls.
func TestRealPOPBearerUsesFrozenSnapshot(t *testing.T) {
	source := &liveGetterCredential{
		model: &credentials.CredentialModel{
			BearerToken: dara.String("snapshot-bearer"),
			Type:        dara.String("bearer"),
		},
		liveB: "live-bearer",
	}
	server := executeWithRealPOP(t, source)
	defer server.Close()
	seen := server.recorded()
	if len(seen) != 1 {
		t.Fatalf("got %d requests, want 1", len(seen))
	}
	if seen[0].bearerToken != "snapshot-bearer" {
		t.Fatalf("bearer header = %q, want snapshot-bearer", seen[0].bearerToken)
	}
	if seen[0].authorization != "Bearer snapshot-bearer" {
		t.Fatalf("authorization = %q, want frozen bearer", seen[0].authorization)
	}
	if !strings.Contains(seen[0].userAgent, "cp=u,b") {
		t.Fatalf("User-Agent did not report bearer: %q", seen[0].userAgent)
	}
}
