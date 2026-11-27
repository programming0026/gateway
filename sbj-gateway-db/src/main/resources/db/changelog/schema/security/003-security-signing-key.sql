-- RSA key pair that signs the access tokens (the private key is stored encrypted)
-- Rolled back by rollback/schema/security/003-security-signing-key.sql

CREATE TABLE IF NOT EXISTS security_signing_key (
    kid                   VARCHAR(100) NOT NULL PRIMARY KEY,
    public_key            TEXT         NOT NULL,             -- X.509, Base64
    private_key_encrypted TEXT         NOT NULL,             -- PKCS#8, AES-256 encrypted (hex)
    salt                  VARCHAR(64)  NOT NULL,
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP
);
