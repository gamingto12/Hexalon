package me.gamingto12.hexalon.discord.command.builtin;

import java.util.Locale;

import org.bukkit.Bukkit;

import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import me.gamingto12.api.command.SlashCommand;
import me.gamingto12.hexalon.discord.Embeds;
import reactor.core.publisher.Mono;

public final class TpsCommand implements SlashCommand
{
    @Override
    public String name()
    {
        return "tps";
    }

    @Override
    public String description()
    {
        return "Get the current server TPS averages.";
    }

    @Override
    public Mono<Void> execute(ChatInputInteractionEvent event)
    {
        double[] tps = Bukkit.getServer().getTPS();
        String description = String.format(Locale.ROOT, "**1m:** %.2f\n**5m:** %.2f\n**15m:** %.2f",
                tps[0], tps[1], tps[2]);
        return event.reply().withEmbeds(Embeds.of("Server TPS", description, Embeds.INFO));
    }
}