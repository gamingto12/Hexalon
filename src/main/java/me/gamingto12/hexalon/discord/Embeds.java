package me.gamingto12.hexalon.discord;

import java.time.Instant;

import discord4j.core.spec.EmbedCreateSpec;
import discord4j.rest.util.Color;

/** Embed styles shared by Hexalon's Discord replies. */
public final class Embeds
{
    public static final int SUCCESS = 0x22C55E;
    public static final int ERROR = 0xD64545;
    public static final int WARNING = 0xF59E0B;
    public static final int INFO = 0x3B82F6;
    public static final int PURPLE = 0x7C3AED;

    private Embeds()
    {
    }

    public static EmbedCreateSpec of(String title, String description, int color)
    {
        return EmbedCreateSpec.builder()
                .title(title)
                .description(description)
                .color(Color.of(color))
                .timestamp(Instant.now())
                .build();
    }

    public static EmbedCreateSpec error(String title, String description)
    {
        return of(title, description, ERROR);
    }
}