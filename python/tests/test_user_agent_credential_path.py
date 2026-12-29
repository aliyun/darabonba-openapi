"""Request-level tests for the User-Agent ``cp`` credential path field.

Each case sends one real HTTP request to a loopback mock server and asserts the
final outgoing User-Agent prefers the credential path carried by the signing
snapshot, never performs a second acquisition, and degrades to the credential
type for legacy providers without the optional getter.
"""
import asyncio
import copy
import threading
import unittest
import unittest.mock
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from alibabacloud_tea_openapi import models as open_api_models
from alibabacloud_tea_openapi.client import Client
from alibabacloud_tea_openapi.utils_models import Config
from alibabacloud_gateway_spi import models as spi_models
from darabonba.runtime import RuntimeOptions


class RecordingServer:
    """Loopback HTTP server that records every request header map."""

    def __init__(self):
        self.requests = []
        capture = self.requests

        class Handler(BaseHTTPRequestHandler):
            def log_message(self, *args):
                pass

            def do_POST(self):
                length = int(self.headers.get('Content-Length') or 0)
                if length:
                    self.rfile.read(length)
                capture.append({key.lower(): value
                                for key, value in self.headers.items()})
                body = b'{}'
                self.send_response(200)
                self.send_header('Content-Type', 'application/json')
                self.send_header('Content-Length', str(len(body)))
                self.end_headers()
                self.wfile.write(body)

        self.server = ThreadingHTTPServer(('127.0.0.1', 0), Handler)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)

    @property
    def endpoint(self):
        return '127.0.0.1:%d' % self.server.server_port

    def __enter__(self):
        self.thread.start()
        return self

    def __exit__(self, *args):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=5)

    def user_agents(self):
        return [item.get('user-agent') for item in self.requests]


class _Model(object):
    def __init__(self, type_name, provider_name, credential_path):
        self.type = type_name
        self.provider_name = provider_name
        self.credential_path = credential_path
        self.access_key_id = 'ak'
        self.access_key_secret = 'sk'
        self.security_token = 'token'
        self.bearer_token = None

    def get_credential_path(self):
        return self.credential_path


class SnapshotCredential(object):
    """Credential object whose snapshot reports the acquisition path."""

    def __init__(self, type_name, provider_name, credential_path):
        self._model = _Model(type_name, provider_name, credential_path)
        self.acquisitions = 0

    def get_type(self):
        return self._model.type

    def get_credential(self):
        self.acquisitions += 1
        return self._model

    async def get_credential_async(self):
        return self.get_credential()


class LegacyCredential(object):
    """Credential object without the optional snapshot path getter."""

    def __init__(self, type_name, provider_name):
        self._model = _Model(type_name, provider_name, None)
        self.acquisitions = 0

    def get_type(self):
        return self._model.type

    def get_credential(self):
        self.acquisitions += 1
        return self._model


def _send(server, credential, auth_type='AK'):
    config = Config(
        endpoint=server.endpoint,
        protocol='HTTP',
        credential=credential,
        user_agent='',
    )
    client = Client(config)
    client.do_rpcrequest(
        'TestAPI', '2022-06-01', 'HTTP', 'POST', auth_type, 'json',
        open_api_models.OpenApiRequest(), RuntimeOptions())


def _default_signature_config(server, credential):
    return Config(
        endpoint=server.endpoint,
        protocol='HTTP',
        credential=credential,
        user_agent='',
        signature_algorithm='ACS3-HMAC-SHA256',
    )


def _default_signature_params(auth_type='AK'):
    return open_api_models.Params(
        action='TestAPI',
        version='2022-06-01',
        protocol='HTTP',
        pathname='/',
        method='POST',
        auth_type=auth_type,
        style='RPC',
        req_body_type='json',
        body_type='json',
    )


def _send_default_signature(server, credential, auth_type='AK'):
    client = Client(_default_signature_config(server, credential))
    client.call_api(
        _default_signature_params(auth_type),
        open_api_models.OpenApiRequest(), RuntimeOptions())


class TestUserAgentCredentialPathWire(unittest.TestCase):

    def _assert_cp(self, credential, expected_cp, acquisitions=1):
        with RecordingServer() as server:
            _send(server, credential)
            user_agents = server.user_agents()
        self.assertEqual(1, len(user_agents))
        self.assertIn('cp=' + expected_cp + ';', user_agents[0] + ';')
        self.assertEqual(acquisitions, credential.acquisitions)

    def test_env_ak_assumed_role(self):
        self._assert_cp(
            SnapshotCredential('sts', 'ram_role_arn/default/env', 'e,a,r,t'),
            'e,a,r,t')

    def test_env_sts_assumed_role(self):
        self._assert_cp(
            SnapshotCredential('sts', 'ram_role_arn/default/env', 'e,t,r,t'),
            'e,t,r,t')

    def test_direct_oidc_keeps_action(self):
        self._assert_cp(
            SnapshotCredential('sts', 'oidc_role_arn', 'e,w,t'), 'e,w,t')

    def test_legacy_provider_degrades_to_type(self):
        self._assert_cp(
            LegacyCredential('sts', 'ram_role_arn/env'), 'u,t')

    def test_anonymous_reports_n(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,a,r,t')
        with RecordingServer() as server:
            _send(server, credential, auth_type='Anonymous')
            user_agents = server.user_agents()
        self.assertEqual(1, len(user_agents))
        self.assertIn('cp=n;', user_agents[0] + ';')
        # Anonymous requests never acquire credentials.
        self.assertEqual(0, credential.acquisitions)

    def test_default_signature_snapshot_path(self):
        # call_api without signature_version takes the default ACS3 path
        # (do_request), which must report the same signing snapshot.
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        with RecordingServer() as server:
            _send_default_signature(server, credential)
            user_agents = server.user_agents()
        self.assertEqual(1, len(user_agents))
        self.assertIn('ac=n;', user_agents[0])
        self.assertIn('cp=e,w,t;', user_agents[0] + ';')
        self.assertIn('acua/1.0.0', user_agents[0])
        self.assertIn(';ep=p;', user_agents[0])
        self.assertIn(';pv=n;', user_agents[0])
        self.assertNotIn('f=', user_agents[0])
        self.assertEqual(1, credential.acquisitions)

    def test_default_signature_legacy_degrades_to_type(self):
        credential = LegacyCredential('sts', 'ram_role_arn/env')
        with RecordingServer() as server:
            _send_default_signature(server, credential)
            user_agents = server.user_agents()
        self.assertEqual(1, len(user_agents))
        self.assertIn('cp=u,t;', user_agents[0] + ';')

    def test_default_signature_anonymous_reports_n(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,a,r,t')
        with RecordingServer() as server:
            _send_default_signature(server, credential, auth_type='Anonymous')
            user_agents = server.user_agents()
        self.assertEqual(1, len(user_agents))
        self.assertIn('cp=n;', user_agents[0] + ';')
        self.assertEqual(0, credential.acquisitions)

    def test_default_signature_async_snapshot_path(self):
        credential = SnapshotCredential('sts', 'oidc_role_arn', 'e,o,w,t')

        async def call():
            client = Client(_default_signature_config(server, credential))
            await client.call_api_async(
                _default_signature_params(),
                open_api_models.OpenApiRequest(), RuntimeOptions())

        with RecordingServer() as server:
            asyncio.run(call())
            user_agents = server.user_agents()
        self.assertEqual(1, len(user_agents))
        self.assertIn('ac=y;', user_agents[0])
        self.assertIn('cp=e,o,w,t;', user_agents[0] + ';')
        self.assertIn('acua/1.0.0', user_agents[0])
        self.assertIn(';ep=p;', user_agents[0])
        self.assertIn(';pv=n;', user_agents[0])


class _RecordingGatewaySPI(object):
    """Stand-in for the POP gateway: signs with the request credential and
    forwards the SDK-supplied User-Agent into the outgoing headers."""

    def __init__(self):
        self.signed_models = []

    def modify_configuration(self, context, attribute_map):
        pass

    def modify_request(self, context, attribute_map):
        request = context.request
        request.headers['host'] = context.configuration.endpoint
        request.pathname = '/'
        if request.auth_type != 'Anonymous':
            self.signed_models.append(request.credential.get_credential())
        request.headers['user-agent'] = request.user_agent

    def modify_response(self, context, attribute_map):
        pass

    async def modify_configuration_async(self, context, attribute_map):
        pass

    async def modify_request_async(self, context, attribute_map):
        request = context.request
        request.headers['host'] = context.configuration.endpoint
        request.pathname = '/'
        if request.auth_type != 'Anonymous':
            self.signed_models.append(await request.credential.get_credential_async())
        request.headers['user-agent'] = request.user_agent

    async def modify_response_async(self, context, attribute_map):
        pass


class _EndpointChangingGatewaySPI(_RecordingGatewaySPI):
    def __init__(self, endpoint, endpoint_source=None):
        super().__init__()
        self.endpoint = endpoint
        self.endpoint_source = endpoint_source

    def _change_endpoint(self, context, attribute_map):
        context.configuration.endpoint = self.endpoint
        if self.endpoint_source is not None:
            if attribute_map.key is None:
                attribute_map.key = {}
            attribute_map.key['endpointSource'] = self.endpoint_source

    def modify_configuration(self, context, attribute_map):
        self._change_endpoint(context, attribute_map)

    async def modify_configuration_async(self, context, attribute_map):
        self._change_endpoint(context, attribute_map)


class _FixedHostGatewaySPI(_RecordingGatewaySPI):
    """No-op configuration SPI which sends to loopback and optionally replaces
    the request or its headers before the SDK assembles the final User-Agent."""

    def __init__(self, host, replacement=None):
        super().__init__()
        self.host = host
        self.replacement = replacement

    def _replace(self, context):
        if self.replacement == 'headers':
            context.request.headers = {
                'host': self.host,
                'x-spi-replacement': 'headers',
            }
        elif self.replacement == 'request':
            replacement = copy.deepcopy(context.request)
            replacement.headers = {
                'host': self.host,
                'x-spi-replacement': 'request',
            }
            replacement.user_agent = None
            context.request = replacement

    def modify_configuration(self, context, attribute_map):
        self._replace(context)

    async def modify_configuration_async(self, context, attribute_map):
        self._replace(context)

    def modify_request(self, context, attribute_map):
        context.request.headers['host'] = self.host
        context.request.pathname = '/'
        if self.replacement is None:
            context.request.headers['user-agent'] = context.request.user_agent

    async def modify_request_async(self, context, attribute_map):
        self.modify_request(context, attribute_map)


class _EmptyKeyGatewaySPI(_FixedHostGatewaySPI):
    def modify_configuration(self, context, attribute_map):
        super().modify_configuration(context, attribute_map)
        attribute_map.key = None

    async def modify_configuration_async(self, context, attribute_map):
        await super().modify_configuration_async(context, attribute_map)
        attribute_map.key = None

    def modify_request(self, context, attribute_map):
        super().modify_request(context, attribute_map)
        attribute_map.key = None

    async def modify_request_async(self, context, attribute_map):
        await super().modify_request_async(context, attribute_map)
        attribute_map.key = None


class _ConfigurationHostGatewaySPI(_RecordingGatewaySPI):
    def modify_configuration(self, context, attribute_map):
        context.request.headers['host'] = 'different.example.com'
        attribute_map.key['endpointSource'] = 's'

    async def modify_configuration_async(self, context, attribute_map):
        self.modify_configuration(context, attribute_map)

    def modify_request(self, context, attribute_map):
        context.request.headers['user-agent'] = context.request.user_agent

    async def modify_request_async(self, context, attribute_map):
        self.modify_request(context, attribute_map)


class _FinalAuthorityRegressionSPI(_RecordingGatewaySPI):
    _UNSET = object()

    def __init__(self, host, configured_endpoint=_UNSET, source=None,
                 configuration_user_agent=None, mixed_case_user_agent=None):
        super().__init__()
        self.host = host
        self.configured_endpoint = configured_endpoint
        self.source = source
        self.configuration_user_agent = configuration_user_agent
        self.mixed_case_user_agent = mixed_case_user_agent
        self.response_gateway_user_agent = None

    def _configure(self, context, attribute_map):
        if self.configured_endpoint is not self._UNSET:
            context.configuration.endpoint = self.configured_endpoint
        if self.source is not None:
            attribute_map.key['endpointSource'] = self.source
        if self.configuration_user_agent is not None:
            context.request.headers = {
                'user-agent': self.configuration_user_agent,
            }
            context.request.user_agent = self.configuration_user_agent

    def modify_configuration(self, context, attribute_map):
        self._configure(context, attribute_map)

    async def modify_configuration_async(self, context, attribute_map):
        self._configure(context, attribute_map)

    def _request(self, context):
        context.request.headers['host'] = self.host
        context.request.pathname = '/'
        if self.mixed_case_user_agent is not None:
            context.request.headers = {
                'User-Agent': self.mixed_case_user_agent,
                'user-agent': context.request.user_agent,
                'host': self.host,
            }

    def modify_request(self, context, attribute_map):
        self._request(context)

    async def modify_request_async(self, context, attribute_map):
        self._request(context)

    def modify_response(self, context, attribute_map):
        self.response_gateway_user_agent = context.request.headers.get('User-Agent')

    async def modify_response_async(self, context, attribute_map):
        self.modify_response(context, attribute_map)


class _LegacyAccessorGatewaySPI(_RecordingGatewaySPI):
    """Released gateway builds that read the pre-CredentialModel accessors."""

    def __init__(self):
        super(_LegacyAccessorGatewaySPI, self).__init__()
        self.accessors = []

    def modify_request(self, context, attribute_map):
        credential = context.request.credential
        if context.request.auth_type != 'Anonymous':
            self.accessors.append((
                credential.get_type(),
                credential.get_access_key_id(),
                credential.get_access_key_secret(),
                credential.get_security_token(),
                credential.get_bearer_token(),
            ))
        super(_LegacyAccessorGatewaySPI, self).modify_request(context, attribute_map)

    async def modify_request_async(self, context, attribute_map):
        credential = context.request.credential
        if context.request.auth_type != 'Anonymous':
            self.accessors.append((
                credential.get_type(),
                await credential.get_access_key_id_async(),
                await credential.get_access_key_secret_async(),
                await credential.get_security_token_async(),
                credential.get_bearer_token(),
            ))
        await super(_LegacyAccessorGatewaySPI, self).modify_request_async(context, attribute_map)


class _RecordedResponse(object):
    status_code = 200
    headers = {}
    body = b'{}'


class _SuffixStateGatewaySPI(_RecordingGatewaySPI):
    def __init__(self):
        super().__init__()
        self.seen = []

    def _record(self, attribute_map):
        self.seen.append(attribute_map.key.get('x-spi-state'))
        assert attribute_map.key['endpointSuffix'] == 'example.net'
        attribute_map.key['x-spi-state'] = 'persisted'

    def modify_configuration(self, context, attribute_map):
        self._record(attribute_map)

    async def modify_configuration_async(self, context, attribute_map):
        self._record(attribute_map)


class _SharedStateGatewaySPI(_FixedHostGatewaySPI):
    def __init__(self):
        super().__init__('unused.invalid')
        self.seen = []

    def _record(self, attribute_map):
        self.assert_clean_endpoint_metadata(attribute_map)
        self.seen.append(attribute_map.key.get('x-spi-state'))
        attribute_map.key['x-spi-state'] = 'persisted'

    @staticmethod
    def assert_clean_endpoint_metadata(attribute_map):
        assert not attribute_map.key.get('endpointSource')
        assert not attribute_map.key.get('endpointSuffix')

    def modify_configuration(self, context, attribute_map):
        super().modify_configuration(context, attribute_map)
        self._record(attribute_map)

    async def modify_configuration_async(self, context, attribute_map):
        await super().modify_configuration_async(context, attribute_map)
        self._record(attribute_map)


class _FailingStateGatewaySPI(_RecordingGatewaySPI):
    def _fail(self, attribute_map):
        attribute_map.key['x-state'] = 'changed'
        del attribute_map.key['x-delete']
        raise RuntimeError('configuration boom')

    def modify_configuration(self, context, attribute_map):
        self._fail(attribute_map)

    async def modify_configuration_async(self, context, attribute_map):
        self._fail(attribute_map)


class TestSpiExecuteUserAgent(unittest.TestCase):
    """execute() hands the gateway a credential used for signing; the
    User-Agent copied to the wire must report that same snapshot and the
    gateway must not acquire a second time."""

    def _run_loopback(self, spi, run_async=False, disabled=False):
        with RecordingServer() as server:
            endpoint = server.endpoint
            if isinstance(spi, _FixedHostGatewaySPI):
                spi.host = endpoint
            if isinstance(spi, _FinalAuthorityRegressionSPI) and disabled:
                spi.host = endpoint
                spi.configured_endpoint = endpoint
            config = Config(
                endpoint=endpoint if not disabled else 'original.invalid',
                protocol='HTTP',
                user_agent='caller acua/1.0.0 (ep=p;pv=custom)' if disabled else '',
                disable_sdk_user_agent_insights=disabled,
            )
            if not isinstance(spi, _FixedHostGatewaySPI) and not disabled:
                config.endpoint_suffix = 'example.net'
            client = Client(config)
            client._spi = spi
            for _ in range(2 if isinstance(spi, (_SuffixStateGatewaySPI, _SharedStateGatewaySPI)) else 1):
                if run_async:
                    asyncio.run(client.execute_async(
                        _default_signature_params('Anonymous'),
                        open_api_models.OpenApiRequest(), RuntimeOptions()))
                else:
                    client.execute(
                        _default_signature_params('Anonymous'),
                        open_api_models.OpenApiRequest(), RuntimeOptions())
            return server.user_agents()

    def test_execute_suffix_overlay_merges_real_shared_state(self):
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                spi = _SuffixStateGatewaySPI()
                self._run_loopback(spi, run_async=run_async)
                self.assertEqual([None, 'persisted'], spi.seen)

    def test_execute_disabled_insights_preserve_caller_official_segment(self):
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                spi = _FinalAuthorityRegressionSPI('unused.invalid')
                user_agents = self._run_loopback(spi, run_async=run_async, disabled=True)
                self.assertEqual(1, len(user_agents))
                self.assertIn('acua/1.0.0 (ep=p;pv=custom)', user_agents[0])
                self.assertNotIn('acua/1.0.0 (ep=u;pv=custom)', user_agents[0])

    def test_execute_without_suffix_preserves_only_real_shared_state(self):
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                spi = _SharedStateGatewaySPI()
                self._run_loopback(spi, run_async=run_async)
                self.assertEqual([None, 'persisted'], spi.seen)

    def test_execute_configuration_failure_preserves_non_ua_diff_and_deletion(self):
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                client = Client(Config(endpoint='configured.invalid', protocol='HTTP'))
                if client._attribute_map is None:
                    client._attribute_map = spi_models.AttributeMap()
                client._attribute_map.key = {
                    'x-delete': 'before', 'x-state': 'before', 'endpointSource': 'l'
                }
                client._spi = _FailingStateGatewaySPI()
                with self.assertRaises(Exception) as caught:
                    if run_async:
                        asyncio.run(client.execute_async(
                            _default_signature_params('Anonymous'),
                            open_api_models.OpenApiRequest(), RuntimeOptions(autoretry=False, max_attempts=1)))
                    else:
                        client.execute(
                            _default_signature_params('Anonymous'),
                            open_api_models.OpenApiRequest(), RuntimeOptions(autoretry=False, max_attempts=1))
                self.assertIn('configuration boom', str(caught.exception))
                self.assertEqual('changed', client._attribute_map.key['x-state'])
                self.assertNotIn('x-delete', client._attribute_map.key)
                self.assertEqual('l', client._attribute_map.key['endpointSource'])

    def test_execute_empty_spi_key_does_not_block_sync_or_async_requests(self):
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                spi = _EmptyKeyGatewaySPI('unused.invalid')
                user_agents = self._run_loopback(spi, run_async=run_async)
                self.assertEqual(1, len(user_agents))
                self.assertIn(';ep=p;', user_agents[0])

    def _run(self, credential, auth_type='AK', run_async=False, spi=None,
             user_agent='', headers=None, endpoint='example.com', product_id=None,
             endpoint_source=None):
        import alibabacloud_tea_openapi.client as client_module
        spi = spi or _RecordingGatewaySPI()
        captured = {}

        def fake_do_action(request, runtime):
            captured['user_agent'] = request.headers.get('user-agent')
            return _RecordedResponse()

        client = Client(Config(endpoint=endpoint, protocol='HTTP',
                               credential=credential, user_agent=user_agent))
        client._product_id = product_id
        if endpoint_source is not None:
            client._attribute_map.key['endpointSource'] = endpoint_source
        client._spi = spi
        params = _default_signature_params(auth_type)
        async def fake_async_do_action(request, runtime):
            return fake_do_action(request, runtime)

        with unittest.mock.patch.object(client_module.DaraCore, 'do_action', side_effect=fake_do_action),                 unittest.mock.patch.object(client_module.DaraCore, 'async_do_action', side_effect=fake_async_do_action):
            if run_async:
                asyncio.run(client.execute_async(
                    params, open_api_models.OpenApiRequest(headers=headers), RuntimeOptions()))
            else:
                client.execute(params, open_api_models.OpenApiRequest(headers=headers), RuntimeOptions())
        return captured['user_agent'], spi.signed_models

    def test_generated_config_ipv4_field_compatibility(self):
        config = Config(endpoint='example.com', protocol='HTTP')
        del config.ipv4_only
        config.ipv_4only = True
        client = Client(config)
        self.assertTrue(client._ipv4_only)

    def test_execute_reports_signing_snapshot(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        user_agent, signed = self._run(credential)
        self.assertIn('ac=n;', user_agent)
        self.assertIn('cp=e,w,t;', user_agent + ';')
        self.assertEqual(1, credential.acquisitions)
        self.assertEqual(1, len(signed))

    def test_execute_legacy_degrades_to_type(self):
        credential = LegacyCredential('sts', 'ram_role_arn/env')
        user_agent, _ = self._run(credential)
        self.assertIn('cp=u,t;', user_agent + ';')
        self.assertEqual(1, credential.acquisitions)

    def test_execute_anonymous_acquires_nothing(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        user_agent, signed = self._run(credential, auth_type='Anonymous')
        self.assertIn('cp=n;', user_agent + ';')
        self.assertEqual(0, credential.acquisitions)
        self.assertEqual([], signed)

    def test_execute_async_reports_snapshot(self):
        credential = SnapshotCredential('sts', 'oidc_role_arn', 'e,o,w,t')
        user_agent, signed = self._run(credential, run_async=True)
        self.assertIn('ac=y;', user_agent)
        self.assertIn('cp=e,o,w,t;', user_agent + ';')
        self.assertEqual(1, credential.acquisitions)
        self.assertEqual(1, len(signed))

    def test_execute_spi_changed_endpoint_without_source_is_unknown(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        spi = _EndpointChangingGatewaySPI('spi.example.com')
        user_agent, _ = self._run(credential, spi=spi)
        self.assertIn('acua/1.0.0', user_agent)
        self.assertIn(';ep=u;', user_agent)
        self.assertIn(';pv=n;', user_agent)

    def test_execute_product_id_only_local_endpoint_is_local(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                spi = _EndpointChangingGatewaySPI('spi.example.com')
                user_agent, _ = self._run(
                    credential, run_async=run_async, spi=spi, endpoint=None, product_id='test')
                self.assertIn(';ep=l;', user_agent)

    def test_execute_explicit_provided_source_with_final_authority_is_preserved(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                spi = _EndpointChangingGatewaySPI('spi.example.com', 'p')
                user_agent, _ = self._run(credential, run_async=run_async, spi=spi)
                self.assertIn(';ep=p;', user_agent)

    def test_execute_configuration_host_mismatch_is_unknown(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                user_agent, _ = self._run(
                    credential, run_async=run_async, spi=_ConfigurationHostGatewaySPI())
                self.assertIn(';ep=u;', user_agent)

    def test_execute_final_authority_equivalence_and_empty_configuration(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        for run_async in (False, True):
            with self.subTest(run_async=run_async, case='equivalent'):
                spi = _FinalAuthorityRegressionSPI(
                    'localhost:80', 'LOCALHOST:80', 'p')
                user_agent, _ = self._run(credential, run_async=run_async, spi=spi)
                self.assertIn(';ep=p;', user_agent)
            with self.subTest(run_async=run_async, case='empty'):
                spi = _FinalAuthorityRegressionSPI('localhost:80', None)
                user_agent, _ = self._run(
                    credential, run_async=run_async, spi=spi, endpoint=None,
                    endpoint_source='l')
                self.assertIn(';ep=u;', user_agent)

    def test_execute_preserves_gateway_user_agent_ownership(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        gateway_user_agent = 'gateway-config acua/1.0.0 (ep=p;pv=n)'
        for run_async in (False, True):
            with self.subTest(run_async=run_async, case='configuration'):
                spi = _FinalAuthorityRegressionSPI(
                    'localhost:80', configuration_user_agent=gateway_user_agent)
                user_agent, _ = self._run(credential, run_async=run_async, spi=spi)
                self.assertEqual(gateway_user_agent, user_agent)
            with self.subTest(run_async=run_async, case='case-variant'):
                spi = _FinalAuthorityRegressionSPI(
                    'localhost:80', mixed_case_user_agent=gateway_user_agent)
                self._run(credential, run_async=run_async, spi=spi,
                          endpoint_source='p')
                self.assertEqual(gateway_user_agent, spi.response_gateway_user_agent)

    def test_execute_async_spi_source_and_custom_ua_are_not_duplicated(self):
        credential = SnapshotCredential('sts', 'oidc_role_arn', 'e,o,w,t')
        spi = _EndpointChangingGatewaySPI('spi.example.com', 's')
        user_agent, _ = self._run(
            credential, run_async=True, spi=spi, user_agent='configured',
            headers={'User-Agent': 'request-caller'})
        self.assertIn(';ac=y;', user_agent)
        self.assertIn(';ep=s;', user_agent)
        self.assertIn(';pv=n;', user_agent)
        self.assertEqual(1, user_agent.count('acua/1.0.0'))
        self.assertEqual(1, user_agent.count('acuc/0.1'))
        self.assertIn('acuc/0.1 (request-caller)', user_agent)

    def test_execute_supports_legacy_gateway_accessors(self):
        credential = SnapshotCredential('sts', 'ram_role_arn/env', 'e,w,t')
        spi = _LegacyAccessorGatewaySPI()
        user_agent, signed = self._run(credential, spi=spi)
        self.assertIn('cp=e,w,t;', user_agent + ';')
        self.assertEqual([('sts', 'ak', 'sk', 'token', None)], spi.accessors)
        self.assertEqual(1, credential.acquisitions)

    def test_execute_async_supports_legacy_gateway_accessors(self):
        credential = SnapshotCredential('sts', 'oidc_role_arn', 'e,o,w,t')
        spi = _LegacyAccessorGatewaySPI()
        user_agent, signed = self._run(credential, run_async=True, spi=spi)
        self.assertIn('cp=e,o,w,t;', user_agent + ';')
        self.assertEqual([('sts', 'ak', 'sk', 'token', None)], spi.accessors)
        self.assertEqual(1, credential.acquisitions)

    def test_execute_request_override_survives_noop_spi_and_next_request(self):
        for run_async in (False, True):
            with self.subTest(run_async=run_async), RecordingServer() as server:
                client = Client(Config(endpoint='original.invalid', protocol='HTTP'))
                client._attribute_map.key['endpointSource'] = 'l'
                client._attribute_map.key['productVersion'] = '1.2.3'
                client._spi = _FixedHostGatewaySPI(server.endpoint)
                params = _default_signature_params('Anonymous')
                override = open_api_models.OpenApiRequest(
                    endpoint_override=server.endpoint)
                if run_async:
                    asyncio.run(client.execute_async(params, override, RuntimeOptions()))
                    asyncio.run(client.execute_async(
                        params, open_api_models.OpenApiRequest(), RuntimeOptions()))
                else:
                    client.execute(params, override, RuntimeOptions())
                    client.execute(
                        params, open_api_models.OpenApiRequest(), RuntimeOptions())
                agents = server.user_agents()
                self.assertEqual(2, len(agents))
                self.assertIn(';ep=p;', agents[0])
                self.assertIn(';ep=u;', agents[1])
                for agent in agents:
                    self.assertIn(';pv=1.2.3;', agent)
                    self.assertIn(';cp=n;', agent)
                self.assertEqual('l', client._attribute_map.key['endpointSource'])

    def test_execute_configuration_request_replacement_gets_final_anonymous_ua(self):
        for run_async in (False, True):
            for replacement in ('headers', 'request'):
                with self.subTest(run_async=run_async, replacement=replacement), RecordingServer() as server:
                    client = Client(Config(endpoint=server.endpoint, protocol='HTTP'))
                    client._spi = _FixedHostGatewaySPI(server.endpoint, replacement)
                    params = _default_signature_params('Anonymous')
                    request = open_api_models.OpenApiRequest()
                    if run_async:
                        asyncio.run(client.execute_async(params, request, RuntimeOptions()))
                    else:
                        client.execute(params, request, RuntimeOptions())
                    self.assertEqual(1, len(server.requests))
                    wire = server.user_agents()[0] or ''
                    self.assertIn('acua/1.0.0', wire)
                    self.assertIn(';cp=n;', wire)
                    self.assertIn(';ep=p;', wire)
                    self.assertIn(';pv=n;', wire)
                    self.assertEqual(
                        replacement, server.requests[0].get('x-spi-replacement'))


if __name__ == '__main__':
    unittest.main()
