-- Headers every request must carry; a NULL route_name applies to every route
-- Rolled back by rollback/schema/gateway/009-required-header.sql

CREATE TABLE IF NOT EXISTS required_header (
    required_header_id    BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    route_name            VARCHAR(100) NULL,              -- same value as route.name; NULL = every route
    header_name           VARCHAR(100) NOT NULL,          -- case insensitive
    value_pattern         VARCHAR(255) NULL,              -- regular expression the whole value must match
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_required_header_route (route_name)
);
