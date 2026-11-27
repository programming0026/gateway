-- Routes each OAuth2 client may use
-- Rolled back by rollback/schema/security/002-security-client-route.sql

CREATE TABLE IF NOT EXISTS security_client_route (
    client_pk  BIGINT       NOT NULL,
    route_name VARCHAR(100) NOT NULL,                        -- same value as route.name
    PRIMARY KEY (client_pk, route_name),
    CONSTRAINT fk_security_client_route_client FOREIGN KEY (client_pk)
        REFERENCES security_client (client_pk) ON DELETE CASCADE
);
