<?php

declare(strict_types=1);

namespace Ogoh;

use DI\Container;
use Ogoh\Action\DeltaAction;
use Ogoh\Action\HealthAction;
use Ogoh\Action\JsonErrorHandler;
use Ogoh\Action\RegisterDeviceAction;
use Ogoh\Action\SnapshotAction;
use Ogoh\Camera\SnapshotStore;
use Ogoh\Http\DateHeaderMiddleware;
use Ogoh\Http\HmacAuthMiddleware;
use Ogoh\Security\SecretBox;
use PDO;
use Psr\Http\Message\ResponseFactoryInterface;
use Slim\App;
use Slim\Factory\AppFactory as SlimAppFactory;
use Slim\Routing\RouteCollectorProxy;

final class AppFactory
{
    /**
     * @param PDO|null $pdo injected by tests; otherwise connected on first use
     * @return App<Container>
     */
    public static function create(Config $config, ?PDO $pdo = null, ?Clock $clock = null): App
    {
        $container = new Container([
            Config::class => $config,
            Clock::class => $clock ?? new Clock(),
            // Lazy: /v1/health must answer without a database.
            PDO::class => \DI\factory(static fn (): PDO => $pdo ?? Database::connect($config)),
            SecretBox::class => \DI\factory(static fn (): SecretBox => new SecretBox($config->get('APP_KEY'))),
            SnapshotStore::class => \DI\factory(static fn (): SnapshotStore => new SnapshotStore(
                $config->get('SNAPSHOT_DIR', $config->rootDir . '/storage/snapshots'),
            )),
        ]);

        $app = SlimAppFactory::createFromContainer($container);
        $container->set(ResponseFactoryInterface::class, $app->getResponseFactory());

        $app->addRoutingMiddleware();
        $app->addBodyParsingMiddleware();
        $errorMiddleware = $app->addErrorMiddleware($config->debug(), true, true);
        $errorMiddleware->setDefaultErrorHandler(
            new JsonErrorHandler($app->getResponseFactory(), $config->debug()),
        );
        $app->add(DateHeaderMiddleware::class);

        $app->group('/v1', function (RouteCollectorProxy $group): void {
            $group->get('/health', HealthAction::class);
            $group->post('/devices/register', RegisterDeviceAction::class);
            $group->group('', function (RouteCollectorProxy $signed): void {
                $signed->get('/cameras/snapshot', SnapshotAction::class);
                $signed->get('/cameras/delta', DeltaAction::class);
            })->add(HmacAuthMiddleware::class);
        });

        return $app;
    }
}
