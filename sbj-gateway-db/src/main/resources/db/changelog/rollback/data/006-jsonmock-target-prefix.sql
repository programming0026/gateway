-- Undoes data/006-jsonmock-target-prefix.sql (jsonmock goes back to /jsonmock/api/countries)
UPDATE route_endpoint
SET path = '/api/countries/**'
WHERE route_name = 'jsonmock' AND path = '/countries/**';

UPDATE route
SET target_prefix = '', path = '/jsonmock/api/countries/**'
WHERE name = 'jsonmock';
