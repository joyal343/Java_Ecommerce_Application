-- KEYS[1] = cart key
-- ARGV[1] = skuId, ARGV[2] = max quantity, ARGV[3] = TTL in seconds
local current = tonumber(redis.call('HGET', KEYS[1], ARGV[1]) or '0')

if current >= tonumber(ARGV[2]) then
  return -1
end

local qty = redis.call('HINCRBY', KEYS[1], ARGV[1], 1)
redis.call('EXPIRE', KEYS[1], ARGV[3])
return qty