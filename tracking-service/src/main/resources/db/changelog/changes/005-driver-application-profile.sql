--liquibase formatted sql

--changeset newfastpizza:008-driver-application-profile
-- Анкета кандидата: заполняется водителем в Android при подаче заявки
ALTER TABLE driver_application ADD COLUMN city                VARCHAR(100);
ALTER TABLE driver_application ADD COLUMN experience          VARCHAR(100);
ALTER TABLE driver_application ADD COLUMN license_category    VARCHAR(20);
ALTER TABLE driver_application ADD COLUMN license_valid_until DATE;
ALTER TABLE driver_application ADD COLUMN vehicle             VARCHAR(100);
ALTER TABLE driver_application ADD COLUMN schedule            VARCHAR(100);
ALTER TABLE driver_application ADD COLUMN about               VARCHAR(1000);
ALTER TABLE driver_application ADD COLUMN data_consent_at     TIMESTAMPTZ;

-- Проверки перед допуском к работе: отмечает администратор в веб-панели
ALTER TABLE driver_application ADD COLUMN documents_check VARCHAR(20) NOT NULL DEFAULT 'NOT_CHECKED';
ALTER TABLE driver_application ADD COLUMN medical_check   VARCHAR(20) NOT NULL DEFAULT 'NOT_CHECKED';
ALTER TABLE driver_application ADD COLUMN skills_check    VARCHAR(20) NOT NULL DEFAULT 'NOT_CHECKED';
ALTER TABLE driver_application ADD CONSTRAINT ck_driver_application_checks CHECK (
    documents_check IN ('NOT_CHECKED', 'PASSED', 'FAILED')
    AND medical_check IN ('NOT_CHECKED', 'PASSED', 'FAILED')
    AND skills_check IN ('NOT_CHECKED', 'PASSED', 'FAILED'));
