-- DEVELOPMENT ONLY. Sample route http://localhost:8080/get -> https://httpbin.org/get
-- It is created WITHOUT security (open): protect it in the console, page "Security", and create its API keys in the
-- page "API keys". A key is a password and the scripts are published, so none is seeded.
-- Rolled back by rollback/data/001-sample-route.sql

INSERT IGNORE INTO route (name, path, uri)
VALUES ('sample', '/get', 'https://httpbin.org');

-- 5 requests per second per IP, bursts of up to 10
INSERT IGNORE INTO rate_limit (route_name, replenish_rate, burst_capacity)
VALUES ('sample', 5, 10);
