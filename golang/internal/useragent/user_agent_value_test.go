package useragent

import (
	"github.com/alibabacloud-go/darabonba-openapi/v2/utils"
	"os"
	"runtime/debug"
	"strings"
	"testing"

	"github.com/alibabacloud-go/tea/dara"
)

func TestCoreVersionUsesResolvedRelease(t *testing.T) {
	const path = "github.com/alibabacloud-go/darabonba-openapi/v2"
	if coreVersion(nil, false) != "u" {
		t.Fatal("missing build information must not claim a release")
	}
	original := userAgentCoreVersion
	defer func() { userAgentCoreVersion = original }()
	dep := &debug.Module{Path: path, Version: "v2.30.1"}
	info := &debug.BuildInfo{Deps: []*debug.Module{{Path: path + "-other", Version: "v1.0.0"}, dep}}
	for _, tt := range []struct {
		replace *debug.Module
		want    string
	}{
		{nil, "2.30.1"},
		{&debug.Module{Path: path, Version: "v2.30.2-rc.1"}, "2.30.2-rc.1"},
		{&debug.Module{Path: "/local/checkout"}, "u"},
		{&debug.Module{Path: "example.org/private", Version: "v2.0.0"}, "u"},
	} {
		dep.Replace = tt.replace
		userAgentCoreVersion = coreVersion(info, true)
		header := dara.StringValue(GetUserAgentValue(nil, nil))
		if !strings.Contains(header, ";d=openapi-core@"+tt.want+";") {
			t.Errorf("expected core version %q in %q", tt.want, header)
		}
	}
}

// setEnv sets key for the current test and returns a function restoring the
// previous value. testing.T.Setenv needs Go 1.17 and testing.T.Cleanup needs
// Go 1.14, while this repository still builds with Go 1.13.
func setEnv(t *testing.T, key, value string) func() {
	t.Helper()
	previous, existed := os.LookupEnv(key)
	if err := os.Setenv(key, value); err != nil {
		t.Fatalf("set %s: %v", key, err)
	}
	return func() {
		if existed {
			_ = os.Setenv(key, previous)
			return
		}
		_ = os.Unsetenv(key)
	}
}

// clearAgentEnv blanks every Agent marker so detection is deterministic regardless
// of the environment the tests run in. The returned function restores the
// previous environment.
func clearAgentEnv(t *testing.T) func() {
	t.Helper()
	restores := make([]func(), 0, len(userAgentAgentRules))
	for _, rule := range userAgentAgentRules {
		restores = append(restores, setEnv(t, rule.env, ""))
	}
	return func() {
		for _, restore := range restores {
			restore()
		}
	}
}

func officialBlock() string {
	fields := formatUserAgentFields(userAgentOfficialFields("u", nil, nil))
	if fields == "" {
		return ""
	}
	return " " + userAgentAcuaPrefix + " (" + fields + ")"
}

// The release uses acua/0.5.0 with the official fields this SDK can confirm on
// its own (l, d, sg, a) plus the unknown code for dimensions the static helper
// cannot observe (ac, cp). The caller segment is acuc/0.1.
func TestGetUserAgentValueVectors(t *testing.T) {
	t.Run("official block present without caller", func(t *testing.T) {
		defer clearAgentEnv(t)()
		got := dara.StringValue(GetUserAgentValue(nil, nil))
		if want := dara.StringValue(utils.GetUserAgent(nil)) + officialBlock(); got != want {
			t.Fatalf("got %q, want %q", got, want)
		}
		for _, part := range []string{
			"acua/0.5.0 (", "a=u", "ac=u", "cp=u", "sg=2", "l=Go/",
		} {
			if !strings.Contains(got, part) {
				t.Fatalf("missing %q in %q", part, got)
			}
		}
		// d reports the real core library version without a leading "v".
		if want := "d=openapi-core@" + userAgentCoreVersion; !strings.Contains(got, want) {
			t.Fatalf("missing %q in %q", want, got)
		}
		if strings.Contains(got, "openapi-core@v") {
			t.Fatalf("d must not carry a leading v: %q", got)
		}
		if !strings.HasPrefix(userAgentLanguage(), "Go/") {
			t.Fatalf("language %q", userAgentLanguage())
		}
	})

	t.Run("caller content is escaped in acuc only", func(t *testing.T) {
		defer clearAgentEnv(t)()
		got := dara.StringValue(GetUserAgentValue(dara.String("team/blue (test);a=d"), nil))
		want := dara.StringValue(utils.GetUserAgent(nil)) + officialBlock() + " acuc/0.1 (team/blue %28test%29;a=d)"
		if got != want {
			t.Fatalf("got %q, want %q", got, want)
		}
	})

	t.Run("caller escaping covers percent backslash and preserved spacing", func(t *testing.T) {
		defer clearAgentEnv(t)()
		cases := map[string]string{
			"100%":            "100%25",
			`a\b`:             `a%5Cb`,
			"two  spaces":     "two  spaces",
			"a+b/c=d":         "a+b/c=d",
			"CLI/3 (a(b)c)\\": `CLI/3 %28a%28b%29c%29%5C`,
			"计划/1":            `%E8%AE%A1%E5%88%92/1`,
		}
		prefix := dara.StringValue(utils.GetUserAgent(nil)) + officialBlock()
		for in, escaped := range cases {
			got := dara.StringValue(GetUserAgentValue(dara.String(in), nil))
			want := prefix + " acuc/0.1 (" + escaped + ")"
			if got != want {
				t.Fatalf("input %q got %q, want %q", in, got, want)
			}
		}
	})

	t.Run("caller is encoded once from original characters", func(t *testing.T) {
		defer clearAgentEnv(t)()
		got := dara.StringValue(GetUserAgentValue(dara.String("a%28b%29"), nil))
		want := dara.StringValue(utils.GetUserAgent(nil)) + officialBlock() + " acuc/0.1 (a%2528b%2529)"
		if got != want {
			t.Fatalf("got %q, want %q", got, want)
		}
	})

	t.Run("invalid caller text is discarded before acuc", func(t *testing.T) {
		defer clearAgentEnv(t)()
		prefix := dara.StringValue(utils.GetUserAgent(nil)) + officialBlock()
		for _, caller := range []string{
			"a\tb",
			"a\x00b",
			"a\x7fb",
			"a\nb",
			"broken\xffagent",
		} {
			got := dara.StringValue(GetUserAgentValue(dara.String(caller), nil))
			if got != prefix {
				t.Fatalf("caller %q got %q, want %q", caller, got, prefix)
			}
		}
	})

	t.Run("disabled insights keep legacy prefix and append caller verbatim", func(t *testing.T) {
		for _, caller := range []string{
			"CLI/3 acua/0.5.0 (sg=2) acuc/0.1 (two  words)",
			"team/blue (test);a=d",
			"plain-custom/9.9",
			"100% (raw)\\",
		} {
			got := dara.StringValue(GetUserAgentValue(dara.String(caller), dara.Bool(true)))
			want := dara.StringValue(utils.GetUserAgent(nil)) + " " + caller
			if got != want {
				t.Fatalf("caller %q got %q, want %q", caller, got, want)
			}
			if strings.Contains(caller, "(two  words)") && !strings.Contains(got, "(two  words)") {
				t.Fatalf("caller spacing was rewritten: %q", got)
			}
		}
	})

	t.Run("disabled insights with empty caller send prefix only", func(t *testing.T) {
		for _, ua := range []*string{dara.String(""), nil} {
			got := dara.StringValue(GetUserAgentValue(ua, dara.Bool(true)))
			if got != dara.StringValue(utils.GetUserAgent(nil)) {
				t.Fatalf("got %q, want %q", got, dara.StringValue(utils.GetUserAgent(nil)))
			}
		}
	})
}

func TestUserAgentDetectedAgents(t *testing.T) {
	t.Run("no markers report unknown", func(t *testing.T) {
		defer clearAgentEnv(t)()
		if got := userAgentDetectedAgents(); got != "u" {
			t.Fatalf("got %q, want u", got)
		}
	})

	t.Run("multiple markers sorted ascending", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "QODER_AGENT", "1")()
		defer setEnv(t, "CURSOR_AGENT", "1")()
		if got := userAgentDetectedAgents(); got != "c,q" {
			t.Fatalf("got %q, want c,q", got)
		}
	})

	t.Run("duplicate codes are deduplicated", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "CODEX_SHELL", "1")()
		defer setEnv(t, "CODEX_SANDBOX", "1")()
		if got := userAgentDetectedAgents(); got != "d" {
			t.Fatalf("got %q, want d", got)
		}
	})

	t.Run("copilot cli counts any non-empty value", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "COPILOT_CLI", "2")()
		if got := userAgentDetectedAgents(); got != "x" {
			t.Fatalf("got %q, want x", got)
		}
	})

	t.Run("qoder work integration product alone is not an agent marker", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "QODER_WORK_INTEGRATION_PRODUCT", "product-x")()
		if got := userAgentDetectedAgents(); got != "u" {
			t.Fatalf("got %q, want u", got)
		}
	})

	t.Run("qoder work integration product leaves the generic agent in place", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "QODER_WORK_INTEGRATION_PRODUCT", "product-x")()
		defer setEnv(t, "AGENT", "my-agent")()
		if got := userAgentDetectedAgents(); got != "g" {
			t.Fatalf("got %q, want g", got)
		}
	})
}

func TestFormatUserAgentFields(t *testing.T) {
	t.Run("empty map omits the whole official block", func(t *testing.T) {
		if got := formatUserAgentFields(map[string]string{}); got != "" {
			t.Fatalf("got %q, want empty", got)
		}
		if got := formatUserAgentFields(map[string]string{"l": ""}); got != "" {
			t.Fatalf("empty value got %q, want empty", got)
		}
	})

	t.Run("keys sort independent of insertion order", func(t *testing.T) {
		first := formatUserAgentFields(map[string]string{"sg": "2", "l": "Go/1.23", "a": "x"})
		second := formatUserAgentFields(map[string]string{"a": "x", "l": "Go/1.23", "sg": "2"})
		if first != second {
			t.Fatalf("sorting depends on insertion order: %q vs %q", first, second)
		}
		if want := "a=x;l=Go/1.23;sg=2"; first != want {
			t.Fatalf("got %q, want %q", first, want)
		}
	})

	t.Run("values follow the official field encoding", func(t *testing.T) {
		cases := map[string]string{
			"x;y":           "x%3By",
			"x%3By":         "x%253By",
			"x=y":           "x%3Dy",
			"a b":           "a%20b",
			"A-Z_0.9~:/+@-": "A-Z_0.9~:/+@-",
		}
		for in, escaped := range cases {
			if got := encodeUserAgentFieldValue(in); got != escaped {
				t.Fatalf("input %q got %q, want %q", in, got, escaped)
			}
		}
	})

	t.Run("list fields keep structural commas and element encoding", func(t *testing.T) {
		cases := map[string]string{
			"a=b,c":          "a=b,c",
			"a=c,b":          "a=c,b",
			"f=p,q":          "f=p,q",
			"cp=c,a,r,t,r,t": "cp=c,a,r,t,r,t",
			"cp=x,y,x":       "cp=x,y,x",
			"a=b%2Cc,d":      "a=b%252Cc,d",
			"a=b c,d;e":      "a=b%20c,d%3Be",
		}
		for in, want := range cases {
			key := in[:strings.Index(in, "=")]
			value := in[strings.Index(in, "=")+1:]
			if got := formatUserAgentFields(map[string]string{key: value}); got != want {
				t.Fatalf("input %q got %q, want %q", in, got, want)
			}
		}
		if got := formatUserAgentFields(map[string]string{"g": "x;y"}); got != "g=x%3By" {
			t.Fatalf("semicolon in text field got %q, want %q", got, "g=x%3By")
		}
	})

	t.Run("legal non-ASCII text is percent encoded once", func(t *testing.T) {
		if got := formatUserAgentFields(map[string]string{"l": "计划/1"}); got != "l=%E8%AE%A1%E5%88%92/1" {
			t.Fatalf("got %q", got)
		}
	})

	t.Run("invalid official text is reported by field convention", func(t *testing.T) {
		cases := map[string]string{
			"l=Go\t1":       "",
			"d=1\n.2":       "",
			"a=b\tc":        "",
			"a=b,\tc":       "",
			"cp=c,a\t":      "",
			"f=p\x00q":      "",
			"sg=2\t":        "sg=u",
			"cs=Cloud\tSSO": "cs=u",
			"cm=1\n":        "cm=u",
			"ac=1\x7f":      "ac=u",
		}
		for in, want := range cases {
			key := in[:strings.Index(in, "=")]
			value := in[strings.Index(in, "=")+1:]
			if got := formatUserAgentFields(map[string]string{key: value}); got != want {
				t.Fatalf("input %q got %q, want %q", in, got, want)
			}
		}
	})
}

func TestUserAgentAgentRulesMatchCLI(t *testing.T) {
	t.Run("qwen office aliases report y once", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "QWENWORK_BASE_URL", "https://qwen")()
		defer setEnv(t, "QODERWORK_EXECUTION_ENV", "prod")()
		if got := userAgentDetectedAgents(); got != "y" {
			t.Fatalf("got %q, want y", got)
		}
	})

	t.Run("whitespace-only marker is ignored and AGENT reports generic", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "QWENWORK_BASE_URL", "   ")()
		defer setEnv(t, "AGENT", "  ")()
		if got := userAgentDetectedAgents(); got != "u" {
			t.Fatalf("got %q, want u", got)
		}
		defer setEnv(t, "AGENT", "my-agent")()
		if got := userAgentDetectedAgents(); got != "g" {
			t.Fatalf("got %q, want g", got)
		}
	})

	t.Run("specific hit suppresses generic fallback", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "QODER_CLI", "1")()
		defer setEnv(t, "AGENT", "my-agent")()
		if got := userAgentDetectedAgents(); got != "r" {
			t.Fatalf("got %q, want r", got)
		}
	})

	t.Run("open agent is trim non-empty so 0 true and 1 all hit n", func(t *testing.T) {
		for _, value := range []string{"0", "true", "1", " 1 "} {
			func() {
				defer clearAgentEnv(t)()
				defer setEnv(t, "ALIBABA_CLOUD_OPEN_AGENT", value)()
				if got := userAgentDetectedAgents(); got != "n" {
					t.Fatalf("value %q got %q, want n", value, got)
				}
			}()
		}
	})

	t.Run("minimax uses MAVIS_SESSION_TRANSFER_CLIENT", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "MAVIS_SESSION_TRANSFER_CLIENT", "minimax")()
		if got := userAgentDetectedAgents(); got != "i" {
			t.Fatalf("got %q, want i", got)
		}
	})

	t.Run("copilot cli is trim non-empty like the CLI master", func(t *testing.T) {
		defer clearAgentEnv(t)()
		defer setEnv(t, "COPILOT_CLI", "true")()
		if got := userAgentDetectedAgents(); got != "x" {
			t.Fatalf("got %q, want x", got)
		}
		defer setEnv(t, "COPILOT_CLI", "2")()
		if got := userAgentDetectedAgents(); got != "x" {
			t.Fatalf("got %q, want x", got)
		}
		defer setEnv(t, "COPILOT_CLI", "   ")()
		if got := userAgentDetectedAgents(); got != "u" {
			t.Fatalf("got %q, want u for a whitespace-only value", got)
		}
	})
}

// TestUserAgentCredentialPath pins the degrade rule: provider names - whether
// from a merged diagnostic header or a legacy model - never select a source or
// action chain. Only the credential type is reported.
func TestUserAgentCredentialPath(t *testing.T) {
	cases := []struct {
		name     string
		typeName *string
		provider string
		want     string
	}{
		{"direct parameter AK", dara.String("access_key"), "static_ak", "u,a"},
		{"cli profile AK", dara.String("access_key"), "cli_profile/static_ak", "u,a"},
		{"env STS", dara.String("sts"), "env", "u,t"},
		{"instance role", dara.String("sts"), "ecs_ram_role", "u,t"},
		{"instance metadata", dara.String("sts"), "instance_metadata", "u,t"},
		{"instance with assume role", dara.String("sts"), "instance/ram_role_arn", "u,t"},
		{"instance with repeated factory", dara.String("sts"), "instance/ecs_ram_role", "u,t"},
		{"oidc from env", dara.String("sts"), "oidc_role_arn/env", "u,t"},
		{"cli profile oidc path", dara.String("sts"), "oidc_role_arn/cli_profile", "u,t"},
		{"oidc file with assume role", dara.String("sts"), "oidc/ram_role_arn", "u,t"},
		{"one assume role", dara.String("sts"), "ram_role_arn/cli_profile/static_ak", "u,t"},
		{"repeated assume role", dara.String("sts"), "ram_role_arn/ram_role_arn/cli_profile/static_ak", "u,t"},
		{"profile assume role", dara.String("sts"), "profile/ram_role_arn", "u,t"},
		{"sdk profile AK", dara.String("access_key"), "sdk_profile", "u,a"},
		{"system bearer", dara.String("bearer"), "system/bearer", "u,b"},
		{"static sts", dara.String("sts"), "static_sts", "u,t"},
		{"external rsa", dara.String("rsa_key_pair"), "external/rsa_key_pair", "u,q,a"},
		{"ecs ram role type", dara.String("ecs_ram_role"), "", "i,f,t"},
		{"instance type", dara.String("instance"), "", "i,f,t"},
		{"instance metadata type", dara.String("instance_metadata"), "", "i,f,t"},
		{"ram role arn type", dara.String("ram_role_arn"), "", "u,r,t"},
		{"credentials uri type", dara.String("credentials_uri"), "", "h,t"},
		{"oidc role arn type", dara.String("oidc_role_arn"), "", "u,w,t"},
		{"uri external", dara.String("sts"), "uri/external", "u,t"},
		{"uri only", dara.String("sts"), "uri", "u,t"},
		{"env cloud sso", dara.String("sts"), "env/cloud_sso", "u,t"},
		{"env oauth", dara.String("sts"), "env/oauth", "u,t"},
		{"env external", dara.String("sts"), "env/external", "u,t"},
		{"env credential uri", dara.String("sts"), "env/credentials_uri", "u,t"},
		{"env uri", dara.String("sts"), "env/uri", "u,t"},
		{"env instance metadata", dara.String("sts"), "env/instance_metadata", "u,t"},
		{"unknown type keeps provider out", nil, "env/static_sts", "u"},
		{"unknown provider falls back to type", dara.String("sts"), "custom", "u,t"},
		{"type only access key", dara.String("access_key"), "", "u,a"},
	}
	for _, c := range cases {
		t.Run(c.name, func(t *testing.T) {
			if got := userAgentCredentialPath(c.typeName); got != c.want {
				t.Fatalf("got %q, want %q", got, c.want)
			}
		})
	}
}

type fakeCredential struct{ typ *string }

func (f fakeCredential) GetType() *string { return f.typ }

func TestCredentialTypeHelpers(t *testing.T) {
	t.Run("nil credential has no type", func(t *testing.T) {
		if credentialType(nil) != nil {
			t.Fatal("expected nil type")
		}
	})

	t.Run("live credential type feeds cp", func(t *testing.T) {
		defer clearAgentEnv(t)()
		if got := dara.StringValue(credentialType(fakeCredential{typ: dara.String("sts")})); got != "sts" {
			t.Fatalf("got %q", got)
		}
		headers := map[string]*string{}
		ApplyUserAgentWithCredential(headers, nil, nil, "y", fakeCredential{typ: dara.String("sts")})
		if got := dara.StringValue(headers["user-agent"]); !strings.Contains(got, "cp=u,t") || !strings.Contains(got, "ac=y") {
			t.Fatalf("got %q", got)
		}
	})

	t.Run("request provider header is not authoritative", func(t *testing.T) {
		defer clearAgentEnv(t)()
		headers := map[string]*string{"x-acs-credentials-provider": dara.String("static_ak")}
		applyUserAgent(headers, nil, nil, "n", dara.String("access_key"), nil)
		got := dara.StringValue(headers["user-agent"])
		if !strings.Contains(got, "cp=u,a;") {
			t.Fatalf("cp must degrade to the credential type: %q", got)
		}
		if strings.Contains(got, "cp=p,a") || strings.Contains(got, "static_ak") {
			t.Fatalf("request header leaked into cp: %q", got)
		}
		if strings.Contains(got, "acuc/") {
			t.Fatalf("unexpected acuc in %q", got)
		}
	})
}

func TestGetUserAgentValueWithContext(t *testing.T) {
	t.Run("async entry and credential type are reported", func(t *testing.T) {
		defer clearAgentEnv(t)()
		got := dara.StringValue(getUserAgentValue(dara.String("example"), nil, "y", dara.String("sts"), nil))
		for _, part := range []string{"acua/0.5.0 (", "ac=y", "cp=u,t", "acuc/0.1 (example)"} {
			if !strings.Contains(got, part) {
				t.Fatalf("missing %q in %q", part, got)
			}
		}
	})

	t.Run("invalid caller falls back to no acuc", func(t *testing.T) {
		defer clearAgentEnv(t)()
		got := dara.StringValue(getUserAgentValue(dara.String("bad\tcaller"), nil, "n", nil, nil))
		if strings.Contains(got, "acuc/") {
			t.Fatalf("unexpected acuc in %q", got)
		}
	})
}

func TestUserAgentCredentialPathWireGrammar(t *testing.T) {
	for _, invalid := range []string{"p", "p,,t", "p,t,", "x,foo,t", "c,t,r,a", "p,t;sg=1", "p,t\n"} {
		if got := userAgentCredentialPathWithSnapshot(dara.String("sts"), dara.String(invalid)); got != "u,t" {
			t.Errorf("path %q became %q", invalid, got)
		}
	}
	for _, valid := range []string{"c,t,r,t,r,t", "e,o,w,t", "c,o,oi", "x,a", "k,q,a", "p,v,b", "u,g,t"} {
		if got := userAgentCredentialPathWithSnapshot(dara.String("sts"), dara.String(valid)); got != valid {
			t.Errorf("path %q became %q", valid, got)
		}
	}
}

func TestPhase2MetadataHelpers(t *testing.T) {
	t.Run("unknown endpoint and absent product version degrade independently", func(t *testing.T) {
		defer clearAgentEnv(t)()
		got := dara.StringValue(getUserAgentValueWithMetadata(nil, nil, "n", nil, nil, nil, nil))
		if !strings.Contains(got, "acua/1.0.0 (") || !strings.Contains(got, "ep=u") || strings.Contains(got, "pv=") {
			t.Fatalf("got %q", got)
		}
	})

	t.Run("anonymous metadata keeps its final source and product version", func(t *testing.T) {
		defer clearAgentEnv(t)()
		headers := map[string]*string{}
		ApplyUserAgentForAuthTypeWithSnapshotAndMetadata(headers, dara.String("caller"), nil, dara.String("n"), dara.String("Anonymous"), dara.String("access_key"), dara.String("c,a"), dara.String("s"), dara.String("1.2.3"))
		got := dara.StringValue(headers["user-agent"])
		for _, want := range []string{"acua/1.0.0 (", "ep=s", "pv=1.2.3", "cp=n", "acuc/0.1 (caller)"} {
			if !strings.Contains(got, want) {
				t.Fatalf("missing %q in %q", want, got)
			}
		}
	})

	t.Run("apply metadata uses the phase 2 official segment", func(t *testing.T) {
		defer clearAgentEnv(t)()
		headers := map[string]*string{}
		applyUserAgentWithMetadata(headers, nil, nil, "n", nil, nil, dara.String("p"), dara.String("2.0.0"))
		got := dara.StringValue(headers["user-agent"])
		if !strings.Contains(got, "acua/1.0.0 (") || !strings.Contains(got, "ep=p") || !strings.Contains(got, "pv=2.0.0") {
			t.Fatalf("got %q", got)
		}
	})
}

func TestApplyUserAgentRequestLevelPriority(t *testing.T) {
	t.Run("request level caller becomes acuc customer text", func(t *testing.T) {
		defer clearAgentEnv(t)()
		headers := map[string]*string{
			"host":       dara.String("example.com"),
			"User-Agent": dara.String("CLI/3 acua/1.0.0 (l=Go) acuc/1.0 (two  words)"),
		}
		applyUserAgent(headers, dara.String("client-level"), nil, "n", nil, nil)
		if len(headers) != 2 {
			t.Fatalf("unexpected headers %v", headers)
		}
		got := dara.StringValue(headers["user-agent"])
		if strings.Count(strings.ToLower(got), "user-agent") != 0 {
			t.Fatalf("unexpected header name in value %q", got)
		}
		if !strings.Contains(got, "acuc/0.1 (CLI/3 acua/1.0.0 %28l=Go%29 acuc/1.0 %28two  words%29)") {
			t.Fatalf("request-level caller not encoded once: %q", got)
		}
		if strings.Contains(got, "client-level") {
			t.Fatalf("client level should lose to request level: %q", got)
		}
	})

	t.Run("invalid request level falls back to client level", func(t *testing.T) {
		defer clearAgentEnv(t)()
		headers := map[string]*string{"user-agent": dara.String("bad\tvalue")}
		applyUserAgent(headers, dara.String("client/1"), nil, "n", nil, nil)
		if got := dara.StringValue(headers["user-agent"]); !strings.Contains(got, "acuc/0.1 (client/1)") {
			t.Fatalf("got %q", got)
		}
	})

	t.Run("empty request and client omit acuc", func(t *testing.T) {
		defer clearAgentEnv(t)()
		headers := map[string]*string{"user-agent": dara.String("")}
		applyUserAgent(headers, nil, nil, "n", nil, nil)
		if got := dara.StringValue(headers["user-agent"]); strings.Contains(got, "acuc/") {
			t.Fatalf("got %q", got)
		}
	})

	t.Run("current ACUA version in a caller header carries no authority", func(t *testing.T) {
		defer clearAgentEnv(t)()
		headers := map[string]*string{"user-agent": dara.String("app/1 acua/0.5.0 (cp=n;sg=1)")}
		applyUserAgent(headers, dara.String("config/1"), nil, "n", dara.String("sts"), nil)
		got := dara.StringValue(headers["user-agent"])
		if strings.Count(got, " acua/0.5.0 (") != 1 ||
			!strings.Contains(got, ";cp=u,t;") ||
			!strings.Contains(got, "acuc/0.1 (app/1 acua/0.5.0 %28cp=n;sg=1%29)") {
			t.Fatalf("request-level text replaced the official segment: %q", got)
		}
	})

	t.Run("disabled keeps raw caller after the prefix", func(t *testing.T) {
		headers := map[string]*string{"User-Agent": dara.String("bad\tvalue")}
		applyUserAgent(headers, dara.String("client/1"), dara.Bool(true), "n", nil, nil)
		want := dara.StringValue(utils.GetUserAgent(nil)) + " bad\tvalue"
		if got := dara.StringValue(headers["user-agent"]); got != want {
			t.Fatalf("got %q, want %q", got, want)
		}
	})
}

func TestUserAgentcredentialTypeForAuthType(t *testing.T) {
	if got := credentialTypeForAuthType(map[string]*string{}, dara.String("AK"), nil); got != nil {
		t.Fatalf("non-anonymous entry kept a type: %q", dara.StringValue(got))
	}
	cases := []struct {
		name    string
		headers map[string]*string
		want    string
	}{
		{"no material", map[string]*string{}, "anonymous"},
		{"non-bearer authorization", map[string]*string{"Authorization": dara.String("Basic abc")}, "anonymous"},
		{"bearer authorization", map[string]*string{"Authorization": dara.String("Bearer token")}, "bearer"},
		{"id token header", map[string]*string{"x-acs-zero-trust-idtoken": dara.String("id-token")}, "id_token"},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			if got := dara.StringValue(credentialTypeForAuthType(tc.headers, dara.String("Anonymous"), nil)); got != tc.want {
				t.Fatalf("got %q, want %q", got, tc.want)
			}
		})
	}
}

func TestUserAgentIdTokenReportsZeroTrustType(t *testing.T) {
	got := dara.StringValue(getUserAgentValue(nil, nil, "n", dara.String("id_token"), nil))
	if !strings.Contains(got, ";cp=u,d;") {
		t.Fatalf("id token type path missing: %q", got)
	}
	got = dara.StringValue(getUserAgentValue(nil, nil, "n", dara.String("id_token"), nil))
	if !strings.Contains(got, ";cp=u,d;") {
		t.Fatalf("id token snapshot type path missing: %q", got)
	}
}

type pathCredentialStub struct {
	typ  *string
	path *string
}

func (p pathCredentialStub) GetType() *string           { return p.typ }
func (p pathCredentialStub) GetCredentialPath() *string { return p.path }

func TestUserAgentCredentialPathSnapshot(t *testing.T) {
	t.Run("snapshot path wins over the provider name chain", func(t *testing.T) {
		got := dara.StringValue(getUserAgentValue(nil, nil, "n", dara.String("sts"), dara.String("e,a,r,t")))
		if !strings.Contains(got, ";cp=e,a,r,t;") {
			t.Fatalf("snapshot path missing: %q", got)
		}
		if strings.Contains(got, "cp=e,r,t") {
			t.Fatalf("provider fallback must not override the snapshot: %q", got)
		}
	})

	t.Run("missing snapshot does not guess an assume-role chain", func(t *testing.T) {
		for _, path := range []*string{nil, dara.String(""), dara.String("  ")} {
			got := dara.StringValue(getUserAgentValue(nil, nil, "n", dara.String("sts"), path))
			if !strings.Contains(got, ";cp=u,t;") {
				t.Fatalf("path %q got %q", dara.StringValue(path), got)
			}
			if strings.Contains(got, "cp=e,r,t") || strings.Contains(got, "cp=e,a,r,t") {
				t.Fatalf("path %q guessed a chain: %q", dara.StringValue(path), got)
			}
		}
	})

	t.Run("snapshot helpers read the optional getter", func(t *testing.T) {
		if got := CredentialModelPath(nil); got != nil {
			t.Fatalf("nil model returned %q", dara.StringValue(got))
		}
		if got := CredentialModelPath(fakeCredential{typ: dara.String("sts")}); got != nil {
			t.Fatalf("model without path getter returned %q", dara.StringValue(got))
		}
		if got := dara.StringValue(CredentialModelPath(pathCredentialStub{typ: dara.String("sts"), path: dara.String("e,w,t")})); got != "e,w,t" {
			t.Fatalf("got %q", got)
		}
	})

	t.Run("anonymous suppresses the snapshot path", func(t *testing.T) {
		defer clearAgentEnv(t)()
		headers := map[string]*string{}
		ApplyUserAgentForAuthTypeWithSnapshot(headers, nil, nil, dara.String("n"), dara.String("Anonymous"), dara.String("sts"), dara.String("e,a,r,t"))
		got := dara.StringValue(headers["user-agent"])
		if strings.Contains(got, "e,a,r,t") || !strings.Contains(got, "cp=n") {
			t.Fatalf("anonymous path not suppressed: %q", got)
		}
	})
}

func TestUserAgentOfficialFieldsResolveAsyncSentinel(t *testing.T) {
	fields := userAgentOfficialFields("a", dara.String("access_key"), dara.String("p,a"))
	if fields["ac"] != "n" {
		t.Fatalf("sentinel on Go must resolve to n, got %q", fields["ac"])
	}
	if fields["cp"] != "p,a" {
		t.Fatalf("cp changed: %q", fields["cp"])
	}
}
