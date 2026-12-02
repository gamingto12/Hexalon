package me.gamingto12.hexalon.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DiscordTextTest
{
    @Test
    void escapesMarkdownCharacters()
    {
        assertEquals("\\*hi\\* \\_there\\_ \\~x\\~ \\|y\\| \\`z\\` a\\\\b",
                DiscordText.escapeMarkdown("*hi* _there_ ~x~ |y| `z` a\\b"));
    }

    @Test
    void truncateKeepsShortTextAndMarksCuts()
    {
        assertEquals("abc", DiscordText.truncate("abc", 3));
        assertEquals("ab…", DiscordText.truncate("abcdef", 3));
    }

    @Test
    void webhookUsernameAvoidsForbiddenWords()
    {
        String clyde = DiscordText.sanitizeWebhookUsername("MrClyde", "x");
        String discord = DiscordText.sanitizeWebhookUsername("DISCORD_fan", "x");
        assertFalse(clyde.toLowerCase().contains("clyde"));
        assertFalse(discord.toLowerCase().contains("discord"));
        assertEquals("MrClyde".length(), clyde.length());
    }

    @Test
    void webhookUsernameIsCleanedAndLimited()
    {
        assertEquals("[Admin] Steve", DiscordText.sanitizeWebhookUsername("  [Admin]\u0000   Steve ", "x"));
        assertEquals("fallback", DiscordText.sanitizeWebhookUsername("   ", "fallback"));
        assertTrue(DiscordText.sanitizeWebhookUsername("a".repeat(200), "x").length() <= 80);
    }
}
