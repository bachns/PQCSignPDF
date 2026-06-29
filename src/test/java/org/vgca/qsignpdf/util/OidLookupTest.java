package org.vgca.qsignpdf.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OidLookupTest {

    @Test
    void testLookupSha256Oid() {
        OidLookup lookup = OidLookup.getInstance();
        OidLookup.OidInfo info = lookup.getName("2.16.840.1.101.3.4.2.1");
        assertEquals("SHA-256", info.name());
    }

    @Test
    void testLookupSha384Oid() {
        OidLookup lookup = OidLookup.getInstance();
        OidLookup.OidInfo info = lookup.getName("2.16.840.1.101.3.4.2.10");
        assertEquals("SHA3-512", info.name());
    }
}