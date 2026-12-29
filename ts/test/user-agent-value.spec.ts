'use strict';

import UserAgent from '../src/internal/useragent';
import 'mocha';
import assert from 'assert';
import OpenApiUtil from '../src/utils';

const DEFAULT = OpenApiUtil.getUserAgent('');
const internals = UserAgent as any;
const CORE_VERSION = require('../package.json').version;
const BLOCK = ' acua/0.5.0 (' + internals.formatUserAgentFields(internals.officialUserAgentFields()) + ')';

describe('getUserAgentValue', () => {
  it('reports a new package version without changing the client and tolerates missing metadata', () => {
    const file = require.resolve('../src/internal/useragent');
    const manifest = require.resolve('../package.json');
    const original = require.cache[file];
    const saved = require.cache[manifest].exports;
    try {
      for (const [version, expected] of [['2.4.1-rc.2', '2.4.1-rc.2'], ['1;pv=other', 'u'], [null, 'u']]) {
        delete require.cache[file];
        require.cache[manifest].exports = version ? { version } : null;
        const client = require(file).default;
        assert.ok(client.getUserAgentValue('', false).includes('d=openapi-core@' + expected + ';'));
      }
    } finally {
      require.cache[manifest].exports = saved;
      require.cache[file] = original;
    }
  });
  it('does not expose phase 2 metadata helpers as new runtime statics', () => {
    assert.strictEqual((UserAgent as any).applyUserAgentWithMetadata, undefined);
    assert.strictEqual((UserAgent as any).applyUserAgentForAuthTypeWithSnapshotAndMetadata, undefined);
    assert.strictEqual(typeof UserAgent.applyUserAgent, 'function');
    assert.strictEqual(typeof UserAgent.applyUserAgentForAuthTypeWithSnapshot, 'function');
  });

  it('reports the real core version without a leading v in d', () => {
    const fields = internals.officialUserAgentFields();
    assert.strictEqual(fields.d, 'openapi-core@' + CORE_VERSION);
    assert.ok(!fields.d.includes('@v'), fields.d);
    const out = UserAgent.getUserAgentValue('');
    assert.ok(out.includes('d=openapi-core@' + CORE_VERSION), out);
    assert.ok(out.indexOf('openapi-core@v') === -1, out);
  });

  it('resolves the DSL async sentinel on the always-async Node client', () => {
    const fields = internals.officialUserAgentFields('a', 'sts', 'static_sts');
    assert.strictEqual(fields.ac, 'y');
    assert.strictEqual(internals.officialUserAgentFields('n').ac, 'n');
    assert.strictEqual(internals.officialUserAgentFields('').ac, 'u');
  });

  it('accepts only credential paths in the wire grammar', () => {
    for (const invalid of ['p', 'p,,t', 'p,t,', 'x,foo,t', 'c,t,r,a', 'p,t;sg=1', 'p,t\n']) {
      assert.strictEqual((UserAgent as any).officialUserAgentFields('n', 'sts', undefined, invalid).cp, 'u,t', invalid);
    }
    for (const path of ['c,t,r,t,r,t', 'e,o,w,t', 'c,o,oi', 'x,a', 'k,q,a', 'p,v,b', 'u,g,t']) {
      assert.strictEqual((UserAgent as any).officialUserAgentFields('n', 'sts', undefined, path).cp, path);
    }
  });

  it('reports the async and credential path context', () => {
    const fields = internals.officialUserAgentFields('y', 'sts', 'static_sts');
    assert.strictEqual(fields.ac, 'y');
    assert.strictEqual(fields.cp, 'u,t');
    const anonymous = internals.officialUserAgentFields('n', 'anonymous', '');
    assert.strictEqual(anonymous.cp, 'n');
    assert.strictEqual(internals.officialUserAgentFields('n', 'sts', '').cp, 'u,t');
    assert.strictEqual(internals.officialUserAgentFields('n', 'id_token', '').cp, 'u,d');
  });

  it('keeps the SDK prefix and appends the official block', () => {
    assert.strictEqual(UserAgent.getUserAgentValue(''), DEFAULT + BLOCK);
    assert.strictEqual(UserAgent.getUserAgentValue('', false), DEFAULT + BLOCK);
    assert.ok(BLOCK.indexOf('ep=') === -1);
    assert.ok(BLOCK.indexOf('pv=') === -1);
  });

  it('uses acua/1.0.0 and the existing formatter for request metadata', () => {
    const fields = {
      ...internals.officialUserAgentFields('a', 'sts', undefined, 'p,t'),
      ep: 'l',
      pv: '1.2.3',
    };
    const expected = `${DEFAULT} acua/1.0.0 (${internals.formatUserAgentFields(fields)}) acuc/0.1 (caller)`;
    assert.strictEqual(internals.getUserAgentValueWithMetadata('caller', false, 'a', 'sts', 'p,t', 'l', '1.2.3'), expected);
    assert.ok(expected.indexOf('ep=l') !== -1);
    assert.ok(expected.indexOf('pv=1.2.3') !== -1);
    assert.ok(expected.indexOf('f=') === -1);
  });

  it('defaults phase2 endpoint source to unknown and omits empty product versions', () => {
    const out = internals.getUserAgentValueWithMetadata('', false, 'n', undefined, undefined, undefined, '');
    assert.ok(out.indexOf(' acua/1.0.0 (') !== -1, out);
    assert.ok(out.indexOf('ep=u') !== -1, out);
    assert.ok(out.indexOf('pv=') === -1, out);
    assert.strictEqual(internals.getUserAgentValueWithMetadata('plain-agent', true, 'n', undefined, undefined, 'p', 'n'), `${DEFAULT} plain-agent`);
    const defaultAsync = internals.getUserAgentValueWithMetadata('', false, undefined, undefined, undefined, 'u', '');
    assert.ok(defaultAsync.indexOf('ac=u') !== -1, defaultAsync);
  });

  it('escapes caller content in the acuc segment only', () => {
    assert.strictEqual(UserAgent.getUserAgentValue('team/blue (test);a=d'),
      `${DEFAULT}${BLOCK} acuc/0.1 (team/blue %28test%29;a=d)`);
  });

  it('escapes percent, backslash and keeps printable spacing and plus', () => {
    const cases: { [key: string]: string } = {
      '100%': '100%25',
      'a\\b': 'a%5Cb',
      'two  spaces': 'two  spaces',
      'a+b/c=d': 'a+b/c=d',
      'CLI/3 (a(b)c)\\': 'CLI/3 %28a%28b%29c%29%5C',
      '\u8ba1\u5212/1': '%E8%AE%A1%E5%88%92/1',
    };
    Object.keys(cases).forEach((raw) => {
      assert.strictEqual(UserAgent.getUserAgentValue(raw),
        `${DEFAULT}${BLOCK} acuc/0.1 (${cases[raw]})`, raw);
    });
  });

  it('encodes caller text once from the original characters', () => {
    assert.strictEqual(UserAgent.getUserAgentValue('a%28b%29'),
      `${DEFAULT}${BLOCK} acuc/0.1 (a%2528b%2529)`);
  });

  it('treats an explicit false switch as the default mode', () => {
    assert.strictEqual(UserAgent.getUserAgentValue('example', false),
      `${DEFAULT}${BLOCK} acuc/0.1 (example)`);
  });

  it('keeps the prefix and appends the caller value verbatim when disabled', () => {
    const sample = 'CLI/demo acua/1.0.0 (l=Go) acuc/1.0 (two  words)';
    assert.strictEqual(UserAgent.getUserAgentValue(sample, true), `${DEFAULT} ${sample}`);
    assert.ok(UserAgent.getUserAgentValue(sample, true).indexOf('(two  words)') !== -1);
  });

  it('appends a plain caller value when disabled', () => {
    assert.strictEqual(UserAgent.getUserAgentValue('plain-agent', true), `${DEFAULT} plain-agent`);
  });

  it('keeps only the prefix when disabled without a caller value', () => {
    assert.strictEqual(UserAgent.getUserAgentValue('', true), DEFAULT);
  });

  it('omits the official block for an empty field map', () => {
    assert.strictEqual(internals.formatUserAgentFields({}), '');
    assert.strictEqual(internals.formatUserAgentFields({ l: '' }), '');
  });

  it('sorts official keys independent of insertion order', () => {
    const first = internals.formatUserAgentFields({ sg: '2', l: 'Go/1.23', a: 'x' });
    const second = internals.formatUserAgentFields({ a: 'x', l: 'Go/1.23', sg: '2' });
    assert.strictEqual(first, second);
    assert.strictEqual(first, 'a=x;l=Go/1.23;sg=2');
  });

  it('encodes official field values', () => {
    const cases: { [key: string]: string } = {
      'x;y': 'x%3By',
      'x%3By': 'x%253By',
      'x=y': 'x%3Dy',
      'a b': 'a%20b',
      'A-Z_0.9~:/+@-': 'A-Z_0.9~:/+@-',
    };
    Object.keys(cases).forEach((raw) => {
      assert.strictEqual(internals.encodeUserAgentFieldValue(raw), cases[raw], raw);
    });
  });

  it('discards invalid caller text before acuc', () => {
    ['a\tb', 'a\u0000b', 'a\u007fb', 'a\nb', 'a\ud800b'].forEach((raw) => {
      assert.strictEqual(UserAgent.getUserAgentValue(raw), DEFAULT + BLOCK, JSON.stringify(raw));
    });
  });

  it('keeps structural commas in list fields', () => {
    const cases: { [key: string]: { [key: string]: string } } = {
      'a=b,c': { a: 'b,c' },
      'a=c,b': { a: 'c,b' },
      'f=p,q': { f: 'p,q' },
      'cp=c,a,r,t,r,t': { cp: 'c,a,r,t,r,t' },
      'cp=x,y,x': { cp: 'x,y,x' },
      'a=b%252Cc,d': { a: 'b%2Cc,d' },
      'a=b%20c,d%3Be': { a: 'b c,d;e' },
      'g=x%3By': { g: 'x;y' },
    };
    Object.keys(cases).forEach((want) => {
      assert.strictEqual(internals.formatUserAgentFields(cases[want]), want);
    });
  });

  it('percent-encodes legal non-ASCII text once', () => {
    assert.strictEqual(internals.formatUserAgentFields({ l: '\u8ba1\u5212/1' }),
      'l=%E8%AE%A1%E5%88%92/1');
  });

  it('reports invalid official text by field convention', () => {
    const cases: Array<[string, { [key: string]: string }]> = [
      ['', { l: 'Go\t1' }],
      ['', { d: '1\n.2' }],
      ['', { a: 'b\tc' }],
      ['', { cp: 'c,a\t' }],
      ['', { f: 'p\u0000q' }],
      ['sg=u', { sg: '2\t' }],
      ['cs=u', { cs: 'Cloud\tSSO' }],
      ['cm=u', { cm: '1\n' }],
      ['ac=u', { ac: '1\u007f' }],
      ['ep=u', { ep: 'p\n' }],
    ];
    cases.forEach(([want, fields]) => {
      assert.strictEqual(internals.formatUserAgentFields(fields), want);
    });
  });
});

describe('credential path derivation', () => {
  const cp = (typeName: string, provider: string) =>
    internals.officialUserAgentFields('n', typeName, provider).cp;

  it('encodes every source, material, action and type fallback', () => {
    const vectors: Array<[string, string, string]> = [
      ['access_key', 'static_ak', 'u,a'],
      ['access_key', 'cli_profile/static_ak', 'u,a'],
      ['sts', 'env', 'u,t'],
      ['sts', 'ecs_ram_role', 'u,t'],
      ['sts', 'instance_metadata', 'u,t'],
      ['sts', 'instance/ram_role_arn', 'u,t'],
      ['sts', 'instance/ecs_ram_role', 'u,t'],
      ['sts', 'oidc_role_arn/env', 'u,t'],
      ['sts', 'oidc/ram_role_arn', 'u,t'],
      ['sts', 'ram_role_arn/cli_profile/static_ak', 'u,t'],
      ['sts', 'profile/ram_role_arn', 'u,t'],
      ['access_key', 'sdk_profile', 'u,a'],
      ['bearer', 'system/bearer', 'u,b'],
      ['sts', 'static_sts', 'u,t'],
      ['rsa_key_pair', 'external/rsa_key_pair', 'u,q,a'],
      ['sts', 'uri/external', 'u,t'],
      ['sts', 'env/cloud_sso', 'u,t'],
      ['sts', 'env/oauth', 'u,t'],
      ['sts', 'env/instance_metadata', 'u,t'],
      ['', 'env/static_sts', 'u'],
      ['sts', 'custom', 'u,t'],
      ['access_key', '', 'u,a'],
      ['sts', '', 'u,t'],
      ['bearer', '', 'u,b'],
      ['ram_role_arn', '', 'u,r,t'],
      ['oidc_role_arn', '', 'u,w,t'],
      ['rsa_key_pair', '', 'u,q,a'],
      ['ecs_ram_role', '', 'i,f,t'],
      ['instance', '', 'i,f,t'],
      ['instance_metadata', '', 'i,f,t'],
      ['cloud_sso', '', 'u,l,t'],
      ['oauth', '', 'u,v,t'],
      ['credentials_uri', '', 'h,t'],
      ['anonymous', '', 'n'],
      ['none', '', 'n'],
      ['', '', 'u'],
    ];
    vectors.forEach(([typeName, provider, want]) => {
      assert.strictEqual(cp(typeName, provider), want, `${typeName}|${provider}`);
    });
  });

  it('detects agents with rules, dedupe and fallback', () => {
    const saved: { [key: string]: string | undefined } = {};
    Object.keys(process.env).forEach((key) => { saved[key] = process.env[key]; });
    try {
      Object.keys(process.env).forEach((key) => { delete process.env[key]; });
      assert.strictEqual(internals.officialUserAgentFields().a, 'u');
      process.env['COPILOT_CLI'] = '\u3000';
      process.env['AGENT'] = '\u0085';
      assert.strictEqual(internals.officialUserAgentFields().a, 'u');
      process.env['COPILOT_CLI'] = '\uFEFF';
      assert.strictEqual(internals.officialUserAgentFields().a, 'x');
      delete process.env['COPILOT_CLI'];
      process.env['AGENT'] = 'anything';
      assert.strictEqual(internals.officialUserAgentFields().a, 'g');

      delete process.env['AGENT'];
      process.env['QODER_CLI'] = '1';
      process.env['QODERCN_CLI'] = '1';
      process.env['COPILOT_CLI'] = '0';
      assert.strictEqual(internals.officialUserAgentFields().a, 'r,x');

      process.env['COPILOT_CLI'] = '1';
      process.env['CLAUDE_CODE'] = '1';
      process.env['QWENWORK_BASE_URL'] = 'x';
      assert.strictEqual(internals.officialUserAgentFields().a, 'b,r,x,y');

      Object.keys(process.env).forEach((key) => { delete process.env[key]; });
      process.env['QWENWORK_BASE_URL'] = '   ';
      process.env['AGENT'] = '  ';
      assert.strictEqual(internals.officialUserAgentFields().a, 'u');
      process.env['AGENT'] = 'my-agent';
      assert.strictEqual(internals.officialUserAgentFields().a, 'g');
      delete process.env['AGENT'];
      process.env['QODER_AGENT'] = '1';
      process.env['CURSOR_AGENT'] = '1';
      assert.strictEqual(internals.officialUserAgentFields().a, 'c,q');
      delete process.env['QODER_AGENT'];
      delete process.env['CURSOR_AGENT'];
      process.env['CODEX_SHELL'] = '1';
      process.env['CODEX_SANDBOX'] = '1';
      assert.strictEqual(internals.officialUserAgentFields().a, 'd');
      delete process.env['CODEX_SHELL'];
      delete process.env['CODEX_SANDBOX'];
      process.env['QODER_CLI'] = '1';
      process.env['AGENT'] = 'my-agent';
      assert.strictEqual(internals.officialUserAgentFields().a, 'r');
      delete process.env['QODER_CLI'];
      delete process.env['AGENT'];
      ['0', 'true', '1', ' 1 '].forEach((value) => {
        process.env['ALIBABA_CLOUD_OPEN_AGENT'] = value;
        assert.strictEqual(internals.officialUserAgentFields().a, 'n', value);
      });
      delete process.env['ALIBABA_CLOUD_OPEN_AGENT'];
      process.env['COPILOT_CLI'] = 'true';
      assert.strictEqual(internals.officialUserAgentFields().a, 'x');
      process.env['COPILOT_CLI'] = '2';
      assert.strictEqual(internals.officialUserAgentFields().a, 'x');
      process.env['COPILOT_CLI'] = '1';
      assert.strictEqual(internals.officialUserAgentFields().a, 'x');
      process.env['COPILOT_CLI'] = '   ';
      assert.strictEqual(internals.officialUserAgentFields().a, 'u');
      delete process.env['COPILOT_CLI'];
      process.env['QODER_WORK_INTEGRATION_PRODUCT'] = '1';
      assert.strictEqual(internals.officialUserAgentFields().a, 'u');
      process.env['AGENT'] = 'my-agent';
      assert.strictEqual(internals.officialUserAgentFields().a, 'g');
      delete process.env['AGENT'];
      delete process.env['QODER_WORK_INTEGRATION_PRODUCT'];
      process.env['QWENWORK_BASE_URL'] = 'https://qwen';
      process.env['QODERWORK_EXECUTION_ENV'] = 'prod';
      assert.strictEqual(internals.officialUserAgentFields().a, 'y');
    } finally {
      Object.keys(process.env).forEach((key) => { delete process.env[key]; });
      Object.keys(saved).forEach((key) => {
        if (saved[key] !== undefined) {
          process.env[key] = saved[key];
        }
      });
    }
  });

  it('applyUserAgent preserves rewrites and falls back', () => {
    const apply = (headers: any, clientValue: any, configured: any, disable: any,
      asyncCall: any, credential: any, authType: any) =>
      internals.applyUserAgent(headers, clientValue, configured, disable, asyncCall, credential, authType);

    apply(null, 'caller', 'configured', false, 'n', undefined, 'AK');

    const plain: any = {};
    apply(plain, 'plain-client', 'configured', false, 'n', undefined, 'AK');
    assert.ok(plain['user-agent'].endsWith(' acuc/0.1 (configured)'));

    const withCaller: any = { 'User-Agent': 'request-caller' };
    apply(withCaller, 'client', 'configured', false, 'n', undefined, 'AK');
    assert.ok(withCaller['User-Agent'].indexOf('acuc/0.1 (request-caller)') !== -1);
    assert.strictEqual(withCaller['user-agent'], undefined);

    const invalid: any = { 'uSeR-aGeNt': 'bad\tcaller' };
    apply(invalid, 'client', 'configured', false, 'n', undefined, 'AK');
    assert.ok(invalid['uSeR-aGeNt'].indexOf('acuc/0.1 (configured)') !== -1);

    const builtValue = DEFAULT + BLOCK;
    const built: any = { 'user-agent': builtValue };
    apply(built, builtValue, 'caller-raw', false, 'n', undefined, 'AK');
    assert.ok(built['user-agent'].indexOf('acuc/0.1 (caller-raw)') !== -1);

    const disabledCaller: any = { 'user-agent': 'request-caller' };
    apply(disabledCaller, 'client', 'configured', true, 'n', undefined, 'AK');
    assert.strictEqual(disabledCaller['user-agent'], DEFAULT + ' request-caller');

    const disabledClient: any = {};
    apply(disabledClient, 'client', 'configured', true, 'n', undefined, 'AK');
    assert.strictEqual(disabledClient['user-agent'], 'client');

    const withProvider: any = {
      'x-acs-credentials-provider': 'cli_profile/static_ak',
      'User-Agent': 'request-caller',
    };
    apply(withProvider, 'client', 'caller', false, 'n',
      { getType: () => 'access_key' }, 'AK');
    assert.ok(withProvider['User-Agent'].indexOf('cp=u,a') !== -1, withProvider['User-Agent']);
    assert.ok(withProvider['User-Agent'].indexOf('cp=c,a') === -1, withProvider['User-Agent']);

    const anonymous: any = { 'User-Agent': 'request-caller' };
    apply(anonymous, 'client', 'configured', false, 'n',
      { getType: () => 'access_key' }, 'Anonymous');
    assert.ok(anonymous['User-Agent'].indexOf('cp=n') !== -1, anonymous['User-Agent']);
    assert.ok(anonymous['User-Agent'].indexOf('cp=p') === -1, anonymous['User-Agent']);

    const anonymousBearer: any = { Authorization: 'Bearer caller-token', 'User-Agent': 'request-caller' };
    apply(anonymousBearer, 'client', 'configured', false, 'n', undefined, 'Anonymous');
    assert.ok(anonymousBearer['User-Agent'].indexOf('cp=u,b') !== -1, anonymousBearer['User-Agent']);

    const anonymousIdToken: any = { 'x-acs-zero-trust-idtoken': 'id-token', 'User-Agent': 'request-caller' };
    apply(anonymousIdToken, 'client', 'configured', false, 'n', undefined, 'Anonymous');
    assert.ok(anonymousIdToken['User-Agent'].indexOf('cp=u,d') !== -1, anonymousIdToken['User-Agent']);

    const broken: any = { 'User-Agent': 'request-caller' };
    apply(broken, 'client', 'configured', false, 'n',
      { getType: () => { throw new Error('boom'); } }, 'AK');
    assert.ok(broken['User-Agent'].indexOf('cp=u') !== -1);
  });
});

describe('snapshot contract helpers', () => {
  it('reads the credential snapshot type and path', () => {
    assert.strictEqual(UserAgent.credentialSnapshotType({ type: 'access_key' }), 'access_key');
    assert.strictEqual(UserAgent.credentialSnapshotType(null), '');
    assert.strictEqual(UserAgent.credentialModelPath({ credentialPath: 'p,t' }), 'p,t');
    assert.strictEqual(UserAgent.credentialModelPath(null), '');
  });

  it('acquires the credential once and wraps the signing model', async () => {
    let calls = 0;
    const model = { type: 'sts', credentialPath: 'p,o,w,t,r,t', accessKeyId: 'ak', accessKeySecret: 'sk', securityToken: 'st' };
    const credential: any = { getCredential: async () => { calls++; return model; } };
    const snapshot: any = await UserAgent.credentialSnapshot(credential, 'AK');
    assert.strictEqual(calls, 1);
    assert.notStrictEqual(snapshot, credential);
    assert.strictEqual(UserAgent.credentialSnapshotType(snapshot), 'sts');
    assert.strictEqual(UserAgent.credentialModelPath(snapshot), 'p,o,w,t,r,t');
    assert.strictEqual(await snapshot.getCredential(), model);
    assert.strictEqual(snapshot.getType(), 'sts');
  });

  it('keeps null and anonymous credentials untouched', async () => {
    assert.strictEqual(await UserAgent.credentialSnapshot(null as any, 'AK'), null);
    const credential: any = { type: 'sts' };
    assert.strictEqual(await UserAgent.credentialSnapshot(credential, 'Anonymous'), credential);
  });

  it('accepts the DSL string credential type', () => {
    assert.strictEqual((UserAgent as any).credentialTypeForAuthType({}, 'AK', 'sts'), 'sts');
    assert.strictEqual((UserAgent as any).credentialTypeForAuthType({}, 'Anonymous', ''), 'anonymous');
  });

  it('writes one canonical header and builds a snapshot value', () => {
    const headers: any = { 'user-agent': 'caller-ua' };
    UserAgent.applyUserAgentForAuthTypeWithSnapshot(headers, 'configured', false, 'n', 'AK', 'access_key', 'p,t');
    assert.strictEqual(Object.keys(headers).length, 1);
    assert.ok(headers['user-agent'].includes('cp=p,t'), headers['user-agent']);
    assert.ok(headers['user-agent'].includes('acuc/0.1 (caller-ua)'), headers['user-agent']);

    const value = (UserAgent as any).getUserAgentValueWithSnapshot('configured', false, 'n', 'sts', 'p,t');
    assert.ok(value.includes('cp=p,t'), value);
    assert.ok(value.includes('acuc/0.1 (configured)'), value);
  });

  it('adds request metadata without changing caller or credential handling', () => {
    const headers: any = { 'User-Agent': 'caller-ua' };
    UserAgent.applyUserAgentForAuthTypeWithSnapshot(headers, 'configured', false, 'a', 'AK', 'sts', 'p,t', 'l', '2.3.4');
    assert.strictEqual(Object.keys(headers).length, 1);
    assert.ok(headers['User-Agent'].includes(' acua/1.0.0 ('), headers['User-Agent']);
    assert.ok(headers['User-Agent'].includes('ac=y'), headers['User-Agent']);
    assert.ok(headers['User-Agent'].includes('cp=p,t'), headers['User-Agent']);
    assert.ok(headers['User-Agent'].includes('ep=l'), headers['User-Agent']);
    assert.ok(headers['User-Agent'].includes('pv=2.3.4'), headers['User-Agent']);
    assert.ok(headers['User-Agent'].includes('acuc/0.1 (caller-ua)'), headers['User-Agent']);
  });
});
