package com.wickidcow.ultimategenerators;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/** Fixed five-by-five-by-five enclosure, with the core and two top shaft cells excluded. */
final class RainbowStructure {
    record Offset(int x, int y, int z) {}

    private static final List<Offset> GLASS = buildOffsets();

    private RainbowStructure() {}

    private static List<Offset> buildOffsets() {
        List<Offset> offsets = new ArrayList<>(122);
        // The first probe is cheap for incomplete/old preview columns.
        offsets.add(new Offset(-1, 0, 0));
        for (int y = -2; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if ((x == 0 && z == 0 && y >= 0) || (x == -1 && y == 0 && z == 0)) {
                        continue;
                    }
                    offsets.add(new Offset(x, y, z));
                }
            }
        }
        return List.copyOf(offsets);
    }

    static List<Offset> offsets() {
        return GLASS;
    }

    static boolean fitsSingleChunk(int x, int z) {
        int localX = Math.floorMod(x, 16);
        int localZ = Math.floorMod(z, 16);
        return localX >= 2 && localX <= 13 && localZ >= 2 && localZ <= 13;
    }

    static boolean complete(Predicate<Offset> glassAt) {
        for (Offset offset : GLASS) {
            if (!glassAt.test(offset)) {
                return false;
            }
        }
        return true;
    }

    /** Read optional weather before starting the fuel tick. Failure only disables the bonus. */
    static boolean optionalThunder(BooleanSupplier lookup) {
        try {
            return lookup.getAsBoolean();
        } catch (RuntimeException | LinkageError invalidWeather) {
            return false;
        }
    }

    static int weatherOutput(int base, boolean thunder, long room) {
        if (base <= 0) {
            return 0;
        }
        // The weather multiplier is optional. Never discard an already-paid
        // native tick because an extreme output rate would overflow int.
        if (!thunder || base > Integer.MAX_VALUE - base / 2) {
            return base;
        }
        int boosted = base + base / 2;
        return room >= boosted ? boosted : base;
    }
}
