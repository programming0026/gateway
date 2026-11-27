-- Undoes schema/gateway/008-ip-range-rule.sql (IP rules (CIDR allow/deny); a NULL route_name applies to every route and DENY always wins)
DROP TABLE IF EXISTS ip_range_rule;
