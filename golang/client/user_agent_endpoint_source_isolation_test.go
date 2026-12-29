package client

import (
	"context"
	"errors"
	"net/http"
	"strings"
	"sync"
	"testing"

	spi "github.com/alibabacloud-go/alibabacloud-gateway-spi/client"
	"github.com/alibabacloud-go/tea/dara"
)

func requireEndpointSource(t *testing.T, userAgent, source string) {
	t.Helper()
	if !strings.Contains(userAgent, ";ep="+source+";") {
		t.Fatalf("User-Agent %q does not contain endpoint source %q", userAgent, source)
	}
}

func TestExecuteExplicitOverrideWinsOverLocationMetadata(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newExecuteUATestClient(t, server.endpoint())
			client.AttributeMap.Key["endpointSource"] = dara.String("l")
			client.AttributeMap.Key["productVersion"] = dara.String("2.3.4")
			request := &OpenApiRequest{EndpointOverride: dara.String(server.endpoint())}

			var err error
			if withContext {
				_, err = client.ExecuteWithCtx(context.Background(), uaTestParams(), request, CreateRuntimeOptions())
			} else {
				_, err = client.Execute(uaTestParams(), request, CreateRuntimeOptions())
			}
			if err != nil {
				t.Fatal(err)
			}
			got := server.recorded()[0][0]
			requireEndpointSource(t, got, "p")
			if !strings.Contains(got, ";pv=2.3.4;") {
				t.Fatalf("product version missing from User-Agent: %q", got)
			}
		})
	}
}

type configurationSourceSPI struct {
	uaSigningSPI
	endpoint string
	source   string
}

func (m *configurationSourceSPI) ModifyConfiguration(context *spi.InterceptorContext, attributes *spi.AttributeMap) error {
	if m.endpoint != "" {
		context.Configuration.Endpoint = dara.String(m.endpoint)
	}
	if m.source != "" {
		if attributes.Key == nil {
			attributes.Key = map[string]*string{}
		}
		attributes.Key["endpointSource"] = dara.String(m.source)
	}
	return nil
}

func TestExecuteAcceptsOnlySourceForFinalSPIEndpoint(t *testing.T) {
	for _, tc := range []struct {
		name       string
		endpoint   bool
		spiSource  string
		wantSource string
	}{
		{name: "SPI selected endpoint", endpoint: true, spiSource: "s", wantSource: "s"},
		{name: "provided source for final SPI endpoint", endpoint: true, spiSource: "p", wantSource: "p"},
		{name: "unmarked SPI endpoint", endpoint: true, wantSource: "u"},
		{name: "explicit source with unchanged final authority", spiSource: "s", wantSource: "s"},
	} {
		t.Run(tc.name, func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			initialEndpoint := server.endpoint()
			if tc.endpoint {
				initialEndpoint = "original.invalid"
			}
			client := newExecuteUATestClient(t, initialEndpoint)
			client.AttributeMap.Key["endpointSource"] = dara.String("l")
			gateway := &configurationSourceSPI{source: tc.spiSource}
			if tc.endpoint {
				gateway.endpoint = server.endpoint()
			}
			client.Spi = gateway

			if _, err := client.Execute(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
				t.Fatal(err)
			}
			requireEndpointSource(t, server.recorded()[0][0], tc.wantSource)
			if got := dara.StringValue(client.AttributeMap.Key["endpointSource"]); got != "l" {
				t.Fatalf("SPI mutated shared endpoint source to %q", got)
			}
		})
	}
}

func TestExecuteProductIDOnlyLocalEndpointIsLocal(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newExecuteUATestClient(t, "")
			client.ProductId = dara.String("test")
			client.Spi = &configurationSourceSPI{endpoint: server.endpoint()}
			var err error
			if withContext {
				_, err = client.ExecuteWithCtx(context.Background(), uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
			} else {
				_, err = client.Execute(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
			}
			if err != nil {
				t.Fatal(err)
			}
			requireEndpointSource(t, server.recorded()[0][0], "l")
		})
	}
}

type configurationHostSPI struct {
	uaSigningSPI
	host string
}

func (m *configurationHostSPI) ModifyConfiguration(ctx *spi.InterceptorContext, attributes *spi.AttributeMap) error {
	ctx.Request.Headers["host"] = dara.String(m.host)
	attributes.Key["endpointSource"] = dara.String("s")
	return nil
}

func (m *configurationHostSPI) ModifyRequest(ctx *spi.InterceptorContext, _ *spi.AttributeMap) error {
	ctx.Request.Pathname = dara.String("/")
	ctx.Request.Headers["user-agent"] = ctx.Request.UserAgent
	return nil
}

func TestExecuteConfigurationHostMismatchIsUnknown(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newExecuteUATestClient(t, "original.invalid")
			client.Spi = &configurationHostSPI{host: server.endpoint()}
			var err error
			if withContext {
				_, err = client.ExecuteWithCtx(context.Background(), uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
			} else {
				_, err = client.Execute(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
			}
			if err != nil {
				t.Fatal(err)
			}
			requireEndpointSource(t, server.recorded()[0][0], "u")
		})
	}
}

type responseSourceSPI struct {
	uaSigningSPI
	failFirst bool
	responses int
}

func (m *responseSourceSPI) ModifyResponse(_ *spi.InterceptorContext, attributes *spi.AttributeMap) error {
	if attributes.Key == nil {
		attributes.Key = map[string]*string{}
	}
	attributes.Key["endpointSource"] = dara.String("s")
	m.responses++
	if m.failFirst && m.responses == 1 {
		return &ClientError{Name: dara.String("ServerError"), Message: dara.String("retry once")}
	}
	return nil
}

func newResponseSourceClient(t *testing.T, server *uaRecordingServer, failFirst bool) (*Client, *responseSourceSPI) {
	t.Helper()
	client := newExecuteUATestClient(t, server.endpoint())
	client.AttributeMap.Key["endpointSource"] = dara.String("l")
	gateway := &responseSourceSPI{failFirst: failFirst}
	client.Spi = gateway
	return client, gateway
}

func TestExecuteResponseMetadataDoesNotLeakIntoNextRequest(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client, _ := newResponseSourceClient(t, server, false)

	for request := 0; request < 2; request++ {
		if _, err := client.Execute(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions()); err != nil {
			t.Fatal(err)
		}
	}
	for _, record := range server.recorded() {
		requireEndpointSource(t, record[0], "l")
	}
	if got := dara.StringValue(client.AttributeMap.Key["endpointSource"]); got != "l" {
		t.Fatalf("response SPI mutated shared endpoint source to %q", got)
	}
}

type suffixStateSPI struct {
	uaSigningSPI
	seen []string
}

func (m *suffixStateSPI) ModifyConfiguration(_ *spi.InterceptorContext, attributes *spi.AttributeMap) error {
	if got := dara.StringValue(attributes.Key["endpointSuffix"]); got != "example.net" {
		return errors.New("missing request endpoint suffix")
	}
	m.seen = append(m.seen, dara.StringValue(attributes.Key["x-state"]))
	attributes.Key["x-state"] = dara.String("persisted")
	return nil
}

func TestExecuteSuffixOverlayMergesStateWithoutPersistingDefault(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newExecuteUATestClient(t, server.endpoint())
			client.EndpointSuffix = dara.String("example.net")
			gateway := &suffixStateSPI{}
			client.Spi = gateway
			for request := 0; request < 2; request++ {
				var err error
				if withContext {
					_, err = client.ExecuteWithCtx(context.Background(), uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
				} else {
					_, err = client.Execute(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
				}
				if err != nil {
					t.Fatal(err)
				}
			}
			if len(gateway.seen) != 2 || gateway.seen[0] != "" || gateway.seen[1] != "persisted" {
				t.Fatalf("SPI state was not merged to the real shared map: %#v", gateway.seen)
			}
			if _, exists := client.AttributeMap.Key["endpointSuffix"]; exists {
				t.Fatal("default suffix leaked into shared state")
			}
		})
	}
}

type propertyOnlySPI struct {
	uaSigningSPI
}

func (m *propertyOnlySPI) ModifyConfiguration(context *spi.InterceptorContext, _ *spi.AttributeMap) error {
	context.Request.Headers = map[string]*string{}
	context.Request.UserAgent = dara.String("gateway-property")
	return nil
}

func TestExecutePropertyOnlyGatewayUserAgentIsPreserved(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newExecuteUATestClient(t, server.endpoint())
			client.Spi = &propertyOnlySPI{}
			var err error
			if withContext {
				_, err = client.ExecuteWithCtx(context.Background(), uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
			} else {
				_, err = client.Execute(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
			}
			if err != nil {
				t.Fatal(err)
			}
			if got := server.recorded()[0][0]; got != "gateway-property" {
				t.Fatalf("property-only gateway User-Agent was overwritten: %q", got)
			}
		})
	}
}

type inPlaceEndpointSPI struct {
	uaSigningSPI
	endpoint string
}

func (m *inPlaceEndpointSPI) ModifyRequest(context *spi.InterceptorContext, _ *spi.AttributeMap) error {
	*context.Configuration.Endpoint = m.endpoint
	context.Request.Headers["host"] = context.Configuration.Endpoint
	context.Request.Pathname = dara.String("/")
	context.Request.Headers["user-agent"] = context.Request.UserAgent
	return nil
}

func TestExecuteInPlaceEndpointMutationIsUnknown(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newExecuteUATestClient(t, "original.invalid")
			client.Spi = &inPlaceEndpointSPI{endpoint: server.endpoint()}
			var err error
			if withContext {
				_, err = client.ExecuteWithCtx(context.Background(), uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
			} else {
				_, err = client.Execute(uaTestParams(), &OpenApiRequest{}, CreateRuntimeOptions())
			}
			if err != nil {
				t.Fatal(err)
			}
			requireEndpointSource(t, server.recorded()[0][0], "u")
		})
	}
}

type concurrentStateSPI struct {
	uaSigningSPI
}

func (m *concurrentStateSPI) ModifyConfiguration(context *spi.InterceptorContext, attributes *spi.AttributeMap) error {
	attributes.Key["x-state"] = context.Request.Headers["x-state"]
	return nil
}

func (m *concurrentStateSPI) ModifyRequest(context *spi.InterceptorContext, _ *spi.AttributeMap) error {
	context.Request.Headers["host"] = context.Configuration.Endpoint
	context.Request.Pathname = dara.String("/")
	context.Request.Headers["user-agent"] = context.Request.UserAgent
	return nil
}

type concurrentHTTPClient struct{}

func (concurrentHTTPClient) Call(request *http.Request, transport *http.Transport) (*http.Response, error) {
	return transport.RoundTrip(request)
}

func TestExecuteWithCtxConcurrentAttributeMergeAndMetadataReads(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client := newExecuteUATestClient(t, server.endpoint())
	client.Spi = &concurrentStateSPI{}
	client.HttpClient = concurrentHTTPClient{}
	const workers = 8
	const requestsPerWorker = 10
	start := make(chan struct{})
	errors := make(chan error, workers)
	var wait sync.WaitGroup
	for worker := 0; worker < workers; worker++ {
		wait.Add(1)
		go func(id int) {
			defer wait.Done()
			<-start
			for request := 0; request < requestsPerWorker; request++ {
				input := &OpenApiRequest{Headers: map[string]*string{"x-state": dara.String(string(rune('A' + id)))}}
				_, err := client.ExecuteWithCtx(context.Background(), uaTestParams(), input, CreateRuntimeOptions())
				if err != nil {
					errors <- err
					return
				}
			}
		}(worker)
	}
	close(start)
	wait.Wait()
	close(errors)
	for err := range errors {
		t.Fatal(err)
	}
	if got := len(server.recorded()); got != workers*requestsPerWorker {
		t.Fatalf("unexpected request count: %d", got)
	}
}

func TestCloneAttributeMapDoesNotShareMutableState(t *testing.T) {
	original := &spi.AttributeMap{
		Key:        map[string]*string{"endpointSource": dara.String("l"), "nil": nil},
		Attributes: map[string]interface{}{"scope": "original"},
	}
	clone := cloneAttributeMap(original)
	*original.Key["endpointSource"] = "s"
	clone.Attributes["scope"] = "clone"
	if got := dara.StringValue(clone.Key["endpointSource"]); got != "l" {
		t.Fatalf("cloned string changed with original pointer: %q", got)
	}
	if clone.Key["nil"] != nil {
		t.Fatal("nil key value was not preserved")
	}
	if got := original.Attributes["scope"]; got != "original" {
		t.Fatalf("cloned attributes changed original map: %v", got)
	}
}

func TestMergeAttributeMapDoesNotRestoreUntouchedConcurrentValues(t *testing.T) {
	source := &spi.AttributeMap{
		Key:        map[string]*string{"endpointSource": dara.String("l"), "x": dara.String("old")},
		Attributes: map[string]interface{}{"x": "old"},
	}
	beforeA, requestA := cloneAttributeMap(source), cloneAttributeMap(source)
	beforeB, requestB := cloneAttributeMap(source), cloneAttributeMap(source)
	requestB.Key["x"] = dara.String("new")
	requestB.Attributes["x"] = "new"
	mergeAttributeMap(source, beforeB, requestB)
	mergeAttributeMap(source, beforeA, requestA)
	if got := dara.StringValue(source.Key["x"]); got != "new" {
		t.Fatalf("untouched key restored stale value %q", got)
	}
	if got := source.Attributes["x"]; got != "new" {
		t.Fatalf("untouched attribute restored stale value %v", got)
	}
	if got := dara.StringValue(source.Key["endpointSource"]); got != "l" {
		t.Fatalf("endpoint provenance changed to %q", got)
	}
}

func TestMergeAttributeMapDoesNotRestoreUntouchedFunction(t *testing.T) {
	oldCallback := func() string { return "old" }
	newCallback := func() string { return "new" }
	source := &spi.AttributeMap{
		Key:        map[string]*string{},
		Attributes: map[string]interface{}{"callback": oldCallback, "deleted": "old"},
	}
	beforeA, requestA := cloneAttributeMap(source), cloneAttributeMap(source)
	beforeB, requestB := cloneAttributeMap(source), cloneAttributeMap(source)
	requestB.Attributes["callback"] = newCallback
	requestB.Attributes["added"] = "new"
	delete(requestB.Attributes, "deleted")
	mergeAttributeMap(source, beforeB, requestB)
	mergeAttributeMap(source, beforeA, requestA)
	if got := source.Attributes["callback"].(func() string); got() != "new" {
		t.Fatalf("untouched function restored stale callback %q", got())
	}
	if got := source.Attributes["added"]; got != "new" {
		t.Fatalf("added attribute = %v", got)
	}
	if _, exists := source.Attributes["deleted"]; exists {
		t.Fatal("deleted attribute was restored")
	}
}

func TestMergeAttributeMapAppliesFunctionReplacement(t *testing.T) {
	oldCallback := func() string { return "old" }
	newCallback := func() string { return "new" }
	source := &spi.AttributeMap{Key: map[string]*string{}, Attributes: map[string]interface{}{"callback": oldCallback}}
	before, request := cloneAttributeMap(source), cloneAttributeMap(source)
	request.Attributes["callback"] = newCallback
	mergeAttributeMap(source, before, request)
	if got := source.Attributes["callback"].(func() string); got() != "new" {
		t.Fatalf("function replacement was not merged %q", got())
	}
}

func TestExecuteResponseMetadataDoesNotLeakIntoRetryAttempt(t *testing.T) {
	server := newUARecordingServer()
	defer server.Close()
	client, _ := newResponseSourceClient(t, server, true)
	client.RetryOptions = &dara.RetryOptions{
		Retryable: true,
		RetryCondition: []*dara.RetryCondition{
			{Exception: []string{"ServerError"}, MaxAttempts: 2},
		},
	}
	runtime := CreateRuntimeOptions()
	runtime.MaxAttempts = dara.Int(2)

	if _, err := client.Execute(uaTestParams(), &OpenApiRequest{}, runtime); err != nil {
		t.Fatal(err)
	}
	records := server.recorded()
	if len(records) != 2 {
		t.Fatalf("requests = %d, want 2", len(records))
	}
	for _, record := range records {
		requireEndpointSource(t, record[0], "l")
	}
	if got := dara.StringValue(client.AttributeMap.Key["endpointSource"]); got != "l" {
		t.Fatalf("retry SPI mutated shared endpoint source to %q", got)
	}
}

func TestExecuteLocationSourceMustBeReportedForThisAttempt(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		for _, tc := range []struct {
			name      string
			spiSource string
			want      string
		}{
			{name: "inherited location is stale", want: "u"},
			{name: "same value explicitly reported", spiSource: "s", want: "s"},
		} {
			t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext]+"/"+tc.name, func(t *testing.T) {
				server := newUARecordingServer()
				defer server.Close()
				client := newExecuteUATestClient(t, "original.invalid")
				client.AttributeMap.Key["endpointSource"] = dara.String("s")
				client.Spi = &configurationSourceSPI{endpoint: server.endpoint(), source: tc.spiSource}
				params := uaTestParams()
				params.AuthType = dara.String("Anonymous")
				var err error
				if withContext {
					_, err = client.ExecuteWithCtx(context.Background(), params, &OpenApiRequest{}, CreateRuntimeOptions())
				} else {
					_, err = client.Execute(params, &OpenApiRequest{}, CreateRuntimeOptions())
				}
				if err != nil {
					t.Fatal(err)
				}
				requireEndpointSource(t, server.recorded()[0][0], tc.want)
				if got := dara.StringValue(client.AttributeMap.Key["endpointSource"]); got != "s" {
					t.Fatalf("SPI mutated shared endpoint source to %q", got)
				}
			})
		}
	}
}

type configurationRequestReplacementSPI struct {
	uaSigningSPI
	host           string
	replaceRequest bool
}

func (m *configurationRequestReplacementSPI) ModifyConfiguration(ctx *spi.InterceptorContext, _ *spi.AttributeMap) error {
	headers := map[string]*string{
		"host":              dara.String(m.host),
		"x-spi-replacement": dara.String("headers"),
	}
	if m.replaceRequest {
		replacement := *ctx.Request
		replacement.Headers = headers
		replacement.Headers["x-spi-replacement"] = dara.String("request")
		replacement.UserAgent = nil
		ctx.Request = &replacement
	} else {
		ctx.Request.Headers = headers
	}
	return nil
}

func (m *configurationRequestReplacementSPI) ModifyRequest(ctx *spi.InterceptorContext, _ *spi.AttributeMap) error {
	ctx.Request.Headers["host"] = dara.String(m.host)
	ctx.Request.Pathname = dara.String("/")
	return nil
}

type sharedNonUAStateSPI struct {
	uaSigningSPI
	seen           []string
	seenAttributes []string
}

func (m *sharedNonUAStateSPI) ModifyConfiguration(_ *spi.InterceptorContext, attributes *spi.AttributeMap) error {
	m.seen = append(m.seen, dara.StringValue(attributes.Key["x-spi-state"]))
	attribute, _ := attributes.Attributes["x-state-attr"].(string)
	m.seenAttributes = append(m.seenAttributes, attribute)
	return nil
}

func (m *sharedNonUAStateSPI) ModifyResponse(_ *spi.InterceptorContext, attributes *spi.AttributeMap) error {
	attributes.Key["x-spi-state"] = dara.String("persisted")
	delete(attributes.Key, "x-delete")
	attributes.Attributes["x-state-attr"] = "persisted"
	delete(attributes.Attributes, "x-delete-attr")
	attributes.Key["endpointSource"] = dara.String("s")
	return nil
}

func TestExecutePreservesNonUAStateAcrossRequests(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newExecuteUATestClient(t, server.endpoint())
			client.AttributeMap.Key["endpointSource"] = dara.String("l")
			client.AttributeMap.Key["x-delete"] = dara.String("before")
			client.AttributeMap.Attributes = map[string]interface{}{"x-delete-attr": "before"}
			gateway := &sharedNonUAStateSPI{}
			client.Spi = gateway
			for request := 0; request < 2; request++ {
				params := uaTestParams()
				params.AuthType = dara.String("Anonymous")
				var err error
				if withContext {
					_, err = client.ExecuteWithCtx(context.Background(), params, &OpenApiRequest{}, CreateRuntimeOptions())
				} else {
					_, err = client.Execute(params, &OpenApiRequest{}, CreateRuntimeOptions())
				}
				if err != nil {
					t.Fatal(err)
				}
			}
			if len(gateway.seen) != 2 || gateway.seen[0] != "" || gateway.seen[1] != "persisted" {
				t.Fatalf("configuration state = %q, want [empty persisted]", gateway.seen)
			}
			if got := dara.StringValue(client.AttributeMap.Key["x-spi-state"]); got != "persisted" {
				t.Fatalf("shared non-UA state = %q", got)
			}
			if got := dara.StringValue(client.AttributeMap.Key["endpointSource"]); got != "l" {
				t.Fatalf("shared endpoint source = %q", got)
			}
			if _, exists := client.AttributeMap.Key["x-delete"]; exists {
				t.Fatal("SPI deletion was not merged into shared state")
			}
			if len(gateway.seenAttributes) != 2 || gateway.seenAttributes[0] != "" || gateway.seenAttributes[1] != "persisted" {
				t.Fatalf("configuration attributes = %q", gateway.seenAttributes)
			}
			if got := client.AttributeMap.Attributes["x-state-attr"]; got != "persisted" {
				t.Fatalf("shared attribute = %q", got)
			}
			if _, exists := client.AttributeMap.Attributes["x-delete-attr"]; exists {
				t.Fatal("SPI attribute deletion was not merged")
			}
		})
	}
}

type finalHostSPI struct {
	uaSigningSPI
	host     string
	customUA bool
}

func (m *finalHostSPI) ModifyRequest(context *spi.InterceptorContext, _ *spi.AttributeMap) error {
	context.Request.Headers["host"] = dara.String(m.host)
	context.Request.Pathname = dara.String("/")
	if m.customUA {
		context.Request.Headers["user-agent"] = dara.String("request-hook-custom")
	} else {
		context.Request.Headers["user-agent"] = context.Request.UserAgent
	}
	return nil
}

func TestExecuteCalibratesOnlySDKUserAgentToFinalHost(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		for _, customUA := range []bool{false, true} {
			server := newUARecordingServer()
			client := newExecuteUATestClient(t, "original.invalid")
			client.Spi = &finalHostSPI{host: server.endpoint(), customUA: customUA}
			params := uaTestParams()
			params.AuthType = dara.String("Anonymous")
			request := &OpenApiRequest{EndpointOverride: dara.String("original.invalid")}
			var err error
			if withContext {
				_, err = client.ExecuteWithCtx(context.Background(), params, request, CreateRuntimeOptions())
			} else {
				_, err = client.Execute(params, request, CreateRuntimeOptions())
			}
			if err != nil {
				server.Close()
				t.Fatal(err)
			}
			wire := server.recorded()[0][0]
			server.Close()
			if customUA {
				if wire != "request-hook-custom" {
					t.Fatalf("request hook User-Agent was overwritten: %q", wire)
				}
			} else {
				requireEndpointSource(t, wire, "u")
			}
		}
	}
}

func TestExecuteConfigurationRequestReplacementGetsFinalAnonymousUA(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		for _, replaceRequest := range []bool{false, true} {
			t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext]+map[bool]string{false: "/headers", true: "/request"}[replaceRequest], func(t *testing.T) {
				server := newUARecordingServer()
				defer server.Close()
				client := newExecuteUATestClient(t, server.endpoint())
				client.Spi = &configurationRequestReplacementSPI{host: server.endpoint(), replaceRequest: replaceRequest}
				params := uaTestParams()
				params.AuthType = dara.String("Anonymous")
				var err error
				if withContext {
					_, err = client.ExecuteWithCtx(context.Background(), params, &OpenApiRequest{}, CreateRuntimeOptions())
				} else {
					_, err = client.Execute(params, &OpenApiRequest{}, CreateRuntimeOptions())
				}
				if err != nil {
					t.Fatal(err)
				}
				records := server.recorded()
				if len(records) != 1 || len(records[0]) != 1 {
					t.Fatalf("outgoing User-Agent values = %q, want exactly one", records)
				}
				wire := records[0][0]
				for _, expected := range []string{"acua/1.0.0", ";cp=n;", ";ep=p;", ";pv=n;"} {
					if !strings.Contains(wire, expected) {
						t.Fatalf("User-Agent %q does not contain %q", wire, expected)
					}
				}
			})
		}
	}
}

type finalAuthorityRegressionSPI struct {
	uaSigningSPI
	host                  string
	configuredEndpoint    *string
	nilConfiguredEndpoint bool
	source                string
	dualHost              bool
	configurationOwnedUA  bool
	mutateRequestUA       bool
}

func (m *finalAuthorityRegressionSPI) ModifyConfiguration(ctx *spi.InterceptorContext, attributes *spi.AttributeMap) error {
	if m.configuredEndpoint != nil {
		ctx.Configuration.Endpoint = m.configuredEndpoint
	}
	if m.nilConfiguredEndpoint {
		ctx.Configuration.Endpoint = nil
	}
	if m.source != "" {
		attributes.Key["endpointSource"] = dara.String(m.source)
	}
	if m.configurationOwnedUA {
		ctx.Request.Headers = map[string]*string{
			"User-Agent": dara.String("gateway-config acua/1.0.0 (ep=p;pv=n)"),
		}
		ctx.Request.UserAgent = ctx.Request.Headers["User-Agent"]
	}
	return nil
}

func (m *finalAuthorityRegressionSPI) ModifyRequest(ctx *spi.InterceptorContext, _ *spi.AttributeMap) error {
	ctx.Request.Headers["host"] = dara.String(m.host)
	if m.dualHost {
		ctx.Request.Headers["Host"] = ctx.Configuration.Endpoint
	}
	ctx.Request.Pathname = dara.String("/")
	if m.mutateRequestUA {
		ua := requestUserAgent(ctx.Request.Headers)
		*ua = *ua + " gateway-request"
		ctx.Request.UserAgent = ua
	}
	return nil
}

func executeFinalAuthorityRegression(t *testing.T, withContext bool, client *Client) {
	t.Helper()
	params := uaTestParams()
	params.AuthType = dara.String("Anonymous")
	var err error
	if withContext {
		_, err = client.ExecuteWithCtx(context.Background(), params, &OpenApiRequest{}, CreateRuntimeOptions())
	} else {
		_, err = client.Execute(params, &OpenApiRequest{}, CreateRuntimeOptions())
	}
	if err != nil {
		t.Fatal(err)
	}
}

func TestExecuteFinalAuthorityEquivalenceAndEmptyConfiguration(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			t.Run("equivalent DNS authority keeps explicit source", func(t *testing.T) {
				server := newUARecordingServer()
				defer server.Close()
				client := newExecuteUATestClient(t, "original.invalid")
				host := strings.Replace(server.endpoint(), "127.0.0.1", "localhost", 1)
				configured := strings.ToUpper(host)
				client.Spi = &finalAuthorityRegressionSPI{host: host, configuredEndpoint: &configured, source: "p"}
				executeFinalAuthorityRegression(t, withContext, client)
				requireEndpointSource(t, server.recorded()[0][0], "p")
			})
			t.Run("nil configuration still calibrates final host", func(t *testing.T) {
				server := newUARecordingServer()
				defer server.Close()
				client := newExecuteUATestClient(t, "")
				client.AttributeMap.Key["endpointSource"] = dara.String("l")
				client.Spi = &finalAuthorityRegressionSPI{host: server.endpoint(), nilConfiguredEndpoint: true}
				executeFinalAuthorityRegression(t, withContext, client)
				requireEndpointSource(t, server.recorded()[0][0], "u")
			})
		})
	}
}

func TestExecuteFinalAuthorityUsesTransportHostKey(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			for attempt := 0; attempt < 80; attempt++ {
				client := newExecuteUATestClient(t, "original.invalid")
				configured := "stale.invalid"
				client.Spi = &finalAuthorityRegressionSPI{host: server.endpoint(), configuredEndpoint: &configured, source: "s", dualHost: true}
				executeFinalAuthorityRegression(t, withContext, client)
			}
			for _, record := range server.recorded() {
				requireEndpointSource(t, record[0], "u")
			}
		})
	}
}

func TestExecuteGatewayUserAgentOwnershipSurvivesCallbacks(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		for _, mutateRequest := range []bool{false, true} {
			t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext]+map[bool]string{false: "/configuration", true: "/mutable-request"}[mutateRequest], func(t *testing.T) {
				server := newUARecordingServer()
				defer server.Close()
				client := newExecuteUATestClient(t, "original.invalid")
				if mutateRequest {
					client.AttributeMap.Key["endpointSource"] = dara.String("p")
				}
				client.Spi = &finalAuthorityRegressionSPI{host: server.endpoint(), configurationOwnedUA: !mutateRequest, mutateRequestUA: mutateRequest}
				executeFinalAuthorityRegression(t, withContext, client)
				wire := server.recorded()[0][0]
				if mutateRequest {
					if !strings.HasSuffix(wire, " gateway-request") || !strings.Contains(wire, ";ep=p;") {
						t.Fatalf("request callback User-Agent was rewritten: %q", wire)
					}
				} else if wire != "gateway-config acua/1.0.0 (ep=p;pv=n)" {
					t.Fatalf("configuration callback User-Agent was rewritten: %q", wire)
				}
			})
		}
	}
}

func TestExecuteDisabledInsightsPreserveCallerOfficialSegment(t *testing.T) {
	for _, withContext := range []bool{false, true} {
		t.Run(map[bool]string{false: "Execute", true: "ExecuteWithCtx"}[withContext], func(t *testing.T) {
			server := newUARecordingServer()
			defer server.Close()
			client := newExecuteUATestClient(t, "original.invalid")
			client.DisableSdkUserAgentInsights = dara.Bool(true)
			client.UserAgent = dara.String("cli acua/1.0.0 (ep=p;pv=1.2.3)")
			client.Spi = &finalAuthorityRegressionSPI{host: server.endpoint()}
			executeFinalAuthorityRegression(t, withContext, client)
			records := server.recorded()
			if len(records) != 1 || len(records[0]) != 1 {
				t.Fatalf("outgoing requests/User-Agent values = %v, want exactly one", records)
			}
			wire := records[0][0]
			if !strings.Contains(wire, "cli acua/1.0.0 (ep=p;pv=1.2.3)") || strings.Contains(wire, "ep=u") {
				t.Fatalf("caller User-Agent changed: %q", wire)
			}
		})
	}
}

func TestApplyUserAgentEndpointSourceRejectsMixedCaseGatewayVariant(t *testing.T) {
	for attempt := 0; attempt < 80; attempt++ {
		headers := map[string]*string{
			"user-agent": dara.String("sdk acua/1.0.0 (ep=p;pv=n)"),
			"User-Agent": dara.String("gateway acua/1.0.0 (ep=p;pv=n)"),
		}
		request := &spi.InterceptorContextRequest{Headers: headers, UserAgent: headers["user-agent"]}
		applyUserAgentEndpointSource(request, dara.String("sdk acua/1.0.0 (ep=p;pv=n)"), dara.String("u"))
		if dara.StringValue(headers["User-Agent"]) != "gateway acua/1.0.0 (ep=p;pv=n)" {
			t.Fatalf("gateway case variant was rewritten: %q", dara.StringValue(headers["User-Agent"]))
		}
	}
}

//go:noinline
func capturedAttribute(value string) func() string {
	return func() string { return value }
}

func TestMergeAttributeMapKeepsReplacementClosure(t *testing.T) {
	source := &spi.AttributeMap{Attributes: map[string]interface{}{"callback": capturedAttribute("old")}}
	before, request := isolateAttributeMap(source)
	request.Attributes["callback"] = capturedAttribute("new")
	mergeAttributeMap(source, before, request)
	if got := source.Attributes["callback"].(func() string)(); got != "new" {
		t.Fatalf("lost replacement closure with same entry point: %s", got)
	}
}
