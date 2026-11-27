-- IP rules (CIDR allow/deny); a NULL route_name applies to every route and DENY always wins
-- Rolled back by rollback/schema/gateway/008-ip-range-rule.sql

CREATE TABLE IF NOT EXISTS ip_range_rule (
    ip_range_rule_id      BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    route_name            VARCHAR(100) NULL,              -- same value as route.name; NULL = every route
    cidr                  VARCHAR(50)  NOT NULL,          -- 10.0.0.0/8, 2001:db8::/32 or a single IP
    rule_type             VARCHAR(10)  NOT NULL,          -- ALLOW | DENY
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_ip_range_rule_route (route_name)
);
