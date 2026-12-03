CREATE TABLE menu_item (
    id          BIGSERIAL     PRIMARY KEY,
    name        VARCHAR(100)  NOT NULL UNIQUE,
    category    VARCHAR(20)   NOT NULL,
    price       NUMERIC(10,2) NOT NULL,
    available   BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version     BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE room_service_order (
    id              BIGSERIAL     PRIMARY KEY,
    reservation_id  BIGINT        NOT NULL REFERENCES reservation (id),
    status          VARCHAR(20)   NOT NULL,
    total           NUMERIC(12,2) NOT NULL,
    notes           VARCHAR(255),
    placed_at       TIMESTAMPTZ   NOT NULL,
    delivered_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version         BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE order_line (
    id            BIGSERIAL     PRIMARY KEY,
    order_id      BIGINT        NOT NULL REFERENCES room_service_order (id),
    menu_item_id  BIGINT        NOT NULL REFERENCES menu_item (id),
    quantity      INT           NOT NULL CHECK (quantity > 0),
    unit_price    NUMERIC(10,2) NOT NULL,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version       BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE table_reservation (
    id           BIGSERIAL     PRIMARY KEY,
    guest_name   VARCHAR(200)  NOT NULL,
    party_size   INT           NOT NULL,
    reserved_at  TIMESTAMP     NOT NULL,
    notes        VARCHAR(255),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version      BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX idx_order_status ON room_service_order (status);
CREATE INDEX idx_table_reserved_at ON table_reservation (reserved_at);
