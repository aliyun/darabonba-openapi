import asyncio
import importlib.util
import os
import unittest
from unittest import mock

import httpretty

from alibabacloud_tea_openapi.internal.useragent import Client as _UserAgent
from alibabacloud_tea_openapi import __version__
from alibabacloud_tea_openapi import models as open_api_models
from alibabacloud_tea_openapi.client import Client, _user_agent_metadata
from alibabacloud_tea_openapi.utils import Utils
from alibabacloud_tea_openapi.internal.useragent import (
    _OPENAPI_CORE_VERSION,
    _ACUA_PREFIX,
    _ACUA_PHASE2_PREFIX,
    _official_user_agent_fields,
    _encode_user_agent_caller,
    _encode_user_agent_field_value,
    _format_user_agent_fields,
    _credential_path,
    _detected_agents,
)
from alibabacloud_tea_openapi.utils_models import Config
from darabonba.runtime import RuntimeOptions


DEFAULT = Utils.get_user_agent(None)
# The default insights path keeps the legacy prefix and appends the official
# block generated from the fields this SDK can confirm on its own.
BLOCK = " " + _ACUA_PREFIX + " (" + _format_user_agent_fields(_official_user_agent_fields()) + ")"
# A direct-config AccessKey reports the path carried by the credential snapshot:
# released credentials packages omit it and fall back to the actual type (u,a),
# while snapshots that record caller parameters report p,a.
def _direct_wire_block(path):
    fields = _official_user_agent_fields("n", "access_key", None, path)
    fields["ep"] = "p"
    fields["pv"] = "n"
    return DEFAULT + " " + _ACUA_PHASE2_PREFIX + " (" + _format_user_agent_fields(fields) + ")"


BLOCK_WIRE_SNAPSHOT = {_direct_wire_block(path) for path in ("p,a", "u,a")}


class _UnmarkedClient(Client):
    pass


class _Phase2ProductClient(Client):
    def __init__(self, config, resolved_endpoint=None, product_version="1.2.3"):
        super().__init__(config)
        if not self._endpoint and resolved_endpoint:
            self._endpoint = resolved_endpoint
        attribute_map = getattr(self, "_attribute_map", None)
        if attribute_map is not None:
            if attribute_map.key is None:
                attribute_map.key = {}
            attribute_map.key["productVersion"] = product_version
            if config.endpoint:
                endpoint_source = "p"
            elif self._endpoint:
                endpoint_source = "l"
            else:
                endpoint_source = "u"
            attribute_map.key["endpointSource"] = endpoint_source


class TestUserAgentValue(unittest.TestCase):
    def test_official_d_reports_real_core_version_without_leading_v(self):
        self.assertEqual(_OPENAPI_CORE_VERSION, __version__)
        self.assertEqual(_official_user_agent_fields()["d"], "openapi-core@" + __version__)
        out = _UserAgent.get_user_agent_value("", None)
        self.assertIn("d=openapi-core@" + __version__, out)
        self.assertNotIn("openapi-core@v", out)

    def test_changing_only_package_release_updates_both_headers(self):
        # Use a fresh module without disturbing other tests' imported clients.
        spec = importlib.util.find_spec("alibabacloud_tea_openapi.internal.useragent")
        module = importlib.util.module_from_spec(spec)
        with mock.patch("alibabacloud_tea_openapi.__version__", "0.9.87"):
            spec.loader.exec_module(module)
        legacy = module.Client.get_user_agent_value("", None)
        product = module.Client.get_user_agent_value(
            "", None, endpoint_source="p", product_version="1.2.3")
        for header in (legacy, product):
            self.assertEqual(header.count("d=openapi-core@0.9.87;"), 1)
        self.assertNotIn(";pv=", legacy)
        self.assertIn(";pv=1.2.3;", product)

    def test_default_path_includes_official_fields(self):
        self.assertEqual(_UserAgent.get_user_agent_value("", None), DEFAULT + BLOCK)
        self.assertEqual(_UserAgent.get_user_agent_value(None, None), DEFAULT + BLOCK)
        self.assertEqual(_UserAgent.get_user_agent_value(None, False), DEFAULT + BLOCK)

    def test_phase2_metadata_is_optional_and_sorted(self):
        out = _UserAgent.get_user_agent_value(
            "", None, endpoint_source="l", product_version="1.2.3")
        fields = _official_user_agent_fields()
        fields["pv"] = "1.2.3"
        fields["ep"] = "l"
        self.assertEqual(
            out,
            DEFAULT + " " + _ACUA_PHASE2_PREFIX + " (" + _format_user_agent_fields(fields) + ")")
        self.assertIn(";ep=l;", out)
        self.assertIn(";pv=1.2.3;", out)
        self.assertNotIn("f=", out)
        self.assertEqual(_UserAgent.get_user_agent_value("", None), DEFAULT + BLOCK)

    def test_phase2_omits_empty_product_version_and_normalizes_endpoint(self):
        out = _UserAgent.get_user_agent_value(
            "", None, endpoint_source="invalid", product_version="")
        self.assertIn("acua/1.0.0", out)
        self.assertIn(";ep=u;", out)
        self.assertNotIn("pv=", out)

    def test_caller_content_escaped_in_acuc(self):
        out = _UserAgent.get_user_agent_value("team/blue (test);a=d", None)
        self.assertEqual(out, DEFAULT + BLOCK + " acuc/0.1 (team/blue %28test%29;a=d)")

    def test_caller_escapes_percent_backslash_and_spacing(self):
        cases = {
            "100%": "100%25",
            "a\\b": "a%5Cb",
            "two  spaces": "two  spaces",
            "a+b/c=d": "a+b/c=d",
            "CLI/3 (a(b)c)\\": "CLI/3 %28a%28b%29c%29%5C",
            "\u8ba1\u5212/1": "%E8%AE%A1%E5%88%92/1",
        }
        for raw, escaped in cases.items():
            self.assertEqual(
                _UserAgent.get_user_agent_value(raw, None),
                DEFAULT + BLOCK + " acuc/0.1 (" + escaped + ")",
                raw,
            )

    def test_caller_encoded_once(self):
        self.assertEqual(_UserAgent.get_user_agent_value("a%28b%29", None),
                         DEFAULT + BLOCK + " acuc/0.1 (a%2528b%2529)")

    def test_disabled_keeps_prefix_and_appends_caller_verbatim(self):
        for sample in (
            "CLI/3 acua/0.0.8 (sg=2) acuc/0.1 (two  words)",
            "team/blue (test);a=d",
            "plain-agent",
            "100% (raw)\\",
        ):
            self.assertEqual(_UserAgent.get_user_agent_value(sample, True), DEFAULT + " " + sample)
        self.assertIn("(two  words)",
                      _UserAgent.get_user_agent_value("CLI/3 acuc/0.1 (two  words)", True))

    def test_disabled_empty_value_keeps_prefix(self):
        self.assertEqual(_UserAgent.get_user_agent_value("", True), DEFAULT)
        self.assertEqual(_UserAgent.get_user_agent_value(None, True), DEFAULT)

    def test_false_switch_behaves_like_default(self):
        self.assertEqual(_UserAgent.get_user_agent_value("example", False),
                         DEFAULT + BLOCK + " acuc/0.1 (example)")

    def test_config_does_not_expose_official_fields(self):
        mapped = Config(user_agent="example").to_map()
        self.assertNotIn("officialUserAgentFields", mapped)
        self.assertFalse(hasattr(Config(), "official_user_agent_fields"))

    def test_config_disable_switch_roundtrip(self):
        cfg = Config(user_agent="example", disable_sdk_user_agent_insights=True)
        mapped = cfg.to_map()
        self.assertEqual(mapped["disableSdkUserAgentInsights"], True)
        restored = Config().from_map(mapped)
        self.assertEqual(restored.disable_sdk_user_agent_insights, True)


class TestUserAgentFieldEncoding(unittest.TestCase):
    def test_empty_fields_omit_official_block(self):
        self.assertEqual(_format_user_agent_fields({}), "")
        self.assertEqual(_format_user_agent_fields({"l": ""}), "")

    def test_keys_sorted_independent_of_insertion_order(self):
        first = _format_user_agent_fields({"sg": "2", "l": "Go/1.23", "a": "x"})
        second = _format_user_agent_fields({"a": "x", "l": "Go/1.23", "sg": "2"})
        self.assertEqual(first, second)
        self.assertEqual(first, "a=x;l=Go/1.23;sg=2")

    def test_field_value_encoding(self):
        cases = {
            "x;y": "x%3By",
            "x%3By": "x%253By",
            "x=y": "x%3Dy",
            "a b": "a%20b",
            "A-Z_0.9~:/+@-": "A-Z_0.9~:/+@-",
        }
        for raw, escaped in cases.items():
            self.assertEqual(_encode_user_agent_field_value(raw), escaped, raw)

    def test_caller_encoder_leaves_allowed_characters(self):
        self.assertEqual(_encode_user_agent_caller("a=b;c+d/e"), "a=b;c+d/e")

    def test_invalid_caller_text_is_discarded_before_acuc(self):
        for raw in ("\ud800", "a\tb", "a\x00b", "a\x7fb", "a\nb"):
            self.assertEqual(_UserAgent.get_user_agent_value(raw, None), DEFAULT + BLOCK, repr(raw))

    def test_list_fields_keep_structural_commas(self):
        self.assertEqual(_format_user_agent_fields({"a": "b,c"}), "a=b,c")
        self.assertEqual(_format_user_agent_fields({"a": "c,b"}), "a=c,b")
        self.assertEqual(_format_user_agent_fields({"f": "p,q"}), "f=p,q")
        self.assertEqual(_format_user_agent_fields({"cp": "c,a,r,t,r,t"}),
                         "cp=c,a,r,t,r,t")
        self.assertEqual(_format_user_agent_fields({"cp": "x,y,x"}), "cp=x,y,x")
        self.assertEqual(_format_user_agent_fields({"a": "b%2Cc,d"}),
                         "a=b%252Cc,d")
        self.assertEqual(_format_user_agent_fields({"a": "b c,d;e"}),
                         "a=b%20c,d%3Be")
        self.assertEqual(_format_user_agent_fields({"g": "x;y"}), "g=x%3By")

    def test_legal_non_ascii_text_is_percent_encoded_once(self):
        self.assertEqual(_format_user_agent_fields({"l": "\u8ba1\u5212/1"}),
                         "l=%E8%AE%A1%E5%88%92/1")

    def test_invalid_official_text_is_reported_by_field_convention(self):
        cases = {
            "l": ("Go\t1", ""),
            "d": ("1\n.2", ""),
            "a": ("b\tc", ""),
            "cp": ("c,a\t", ""),
            "f": ("p\x00q", ""),
            "sg": ("2\t", "sg=u"),
            "cs": ("Cloud\tSSO", "cs=u"),
            "cm": ("1\n", "cm=u"),
            "ac": ("1\x7f", "ac=u"),
            "ep": ("p\n", "ep=u"),
        }
        for key, (raw, expected) in cases.items():
            self.assertEqual(_format_user_agent_fields({key: raw}), expected, repr(raw))


class TestUserAgentClientWire(unittest.TestCase):
    def _run_rpc(self, config, auth_type="AK", headers=None, client_factory=None, endpoint_override=None):
        seen = {}

        def request_callback(request, uri, headers):
            seen["user-agent"] = request.headers.get("user-agent")
            headers["x-acs-request-id"] = "id"
            return [200, headers, "{}"]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/", body=request_callback)
        client = (client_factory or Client)(config)
        client.do_rpcrequest(
            "TestAPI", "2022-06-01", "HTTP", "POST", auth_type, "json",
            open_api_models.OpenApiRequest(headers=headers, endpoint_override=endpoint_override), RuntimeOptions())
        return seen.get("user-agent")

    @httpretty.activate
    def test_anonymous_ignores_configured_credential(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent="",
        )
        ua = self._run_rpc(config, auth_type="Anonymous")
        self.assertIn(";ac=n;cp=n;", ua)
        self.assertNotIn("cp=p", ua)
        self.assertNotIn("cp=u", ua)

    @httpretty.activate
    def test_anonymous_reports_injected_bearer(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent="request-caller",
        )
        ua = self._run_rpc(
            config, auth_type="Anonymous",
            headers={"Authorization": "Bearer token-value"})
        self.assertIn(";cp=u,b;", ua)

    @httpretty.activate
    def test_anonymous_reports_zero_trust_id_token(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent="request-caller",
        )
        ua = self._run_rpc(
            config, auth_type="Anonymous",
            headers={"x-acs-zero-trust-idtoken": "id-token-value"})
        self.assertIn(";cp=u,d;", ua)

    @httpretty.activate
    def test_default_path_escapes_caller(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent="team/blue (test);a=d",
        )
        self.assertIn(self._run_rpc(config),
                      {block + " acuc/0.1 (team/blue %28test%29;a=d)"
                       for block in BLOCK_WIRE_SNAPSHOT})

    @httpretty.activate
    def test_default_path_without_caller(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent="",
        )
        self.assertIn(self._run_rpc(config), BLOCK_WIRE_SNAPSHOT)

    @httpretty.activate
    def test_generated_product_release_and_explicit_endpoint(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent="product-caller",
        )
        ua = self._run_rpc(config, client_factory=_Phase2ProductClient)
        self.assertIn("acua/1.0.0", ua)
        self.assertIn(";ac=n;", ua)
        self.assertIn(";ep=p;", ua)
        self.assertIn(";pv=1.2.3;", ua)
        self.assertIn("acuc/0.1 (product-caller)", ua)
        self.assertNotIn("f=", ua)

    @httpretty.activate
    def test_generated_product_uses_resolved_local_endpoint(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="",
            protocol="HTTP",
            user_agent="",
        )
        ua = self._run_rpc(
            config,
            client_factory=lambda cfg: _Phase2ProductClient(cfg, "test.aliyuncs.com"))
        self.assertIn(";ep=l;", ua)
        self.assertIn(";pv=1.2.3;", ua)

    @httpretty.activate
    def test_unmarked_old_subclass_omits_version_and_reports_unknown_endpoint(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent="",
        )
        ua = self._run_rpc(config, client_factory=_UnmarkedClient)
        self.assertIn("acua/1.0.0", ua)
        self.assertIn(";ep=u;", ua)
        self.assertNotIn("pv=", ua)

    @httpretty.activate
    def test_request_endpoint_override_is_always_explicit(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="",
            protocol="HTTP",
            user_agent="",
        )
        ua = self._run_rpc(
            config, client_factory=_UnmarkedClient,
            endpoint_override="test.aliyuncs.com")
        self.assertIn(";ep=p;", ua)
        self.assertNotIn("pv=", ua)

    def test_direct_core_metadata_and_empty_endpoint(self):
        client = Client(Config(endpoint=""))
        self.assertEqual(("u", "n"), _user_agent_metadata(client, None))
        client = Client(Config(endpoint="explicit.example"))
        self.assertEqual(("p", "n"), _user_agent_metadata(client, None))
        self.assertIsNotNone(client._attribute_map)
        unmarked = _UnmarkedClient(Config(endpoint="explicit.example"))
        self.assertEqual(("u", None), _user_agent_metadata(unmarked, None))

    @httpretty.activate
    def test_invalid_caller_is_discarded_but_request_still_sent(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent="broken\tagent",
        )
        self.assertIn(self._run_rpc(config), BLOCK_WIRE_SNAPSHOT)
        self.assertEqual(len(httpretty.latest_requests()), 1)

    @httpretty.activate
    def test_disable_switch_keeps_prefix_and_appends_caller(self):
        verbatim = "CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (example)"
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent=verbatim,
            disable_sdk_user_agent_insights=True,
        )
        self.assertEqual(self._run_rpc(config), DEFAULT + " " + verbatim)

    @httpretty.activate
    def test_disable_switch_without_caller(self):
        config = Config(
            access_key_id="ak",
            access_key_secret="secret",
            endpoint="test.aliyuncs.com",
            protocol="HTTP",
            user_agent="",
            disable_sdk_user_agent_insights=True,
        )
        self.assertEqual(self._run_rpc(config), DEFAULT)


class TestOfficialFieldDerivation(unittest.TestCase):
    VECTORS = [
        ("access_key", "static_ak", "u,a"),
        ("access_key", "cli_profile/static_ak", "u,a"),
        ("sts", "env", "u,t"),
        ("sts", "ecs_ram_role", "u,t"),
        ("sts", "instance_metadata", "u,t"),
        ("sts", "instance/ram_role_arn", "u,t"),
        ("sts", "instance/ecs_ram_role", "u,t"),
        ("sts", "oidc_role_arn/env", "u,t"),
        ("sts", "oidc/ram_role_arn", "u,t"),
        ("sts", "ram_role_arn/cli_profile/static_ak", "u,t"),
        ("sts", "profile/ram_role_arn", "u,t"),
        ("access_key", "sdk_profile", "u,a"),
        ("bearer", "system/bearer", "u,b"),
        ("sts", "static_sts", "u,t"),
        ("rsa_key_pair", "external/rsa_key_pair", "u,q,a"),
        ("sts", "uri/external", "u,t"),
        ("sts", "env/cloud_sso", "u,t"),
        ("sts", "env/oauth", "u,t"),
        ("sts", "env/instance_metadata", "u,t"),
        ("", "env/static_sts", "u"),
        ("sts", "custom", "u,t"),
        ("access_key", "", "u,a"),
        ("sts", "", "u,t"),
        ("bearer", "", "u,b"),
        ("ram_role_arn", "", "u,r,t"),
        ("oidc_role_arn", "", "u,w,t"),
        ("rsa_key_pair", "", "u,q,a"),
        ("ecs_ram_role", "", "i,f,t"),
        ("instance", "", "i,f,t"),
        ("instance_metadata", "", "i,f,t"),
        ("cloud_sso", "", "u,l,t"),
        ("oauth", "", "u,v,t"),
        ("credentials_uri", "", "h,t"),
        ("anonymous", "", "n"),
        ("id_token", "", "u,d"),
        ("none", "", "n"),
        ("", "", "u"),
    ]

    def test_credential_path_wire_grammar(self):
        for value in ('p', 'p,,t', 'p,t,', 'x,foo,t', 'c,t,r,a', 'p,t;sg=1', 'p,t\n'):
            self.assertEqual('u,t', _official_user_agent_fields('n', 'sts', None, value)['cp'], value)
        for value in ('c,t,r,t,r,t', 'e,o,w,t', 'c,o,oi', 'x,a', 'k,q,a', 'p,v,b', 'u,g,t'):
            self.assertEqual(value, _official_user_agent_fields('n', 'sts', None, value)['cp'])

    def test_credential_path_vectors(self):
        for type_name, provider, want in self.VECTORS:
            self.assertEqual(_credential_path(type_name, provider), want, (type_name, provider))

    AGENT_VECTORS = [
        ({}, "u"),
        ({"QWENWORK_BASE_URL": "   ", "AGENT": "  "}, "u"),
        ({"COPILOT_CLI": "\u3000", "AGENT": "\u0085"}, "u"),
        ({"COPILOT_CLI": "\u001c"}, "x"),
        ({"AGENT": "my-agent"}, "g"),
        ({"QODER_AGENT": "1", "CURSOR_AGENT": "1"}, "c,q"),
        ({"CODEX_SHELL": "1", "CODEX_SANDBOX": "1"}, "d"),
        ({"QODER_CLI": "1", "AGENT": "my-agent"}, "r"),
        ({"ALIBABA_CLOUD_OPEN_AGENT": "0"}, "n"),
        ({"ALIBABA_CLOUD_OPEN_AGENT": "true"}, "n"),
        ({"ALIBABA_CLOUD_OPEN_AGENT": "1"}, "n"),
        ({"ALIBABA_CLOUD_OPEN_AGENT": " 1 "}, "n"),
        ({"COPILOT_CLI": "true"}, "x"),
        ({"COPILOT_CLI": "1"}, "x"),
        ({"COPILOT_CLI": "2"}, "x"),
        ({"COPILOT_CLI": "   "}, "u"),
        ({"QODER_WORK_INTEGRATION_PRODUCT": "1"}, "u"),
        ({"QODER_WORK_INTEGRATION_PRODUCT": "1", "AGENT": "my-agent"}, "g"),
        ({"QWENWORK_BASE_URL": "https://qwen", "QODERWORK_EXECUTION_ENV": "prod"}, "y"),
    ]

    def test_agent_detection_shared_vectors(self):
        for env, want in self.AGENT_VECTORS:
            with mock.patch.dict("os.environ", env, clear=True):
                self.assertEqual(_detected_agents(), want, env)


class TestApplyUserAgent(unittest.TestCase):
    def test_none_headers_is_noop(self):
        _UserAgent.apply_user_agent(None, "caller", "configured", False, "n", None)

    def test_provider_header_does_not_feed_cp(self):
        headers = {
            "x-acs-credentials-provider": "cli_profile/static_ak",
            "User-Agent": "request-caller",
        }
        _UserAgent.apply_user_agent(headers, "client", "client", False, "n", None)
        self.assertIn("cp=u;", headers["user-agent"] + ";")

        class WithType:
            def get_type(self):
                return "access_key"

        headers = {
            "x-acs-credentials-provider": "static_ak",
            "User-Agent": "request-caller",
        }
        _UserAgent.apply_user_agent(headers, "client", "client", False, "n", WithType())
        self.assertIn("cp=u,a", headers["user-agent"])
        self.assertNotIn("cp=p,a", headers["user-agent"])

    def test_request_caller_wins_and_invalid_falls_back(self):
        headers = {"User-Agent": "request-caller"}
        _UserAgent.apply_user_agent(headers, "client", "configured", False, "n", None)
        self.assertIn("acuc/0.1 (request-caller)", headers["user-agent"])
        self.assertNotIn("User-Agent", headers)

        headers = {"uSeR-aGeNt": "bad\tcaller"}
        _UserAgent.apply_user_agent(headers, "client", "configured", False, "n", None)
        self.assertIn("acuc/0.1 (configured)", headers["user-agent"])

    def test_legacy_and_built_client_values_are_preserved(self):
        headers = {}
        _UserAgent.apply_user_agent(headers, "plain-client", "configured", False, "n", None)
        self.assertTrue(headers["user-agent"].endswith(" acuc/0.1 (configured)"))

        built = DEFAULT + BLOCK
        headers = {"user-agent": built}
        _UserAgent.apply_user_agent(headers, built, "caller-raw", False, "n", None)
        self.assertIn("acuc/0.1 (caller-raw)", headers["user-agent"])

    def test_disable_switch_prefers_caller_then_client(self):
        headers = {"user-agent": "request-caller"}
        _UserAgent.apply_user_agent(headers, "client", "configured", True, "n", None)
        self.assertEqual(headers["user-agent"], Utils.get_user_agent("request-caller"))

        headers = {}
        _UserAgent.apply_user_agent(headers, "client", "configured", True, "n", None)
        self.assertEqual(headers["user-agent"], "client")

    def test_credential_type_for_auth_type(self):
        self.assertEqual(_UserAgent._credential_type_for_auth_type({}, "AK", "access_key"), "access_key")
        self.assertEqual(_UserAgent._credential_type_for_auth_type({}, "Anonymous", "access_key"), "anonymous")
        self.assertEqual(
            _UserAgent._credential_type_for_auth_type(
                {"Authorization": "Bearer token"}, "Anonymous", "access_key"),
            "bearer")
        self.assertEqual(
            _UserAgent._credential_type_for_auth_type(
                {"x-acs-zero-trust-idtoken": "id-token"}, "Anonymous", "access_key"),
            "id_token")
        headers = {"User-Agent": "caller"}
        _UserAgent.apply_user_agent(headers, None, "caller", False, "n", None, "Anonymous")
        self.assertIn(";ac=n;cp=n;", headers["user-agent"])
        headers = {"User-Agent": "caller", "x-acs-zero-trust-idtoken": "id-token"}
        _UserAgent.apply_user_agent(headers, None, "caller", False, "n", None, "Anonymous")
        self.assertIn(";cp=u,d;", headers["user-agent"])

    def test_credential_type_is_read_or_ignored(self):
        class WithType:
            def get_type(self):
                return "sts"

        class Broken:
            def get_type(self):
                raise RuntimeError("boom")

        headers = {"User-Agent": "caller"}
        _UserAgent.apply_user_agent(headers, None, "caller", False, "y", WithType())
        self.assertIn("cp=u,t", headers["user-agent"])
        self.assertIn("ac=y", headers["user-agent"])

        headers = {"User-Agent": "caller"}
        _UserAgent.apply_user_agent(headers, None, "caller", False, "n", Broken())
        self.assertIn("cp=u", headers["user-agent"])

    def test_credential_path_snapshot_preferred_over_provider_name(self):
        headers = {
            "User-Agent": "caller",
            "x-acs-credentials-provider": "ram_role_arn/default/env",
        }
        _UserAgent.apply_user_agent(
            headers, None, "caller", False, "n", None,
            "AK", "e,a,r,t")
        self.assertIn("cp=e,a,r,t", headers["user-agent"])

        headers = {
            "User-Agent": "caller",
            "x-acs-credentials-provider": "ram_role_arn/env",
        }

        class WithType:
            def get_type(self):
                return "sts"

        _UserAgent.apply_user_agent(
            headers, None, "caller", False, "n", WithType(), "AK", "")
        self.assertIn("cp=u,t", headers["user-agent"])
        self.assertNotIn("cp=e,r,t", headers["user-agent"])

    def test_credential_path_of_reads_optional_getter(self):
        class Model:
            def get_credential_path(self):
                return "e,t,r,t"

        class NonePath:
            def get_credential_path(self):
                return None

        class NotText:
            def get_credential_path(self):
                return 42

        class Broken:
            def get_credential_path(self):
                raise RuntimeError("boom")

        self.assertEqual(_UserAgent._credential_path_of(None), "")
        self.assertEqual(_UserAgent._credential_path_of(object()), "")
        self.assertEqual(_UserAgent._credential_path_of(Model()), "e,t,r,t")
        self.assertEqual(_UserAgent._credential_path_of(NonePath()), "")
        self.assertEqual(_UserAgent._credential_path_of(NotText()), "")
        self.assertEqual(_UserAgent._credential_path_of(Broken()), "")


def _call_official_fields_sync():
    return _official_user_agent_fields('a')['ac']


async def _call_official_fields_async():
    return _official_user_agent_fields('a')['ac']


class TestAsyncCallSentinel(unittest.TestCase):
    def test_sync_entry_resolves_to_n(self):
        self.assertEqual('n', _call_official_fields_sync())

    def test_async_entry_resolves_to_y(self):
        self.assertEqual('y', asyncio.run(_call_official_fields_async()))

    def test_explicit_values_pass_through(self):
        self.assertEqual('n', _official_user_agent_fields('n')['ac'])
        self.assertEqual('y', _official_user_agent_fields('y')['ac'])
        self.assertEqual('u', _official_user_agent_fields('')['ac'])



if __name__ == "__main__":
    unittest.main()
