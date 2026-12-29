package useragent

import (
	"strings"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
)

func TestApplyUserAgentEndpointSource(t *testing.T) {
	headers := map[string]*string{
		"User-Agent": dara.String("caller acua/1.0.0 (ep=p;pv=1.2.3)"),
		"nil-value": nil,
	}
	ApplyUserAgentEndpointSource(headers, dara.String("l"))
	if got := dara.StringValue(headers["User-Agent"]); !strings.Contains(got, "ep=l;pv=1.2.3") {
		t.Fatalf("endpoint source = %q", got)
	}
	ApplyUserAgentEndpointSource(headers, dara.String("invalid"))
	if got := dara.StringValue(headers["User-Agent"]); !strings.Contains(got, "ep=l;pv=1.2.3") {
		t.Fatalf("invalid source changed User-Agent = %q", got)
	}
	ApplyUserAgentEndpointSource(headers, nil)
	if got := dara.StringValue(headers["User-Agent"]); !strings.Contains(got, "ep=l;pv=1.2.3") {
		t.Fatalf("nil source changed User-Agent = %q", got)
	}
}

func TestApplyUserAgentWithCredentialAndMetadata(t *testing.T) {
	headers := map[string]*string{}
	ApplyUserAgentWithCredentialAndMetadata(headers, nil, nil, "n", nil, dara.String("l"), dara.String("1.2.3"))
	wire := dara.StringValue(headers["user-agent"])
	if !strings.Contains(wire, "ep=l") || !strings.Contains(wire, "pv=1.2.3") {
		t.Fatalf("User-Agent = %q", wire)
	}
}
