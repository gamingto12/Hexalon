package me.gamingto12.api.event;

import discord4j.core.GatewayDiscordClient;
import lombok.Getter;

/**
 * Fired once the Discord bot has logged in (including after a reconnect that creates a new
 * client, such as {@code /hexalon reload} with a changed token). Attach your own Discord4J event
 * handlers to {@link #getClient()} here.
 */
@Getter
public final class DiscordReadyEvent extends HexalonEvent
{
    private final GatewayDiscordClient client;

    public DiscordReadyEvent(GatewayDiscordClient client)
    {
        this.client = client;
    }

}