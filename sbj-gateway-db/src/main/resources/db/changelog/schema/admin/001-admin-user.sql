-- Users of the web console (administration API and security server)
-- Rolled back by rollback/schema/admin/001-admin-user.sql

CREATE TABLE IF NOT EXISTS admin_user (
    admin_user_id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username              VARCHAR(100) NOT NULL UNIQUE,   -- sign in name (case insensitive)
    password_hash         VARCHAR(255) NOT NULL,          -- encoded with the password encoder ({bcrypt}...)
    role                  VARCHAR(20)  NOT NULL,          -- ADMIN (can manage users) | USER
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP
);
