package com.wickidcow.ultimategenerators;

/** Retain the native four slots and dedicate one extra row to expanded storage. */
final class ExpandedSlots {
    static final int SIZE = 54;
    static final int DIVIDER = 49;
    private static final int[] INPUTS = {19, 20, 45, 46, 47, 48};
    private static final int[] OUTPUTS = {24, 25, 50, 51, 52, 53};

    private ExpandedSlots() {}

    static int[] inputs() {
        return INPUTS.clone();
    }

    static int[] outputs() {
        return OUTPUTS.clone();
    }
}
