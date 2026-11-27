-- Undoes schema/gateway/004-cors-rule.sql (CORS policy of a route, or of every route when route_name is NULL (one rule per scope))
DROP TABLE IF EXISTS cors_rule;
