package ru.newfastpizza.tracking.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Параметры доставки и назначения.
 *
 * @param preparationMinutes время приготовления, минут (входит в ориентировочное время)
 * @param assignmentTimeout  сколько ждём подтверждения от водителя, прежде чем назначить другого
 * @param locationTtl        сколько живёт позиция водителя в Redis; позже водитель считается офлайн
 * @param averageSpeedKmh    средняя скорость для приближённого расчёта, км/ч
 * @param roadFactor         коэффициент «дорога длиннее прямой» для приближённого расчёта
 */
@ConfigurationProperties(prefix = "app.delivery")
public record DeliveryProperties(
        int preparationMinutes,
        Duration assignmentTimeout,
        Duration locationTtl,
        double averageSpeedKmh,
        double roadFactor) {
}
