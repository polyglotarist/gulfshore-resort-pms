INSERT INTO room_type (code, name, max_occupancy, base_rate, description) VALUES
    ('GVK', 'Gulf View King',       2,  389.00, 'King bed, private balcony facing the Gulf'),
    ('BDQ', 'Beachfront Double',    4,  429.00, 'Two queen beds, steps from the sand'),
    ('BVS', 'Bayside Suite',        3,  689.00, 'Separate living room, sunset views over the bay'),
    ('PHS', 'Penthouse Suite',      6, 2400.00, 'Top floor, wraparound terrace, private plunge pool');

-- 8 floors x 15 rooms = 120 rooms. Rooms 1-8 Gulf View King, 9-12 Beachfront Double,
-- 13-14 Bayside Suite, 15 Penthouse Suite. Odd numbers face the Gulf, even the bay.
INSERT INTO room (number, floor, view_type, status, room_type_id)
SELECT (f * 100 + n)::text,
       f,
       CASE WHEN n % 2 = 1 THEN 'GULF' ELSE 'BAY' END,
       'VACANT_CLEAN',
       (SELECT id FROM room_type
         WHERE code = CASE WHEN n <= 8 THEN 'GVK' WHEN n <= 12 THEN 'BDQ' WHEN n <= 14 THEN 'BVS' ELSE 'PHS' END)
FROM generate_series(1, 8) AS f, generate_series(1, 15) AS n;
