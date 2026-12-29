import asyncio
import unittest
from unittest import mock

from alibabacloud_tea_openapi import models as open_api_models
from alibabacloud_tea_openapi.client import Client
from alibabacloud_tea_openapi.utils_models import Config
from darabonba.runtime import RuntimeOptions
from alibabacloud_gateway_spi import models as spi_models


class InterleavedSourceSpi:
    def __init__(self):
        self.a_written = asyncio.Event()
        self.b_written = asyncio.Event()
        self.a_seen = asyncio.Event()
        self.seen = {}

    async def modify_configuration_async(self, context, attribute_map):
        marker = context.request.headers['x-request']
        if marker == 'a':
            attribute_map.key['endpointSource'] = 's'
            attribute_map.key['x-state'] = 'A'
            self.a_written.set()
            await self.b_written.wait()
            self.seen[marker] = attribute_map.key.get('endpointSource')
            self.a_seen.set()
        else:
            await self.a_written.wait()
            attribute_map.key['endpointSource'] = 'l'
            attribute_map.key['x-state'] = 'B'
            self.b_written.set()
            await self.a_seen.wait()
            self.seen[marker] = attribute_map.key.get('endpointSource')

    async def modify_request_async(self, context, attribute_map):
        pass

    async def modify_response_async(self, context, attribute_map):
        pass


class NoSourceSpi:
    async def modify_configuration_async(self, context, attribute_map):
        attribute_map.key['endpointSource'] = 's'
        attribute_map.key['x-state'] = 'persisted'

    async def modify_request_async(self, context, attribute_map):
        pass

    async def modify_response_async(self, context, attribute_map):
        pass


class RecordedResponse:
    status_code = 200
    headers = {}
    body = b'{}'


def request_params():
    return open_api_models.Params(
        action='TestAPI', version='2022-06-01', protocol='HTTP', pathname='/',
        method='POST', auth_type='Anonymous', style='RPC',
        req_body_type='json', body_type='json')


class SharedDslConcurrentSourceTest(unittest.TestCase):
    def test_interleaved_requests_keep_private_sources_and_merge_non_ua_state(self):
        asyncio.run(self._run_interleaved())

    async def _run_interleaved(self):
        import alibabacloud_tea_openapi.client as client_module

        client = Client(Config(endpoint='configured.invalid', protocol='HTTP'))
        client._attribute_map = spi_models.AttributeMap(key={'endpointSource': 'p', 'x-state': 'old'})
        spi = InterleavedSourceSpi()
        client._spi = spi

        async def fake_async_do_action(request, runtime):
            return RecordedResponse()

        runtime = RuntimeOptions(autoretry=False, max_attempts=1)
        with mock.patch.object(client_module.DaraCore, 'async_do_action', side_effect=fake_async_do_action):
            await asyncio.gather(
                client.execute_async(request_params(), open_api_models.OpenApiRequest(headers={'x-request': 'a'}), runtime),
                client.execute_async(request_params(), open_api_models.OpenApiRequest(headers={'x-request': 'b'}), runtime),
            )
        self.assertEqual({'a': 's', 'b': 'l'}, spi.seen)
        self.assertEqual('p', client._attribute_map.key['endpointSource'])
        self.assertEqual('B', client._attribute_map.key['x-state'])

    def test_missing_shared_source_is_not_replaced_with_empty_string(self):
        asyncio.run(self._run_missing_source())

    async def _run_missing_source(self):
        import alibabacloud_tea_openapi.client as client_module

        client = Client(Config(endpoint='configured.invalid', protocol='HTTP'))
        client._attribute_map = spi_models.AttributeMap(key={'x-state': 'old'})
        client._spi = NoSourceSpi()

        async def fake_async_do_action(request, runtime):
            return RecordedResponse()

        with mock.patch.object(client_module.DaraCore, 'async_do_action', side_effect=fake_async_do_action):
            await client.execute_async(
                request_params(), open_api_models.OpenApiRequest(headers={'x-request': 'single'}),
                RuntimeOptions(autoretry=False, max_attempts=1))
        self.assertNotIn('endpointSource', client._attribute_map.key)
        self.assertEqual('persisted', client._attribute_map.key['x-state'])
