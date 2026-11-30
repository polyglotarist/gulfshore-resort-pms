CREATE TABLE guest (
    id                BIGSERIAL    PRIMARY KEY,
    first_name        VARCHAR(100) NOT NULL,
    last_name         VARCHAR(100) NOT NULL,
    email             VARCHAR(255) NOT NULL UNIQUE,
    phone             VARCHAR(30),
    nationality       VARCHAR(2),
    date_of_birth     DATE,
    vip               BOOLEAN      NOT NULL DEFAULT FALSE,
    preferred_pillow  VARCHAR(30),
    allergies         VARCHAR(255),
    special_requests  VARCHAR(1000),
    anonymised        BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version           BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_guest_last_name ON guest (lower(last_name));
