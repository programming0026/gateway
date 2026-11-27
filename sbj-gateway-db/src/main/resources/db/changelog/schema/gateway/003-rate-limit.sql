-- Rate limit and quotas of each route (token bucket)
-- Rolled back by rollback/schema/gateway/003-rate-limit.sql

CREATE TABLE IF NOT EXISTS rate_limit (
    rate_limit_id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    route_name              VARCHAR(100) NOT NULL UNIQUE,   -- same value as route.name
    replenish_rate          INT          NOT NULL,          -- tokens added per second
    burst_capacity          INT          NOT NULL,          -- maximum bucket size
    identity_replenish_rate INT          NULL,              -- tokens per second of each API key / JWT subject; NULL = no identity limit
    identity_burst_capacity INT          NULL,              -- bucket size of each API key / JWT subject
    daily_quota             BIGINT       NULL,              -- requests per UTC day of each API key / JWT subject; NULL = none
    monthly_quota           BIGINT       NULL,              -- requests per UTC month of each API key / JWT subject; NULL = none
    active                  BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime   DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP
);
