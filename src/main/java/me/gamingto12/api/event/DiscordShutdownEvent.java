package me.gamingto12.api.event;

import discord4j.core.GatewayDiscordClient;
import lombok.Getter;

/** Fired just before the Discord bot logs out, while the client is still usable. */
@Getter
public final class DiscordShutdownEvent extends HexalonEvent
{
    private final GatewayDiscordClient client;

    public DiscordShutdownEvent(GatewayDiscordClient client)
    {
        this.client = client;
    }

}