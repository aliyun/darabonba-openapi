package client

import (
	"errors"
	"github.com/alibabacloud-go/darabonba-openapi/v2/internal/useragent"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
	credentials "github.com/aliyun/credentials-go/credentials"
)

type compatCredentialStub struct {
	model *credentials.CredentialModel
	err   error
}

func (c *compatCredentialStub) GetCredential() (*credentials.CredentialModel, error) {
	return c.model, c.err
}

func (c *compatCredentialStub) GetType() *string { return dara.String("source") }

func (c *compatCredentialStub) GetAccessKeyId() (*string, error) { return dara.String("src-ak"), nil }

func (c *compatCredentialStub) GetAccessKeySecret() (*string, error) {
	return dara.String("src-sk"), nil
}

func (c *compatCredentialStub) GetSecurityToken() (*string, error) {
	return dara.String("src-token"), nil
}

func (c *compatCredentialStub) GetBearerToken() *string { return dara.String("src-bearer") }

func TestUserAgentSnapshotCredentialModelGetters(t *testing.T) {
	model := &credentials.CredentialModel{
		AccessKeyId:     dara.String("snap-ak"),
		AccessKeySecret: dara.String("snap-sk"),
		SecurityToken:   dara.String("snap-token"),
		BearerToken:     dara.String("snap-bearer"),
		Type:            dara.String("sts"),
	}
	snapshot, err := useragent.CredentialSnapshot(&compatCredentialStub{model: model}, dara.String("AK"))
	if err != nil || snapshot == nil {
		t.Fatalf("CredentialSnapshot = %v, %v", snapshot, err)
	}

	if got := dara.StringValue(snapshot.GetType()); got != "sts" {
		t.Fatalf("GetType = %q, want sts", got)
	}
	if ak, err := snapshot.GetAccessKeyId(); err != nil || dara.StringValue(ak) != "snap-ak" {
		t.Fatalf("GetAccessKeyId = %q, %v", dara.StringValue(ak), err)
	}
	if sk, err := snapshot.GetAccessKeySecret(); err != nil || dara.StringValue(sk) != "snap-sk" {
		t.Fatalf("GetAccessKeySecret = %q, %v", dara.StringValue(sk), err)
	}
	if token, err := snapshot.GetSecurityToken(); err != nil || dara.StringValue(token) != "snap-token" {
		t.Fatalf("GetSecurityToken = %q, %v", dara.StringValue(token), err)
	}
	if bearer := dara.StringValue(snapshot.GetBearerToken()); bearer != "snap-bearer" {
		t.Fatalf("GetBearerToken = %q, want snap-bearer", bearer)
	}
	if got, err := snapshot.GetCredential(); err != nil || got != model {
		t.Fatalf("GetCredential = %v, %v; want the frozen model", got, err)
	}
}

func TestUserAgentSnapshotCredentialSourceFallback(t *testing.T) {
	// A provider that answers (nil, nil) has no frozen model; the getters must
	// keep answering through the configured credential.
	snapshot, err := useragent.CredentialSnapshot(&compatCredentialStub{}, dara.String("AK"))
	if err != nil || snapshot == nil {
		t.Fatalf("CredentialSnapshot = %v, %v", snapshot, err)
	}

	if got := dara.StringValue(snapshot.GetType()); got != "source" {
		t.Fatalf("GetType = %q, want source", got)
	}
	if ak, err := snapshot.GetAccessKeyId(); err != nil || dara.StringValue(ak) != "src-ak" {
		t.Fatalf("GetAccessKeyId = %q, %v", dara.StringValue(ak), err)
	}
	if sk, err := snapshot.GetAccessKeySecret(); err != nil || dara.StringValue(sk) != "src-sk" {
		t.Fatalf("GetAccessKeySecret = %q, %v", dara.StringValue(sk), err)
	}
	if token, err := snapshot.GetSecurityToken(); err != nil || dara.StringValue(token) != "src-token" {
		t.Fatalf("GetSecurityToken = %q, %v", dara.StringValue(token), err)
	}
	if bearer := dara.StringValue(snapshot.GetBearerToken()); bearer != "src-bearer" {
		t.Fatalf("GetBearerToken = %q, want src-bearer", bearer)
	}
}

func TestUserAgentCredentialSnapshotAcquisitionError(t *testing.T) {
	acquireErr := errors.New("acquisition failed")
	source := &compatCredentialStub{err: acquireErr}

	got, err := useragent.CredentialSnapshot(source, dara.String("AK"))
	if err != acquireErr {
		t.Fatalf("error = %v, want the unchanged acquisition failure", err)
	}
	if got != credentials.Credential(source) {
		t.Fatalf("snapshot = %v, want the untouched source", got)
	}
	if typ := useragent.CredentialSnapshotType(got); typ != nil {
		t.Fatalf("failed acquisition reported type %v", typ)
	}
	if path := useragent.CredentialModelPath(got); path != nil {
		t.Fatalf("failed acquisition reported path %v", path)
	}
}

func TestCredentialSnapshotType(t *testing.T) {
	if got := useragent.CredentialSnapshotType(nil); got != nil {
		t.Fatalf("CredentialSnapshotType(nil) = %v, want nil", got)
	}
	if got := dara.StringValue(useragent.CredentialSnapshotType(&credentials.CredentialModel{Type: dara.String("sts")})); got != "sts" {
		t.Fatalf("CredentialSnapshotType = %q, want sts", got)
	}
}
