package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class RedstoneOutputTest {
    @Test
    void everySignalLevelHasBoundedLinearOutput() {
        for (int power = 0; power <= 15; power++) {
            assertEquals(power * 256, RedstoneOutput.energy(true, power));
            assertEquals(0, RedstoneOutput.energy(false, power));
        }
        assertEquals(0, RedstoneOutput.energy(true, Integer.MIN_VALUE));
        assertEquals(3840, RedstoneOutput.energy(true, Integer.MAX_VALUE));
        assertEquals(0, RedstoneOutput.energy(false, Integer.MAX_VALUE));
    }
}
