# -*- coding: utf-8 -*-
import asyncio
import unittest
from alibabacloud_tea_openapi.internal.useragent import Client as _UserAgent




class _Model(object):
    type = 'sts'

    def get_credential_path(self):
        return 'p,o,w,t,r,t'


class _Credential(object):
    def __init__(self):
        self.calls = 0
        self.model = _Model()

    async def get_credential_async(self):
        self.calls += 1
        return self.model


class TestCredentialSnapshotAsync(unittest.TestCase):
    def test_acquires_once_and_wraps_the_signing_model(self):
        credential = _Credential()
        snapshot = asyncio.run(_UserAgent.credential_snapshot_async(credential, 'AK'))
        self.assertEqual(1, credential.calls)
        self.assertIsNot(credential, snapshot)
        self.assertEqual('sts', _UserAgent.credential_snapshot_type(snapshot))
        self.assertEqual('p,o,w,t,r,t', _UserAgent.credential_model_path(snapshot))
        self.assertIs(credential.model, snapshot.get_credential())
        self.assertIs(credential, asyncio.run(_UserAgent.credential_snapshot_async(credential, 'Anonymous')))


if __name__ == '__main__':
    unittest.main()
