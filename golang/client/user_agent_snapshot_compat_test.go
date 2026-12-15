package client

import (
	"github.com/alibabacloud-go/darabonba-openapi/v2/internal/useragent"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
)

// TestSnapshotCredentialKeepsCompatibilityBranch pins the empty-model branch:
// providers that return no model still answer through their own getters after
// the one-time acquisition.
func TestSnapshotCredentialKeepsCompatibilityBranch(t *testing.T) {
	source := &liveGetterCredential{liveAK: "live-ak", liveSK: "live-sk", liveTok: "live-token", liveB: "live-bearer"}
	wrapped, err := useragent.CredentialSnapshot(source, dara.String("AK"))
	if err != nil || wrapped == nil {
		t.Fatalf("CredentialSnapshot = %v, %v", wrapped, err)
	}
	ak, err := wrapped.GetAccessKeyId()
	if err != nil || dara.StringValue(ak) != "live-ak" {
		t.Fatalf("compat GetAccessKeyId = %q, %v", dara.StringValue(ak), err)
	}
	sk, err := wrapped.GetAccessKeySecret()
	if err != nil || dara.StringValue(sk) != "live-sk" {
		t.Fatalf("compat GetAccessKeySecret = %q, %v", dara.StringValue(sk), err)
	}
	if dara.StringValue(wrapped.GetType()) != "bearer" {
		t.Fatalf("compat GetType = %q", dara.StringValue(wrapped.GetType()))
	}
	token, err := wrapped.GetSecurityToken()
	if err != nil || dara.StringValue(token) != "live-token" {
		t.Fatalf("compat GetSecurityToken = %q, %v", dara.StringValue(token), err)
	}
	if dara.StringValue(wrapped.GetBearerToken()) != "live-bearer" {
		t.Fatalf("compat GetBearerToken = %q", dara.StringValue(wrapped.GetBearerToken()))
	}
	if source.gets != 1 {
		t.Fatalf("acquisitions = %d, want 1", source.gets)
	}
}
