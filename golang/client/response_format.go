package client

import (
	"encoding/base64"
	"encoding/json"
	"strconv"
	"unicode/utf8"

	"github.com/alibabacloud-go/tea/dara"
)

// formatSuccessResponse builds the common API envelope. DoRequest treats an
// unrecognized body type as text, while the legacy RPC and ROA methods omit it.
func formatSuccessResponse(response *dara.Response, bodyType string, readUnknownBody bool) (map[string]interface{}, error) {
	status := dara.IntValue(response.StatusCode)
	result := map[string]interface{}{
		"headers":    response.Headers,
		"statusCode": status,
	}

	var body interface{}
	var err error
	switch bodyType {
	case "binary":
		result["body"] = response.Body
		return result, nil
	case "byte":
		body, err = dara.ReadAsBytes(response.Body)
	case "json", "array":
		body, err = dara.ReadAsJSON(response.Body)
		if err == nil && bodyType == "json" {
			body = dara.ToMap(body)
		}
	default:
		if bodyType != "string" && !readUnknownBody {
			return normalizeResponseEnvelope(result, response.Headers)
		}
		body, err = dara.ReadAsString(response.Body)
	}
	if err != nil {
		return nil, err
	}
	result["body"] = body
	return normalizeResponseEnvelope(result, response.Headers)
}

func formatResponseHeadersOnly(headers map[string]*string) (map[string]interface{}, error) {
	return normalizeResponseEnvelope(map[string]interface{}{"headers": headers}, headers)
}

func normalizeResponseEnvelope(result map[string]interface{}, headers map[string]*string) (map[string]interface{}, error) {
	var formattedHeaders interface{}
	if headers != nil {
		values := make(map[string]interface{}, len(headers))
		for key, value := range headers {
			if !utf8.ValidString(key) || (value != nil && !utf8.ValidString(*value)) {
				return legacyResponseEnvelope(result)
			}
			if value == nil {
				values[key] = nil
			} else {
				values[key] = *value
			}
		}
		formattedHeaders = values
	}

	switch body := result["body"].(type) {
	case string:
		if !utf8.ValidString(body) {
			return legacyResponseEnvelope(result)
		}
	case []byte:
		if body == nil {
			result["body"] = nil
		} else {
			result["body"] = base64.StdEncoding.EncodeToString(body)
		}
	case map[string]interface{}:
		if body == nil {
			result["body"] = nil
		} else if !responseJSONWithinFastDepth(body, 256) {
			return legacyResponseEnvelope(result)
		}
	case []interface{}:
		if !responseJSONWithinFastDepth(body, 256) {
			return legacyResponseEnvelope(result)
		}
	}
	// ReadAsJSON creates a fresh tree with json.Number values. The response
	// owns that tree, so it can return it without a JSON round trip or a copy.
	result["headers"] = formattedHeaders
	if status, ok := result["statusCode"].(int); ok {
		result["statusCode"] = json.Number(strconv.Itoa(status))
	}
	return result, nil
}

// The legacy JSON decoder counts the envelope toward its nesting limit.
// Send unusually deep bodies through it to preserve its error behavior.
func responseJSONWithinFastDepth(value interface{}, remaining int) bool {
	if remaining == 0 {
		return false
	}
	switch value := value.(type) {
	case map[string]interface{}:
		for _, child := range value {
			if !responseJSONWithinFastDepth(child, remaining-1) {
				return false
			}
		}
	case []interface{}:
		for _, child := range value {
			if !responseJSONWithinFastDepth(child, remaining-1) {
				return false
			}
		}
	}
	return true
}

func legacyResponseEnvelope(input map[string]interface{}) (map[string]interface{}, error) {
	var result map[string]interface{}
	err := dara.Convert(input, &result)
	return result, err
}
