-- 빈자리만큼 대기열 앞에서부터 입장시킨다.
-- 대기열에서 꺼낸 사람이 입장 목록에 들어가기 전의 틈이 없도록 한 번에 실행한다.
-- KEYS: waiting, admitted, sequence, live
-- ARGV: now, expiresAt, capacity, scheduleId, admittedTtlSeconds

-- 자리를 넘길 시각이 지나지 않은 사람만 자리를 차지한다. 지난 사람도 지우지 않아 계속 예매할 수 있다
local occupied = redis.call('ZCOUNT', KEYS[2], '(' .. ARGV[1], '+inf')

local admitted = {}
local free = tonumber(ARGV[3]) - occupied
if free > 0 then
    local popped = redis.call('ZPOPMIN', KEYS[1], free)
    for i = 1, #popped, 2 do
        redis.call('ZADD', KEYS[2], ARGV[2], popped[i])
        admitted[#admitted + 1] = popped[i]
    end
    if #admitted > 0 then redis.call('EXPIRE', KEYS[2], ARGV[5]) end
end

if occupied + #admitted == 0 and redis.call('ZCARD', KEYS[1]) == 0 then
    redis.call('SREM', KEYS[4], ARGV[4])
    redis.call('DEL', KEYS[3])
end
return admitted
