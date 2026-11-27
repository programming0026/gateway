-- Undoes data/002-placeholder-route.sql (route placeholder and its endpoints)
DELETE FROM route_endpoint WHERE route_name = 'placeholder';
DELETE FROM route WHERE name = 'placeholder';
