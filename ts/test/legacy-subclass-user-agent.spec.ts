'use strict';

import http from 'http';
import assert from 'assert';
import 'mocha';

import OpenApi from '../src/client';
import * as $OpenApiUtil from '../src/utils';
import * as $dara from '@darabonba/typescript';

class LegacyApplyUserAgentClient extends OpenApi {
  legacyCalls = 0;

  public applyUserAgent(text: string): string {
    this.legacyCalls += 1;
    return text.trim();
  }
}

class LegacyUserAgentMetadataClient extends OpenApi {
  legacyCalls = 0;

  public userAgentMetadata(text: string): string {
    this.legacyCalls += 1;
    return text.trim();
  }
}

describe('legacy Client subclass User-Agent compatibility', () => {
  async function verifyPublicRequest(ClientType: any, legacyMethod?: string): Promise<void> {
    const requests: { method: string; url: string; headers: any }[] = [];
    const server = http.createServer((req, res) => {
      requests.push({ method: req.method, url: req.url, headers: req.headers });
      res.writeHead(200, { 'content-type': 'application/json' });
      res.end('{}');
    });
    await new Promise<void>(resolve => server.listen(0, '127.0.0.1', resolve));
    try {
      const address = server.address() as any;
      const credential = {
        calls: 0,
        getCredential: async () => {
          credential.calls += 1;
          throw new Error('anonymous request must not read credentials');
        },
      };
      const client = new ClientType(new $OpenApiUtil.Config({
        protocol: 'HTTP',
        endpoint: `127.0.0.1:${address.port}`,
        userAgent: '',
        credential: credential as any,
      }));
      await client.doRPCRequest('TestAPI', '2022-06-01', 'HTTP', 'POST', 'Anonymous', 'json',
        new $OpenApiUtil.OpenApiRequest({ query: {}, body: {}, headers: {} }),
        new $dara.RuntimeOptions({ autoretry: true, maxAttempts: 1, readTimeout: 3000, connectTimeout: 3000 }));

      assert.strictEqual(requests.length, 1);
      assert.strictEqual(requests[0].method, 'POST');
      assert.ok(requests[0].url.indexOf('Action=TestAPI') !== -1);
      const wire = String(requests[0].headers['user-agent']);
      const expectedFields = legacyMethod
        ? ['acua/1.0.0', 'ep=u', 'd=openapi-core@' + require('../package.json').version]
        : ['acua/1.0.0', 'ep=p', 'pv=n', 'd=openapi-core@' + require('../package.json').version];
      for (const expected of expectedFields) {
        assert.ok(wire.indexOf(expected) !== -1, `${expected}: ${wire}`);
      }
      if (legacyMethod) {
        assert.strictEqual(wire.indexOf('pv='), -1, wire);
      }
      assert.strictEqual((wire.match(/acua\/1\.0\.0/g) || []).length, 1, wire);
      assert.strictEqual(credential.calls, 0);

      if (legacyMethod) {
        assert.strictEqual(client.legacyCalls, 0, 'SDK must not dispatch to the legacy helper');
        assert.strictEqual(client[legacyMethod](' legacy-value '), 'legacy-value');
        assert.strictEqual(client.legacyCalls, 1, 'caller can still invoke the legacy helper directly');
      }
    } finally {
      await new Promise<void>(resolve => server.close(() => resolve()));
    }
  }

  it('preserves the ordinary public request path', async () => {
    await verifyPublicRequest(OpenApi);
  });

  it('does not override a legacy applyUserAgent method', async () => {
    await verifyPublicRequest(LegacyApplyUserAgentClient, 'applyUserAgent');
  });

  it('does not override a legacy userAgentMetadata method', async () => {
    await verifyPublicRequest(LegacyUserAgentMetadataClient, 'userAgentMetadata');
  });
});
