<?php

namespace Darabonba\OpenApi\Tests;

use Darabonba\GatewaySpi\Models\AttributeMap;
use Darabonba\OpenApi\Internal\UseragentClient;
use PHPUnit\Framework\TestCase;

class UserAgentMapHelpersTest extends TestCase
{
    public function testCopyAttributeMapPreservesNullAndEmptyMaps()
    {
        $missing = new AttributeMap([]);
        $missingCopy = UseragentClient::copyAttributeMap($missing);
        $this->assertNull($missingCopy->key);
        $this->assertNull($missingCopy->attributes);

        $empty = new AttributeMap([]);
        $empty->key = [];
        $empty->attributes = [];
        $emptyCopy = UseragentClient::copyAttributeMap($empty);
        $this->assertSame([], $emptyCopy->key);
        $this->assertSame([], $emptyCopy->attributes);

        $source = new AttributeMap([]);
        $source->key = ['value' => 'original'];
        $source->attributes = ['value' => 'original'];
        $copied = UseragentClient::copyAttributeMap($source);
        $copied->key['value'] = 'changed';
        $copied->key['added'] = 'new';
        $copied->attributes['value'] = 'changed';
        $this->assertSame('original', $source->key['value']);
        $this->assertArrayNotHasKey('added', $source->key);
        $this->assertSame('original', $source->attributes['value']);
    }

    public function testMergeAttributeMapMergesChangesExceptEndpointSource()
    {
        $source = new AttributeMap([]);
        $source->key = [
            'endpointSource' => 'l',
            'modified' => 'old',
            'deleted' => 'remove',
            'unchanged' => 'same',
        ];
        $source->attributes = [
            'modified' => 'old',
            'deleted' => 'remove',
            'unchanged' => 'same',
        ];
        $before = UseragentClient::copyAttributeMap($source);
        $request = UseragentClient::copyAttributeMap($source);
        $request->key['endpointSource'] = 'p';
        $request->key['modified'] = 'new';
        $request->key['added'] = 'added';
        unset($request->key['deleted']);
        $request->attributes['modified'] = 'new';
        $request->attributes['added'] = 'added';
        unset($request->attributes['deleted']);

        UseragentClient::mergeAttributeMap($source, $before, $request);
        $this->assertSame('l', $source->key['endpointSource']);
        $this->assertSame('new', $source->key['modified']);
        $this->assertSame('added', $source->key['added']);
        $this->assertArrayNotHasKey('deleted', $source->key);
        $this->assertSame('same', $source->key['unchanged']);
        $this->assertSame('new', $source->attributes['modified']);
        $this->assertSame('added', $source->attributes['added']);
        $this->assertArrayNotHasKey('deleted', $source->attributes);
        $this->assertSame('same', $source->attributes['unchanged']);
    }
}
