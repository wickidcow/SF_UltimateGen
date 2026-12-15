package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReactorBalanceTest {
    @Test
    void reactionFuelProgressionUsesNominalSlimefunTicks() {
        assertEquals(96L, ReactorBalance.nominalEnergy(2, ReactorBalance.REACTION_OUTPUT,
                ReactorBalance.TINY_FUEL_SECONDS));
        assertEquals(864L, ReactorBalance.nominalEnergy(2, ReactorBalance.REACTION_OUTPUT,
                ReactorBalance.SMALL_FUEL_SECONDS));
        assertEquals(3456L, ReactorBalance.nominalEnergy(2, ReactorBalance.REACTION_OUTPUT,
                ReactorBalance.URANIUM_FUEL_SECONDS));
    }

    @Test
    void thermalFuelProducesMoreThanItsHeavyWaterRefiningCost() {
        long generated = ReactorBalance.nominalEnergy(2, ReactorBalance.THERMAL_OUTPUT,
                ReactorBalance.THERMAL_FUEL_SECONDS);
        // The pinned core consumes one coolant every 50 progressing Slimefun ticks.
        long coolantCells = ReactorBalance.THERMAL_FUEL_SECONDS * 2L / 50L;
        long refining = ReactorBalance.nominalEnergy(2, ReactorBalance.HEAVY_WATER_CONSUMPTION,
                ReactorBalance.HEAVY_WATER_SECONDS) * coolantCells * 2L;
        assertEquals(48L, coolantCells);
        assertEquals(1_075_200L, generated);
        assertEquals(207_360L, refining);
        assertTrue(generated > refining);
    }

    @Test
    void rejectsOverflowAndInvalidEnergyArguments() {
        assertThrows(IllegalArgumentException.class, () -> ReactorBalance.nominalEnergy(0, 1, 1));
        assertThrows(ArithmeticException.class, () -> ReactorBalance.nominalEnergy(
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));
    }
}
