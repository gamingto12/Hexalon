package me.gamingto12.hexalon;

import java.util.Optional;

import discord4j.core.GatewayDiscordClient;
import me.gamingto12.api.HexalonApi;
import me.gamingto12.api.command.CommandRegistry;
import me.gamingto12.api.discord.DiscordChannels;
import me.gamingto12.api.event.EventBus;
import me.gamingto12.api.link.AccountLinks;
import me.gamingto12.api.webhook.WebhookService;
import me.gamingto12.hexalon.discord.DiscordService;

/** The {@link HexalonApi} backed by Hexalon's own services. */
final class HexalonApiImpl implements HexalonApi
{
    private final String version;
    private final DiscordService discord;
    private final EventBus events;
    private final CommandRegistry commands;
    private final WebhookService webhooks;
    private final AccountLinks links;

    HexalonApiImpl(String version, DiscordService discord, EventBus events,
                   CommandRegistry commands, WebhookService webhooks, AccountLinks links)
    {
        this.version = version;
        this.discord = discord;
        this.events = events;
        this.commands = commands;
        this.webhooks = webhooks;
        this.links = links;
    }

    @Override
    public String version()
    {
        return version;
    }

    @Override
    public boolean isConnected()
    {
        return discord.isConnected();
    }

    @Override
    public Optional<GatewayDiscordClient> client()
    {
        return discord.client();
    }

    @Override
    public EventBus events()
    {
        return events;
    }

    @Override
    public CommandRegistry commands()
    {
        return commands;
    }

    @Override
    public DiscordChannels channels()
    {
        return discord.channels();
    }

    @Override
    public WebhookService webhooks()
    {
        return webhooks;
    }

    @Override
    public AccountLinks links()
    {
        return links;
    }
}