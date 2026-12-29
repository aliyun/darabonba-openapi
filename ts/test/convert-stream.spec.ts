import * as $dara from '@darabonba/typescript';
import assert from 'assert';
import { EventEmitter } from 'events';
import 'mocha';
import { Readable } from 'stream';
import Client, { OpenApiRequest } from '../src/utils';

class InnerModel extends $dara.Model {
  data?: string;
  stream?: Readable;
  payload?: any;
  static names(): { [key: string]: string } {
    return {
      data: 'data',
      stream: 'stream',
      payload: 'payload',
    };
  }

  static types(): { [key: string]: any } {
    return {
      data: 'string',
      stream: 'Readable',
      payload: 'any',
    };
  }

  constructor(map?: { [key: string]: any }) {
    super(map);
  }
}

class PrivateStateModel extends $dara.Model {
  #label: string = 'initial';
  data?: string;
  stream?: Readable;
  static names(): { [key: string]: string } {
    return { data: 'data', stream: 'stream' };
  }

  static types(): { [key: string]: any } {
    return { data: 'string', stream: 'Readable' };
  }

  setLabel(value: string): void {
    this.#label = value;
  }

  readLabel(): string {
    return this.#label;
  }

  constructor(map?: { [key: string]: any }) {
    super(map);
  }
}

class RequiresLabelModel extends PrivateStateModel {
  constructor(label: string) {
    super();
    if (typeof label !== 'string') {
      throw new TypeError('expected label string');
    }
    this.setLabel(label);
  }
}

// Fields are intentionally same-named on source and destination so that the
// conversion cannot "pass" only because a key lookup misses.
class ArrayBodyModel extends $dara.Model {
  body?: string[];
  static names(): { [key: string]: string } {
    return { body: 'body' };
  }

  static types(): { [key: string]: any } {
    return { body: { type: 'array', itemType: 'string' } };
  }

  constructor(map?: { [key: string]: any }) {
    super(map);
  }
}

class MapBodyModel extends $dara.Model {
  body?: { [key: string]: any };
  static names(): { [key: string]: string } {
    return { body: 'body' };
  }

  static types(): { [key: string]: any } {
    return { body: { type: 'map', keyType: 'string', valueType: 'any' } };
  }

  constructor(map?: { [key: string]: any }) {
    super(map);
  }
}

class OrderedModel extends $dara.Model {
  a?: number;
  b?: number;
  static names(): { [key: string]: string } {
    return { a: 'a', b: 'b' };
  }

  static types(): { [key: string]: any } {
    return { a: 'number', b: 'number' };
  }
}

class OuterModel extends $dara.Model {
  inner?: InnerModel;
  innerB?: InnerModel;
  items?: InnerModel[];
  entries?: { [key: string]: InnerModel };
  entriesB?: { [key: string]: InnerModel };
  streams?: Readable[];
  streamMap?: { [key: string]: Readable };
  anyItems?: any[];
  anyEntries?: { [key: string]: any };
  nestedStreams?: Readable[][];
  primitiveItems?: string[];
  primitiveEntries?: { [key: string]: string };
  payload?: any;
  payloadB?: any;
  label?: string;
  static names(): { [key: string]: string } {
    return {
      inner: 'inner',
      innerB: 'innerB',
      items: 'items',
      entries: 'entries',
      entriesB: 'entriesB',
      streams: 'streams',
      streamMap: 'streamMap',
      anyItems: 'anyItems',
      anyEntries: 'anyEntries',
      nestedStreams: 'nestedStreams',
      primitiveItems: 'primitiveItems',
      primitiveEntries: 'primitiveEntries',
      payload: 'payload',
      payloadB: 'payloadB',
      label: 'label',
    };
  }

  static types(): { [key: string]: any } {
    return {
      inner: InnerModel,
      innerB: InnerModel,
      items: { type: 'array', itemType: InnerModel },
      entries: { type: 'map', keyType: 'string', valueType: InnerModel },
      entriesB: { type: 'map', keyType: 'string', valueType: InnerModel },
      streams: { type: 'array', itemType: 'Readable' },
      streamMap: { type: 'map', keyType: 'string', valueType: 'Readable' },
      anyItems: { type: 'array', itemType: 'any' },
      anyEntries: { type: 'map', keyType: 'string', valueType: 'any' },
      nestedStreams: { type: 'array', itemType: { type: 'array', itemType: 'Readable' } },
      primitiveItems: { type: 'array', itemType: 'string' },
      primitiveEntries: { type: 'map', keyType: 'string', valueType: 'string' },
      payload: 'any',
      payloadB: 'any',
      label: 'string',
    };
  }

  constructor(map?: { [key: string]: any }) {
    super(map);
  }
}

function collect(stream: Readable): Promise<string[]> {
  return new Promise((resolve, reject) => {
    const chunks: string[] = [];
    stream.on('data', (chunk) => chunks.push(chunk.toString()));
    stream.on('end', () => resolve(chunks));
    stream.on('error', reject);
  });
}

describe('Utils.convert stream exclusion', function () {
  it('does not copy OpenApiRequest.stream but keeps body', async function () {
    const source = new OpenApiRequest();
    source.body = { k: 'v' };
    const sourceStream = Readable.from(['demo']);
    source.stream = sourceStream;

    const destination = new OpenApiRequest();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.body, { k: 'v' });
    assert.strictEqual(destination.stream, undefined);
    assert.notStrictEqual(destination.stream, sourceStream);

    // The source stream must remain unconsumed and fully readable.
    const chunks = await collect(sourceStream);
    assert.deepStrictEqual(chunks, ['demo']);
  });

  it('does not copy readable inside a nested model', function () {
    const source = new OuterModel();
    source.label = 'keep';
    source.inner = new InnerModel();
    source.inner.data = 'inner-data';
    source.inner.stream = Readable.from(['nested']);

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.label, 'keep');
    assert.ok(destination.inner);
    assert.strictEqual(destination.inner.data, 'inner-data');
    assert.strictEqual(destination.inner.stream, undefined);
  });

  it('does not copy readable inside array<model>', async function () {
    const source = new OuterModel();
    const itemA = new InnerModel();
    itemA.data = 'a';
    itemA.stream = Readable.from(['a']);
    const itemB = new InnerModel();
    itemB.data = 'b';
    itemB.stream = Readable.from(['b']);
    const unexpectedStream = Readable.from(['unexpected-array']);
    source.items = [itemA, itemB, unexpectedStream as any];

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.ok(Array.isArray(destination.items));
    assert.strictEqual(destination.items.length, 2);
    assert.strictEqual(destination.items[0].data, 'a');
    assert.strictEqual(destination.items[0].stream, undefined);
    assert.strictEqual(destination.items[1].data, 'b');
    assert.strictEqual(destination.items[1].stream, undefined);
    assert.strictEqual(source.items[2], unexpectedStream);
    assert.deepStrictEqual(await collect(unexpectedStream), ['unexpected-array']);
  });

  it('does not copy readable inside map<model>', async function () {
    const source = new OuterModel();
    const entry = new InnerModel();
    entry.data = 'mapped';
    entry.stream = Readable.from(['m']);
    const unexpectedStream = Readable.from(['unexpected-map']);
    source.entries = { key: entry, unexpected: unexpectedStream as any };

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.ok(destination.entries);
    assert.deepStrictEqual(Object.keys(destination.entries), ['key']);
    assert.strictEqual(destination.entries['key'].data, 'mapped');
    assert.strictEqual(destination.entries['key'].stream, undefined);
    assert.strictEqual(source.entries.unexpected, unexpectedStream);
    assert.deepStrictEqual(await collect(unexpectedStream), ['unexpected-map']);
  });

  it('preserves explicit null and undefined entries in typed Model collections', function () {
    for (const empty of [null, undefined]) {
      const source = new OuterModel();
      const ordinary = new InnerModel();
      ordinary.data = 'ordinary';
      source.items = [empty, ordinary] as any;
      source.entries = { empty, ordinary } as any;

      const destination = new OuterModel();
      assert.doesNotThrow(() => Client.convert(source, destination));

      assert.strictEqual(destination.items[0] instanceof InnerModel, true);
      assert.strictEqual(destination.items[0].data, undefined);
      assert.strictEqual(destination.items[1].data, 'ordinary');
      assert.strictEqual(destination.entries.empty instanceof InnerModel, true);
      assert.strictEqual(destination.entries.empty.data, undefined);
      assert.strictEqual(destination.entries.ordinary.data, 'ordinary');
      assert.strictEqual(source.items[0], empty);
      assert.strictEqual(source.entries.empty, empty);
    }
  });

  it('keeps top-level null and undefined Model sources as a no-op', function () {
    for (const empty of [null, undefined]) {
      const destination = new InnerModel();
      destination.data = 'prefilled';

      assert.doesNotThrow(() => Client.convert(empty as any, destination));
      assert.strictEqual(destination.data, 'prefilled');
    }
  });

  it('converts array<readable> and map<readable> fields to empty collections', async function () {
    const source = new OuterModel();
    const streamX = Readable.from(['x']);
    const streamY = Readable.from(['y']);
    const streamZ = Readable.from(['z']);
    source.streams = [streamX, streamY];
    source.streamMap = { k: streamZ };

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.streams, []);
    assert.deepStrictEqual(destination.streamMap, {});
    assert.strictEqual(source.streams[0], streamX);
    assert.strictEqual(source.streamMap.k, streamZ);
    assert.deepStrictEqual(await collect(streamX), ['x']);
    assert.deepStrictEqual(await collect(streamY), ['y']);
    assert.deepStrictEqual(await collect(streamZ), ['z']);
  });

  it('preserves null while filtering typed readable collections', async function () {
    const source = new OuterModel();
    const arrayStream = Readable.from(['null-array']);
    const mapStream = Readable.from(['null-map']);
    source.streams = [null, arrayStream];
    source.streamMap = { absent: null, stream: mapStream };

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.streams, [null]);
    assert.deepStrictEqual(destination.streamMap, { absent: null });
    assert.strictEqual(source.streams[1], arrayStream);
    assert.strictEqual(source.streamMap.stream, mapStream);
    assert.deepStrictEqual(await collect(arrayStream), ['null-array']);
    assert.deepStrictEqual(await collect(mapStream), ['null-map']);
  });

  it('does not copy a readable held by an untyped field', function () {
    const source = new OuterModel();
    source.payload = Readable.from(['payload']);

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload, undefined);
  });

  it('recursively excludes streams from an untyped body without changing the source', async function () {
    const source = new OpenApiRequest();
    const fileStream = Readable.from(['file']);
    const listStream = Readable.from(['list']);
    const body: any = { k: 'v', file: fileStream, list: [listStream, 'y'], nil: null };
    source.body = body;

    const destination = new OpenApiRequest();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.body, { k: 'v', list: ['y'], nil: null });
    assert.strictEqual(body.file, fileStream);
    assert.strictEqual(body.list[0], listStream);
    assert.strictEqual(body.list.length, 2);
    assert.deepStrictEqual(await collect(fileStream), ['file']);
    assert.deepStrictEqual(await collect(listStream), ['list']);
  });

  it('removes stream elements and values from array<any> and map<any>', async function () {
    const source = new OuterModel();
    const itemStream = Readable.from(['item']);
    const entryStream = Readable.from(['entry']);
    source.anyItems = [itemStream, 'y', null];
    source.anyEntries = { s: entryStream, a: '1', nil: null };

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.anyItems, ['y', null]);
    assert.deepStrictEqual(destination.anyEntries, { a: '1', nil: null });
    assert.strictEqual(source.anyItems[0], itemStream);
    assert.strictEqual(source.anyEntries.s, entryStream);
    assert.deepStrictEqual(await collect(itemStream), ['item']);
    assert.deepStrictEqual(await collect(entryStream), ['entry']);
  });

  it('recursively handles nested readable arrays', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['nested-array']);
    source.nestedStreams = [[sourceStream]];

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.nestedStreams, [[]]);
    assert.strictEqual(source.nestedStreams[0][0], sourceStream);
    assert.deepStrictEqual(await collect(sourceStream), ['nested-array']);
  });

  it('keeps a stream-free Model instance and its private state intact', function () {
    const source = new OuterModel();
    const payload = new PrivateStateModel();
    payload.data = 'ordinary field';
    payload.setLabel('kept');
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload, payload);
    assert.strictEqual(destination.payload.readLabel(), 'kept');
    assert.strictEqual(destination.payload.data, 'ordinary field');
  });

  it('converts a streamed Model to plain data without resetting its source state', async function () {
    const source = new OuterModel();
    const payload = new PrivateStateModel();
    const sourceStream = Readable.from(['model']);
    payload.data = 'keep';
    payload.setLabel('source value');
    payload.stream = sourceStream;
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload instanceof PrivateStateModel, false);
    assert.strictEqual(typeof destination.payload.readLabel, 'undefined');
    assert.deepStrictEqual(destination.payload, { data: 'keep' });
    assert.strictEqual(payload.readLabel(), 'source value');
    assert.strictEqual(payload.stream, sourceStream);
    assert.deepStrictEqual(await collect(sourceStream), ['model']);
  });

  it('recognizes Models through indirect prototypes without changing opaque Model behavior', async function () {
    const source = new OuterModel();
    const plain = new PrivateStateModel();
    Object.setPrototypeOf(plain, Object.create(PrivateStateModel.prototype));
    plain.data = 'plain';
    plain.setLabel('plain state');
    const streamed = new PrivateStateModel();
    Object.setPrototypeOf(streamed, Object.create(PrivateStateModel.prototype));
    const sourceStream = Readable.from(['indirect-model']);
    streamed.data = 'keep';
    streamed.setLabel('streamed state');
    streamed.stream = sourceStream;
    source.payload = plain;
    source.payloadB = streamed;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload, plain);
    assert.strictEqual(destination.payload.readLabel(), 'plain state');
    assert.strictEqual(streamed instanceof PrivateStateModel, true);
    assert.strictEqual(destination.payloadB instanceof PrivateStateModel, false);
    assert.deepStrictEqual(destination.payloadB, { data: 'keep' });
    assert.strictEqual(streamed.readLabel(), 'streamed state');
    assert.strictEqual(streamed.stream, sourceStream);
    assert.deepStrictEqual(await collect(sourceStream), ['indirect-model']);
  });

  it('does not invoke a streamed Model constructor with fabricated arguments', async function () {
    const source = new OuterModel();
    const payload = new RequiresLabelModel('source value');
    const sourceStream = Readable.from(['constructor']);
    payload.data = 'keep';
    payload.stream = sourceStream;
    source.payload = payload;

    const destination = new OuterModel();
    assert.doesNotThrow(() => Client.convert(source, destination));

    assert.deepStrictEqual(destination.payload, { data: 'keep' });
    assert.strictEqual(payload.readLabel(), 'source value');
    assert.strictEqual(payload.stream, sourceStream);
    assert.deepStrictEqual(await collect(sourceStream), ['constructor']);
  });

  it('handles circular untyped data while removing streams', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['circular']);
    const payload: any = { name: 'keep' };
    payload.self = payload;
    payload.list = [sourceStream, payload];
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload.name, 'keep');
    assert.strictEqual(destination.payload.self, destination.payload);
    assert.strictEqual(destination.payload.list.length, 1);
    assert.strictEqual(destination.payload.list[0], destination.payload);
    assert.strictEqual(payload.self, payload);
    assert.strictEqual(payload.list[0], sourceStream);
    assert.strictEqual(payload.list.length, 2);
    assert.deepStrictEqual(await collect(sourceStream), ['circular']);
  });

  it('keeps Buffer, Date, and EventEmitter values intact inside plain objects', function () {
    const source = new OuterModel();
    const buffer = Buffer.from('demo');
    const date = new Date('2026-12-24T00:00:00.000Z');
    const emitter = new EventEmitter();
    source.payload = { buffer, date, emitter };

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload.buffer, buffer);
    assert.strictEqual(destination.payload.date, date);
    assert.strictEqual(destination.payload.emitter, emitter);
  });

  it('snapshots a regular accessor once as a data property while filtering streams', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['accessor']);
    let calls = 0;
    const payload: any = { stream: sourceStream };
    Object.defineProperty(payload, 'computed', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return 'computed';
      },
    });
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(calls, 1);
    assert.strictEqual(destination.payload.stream, undefined);
    assert.strictEqual(Object.getOwnPropertyDescriptor(destination.payload, 'computed').get, undefined);
    assert.strictEqual(destination.payload.computed, 'computed');
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(sourceStream), ['accessor']);
  });

  it('snapshots an own constructor getter without using it for Model classification', async function () {
    const source = new OuterModel();
    const regularStream = Readable.from(['constructor-regular']);
    const dynamicStream = Readable.from(['constructor-dynamic']);
    let calls = 0;
    const payload: any = { regular: regularStream };
    Object.defineProperty(payload, 'constructor', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? 'ordinary' : dynamicStream;
      },
    });
    source.payload = payload;

    const destination = new OuterModel();
    assert.doesNotThrow(() => Client.convert(source, destination));

    assert.strictEqual(calls, 1);
    assert.strictEqual(destination.payload.regular, undefined);
    assert.strictEqual(destination.payload.constructor, 'ordinary');
    assert.strictEqual(destination.payload.constructor, 'ordinary');
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(regularStream), ['constructor-regular']);
    assert.deepStrictEqual(await collect(dynamicStream), ['constructor-dynamic']);
  });

  it('does not execute a throwing constructor getter during Model classification', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['constructor-error']);
    let calls = 0;
    const payload: any = { stream: sourceStream };
    Object.defineProperty(payload, 'constructor', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        throw new Error('constructor getter failed');
      },
    });
    source.payload = payload;

    const destination = new OuterModel();
    assert.doesNotThrow(() => Client.convert(source, destination));

    assert.strictEqual(calls, 1);
    assert.strictEqual(destination.payload.stream, undefined);
    assert.throws(() => destination.payload.constructor, /constructor getter failed/);
    assert.strictEqual(calls, 2);
    assert.deepStrictEqual(await collect(sourceStream), ['constructor-error']);
  });

  it('keeps Date identity without executing an own throwing constructor getter', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['date-constructor']);
    const date = new Date(0);
    let calls = 0;
    Object.defineProperty(date, 'constructor', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        throw new Error('date constructor getter failed');
      },
    });
    source.payload = { date, stream: sourceStream };

    const destination = new OuterModel();
    assert.doesNotThrow(() => Client.convert(source, destination));

    assert.strictEqual(destination.payload.date, date);
    assert.strictEqual(destination.payload.stream, undefined);
    assert.strictEqual(calls, 0);
    assert.deepStrictEqual(await collect(sourceStream), ['date-constructor']);
  });

  it('shares getter snapshots across fields in one public convert call', async function () {
    const source = new OuterModel();
    const dynamicStream = Readable.from(['shared-getter']);
    let calls = 0;
    const shared: any = {};
    Object.defineProperty(shared, 'value', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? 'ordinary' : dynamicStream;
      },
    });
    source.payload = shared;
    source.payloadB = shared;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload.value, 'ordinary');
    assert.strictEqual(destination.payloadB.value, 'ordinary');
    assert.notStrictEqual(destination.payload, destination.payloadB);
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(dynamicStream), ['shared-getter']);
  });

  it('snapshots own Model field getters across typed branches', async function () {
    const source = new OuterModel();
    const dynamicStream = Readable.from(['model-own-getter']);
    const shared = new InnerModel();
    let calls = 0;
    Object.defineProperty(shared, 'payload', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? 'ordinary' : dynamicStream;
      },
    });
    source.inner = shared;
    source.innerB = shared;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.inner.payload, 'ordinary');
    assert.strictEqual(destination.innerB.payload, 'ordinary');
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(dynamicStream), ['model-own-getter']);
  });

  it('preserves own Model getter errors without rereading the accessor', function () {
    const source = new OuterModel();
    const shared = new InnerModel();
    const expected = new Error('model getter failed');
    let calls = 0;
    Object.defineProperty(shared, 'payload', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        throw expected;
      },
    });
    source.inner = shared;

    assert.throws(() => Client.convert(source, new OuterModel()), (actual) => {
      assert.strictEqual(actual, expected);
      return true;
    });
    assert.strictEqual(calls, 1);
  });

  it('samples source Model getters in source property order', function () {
    const source = new OrderedModel();
    const accesses: string[] = [];
    Object.defineProperties(source, {
      b: {
        configurable: true,
        enumerable: true,
        get: () => accesses.push('b'),
      },
      a: {
        configurable: true,
        enumerable: true,
        get: () => accesses.push('a'),
      },
    });

    const destination = new OrderedModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(accesses, ['b', 'a']);
    assert.strictEqual(destination.a, 2);
    assert.strictEqual(destination.b, 1);
  });

  it('reads all same-layer source fields before updating the target', function () {
    const source = new OrderedModel();
    source.a = 42;
    const expected = new Error('ordered getter failed');
    let calls = 0;
    Object.defineProperty(source, 'b', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        throw expected;
      },
    });
    const destination = new OrderedModel();
    destination.a = -1;
    destination.b = -2;

    assert.throws(() => Client.convert(source, destination), (actual) => {
      assert.strictEqual(actual, expected);
      return true;
    });
    assert.strictEqual(calls, 1);
    assert.strictEqual(destination.a, -1);
    assert.strictEqual(destination.b, -2);
  });

  it('shares map entry getter snapshots across typed, any, and ordinary object paths', async function () {
    const source = new OuterModel();
    const dynamicStream = Readable.from(['map-entry-getter']);
    const entry = new InnerModel();
    entry.data = 'first';
    const shared: any = {};
    let calls = 0;
    Object.defineProperty(shared, 'entry', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? entry : dynamicStream;
      },
    });
    source.entries = shared;
    source.entriesB = shared;
    source.anyEntries = shared;
    source.payload = shared;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.entries.entry.data, 'first');
    assert.strictEqual(destination.entriesB.entry.data, 'first');
    assert.strictEqual(destination.anyEntries.entry, entry);
    assert.strictEqual(destination.payload.entry, entry);
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(dynamicStream), ['map-entry-getter']);
  });

  it('shares getter snapshots through typed property, array, and map recursion', async function () {
    const source = new OuterModel();
    const dynamicStream = Readable.from(['typed-recursion-getter']);
    let calls = 0;
    const shared: any = {};
    Object.defineProperty(shared, 'value', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? 'ordinary' : dynamicStream;
      },
    });
    const typed = () => {
      const value = new InnerModel();
      value.payload = shared;
      return value;
    };
    source.inner = typed();
    source.innerB = typed();
    source.items = [typed(), typed()];
    source.entries = { first: typed(), second: typed() };

    const destination = new OuterModel();
    Client.convert(source, destination);

    const outputs = [
      destination.inner,
      destination.innerB,
      ...destination.items,
      destination.entries.first,
      destination.entries.second,
    ];
    outputs.forEach((output) => assert.strictEqual(output.payload.value, 'ordinary'));
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(dynamicStream), ['typed-recursion-getter']);
  });

  it('does not reuse getter snapshots across separate public convert calls', async function () {
    const source = new OuterModel();
    const dynamicStream = Readable.from(['separate-calls']);
    let calls = 0;
    const shared: any = {};
    Object.defineProperty(shared, 'value', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? 'ordinary' : dynamicStream;
      },
    });
    source.payload = shared;

    const first = new OuterModel();
    const second = new OuterModel();
    Client.convert(source, first);
    Client.convert(source, second);

    assert.strictEqual(first.payload.value, 'ordinary');
    assert.deepStrictEqual(second.payload, {});
    assert.strictEqual(calls, 2);
    assert.deepStrictEqual(await collect(dynamicStream), ['separate-calls']);
  });

  it('removes an accessor whose value is a Readable without consuming it', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['getter-stream']);
    const payload: any = { keep: 'value' };
    Object.defineProperty(payload, 'file', {
      configurable: true,
      enumerable: true,
      get: () => sourceStream,
    });
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.payload, { keep: 'value' });
    assert.strictEqual(payload.file, sourceStream);
    assert.deepStrictEqual(await collect(sourceStream), ['getter-stream']);
  });

  it('uses one snapshot when an object getter changes from ordinary data to a stream', async function () {
    const source = new OuterModel();
    const regularStream = Readable.from(['regular-stream']);
    const dynamicStream = Readable.from(['dynamic-stream']);
    let calls = 0;
    const payload: any = { regular: regularStream };
    Object.defineProperty(payload, 'dynamic', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? 'ordinary' : dynamicStream;
      },
    });
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(calls, 1);
    assert.strictEqual(destination.payload.regular, undefined);
    assert.strictEqual(destination.payload.dynamic, 'ordinary');
    assert.strictEqual(destination.payload.dynamic, 'ordinary');
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(regularStream), ['regular-stream']);
    assert.deepStrictEqual(await collect(dynamicStream), ['dynamic-stream']);
  });

  it('snapshots a dynamic getter even when no data property contains a stream', async function () {
    const source = new OuterModel();
    const dynamicStream = Readable.from(['only-getter-stream']);
    let calls = 0;
    const payload: any = {};
    Object.defineProperty(payload, 'dynamic', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? 'ordinary' : dynamicStream;
      },
    });
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.notStrictEqual(destination.payload, payload);
    assert.strictEqual(destination.payload.dynamic, 'ordinary');
    assert.strictEqual(destination.payload.dynamic, 'ordinary');
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(dynamicStream), ['only-getter-stream']);
  });

  it('removes a getter when its first snapshot is a stream even if later values are ordinary', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['first-getter-stream']);
    let calls = 0;
    const payload: any = { keep: 'value' };
    Object.defineProperty(payload, 'dynamic', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? sourceStream : 'ordinary';
      },
    });
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.payload, { keep: 'value' });
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(sourceStream), ['first-getter-stream']);
  });

  it('preserves throwing accessor semantics without failing conversion', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['getter-error']);
    let calls = 0;
    const payload: any = { stream: sourceStream };
    Object.defineProperty(payload, 'broken', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        throw new Error('getter failed');
      },
    });
    source.payload = payload;

    const destination = new OuterModel();
    assert.doesNotThrow(() => Client.convert(source, destination));

    assert.strictEqual(calls, 1);
    assert.strictEqual(destination.payload.stream, undefined);
    assert.throws(() => destination.payload.broken, /getter failed/);
    assert.strictEqual(calls, 2);
    assert.deepStrictEqual(await collect(sourceStream), ['getter-error']);
  });

  it('replaces an accessor when its nested value requires stream filtering', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['nested-getter']);
    const nested: any = { file: sourceStream, keep: 'value' };
    const payload: any = {};
    Object.defineProperty(payload, 'nested', {
      configurable: true,
      enumerable: true,
      get: () => nested,
    });
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.payload.nested, { keep: 'value' });
    assert.strictEqual(Object.getOwnPropertyDescriptor(destination.payload, 'nested').get, undefined);
    assert.strictEqual(nested.file, sourceStream);
    assert.deepStrictEqual(await collect(sourceStream), ['nested-getter']);
  });

  it('preserves setter-only accessors while filtering data fields', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['setter-only']);
    const payload: any = {};
    const setter = () => undefined;
    Object.defineProperty(payload, 'writeOnly', {
      configurable: true,
      enumerable: true,
      set: setter,
    });
    payload.stream = sourceStream;
    source.payload = payload;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(Object.getOwnPropertyDescriptor(destination.payload, 'writeOnly').set, setter);
    assert.strictEqual(destination.payload.stream, undefined);
    assert.deepStrictEqual(await collect(sourceStream), ['setter-only']);
  });

  it('excludes a readable before array target conversion without consuming it', async function () {
    const source = new OpenApiRequest();
    const sourceStream = Readable.from(['array']);
    source.body = sourceStream;

    const destination = new ArrayBodyModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.body, undefined);
    assert.deepStrictEqual(await collect(sourceStream), ['array']);
  });

  it('excludes a readable before map target conversion without consuming it', async function () {
    const source = new OpenApiRequest();
    const sourceStream = Readable.from(['map']);
    source.body = sourceStream;

    const destination = new MapBodyModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.body, undefined);
    assert.deepStrictEqual(await collect(sourceStream), ['map']);
  });

  it('keeps non-model array and map fields', function () {
    const source = new OuterModel();
    source.primitiveItems = ['a', 'b'];
    source.primitiveEntries = { first: 'one', second: 'two' };

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.primitiveItems, ['a', 'b']);
    assert.deepStrictEqual(destination.primitiveEntries, { first: 'one', second: 'two' });
  });

  it('preserves stream-free sparse arrays in untyped fields', function () {
    const source = new OuterModel();
    const sparse = new Array(3);
    sparse[2] = 'tail';
    source.payload = sparse;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload, sparse);
    assert.strictEqual(destination.payload.length, 3);
    assert.strictEqual(destination.payload[2], 'tail');
    assert.strictEqual(0 in destination.payload, false);
    assert.strictEqual(1 in destination.payload, false);
  });

  it('preserves stream-free sparse arrays in declared arrays', function () {
    const source = new OuterModel();
    const sparse = new Array(3);
    sparse[2] = 'tail';
    source.primitiveItems = sparse;
    source.payload = sparse;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload, sparse);
    assert.notStrictEqual(destination.primitiveItems, sparse);
    assert.strictEqual(destination.primitiveItems.length, 3);
    assert.strictEqual(destination.primitiveItems[2], 'tail');
    assert.strictEqual(0 in destination.primitiveItems, false);
    assert.strictEqual(1 in destination.primitiveItems, false);
  });

  it('preserves sparse positions except for removed stream elements', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['sparse']);
    const sparse = new Array(4);
    sparse[1] = sourceStream;
    sparse[3] = 'tail';
    source.anyItems = sparse;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.anyItems.length, 3);
    assert.strictEqual(destination.anyItems[2], 'tail');
    assert.strictEqual(0 in destination.anyItems, false);
    assert.strictEqual(1 in destination.anyItems, false);
    assert.strictEqual(sparse[1], sourceStream);
    assert.deepStrictEqual(await collect(sourceStream), ['sparse']);
  });

  it('reads a dynamic array getter once and retains its ordinary snapshot', async function () {
    const source = new OuterModel();
    const dynamicStream = Readable.from(['array-dynamic-stream']);
    const dataStream = Readable.from(['array-data-stream']);
    let calls = 0;
    const array: any[] = [];
    Object.defineProperty(array, '0', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? 'ordinary' : dynamicStream;
      },
    });
    array[1] = dataStream;
    source.payload = { array };

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.payload.array, ['ordinary']);
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(dynamicStream), ['array-dynamic-stream']);
    assert.deepStrictEqual(await collect(dataStream), ['array-data-stream']);
  });

  it('reads a fixed stream array getter once before removing it', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['array-fixed-stream']);
    let calls = 0;
    const array: any[] = [];
    Object.defineProperty(array, '0', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return sourceStream;
      },
    });
    source.payload = array;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.deepStrictEqual(destination.payload, []);
    assert.strictEqual(calls, 1);
    assert.deepStrictEqual(await collect(sourceStream), ['array-fixed-stream']);
  });

  it('preserves a throwing array getter with a single conversion read', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['array-getter-error']);
    let calls = 0;
    const array: any[] = [];
    Object.defineProperty(array, '0', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        throw new Error('array getter failed');
      },
    });
    array[1] = sourceStream;
    source.payload = array;

    const destination = new OuterModel();
    assert.doesNotThrow(() => Client.convert(source, destination));

    assert.strictEqual(destination.payload.length, 1);
    assert.strictEqual(calls, 1);
    assert.throws(() => destination.payload[0], /array getter failed/);
    assert.strictEqual(calls, 2);
    assert.deepStrictEqual(await collect(sourceStream), ['array-getter-error']);
  });

  it('preserves a setter-only array index while removing stream elements', async function () {
    const source = new OuterModel();
    const sourceStream = Readable.from(['array-setter-stream']);
    const setter = () => undefined;
    const array: any[] = [];
    Object.defineProperty(array, '0', {
      configurable: true,
      enumerable: true,
      set: setter,
    });
    array[1] = sourceStream;
    source.payload = array;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload.length, 1);
    assert.strictEqual(Object.getOwnPropertyDescriptor(destination.payload, '0').set, setter);
    assert.deepStrictEqual(await collect(sourceStream), ['array-setter-stream']);
  });

  it('snapshots sparse array getters without changing holes or length', function () {
    const source = new OuterModel();
    let calls = 0;
    const array = new Array(3);
    Object.defineProperty(array, '2', {
      configurable: true,
      enumerable: true,
      get: () => {
        calls++;
        return calls === 1 ? 'first' : 'later';
      },
    });
    source.payload = array;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.notStrictEqual(destination.payload, array);
    assert.strictEqual(destination.payload.length, 3);
    assert.strictEqual(destination.payload[2], 'first');
    assert.strictEqual(0 in destination.payload, false);
    assert.strictEqual(1 in destination.payload, false);
    assert.strictEqual(calls, 1);
  });

  it('keeps callback-wrapped objects and excludes listened streams without consuming them', async function () {
    const source = new OuterModel();
    const payload = new EventEmitter();
    let callbackCalls = 0;
    payload.on('event', () => callbackCalls += 1);
    source.payload = payload;
    source.inner = new InnerModel();
    const sourceStream = Readable.from(['listened']);
    const onClose = () => undefined;
    sourceStream.on('close', onClose);
    source.inner.stream = sourceStream;

    const destination = new OuterModel();
    Client.convert(source, destination);

    assert.strictEqual(destination.payload, payload);
    payload.emit('event');
    assert.strictEqual(callbackCalls, 1);
    assert.ok(destination.inner);
    assert.strictEqual(destination.inner.stream, undefined);
    assert.strictEqual(sourceStream.listenerCount('close'), 1);
    assert.deepStrictEqual(await collect(sourceStream), ['listened']);
    assert.strictEqual(sourceStream.listeners('close')[0], onClose);
  });

  it('keeps non-stream untyped payload and is null-safe for destination', function () {
    const source = new OuterModel();
    source.payload = { plain: 1 };
    source.label = '';

    const destination = new OuterModel();
    Client.convert(source, destination);
    assert.deepStrictEqual(destination.payload, { plain: 1 });
    assert.strictEqual(destination.label, '');

    assert.doesNotThrow(() => Client.convert(source, null as any));
  });
});
