-- Undoes schema/gateway/005-audit-log.sql (Who changed what through the administration API (the data of the requests is never stored))
DROP TABLE IF EXISTS audit_log;
