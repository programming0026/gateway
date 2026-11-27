-- Authentication required by each route and the key used to verify its JWTs
-- Rolled back by rollback/schema/gateway/006-route-security.sql

CREATE TABLE IF NOT EXISTS route_security (
    route_security_id     BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    route_name            VARCHAR(100) NOT NULL UNIQUE,   -- same value as route.name
    auth_mode             VARCHAR(20)  NOT NULL,          -- NONE | API_KEY | JWT | API_KEY_OR_JWT
    jwt_algorithm         VARCHAR(10)  NULL,              -- HS256 | RS256 (JWT modes)
    jwt_key               TEXT         NULL,              -- HS256 secret or RS256 PEM public key
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP
);
