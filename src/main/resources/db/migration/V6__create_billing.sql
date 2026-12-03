CREATE TABLE folio (
    id              BIGSERIAL    PRIMARY KEY,
    reservation_id  BIGINT       NOT NULL UNIQUE REFERENCES reservation (id),
    status          VARCHAR(20)  NOT NULL,
    currency        VARCHAR(3)   NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version         BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE charge (
    id           BIGSERIAL     PRIMARY KEY,
    folio_id     BIGINT        NOT NULL REFERENCES folio (id),
    outlet       VARCHAR(20)   NOT NULL,
    description  VARCHAR(255)  NOT NULL,
    amount       NUMERIC(12,2) NOT NULL,
    tax_amount   NUMERIC(12,2) NOT NULL,
    posted_at    TIMESTAMPTZ   NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version      BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE payment (
    id               BIGSERIAL     PRIMARY KEY,
    folio_id         BIGINT        NOT NULL REFERENCES folio (id),
    method           VARCHAR(10)   NOT NULL,
    amount           NUMERIC(12,2) NOT NULL,
    transaction_ref  VARCHAR(64)   NOT NULL,
    paid_at          TIMESTAMPTZ   NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version          BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX idx_charge_folio ON charge (folio_id);
CREATE INDEX idx_payment_folio ON payment (folio_id);

-- Reservations made before billing existed get an open folio too
INSERT INTO folio (reservation_id, status, currency)
SELECT id, 'OPEN', 'USD' FROM reservation;
