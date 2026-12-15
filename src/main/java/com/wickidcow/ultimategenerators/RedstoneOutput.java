package com.wickidcow.ultimategenerators;

/** Pure redstone balance function; no scheduling or server access. */
final class RedstoneOutput {
    static final int MAX_POWER = 15;
    static final int ENERGY_PER_POWER = 256;

    private RedstoneOutput() {}

    static int energy(boolean enabled, int signal) {
        if (!enabled) {
            return 0;
        }
        return Math.max(0, Math.min(MAX_POWER, signal)) * ENERGY_PER_POWER;
    }
}
