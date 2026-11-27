-- Undoes schema/gateway/009-required-header.sql (Headers every request must carry; a NULL route_name applies to every route)
DROP TABLE IF EXISTS required_header;
