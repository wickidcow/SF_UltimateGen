package com.wickidcow.ultimategenerators;

/** Stable storage identifiers and provisional capacity progression. */
enum StorageTier {
    BASIC("SFUG_BASIC_ELECTRICITY_STORAGE", "Basic", 1_048_576L),
    ADVANCED("SFUG_ADVANCED_ELECTRICITY_STORAGE", "Advanced", 4_194_304L),
    ALPHA("SFUG_ALPHA_ELECTRICITY_STORAGE", "Alpha", 16_777_216L),
    BETA("SFUG_BETA_ELECTRICITY_STORAGE", "Beta", 67_108_864L),
    GAMMA("SFUG_GAMMA_ELECTRICITY_STORAGE", "Gamma", 268_435_456L),
    LAMBDA("SFUG_LAMBDA_ELECTRICITY_STORAGE", "Lambda", 1_073_741_824L),
    KAPPA("SFUG_KAPPA_ELECTRICITY_STORAGE", "Kappa", 2_147_483_648L),
    PHI("SFUG_PHI_ELECTRICITY_STORAGE", "Phi", 4_294_967_296L);

    private final String itemId;
    private final String title;
    private final long capacity;

    StorageTier(String itemId, String title, long capacity) {
        this.itemId = itemId;
        this.title = title;
        this.capacity = capacity;
    }

    String itemId() {
        return itemId;
    }

    String title() {
        return title;
    }

    long capacity() {
        return capacity;
    }

    int legacyCapacity() {
        // Older consumers of the int API must never see a negative wrapped capacity.
        return (int) Math.min(capacity, Integer.MAX_VALUE);
    }
}
