package models

import "testing"

func TestConfigDisableSdkUserAgentInsightsRoundTrip(t *testing.T) {
	c := &Config{}
	if got := c.GetDisableSdkUserAgentInsights(); got != nil {
		t.Fatalf("unset config returned %v", *got)
	}
	c.SetDisableSdkUserAgentInsights(true)
	if c.GetDisableSdkUserAgentInsights() == nil || !*c.GetDisableSdkUserAgentInsights() {
		t.Fatal("expected true after SetDisableSdkUserAgentInsights(true)")
	}
	c.SetDisableSdkUserAgentInsights(false)
	if c.GetDisableSdkUserAgentInsights() == nil || *c.GetDisableSdkUserAgentInsights() {
		t.Fatal("expected false after SetDisableSdkUserAgentInsights(false)")
	}
}
