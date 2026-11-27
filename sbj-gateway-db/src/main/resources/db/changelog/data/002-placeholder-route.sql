-- DEVELOPMENT ONLY. Route placeholder: http://localhost:8080/placeholder/posts and /comments -> https://jsonplaceholder.typicode.com
-- Rolled back by rollback/data/002-placeholder-route.sql
-- Only the endpoints listed below are exposed (anything else, e.g. /placeholder/todos, answers 404).

-- The prefix /placeholder is removed before forwarding (strip_prefix = 1 segment); path is the public summary of the endpoints
INSERT IGNORE INTO route (name, path, uri, prefix, enabled, strip_prefix, response_timeout_ms, retries, circuit_breaker_enabled)
VALUES ('placeholder', '/placeholder/posts/**,/placeholder/comments/**', 'https://jsonplaceholder.typicode.com',
        '/placeholder', TRUE, 1, 10000, 2, TRUE);

-- route_endpoint has no unique key, so each endpoint is inserted only if it is not there yet
INSERT INTO route_endpoint (route_name, path, methods, enabled, position)
SELECT 'placeholder', '/posts/**', 'GET,POST', TRUE, 0
WHERE NOT EXISTS (SELECT 1 FROM route_endpoint WHERE route_name = 'placeholder' AND path = '/posts/**');

INSERT INTO route_endpoint (route_name, path, methods, enabled, position)
SELECT 'placeholder', '/comments/**', 'GET,POST', TRUE, 1
WHERE NOT EXISTS (SELECT 1 FROM route_endpoint WHERE route_name = 'placeholder' AND path = '/comments/**');
