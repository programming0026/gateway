-- CORS policy of a route, or of every route when route_name is NULL (one rule per scope)
-- Rolled back by rollback/schema/gateway/004-cors-rule.sql

CREATE TABLE IF NOT EXISTS cors_rule (
    cors_rule_id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    route_name            VARCHAR(100)  NULL UNIQUE,      -- same value as route.name; NULL = every route
    allowed_origins       VARCHAR(1000) NOT NULL,         -- https://app.example.com,... or *
    allowed_methods       VARCHAR(100)  NOT NULL,         -- GET,POST,...
    allowed_headers       VARCHAR(1000) NOT NULL,         -- Authorization,... or *
    exposed_headers       VARCHAR(1000) NULL,
    allow_credentials     BOOLEAN       NOT NULL DEFAULT FALSE,
    max_age_seconds       INT           NOT NULL DEFAULT 3600,
    active                BOOLEAN       NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME      NULL ON UPDATE CURRENT_TIMESTAMP
);
