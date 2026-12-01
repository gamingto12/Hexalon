package me.gamingto12.hexalon.discord.command.builtin;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import me.gamingto12.api.command.SlashCommand;
import me.gamingto12.hexalon.discord.Embeds;
import reactor.core.publisher.Mono;

/** Reports how long the plugin (and therefore, effectively, the server) has been running. */
public final class UptimeCommand implements SlashCommand
{
    private final Instant startedAt;

    public UptimeCommand(Instant startedAt)
    {
        this.startedAt = startedAt;
    }

    @Override
    public String name()
    {
        return "uptime";
    }

    @Override
    public String description()
    {
        return "Show how long the server has been running.";
    }

    @Override
    public boolean runsOnServerThread()
    {
        return false;
    }

    @Override
    public Mono<Void> execute(ChatInputInteractionEvent event)
    {
        Duration uptime = Duration.between(startedAt, Instant.now()).abs();
        String description = String.format(Locale.ROOT, "%d days, %02d hours, %02d minutes, %02d seconds",
                uptime.toDays(), uptime.toHoursPart(), uptime.toMinutesPart(), uptime.toSecondsPart());
        return event.reply().withEmbeds(Embeds.of("Server uptime", description, Embeds.PURPLE));
    }
}