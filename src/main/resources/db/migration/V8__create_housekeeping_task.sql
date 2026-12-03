CREATE TABLE housekeeping_task (
    id              BIGSERIAL    PRIMARY KEY,
    room_id         BIGINT       NOT NULL REFERENCES room (id),
    type            VARCHAR(20)  NOT NULL,
    priority        VARCHAR(10)  NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    assigned_to_id  BIGINT       REFERENCES employee (id),
    scheduled_for   DATE         NOT NULL,
    notes           VARCHAR(500),
    completed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version         BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_task_date_status ON housekeeping_task (scheduled_for, status);
CREATE INDEX idx_task_assignee ON housekeeping_task (assigned_to_id);
