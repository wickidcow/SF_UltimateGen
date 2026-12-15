package com.wickidcow.ultimategenerators;

/** Nominal balance settings; the core handles actual fuel ticks and coolant. */
final class ReactorBalance {
    static final int REACTION_CAPACITY = 256;
    static final int REACTION_OUTPUT = 8;
    static final int TINY_FUEL_SECONDS = 6;
    static final int SMALL_FUEL_SECONDS = 54;
    static final int URANIUM_FUEL_SECONDS = 216;

    static final int HEAVY_WATER_CAPACITY = 128;
    static final int HEAVY_WATER_CONSUMPTION = 9;
    static final int HEAVY_WATER_SECONDS = 120;

    static final int THERMAL_CAPACITY = 16_384;
    static final int THERMAL_OUTPUT = 448;
    static final int THERMAL_FUEL_SECONDS = 1_200;

    private ReactorBalance() {}

    static long nominalEnergy(int ticksPerSecond, int rate, int seconds) {
        if (ticksPerSecond <= 0 || rate <= 0 || seconds <= 0) {
            throw new IllegalArgumentException("Energy settings must be positive");
        }
        return Math.multiplyExact(Math.multiplyExact((long) ticksPerSecond, rate), seconds);
    }
}
