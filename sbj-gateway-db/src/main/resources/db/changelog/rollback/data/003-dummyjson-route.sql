-- Undoes data/003-dummyjson-route.sql (route dummyjson, its endpoint and its security)
DELETE FROM route_security WHERE route_name = 'dummyjson';
DELETE FROM route_endpoint WHERE route_name = 'dummyjson';
DELETE FROM route WHERE name = 'dummyjson';
