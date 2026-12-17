-- 줄을 서고 도착 순서를 반환한다. 이미 줄 서 있거나 입장한 상태면 0을 반환한다.
-- 인덱스가 1부터 시작임.
-- KEYS: waiting, admitted, sequence, live
-- ARGV: participant, scheduleId

-- ex : sortedSet : queue:scheduleId:admitted.has(participant:1)
if redis.call('ZSCORE', KEYS[2], ARGV[1]) then return 0 end
-- ex : sortedSet : queue:scheduleId:waiting.has(participant:1)
if redis.call('ZSCORE', KEYS[1], ARGV[1]) then return 0 end

local order = redis.call('INCR', KEYS[3])
-- ex : sortedSet : queue:scheduleId:waiting order participant:1
redis.call('ZADD', KEYS[1], order, ARGV[1])
-- ex : set : queue:live scheduleId
redis.call('SADD', KEYS[4], ARGV[2])
return order
