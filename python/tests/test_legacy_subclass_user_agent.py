import asyncio
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from alibabacloud_tea_openapi import __version__
from alibabacloud_tea_openapi import models as open_api_models
from alibabacloud_tea_openapi.client import Client
from alibabacloud_tea_openapi.utils_models import Config
from darabonba.runtime import RuntimeOptions


class LegacyMetadataClient(Client):
    def __init__(self, config):
        super().__init__(config)
        self.legacy_calls = 0

    def _user_agent_metadata(self):
        self.legacy_calls += 1
        return 'legacy-metadata'


class LegacyApplyClient(Client):
    def __init__(self, config):
        super().__init__(config)
        self.legacy_calls = 0

    def _apply_user_agent_for_request(self):
        self.legacy_calls += 1
        return 'legacy-apply'


class CountingCredential:
    def __init__(self):
        self.calls = 0

    def get_credential(self):
        self.calls += 1
        raise AssertionError('anonymous request must not read credentials')

    async def get_credential_async(self):
        self.calls += 1
        raise AssertionError('anonymous request must not read credentials')


class Handler(BaseHTTPRequestHandler):
    requests = []

    def do_POST(self):
        Handler.requests.append({
            'method': self.command,
            'path': self.path,
            'user_agent': self.headers.get('user-agent'),
        })
        self.send_response(200)
        self.send_header('content-type', 'application/json')
        self.end_headers()
        self.wfile.write(b'{}')

    def log_message(self, format, *args):
        pass


class LegacyClientSubclassUserAgentTest(unittest.TestCase):
    def setUp(self):
        Handler.requests = []
        self.server = ThreadingHTTPServer(('127.0.0.1', 0), Handler)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.endpoint = '127.0.0.1:%s' % self.server.server_port

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join()

    def verify_public_request(self, client_type, asynchronous, legacy_method=None):
        Handler.requests = []
        credential = CountingCredential()
        client = client_type(Config(
            protocol='HTTP', endpoint=self.endpoint, user_agent='', credential=credential))
        request = open_api_models.OpenApiRequest(headers={}, query={}, body={})
        args = (
            'TestAPI', '2022-06-01', 'HTTP', 'POST', 'Anonymous', 'json', request,
            RuntimeOptions(autoretry=True, max_attempts=1, read_timeout=3000, connect_timeout=3000))

        async def invoke():
            if asynchronous:
                return await client.do_rpcrequest_async(*args)
            return client.do_rpcrequest(*args)

        asyncio.run(invoke())
        self.assertEqual(1, len(Handler.requests))
        wire_request = Handler.requests[0]
        self.assertEqual('POST', wire_request['method'])
        self.assertIn('Action=TestAPI', wire_request['path'])
        wire = wire_request['user_agent']
        expected_fields = (
            ('acua/1.0.0', 'ep=u', 'd=openapi-core@' + __version__) if legacy_method else
            ('acua/1.0.0', 'ep=p', 'pv=n', 'd=openapi-core@' + __version__))
        for expected in expected_fields:
            self.assertIn(expected, wire)
        if legacy_method:
            self.assertNotIn('pv=', wire)
        self.assertEqual(1, wire.count('acua/1.0.0'))
        self.assertEqual(0, credential.calls)

        if legacy_method:
            self.assertEqual(0, client.legacy_calls, 'SDK must not dispatch to the legacy helper')
            self.assertEqual(
                'legacy-' + ('metadata' if legacy_method == '_user_agent_metadata' else 'apply'),
                getattr(client, legacy_method)())
            self.assertEqual(1, client.legacy_calls, 'caller can still invoke the legacy helper directly')

    def test_ordinary_public_sync_and_async_requests(self):
        for asynchronous in (False, True):
            with self.subTest(asynchronous=asynchronous):
                self.verify_public_request(Client, asynchronous)

    def test_legacy_metadata_override_sync_and_async(self):
        for asynchronous in (False, True):
            with self.subTest(asynchronous=asynchronous):
                self.verify_public_request(LegacyMetadataClient, asynchronous, '_user_agent_metadata')

    def test_legacy_apply_override_sync_and_async(self):
        for asynchronous in (False, True):
            with self.subTest(asynchronous=asynchronous):
                self.verify_public_request(LegacyApplyClient, asynchronous, '_apply_user_agent_for_request')


if __name__ == '__main__':
    unittest.main()
