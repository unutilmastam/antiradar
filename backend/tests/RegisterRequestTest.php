<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use InvalidArgumentException;
use Ogoh\Device\RegisterRequest;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;

final class RegisterRequestTest extends TestCase
{
    public function testValidBody(): void
    {
        $request = RegisterRequest::fromBody([
            'install_id' => '3F2504E0-4F89-41D3-9A0C-0305E82C3301',
            'platform' => 'android',
            'os' => 29,
            'model' => str_repeat('m', 100),
            'app_version' => '0.0.1',
            'head_unit' => true,
        ]);
        self::assertSame('3f2504e0-4f89-41d3-9a0c-0305e82c3301', $request->installId);
        self::assertSame(64, strlen((string) $request->model));
        self::assertTrue($request->headUnit);
    }

    /** @return iterable<string, array{mixed}> */
    public static function invalidBodies(): iterable
    {
        yield 'not an object' => ['x'];
        yield 'no install id' => [['platform' => 'android']];
        yield 'uuid v1' => [['install_id' => 'c232ab00-9414-11ec-b3c8-9f6bdeced846', 'platform' => 'android']];
        yield 'ios' => [['install_id' => '3f2504e0-4f89-41d3-9a0c-0305e82c3301', 'platform' => 'ios']];
        $id = '3f2504e0-4f89-41d3-9a0c-0305e82c3301';
        yield 'os string' => [['install_id' => $id, 'platform' => 'android', 'os' => '29']];
    }

    #[DataProvider('invalidBodies')]
    public function testInvalidBodies(mixed $body): void
    {
        $this->expectException(InvalidArgumentException::class);
        RegisterRequest::fromBody($body);
    }
}
