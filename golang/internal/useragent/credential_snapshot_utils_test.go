package useragent

import (
	"errors"
	"strings"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
	credential "github.com/aliyun/credentials-go/credentials"
)

type snapshotStubCredential struct {
	model  *credential.CredentialModel
	err    error
	calls  int
	akey   *string
	secret *string
	token  *string
	bearer *string
	typ    *string
	path   *string
}

func (s *snapshotStubCredential) GetAccessKeyId() (*string, error) {
	return s.akey, nil
}

func (s *snapshotStubCredential) GetAccessKeySecret() (*string, error) {
	return s.secret, nil
}

func (s *snapshotStubCredential) GetSecurityToken() (*string, error) {
	return s.token, nil
}

func (s *snapshotStubCredential) GetBearerToken() *string {
	return s.bearer
}

func (s *snapshotStubCredential) GetType() *string {
	return s.typ
}

func (s *snapshotStubCredential) GetCredential() (*credential.CredentialModel, error) {
	s.calls++
	return s.model, s.err
}

func TestCredentialSnapshotAcquiresOnce(t *testing.T) {
	source := &snapshotStubCredential{
		typ:    dara.String("access_key"),
		akey:   dara.String("source-ak"),
		secret: dara.String("source-sk"),
		model: &credential.CredentialModel{
			Type:            dara.String("access_key"),
			AccessKeyId:     dara.String("model-ak"),
			AccessKeySecret: dara.String("model-sk"),
			SecurityToken:   dara.String("model-token"),
			BearerToken:     dara.String("model-bearer"),
		},
	}

	snapshot, err := CredentialSnapshot(source, dara.String("AK"))
	if err != nil {
		t.Fatal(err)
	}
	if snapshot == nil {
		t.Fatal("snapshot must be returned")
	}
	if source.calls != 1 {
		t.Fatalf("acquisition must happen once, got %d", source.calls)
	}

	model, err := snapshot.GetCredential()
	if err != nil || model == nil || dara.StringValue(model.AccessKeyId) != "model-ak" {
		t.Fatalf("GetCredential must return the acquired model: %v %v", model, err)
	}
	if got := dara.StringValue(snapshot.GetType()); got != "access_key" {
		t.Fatalf("GetType must read the snapshot model, got %q", got)
	}
	if got, err := snapshot.GetAccessKeyId(); err != nil || dara.StringValue(got) != "model-ak" {
		t.Fatalf("GetAccessKeyId must read the snapshot model, got %v %v", got, err)
	}
	if got, err := snapshot.GetAccessKeySecret(); err != nil || dara.StringValue(got) != "model-sk" {
		t.Fatalf("GetAccessKeySecret must read the snapshot model, got %v %v", got, err)
	}
	if got, err := snapshot.GetSecurityToken(); err != nil || dara.StringValue(got) != "model-token" {
		t.Fatalf("GetSecurityToken must read the snapshot model, got %v %v", got, err)
	}
	if got := dara.StringValue(snapshot.GetBearerToken()); got != "model-bearer" {
		t.Fatalf("GetBearerToken must read the snapshot model, got %q", got)
	}
	if got := CredentialSnapshotType(snapshot); got == nil || dara.StringValue(got) != "access_key" {
		t.Fatalf("CredentialSnapshotType must report the snapshot model type, got %v", got)
	}
	if got := CredentialModelPath(snapshot); got != nil {
		t.Fatalf("model without a path must report none, got %v", got)
	}

	// A second read must not acquire again.
	if _, err := snapshot.GetCredential(); err != nil {
		t.Fatal(err)
	}
	if source.calls != 1 {
		t.Fatalf("snapshot must freeze the acquisition, got %d calls", source.calls)
	}
}

func TestCredentialSnapshotAnonymousAndNil(t *testing.T) {
	if got, err := CredentialSnapshot(nil, nil); got != nil || err != nil {
		t.Fatalf("nil source must stay nil, got %v, %v", got, err)
	}

	source := &snapshotStubCredential{typ: dara.String("access_key"), model: &credential.CredentialModel{}}
	for _, authType := range []string{"Anonymous", " anonymous "} {
		got, err := CredentialSnapshot(source, dara.String(authType))
		if err != nil {
			t.Fatal(err)
		}
		if got != credential.Credential(source) {
			t.Fatalf("authType %q must keep the configured credential", authType)
		}
	}
	if source.calls != 0 {
		t.Fatalf("anonymous requests must not acquire, got %d calls", source.calls)
	}

	// An empty auth type is a normal request, not an anonymous one.
	if got, err := CredentialSnapshot(source, nil); err != nil || got == credential.Credential(source) {
		t.Fatalf("empty auth type must acquire a snapshot, got %v, %v", got, err)
	}
	if source.calls != 1 {
		t.Fatalf("empty auth type must acquire once, got %d calls", source.calls)
	}
}

func TestCredentialSnapshotAcquisitionError(t *testing.T) {
	acquireErr := errors.New("sts unreachable")
	source := &snapshotStubCredential{
		typ:    dara.String("sts"),
		err:    acquireErr,
		akey:   dara.String("source-ak"),
		secret: dara.String("source-sk"),
		token:  dara.String("source-token"),
		bearer: dara.String("source-bearer"),
	}

	snapshot, err := CredentialSnapshot(source, dara.String("AK"))
	if err != acquireErr {
		t.Fatalf("error must be the unchanged acquisition failure, got %v", err)
	}
	if snapshot != credential.Credential(source) {
		t.Fatalf("failed acquisition must keep the configured credential, got %v", snapshot)
	}
	if got := CredentialSnapshotType(snapshot); got != nil {
		t.Fatalf("failed acquisition has no type, got %v", got)
	}
	if CredentialModelPath(snapshot) != nil {
		t.Fatal("failed acquisition must not report a credential path")
	}
}

func TestCredentialSnapshotEmptyModelFallback(t *testing.T) {
	// A provider that answers (nil, nil) has no frozen model; the snapshot must
	// keep answering through the configured credential.
	source := &snapshotStubCredential{
		typ:    dara.String("bearer"),
		akey:   dara.String("source-ak"),
		secret: dara.String("source-sk"),
		token:  dara.String("source-token"),
		bearer: dara.String("source-bearer"),
	}
	snapshot, err := CredentialSnapshot(source, dara.String("AK"))
	if err != nil || snapshot == nil {
		t.Fatalf("CredentialSnapshot = %v, %v", snapshot, err)
	}
	if source.calls != 1 {
		t.Fatalf("acquisitions = %d, want 1", source.calls)
	}
	if model, err := snapshot.GetCredential(); err != nil || model != nil {
		t.Fatalf("GetCredential = %v, %v; want the empty acquisition", model, err)
	}
	if got := dara.StringValue(snapshot.GetType()); got != "bearer" {
		t.Fatalf("GetType = %q, want bearer", got)
	}
	if got, err := snapshot.GetAccessKeyId(); err != nil || dara.StringValue(got) != "source-ak" {
		t.Fatalf("GetAccessKeyId = %q, %v", dara.StringValue(got), err)
	}
	if got, err := snapshot.GetAccessKeySecret(); err != nil || dara.StringValue(got) != "source-sk" {
		t.Fatalf("GetAccessKeySecret = %q, %v", dara.StringValue(got), err)
	}
	if got, err := snapshot.GetSecurityToken(); err != nil || dara.StringValue(got) != "source-token" {
		t.Fatalf("GetSecurityToken = %q, %v", dara.StringValue(got), err)
	}
	if got := dara.StringValue(snapshot.GetBearerToken()); got != "source-bearer" {
		t.Fatalf("GetBearerToken = %q, want source-bearer", got)
	}
	if got := CredentialSnapshotType(snapshot); got != nil {
		t.Fatalf("empty acquisition has no type, got %v", got)
	}
	if CredentialModelPath(snapshot) != nil {
		t.Fatal("empty acquisition must not report a credential path")
	}
}

func TestApplyUserAgentForAuthTypeWithSnapshot(t *testing.T) {
	headers := map[string]*string{}
	ApplyUserAgentForAuthTypeWithSnapshot(headers, dara.String(""), nil, dara.String("n"), dara.String("AK"), dara.String("sts"), dara.String("e,w,t"))
	if got := dara.StringValue(headers["user-agent"]); !strings.Contains(got, "cp=e,w,t") {
		t.Fatalf("snapshot path must win for cp, got %q", got)
	}

	headers = map[string]*string{}
	ApplyUserAgentForAuthTypeWithSnapshot(headers, dara.String(""), nil, dara.String("n"), dara.String("Anonymous"), dara.String("access_key"), dara.String("e,w,t"))
	got := dara.StringValue(headers["user-agent"])
	if !strings.Contains(got, "cp=n") {
		t.Fatalf("anonymous request must report cp=n, got %q", got)
	}
	if strings.Contains(got, "e,w,t") {
		t.Fatalf("anonymous request must drop the configured credential path, got %q", got)
	}
}

func TestCredentialSnapshotTypeVariants(t *testing.T) {
	if got := CredentialSnapshotType(nil); got != nil {
		t.Fatalf("nil snapshot type must be nil, got %v", got)
	}
	var typedNil *credentialSnapshot
	if got := CredentialSnapshotType(typedNil); got != nil {
		t.Fatalf("typed nil snapshot must be nil, got %v", got)
	}
	var modelNil *credential.CredentialModel
	if got := CredentialSnapshotType(modelNil); got != nil {
		t.Fatalf("typed nil model must be nil, got %v", got)
	}
	if got := CredentialSnapshotType(struct{}{}); got != nil {
		t.Fatalf("unknown credential result must be nil, got %v", got)
	}
	if got := dara.StringValue(CredentialSnapshotType(&credential.CredentialModel{Type: dara.String("sts")})); got != "sts" {
		t.Fatalf("model type must be reported, got %q", got)
	}
	if got := dara.StringValue(CredentialSnapshotType(&credentialSnapshot{model: &credential.CredentialModel{Type: dara.String("oidc_role_arn")}})); got != "oidc_role_arn" {
		t.Fatalf("snapshot model type must be reported, got %q", got)
	}
}

func TestUserAgentOfficialFieldsDefaults(t *testing.T) {
	fields := userAgentOfficialFields("", nil, nil)
	if got := fields["ac"]; got != "u" {
		t.Fatalf("empty async entry must report u, got %q", got)
	}
	if got := fields["cp"]; got != "u" {
		t.Fatalf("missing credential must report cp=u, got %q", got)
	}

	fields = userAgentOfficialFields("y", dara.String("access_key"), dara.String("p,a"))
	if got := fields["ac"]; got != "y" {
		t.Fatalf("async entry must report y, got %q", got)
	}
	if got := fields["cp"]; got != "p,a" {
		t.Fatalf("snapshot path must win over the type, got %q", got)
	}
}

func TestUserAgentCredentialPathRemainingTypes(t *testing.T) {
	cases := []struct {
		credentialType string
		want           string
	}{
		{"cloud_sso", "u,l,t"},
		{"oauth", "u,v,t"},
		{"custom_provider", "u"},
	}
	for _, c := range cases {
		if got := userAgentCredentialPath(dara.String(c.credentialType)); got != c.want {
			t.Fatalf("credential type %q: want %q, got %q", c.credentialType, c.want, got)
		}
	}
}

func TestCredentialTypeForAuthTypeAnonymousSources(t *testing.T) {
	cases := []struct {
		name    string
		headers map[string]*string
		want    string
	}{
		{"no material", map[string]*string{}, "anonymous"},
		{"empty header value", map[string]*string{"authorization": dara.String("")}, "anonymous"},
		{"nil header value", map[string]*string{"authorization": nil}, "anonymous"},
		{"zero trust id token", map[string]*string{"x-acs-zero-trust-idtoken": dara.String("t")}, "id_token"},
		{"bearer authorization", map[string]*string{"authorization": dara.String("Bearer abc")}, "bearer"},
	}
	for _, c := range cases {
		if got := dara.StringValue(credentialTypeForAuthType(c.headers, dara.String("Anonymous"), dara.String("access_key"))); got != c.want {
			t.Fatalf("%s: want %q, got %q", c.name, c.want, got)
		}
	}
	if got := dara.StringValue(credentialTypeForAuthType(map[string]*string{}, dara.String("AK"), dara.String("sts"))); got != "sts" {
		t.Fatalf("non-anonymous request must keep the credential type, got %q", got)
	}
}
