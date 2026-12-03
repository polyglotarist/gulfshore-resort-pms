CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE reservation (
    id                 BIGSERIAL     PRIMARY KEY,
    confirmation_code  VARCHAR(12)   NOT NULL UNIQUE,
    guest_id           BIGINT        NOT NULL REFERENCES guest (id),
    room_id            BIGINT        NOT NULL REFERENCES room (id),
    check_in           DATE          NOT NULL,
    check_out          DATE          NOT NULL,
    adults             INT           NOT NULL,
    children           INT           NOT NULL DEFAULT 0,
    status             VARCHAR(20)   NOT NULL,
    rate_plan          VARCHAR(30)   NOT NULL,
    nightly_rate       NUMERIC(10,2) NOT NULL,
    total_amount       NUMERIC(12,2) NOT NULL,
    cancellation_fee   NUMERIC(10,2),
    cancelled_at       TIMESTAMPTZ,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version            BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_reservation_dates CHECK (check_out > check_in),
    CONSTRAINT no_double_booking EXCLUDE USING gist (
        room_id WITH =,
        daterange(check_in, check_out) WITH &&
    ) WHERE (status IN ('CONFIRMED', 'CHECKED_IN'))
);

CREATE INDEX idx_reservation_guest ON reservation (guest_id);
CREATE INDEX idx_reservation_room_dates ON reservation (room_id, check_in, check_out);
