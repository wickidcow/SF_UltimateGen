package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RainbowStructureTest {
    @Test
    void exactly122UniqueGlassCellsAndThreeExcludedCoreShaftCells() {
        var offsets = new HashSet<>(RainbowStructure.offsets());
        assertEquals(122, offsets.size());
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    assertEquals(!(x == 0 && z == 0 && y >= 0),
                            offsets.contains(new RainbowStructure.Offset(x, y, z)));
                }
            }
        }
    }

    @Test
    void failsFastAndNeverExceedsFixedBudget() {
        AtomicInteger visited = new AtomicInteger();
        assertFalse(RainbowStructure.complete(offset -> {
            visited.incrementAndGet();
            return false;
        }));
        assertEquals(1, visited.get());
        visited.set(0);
        assertTrue(RainbowStructure.complete(offset -> {
            visited.incrementAndGet();
            return true;
        }));
        assertEquals(122, visited.get());
        for (var missing : RainbowStructure.offsets()) {
            assertFalse(RainbowStructure.complete(offset -> !offset.equals(missing)));
        }
    }

    @Test
    void sameChunkBoundsWorkForNegativeCoordinates() {
        for (int x = -32; x <= 32; x++) {
            for (int z = -32; z <= 32; z++) {
                boolean expected = (x - 2 >> 4) == (x + 2 >> 4) && (z - 2 >> 4) == (z + 2 >> 4);
                assertEquals(expected, RainbowStructure.fitsSingleChunk(x, z));
            }
        }
    }

    @Test
    void weatherLookupErrorsDisableOnlyTheOptionalBonus() {
        assertTrue(RainbowStructure.optionalThunder(() -> true));
        assertFalse(RainbowStructure.optionalThunder(() -> false));
        assertFalse(RainbowStructure.optionalThunder(() -> {
            throw new IllegalStateException("weather unavailable");
        }));
        assertFalse(RainbowStructure.optionalThunder(() -> {
            throw new LinkageError("weather API unavailable");
        }));
        assertEquals(768, RainbowStructure.weatherOutput(
                768, RainbowStructure.optionalThunder(() -> {
                    throw new IllegalStateException("world unloaded");
                }), 32768));
    }

    @Test
    void weatherBonusRequiresRealFuelOutputAndBufferRoom() {
        assertEquals(0, RainbowStructure.weatherOutput(0, true, 32768));
        assertEquals(768, RainbowStructure.weatherOutput(768, false, 32768));
        assertEquals(1152, RainbowStructure.weatherOutput(768, true, 1152));
        assertEquals(768, RainbowStructure.weatherOutput(768, true, 1151));
        assertEquals(768, RainbowStructure.weatherOutput(768, true,
                FuelAdmission.availableRoom(32768L, -1L)));
        assertEquals(768, RainbowStructure.weatherOutput(768, true,
                FuelAdmission.availableRoom(32768L, 32769L)));
        // A defensive high-output bound cannot erase an already-paid fuel tick.
        assertEquals(Integer.MAX_VALUE, RainbowStructure.weatherOutput(Integer.MAX_VALUE, true, Long.MAX_VALUE));
        assertEquals(Integer.MAX_VALUE, RainbowStructure.weatherOutput(Integer.MAX_VALUE, false, Long.MAX_VALUE));
    }
}
