--liquibase formatted sql

--changeset newfastpizza:001-create-users
CREATE TABLE users (
    id            UUID PRIMARY KEY,
    login         VARCHAR(64)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    blocked       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_users_login UNIQUE (login),
    CONSTRAINT ck_users_role CHECK (role IN ('CUSTOMER', 'DRIVER', 'ADMIN'))
);
--rollback DROP TABLE users;
