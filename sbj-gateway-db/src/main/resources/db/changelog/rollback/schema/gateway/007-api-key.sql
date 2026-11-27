-- Undoes schema/gateway/007-api-key.sql (API keys allowed on each route (only the SHA-256 hash is stored))
DROP TABLE IF EXISTS api_key;
