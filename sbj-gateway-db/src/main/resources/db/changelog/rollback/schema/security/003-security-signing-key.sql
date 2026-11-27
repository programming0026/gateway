-- Undoes schema/security/003-security-signing-key.sql (RSA key pair that signs the access tokens (the private key is stored encrypted))
DROP TABLE IF EXISTS security_signing_key;
