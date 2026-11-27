-- Undoes data/001-sample-route.sql (DEVELOPMENT ONLY. Sample route http://localhost:8080/get -> https://httpbin.org/get with an API key)
DELETE FROM api_key WHERE route_name = 'sample';
DELETE FROM route_security WHERE route_name = 'sample';
DELETE FROM rate_limit WHERE route_name = 'sample';
DELETE FROM route WHERE name = 'sample';
