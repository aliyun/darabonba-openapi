import asyncio
import unittest
from unittest import mock

from alibabacloud_tea_openapi import models as open_api_models
from alibabacloud_tea_openapi import client as client_module
from alibabacloud_tea_openapi.client import Client
from alibabacloud_tea_openapi.internal.useragent import Client as UserAgentClient
from alibabacloud_tea_openapi.utils_models import Config
from darabonba.runtime import RuntimeOptions
from alibabacloud_gateway_spi import models as spi_models


class FailingConfigurationSpi:
    def modify_configuration(self, context, attribute_map):
        raise ValueError('configuration failed')

    async def modify_configuration_async(self, context, attribute_map):
        raise ValueError('configuration failed')


class FailingRequestSpi:
    def modify_configuration(self, context, attribute_map):
        pass

    async def modify_configuration_async(self, context, attribute_map):
        pass

    @staticmethod
    def _fail(context, attribute_map):
        attribute_map.key['x'] = 'changed'
        attribute_map.attributes = {'x': 'changed'}
        raise ValueError('request failed')

    def modify_request(self, context, attribute_map):
        self._fail(context, attribute_map)

    async def modify_request_async(self, context, attribute_map):
        self._fail(context, attribute_map)


class InterleavingSpi:
    def __init__(self, fail_response=False):
        self.fail_response = fail_response

    def modify_configuration(self, context, attribute_map):
        pass

    async def modify_configuration_async(self, context, attribute_map):
        pass

    @staticmethod
    def _write(context, attribute_map):
        marker = context.request.headers['x-merge-case']
        attribute_map.key['x'] = marker.upper()
        attribute_map.attributes = {'x': marker.upper()}
        context.request.headers['host'] = context.configuration.endpoint
        context.request.headers['user-agent'] = context.request.user_agent

    def modify_request(self, context, attribute_map):
        self._write(context, attribute_map)

    async def modify_request_async(self, context, attribute_map):
        self._write(context, attribute_map)

    def modify_response(self, context, attribute_map):
        pass

    async def modify_response_async(self, context, attribute_map):
        if self.fail_response and context.request.headers['x-merge-case'] == 'a':
            raise ValueError('response failed')


class PropertyUserAgentSpi:
    def __init__(self):
        self.seen = []

    def _set_property(self, context):
        context.request.headers = {}
        context.request.user_agent = 'gateway-property'

    def modify_configuration(self, context, attribute_map):
        self._set_property(context)

    async def modify_configuration_async(self, context, attribute_map):
        self._set_property(context)

    def _write(self, context):
        self.seen.append(context.request.user_agent)
        context.request.headers['user-agent'] = context.request.user_agent
        context.request.headers['host'] = context.configuration.endpoint

    def modify_request(self, context, attribute_map):
        self._write(context)

    async def modify_request_async(self, context, attribute_map):
        self._write(context)

    def modify_response(self, context, attribute_map):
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


class UserAgentEndpointSourceTest(unittest.TestCase):
    def test_updates_only_the_official_endpoint_field(self):
        headers = {
            'User-Agent': 'caller acua/1.0.0 (ep=p;pv=1.2.3)',
            'x-unrelated': 'unchanged',
            'x-empty': None,
        }
        UserAgentClient.apply_user_agent_endpoint_source(headers, 'l')
        self.assertEqual('caller acua/1.0.0 (ep=l;pv=1.2.3)', headers['User-Agent'])
        self.assertEqual('unchanged', headers['x-unrelated'])
        UserAgentClient.apply_user_agent_endpoint_source(headers, 'invalid')
        self.assertEqual('caller acua/1.0.0 (ep=l;pv=1.2.3)', headers['User-Agent'])
        UserAgentClient.apply_user_agent_endpoint_source(None, 'u')

    def test_recognizes_local_endpoint_rules(self):
        client = Client(Config())
        client._endpoint_rule = 'central'
        self.assertEqual('l', client_module._user_agent_metadata(client, None)[0])
        self.assertIsNone(client_module._request_header(None, 'host'))
        client_module._apply_user_agent_endpoint_source(None, None, 'u')

    def test_internal_map_helpers_preserve_non_ua_changes_and_null_containers(self):
        empty = spi_models.AttributeMap()
        copied = UserAgentClient.copy_attribute_map(empty)
        self.assertIsNone(copied.key)
        self.assertIsNone(copied.attributes)
        source = spi_models.AttributeMap(
            key={'endpointSource': 'l', 'x-state': 'before', 'x-delete': 'before'},
            attributes={'x-delete': 'before'})
        before = UserAgentClient.copy_attribute_map(source)
        request = UserAgentClient.copy_attribute_map(source)
        request.key['x-state'] = 'after'
        request.key['endpointSource'] = 's'
        del request.key['x-delete']
        request.attributes['x-added'] = 'after'
        del request.attributes['x-delete']
        UserAgentClient.merge_attribute_map(source, before, request)
        self.assertEqual('after', source.key['x-state'])
        self.assertNotIn('x-delete', source.key)
        self.assertEqual('l', source.key['endpointSource'])
        self.assertEqual({'x-added': 'after'}, source.attributes)

    def test_merge_preserves_only_non_ua_spi_changes(self):
        source = spi_models.AttributeMap(key={
            'endpointSource': 'l', 'x-state': 'before', 'x-delete': 'before'})
        before = client_module._copy_attribute_map(source)
        request = client_module._copy_attribute_map(source)
        request.key['x-state'] = 'after'
        request.key['endpointSource'] = 's'
        del request.key['x-delete']
        client_module._merge_attribute_map(source, before, request)
        self.assertEqual('after', source.key['x-state'])
        self.assertNotIn('x-delete', source.key)
        self.assertEqual('l', source.key['endpointSource'])
        self.assertIsNone(source.attributes)

    def test_merge_does_not_restore_untouched_concurrent_values(self):
        source = spi_models.AttributeMap(
            key={'endpointSource': 'l', 'x': 'old'},
            attributes={'x': 'old'})
        before_a = client_module._copy_attribute_map(source)
        request_a = client_module._copy_attribute_map(source)
        before_b = client_module._copy_attribute_map(source)
        request_b = client_module._copy_attribute_map(source)
        request_b.key['x'] = 'new'
        request_b.attributes['x'] = 'new'
        client_module._merge_attribute_map(source, before_b, request_b)
        client_module._merge_attribute_map(source, before_a, request_a)
        self.assertEqual('new', source.key['x'])
        self.assertEqual('new', source.attributes['x'])
        self.assertEqual('l', source.key['endpointSource'])

    def test_interleaved_response_merge_does_not_replay_request_changes(self):
        for fail_response in (False, True):
            with self.subTest(fail_response=fail_response):
                asyncio.run(self._run_interleaved_merge(fail_response))

    async def _run_interleaved_merge(self, fail_response):
        import alibabacloud_tea_openapi.client as client_module

        client = Client(Config(endpoint='configured.invalid', protocol='HTTP'))
        client._attribute_map.key = {'endpointSource': 'l', 'x': 'old'}
        client._attribute_map.attributes = {'x': 'old'}
        client._spi = InterleavingSpi(fail_response)
        a_started = asyncio.Event()
        release_a = asyncio.Event()

        async def fake_async_do_action(request, runtime):
            if request.headers['x-merge-case'] == 'a':
                a_started.set()
                await release_a.wait()
            return RecordedResponse()

        request_a = open_api_models.OpenApiRequest(headers={'x-merge-case': 'a'})
        request_b = open_api_models.OpenApiRequest(headers={'x-merge-case': 'b'})
        runtime = RuntimeOptions(autoretry=False, max_attempts=1)
        with mock.patch.object(client_module.DaraCore, 'async_do_action', side_effect=fake_async_do_action):
            pending_a = asyncio.ensure_future(client.execute_async(request_params(), request_a, runtime))
            await a_started.wait()
            await client.execute_async(request_params(), request_b, runtime)
            self.assertEqual('B', client._attribute_map.key['x'])
            release_a.set()
            if fail_response:
                with self.assertRaises(Exception):
                    await pending_a
            else:
                await pending_a
        self.assertEqual('B', client._attribute_map.key['x'])
        self.assertEqual('B', client._attribute_map.attributes['x'])
        self.assertEqual('l', client._attribute_map.key['endpointSource'])

    def test_property_only_gateway_user_agent_is_preserved(self):
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                client = Client(Config(endpoint='configured.invalid', protocol='HTTP'))
                gateway = PropertyUserAgentSpi()
                client._spi = gateway
                sent = []

                def fake_do_action(request, runtime):
                    sent.append(request.headers.get('user-agent'))
                    return RecordedResponse()

                async def fake_async_do_action(request, runtime):
                    sent.append(request.headers.get('user-agent'))
                    return RecordedResponse()

                runtime = RuntimeOptions(autoretry=False, max_attempts=1)
                with mock.patch.object(client_module.DaraCore, 'do_action', side_effect=fake_do_action), \
                        mock.patch.object(client_module.DaraCore, 'async_do_action', side_effect=fake_async_do_action):
                    if run_async:
                        asyncio.run(client.execute_async(
                            request_params(), open_api_models.OpenApiRequest(), runtime))
                    else:
                        client.execute(request_params(), open_api_models.OpenApiRequest(), runtime)
                self.assertEqual(['gateway-property'], gateway.seen)
                self.assertEqual(['gateway-property'], sent)

    def test_request_failure_preserves_non_ua_changes(self):
        for run_async in (False, True):
            with self.subTest(run_async=run_async):
                client = Client(Config(endpoint='configured.invalid', protocol='HTTP'))
                client._attribute_map.key = {'endpointSource': 'l', 'x': 'old'}
                client._attribute_map.attributes = {'x': 'old'}
                client._spi = FailingRequestSpi()
                runtime = RuntimeOptions(autoretry=False, max_attempts=1)
                with self.assertRaises(Exception):
                    if run_async:
                        asyncio.run(client.execute_async(
                            request_params(), open_api_models.OpenApiRequest(), runtime))
                    else:
                        client.execute(request_params(), open_api_models.OpenApiRequest(), runtime)
                self.assertEqual('changed', client._attribute_map.key['x'])
                self.assertEqual('changed', client._attribute_map.attributes['x'])
                self.assertEqual('l', client._attribute_map.key['endpointSource'])

    def test_configuration_failure_restores_shared_source(self):
        for run_async in (False, True):
            for null_map in (False, True):
                client = Client(Config(endpoint='configured.invalid', protocol='HTTP'))
                client._attribute_map.key = None if null_map else {'endpointSource': 'l'}
                client._spi = FailingConfigurationSpi()
                runtime = RuntimeOptions(autoretry=False, max_attempts=1)
                with self.assertRaises(Exception):
                    if run_async:
                        asyncio.run(client.execute_async(
                            request_params(), open_api_models.OpenApiRequest(), runtime))
                    else:
                        client.execute(request_params(), open_api_models.OpenApiRequest(), runtime)
                if null_map:
                    self.assertNotIn('endpointSource', client._attribute_map.key)
                else:
                    self.assertEqual('l', client._attribute_map.key['endpointSource'])


if __name__ == '__main__':
    unittest.main()
