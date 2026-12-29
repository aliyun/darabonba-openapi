package useragent

import (
	"testing"

	spi "github.com/alibabacloud-go/alibabacloud-gateway-spi/client"
	"github.com/alibabacloud-go/tea/dara"
)

func TestCopyAttributeMapPreservesMissingAndEmptyMaps(t *testing.T) {
	missing := &spi.AttributeMap{}
	missingCopy := CopyAttributeMap(missing)
	if missingCopy.Key != nil || missingCopy.Attributes != nil {
		t.Fatalf("missing maps became allocated: %#v", missingCopy)
	}

	empty := &spi.AttributeMap{Key: map[string]*string{}, Attributes: map[string]interface{}{}}
	emptyCopy := CopyAttributeMap(empty)
	if emptyCopy.Key == nil || len(emptyCopy.Key) != 0 {
		t.Fatalf("empty key map was not preserved: %#v", emptyCopy.Key)
	}
	if emptyCopy.Attributes == nil || len(emptyCopy.Attributes) != 0 {
		t.Fatalf("empty attributes map was not preserved: %#v", emptyCopy.Attributes)
	}

	value := "original"
	source := &spi.AttributeMap{
		Key:        map[string]*string{"value": &value, "nil": nil},
		Attributes: map[string]interface{}{"value": "original"},
	}
	copied := CopyAttributeMap(source)
	*copied.Key["value"] = "changed"
	copied.Key["added"] = dara.String("new")
	copied.Attributes["value"] = "changed"
	if got := dara.StringValue(source.Key["value"]); got != "original" {
		t.Fatalf("copy shares key string with source: %q", got)
	}
	if _, exists := source.Key["added"]; exists {
		t.Fatal("copy shares key map with source")
	}
	if source.Attributes["value"] != "original" {
		t.Fatal("copy shares attributes map with source")
	}
	if copied.Key["nil"] != nil {
		t.Fatal("nil key value was not preserved")
	}
}

func TestMergeAttributeMapMergesOnlyRequestChanges(t *testing.T) {
	source := &spi.AttributeMap{
		Key: map[string]*string{
			"endpointSource": dara.String("l"),
			"modified":       dara.String("old"),
			"deleted":        dara.String("remove"),
			"unchanged":      dara.String("same"),
		},
		Attributes: map[string]interface{}{
			"modified":  "old",
			"deleted":   "remove",
			"unchanged": "same",
		},
	}
	before := CopyAttributeMap(source)
	request := CopyAttributeMap(source)
	request.Key["endpointSource"] = dara.String("p")
	request.Key["modified"] = dara.String("new")
	request.Key["added"] = dara.String("added")
	delete(request.Key, "deleted")
	request.Attributes["modified"] = "new"
	request.Attributes["added"] = "added"
	delete(request.Attributes, "deleted")

	MergeAttributeMap(source, before, request)
	if got := dara.StringValue(source.Key["endpointSource"]); got != "l" {
		t.Fatalf("endpointSource leaked into shared map: %q", got)
	}
	if got := dara.StringValue(source.Key["modified"]); got != "new" {
		t.Fatalf("modified key = %q", got)
	}
	if got := dara.StringValue(source.Key["added"]); got != "added" {
		t.Fatalf("added key = %q", got)
	}
	if _, exists := source.Key["deleted"]; exists {
		t.Fatal("deleted key was restored")
	}
	if got := dara.StringValue(source.Key["unchanged"]); got != "same" {
		t.Fatalf("unchanged key = %q", got)
	}
	if source.Attributes["modified"] != "new" || source.Attributes["added"] != "added" {
		t.Fatalf("attribute additions/modifications were not merged: %#v", source.Attributes)
	}
	if _, exists := source.Attributes["deleted"]; exists {
		t.Fatal("deleted attribute was restored")
	}
	if source.Attributes["unchanged"] != "same" {
		t.Fatalf("unchanged attribute = %#v", source.Attributes["unchanged"])
	}
}
