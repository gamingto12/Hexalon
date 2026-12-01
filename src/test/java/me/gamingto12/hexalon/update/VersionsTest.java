package me.gamingto12.hexalon.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VersionsTest
{
    @Test
    void comparesNumericallyNotLexically()
    {
        assertTrue(Versions.compare("1.10.0", "1.9.9") > 0);
        assertTrue(Versions.compare("1.2.3", "1.2.4") < 0);
        assertTrue(Versions.compare("2", "1.99.99") > 0);
    }

    @Test
    void missingTrailingPartsCountAsZero()
    {
        assertEquals(0, Versions.compare("1.2", "1.2.0"));
        assertEquals(0, Versions.compare("1.2.0.0", "1.2"));
    }

    @Test
    void acceptsOnlyDottedNumbers()
    {
        assertTrue(Versions.isDotted("1.3.0"));
        assertTrue(Versions.isDotted("7"));
        assertFalse(Versions.isDotted("1.3.0-rc1"));
        assertFalse(Versions.isDotted("v1.3.0"));
        assertFalse(Versions.isDotted(""));
        assertFalse(Versions.isDotted("<html>"));
    }
}
