-- KEYS[1] = lot:{id}:bids (ZSET)
-- KEYS[2] = lot:{id}:meta (HASH)

-- ARGV[1] = userId
-- ARGV[2] = amount
-- ARGV[3] = timestamp (millis)

local currentPrice = redis.call('HGET', KEYS[2], 'currentPrice')
local newAmount = tonumber(ARGV[2])

if not newAmount or newAmount <= 0 then
    return -1
end

-- Если цена еще не установлена, нужно инициализировать ее
-- из начальной цены лота до вызова скрипта.

if not currentPrice then
    return -2
end

local oldAmount = tonumber(currentPrice)

if not oldAmount then
    return -1
end

-- Новая ставка должна быть строго больше текущей
if newAmount <= oldAmount then
    return 0
end

local member = ARGV[1] .. ':' .. ARGV[3]

-- Записываем ставку
redis.call('ZADD', KEYS[1], newAmount, member)

-- Обновляем информацию
redis.call(
    'HSET',
    KEYS[2],
    'currentPrice', ARGV[2],
    'winnerId', ARGV[1],
    'updatedAt', ARGV[3]
)

return 1