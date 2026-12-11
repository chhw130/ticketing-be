-- 내가 선점한 좌석일 때만 놓는다. 만료된 사이에 다른 사람이 잡은 좌석을 지우면 안 된다.
-- KEYS: seat, mine  ARGV: participant, seatId
if redis.call('GET', KEYS[1]) == ARGV[1] then redis.call('DEL', KEYS[1]) end
if redis.call('GET', KEYS[2]) == ARGV[2] then redis.call('DEL', KEYS[2]) end
return 1
