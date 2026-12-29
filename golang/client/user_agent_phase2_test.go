package client

import (
	"strings"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
)

func TestUserAgentPhase2DirectCommon(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	got := server.recorded()[0][0]
	for _, expected := range []string{"acua/1.0.0", "ep=p", "pv=n", "d=openapi-core@u"} {
		if !strings.Contains(got, expected) {
			t.Fatalf("User-Agent %q does not contain %q", got, expected)
		}
	}
	if strings.Contains(got, "f=") || strings.Count(got, "acua/1.0.0") != 1 {
		t.Fatalf("unexpected feature or duplicate official segment: %q", got)
	}
}

func TestUserAgentPhase2GeneratedProductMetadata(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newUATestClient(t, server.endpoint(), "", nil)
	if client.AttributeMap == nil || client.AttributeMap.Key == nil {
		t.Fatal("existing internal attribute map is unavailable")
	}
	client.AttributeMap.Key["productVersion"] = dara.String("v1.2.3")
	client.AttributeMap.Key["endpointSource"] = dara.String("l")

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	got := server.recorded()[0][0]
	if !strings.Contains(got, "ep=l") || !strings.Contains(got, "pv=v1.2.3") {
		t.Fatalf("generated metadata missing from User-Agent: %q", got)
	}
}

func TestUserAgentPhase2UnmarkedCompatibilityPath(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	config := CreateConfig()
	config.Protocol = dara.String("HTTP")
	config.Endpoint = dara.String(server.endpoint())
	client := new(Client)
	if err := client.Init(config); err != nil {
		t.Fatal(err)
	}

	if _, err := client.CallApi(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
		t.Fatal(err)
	}
	got := server.recorded()[0][0]
	if !strings.Contains(got, "acua/1.0.0") || !strings.Contains(got, "ep=u") {
		t.Fatalf("unknown source must use phase 2 unknown semantics: %q", got)
	}
	if strings.Contains(got, "pv=") {
		t.Fatalf("unmarked compatibility path must omit product version: %q", got)
	}
}
