-- Undoes schema/security/001-security-client.sql (OAuth2 clients (client_credentials) of the security server)
DROP TABLE IF EXISTS security_client;
