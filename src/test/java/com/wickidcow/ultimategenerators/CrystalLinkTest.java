package com.wickidcow.ultimategenerators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CrystalLinkTest {
    @Test
    void roundTripRequiresBothCanonicalUuids() {
        CrystalLink link = new CrystalLink(UUID.randomUUID(), UUID.randomUUID());
        assertEquals(link, CrystalLink.decode(link.encode()));
        assertNull(CrystalLink.decode(null));
        assertNull(CrystalLink.decode("invalid"));
        assertNull(CrystalLink.decode(link.crystalId().toString()));
        assertNull(CrystalLink.decode(link.encode() + ";extra"));
        assertNull(CrystalLink.decode("z" + link.encode().substring(1)));
    }
}
