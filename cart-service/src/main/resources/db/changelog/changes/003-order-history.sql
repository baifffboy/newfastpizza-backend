--liquibase formatted sql

--changeset newfastpizza:005-order-status-history
CREATE TABLE order_status_history (
    id          UUID PRIMARY KEY,
    order_id    UUID         NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    from_status VARCHAR(20),
    to_status   VARCHAR(20)  NOT NULL,
    actor       VARCHAR(20)  NOT NULL,
    actor_id    UUID,
    comment     VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_order_history_order ON order_status_history (order_id, created_at);
