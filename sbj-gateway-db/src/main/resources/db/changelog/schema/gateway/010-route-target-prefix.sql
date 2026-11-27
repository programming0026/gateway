-- Path that a route adds in front of what it forwards (after removing its prefix), e.g. /api
-- Rolled back by rollback/schema/gateway/010-route-target-prefix.sql

ALTER TABLE route
    ADD COLUMN target_prefix VARCHAR(255) NOT NULL DEFAULT '' AFTER prefix;
