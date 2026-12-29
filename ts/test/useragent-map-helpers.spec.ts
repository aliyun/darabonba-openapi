'use strict';

import 'mocha';
import assert from 'assert';
import * as $SPI from '@alicloud/gateway-spi';
import UserAgent from '../src/internal/useragent';

describe('UserAgent AttributeMap helpers', () => {
  it('copies containers while preserving missing, null and empty maps', () => {
    const missing = new $SPI.AttributeMap({});
    const missingCopy = UserAgent.copyAttributeMap(missing);
    assert.strictEqual(missingCopy.key, undefined);
    assert.strictEqual(missingCopy.attributes, undefined);

    const nullMaps = new $SPI.AttributeMap({});
    nullMaps.key = null;
    nullMaps.attributes = null;
    const nullCopy = UserAgent.copyAttributeMap(nullMaps);
    assert.strictEqual(nullCopy.key, null);
    assert.strictEqual(nullCopy.attributes, null);

    const empty = new $SPI.AttributeMap({ key: {}, attributes: {} });
    const emptyCopy = UserAgent.copyAttributeMap(empty);
    assert.deepStrictEqual(emptyCopy.key, {});
    assert.deepStrictEqual(emptyCopy.attributes, {});
    assert.notStrictEqual(emptyCopy.key, empty.key);
    assert.notStrictEqual(emptyCopy.attributes, empty.attributes);

    const source = new $SPI.AttributeMap({
      key: { value: 'original' },
      attributes: { value: 'original' },
    });
    const copied = UserAgent.copyAttributeMap(source);
    copied.key['value'] = 'changed';
    copied.key['added'] = 'new';
    copied.attributes['value'] = 'changed';
    assert.strictEqual(source.key['value'], 'original');
    assert.strictEqual(source.key['added'], undefined);
    assert.strictEqual(source.attributes['value'], 'original');
  });

  it('merges key and attribute changes without writing endpointSource', () => {
    const source = new $SPI.AttributeMap({
      key: {
        endpointSource: 'l', modified: 'old', deleted: 'remove', unchanged: 'same',
      },
      attributes: { modified: 'old', deleted: 'remove', unchanged: 'same' },
    });
    const before = UserAgent.copyAttributeMap(source);
    const request = UserAgent.copyAttributeMap(source);
    request.key['endpointSource'] = 'p';
    request.key['modified'] = 'new';
    request.key['added'] = 'added';
    delete request.key['deleted'];
    request.attributes['modified'] = 'new';
    request.attributes['added'] = 'added';
    delete request.attributes['deleted'];

    UserAgent.mergeAttributeMap(source, before, request);
    assert.strictEqual(source.key['endpointSource'], 'l');
    assert.strictEqual(source.key['modified'], 'new');
    assert.strictEqual(source.key['added'], 'added');
    assert.strictEqual(Object.prototype.hasOwnProperty.call(source.key, 'deleted'), false);
    assert.strictEqual(source.key['unchanged'], 'same');
    assert.strictEqual(source.attributes['modified'], 'new');
    assert.strictEqual(source.attributes['added'], 'added');
    assert.strictEqual(Object.prototype.hasOwnProperty.call(source.attributes, 'deleted'), false);
    assert.strictEqual(source.attributes['unchanged'], 'same');
  });

  it('handles missing maps during merge and attribute deletion', () => {
    const source = new $SPI.AttributeMap({});
    const before = new $SPI.AttributeMap({});
    const emptyRequest = new $SPI.AttributeMap({});
    UserAgent.mergeAttributeMap(source, before, emptyRequest);
    assert.deepStrictEqual(source.key, {});
    assert.strictEqual(source.attributes, undefined);

    const withValues = new $SPI.AttributeMap({
      key: { endpointSource: 's', added: 'new' },
      attributes: { added: 'new' },
    });
    UserAgent.mergeAttributeMap(source, before, withValues);
    assert.strictEqual(source.key['endpointSource'], undefined);
    assert.strictEqual(source.key['added'], 'new');
    assert.deepStrictEqual(source.attributes, { added: 'new' });

    const afterValues = UserAgent.copyAttributeMap(source);
    const removed = new $SPI.AttributeMap({ key: {}, attributes: {} });
    UserAgent.mergeAttributeMap(source, afterValues, removed);
    assert.deepStrictEqual(source.key, {});
    assert.deepStrictEqual(source.attributes, {});
  });

  it('treats null metadata as absent', () => {
    const headers = {};
    UserAgent.applyUserAgentForAuthTypeWithSnapshot(
      headers, '', false, 'n', 'Anonymous', undefined, undefined, null, null);
    assert.ok(headers['user-agent'].includes('acua/0.5.0'));
    assert.strictEqual(headers['user-agent'].includes('acua/1.0.0'), false);
  });
});
