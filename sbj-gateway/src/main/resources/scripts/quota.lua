-- Daily and monthly quota of one caller on one route, checked and consumed atomically in Redis.
--
-- KEYS[1] counter of the current UTC day
-- KEYS[2] counter of the current UTC month
-- ARGV[1] daily quota   (0 = no daily quota)
-- ARGV[2] monthly quota (0 = no monthly quota)
-- ARGV[3] seconds the daily counter lives
-- ARGV[4] seconds the monthly counter lives
--
-- Returns {allowed, used today, used this month}. When a quota is already used up nothing is
-- consumed (not even the other quota), so a rejected request does not cost anything.
local dailyQuota = tonumber(ARGV[1])
local monthlyQuota = tonumber(ARGV[2])
local day = tonumber(redis.call('get', KEYS[1]) or '0')
local month = tonumber(redis.call('get', KEYS[2]) or '0')

if (dailyQuota > 0 and day >= dailyQuota) or (monthlyQuota > 0 and month >= monthlyQuota) then
  return { 0, day, month }
end

if dailyQuota > 0 then
  day = redis.call('incr', KEYS[1])
  if day == 1 then
    redis.call('expire', KEYS[1], tonumber(ARGV[3]))
  end
end
if monthlyQuota > 0 then
  month = redis.call('incr', KEYS[2])
  if month == 1 then
    redis.call('expire', KEYS[2], tonumber(ARGV[4]))
  end
end
return { 1, day, month }
