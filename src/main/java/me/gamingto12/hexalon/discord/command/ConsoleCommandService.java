package me.gamingto12.hexalon.discord.command;

import java.util.Locale;

import org.bukkit.Bukkit;

import me.gamingto12.hexalon.config.HexalonConfig;
import me.gamingto12.hexalon.config.Settings;
import me.gamingto12.hexalon.discord.Embeds;
import discord4j.core.spec.EmbedCreateSpec;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;

/** Validates and runs console commands that arrive from Discord (slash command or console channel). */
public final class ConsoleCommandService
{
    public enum Rejection
    {
        DISABLED("Console bridge disabled", "Remote console commands are disabled.", Embeds.WARNING),
        MISSING("Missing command", "You must provide a command to execute.", Embeds.ERROR),
        BLOCKED("Blocked command", "That command is not allowed through the Discord console bridge.", Embeds.ERROR);

        private final String title;
        private final String description;
        private final int color;

        Rejection(String title, String description, int color)
        {
            this.title = title;
            this.description = description;
            this.color = color;
        }

        public EmbedCreateSpec toEmbed()
        {
            return Embeds.of(title, description, color);
        }
    }

    public record Validation(String command, Rejection rejection)
    {
        public boolean isAccepted()
        {
            return rejection == null;
        }
    }

    public record DispatchResult(boolean accepted, Throwable error)
    {
        public boolean hasError()
        {
            return error != null;
        }
    }

    private final HexalonConfig config;
    private final Scheduler serverThread;

    public ConsoleCommandService(HexalonConfig config, Scheduler serverThread)
    {
        this.config = config;
        this.serverThread = serverThread;
    }

    public Validation validate(String rawCommand)
    {
        String command = rawCommand == null ? "" : rawCommand.trim();
        Settings.Console console = config.settings().discord().console();

        if (!console.enabled())
            return new Validation(command, Rejection.DISABLED);
        if (command.isBlank())
            return new Validation(command, Rejection.MISSING);

        String root = command.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        if (console.disallowedCommands().stream().anyMatch(blocked -> blocked.equalsIgnoreCase(root)))
            return new Validation(command, Rejection.BLOCKED);

        return new Validation(command, null);
    }

    /** Runs the command as the console on the server thread. Errors are reported in the result. */
    public Mono<DispatchResult> dispatch(String command)
    {
        return Mono.fromCallable(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command))
                .map(accepted -> new DispatchResult(accepted, null))
                .onErrorResume(error -> Mono.just(new DispatchResult(false, error)))
                .subscribeOn(serverThread);
    }
}