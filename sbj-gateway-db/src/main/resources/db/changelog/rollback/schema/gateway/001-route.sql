-- Undoes schema/gateway/001-route.sql (Routes loaded by the gateway (one route per project/service))
DROP TABLE IF EXISTS route;
