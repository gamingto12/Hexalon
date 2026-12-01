package me.gamingto12.api.event;

import java.util.Objects;

import lombok.Getter;
import org.bukkit.entity.Player;

/**
 * Fired for every in-game chat message before it is sent to Discord. Change the message or target
 * channel, or cancel the event to keep the message out of Discord. Fired from the asynchronous chat
 * thread.
 */
@Getter
public final class GameChatMessagePreProcessEvent extends CancellableEvent
{
    private final Player player;
    ///
    /// @return the name of the target channel (see {@code DiscordChannels}).
    private String channel;
    ///
    /// @return the plain-text chat message, before Discord Markdown escaping.
    private String message;

    public GameChatMessagePreProcessEvent(Player player, String channel, String message)
    {
        this.player = player;
        this.channel = channel;
        this.message = message;
    }

    public void setChannel(String channel)
    {
        this.channel = Objects.requireNonNull(channel, "channel");
    }

    public void setMessage(String message)
    {
        this.message = Objects.requireNonNull(message, "message");
    }
}