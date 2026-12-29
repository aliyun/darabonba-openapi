# -*- coding: utf-8 -*-
"""Async retry backoff must await instead of blocking the event loop.

Every async entry-point of the client retries through the same generated
backoff block. A blocking sleep there freezes the whole event loop for the
retry delay, so these tests drive a throttled-then-successful call through
each entry-point, check the loop keeps running and stays cancellable, and
check the backoff goes through DaraCore.sleep_async. Synchronous
entry-points must keep the blocking DaraCore.sleep.
"""
import asyncio
import contextlib
import re
import time
import unittest
from unittest import mock

import httpretty
from aioresponses import aioresponses

from darabonba.core import DaraCore
from darabonba.policy.retry import RetryCondition, RetryOptions
from darabonba.runtime import RuntimeOptions

from alibabacloud_gateway_pop.client import Client as PopClient
from alibabacloud_tea_openapi.client import Client
from alibabacloud_tea_openapi.models import Config, OpenApiRequest, Params

ENDPOINT = 'test.aliyuncs.com'
ROOT_URL = 'http://test.aliyuncs.com/'
SSE_URL = 'http://test.aliyuncs.com/sse'
JSON_ERROR = '{"Code": "ServiceUnavailable", "Message": "retry later"}'

SSE_BODY = ''.join([
    'id: sse-test\n',
    'event: flow\n',
    'data: {"count": 0}\n\n',
    'id: sse-test\n',
    'event: flow\n',
    'data: {"count": 1}\n\n',
])


def retry_options(max_attempts=2):
    return RetryOptions(
        retryable=True,
        max_attempts=max_attempts,
        retry_condition=[RetryCondition(
            max_attempts=max_attempts,
            error_code=['ServiceUnavailable'],
            max_delay=60000,
        )],
    )


def throttled_response(delay='350'):
    return httpretty.Response(
        body=JSON_ERROR,
        status=503,
        adding_headers={'Content-Type': 'application/json', 'x-acs-retry-after': delay})


def ok_response():
    return httpretty.Response(
        body='{"ok": true}', status=200, adding_headers={'Content-Type': 'application/json'})


def register_throttled(method, url, ok):
    httpretty.register_uri(method, url, responses=[throttled_response(), ok])


def register_async_throttled(m):
    url = re.compile(r'http://test\.aliyuncs\.com/.*')
    m.post(url, body=JSON_ERROR, status=503, headers={
        'Content-Type': 'application/json', 'x-acs-retry-after': '350'})
    m.post(url, body='{"ok": true}', status=200, headers={'Content-Type': 'application/json'})


def async_request_count(m):
    return sum(len(calls) for calls in m.requests.values())


def build_client(**kwargs):
    config = Config(
        endpoint=ENDPOINT,
        protocol='HTTP',
        retry_options=retry_options(),
    )
    for key, value in kwargs.items():
        setattr(config, key, value)
    return Client(config)


def build_request():
    return OpenApiRequest(query={})


def build_params(pathname='/', method='POST', style='ROA', req_body_type='json'):
    return Params(
        action='TestAPI', version='2022-06-01', protocol='HTTP',
        pathname=pathname, method=method, auth_type='Anonymous',
        style=style, req_body_type=req_body_type, body_type='json')


@contextlib.contextmanager
def record_backoff_sleep():
    """Record which backoff helper the client reaches, keeping real timing."""
    blocking, yielding = [], []
    real_sleep = DaraCore.sleep
    real_sleep_async = DaraCore.sleep_async

    def blocking_spy(ms):
        blocking.append(ms)
        real_sleep(ms)

    async def yielding_spy(ms):
        yielding.append(ms)
        await real_sleep_async(ms)

    with mock.patch.object(DaraCore, 'sleep', new=blocking_spy), \
            mock.patch.object(DaraCore, 'sleep_async', new=yielding_spy):
        yield blocking, yielding


class AsyncRetryBackoffTests(unittest.TestCase):
    def setUp(self):
        self.loop = asyncio.new_event_loop()
        self.addCleanup(self.loop.close)
        self.runtime = RuntimeOptions()

    def run_async(self, coro):
        return self.loop.run_until_complete(coro)

    @aioresponses()
    def test_generated_async_paths_retry_without_blocking(self, m):
        entries = [
            ('do_rpcrequest_async', lambda client, request: client.do_rpcrequest_async(
                'TestAPI', '2022-06-01', 'HTTP', 'POST', 'Anonymous', 'string', request, self.runtime)),
            ('do_roarequest_async', lambda client, request: client.do_roarequest_async(
                'TestAPI', '2022-06-01', 'HTTP', 'POST', 'Anonymous', '/', 'json', request, self.runtime)),
            ('do_roarequest_with_form_async', lambda client, request: client.do_roarequest_with_form_async(
                'TestAPI', '2022-06-01', 'HTTP', 'POST', 'Anonymous', '/', 'json', request, self.runtime)),
            ('do_request_async', lambda client, request: client.do_request_async(
                build_params(), request, self.runtime)),
            ('call_api_async', lambda client, request: client.call_api_async(
                build_params(), request, self.runtime)),
        ]
        for name, call in entries:
            with self.subTest(entry=name):
                m.clear()
                m.requests.clear()
                register_async_throttled(m)
                gaps = []

                async def probe():
                    stop = asyncio.Event()
                    heartbeat = asyncio.ensure_future(self._heartbeat(stop, gaps))
                    try:
                        response = await call(build_client(), build_request())
                    finally:
                        stop.set()
                        await heartbeat
                    return response

                with record_backoff_sleep() as (blocking, yielding):
                    response = self.run_async(probe())
                self.assertEqual(200, response['statusCode'])
                self.assertEqual(2, async_request_count(m))
                self.assertEqual([350], yielding, 'async backoff must await sleep_async')
                self.assertEqual([], blocking, 'async backoff must not block the event loop')
                self.assertLess(max(gaps), 200, 'backoff blocked the event loop: %s' % gaps)

    @aioresponses()
    def test_execute_async_retry_without_blocking(self, m):
        register_async_throttled(m)
        client = build_client(access_key_id='ak', access_key_secret='secret', signature_version='v4')
        client._product_id = 'test'
        client.set_gateway_client(PopClient())
        gaps = []

        async def probe():
            stop = asyncio.Event()
            heartbeat = asyncio.ensure_future(self._heartbeat(stop, gaps))
            try:
                response = await client.execute_async(build_params(), build_request(), self.runtime)
            finally:
                stop.set()
                await heartbeat
            return response

        with record_backoff_sleep() as (blocking, yielding):
            response = self.run_async(probe())
        self.assertEqual(200, response['statusCode'])
        self.assertEqual(2, async_request_count(m))
        self.assertEqual(len(yielding), 1, 'async backoff must await sleep_async')
        self.assertEqual([], blocking, 'async backoff must not block the event loop')
        self.assertLess(max(gaps), 200, 'backoff blocked the event loop: %s' % gaps)

    @aioresponses()
    def test_sse_async_retry_without_blocking(self, m):
        m.get(SSE_URL, body=JSON_ERROR, status=503, headers={
            'Content-Type': 'application/json', 'x-acs-retry-after': '350'})
        m.get(SSE_URL, body=SSE_BODY, status=200, headers={'Content-Type': 'text/event-stream'})
        client = build_client()
        params = build_params(pathname='/sse', method='GET', req_body_type='formData')

        async def probe():
            events = []
            async for item in client.call_sseapi_async(params, build_request(), self.runtime):
                events.append(item.event)
            return events

        with record_backoff_sleep() as (blocking, yielding):
            events = self.run_async(probe())
        self.assertEqual(2, len(events))
        self.assertEqual(2, async_request_count(m))
        self.assertEqual('{"count": 0}', events[0].data)
        self.assertEqual(len(yielding), 1, 'async backoff must await sleep_async')
        self.assertEqual([], blocking, 'async backoff must not block the event loop')

    @aioresponses()
    def test_async_retry_backoff_is_cancellable(self, m):
        register_async_throttled(m)
        client = build_client()

        async def probe():
            started_at = time.monotonic()
            task = asyncio.ensure_future(client.call_api_async(build_params(), build_request(), self.runtime))
            await asyncio.sleep(0.12)  # inside the 350ms backoff window
            task.cancel()
            with self.assertRaises(asyncio.CancelledError):
                await task
            return round((time.monotonic() - started_at) * 1000)

        total_ms = self.run_async(probe())
        self.assertLess(total_ms, 220, 'cancellation waited for the backoff: %sms' % total_ms)
        self.assertEqual(1, async_request_count(m))

    @httpretty.activate
    def test_sync_retry_backoff_still_blocks(self):
        register_throttled(httpretty.POST, ROOT_URL, ok_response())
        client = build_client()

        started_at = time.monotonic()
        with record_backoff_sleep() as (blocking, yielding):
            response = client.call_api(build_params(), build_request(), self.runtime)
        elapsed_ms = round((time.monotonic() - started_at) * 1000)
        self.assertEqual(200, response['statusCode'])
        self.assertEqual(2, len(httpretty.latest_requests()))
        self.assertEqual([350], blocking, 'sync backoff must keep the blocking sleep')
        self.assertEqual([], yielding, 'sync backoff must stay synchronous')
        self.assertGreaterEqual(elapsed_ms, 300, 'sync backoff must block the caller: %sms' % elapsed_ms)

    @staticmethod
    async def _heartbeat(stop, gaps):
        last = time.monotonic()
        while not stop.is_set():
            await asyncio.sleep(0.02)
            now = time.monotonic()
            gaps.append(round((now - last) * 1000))
            last = now


if __name__ == '__main__':
    unittest.main()
