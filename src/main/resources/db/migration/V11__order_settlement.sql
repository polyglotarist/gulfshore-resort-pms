-- How a delivered room service order was settled, and its tax, so a receipt can be printed later.
-- Orders delivered before this were all charged to the room.
ALTER TABLE room_service_order
    ADD COLUMN settlement  VARCHAR(20),
    ADD COLUMN tax         NUMERIC(12,2),
    ADD COLUMN payment_ref VARCHAR(64);

UPDATE room_service_order SET settlement = 'ROOM_CHARGE' WHERE status = 'DELIVERED';

CREATE INDEX idx_room_service_order_reservation ON room_service_order (reservation_id);
