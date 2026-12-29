//go:build !credentialpath
// +build !credentialpath

package client

import (
	"strings"
	"testing"
)

// assertDirectSTSPath pins cp for a direct Config STS. The released credentials
// package reports the parameter acquisition path, so cp keeps it.
func assertDirectSTSPath(t *testing.T, userAgent string) {
	t.Helper()
	if !strings.Contains(userAgent, "cp=p,t") {
		t.Fatalf("direct Config STS must report the parameter path: %q", userAgent)
	}
}

// assertDirectAccessKeyPath pins cp for a direct Config access key. The
// released credentials package reports the parameter acquisition path.
func assertDirectAccessKeyPath(t *testing.T, userAgent string) {
	t.Helper()
	if !strings.Contains(userAgent, ";ac=n;cp=p,a;") || !strings.Contains(userAgent, "d=openapi-core@u") || !strings.Contains(userAgent, "l=Go/") {
		t.Fatalf("direct Config AK must report the parameter path: %q", userAgent)
	}
}
