package me.gamingto12.api.event;

import java.util.Objects;

import lombok.Getter;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Fired before a join, quit, death or server start/stop announcement is sent to Discord. The message
 * is already formatted (Discord Markdown). Change it or the target channel, or cancel the event.
 */
public final class GameEventMessagePreProcessEvent extends CancellableEvent
{
    @Getter
    private final GameEventType type;
    private final @Nullable Player player;
    @Getter
    private String channel;
    @Getter
    private String message;

    public GameEventMessagePreProcessEvent(GameEventType type, @Nullable Player player,
                                           String channel, String message)
    {
        this.type = type;
        this.player = player;
        this.channel = channel;
        this.message = message;
    }

    /** @return the player involved, or {@code null} for server start/stop. */
    public @Nullable Player getPlayer()
    {
        return player;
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