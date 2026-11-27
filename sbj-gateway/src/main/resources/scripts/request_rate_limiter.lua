-- Token bucket rate limiter executed atomically in Redis.
-- Based on the script shipped with Spring Cloud Gateway (request_rate_limiter.lua).
--
-- KEYS[1] tokens key     (tokens left in the bucket)
-- KEYS[2] timestamp key  (last time the bucket was refilled)
-- ARGV[1] replenish rate (tokens added per second)
-- ARGV[2] burst capacity (maximum tokens in the bucket)
-- ARGV[3] now            (epoch seconds; empty means "use the Redis server time")
-- ARGV[4] requested      (tokens consumed by the request)
--
-- Returns { allowed (1 or 0), tokens left }.
redis.replicate_commands()

local tokens_key = KEYS[1]
local timestamp_key = KEYS[2]

local rate = tonumber(ARGV[1])
local capacity = tonumber(ARGV[2])
local now = tonumber(ARGV[3]) or redis.call('TIME')[1]
local requested = tonumber(ARGV[4])

local fill_time = capacity / rate
local ttl = math.floor(fill_time * 2)

local last_tokens = tonumber(redis.call("get", tokens_key)) or capacity
local last_refreshed = tonumber(redis.call("get", timestamp_key)) or 0

local delta = math.max(0, now-last_refreshed)
local filled_tokens = math.min(capacity, last_tokens+(delta*rate))
local allowed = filled_tokens >= requested
local new_tokens = allowed and filled_tokens - requested or filled_tokens

if ttl > 0 then
  redis.call("setex", tokens_key, ttl, new_tokens)
  redis.call("setex", timestamp_key, ttl, now)
end

return { allowed and 1 or 0, new_tokens }
