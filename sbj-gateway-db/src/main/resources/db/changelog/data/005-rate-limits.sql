-- DEVELOPMENT ONLY. Request limit of the routes placeholder, dummyjson and jsonmock:
-- 5 requests per second per client IP, bursts of up to 10 (the same as the sample route).
-- Rolled back by rollback/data/005-rate-limits.sql

INSERT IGNORE INTO rate_limit (route_name, replenish_rate, burst_capacity)
VALUES ('placeholder', 5, 10), ('dummyjson', 5, 10), ('jsonmock', 5, 10);
