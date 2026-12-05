package ru.newfastpizza.cart.dto;

import java.math.BigDecimal;

/**
 * Предварительный расчёт: стоимость корзины и ориентировочное время доставки.
 *
 * @param itemsTotal      стоимость корзины
 * @param distanceMeters  расстояние от филиала, метров
 * @param etaMinutes      ориентировочное время доставки, минут
 * @param latitude        широта точки доставки
 * @param longitude       долгота точки доставки
 * @param resolvedAddress адрес, найденный геокодером
 */
public record EstimateResponse(BigDecimal itemsTotal, int distanceMeters, int etaMinutes, double latitude, double longitude, String resolvedAddress) {
}
