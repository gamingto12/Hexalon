package me.gamingto12.api.discord;

import java.util.List;

import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import discord4j.discordjson.json.ApplicationCommandOptionData;
import reactor.core.publisher.Mono;

/** A Discord slash command. Register it with {@link CommandRegistry#register}. */
public interface SlashCommand
{
    /** @return the command name: 1-32 characters of letters, digits, {@code -} or {@code _}. */
    String name();

    String description();

    default List<ApplicationCommandOptionData> options()
    {
        return List.of();
    }

    /** @return whether only members holding one of the configured admin roles may run it. */
    default boolean adminOnly()
    {
        return false;
    }

    /**
     * @return whether {@link #execute} should be invoked on the Minecraft server thread (the
     *         default), which makes the Bukkit API safe to use inside it. Return {@code false} for
     *         commands that only talk to Discord.
     */
    default boolean runsOnServerThread()
    {
        return true;
    }

    /** Runs the command. The returned {@link Mono} must reply to (or defer) the interaction. */
    Mono<Void> execute(ChatInputInteractionEvent event);
}