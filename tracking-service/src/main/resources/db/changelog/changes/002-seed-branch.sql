--liquibase formatted sql

--changeset newfastpizza:004-seed-branch
-- ЗАГЛУШКА: координаты центра Нижнего Новгорода. Замените на реальный адрес и координаты филиала
-- (новой миграцией UPDATE branch ... либо правкой этого файла до первого запуска).
INSERT INTO branch (name, address, latitude, longitude)
VALUES ('NewFastPizza — главный филиал', 'Нижний Новгород (замените на адрес филиала)', 56.3269, 44.0059);
