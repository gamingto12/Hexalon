package me.gamingto12.hexalon.discord.command.builtin;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import me.gamingto12.api.command.SlashCommand;
import me.gamingto12.hexalon.discord.Embeds;
import reactor.core.publisher.Mono;

import java.util.stream.Collectors;

public final class ListCommand implements SlashCommand
{
    @Override
    public String name()
    {
        return "list";
    }

    @Override
    public String description()
    {
        return "Show which players are currently online.";
    }

    @Override
    public Mono<Void> execute(ChatInputInteractionEvent event)
    {
        var players = Bukkit.getOnlinePlayers();
        String names = players.stream().map(Player::getName).collect(Collectors.joining(", "));
        if (names.isBlank())
            names = "No players online.";

        return event.reply().withEmbeds(Embeds.of("Players online",
                "**" + players.size() + "/" + Bukkit.getMaxPlayers() + "**\n" + names, Embeds.SUCCESS));
    }
}