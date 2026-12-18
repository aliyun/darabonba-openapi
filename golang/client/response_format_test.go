package client

import (
	"errors"
	"fmt"
	"io"
	"io/ioutil"
	"reflect"
	"strings"
	"testing"

	openapiutil "github.com/alibabacloud-go/darabonba-openapi/v2/utils"
	"github.com/alibabacloud-go/tea/dara"
)

type formatTestBody struct {
	io.Reader
	closed bool
}

func (b *formatTestBody) Close() error {
	b.closed = true
	return nil
}

type formatErrorReader struct{ err error }

func (r formatErrorReader) Read([]byte) (int, error) { return 0, r.err }

func TestCommonResponseFormatParity(t *testing.T) {
	client := &Client{}
	handlers := []struct {
		name        string
		handle      func(*dara.Response, *string) (map[string]interface{}, error)
		headers204  bool
		defaultText bool
	}{
		{"RPC", func(r *dara.Response, b *string) (map[string]interface{}, error) {
			return doRPCRequest_opResponse(r, client, b)
		}, false, false},
		{"ROA", func(r *dara.Response, b *string) (map[string]interface{}, error) {
			return doROARequest_opResponse(r, client, b)
		}, true, false},
		{"ROA form", func(r *dara.Response, b *string) (map[string]interface{}, error) {
			return doROARequestWithForm_opResponse(r, client, b)
		}, true, false},
		{"DoRequest", func(r *dara.Response, b *string) (map[string]interface{}, error) {
			return doRequest_opResponse(r, client, &openapiutil.Params{BodyType: b})
		}, false, true},
		{"RPC with context", func(r *dara.Response, b *string) (map[string]interface{}, error) {
			return doRPCRequestWithCtx_opResponse(r, client, b)
		}, false, false},
		{"ROA with context", func(r *dara.Response, b *string) (map[string]interface{}, error) {
			return doROARequestWithCtx_opResponse(r, client, b)
		}, true, false},
		{"ROA form with context", func(r *dara.Response, b *string) (map[string]interface{}, error) {
			return doROAFormRequestWithCtx_opResponse(r, client, b)
		}, true, false},
		{"DoRequest with context", func(r *dara.Response, b *string) (map[string]interface{}, error) {
			return doRequestWithCtx_opResponse(r, client, &openapiutil.Params{BodyType: b})
		}, false, true},
	}
	headers := map[string]*string{"x-id": dara.String("test"), "nil": nil, "empty": dara.String("")}
	cases := []struct {
		name, bodyType, payload string
		status                  int
		headers                 map[string]*string
	}{
		{"nested JSON", "json", `{"null":null,"inner":{"null":null,"number":9007199254740993,"float":1.2300e+09,"minus":-0,"huge":1e9999,"true":true,"false":false,"string":"<&>中文\ud83d\ude00\u0000","emptyArray":[],"emptyMap":{}}}`, 200, headers},
		{"object string", "json", `"{\"x\":1,\"null\":null}"`, 200, headers},
		{"empty object", "json", "{}", 200, headers},
		{"null object", "json", "null", 200, nil},
		{"empty JSON body", "json", "", 200, map[string]*string{}},
		{"array", "array", `[null,{},[],true,0,"",{"x":null}]`, 200, headers},
		{"empty array", "array", "[]", 200, headers},
		{"null array", "array", "null", 200, headers},
		{"malformed JSON", "json", "{", 200, headers},
		{"deep array", "array", strings.Repeat("[", 10000) + "0" + strings.Repeat("]", 10000), 200, headers},
		{"string", "string", "text <&>\u2028中文", 200, headers},
		{"invalid UTF-8 string", "string", "\xff\xfe<&", 200, headers},
		{"invalid UTF-8 headers", "string", "text", 200, map[string]*string{"\xff": dara.String("first"), "\xfe": dara.String("\xff"), "\ufffd": dara.String("last")}},
		{"byte", "byte", "\x00\xff\xfe", 200, headers},
		{"empty byte", "byte", "", 200, headers},
		{"binary", "binary", "unread", 200, headers},
		{"unknown type", "other", "text", 200, headers},
		{"no body type", "", "text", 200, nil},
		{"204", "binary", "unread", 204, headers},
	}
	for _, handler := range handlers {
		for _, tc := range cases {
			t.Run(handler.name+"/"+tc.name, func(t *testing.T) {
				response := func() (*dara.Response, *formatTestBody) {
					body := &formatTestBody{Reader: strings.NewReader(tc.payload)}
					return &dara.Response{Headers: tc.headers, StatusCode: dara.Int(tc.status), Body: body}, body
				}
				wantResponse, wantBody := response()
				want, wantErr := legacyFormatForTest(wantResponse, tc.bodyType, handler.headers204, handler.defaultText)
				gotResponse, gotBody := response()
				got, gotErr := handler.handle(gotResponse, dara.String(tc.bodyType))
				if got["body"] == gotBody && want["body"] == wantBody {
					// Compare the rest of the envelope after checking stream identity.
					delete(got, "body")
					delete(want, "body")
					actual, readErr := ioutil.ReadAll(gotBody)
					if readErr != nil || string(actual) != tc.payload {
						t.Fatalf("binary stream was consumed: %q, %v", actual, readErr)
					}
				}
				if fmt.Sprint(gotErr) != fmt.Sprint(wantErr) || !reflect.DeepEqual(got, want) || gotBody.closed != wantBody.closed {
					t.Fatalf("got %#v, err %v, closed %v; want %#v, err %v, closed %v", got, gotErr, gotBody.closed, want, wantErr, wantBody.closed)
				}
			})
		}
	}
}

func TestCommonResponseFormatReadError(t *testing.T) {
	readErr := errors.New("read failed")
	for _, bodyType := range []string{"byte", "string", "json", "array", "other"} {
		response := &dara.Response{Body: &formatTestBody{Reader: formatErrorReader{readErr}}}
		got, err := doRequest_opResponse(response, &Client{}, &openapiutil.Params{BodyType: dara.String(bodyType)})
		if got != nil || err != readErr {
			t.Fatalf("%s: got %#v, %v; want nil, %v", bodyType, got, err, readErr)
		}
	}
}

func legacyFormatForTest(response *dara.Response, bodyType string, headers204, defaultText bool) (map[string]interface{}, error) {
	code := dara.IntValue(response.StatusCode)
	var result map[string]interface{}
	if headers204 && code == 204 {
		err := dara.Convert(map[string]map[string]*string{"headers": response.Headers}, &result)
		return result, err
	}
	input := map[string]interface{}{"headers": response.Headers, "statusCode": code}
	var err error
	switch bodyType {
	case "binary":
		input["body"] = response.Body
		return input, nil
	case "byte":
		input["body"], err = dara.ReadAsBytes(response.Body)
	case "json", "array":
		input["body"], err = dara.ReadAsJSON(response.Body)
		if err == nil && bodyType == "json" {
			input["body"] = dara.ToMap(input["body"])
		}
	default:
		if bodyType == "string" || defaultText {
			input["body"], err = dara.ReadAsString(response.Body)
		}
	}
	if err != nil {
		return nil, err
	}
	err = dara.Convert(input, &result)
	return result, err
}

func BenchmarkCommonResponseFormat(b *testing.B) {
	for _, count := range []int{1, 100, 1000} {
		item := `{"InstanceId":"i-123456789","Status":"Running"}`
		payload := `{"RequestId":"id","InstanceStatuses":{"InstanceStatus":[` + item + strings.Repeat(","+item, count-1) + `]}}`
		for _, legacy := range []bool{true, false} {
			b.Run(fmt.Sprintf("items=%d/legacy=%t", count, legacy), func(b *testing.B) {
				response := &dara.Response{Headers: map[string]*string{"x-id": dara.String("id")}, StatusCode: dara.Int(200)}
				body := &formatTestBody{Reader: strings.NewReader(payload)}
				response.Body = body
				params := &openapiutil.Params{BodyType: dara.String("json")}
				b.ReportAllocs()
				b.ResetTimer()
				for i := 0; i < b.N; i++ {
					body.Reader.(*strings.Reader).Reset(payload)
					var err error
					if legacy {
						_, err = legacyFormatForTest(response, "json", false, true)
					} else {
						_, err = doRequest_opResponse(response, nil, params)
					}
					if err != nil {
						b.Fatal(err)
					}
				}
			})
		}
	}
}
