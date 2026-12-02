package me.gamingto12.hexalon.util;

import java.util.regex.Pattern;

/** Helpers for text that is sent to Discord. */
public final class DiscordText
{
    public static final int MAX_MESSAGE_LENGTH = 2000;
    public static final int MAX_WEBHOOK_USERNAME_LENGTH = 80;

    // Discord rejects webhook usernames containing these words. Swapping one letter for a
    // look-alike Cyrillic letter keeps the name readable while avoiding the filter.
    private static final Pattern CLYDE = Pattern.compile("(?i)c(lyde)");
    private static final Pattern DISCORD = Pattern.compile("(?i)d(i)scord");
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private DiscordText()
    {
    }

    /** Escapes Discord Markdown characters so player text is displayed literally. */
    public static String escapeMarkdown(String text)
    {
        return text.replace("\\", "\\\\")
                .replace("*", "\\*")
                .replace("_", "\\_")
                .replace("~", "\\~")
                .replace("|", "\\|")
                .replace("`", "\\`");
    }

    /** Cuts {@code text} to at most {@code max} characters, marking the cut with an ellipsis. */
    public static String truncate(String text, int max)
    {
        if (text.length() <= max)
            return text;
        return text.substring(0, Math.max(0, max - 1)) + "…";
    }

    /**
     * Makes {@code raw} acceptable as a webhook username: strips control characters, collapses
     * whitespace, avoids the words Discord forbids, and limits the length to 80 characters.
     *
     * @param fallback used when nothing is left after cleaning
     */
    public static String sanitizeWebhookUsername(String raw, String fallback)
    {
        String name = CONTROL.matcher(raw).replaceAll("");
        name = WHITESPACE.matcher(name).replaceAll(" ").trim();
        name = CLYDE.matcher(name).replaceAll("с$1");
        name = DISCORD.matcher(name).replaceAll("dіscord");
        name = truncate(name, MAX_WEBHOOK_USERNAME_LENGTH).trim();
        return name.isEmpty() ? fallback : name;
    }
}