-- DEVELOPMENT ONLY. Route dummyjson: GET http://localhost:8080/dummyjson/carts -> https://dummyjson.com/carts
-- Rolled back by rollback/data/003-dummyjson-route.sql
-- Only /carts is exposed (anything else, e.g. /dummyjson/products, answers 404).
-- It is created WITHOUT security (open): protect it in the console, page "Security". A JWT key is a secret and the
-- scripts are published, so none is seeded.

INSERT IGNORE INTO route (name, path, uri, prefix, enabled, strip_prefix, response_timeout_ms, retries, circuit_breaker_enabled)
VALUES ('dummyjson', '/dummyjson/carts/**', 'https://dummyjson.com', '/dummyjson', TRUE, 1, 10000, 2, TRUE);

-- route_endpoint has no unique key, so the endpoint is inserted only if it is not there yet
INSERT INTO route_endpoint (route_name, path, methods, enabled, position)
SELECT 'dummyjson', '/carts/**', 'GET', TRUE, 0
WHERE NOT EXISTS (SELECT 1 FROM route_endpoint WHERE route_name = 'dummyjson' AND path = '/carts/**');
