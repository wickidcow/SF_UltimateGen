package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class GeneratorSpecTest {

    @Test
    void convertsSlimefunTicksToNominalFuelEnergy() {
        GeneratorSpec bio = new GeneratorSpec(12, 512, 40);
        assertEquals(24L, bio.nominalEnergyPerSecond());
        assertEquals(960L, bio.nominalFuelEnergy());
        assertEquals(720L, new GeneratorSpec(18, 512, 20).nominalFuelEnergy());
    }

    @Test
    void nominalFuelBudgetExceedsRefiningCost() {
        long biomassCost = 4L * 2 * 10;
        long bioRefiningCost = 8L * 2 * 10;
        assertEquals(720L, new GeneratorSpec(12, 512, 40).nominalFuelEnergy()
                - biomassCost - bioRefiningCost);
        long dieselRefiningCost = 8L * 2 * 15;
        assertEquals(1920L, new GeneratorSpec(24, 1024, 45).nominalFuelEnergy()
                - dieselRefiningCost);
    }

    @Test
    void rejectsNonPositiveFuelAndInvalidBuffer() {
        assertThrows(IllegalArgumentException.class, () -> new GeneratorSpec(0, 512, 40));
        assertThrows(IllegalArgumentException.class, () -> new GeneratorSpec(12, 11, 40));
        assertThrows(IllegalArgumentException.class, () -> new GeneratorSpec(12, 512, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new GeneratorSpec(12, 512, Integer.MAX_VALUE / 2 + 1));
    }

    @Test
    void nominalEnergyUsesLongArithmetic() {
        GeneratorSpec large = new GeneratorSpec(Integer.MAX_VALUE, Integer.MAX_VALUE, 100);
        assertEquals(429496729400L, large.nominalFuelEnergy());
        assertEquals(4294967294L, large.nominalEnergyPerSecond());
    }
}
