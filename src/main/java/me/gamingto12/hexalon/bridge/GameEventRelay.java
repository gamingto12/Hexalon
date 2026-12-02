package me.gamingto12.hexalon.bridge;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import me.gamingto12.api.HexalonApi;
import me.gamingto12.api.event.DiscordReadyEvent;
import me.gamingto12.api.event.GameEventMessagePreProcessEvent;
import me.gamingto12.api.event.GameEventType;
import me.gamingto12.api.event.Subscribe;
import me.gamingto12.hexalon.config.HexalonConfig;
import me.gamingto12.hexalon.config.Settings;
import me.gamingto12.hexalon.util.DiscordText;
import me.gamingto12.hexalon.util.Placeholders;
import me.gamingto12.hexalon.util.PlayerNames;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Announces joins, quits, deaths and server start/stop on Discord using the configured formats. */
public final class GameEventRelay
{
    private static final Duration STOP_MESSAGE_TIMEOUT = Duration.ofSeconds(5);

    private final Logger logger;
    private final HexalonConfig config;
    private final HexalonApi api;

    public GameEventRelay(Logger logger, HexalonConfig config, HexalonApi api)
    {
        this.logger = logger;
        this.config = config;
        this.api = api;
    }

    @Subscribe
    @SuppressWarnings("unused")
    public void onDiscordReady(DiscordReadyEvent event)
    {
        String chat = config.settings().chat().channel();
        if (api.channels().id(chat).isEmpty())
        {
            logger.warn("Discord connected, but channel '{}' is not set under discord.channels "
                    + "(expected '{}-id').", chat, chat);
            return;
        }
        announce(GameEventType.SERVER_START, null, Map.of());
    }

    public void playerJoined(Player player)
    {
        GameEventType type = player.hasPlayedBefore() ? GameEventType.JOIN : GameEventType.FIRST_JOIN;
        announce(type, player, Map.of());
    }

    public void playerQuit(Player player)
    {
        announce(GameEventType.QUIT, player, Map.of());
    }

    public void playerDied(Player player, String deathMessage)
    {
        announce(GameEventType.DEATH, player, Map.of("message", escape(deathMessage)));
    }

    /** Sends the stop message and waits briefly so it is delivered before the bot disconnects. */
    public void serverStopping()
    {
        if (!api.isConnected())
            return;
        String message = prepare(GameEventType.SERVER_STOP, null, Map.of());
        if (message == null)
            return;
        try
        {
            api.channels().send(config.settings().gameEvents().channel(), message).block(STOP_MESSAGE_TIMEOUT);
        }
        catch (RuntimeException error)
        {
            logger.warn("Could not send the server-stopped message to Discord", error);
        }
    }

    private void announce(GameEventType type, @Nullable Player player, Map<String, String> extra)
    {
        String message = prepare(type, player, extra);
        if (message == null)
            return;

        var event = api.events().call(new GameEventMessagePreProcessEvent(
                type, player, config.settings().gameEvents().channel(), message));
        if (event.isCancelled() || event.getMessage().isBlank())
            return;

        api.channels().send(event.getChannel(), event.getMessage()).subscribe(null,
                error -> logger.warn("Could not send a {} message to Discord", type, error));
    }

    /** @return the formatted message, or {@code null} if this event type is disabled. */
    private @Nullable String prepare(GameEventType type, @Nullable Player player, Map<String, String> extra)
    {
        Settings settings = config.settings();
        Settings.GameEvent event = settings.gameEvents().get(type);
        if (!event.enabled() || event.format().isBlank())
            return null;

        Map<String, String> values = new HashMap<>(extra);
        if (player != null)
        {
            PlayerNames names = PlayerNames.of(player);
            values.put("player", escape(names.preferred(settings.chat().useDisplayName())));
            values.put("username", escape(names.username()));
            values.put("displayname", escape(names.displayName()));
        }
        return Placeholders.apply(event.format(), values);
    }

    private String escape(String text)
    {
        return config.settings().chat().escapeMarkdown() ? DiscordText.escapeMarkdown(text) : text;
    }
}
