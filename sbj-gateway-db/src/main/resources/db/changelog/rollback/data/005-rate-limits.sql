-- Undoes data/005-rate-limits.sql (the request limit of placeholder, dummyjson and jsonmock)
DELETE FROM rate_limit WHERE route_name IN ('placeholder', 'dummyjson', 'jsonmock');
