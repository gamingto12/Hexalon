package me.gamingto12.api.command;

import java.util.Collection;

import org.bukkit.plugin.Plugin;

/** Registry of Discord slash commands. Changes are pushed to Discord shortly after they are made. */
public interface CommandRegistry
{
    /**
     * Registers a command. It is removed automatically when {@code owner} is disabled.
     *
     * @throws IllegalArgumentException if the name is invalid or already taken
     */
    void register(Plugin owner, SlashCommand command);

    void unregister(SlashCommand command);

    void unregisterAll(Plugin owner);

    Collection<SlashCommand> commands();

    /** Pushes the current set of commands to Discord. Called automatically after changes. */
    void sync();
}