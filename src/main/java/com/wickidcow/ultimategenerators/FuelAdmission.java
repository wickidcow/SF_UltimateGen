package com.wickidcow.ultimategenerators;

import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

/** Shared admission and optional-output arithmetic, independent of world/storage APIs. */
final class FuelAdmission {
    private FuelAdmission() {}

    /** Negative means an invalid stored charge, not usable free buffer. */
    static long availableRoom(long capacity, long charge) {
        return capacity > 0L && charge >= 0L && charge <= capacity ? capacity - charge : -1L;
    }

    static boolean hasRoom(long capacity, long charge, int outputPerTick) {
        return outputPerTick > 0 && availableRoom(capacity, charge) >= outputPerTick;
    }

    /**
     * Called after native fuel has progressed and paid its base output. If a
     * nonessential bonus probe fails, the already-generated energy must survive.
     */
    static int withOptionalBonus(int paidBase, int bonus, long capacity,
                                 LongSupplier storedCharge, BooleanSupplier bonusActive) {
        if (paidBase <= 0 || bonus <= 0 || paidBase > Integer.MAX_VALUE - bonus) {
            return paidBase;
        }
        try {
            if (availableRoom(capacity, storedCharge.getAsLong()) < (long) paidBase + bonus) {
                return paidBase;
            }
            return bonusActive.getAsBoolean() ? paidBase + bonus : paidBase;
        } catch (RuntimeException | LinkageError invalidOptionalState) {
            // Avoid losing an already-paid native tick to a nonessential bonus.
            return paidBase;
        }
    }
}
