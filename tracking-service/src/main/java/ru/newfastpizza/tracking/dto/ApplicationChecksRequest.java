package ru.newfastpizza.tracking.dto;

import ru.newfastpizza.tracking.model.CheckStatus;

/**
 * Отметки администратора о проверках кандидата. Поле {@code null} означает «не менять».
 *
 * @param documentsCheck проверка документов
 * @param medicalCheck   предварительный медосмотр
 * @param skillsCheck    проверка навыков / испытание
 */
public record ApplicationChecksRequest(CheckStatus documentsCheck, CheckStatus medicalCheck, CheckStatus skillsCheck) {
}
