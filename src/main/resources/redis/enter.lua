-- 줄을 서고 도착 순서를 반환한다. 이미 줄 서 있거나 입장한 상태면 0을 반환한다.
-- 오픈 직후 요청이 몰리므로 Redis 왕복을 한 번으로 줄인다.
-- KEYS: waiting, active, sequence, live, admitted  ARGV: participant, scheduleId
if redis.call('SISMEMBER', KEYS[5], ARGV[1]) == 1 then return 0 end
if redis.call('ZSCORE', KEYS[1], ARGV[1]) then return 0 end

local order = redis.call('INCR', KEYS[3])
redis.call('ZADD', KEYS[1], order, ARGV[1])
redis.call('SADD', KEYS[4], ARGV[2])
return order
