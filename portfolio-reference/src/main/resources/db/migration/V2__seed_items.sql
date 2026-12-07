-- 아이템 마스터 데이터(기준 정보)
INSERT INTO items (name, grade, base_price, created_at, updated_at) VALUES
    ('포션',          'COMMON',    500,    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('가죽 방패',      'COMMON',    800,    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('롱소드',        'RARE',      3200,   CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('엘릭서',        'EPIC',      5000,   CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('드래곤 슬레이어', 'LEGENDARY', 120000, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
