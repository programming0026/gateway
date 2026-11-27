-- API keys allowed on each route (only the SHA-256 hash is stored)
-- Rolled back by rollback/schema/gateway/007-api-key.sql

CREATE TABLE IF NOT EXISTS api_key (
    api_key_id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    route_name            VARCHAR(100) NOT NULL,          -- route the key is valid for
    key_hash              CHAR(64)     NOT NULL,          -- lowercase hex SHA-256 of the key
    expiration_datetime   DATETIME     NULL,              -- NULL = does not expire
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_api_key_route_hash (route_name, key_hash)
);
