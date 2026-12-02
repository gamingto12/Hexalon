package me.gamingto12.hexalon.bridge;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.bukkit.entity.Player;
import org.slf4j.Logger;

import me.gamingto12.api.HexalonApi;
import me.gamingto12.api.event.GameChatMessagePreProcessEvent;
import me.gamingto12.hexalon.config.Settings;
import me.gamingto12.hexalon.config.HexalonConfig;
import me.gamingto12.hexalon.util.DiscordText;
import me.gamingto12.hexalon.util.PlayerNames;
import me.gamingto12.hexalon.util.Placeholders;

/**
 * Sends in-game chat to Discord, either through a webhook (player name and skin head as the
 * message author) or as a formatted bot message. If the webhook fails for any reason the message is
 * delivered as a normal bot message instead, so chat is never lost.
 */
public final class GameChatRelay
{
    private static final long WARN_INTERVAL_MILLIS = 60_000;

    private final Logger logger;
    private final HexalonConfig config;
    private final HexalonApi api;
    private final AtomicLong lastWebhookWarning = new AtomicLong();

    public GameChatRelay(Logger logger, HexalonConfig config, HexalonApi api)
    {
        this.logger = logger;
        this.config = config;
        this.api = api;
    }

    /** Called from the async chat thread with the plain-text message. */
    public void relay(Player player, String message)
    {
        if (message.isBlank())
            return;

        Settings.Chat chat = config.settings().chat();
        var event = api.events().call(new GameChatMessagePreProcessEvent(player, chat.channel(), message));
        if (event.isCancelled() || event.getMessage().isBlank())
            return;

        String channel = event.getChannel();
        String text = chat.escapeMarkdown() ? DiscordText.escapeMarkdown(event.getMessage()) : event.getMessage();

        if (api.webhooks().isEnabled())
        {
            api.webhooks().sendAsPlayer(channel, player, text).whenComplete((ignored, error) ->
            {
                if (error == null)
                    return;
                warnWebhookFailure(error);
                sendPlain(channel, player, text);
            });
        }
        else
            sendPlain(channel, player, text);
    }

    private void sendPlain(String channel, Player player, String escapedMessage)
    {
        Settings.Chat chat = config.settings().chat();
        PlayerNames names = PlayerNames.of(player);
        String shownName = names.preferred(chat.useDisplayName());
        String content = Placeholders.apply(chat.format(), Map.of(
                "player", chat.escapeMarkdown() ? DiscordText.escapeMarkdown(shownName) : shownName,
                "username", names.username(),
                "displayname", names.displayName(),
                "message", escapedMessage));

        api.channels().send(channel, content).subscribe(null,
                error -> logger.warn("Failed to send an in-game message to Discord", error));
    }

    private void warnWebhookFailure(Throwable error)
    {
        long now = System.currentTimeMillis();
        long last = lastWebhookWarning.get();
        if (now - last >= WARN_INTERVAL_MILLIS && lastWebhookWarning.compareAndSet(last, now))
        {
            Throwable cause = error.getCause() != null ? error.getCause() : error;
            logger.warn("Webhook delivery failed, falling back to a plain message: {}", cause.getMessage());
        }
    }
}
