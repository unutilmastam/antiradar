<?php

declare(strict_types=1);

namespace Ogoh;

use DI\Container;
use Ogoh\Action\AppLatestAction;
use Ogoh\Action\CrashAction;
use Ogoh\Action\DeltaAction;
use Ogoh\Action\HealthAction;
use Ogoh\Action\JsonErrorHandler;
use Ogoh\Action\LiveAction;
use Ogoh\Action\PrivacyAction;
use Ogoh\Action\RegionsAction;
use Ogoh\Action\RegisterDeviceAction;
use Ogoh\Action\ReportAction;
use Ogoh\Action\SnapshotAction;
use Ogoh\Action\TelemetryBrakeAction;
use Ogoh\Action\TelemetryLaserRawAction;
use Ogoh\Action\TelemetryPassesAction;
use Ogoh\Action\VoteAction;
use Ogoh\Admin\AdminAuthMiddleware;
use Ogoh\Admin\Http\Commands;
use Ogoh\Admin\Http\LoginAction;
use Ogoh\Admin\Http\Pages;
use Ogoh\Admin\Http\SetupAction;
use Ogoh\Admin\SetupToken;
use Ogoh\Admin\View;
use Ogoh\Camera\SnapshotStore;
use Ogoh\Crash\CrashStore;
use Ogoh\Http\DateHeaderMiddleware;
use Ogoh\Http\HmacAuthMiddleware;
use Ogoh\Release\LatestRelease;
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
            View::class => \DI\factory(static fn (): View => new View($config->rootDir . '/templates/admin')),
            CrashStore::class => \DI\factory(
                static fn (): CrashStore => new CrashStore($config->storageDir() . '/crash'),
            ),
            LatestRelease::class => \DI\factory(
                static fn (): LatestRelease => new LatestRelease($config->storageDir() . '/app/latest.json'),
            ),
            SetupToken::class => \DI\factory(
                static fn (): SetupToken => new SetupToken($config->storageDir() . '/admin-setup.txt'),
            ),
            PrivacyAction::class => \DI\factory(static fn (): PrivacyAction => new PrivacyAction(
                $config->rootDir . '/templates/public',
                $config->get('PRIVACY_CONTACT', ''),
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
            $group->get('/app/latest', AppLatestAction::class);
            $group->post('/crash', CrashAction::class);
            $group->post('/devices/register', RegisterDeviceAction::class);
            $group->group('', function (RouteCollectorProxy $signed): void {
                $signed->get('/cameras/snapshot', SnapshotAction::class);
                $signed->get('/cameras/delta', DeltaAction::class);
                $signed->get('/regions', RegionsAction::class);
                $signed->get('/live', LiveAction::class);
                $signed->post('/reports', ReportAction::class);
                $signed->post('/votes', VoteAction::class);
                $signed->post('/telemetry/brake', TelemetryBrakeAction::class);
                $signed->post('/telemetry/passes', TelemetryPassesAction::class);
                $signed->post('/telemetry/laser-raw', TelemetryLaserRawAction::class);
            })->add(HmacAuthMiddleware::class);
        });

        $app->get('/privacy', PrivacyAction::class);
        $app->get('/admin/setup', SetupAction::class . ':form');
        $app->post('/admin/setup', SetupAction::class . ':create');
        $app->get('/admin/login', LoginAction::class . ':form');
        $app->post('/admin/login', LoginAction::class . ':login');
        $app->group('/admin', function (RouteCollectorProxy $admin): void {
            $admin->get('', Pages::class . ':map');
            $admin->get('/api/points', Pages::class . ':points');
            $admin->get('/camera', Pages::class . ':camera');
            $admin->post('/camera', Commands::class . ':camera');
            $admin->get('/queue', Pages::class . ':queue');
            $admin->get('/devices', Pages::class . ':devices');
            $admin->post('/devices', Commands::class . ':device');
            $admin->get('/stats', Pages::class . ':stats');
            $admin->get('/crashes', Pages::class . ':crashes');
            $admin->get('/audit', Pages::class . ':audit');
            $admin->post('/logout', LoginAction::class . ':logout');
        })->add(AdminAuthMiddleware::class);

        return $app;
    }
}
