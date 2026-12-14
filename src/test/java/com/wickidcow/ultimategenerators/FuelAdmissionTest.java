package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;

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
    void optionalBonusPreservesPaidNativeOutputOnMalformedChargeOrEntityFailures() {
        assertEquals(400, FuelAdmission.withOptionalBonus(400, 256, 1000,
                () -> { throw new NumberFormatException("stored charge"); }, () -> true));
        assertEquals(400, FuelAdmission.withOptionalBonus(400, 256, 1000,
                () -> 0L, () -> { throw new IllegalStateException("crystal despawned"); }));
        assertEquals(400, FuelAdmission.withOptionalBonus(400, 256, 1000,
                () -> 0L, () -> { throw new LinkageError("optional entity API"); }));
        assertEquals(400, FuelAdmission.withOptionalBonus(400, 256, 1000,
                () -> 0L, () -> false));
    }

    @Test
    void optionalBonusRequiresValidExactRoomAndNeverOverflows() {
        assertEquals(-1L, FuelAdmission.availableRoom(100L, -1L));
        assertEquals(-1L, FuelAdmission.availableRoom(100L, 101L));
        assertEquals(-1L, FuelAdmission.availableRoom(0L, 0L));
        assertEquals(Long.MAX_VALUE, FuelAdmission.availableRoom(Long.MAX_VALUE, 0L));
        assertEquals(656, FuelAdmission.withOptionalBonus(400, 256, 656, () -> 0L, () -> true));
        assertEquals(400, FuelAdmission.withOptionalBonus(400, 256, 655, () -> 0L, () -> true));
        assertEquals(400, FuelAdmission.withOptionalBonus(400, 256, 1000, () -> -1L, () -> true));
        assertEquals(400, FuelAdmission.withOptionalBonus(400, 256, 1000, () -> 1001L, () -> true));
        assertEquals(Integer.MAX_VALUE, FuelAdmission.withOptionalBonus(
                Integer.MAX_VALUE, 256, Long.MAX_VALUE, () -> 0L, () -> true));
    }

    @Test
    void optionalBonusSkipsStorageAndCrystalQueriesWhenNoTickOrRoom() {
        AtomicInteger reads = new AtomicInteger();
        assertEquals(0, FuelAdmission.withOptionalBonus(0, 256, 1000,
                () -> { reads.incrementAndGet(); return 0L; }, () -> true));
        assertEquals(0, reads.get());
        assertEquals(400, FuelAdmission.withOptionalBonus(400, 256, 655,
                () -> 0L, () -> { reads.incrementAndGet(); return true; }));
        assertEquals(0, reads.get());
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
