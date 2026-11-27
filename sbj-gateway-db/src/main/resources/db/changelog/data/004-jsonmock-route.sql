-- DEVELOPMENT ONLY. Route jsonmock: GET http://localhost:8080/jsonmock/api/countries -> https://jsonmock.hackerrank.com/api/countries
-- Rolled back by rollback/data/004-jsonmock-route.sql
-- Only /api/countries is exposed (anything else, e.g. /jsonmock/api/articles, answers 404).

INSERT IGNORE INTO route (name, path, uri, prefix, enabled, strip_prefix, response_timeout_ms, retries, circuit_breaker_enabled)
VALUES ('jsonmock', '/jsonmock/api/countries/**', 'https://jsonmock.hackerrank.com', '/jsonmock', TRUE, 1, 10000, 2, TRUE);

-- route_endpoint has no unique key, so the endpoint is inserted only if it is not there yet
INSERT INTO route_endpoint (route_name, path, methods, enabled, position)
SELECT 'jsonmock', '/api/countries/**', 'GET', TRUE, 0
WHERE NOT EXISTS (SELECT 1 FROM route_endpoint WHERE route_name = 'jsonmock' AND path = '/api/countries/**');
