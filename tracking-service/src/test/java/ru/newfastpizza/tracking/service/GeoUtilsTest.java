package ru.newfastpizza.tracking.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GeoUtilsTest {

    @Test
    void samePointIsZero() {
        assertEquals(0.0, GeoUtils.distanceMeters(56.3269, 44.0059, 56.3269, 44.0059), 0.001);
    }

    @Test
    void oneDegreeOfLatitudeIsAbout111Km() {
        assertEquals(111_195.0, GeoUtils.distanceMeters(56.0, 44.0, 57.0, 44.0), 500.0);
    }
}
