package me.gamingto12.api.event;

import java.util.Objects;

import discord4j.core.object.entity.Message;
import lombok.Getter;

/**
 * Fired for every Discord message in the chat channel before it is broadcast in Minecraft. Change
 * the content or cancel the event to keep it out of the game. Fired from a Discord4J thread.
 */
@Getter
public final class DiscordMessagePreProcessEvent extends CancellableEvent
{
    ///
    /// @return the original Discord message.
    private final Message message;
    ///
    /// @return the name of the channel the message arrived in.
    private final String channel;
    ///
    /// @return the raw text that will be shown in Minecraft.
    private String content;

    public DiscordMessagePreProcessEvent(Message message, String channel, String content)
    {
        this.message = message;
        this.channel = channel;
        this.content = content;
    }

    public void setContent(String content)
    {
        this.content = Objects.requireNonNull(content, "content");
    }
}