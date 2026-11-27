-- Which OAuth2 client generated each API key (the shared api_key table has no owner column)
-- Rolled back by rollback/schema/security/004-security-client-api-key.sql

CREATE TABLE IF NOT EXISTS security_client_api_key (
    id                    BIGINT   NOT NULL AUTO_INCREMENT PRIMARY KEY,
    client_pk             BIGINT   NOT NULL,
    api_key_id            BIGINT   NOT NULL UNIQUE,          -- api_key.api_key_id
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_security_client_api_key_client FOREIGN KEY (client_pk)
        REFERENCES security_client (client_pk) ON DELETE CASCADE
);
