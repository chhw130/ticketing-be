-- 줄을 서고 도착 순서를 반환한다. 이미 줄 서 있거나 입장한 상태면 0을 반환한다.
-- 오픈 직후 요청이 몰리므로 Redis 왕복을 한 번으로 줄인다.
-- KEYS: waiting, active, sequence, live  ARGV: now, participant, scheduleId
local expiresAt = redis.call('ZSCORE', KEYS[2], ARGV[2])
if expiresAt and tonumber(expiresAt) > tonumber(ARGV[1]) then return 0 end
if redis.call('ZSCORE', KEYS[1], ARGV[2]) then return 0 end

local order = redis.call('INCR', KEYS[3])
redis.call('ZADD', KEYS[1], order, ARGV[2])
redis.call('SADD', KEYS[4], ARGV[3])
return order
