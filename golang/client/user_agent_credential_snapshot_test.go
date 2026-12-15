package client

import (
	"github.com/alibabacloud-go/darabonba-openapi/v2/internal/useragent"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
	credentials "github.com/aliyun/credentials-go/credentials"
)

// TestCredentialSnapshotFreezesAcquisition pins the exported DSL entry: one
// provider acquisition per call, signing reads the frozen model, and anonymous
// requests keep the configured credential untouched.
func TestCredentialSnapshotFreezesAcquisition(t *testing.T) {
	source := &liveGetterCredential{model: &credentials.CredentialModel{
		AccessKeyId:     dara.String("snap-ak"),
		AccessKeySecret: dara.String("snap-sk"),
		Type:            dara.String("access_key"),
	}}
	snapshot, err := useragent.CredentialSnapshot(source, dara.String("AK"))
	if err != nil {
		t.Fatalf("CredentialSnapshot error: %v", err)
	}
	if snapshot == nil {
		t.Fatal("CredentialSnapshot returned nil")
	}
	if source.gets != 1 {
		t.Fatalf("acquisitions = %d, want 1", source.gets)
	}
	ak, err := snapshot.GetAccessKeyId()
	if err != nil || dara.StringValue(ak) != "snap-ak" {
		t.Fatalf("snapshot GetAccessKeyId = %q, %v", dara.StringValue(ak), err)
	}
	anonymous, err := useragent.CredentialSnapshot(source, dara.String("Anonymous"))
	if err != nil || anonymous != source || source.gets != 1 {
		t.Fatalf("anonymous snapshot = %v, err %v, acquisitions %d", anonymous, err, source.gets)
	}
}
