--liquibase formatted sql

--changeset newfastpizza:006-driver-phone
ALTER TABLE driver_application ADD COLUMN phone VARCHAR(20);
ALTER TABLE driver ADD COLUMN phone VARCHAR(20);
