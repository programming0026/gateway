-- DEVELOPMENT ONLY. The route jsonmock is reached as /jsonmock/countries: the gateway removes /jsonmock
-- and adds the target prefix /api, so the service receives /api/countries.
-- (A new change instead of editing data/004: an applied script is never edited.)
-- Rolled back by rollback/data/006-jsonmock-target-prefix.sql

UPDATE route
SET target_prefix = '/api', path = '/jsonmock/countries/**'
WHERE name = 'jsonmock';

UPDATE route_endpoint
SET path = '/countries/**'
WHERE route_name = 'jsonmock' AND path = '/api/countries/**';
