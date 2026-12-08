package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FuelAdmissionTest {
    @Test
    void admitsExactlyOneTickButNotOneJouleLess() {
        long capacity = ReactorBalance.THERMAL_CAPACITY;
        int rate = ReactorBalance.THERMAL_OUTPUT;
        assertTrue(FuelAdmission.hasRoom(capacity, 0L, rate));
        assertTrue(FuelAdmission.hasRoom(capacity, capacity - rate, rate));
        assertFalse(FuelAdmission.hasRoom(capacity, capacity - rate + 1L, rate));
        assertFalse(FuelAdmission.hasRoom(capacity, capacity, rate));
        assertFalse(FuelAdmission.hasRoom(rate - 1L, 0L, rate));
    }

    @Test
    void rejectsInvalidChargeWithoutOverflow() {
        assertFalse(FuelAdmission.hasRoom(100L, -1L, 10));
        assertFalse(FuelAdmission.hasRoom(100L, 101L, 10));
        assertFalse(FuelAdmission.hasRoom(Long.MAX_VALUE, Long.MIN_VALUE, 1));
        assertTrue(FuelAdmission.hasRoom(Long.MAX_VALUE, Long.MAX_VALUE - 1L, 1));
        assertFalse(FuelAdmission.hasRoom(Long.MAX_VALUE, Long.MAX_VALUE, 1));
        assertFalse(FuelAdmission.hasRoom(Long.MIN_VALUE, 0L, 1));
        assertFalse(FuelAdmission.hasRoom(100L, 0L, 0));
        assertFalse(FuelAdmission.hasRoom(100L, 0L, -1));
    }
}
