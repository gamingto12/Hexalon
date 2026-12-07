package me.gamingto12.hexalon.discord;

import java.time.Duration;
import java.util.Optional;

import org.bukkit.plugin.Plugin;
import org.slf4j.Logger;

import discord4j.core.DiscordClientBuilder;
import discord4j.core.GatewayDiscordClient;
import discord4j.core.object.presence.ClientActivity;
import discord4j.core.object.presence.ClientPresence;
import discord4j.core.shard.MemberRequestFilter;
import discord4j.gateway.intent.Intent;
import discord4j.gateway.intent.IntentSet;
import me.gamingto12.api.discord.DiscordChannels;
import me.gamingto12.api.event.DiscordReadyEvent;
import me.gamingto12.api.event.DiscordShutdownEvent;
import me.gamingto12.api.event.EventBus;
import me.gamingto12.hexalon.config.HexalonConfig;
import reactor.core.Disposable;

/** Owns the Discord4J connection: login, presence and logout. */
public final class DiscordService
{
    private static final Duration LOGOUT_TIMEOUT = Duration.ofSeconds(10);

    // MESSAGE_CONTENT is privileged: enable it for the bot in the Discord developer portal.
    // GUILD_MEMBERS is not needed; roles and names come with each message event.
    private static final IntentSet INTENTS = IntentSet.of(
            Intent.GUILDS, Intent.GUILD_MESSAGES, Intent.MESSAGE_CONTENT);

    private final Logger logger;
    private final HexalonConfig config;
    private final EventBus events;
    private final ChannelRegistry channels;

    private volatile GatewayDiscordClient client;
    private Disposable pendingLogin; // guarded by this

    public DiscordService(Plugin plugin, HexalonConfig config, EventBus events)
    {
        this.logger = plugin.getSLF4JLogger();
        this.config = config;
        this.events = events;
        this.channels = new ChannelRegistry(config, this::client);
    }

    public DiscordChannels channels()
    {
        return channels;
    }

    public Optional<GatewayDiscordClient> client()
    {
        return Optional.ofNullable(client);
    }

    public boolean isConnected()
    {
        return client != null;
    }

    /**
     * Starts logging in without blocking. Does nothing if already connected or connecting.
     */
    public synchronized void start()
    {
        if (client != null || pendingLogin != null)
            return;

        String token = config.settings().discord().token();
        if (token.isBlank())
        {
            logger.warn("discord.token is not set in config.yml; the Discord bridge is disabled.");
            return;
        }

        pendingLogin = DiscordClientBuilder.create(token).build()
                .gateway()
                .setEnabledIntents(INTENTS)
                .setMemberRequestFilter(MemberRequestFilter.none())
                .setInitialPresence(shard -> presence())
                .login()
                .subscribe(this::onLoggedIn, this::onLoginFailed);
    }

    private void onLoggedIn(GatewayDiscordClient gateway)
    {
        synchronized (this)
        {
            pendingLogin = null;
            client = gateway;
        }

        logger.info("Connected to Discord.");
        events.call(new DiscordReadyEvent(gateway));
    }

    private synchronized void onLoginFailed(Throwable error)
    {
        pendingLogin = null;
        logger.error("Could not log in to Discord. Check discord.token and the server's network access.", error);
    }

    /** Logs out, waiting briefly for the connection to close. Safe to call when not connected. */
    public void stop()
    {
        GatewayDiscordClient gateway;
        synchronized (this)
        {
            if (pendingLogin != null)
            {
                pendingLogin.dispose();
                pendingLogin = null;
            }
            gateway = client;
            client = null;
        }
        if (gateway == null)
            return;

        try
        {
            events.call(new DiscordShutdownEvent(gateway));
            gateway.logout().block(LOGOUT_TIMEOUT);
        }
        catch (RuntimeException error)
        {
            logger.warn("Discord did not shut down cleanly.", error);
        }
    }

    /** Applies the configured activity to the running bot. */
    public void refreshPresence()
    {
        GatewayDiscordClient gateway = client;
        if (gateway != null)
            gateway.updatePresence(presence()).subscribe(null,
                    error -> logger.warn("Could not update the bot's activity.", error));
    }

    private ClientPresence presence()
    {
        String activity = config.settings().discord().activity();
        return activity.isBlank()
                ? ClientPresence.online()
                : ClientPresence.online(ClientActivity.watching(activity));
    }
}
