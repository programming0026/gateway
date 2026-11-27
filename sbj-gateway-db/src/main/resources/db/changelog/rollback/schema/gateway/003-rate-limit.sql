-- Undoes schema/gateway/003-rate-limit.sql (Rate limit and quotas of each route (token bucket))
DROP TABLE IF EXISTS rate_limit;
