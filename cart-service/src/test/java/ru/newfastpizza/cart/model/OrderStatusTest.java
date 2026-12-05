package ru.newfastpizza.cart.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderStatusTest {

    @Test
    void customerCanCancelOnlyBeforeDriverAccepts() {
        assertTrue(OrderStatus.CREATED.isCancellableByCustomer());
        assertTrue(OrderStatus.ASSIGNED.isCancellableByCustomer());
        assertFalse(OrderStatus.PREPARING.isCancellableByCustomer());
        assertFalse(OrderStatus.ON_THE_WAY.isCancellableByCustomer());
        assertFalse(OrderStatus.DELIVERED.isCancellableByCustomer());
    }

    @Test
    void cancelledOrderCannotBeAcceptedByDriver() {
        assertFalse(OrderStatus.CANCELLED.canTransitionTo(OrderStatus.PREPARING));
    }

    @Test
    void happyPathTransitionsAreAllowed() {
        assertTrue(OrderStatus.CREATED.canTransitionTo(OrderStatus.ASSIGNED));
        assertTrue(OrderStatus.ASSIGNED.canTransitionTo(OrderStatus.PREPARING));
        assertTrue(OrderStatus.PREPARING.canTransitionTo(OrderStatus.ON_THE_WAY));
        assertTrue(OrderStatus.ON_THE_WAY.canTransitionTo(OrderStatus.DELIVERED));
    }

    @Test
    void stagesCannotBeSkippedAfterAcceptance() {
        assertFalse(OrderStatus.PREPARING.canTransitionTo(OrderStatus.DELIVERED));
        assertFalse(OrderStatus.PREPARING.canTransitionTo(OrderStatus.CANCELLED));
    }

    @Test
    void labelsMatchConceptDocument() {
        assertEquals("готовится", OrderStatus.PREPARING.getLabel());
        assertEquals("в пути", OrderStatus.ON_THE_WAY.getLabel());
        assertEquals("отменён", OrderStatus.CANCELLED.getLabel());
    }
}
