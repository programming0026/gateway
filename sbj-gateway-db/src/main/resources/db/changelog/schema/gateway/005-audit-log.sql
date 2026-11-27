-- Who changed what through the administration API (the data of the requests is never stored)
-- Rolled back by rollback/schema/gateway/005-audit-log.sql

CREATE TABLE IF NOT EXISTS audit_log (
    audit_log_id      BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    actor             VARCHAR(100) NOT NULL,
    action            VARCHAR(20)  NOT NULL,          -- CREATE, UPDATE or DELETE
    resource          VARCHAR(50)  NOT NULL,          -- routes, rate-limits, api-keys...
    resource_id       VARCHAR(100) NULL,
    client_ip         VARCHAR(64)  NULL,
    occurred_datetime DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_audit_log_occurred (occurred_datetime)
);
