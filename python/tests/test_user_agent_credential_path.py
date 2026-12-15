"""Request-level tests for the User-Agent ``cp`` credential path field.

Each case sends one real HTTP request to a loopback mock server and asserts the
final outgoing User-Agent prefers the credential path carried by the signing
snapshot, never performs a second acquisition, and degrades to the credential
type for legacy providers without the optional getter.
"""
import asyncio
import threading
import unittest
import unittest.mock
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from alibabacloud_tea_openapi import models as open_api_models
from alibabacloud_tea_openapi.client import Client
from alibabacloud_tea_openapi.utils_models import Config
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


class TestSpiExecuteUserAgent(unittest.TestCase):
    """execute() hands the gateway a credential used for signing; the
    User-Agent copied to the wire must report that same snapshot and the
    gateway must not acquire a second time."""

    def _run(self, credential, auth_type='AK', run_async=False, spi=None):
        import alibabacloud_tea_openapi.client as client_module
        spi = spi or _RecordingGatewaySPI()
        captured = {}

        def fake_do_action(request, runtime):
            captured['user_agent'] = request.headers.get('user-agent')
            return _RecordedResponse()

        client = Client(Config(endpoint='example.com', protocol='HTTP',
                               credential=credential, user_agent=''))
        client._spi = spi
        params = _default_signature_params(auth_type)
        async def fake_async_do_action(request, runtime):
            return fake_do_action(request, runtime)

        with unittest.mock.patch.object(client_module.DaraCore, 'do_action', side_effect=fake_do_action),                 unittest.mock.patch.object(client_module.DaraCore, 'async_do_action', side_effect=fake_async_do_action):
            if run_async:
                asyncio.run(client.execute_async(params, open_api_models.OpenApiRequest(), RuntimeOptions()))
            else:
                client.execute(params, open_api_models.OpenApiRequest(), RuntimeOptions())
        return captured['user_agent'], spi.signed_models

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


if __name__ == '__main__':
    unittest.main()
