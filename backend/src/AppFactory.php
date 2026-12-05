<?php

declare(strict_types=1);

namespace Ogoh;

use DI\Container;
use Ogoh\Action\HealthAction;
use Ogoh\Action\JsonErrorHandler;
use Psr\Http\Message\ResponseFactoryInterface;
use Slim\App;
use Slim\Factory\AppFactory as SlimAppFactory;
use Slim\Routing\RouteCollectorProxy;

final class AppFactory
{
    /**
     * @return App<Container>
     */
    public static function create(Config $config): App
    {
        $container = new Container();
        $container->set(Config::class, $config);

        $app = SlimAppFactory::createFromContainer($container);
        $container->set(ResponseFactoryInterface::class, $app->getResponseFactory());

        $app->addRoutingMiddleware();
        $app->addBodyParsingMiddleware();
        $errorMiddleware = $app->addErrorMiddleware($config->debug(), true, true);
        $errorMiddleware->setDefaultErrorHandler(
            new JsonErrorHandler($app->getResponseFactory(), $config->debug()),
        );

        $app->group('/v1', function (RouteCollectorProxy $group): void {
            $group->get('/health', HealthAction::class);
        });

        return $app;
    }
}
