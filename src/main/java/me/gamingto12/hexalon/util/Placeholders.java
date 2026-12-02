package me.gamingto12.hexalon.util;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces {@code {name}} tokens in config templates. */
public final class Placeholders
{
    private static final Pattern TOKEN = Pattern.compile("\\{([A-Za-z0-9_-]+)}");

    private Placeholders()
    {
    }

    /**
     * Single-pass replacement: values are never re-scanned, so a value that itself contains
     * {@code {token}} text is inserted literally. Unknown tokens are left untouched.
     */
    public static String apply(String template, Map<String, String> values)
    {
        Matcher matcher = TOKEN.matcher(template);
        StringBuilder out = new StringBuilder(template.length() + 16);
        while (matcher.find())
        {
            String value = values.get(matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(value != null ? value : matcher.group()));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}