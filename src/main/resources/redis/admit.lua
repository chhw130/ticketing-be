-- 오래된 자리를 비우고, 빈자리만큼 대기열 앞에서부터 입장시킨다.
-- 대기열에서 꺼낸 사람이 입장 목록에 들어가기 전의 틈이 없도록 한 번에 실행한다.
-- KEYS: waiting, active, sequence, live, admitted
-- ARGV: now, expiresAt, capacity, scheduleId, admittedTtlSeconds
redis.call('ZREMRANGEBYSCORE', KEYS[2], '-inf', ARGV[1])

local admitted = {}
local free = tonumber(ARGV[3]) - redis.call('ZCARD', KEYS[2])
if free > 0 then
    local popped = redis.call('ZPOPMIN', KEYS[1], free)
    for i = 1, #popped, 2 do
        redis.call('ZADD', KEYS[2], ARGV[2], popped[i])
        redis.call('SADD', KEYS[5], popped[i])
        admitted[#admitted + 1] = popped[i]
    end
    if #admitted > 0 then redis.call('EXPIRE', KEYS[5], ARGV[5]) end
end

if redis.call('ZCARD', KEYS[1]) == 0 and redis.call('ZCARD', KEYS[2]) == 0 then
    redis.call('SREM', KEYS[4], ARGV[4])
    redis.call('DEL', KEYS[3])
end
return admitted
