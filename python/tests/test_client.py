# -*- coding: utf-8 -*-
# This file is auto-generated, don't edit it. Thanks.
import unittest
import asyncio
import os
import re
import json
import httpretty
from alibabacloud_tea_openapi import __version__
from darabonba.exceptions import TeaException
from httpretty.core import HTTPrettyRequest
from aioresponses import aioresponses

from alibabacloud_gateway_pop.client import Client as PopClient
from alibabacloud_tea_openapi import models as open_api_models
from alibabacloud_credentials import models as credential_models
from alibabacloud_credentials.client import Client as CredentialClient
from alibabacloud_tea_openapi.client import Client as OpenApiClient
from darabonba.runtime import ExtendsParameters 
from darabonba.runtime import RuntimeOptions
from alibabacloud_tea_openapi.utils import Utils as UtilClient
from darabonba.core import DaraCore
from unittest import mock

CORE_VERSION_PATTERN = re.escape(__version__)


class TestClient(unittest.TestCase):

    def test_config(self):
        global_parameters = open_api_models.GlobalParameters(
            headers={
                'global-key': 'global-value'
            },
            queries={
                'global-query': 'global-value'
            }
        )
        config = open_api_models.Config(
            endpoint='config.endpoint',
            endpoint_type='regional',
            network='config.network',
            suffix='config.suffix',
            protocol='config.protocol',
            method='config.method',
            region_id='config.regionId',
            user_agent='config.userAgent',
            read_timeout=3000,
            connect_timeout=3000,
            http_proxy='config.httpProxy',
            https_proxy='config.httpsProxy',
            no_proxy='config.noProxy',
            socks_5proxy='config.socks5Proxy',
            socks_5net_work='config.socks5NetWork',
            max_idle_conns=128,
            signature_version='config.signatureVersion',
            signature_algorithm='config.signatureAlgorithm',
            global_parameters=global_parameters,
            key='config.key',
            cert='config.cert',
            ca='config.ca',
            disable_http_2=True,
            ipv4_only=True
        )
        cre_config = credential_models.Config(
            access_key_id='accessKeyId',
            access_key_secret='accessKeySecret',
            security_token='securityToken',
            type='sts'
        )
        credential = CredentialClient(cre_config)
        config.credential = credential
        client = OpenApiClient(config)
        self.assertEqual('accessKeyId', client.get_access_key_id())
        self.assertEqual('accessKeySecret', client.get_access_key_secret())
        self.assertEqual('securityToken', client.get_security_token())
        self.assertEqual('sts', client.get_type())

        cre_config = credential_models.Config(
            bearer_token='token',
            type='bearer'
        )
        credential = CredentialClient(cre_config)
        config.credential = credential
        client = OpenApiClient(config)
        self.assertIsNone(client.get_access_key_id())
        self.assertIsNone(client.get_access_key_secret())
        self.assertIsNone(client.get_security_token())
        self.assertEqual('token', client.get_bearer_token())
        self.assertEqual('bearer', client.get_type())

        config.access_key_id = 'ak'
        config.access_key_secret = 'secret'
        config.security_token = 'token'
        config.type = 'sts'
        client = OpenApiClient(config)
        self.assertEqual('ak', client.get_access_key_id())
        self.assertEqual('secret', client.get_access_key_secret())
        self.assertEqual('token', client.get_security_token())
        self.assertEqual('sts', client.get_type())

        config.bearer_token = 'token'
        config.type = 'bearer'
        config.access_key_id = ''
        config.access_key_secret = ''
        config.security_token = ''
        client = OpenApiClient(config)
        self.assertIsNone(client.get_access_key_id())
        self.assertIsNone(client.get_access_key_secret())
        self.assertIsNone(client.get_security_token())
        self.assertEqual('token', client.get_bearer_token())
        self.assertEqual('bearer', client.get_type())

        config.bearer_token = ''
        config.type = ''
        config.access_key_id = ''
        config.access_key_secret = ''
        config.security_token = ''
        config.credential = None
        client = OpenApiClient(config)
        self.assertEqual('', client.get_access_key_id())
        self.assertEqual('', client.get_access_key_secret())
        self.assertEqual('', client.get_security_token())
        self.assertEqual('', client.get_bearer_token())
        self.assertEqual('', client.get_type())

        self.assertIsNone(client._spi)
        self.assertIsNone(client._endpoint_rule)
        self.assertIsNone(client._endpoint_map)
        self.assertIsNone(client._product_id)
        self.assertEqual("config.endpoint", client._endpoint)
        self.assertEqual("regional", client._endpoint_type)
        self.assertEqual("config.network", client._network)
        self.assertEqual("config.suffix", client._suffix)
        self.assertEqual("config.protocol", client._protocol)
        self.assertEqual("config.method", client._method)
        self.assertEqual("config.regionId", client._region_id)
        self.assertEqual("config.userAgent", client._user_agent)
        self.assertEqual(3000, client._read_timeout)
        self.assertEqual(3000, client._connect_timeout)
        self.assertEqual("config.httpProxy", client._http_proxy)
        self.assertEqual("config.httpsProxy", client._https_proxy)
        self.assertEqual("config.noProxy", client._no_proxy)
        self.assertEqual("config.socks5Proxy", client._socks_5proxy)
        self.assertEqual("config.socks5NetWork", client._socks_5net_work)
        self.assertEqual(128, client._max_idle_conns)
        self.assertEqual("config.signatureVersion", client._signature_version)
        self.assertEqual("config.signatureAlgorithm", client._signature_algorithm)
        self.assertEqual("global-value", client._global_parameters.headers.get("global-key"))
        self.assertEqual("global-value", client._global_parameters.queries.get("global-query"))
        self.assertEqual("config.key", client._key)
        self.assertEqual("config.cert", client._cert)
        self.assertEqual("config.ca", client._ca)
        self.assertEqual(True, client._disable_http_2)
        self.assertEqual(True, client._ipv4_only)

    def create_config(self) -> open_api_models.Config:
        global_parameters = open_api_models.GlobalParameters(
            headers={
                'global-key': 'global-value'
            },
            queries={
                'global-query': 'global-value'
            }
        )
        config = open_api_models.Config(
            access_key_id='ak',
            access_key_secret='secret',
            security_token='token',
            type='sts',
            user_agent='config.userAgent',
            read_timeout=3000,
            connect_timeout=3000,
            max_idle_conns=128,
            signature_version='config.signatureVersion',
            signature_algorithm='ACS3-HMAC-SHA256',
            global_parameters=global_parameters
        )
        return config

    def create_bearer_token_config(self) -> open_api_models.Config:
        cre_config = credential_models.Config(
            bearer_token='token',
            type='bearer'
        )
        credential = CredentialClient(cre_config)
        config = open_api_models.Config(
            credential=credential
        )
        return config
    
    def create_anonymous_config(self) -> open_api_models.Config:
        return open_api_models.Config()

    def create_runtime_options(self) -> RuntimeOptions:
        extends_parameters = ExtendsParameters(
            headers={
                'extends-key': 'extends-value'
            },
            queries={
                'extends-key': 'extends-value'
            }
        )
        runtime = RuntimeOptions(
            read_timeout=4000,
            connect_timeout=4000,
            max_idle_conns=100,
            autoretry=True,
            max_attempts=1,
            backoff_policy='no',
            backoff_period=1,
            ignore_ssl=True,
            extends_parameters=extends_parameters
        )
        return runtime

    def create_open_api_request(self) -> open_api_models.OpenApiRequest:
        query = {}
        query['key1'] = 'value'
        query['key2'] = 1
        query['key3'] = True
        body = {}
        body['key1'] = 'value'
        body['key2'] = 1
        body['key3'] = True
        headers = {
            'for-test': 'sdk'
        }
        req = open_api_models.OpenApiRequest(
            headers=headers,
            query=UtilClient.query(query),
            body=UtilClient.parse_to_map(body)
        )
        return req

    @httpretty.activate
    def test_call_api_for_rpcwith_v2sign_ak_form(self):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='AK',
            style='RPC',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'TestAPI' == request.querystring['Action'][0]
            assert '2022-06-01' == request.querystring['Version'][0]
            assert 'ak' == request.querystring['AccessKeyId'][0]
            assert 'token' == request.querystring['SecurityToken'][0]
            assert '1.0' == request.querystring['SignatureVersion'][0]
            assert 'HMAC-SHA1' == request.querystring['SignatureMethod'][0]
            assert 'json' == request.querystring['Format'][0]
            assert None is not request.querystring['Timestamp'][0]
            assert None is not request.querystring['SignatureNonce'][0]
            assert None is not request.querystring['Signature'][0]
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)',
                                        request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com",
            body=request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test1.aliyuncs.com'
        client = OpenApiClient(config)

        def bearer_request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'TestAPI' == request.querystring['Action'][0]
            assert '2022-06-01' == request.querystring['Version'][0]
            assert 'json' == request.querystring['Format'][0]
            assert None is not request.querystring['Timestamp'][0]
            assert None is not request.querystring['SignatureNonce'][0]
            assert 'token' == request.querystring['BearerToken'][0]
            assert 'BEARERTOKEN' == request.querystring['SignatureType'][0]
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test1.aliyuncs.com",
            body=bearer_request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            client.call_api(params, request, runtime)
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

    @aioresponses()
    def test_call_api_for_rpcwith_v2sign_ak_form_async(self, m):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='AK',
            style='RPC',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(url, **request):
            assert None is not re.match(
                '.+AccessKeyId=ak&Action=TestAPI&Format=json&SecurityToken=token&Signature=.+&SignatureMethod=HMAC-SHA1&SignatureNonce=.+&SignatureVersion=1.0&Timestamp=.+&Version=2022-06-01&extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
                str(url))
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)',
                                        request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post(re.compile(r'http://test\.aliyuncs\.com/.*'),
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test1.aliyuncs.com'
        client = OpenApiClient(config)

        def bearer_request_callback(url, **request):
            assert None is not re.match(
                '.+Action=TestAPI&BearerToken=token&Format=json&SignatureNonce=.+&SignatureType=BEARERTOKEN&Timestamp=.+&Version=2022-06-01&extends-key=extends-value&key1=value&key2=1&key3=True',
                str(url))
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post(re.compile(r'http://test1\.aliyuncs\.com/.*'),
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=bearer_request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            loop.run_until_complete(client.call_api_async(params, request, runtime))
            assert False
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

    @httpretty.activate
    def test_call_api_for_rpcwith_v2sign_anonymous_json(self):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='Anonymous',
            style='RPC',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'TestAPI' == request.querystring['Action'][0]
            assert '2022-06-01' == request.querystring['Version'][0]
            assert 'json' == request.querystring['Format'][0]
            assert None is not request.querystring['Timestamp'][0]
            assert None is not request.querystring['SignatureNonce'][0]
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)',
                                        request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com",
            body=request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @aioresponses()
    def test_call_api_for_rpcwith_v2sign_anonymous_json_async(self, m):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='Anonymous',
            style='RPC',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(url, **request):
            assert None is not re.match(
                '.+Action=TestAPI&Format=json&SignatureNonce=.+&Timestamp=.+&Version=2022-06-01&extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
                str(url))
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)',
                                        request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post(re.compile(r'http://test\.aliyuncs\.com/.*'),
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @httpretty.activate
    def test_call_api_for_roawith_v2sign_ak_form(self):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'sdk' == request.headers.get('for-test')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert 'HMAC-SHA1' == request.headers.get('x-acs-signature-method')
            assert '1.0' == request.headers.get('x-acs-signature-version')
            assert 'ak' == request.headers.get('x-acs-accesskey-id')
            assert 'token' == request.headers.get('x-acs-security-token')
            assert None is not request.headers.get('date')
            assert None is not request.headers.get('x-acs-signature-nonce')

            assert None is not re.match('acs ak:.+', request.headers.get('authorization'))
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/test",
            body=request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test1.aliyuncs.com'
        client = OpenApiClient(config)

        def bearer_request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert 'token' == request.headers.get('x-acs-bearer-token')
            assert 'BEARERTOKEN' == request.headers.get('x-acs-signature-type')
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test1.aliyuncs.com/test",
            body=bearer_request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            client.call_api(params, request, runtime)
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

        requestBody = '{"key1":"value","key2":1,"key3":true}'
        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test2.aliyuncs.com'
        client = OpenApiClient(config)
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='json',
            body_type='json'
        )

        def bearer_json_request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert 'token' == request.headers.get('x-acs-bearer-token')
            assert 'BEARERTOKEN' == request.headers.get('x-acs-signature-type')
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request.headers.get('content-type')
            assert json.loads(request.body.decode('utf-8')) == json.loads(requestBody), 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test2.aliyuncs.com/test",
            body=bearer_json_request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            client.call_api(params, request, runtime)
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

    @aioresponses()
    def test_call_api_for_roawith_v2sign_ak_form_async(self, m):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(url, **request):
            assert 'http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True' == str(url)
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'sdk' == request['headers'].get('for-test')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert 'HMAC-SHA1' == request['headers'].get('x-acs-signature-method')
            assert '1.0' == request['headers'].get('x-acs-signature-version')
            assert 'ak' == request['headers'].get('x-acs-accesskey-id')
            assert 'token' == request['headers'].get('x-acs-security-token')
            assert None is not request['headers'].get('date')
            assert None is not request['headers'].get('x-acs-signature-nonce')

            assert None is not re.match('acs ak:.+', request['headers'].get('authorization'))
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test1.aliyuncs.com'
        client = OpenApiClient(config)

        def bearer_request_callback(url, **request):
            assert 'http://test1.aliyuncs.com/test?extends-key=extends-value&key1=value&key2=1&key3=True' == str(url)
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert 'token' == request['headers'].get('x-acs-bearer-token')
            assert 'BEARERTOKEN' == request['headers'].get('x-acs-signature-type')
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        m.post('http://test1.aliyuncs.com/test?extends-key=extends-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=bearer_request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            loop.run_until_complete(client.call_api_async(params, request, runtime))
            assert False
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

        requestBody = '{"key1":"value","key2":1,"key3":true}'
        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test2.aliyuncs.com'
        client = OpenApiClient(config)
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='json',
            body_type='json'
        )

        def bearer_json_request_callback(url, **request):
            assert 'http://test2.aliyuncs.com/test?extends-key=extends-value&key1=value&key2=1&key3=True' == str(url)
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert 'token' == request['headers'].get('x-acs-bearer-token')
            assert 'BEARERTOKEN' == request['headers'].get('x-acs-signature-type')
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)

        m.post('http://test2.aliyuncs.com/test?extends-key=extends-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=bearer_json_request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            loop.run_until_complete(client.call_api_async(params, request, runtime))
            assert False
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

    @httpretty.activate
    def test_call_api_for_roawith_v2sign_anonymous_json(self):
        requestBody = '{"key1":"value","key2":1,"key3":true}'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='Anonymous',
            style='ROA',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'sdk' == request.headers.get('for-test')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert 'HMAC-SHA1' == request.headers.get('x-acs-signature-method')
            assert '1.0' == request.headers.get('x-acs-signature-version')
            assert None is not request.headers.get('date')
            assert None is not request.headers.get('x-acs-signature-nonce')
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert json.loads(request.body.decode('utf-8')) == json.loads(requestBody), 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/test",
            body=request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @aioresponses()
    def test_call_api_for_roawith_v2sign_anonymous_json_async(self, m):
        requestBody = '{"key1":"value","key2":1,"key3":true}'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='Anonymous',
            style='ROA',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(url, **request):
            assert 'http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True' == str(url)
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'sdk' == request['headers'].get('for-test')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert 'HMAC-SHA1' == request['headers'].get('x-acs-signature-method')
            assert '1.0' == request['headers'].get('x-acs-signature-version')
            assert None is not request['headers'].get('date')
            assert None is not request['headers'].get('x-acs-signature-nonce')
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert json.loads(request['data'].decode('utf-8')) == json.loads(requestBody), 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @httpretty.activate
    def test_call_api_for_rpcwith_v3sign_ak_form(self):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='AK',
            style='RPC',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'sdk' == request.headers.get('for-test')
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert 'ak' == request.headers.get('x-acs-accesskey-id')
            assert 'token' == request.headers.get('x-acs-security-token')
            assert 'static_sts' == request.headers.get('x-acs-credentials-provider')
            assert None is not request.headers.get('x-acs-date')
            assert None is not request.headers.get('x-acs-signature-nonce')
            assert None is not request.headers.get('x-acs-content-sha256')

            assert None is not re.match(
                'ACS3-HMAC-SHA256 Credential=ak,SignedHeaders=accept;content-type;extends-key;for-test;global-key;' +
                'host;x-acs-accesskey-id;x-acs-action;x-acs-content-sha256;x-acs-credentials-provider;x-acs-date;x-acs-security-token;' +
                'x-acs-signature-nonce;x-acs-version,Signature=.+', request.headers.get('Authorization'))
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com",
            body=request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.endpoint = 'test1.aliyuncs.com'
        client = OpenApiClient(config)

        def bearer_request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert 'token' == request.headers.get('x-acs-bearer-token')
            assert 'BEARERTOKEN' == request.querystring['SignatureType'][0]
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test1.aliyuncs.com",
            body=bearer_request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            client.call_api(params, request, runtime)
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

    @aioresponses()
    def test_call_api_for_rpcwith_v3sign_ak_form_async(self, m):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='AK',
            style='RPC',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(url, **request):
            assert 'http://test.aliyuncs.com/?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True' == str(url)
            assert 'sdk' == request['headers'].get('for-test')
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert 'ak' == request['headers'].get('x-acs-accesskey-id')
            assert 'token' == request['headers'].get('x-acs-security-token')
            assert 'static_sts' == request['headers'].get('x-acs-credentials-provider')
            assert None is not request['headers'].get('x-acs-date')
            assert None is not request['headers'].get('x-acs-signature-nonce')
            assert None is not request['headers'].get('x-acs-content-sha256')

            assert None is not re.match(
                'ACS3-HMAC-SHA256 Credential=ak,SignedHeaders=accept;content-type;extends-key;for-test;global-key;' +
                'host;x-acs-accesskey-id;x-acs-action;x-acs-content-sha256;x-acs-credentials-provider;x-acs-date;x-acs-security-token;' +
                'x-acs-signature-nonce;x-acs-version,Signature=.+', request['headers'].get('Authorization'))
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post('http://test.aliyuncs.com/?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.endpoint = 'test1.aliyuncs.com'
        client = OpenApiClient(config)

        def bearer_request_callback(url, **request):
            assert 'http://test1.aliyuncs.com/?SignatureType=BEARERTOKEN&extends-key=extends-value&key1=value&key2=1&key3=True' == str(url)
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert 'token' == request['headers'].get('x-acs-bearer-token')
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post('http://test1.aliyuncs.com/?SignatureType=BEARERTOKEN&extends-key=extends-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=bearer_request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            loop.run_until_complete(client.call_api_async(params, request, runtime))
            assert False
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

    @httpretty.activate
    def test_call_api_for_rpcwith_v3sign_anonymous_json(self):
        requestBody = '{"key1":"value","key2":1,"key3":true}'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='Anonymous',
            style='RPC',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'sdk' == request.headers.get('for-test')
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert None is not request.headers.get('x-acs-date')
            assert None is not request.headers.get('x-acs-signature-nonce')
            assert None is not request.headers.get('x-acs-content-sha256')

            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert json.loads(request.body.decode('utf-8')) == json.loads(requestBody), 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com",
            body=request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @aioresponses()
    def test_call_api_for_rpcwith_v3sign_anonymous_json_async(self, m):
        requestBody = '{"key1":"value","key2":1,"key3":true}'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='Anonymous',
            style='RPC',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(url, **request):
            assert re.match(
                r'http://test\.aliyuncs\.com/\?Format=json&extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
                str(url))
            assert 'sdk' == request['headers'].get('for-test')
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert None is not request['headers'].get('x-acs-date')
            assert None is not request['headers'].get('x-acs-signature-nonce')
            assert None is not request['headers'].get('x-acs-content-sha256')

            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert json.loads(request['data'].decode('utf-8')) == json.loads(requestBody), 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post(re.compile(
            r'http://test\.aliyuncs\.com/\?Format=json&extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True'),
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @httpretty.activate
    def test_call_api_for_roawith_v3sign_ak_form(self):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'sdk' == request.headers.get('for-test')
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert 'ak' == request.headers.get('x-acs-accesskey-id')
            assert 'token' == request.headers.get('x-acs-security-token')
            assert 'static_sts' == request.headers.get('x-acs-credentials-provider')
            assert None is not request.headers.get('x-acs-date')
            assert None is not request.headers.get('x-acs-signature-nonce')
            assert None is not request.headers.get('x-acs-content-sha256')

            assert None is not re.match(
                'ACS3-HMAC-SHA256 Credential=ak,SignedHeaders=accept;content-type;extends-key;for-test;global-key;' +
                'host;x-acs-accesskey-id;x-acs-action;x-acs-content-sha256;x-acs-credentials-provider;x-acs-date;x-acs-security-token;' +
                'x-acs-signature-nonce;x-acs-version,Signature=.+', request.headers.get('Authorization'))
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/test",
            body=request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.endpoint = 'test1.aliyuncs.com'
        client = OpenApiClient(config)

        def bearer_request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert 'token' == request.headers.get('x-acs-bearer-token')
            assert 'BEARERTOKEN' == request.headers.get('x-acs-signature-type')
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test1.aliyuncs.com/test",
            body=bearer_request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            client.call_api(params, request, runtime)
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

    @aioresponses()
    def test_call_api_for_roawith_v3sign_ak_form_async(self, m):
        requestBody = 'key1=value&key2=1&key3=True'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(url, **request):
            assert 'http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True' == str(url)
            assert 'sdk' == request['headers'].get('for-test')
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert 'ak' == request['headers'].get('x-acs-accesskey-id')
            assert 'token' == request['headers'].get('x-acs-security-token')
            assert 'static_sts' == request['headers'].get('x-acs-credentials-provider')
            assert None is not request['headers'].get('x-acs-date')
            assert None is not request['headers'].get('x-acs-signature-nonce')
            assert None is not request['headers'].get('x-acs-content-sha256')

            assert None is not re.match(
                'ACS3-HMAC-SHA256 Credential=ak,SignedHeaders=accept;content-type;extends-key;for-test;global-key;' +
                'host;x-acs-accesskey-id;x-acs-action;x-acs-content-sha256;x-acs-credentials-provider;x-acs-date;x-acs-security-token;' +
                'x-acs-signature-nonce;x-acs-version,Signature=.+', request['headers'].get('Authorization'))
            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        # bearer token
        config = self.create_bearer_token_config()
        config.protocol = 'HTTP'
        config.endpoint = 'test1.aliyuncs.com'
        client = OpenApiClient(config)

        def bearer_request_callback(url, **request):
            assert 'http://test1.aliyuncs.com/test?extends-key=extends-value&key1=value&key2=1&key3=True' == str(url)
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert 'token' == request['headers'].get('x-acs-bearer-token')
            assert 'BEARERTOKEN' == request['headers'].get('x-acs-signature-type')
            # assert 'bearer token' == request.headers.get('authorization')
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        m.post('http://test1.aliyuncs.com/test?extends-key=extends-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=bearer_request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual(200, result.get('statusCode'))

        # anonymous error
        config = self.create_anonymous_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        try:
            loop.run_until_complete(client.call_api_async(params, request, runtime))
            assert False
        except TeaException as e:
            self.assertEqual('Please set up the credentials correctly. If you are setting them through environment variables, please ensure that ALIBABA_CLOUD_ACCESS_KEY_ID and ALIBABA_CLOUD_ACCESS_KEY_SECRET are set correctly. See https://help.aliyun.com/zh/sdk/developer-reference/configure-the-alibaba-cloud-accesskey-environment-variable-on-linux-macos-and-windows-systems for more details.', e.message)
            self.assertEqual('InvalidCredentials', e.code)

    @httpretty.activate
    def test_call_api_for_roawith_v3sign_anonymous_json(self):
        requestBody = '{"key1":"value","key2":1,"key3":true}'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='Anonymous',
            style='ROA',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'sdk' == request.headers.get('for-test')
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert None is not request.headers.get('x-acs-date')
            assert None is not request.headers.get('x-acs-signature-nonce')
            assert None is not request.headers.get('x-acs-content-sha256')

            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert json.loads(request.body.decode('utf-8')) == json.loads(requestBody), 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/test",
            body=request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @aioresponses()
    def test_call_api_for_roawith_v3sign_anonymous_json_async(self, m):
        requestBody = '{"key1":"value","key2":1,"key3":true}'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='Anonymous',
            style='ROA',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(url, **request):
            assert 'http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True' == str(url)
            assert 'sdk' == request['headers'].get('for-test')
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert None is not request['headers'].get('x-acs-date')
            assert None is not request['headers'].get('x-acs-signature-nonce')
            assert None is not request['headers'].get('x-acs-content-sha256')

            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert json.loads(request['data'].decode('utf-8')) == json.loads(requestBody), 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @httpretty.activate
    def test_response_body_type(self):
        requestBody = 'key1=value&key2=1&key3=True'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        request.headers['type'] = 'json'
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'sdk' == request.headers.get('for-test')
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert 'ak' == request.headers.get('x-acs-accesskey-id')
            assert 'token' == request.headers.get('x-acs-security-token')
            assert None is not request.headers.get('x-acs-date')
            assert None is not request.headers.get('x-acs-signature-nonce')
            assert None is not request.headers.get('x-acs-content-sha256')

            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == requestBody, 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            if request.headers.get('type') == 'array':
                return [200, headers, '["AppId", "ClassId", "UserId"]']
            elif request.headers.get('type') == 'error':
                return [400, headers, '{"Code":"error code", "Message":"error message", '
                                      '"RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4", '
                                      '"Description":"error description", "AccessDeniedDetail":{}}']
            elif request.headers.get('type') == 'error1':
                return [400, headers, '{"Code":"error code", "Message":"error message", '
                                      '"RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4", '
                                      '"Description":"error description", "AccessDeniedDetail":{}, "accessDeniedDetail":{"test": 0}}']
            elif request.headers.get('type') == 'error2':
                return [400, headers, '{"Code":"error code", "Message":"error message", '
                                      '"RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4", '
                                      '"Description":"error description", "accessDeniedDetail":{"test": 0}}']
            return [200, headers, '{"AppId":"test", "ClassId":"test", "UserId":123}']

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/test",
            body=request_callback)
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        params.body_type = 'array'
        request.headers.update({'type': 'array'})
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('AppId', result.get('body')[0])
        self.assertEqual('ClassId', result.get('body')[1])
        self.assertEqual('UserId', result.get('body')[2])
        self.assertEqual(200, result.get('statusCode'))

        params.body_type = 'string'
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('["AppId", "ClassId", "UserId"]', result.get('body'))
        self.assertEqual(200, result.get('statusCode'))

        params.body_type = 'byte'
        result = client.call_api(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('["AppId", "ClassId", "UserId"]', result.get('body').decode('utf-8'))
        self.assertEqual(200, result.get('statusCode'))

        request.headers.update({'type': 'error'})
        try:
            client.call_api(params, request, runtime)
        except TeaException as e:
            self.assertEqual('code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4', e.message)
            self.assertEqual('error code', e.code)
            self.assertFalse('test' in e.accessDeniedDetail)

        request.headers.update({'type': 'error1'})
        try:
            client.call_api(params, request, runtime)
        except TeaException as e:
            self.assertEqual('code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4', e.message)
            self.assertEqual('error code', e.code)
            self.assertFalse('test' in e.accessDeniedDetail)

        request.headers.update({'type': 'error2'})
        try:
            client.call_api(params, request, runtime)
        except TeaException as e:
            self.assertEqual('code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4', e.message)
            self.assertEqual('error code', e.code)
            self.assertEqual(0, e.accessDeniedDetail['test'])

    @aioresponses()
    def test_response_body_type_async(self, m):
        requestBody = 'key1=value&key2=1&key3=True'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        request = self.create_open_api_request()
        request.headers['type'] = 'json'
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )

        def request_callback(url, **request):
            assert 'http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True' == str(url)
            assert 'sdk' == request['headers'].get('for-test')
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert 'ak' == request['headers'].get('x-acs-accesskey-id')
            assert 'token' == request['headers'].get('x-acs-security-token')
            assert None is not request['headers'].get('x-acs-date')
            assert None is not request['headers'].get('x-acs-signature-nonce')
            assert None is not request['headers'].get('x-acs-content-sha256')

            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body='{"AppId":"test", "ClassId":"test", "UserId":123}',
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body='["AppId", "ClassId", "UserId"]',
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        params.body_type = 'array'
        request.headers.update({'type': 'array'})

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('AppId', result.get('body')[0])
        self.assertEqual('ClassId', result.get('body')[1])
        self.assertEqual('UserId', result.get('body')[2])
        self.assertEqual(200, result.get('statusCode'))

        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body='["AppId", "ClassId", "UserId"]',
               status=200,
               headers=responseHeaders,
               callback=request_callback)
        params.body_type = 'string'

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('["AppId", "ClassId", "UserId"]', result.get('body'))
        self.assertEqual(200, result.get('statusCode'))

        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body='["AppId", "ClassId", "UserId"]',
               status=200,
               headers=responseHeaders,
               callback=request_callback)
        params.body_type = 'byte'

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('["AppId", "ClassId", "UserId"]', result.get('body').decode('utf-8'))
        self.assertEqual(200, result.get('statusCode'))

        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body='{"Code":"error code", "Message":"error message", '
                    '"RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4", '
                    '"Description":"error description", "AccessDeniedDetail":{}}',
               status=400,
               headers=responseHeaders,
               callback=request_callback)
        request.headers.update({'type': 'error'})

        try:
            loop.run_until_complete(client.call_api_async(params, request, runtime))
            assert False
        except TeaException as e:
            self.assertEqual('code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4', e.message)
            self.assertEqual('error code', e.code)
            self.assertFalse('test' in e.accessDeniedDetail)

        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body='{"Code":"error code", "Message":"error message", '
                    '"RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4", '
                    '"Description":"error description", "AccessDeniedDetail":{}, "accessDeniedDetail":{"test": 0}}',
               status=400,
               headers=responseHeaders,
               callback=request_callback)
        request.headers.update({'type': 'error1'})

        try:
            loop.run_until_complete(client.call_api_async(params, request, runtime))
            assert False
        except TeaException as e:
            self.assertEqual('code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4', e.message)
            self.assertEqual('error code', e.code)
            self.assertFalse('test' in e.accessDeniedDetail)

        m.post('http://test.aliyuncs.com/test?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body='{"Code":"error code", "Message":"error message", '
                    '"RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4", '
                    '"Description":"error description", "accessDeniedDetail":{"test": 0}}',
               status=400,
               headers=responseHeaders,
               callback=request_callback)
        request.headers.update({'type': 'error2'})

        try:
            loop.run_until_complete(client.call_api_async(params, request, runtime))
            assert False
        except TeaException as e:
            self.assertEqual('code: 400, error message request id: A45EE076-334D-5012-9746-A8F828D20FD4', e.message)
            self.assertEqual('error code', e.code)
            self.assertEqual(0, e.accessDeniedDetail['test'])

    @httpretty.activate
    def test_request_body_type(self):
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        # formData
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test1',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )
        body = {}
        body['key1'] = 'value'
        body['key2'] = 1
        body['key3'] = True
        request = open_api_models.OpenApiRequest(
            body=UtilClient.parse_to_map(body)
        )

        def request_callback_1(request: HTTPrettyRequest, uri: str, headers: dict):
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == 'key1=value&key2=1&key3=True', 'unexpected body: {}'.format(
                request.body)
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)
            return [200, headers, '{"AppId":"test", "ClassId":"test", "UserId":123}']

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/test1",
            body=request_callback_1)
        result = client.call_api(params, request, runtime)
        self.assertEqual(200, result.get('statusCode'))

        # json
        params.pathname = '/test2'
        params.req_body_type = 'json'

        def request_callback_2(request: HTTPrettyRequest, uri: str, headers: dict):
            content_type = request.headers.get('content-type')
            assert json.loads(request.body.decode(
                'utf-8')) == json.loads('{"key1":"value","key2":1,"key3":true}'), 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)
            return [200, headers, '{"AppId":"test", "ClassId":"test", "UserId":123}']

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/test2",
            body=request_callback_2)
        result = client.call_api(params, request, runtime)
        self.assertEqual(200, result.get('statusCode'))

        # byte
        params.pathname = '/test3'
        params.req_body_type = 'byte'
        byte_body = b'test byte'
        request = open_api_models.OpenApiRequest(
            body=byte_body
        )

        def request_callback_3(request: HTTPrettyRequest, uri: str, headers: dict):
            content_type = request.headers.get('content-type')
            assert request.body == b'test byte', 'unexpected body: {}'.format(request.body)
            assert content_type is None, 'expected text/plain but received Content-Type: {}'.format(
                content_type)
            return [200, headers, '{"AppId":"test", "ClassId":"test", "UserId":123}']

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/test3",
            body=request_callback_3)
        result = client.call_api(params, request, runtime)
        self.assertEqual(200, result.get('statusCode'))

        # stream
        params.pathname = '/test4'
        params.req_body_type = 'binary'
        request = open_api_models.OpenApiRequest(
            stream=byte_body
        )

        def request_callback_4(request: HTTPrettyRequest, uri: str, headers: dict):
            content_type = request.headers.get('content-type')
            assert request.body.decode('utf-8') == 'test byte', 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/octet-stream', 'expected application/octet-stream but received Content-Type: {}'.format(
                content_type)
            return [200, headers, '{"AppId":"test", "ClassId":"test", "UserId":123}']

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com/test4",
            body=request_callback_4)
        result = client.call_api(params, request, runtime)
        self.assertEqual(200, result.get('statusCode'))

    @aioresponses()
    def test_request_body_type_async(self, m):
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        # formData
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/test1',
            method='POST',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )
        body = {}
        body['key1'] = 'value'
        body['key2'] = 1
        body['key3'] = True
        request = open_api_models.OpenApiRequest(
            body=UtilClient.parse_to_map(body)
        )

        def request_callback_1(url, **request):
            assert 'http://test.aliyuncs.com/test1?extends-key=extends-value&global-query=global-value' == str(url)
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == 'key1=value&key2=1&key3=True', 'unexpected body: {}'.format(
                request['data'])
            assert content_type == 'application/x-www-form-urlencoded', 'expected application/x-www-form-urlencoded but received Content-Type: {}'.format(
                content_type)

        m.post('http://test.aliyuncs.com/test1?extends-key=extends-value&global-query=global-value',
               body='{"AppId":"test", "ClassId":"test", "UserId":123}',
               status=200,
               callback=request_callback_1)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual(200, result.get('statusCode'))

        # json
        params.pathname = '/test2'
        params.req_body_type = 'json'

        def request_callback_2(url, **request):
            assert 'http://test.aliyuncs.com/test2?extends-key=extends-value&global-query=global-value' == str(url)
            content_type = request['headers'].get('content-type')
            assert json.loads(request['data'].decode(
                'utf-8')) == json.loads('{"key1":"value","key2":1,"key3":true}'), 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)

        m.post('http://test.aliyuncs.com/test2?extends-key=extends-value&global-query=global-value',
               body='{"AppId":"test", "ClassId":"test", "UserId":123}',
               status=200,
               callback=request_callback_2)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual(200, result.get('statusCode'))

        # byte
        params.pathname = '/test3'
        params.req_body_type = 'byte'
        byte_body = b'test byte'
        request = open_api_models.OpenApiRequest(
            body=byte_body
        )

        def request_callback_3(url, **request):
            assert 'http://test.aliyuncs.com/test3?extends-key=extends-value&global-query=global-value' == str(url)
            content_type = request['headers'].get('content-type')
            assert request['data'] == b'test byte', 'unexpected body: {}'.format(request['data'])
            assert content_type is None, 'expected text/plain but received Content-Type: {}'.format(
                content_type)

        m.post('http://test.aliyuncs.com/test3?extends-key=extends-value&global-query=global-value',
               body='{"AppId":"test", "ClassId":"test", "UserId":123}',
               status=200,
               callback=request_callback_3)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual(200, result.get('statusCode'))

        # stream
        params.pathname = '/test4'
        params.req_body_type = 'binary'
        request = open_api_models.OpenApiRequest(
            stream=byte_body
        )

        def request_callback_4(url, **request):
            assert 'http://test.aliyuncs.com/test4?extends-key=extends-value&global-query=global-value' == str(url)
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == 'test byte', 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/octet-stream', 'expected application/octet-stream but received Content-Type: {}'.format(
                content_type)

        m.post('http://test.aliyuncs.com/test4?extends-key=extends-value&global-query=global-value',
               body='{"AppId":"test", "ClassId":"test", "UserId":123}',
               status=200,
               callback=request_callback_4)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.call_api_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual(200, result.get('statusCode'))

    @httpretty.activate
    def test_execute(self):
        requestBody = '{"key1":"value","key2":1,"key3":true}'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        client._product_id = 'test'
        gateway_client = PopClient()
        client.set_gateway_client(gateway_client)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='Anonymous',
            style='RPC',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            assert 'value' == request.querystring['key1'][0]
            assert '1' == request.querystring['key2'][0]
            assert 'True' == request.querystring['key3'][0]
            assert 'global-value' == request.querystring['global-query'][0]
            assert 'extends-value' == request.querystring['extends-key'][0]
            assert 'sdk' == request.headers.get('for-test')
            assert 'global-value' == request.headers.get('global-key')
            assert 'extends-value' == request.headers.get('extends-key')
            assert 'test.aliyuncs.com' == request.headers.get('host')
            assert '2022-06-01' == request.headers.get('x-acs-version')
            assert 'TestAPI' == request.headers.get('x-acs-action')
            assert 'application/json' == request.headers.get('accept')
            assert None is not request.headers.get('x-acs-date')
            assert None is not request.headers.get('x-acs-signature-nonce')
            assert None is not request.headers.get('x-acs-content-sha256')

            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request.headers.get('user-agent'))
            content_type = request.headers.get('content-type')
            assert json.loads(request.body.decode('utf-8')) == json.loads(requestBody), 'unexpected body: {}'.format(request.body)
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com",
            body=request_callback)
        result = client.execute(params, request, runtime)
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @aioresponses()
    def test_execute_async(self, m):
        requestBody = '{"key1":"value","key2":1,"key3":true}'
        responseBody = '{"AppId":"test", "ClassId":"test", "UserId":123}'
        config = self.create_config()
        runtime = self.create_runtime_options()
        config.protocol = 'HTTP'
        config.endpoint = 'test.aliyuncs.com'
        client = OpenApiClient(config)
        client._product_id = 'test'
        gateway_client = PopClient()
        client.set_gateway_client(gateway_client)
        request = self.create_open_api_request()
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='Anonymous',
            style='RPC',
            req_body_type='json',
            body_type='json'
        )

        def request_callback(url, **request):
            assert 'http://test.aliyuncs.com/?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True' == str(url)
            assert 'sdk' == request['headers'].get('for-test')
            assert 'global-value' == request['headers'].get('global-key')
            assert 'extends-value' == request['headers'].get('extends-key')
            assert 'test.aliyuncs.com' == request['headers'].get('host')
            assert '2022-06-01' == request['headers'].get('x-acs-version')
            assert 'TestAPI' == request['headers'].get('x-acs-action')
            assert 'application/json' == request['headers'].get('accept')
            assert None is not request['headers'].get('x-acs-date')
            assert None is not request['headers'].get('x-acs-signature-nonce')
            assert None is not request['headers'].get('x-acs-content-sha256')

            assert None is not re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config\\.userAgent\\)', request['headers'].get('user-agent'))
            content_type = request['headers'].get('content-type')
            assert request['data'].decode('utf-8') == requestBody, 'unexpected body: {}'.format(request['data'])
            assert content_type == 'application/json; charset=utf-8', 'expected application/json but received Content-Type: {}'.format(
                content_type)

        responseHeaders = {'x-acs-request-id': 'A45EE076-334D-5012-9746-A8F828D20FD4'}
        m.post('http://test.aliyuncs.com/?extends-key=extends-value&global-query=global-value&key1=value&key2=1&key3=True',
               body=responseBody,
               status=200,
               headers=responseHeaders,
               callback=request_callback)

        loop = asyncio.get_event_loop()
        task = asyncio.ensure_future(
            client.execute_async(params, request, runtime)
        )
        loop.run_until_complete(task)
        result = task.result()
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get("headers").get("x-acs-request-id"))
        self.assertEqual('test', result.get('body').get('AppId'))
        self.assertEqual('test', result.get('body').get('ClassId'))
        self.assertEqual(123, result.get('body').get('UserId'))
        self.assertEqual(200, result.get('statusCode'))

    @httpretty.activate
    def test_sse_api_call(self):
        # 初始化请求和模拟响应体
        request_body = 'key1=value&key2=1&key3=True'
        sse_response_body = [
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 0}\n\n',
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 1}\n\n',
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 2}\n\n',
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 3}\n\n',
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 4}\n\n'
        ]

        # 创建配置
        config = self.create_config()  # 假设create_config方法创建了配置实例
        config.protocol = 'HTTP'
        config.endpoint = 'test.sse.aliyuncs.com'
        client = OpenApiClient(config)

        # 创建请求
        request = self.create_open_api_request()  # 假设create_open_api_request方法创建了请求实例
        params = open_api_models.Params(
            action='SSETestAPI',
            version='2022-06-01',
            protocol='HTTP',
            pathname='/sse-endpoint',
            method='GET',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )

        def sse_request_callback(request, uri, headers):
            assert 'application/x-www-form-urlencoded' == request.headers.get('content-type')
            assert request.body.decode('utf-8') == request_body, 'unexpected body: {}'.format(request.body)
            headers['Content-Type'] = 'text/event-stream'
            return [200, headers, ''.join(sse_response_body)]

        httpretty.register_uri(
            httpretty.GET, "http://test.sse.aliyuncs.com/sse-endpoint",
            body=sse_request_callback)

        # 调用SSE API
        result_events = []
        for sse_event in client.call_sseapi(params, request, self.create_runtime_options()):
            result_events.append(sse_event.event)
        
        # 验证事件数量
        self.assertEqual(len(result_events), 5)

        # 验证每个事件的内容
        for index, event in enumerate(result_events):
            data = f'{{"count": {index}}}'
            self.assertEqual(data, event.data)
            self.assertEqual("sse-test", event.id)
            self.assertEqual("flow", event.event)

    def create_throttling_retry_options(self):
        from darabonba.policy.retry import RetryCondition, RetryOptions
        return RetryOptions(
            retryable=True,
            max_attempts=3,
            retry_condition=[RetryCondition(
                max_attempts=3,
                error_code=['Throttling', 'Throttling.User', 'Throttling.Api'],
                max_delay=60000,
            )]
        )

    def create_list_product_quotas_params(self):
        return open_api_models.Params(
            action='ListProductQuotas',
            version='2020-05-10',
            protocol='HTTPS',
            pathname='/',
            method='POST',
            auth_type='AK',
            style='RPC',
            req_body_type='formData',
            body_type='json'
        )

    def create_list_product_quotas_request(self):
        return open_api_models.OpenApiRequest(
            body=UtilClient.parse_to_map({
                'ProductCode': 'Ecs',
            })
        )

    @httpretty.activate
    def test_throttling_backoff_retry_list_product_quotas(self):
        import time
        state = {
            'throttle_count': 2,
            'retry_after_ms': 1000,
            'request_count': 0,
            'retry_attempts': [],
            'retry_delays': [],
        }

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            state['request_count'] += 1
            state['retry_attempts'].append(request.headers.get('x-acs-retry-attempts', ''))
            state['retry_delays'].append(request.headers.get('x-acs-retry-delay', ''))
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            headers['raw-body'] = request.body.decode('utf-8')
            if request.headers.get('x-acs-action'):
                headers['x-acs-action'] = request.headers.get('x-acs-action')
            if request.headers.get('x-acs-version'):
                headers['x-acs-version'] = request.headers.get('x-acs-version')
            if state['request_count'] <= state['throttle_count']:
                headers['x-acs-retry-after'] = str(state['retry_after_ms'])
                body = '{"Code":"Throttling","Message":"Request was denied due to user flow control.","RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4"}'
                return [400, headers, body]
            body = '{"RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4","Quotas":[]}'
            return [200, headers, body]

        httpretty.register_uri(
            httpretty.POST, 'http://quotas.aliyuncs.com/',
            body=request_callback)

        config = self.create_config()
        config.protocol = 'HTTP'
        config.endpoint = 'quotas.aliyuncs.com'
        config.retry_options = self.create_throttling_retry_options()
        client = OpenApiClient(config)
        runtime = self.create_runtime_options()

        start = time.time()
        result = client.call_api(
            self.create_list_product_quotas_params(),
            self.create_list_product_quotas_request(),
            runtime
        )
        elapsed = time.time() - start

        self.assertEqual(200, result.get('statusCode'))
        self.assertEqual('ProductCode=Ecs', result.get('headers').get('raw-body'))
        self.assertEqual('ListProductQuotas', result.get('headers').get('x-acs-action'))
        self.assertEqual('2020-05-10', result.get('headers').get('x-acs-version'))
        self.assertEqual('A45EE076-334D-5012-9746-A8F828D20FD4', result.get('body').get('RequestId'))
        self.assertEqual(3, state['request_count'])
        self.assertEqual('', state['retry_attempts'][0])
        self.assertEqual('1', state['retry_attempts'][1])
        self.assertEqual('2', state['retry_attempts'][2])
        self.assertEqual('', state['retry_delays'][0])
        self.assertEqual('1000', state['retry_delays'][1])
        self.assertEqual('1000', state['retry_delays'][2])
        self.assertGreaterEqual(elapsed, 1.8)

    @httpretty.activate
    def test_throttling_backoff_retry_list_product_quotas_exhausted(self):
        from alibabacloud_tea_openapi.exceptions import ThrottlingException
        state = {
            'throttle_count': 3,
            'retry_after_ms': 1000,
            'request_count': 0,
        }

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            state['request_count'] += 1
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            headers['x-acs-retry-after'] = str(state['retry_after_ms'])
            body = '{"Code":"Throttling","Message":"Request was denied due to user flow control.","RequestId":"A45EE076-334D-5012-9746-A8F828D20FD4"}'
            return [400, headers, body]

        httpretty.register_uri(
            httpretty.POST, 'http://quotas.aliyuncs.com/',
            body=request_callback)

        config = self.create_config()
        config.protocol = 'HTTP'
        config.endpoint = 'quotas.aliyuncs.com'
        config.retry_options = self.create_throttling_retry_options()
        client = OpenApiClient(config)
        runtime = self.create_runtime_options()

        with self.assertRaises(ThrottlingException) as cm:
            client.call_api(
                self.create_list_product_quotas_params(),
                self.create_list_product_quotas_request(),
                runtime
            )
        self.assertEqual('Throttling', cm.exception.code)
        self.assertEqual(3, state['request_count'])
    
    @httpretty.activate
    async def test_sse_api_call_async(self):
        # 初始化请求和模拟响应体
        request_body = 'key1=value&key2=1&key3=True'
        sse_response_body = [
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 0}\n\n',
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 1}\n\n',
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 2}\n\n',
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 3}\n\n',
            'id: sse-test\n',
            'event: flow\n',
            'data: {"count": 4}\n\n'
        ]

        # 创建配置
        config = self.create_config()  # 假设create_config方法创建了配置实例
        config.protocol = 'HTTP'
        config.endpoint = 'test.sse.aliyuncs.com'
        client = OpenApiClient(config)

        # 创建请求
        request = self.create_open_api_request()  # 假设create_open_api_request方法创建了请求实例
        params = open_api_models.Params(
            action='SSETestAPI',
            version='2022-06-01',
            protocol='HTTP',
            pathname='/sse-endpoint',
            method='GET',
            auth_type='AK',
            style='ROA',
            req_body_type='formData',
            body_type='json'
        )

        def sse_request_callback(request, uri, headers):
            assert 'application/x-www-form-urlencoded' == request.headers.get('content-type')
            assert request.body.decode('utf-8') == request_body, 'unexpected body: {}'.format(request.body)
            headers['Content-Type'] = 'text/event-stream'
            return [200, headers, ''.join(sse_response_body)]

        httpretty.register_uri(
            httpretty.GET, "http://test.sse.aliyuncs.com/sse-endpoint",
            body=sse_request_callback)

        # 调用SSE API
        result_events = []
        async for sse_event in await client.call_sseapi_async(params, request, self.create_runtime_options()):
            result_events.append(sse_event.event)
        
        # 验证事件数量
        self.assertEqual(len(result_events), 5)

        # 验证每个事件的内容
        for index, event in enumerate(result_events):
            data = f'{{"count": {index}}}'
            self.assertEqual(data, event.data)
            self.assertEqual("sse-test", event.id)
            self.assertEqual("flow", event.event)

    def test_endpoint_suffix(self):
        from alibabacloud_gateway_spi.models import AttributeMap
        os.environ['ALIBABA_CLOUD_ENDPOINT_SUFFIX'] = 'example.com'
        try:
            from_env = OpenApiClient(open_api_models.Config(
                access_key_id='ak',
                access_key_secret='secret',
                endpoint='example.com',
            ))
            self.assertEqual('example.com', from_env._endpoint_suffix)
            mapped = from_env._attribute_map_with_endpoint_suffix()
            self.assertEqual('example.com', mapped.key['endpointSuffix'])

            explicit = OpenApiClient(open_api_models.Config(
                access_key_id='ak',
                access_key_secret='secret',
                endpoint='example.com',
                endpoint_suffix='example.net',
            ))
            self.assertEqual('example.net', explicit._endpoint_suffix)
            original = AttributeMap(key={'signatureTypePrefix': 'ACS4-'})
            explicit._attribute_map = original
            mapped = explicit._attribute_map_with_endpoint_suffix()
            self.assertEqual('example.net', mapped.key['endpointSuffix'])
            self.assertEqual('ACS4-', mapped.key['signatureTypePrefix'])
            self.assertNotIn('endpointSuffix', original.key)
            self.assertIsNot(mapped, original)
            preset = AttributeMap(key={'endpointSuffix': 'caller.example', 'kept': 'yes'})
            explicit._attribute_map = preset
            mapped = explicit._attribute_map_with_endpoint_suffix()
            self.assertIs(mapped, preset)
            self.assertEqual('caller.example', mapped.key['endpointSuffix'])
            self.assertEqual('yes', mapped.key['kept'])
            restored = open_api_models.Config()
            restored.from_map({'endpointSuffix': 'example.net'})
            self.assertEqual('example.net', restored.endpoint_suffix)
            self.assertEqual('example.net', restored.to_map()['endpointSuffix'])
        finally:
            os.environ.pop('ALIBABA_CLOUD_ENDPOINT_SUFFIX', None)

        bare = OpenApiClient(open_api_models.Config(
            access_key_id='ak',
            access_key_secret='secret',
            endpoint='example.com',
        ))
        self.assertFalse(bare._endpoint_suffix)
        self.assertFalse(bare._attribute_map_with_endpoint_suffix().key.get('endpointSuffix'))

    def test_ipv4_only_runtime(self):
        captured = []
        loop = asyncio.get_event_loop()

        def fake_do_action(request, runtime):
            captured.append(runtime.get('ipv4Only'))
            raise RuntimeError('stop')

        async def fake_async_do_action(request, runtime):
            fake_do_action(request, runtime)

        cases = [
            (None, False),
            (True, True),
            (False, False),
        ]
        for signature_algorithm in ['v2', 'ACS3-HMAC-SHA256']:
            for style, req_body_type in [('RPC', 'formData'), ('ROA', 'json'), ('ROA', 'formData')]:
                params = open_api_models.Params(
                    action='TestAPI',
                    version='2022-06-01',
                    protocol='HTTP',
                    pathname='/',
                    method='POST',
                    auth_type='AK',
                    style=style,
                    req_body_type=req_body_type,
                    body_type='json'
                )
                for config_value, expected in cases:
                    config = self.create_config()
                    config.endpoint = 'test.aliyuncs.com'
                    config.signature_algorithm = signature_algorithm
                    config.ipv4_only = config_value
                    client = OpenApiClient(config)
                    self.assertEqual(config_value, client._ipv4_only)
                    runtime = self.create_runtime_options()
                    with mock.patch.object(DaraCore, 'do_action', side_effect=fake_do_action), \
                            mock.patch.object(DaraCore, 'async_do_action', side_effect=fake_async_do_action):
                        captured.clear()
                        with self.assertRaises(Exception):
                            client.call_api(params, self.create_open_api_request(), runtime)
                        self.assertEqual([expected], captured)
                        captured.clear()
                        with self.assertRaises(Exception):
                            loop.run_until_complete(client.call_api_async(params, self.create_open_api_request(), runtime))
                        self.assertEqual([expected], captured)

    @httpretty.activate
    def test_user_agent_insights_switch_on_wire(self):
        responseBody = '{"AppId":"test"}'
        params = open_api_models.Params(
            action='TestAPI',
            version='2022-06-01',
            protocol='HTTP',
            pathname='/',
            method='POST',
            auth_type='Anonymous',
            style='RPC',
            req_body_type='json',
            body_type='json'
        )
        seen = {}

        def request_callback(request: HTTPrettyRequest, uri: str, headers: dict):
            seen['user-agent'] = request.headers.get('user-agent')
            headers['x-acs-request-id'] = 'A45EE076-334D-5012-9746-A8F828D20FD4'
            return [200, headers, responseBody]

        httpretty.register_uri(
            httpretty.POST, "http://test.aliyuncs.com",
            body=request_callback)

        config = self.create_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        OpenApiClient(config).call_api(params, self.create_open_api_request(), self.create_runtime_options())
        self.assertIsNotNone(re.match('AlibabaCloud.+TeaDSL/2 acua/1.0.0 \\((?=[^)]*d=openapi-core@' + CORE_VERSION_PATTERN + ')[^)]*\\) acuc/0\\.1 \\(config.userAgent\\)', seen['user-agent']))

        config = self.create_config()
        config.protocol = 'HTTP'
        config.signature_algorithm = 'v2'
        config.endpoint = 'test.aliyuncs.com'
        config.disable_sdk_user_agent_insights = True
        OpenApiClient(config).call_api(params, self.create_open_api_request(), self.create_runtime_options())
        self.assertIsNotNone(re.match('AlibabaCloud.+TeaDSL/2 config.userAgent', seen['user-agent']))
        request_with_caller = self.create_open_api_request()
        request_with_caller.headers['user-agent'] = 'request-caller'
        OpenApiClient(config).call_api(params, request_with_caller, self.create_runtime_options())
        self.assertEqual(UtilClient.get_user_agent('request-caller'), seen['user-agent'])
