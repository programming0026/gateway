-- Endpoints of a route: paths relative to the route prefix, methods and an optional own policy
-- Rolled back by rollback/schema/gateway/002-route-endpoint.sql

CREATE TABLE IF NOT EXISTS route_endpoint (
    route_endpoint_id       BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    route_name              VARCHAR(100) NOT NULL,          -- same value as route.name
    path                    VARCHAR(255) NOT NULL,          -- relative to route.prefix, e.g. /posts/**
    methods                 VARCHAR(100) NULL,              -- allowed HTTP methods, comma separated; NULL = all
    enabled                 BOOLEAN      NOT NULL DEFAULT TRUE,
    position                INT          NOT NULL DEFAULT 0,    -- order in which the endpoints are matched
    auth_mode               VARCHAR(20)  NULL,              -- own authentication (NONE, API_KEY, JWT, API_KEY_OR_JWT); NULL = the route's
    replenish_rate          INT          NULL,              -- own limit per client IP; NULL = the route's
    burst_capacity          INT          NULL,
    identity_replenish_rate INT          NULL,              -- own limit per API key / JWT subject; NULL = the route's
    identity_burst_capacity INT          NULL,
    daily_quota             BIGINT       NULL,              -- own quotas; NULL = the route's
    monthly_quota           BIGINT       NULL,
    creation_datetime       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime   DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_route_endpoint_route (route_name)
);
