-- OAuth2 clients (client_credentials) of the security server
-- Rolled back by rollback/schema/security/001-security-client.sql

CREATE TABLE IF NOT EXISTS security_client (
    client_pk                BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    client_id                VARCHAR(100) NOT NULL UNIQUE,
    client_name              VARCHAR(150) NOT NULL,
    secret_hash              VARCHAR(255) NOT NULL,          -- encoded with the password encoder ({bcrypt}...)
    access_token_ttl_seconds INT          NOT NULL,
    active                   BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime    DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP
);
