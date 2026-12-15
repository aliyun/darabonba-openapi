//go:build credentialpath
// +build credentialpath

package client

import (
	"context"
	"strings"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
)

// TestExecuteReportsSigningSnapshotInUserAgent pins the review repro: the POP
// path used to sign with an acquisition while the User-Agent reported only the
// credential type. cp must come from the same acquisition that signs, without a
// second acquisition.
func TestExecuteReportsSigningSnapshotInUserAgent(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newExecuteUATestClient(t, server.endpoint())
	credential := &snapshotCredential{typ: "sts", paths: []string{"e,a,r,t"}}
	client.Credential = credential

	if _, err := client.Execute(uaExecuteParams(server.endpoint()), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	recorded := server.recorded()
	if len(recorded) != 1 || len(recorded[0]) != 1 {
		t.Fatalf("got %d requests with %q", len(recorded), recorded)
	}
	if !strings.Contains(recorded[0][0], "cp=e,a,r,t") {
		t.Fatalf("Execute must report the signing snapshot path: %q", recorded[0][0])
	}
	if got := credential.acquisitions(); got != 1 {
		t.Fatalf("acquisitions = %d, want 1", got)
	}
	signing := client.Spi.(*uaSigningSPI).signingModels
	if len(signing) != 1 || dara.StringValue(signing[0].CredentialPath) != "e,a,r,t" {
		t.Fatalf("gateway must sign with the same snapshot, got %#v", signing)
	}
}

// TestExecuteWithCtxReportsSigningSnapshotInUserAgent mirrors the context entry.
func TestExecuteWithCtxReportsSigningSnapshotInUserAgent(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newExecuteUATestClient(t, server.endpoint())
	credential := &snapshotCredential{typ: "sts", paths: []string{"e,o,w,t"}}
	client.Credential = credential

	if _, err := client.ExecuteWithCtx(context.Background(), uaExecuteParams(server.endpoint()), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	if !strings.Contains(server.recorded()[0][0], "cp=e,o,w,t") {
		t.Fatalf("ExecuteWithCtx must report the signing snapshot path: %q", server.recorded()[0][0])
	}
	if got := credential.acquisitions(); got != 1 {
		t.Fatalf("acquisitions = %d, want 1", got)
	}
}

// TestExecuteSnapshotFollowsEachRequest rotates the acquisition path on one
// shared client between sequential Execute calls; each UA must carry its own
// acquisition path.
func TestExecuteSnapshotFollowsEachRequest(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newExecuteUATestClient(t, server.endpoint())
	client.Credential = &snapshotCredential{typ: "sts", paths: []string{"e,a,r,t", "c,a,r,t,r,t"}}

	for i := 0; i < 2; i++ {
		if _, err := client.Execute(uaExecuteParams(server.endpoint()), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
			t.Fatal(err)
		}
	}
	recorded := server.recorded()
	if len(recorded) != 2 {
		t.Fatalf("got %d requests", len(recorded))
	}
	for i, want := range []string{"cp=e,a,r,t", "cp=c,a,r,t,r,t"} {
		if !strings.Contains(recorded[i][0], want) {
			t.Fatalf("request %d got %q, want %q", i, recorded[i][0], want)
		}
	}
}
