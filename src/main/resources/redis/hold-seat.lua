-- 좌석을 선점한다. 성공하면 1, 다른 사람이 선점 중이면 0을 반환한다.
-- 한 사람은 한 좌석만 선점하므로, 새 좌석을 잡으면 이전 좌석은 놓는다.
-- KEYS: seat, mine
-- ARGV: participant, seatId, ttlMs, seatKeyPrefix
if redis.call('GET', KEYS[1]) == ARGV[1] then return 1 end
if not redis.call('SET', KEYS[1], ARGV[1], 'NX', 'PX', ARGV[3]) then return 0 end

local previous = redis.call('GET', KEYS[2])
if previous and redis.call('GET', ARGV[4] .. previous) == ARGV[1] then
    redis.call('DEL', ARGV[4] .. previous)
end
redis.call('SET', KEYS[2], ARGV[2], 'PX', ARGV[3])
return 1
