package me.gamingto12.api;

import java.util.Optional;

import discord4j.core.GatewayDiscordClient;
import me.gamingto12.api.command.CommandRegistry;
import me.gamingto12.api.discord.DiscordChannels;
import me.gamingto12.api.event.EventBus;
import me.gamingto12.api.link.AccountLinks;
import me.gamingto12.api.webhook.WebhookService;

/**
 * Entry point for other plugins that want to integrate with Hexalon's Discord bridge.
 *
 * <pre>{@code
 * HexalonApi api = HexalonApi.get();
 * api.events().subscribe(myPlugin, new MyListener());
 * api.commands().register(myPlugin, new MySlashCommand());
 * api.channels().send("chat", "Hello from my plugin!").subscribe();
 * }</pre>
 *
 * Declare Hexalon as a dependency in your {@code paper-plugin.yml} / {@code plugin.yml} so it is
 * loaded before your plugin. Everything registered through this API is removed automatically when
 * the owning plugin is disabled.
 */
public interface HexalonApi
{
    /**
     * @return the running API instance
     * @throws IllegalStateException if Hexalon has not been enabled
     */
    static HexalonApi get()
    {
        return HexalonApiProvider.get();
    }

    /** @return whether Hexalon is currently enabled and its API can be used. */
    static boolean isAvailable()
    {
        return HexalonApiProvider.isAvailable();
    }

    /** @return the Hexalon version string. */
    String version();

    /** @return whether the Discord bot is currently logged in. */
    boolean isConnected();

    /** @return the Discord4J client, or empty while the bot is not connected. */
    Optional<GatewayDiscordClient> client();

    /** @return the event bus used for Hexalon events (see {@code me.gamingto12.api.event}). */
    EventBus events();

    /** @return the registry for Discord slash commands. */
    CommandRegistry commands();

    /** @return the configured, named Discord channels. */
    DiscordChannels channels();

    /** @return the service that posts messages through Discord webhooks. */
    WebhookService webhooks();

    /** @return the account linking service */
    AccountLinks links();
}