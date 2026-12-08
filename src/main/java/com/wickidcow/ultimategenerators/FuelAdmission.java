package com.wickidcow.ultimategenerators;

/** Shared idle-fuel admission arithmetic, independent of world and storage APIs. */
final class FuelAdmission {
    private FuelAdmission() {}

    static boolean hasRoom(long capacity, long charge, int outputPerTick) {
        // Check both bounds before subtraction. In particular, negative or
        // out-of-range persisted values must never become artificial room.
        return outputPerTick > 0 && capacity > 0L && charge >= 0L && charge <= capacity
                && capacity - charge >= outputPerTick;
    }
}
