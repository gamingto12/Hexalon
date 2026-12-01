package me.gamingto12.hexalon.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

class PlaceholdersTest
{
    @Test
    void replacesKnownTokens()
    {
        assertEquals("**Steve** » hi",
                Placeholders.apply("**{player}** » {message}", Map.of("player", "Steve", "message", "hi")));
    }

    @Test
    void leavesUnknownTokensUntouched()
    {
        assertEquals("{nope} Steve", Placeholders.apply("{nope} {name}", Map.of("name", "Steve")));
    }

    @Test
    void doesNotRescanInsertedValues()
    {
        // A player typing "{player}" must not be expanded into another placeholder's value.
        assertEquals("Steve: {player}",
                Placeholders.apply("{player}: {message}", Map.of("player", "Steve", "message", "{player}")));
    }

    @Test
    void treatsRegexCharactersInValuesLiterally()
    {
        assertEquals("cost $1 \\0", Placeholders.apply("cost {v}", Map.of("v", "$1 \\0")));
    }
}
