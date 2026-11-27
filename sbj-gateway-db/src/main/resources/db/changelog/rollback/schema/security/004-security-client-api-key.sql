-- Undoes schema/security/004-security-client-api-key.sql (Which OAuth2 client generated each API key (the shared api_key table has no owner column))
DROP TABLE IF EXISTS security_client_api_key;
