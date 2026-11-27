-- Routes loaded by the gateway (one route per project/service)
-- Rolled back by rollback/schema/gateway/001-route.sql

CREATE TABLE IF NOT EXISTS route (
    route_id                BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name                    VARCHAR(100) NOT NULL UNIQUE,        -- route id used by the rate limit, security and API keys
    path                    VARCHAR(255) NOT NULL,               -- public paths, comma separated (summary of the endpoints)
    uri                     VARCHAR(255) NOT NULL,               -- target service, e.g. http://project-a:8080
    prefix                  VARCHAR(255) NOT NULL DEFAULT '',    -- path prefix of the endpoints, e.g. /project-a
    enabled                 BOOLEAN      NOT NULL DEFAULT TRUE,  -- a disabled route is not loaded (404)
    methods                 VARCHAR(100) NULL,                   -- allowed HTTP methods, comma separated; NULL = all
    strip_prefix            INT          NOT NULL DEFAULT 0,     -- leading path segments removed before forwarding
    response_timeout_ms     INT          NULL,                   -- response timeout of the target; NULL = default
    retries                 INT          NOT NULL DEFAULT 0,     -- retries of a failed GET/HEAD/OPTIONS (max 5)
    circuit_breaker_enabled BOOLEAN      NOT NULL DEFAULT FALSE, -- protect the target with a circuit breaker
    creation_datetime       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime   DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP
);
