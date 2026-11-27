-- Undoes schema/gateway/002-route-endpoint.sql (Endpoints of a route: paths relative to the route prefix, methods and an optional own policy)
DROP TABLE IF EXISTS route_endpoint;
