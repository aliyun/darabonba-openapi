package client

import (
	"encoding/base64"
	"encoding/json"
	"strconv"
	"unicode/utf8"

	"github.com/alibabacloud-go/tea/dara"
)

// convertResponseEnvelope normalizes an already parsed common response.
// The caller transfers ownership of the envelope and its freshly parsed body.
func convertResponseEnvelope(result map[string]interface{}, out *map[string]interface{}) error {
	headers, ok := result["headers"].(map[string]*string)
	if !ok {
		return dara.Convert(result, out)
	}
	var formattedHeaders interface{}
	if headers != nil {
		values := make(map[string]interface{}, len(headers))
		for key, value := range headers {
			if !utf8.ValidString(key) || (value != nil && !utf8.ValidString(*value)) {
				return dara.Convert(result, out)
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
			return dara.Convert(result, out)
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
			return dara.Convert(result, out)
		}
	case []interface{}:
		if !responseJSONWithinFastDepth(body, 256) {
			return dara.Convert(result, out)
		}
	}
	// ReadAsJSON creates a fresh tree with json.Number values. The response
	// owns that tree, so it can return it without a JSON round trip or a copy.
	result["headers"] = formattedHeaders
	if status, ok := result["statusCode"].(int); ok {
		result["statusCode"] = json.Number(strconv.Itoa(status))
	}
	*out = result
	return nil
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
