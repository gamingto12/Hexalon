package me.gamingto12.api.discord;

import java.util.Optional;
import java.util.Set;

import discord4j.common.util.Snowflake;
import discord4j.core.object.entity.Message;
import discord4j.core.object.entity.channel.MessageChannel;
import reactor.core.publisher.Mono;

/**
 * The Discord channels declared under {@code discord.channels} in Hexalon's {@code config.yml}.
 * A key such as {@code chat-id} is exposed as the channel name {@code chat}; any additional
 * {@code <name>-id} entries become additional named channels.
 */
public interface DiscordChannels
{
    /** @return the configured channel names. */
    Set<String> names();

    /** @return the ID of the named channel, or empty if it is not configured. */
    Optional<Snowflake> id(String name);

    /** @return the name a channel ID is configured under, if any. */
    Optional<String> nameOf(Snowflake id);

    /** Resolves the channel. Completes empty if it is not configured or the bot is offline. */
    Mono<MessageChannel> get(String name);

    /**
     * Sends a plain message to the channel. Mentions ({@code @everyone}, roles, users) are
     * suppressed and content beyond Discord's 2000-character limit is truncated.
     */
    Mono<Message> send(String name, String content);
}