package client

import (
	"testing"

	"github.com/alibabacloud-go/tea/dara"
)

func TestUserAgentMetadataRecognizesLocalEndpointRules(t *testing.T) {
	for _, mode := range []string{"rule", "map", "productId"} {
		client := newExecuteUATestClient(t, "")
		switch mode {
		case "map":
			client.EndpointMap = map[string]*string{"cn-hangzhou": dara.String("ecs.cn-hangzhou.aliyuncs.com")}
		case "productId":
			client.ProductId = dara.String("test")
		default:
			client.EndpointRule = dara.String("central")
		}
		source, _ := client.userAgentMetadata(&OpenApiRequest{})
		if dara.StringValue(source) != "l" {
			t.Fatalf("%s source = %q, want l", mode, dara.StringValue(source))
		}
	}
}
