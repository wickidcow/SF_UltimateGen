package com.wickidcow.ultimategenerators;

import java.util.UUID;

/** A single canonical UUID and an installation-specific token. */
record CrystalLink(UUID crystalId, UUID token) {
    String encode() {
        return crystalId + ";" + token;
    }

    static CrystalLink decode(String value) {
        if (value == null || value.length() != 73 || value.charAt(36) != ';') {
            return null;
        }
        try {
            CrystalLink link = new CrystalLink(UUID.fromString(value.substring(0, 36)),
                    UUID.fromString(value.substring(37)));
            return link.encode().equals(value) ? link : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
