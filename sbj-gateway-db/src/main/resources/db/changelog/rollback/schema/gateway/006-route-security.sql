-- Undoes schema/gateway/006-route-security.sql (Authentication required by each route and the key used to verify its JWTs)
DROP TABLE IF EXISTS route_security;
