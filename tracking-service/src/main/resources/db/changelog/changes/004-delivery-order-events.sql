--liquibase formatted sql

--changeset newfastpizza:007-delivery-order-events
CREATE TABLE delivery_order_state (
    order_id UUID PRIMARY KEY,
    closed BOOLEAN NOT NULL
);
