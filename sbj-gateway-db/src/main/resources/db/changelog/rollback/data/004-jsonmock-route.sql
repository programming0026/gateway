-- Undoes data/004-jsonmock-route.sql (route jsonmock and its endpoint)
DELETE FROM route_endpoint WHERE route_name = 'jsonmock';
DELETE FROM route WHERE name = 'jsonmock';
