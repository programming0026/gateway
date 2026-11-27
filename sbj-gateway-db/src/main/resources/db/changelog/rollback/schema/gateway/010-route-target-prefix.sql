-- Undoes schema/gateway/010-route-target-prefix.sql (the path a route adds in front of what it forwards)
ALTER TABLE route DROP COLUMN target_prefix;
