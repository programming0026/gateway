-- Undoes schema/security/002-security-client-route.sql (Routes each OAuth2 client may use)
DROP TABLE IF EXISTS security_client_route;
