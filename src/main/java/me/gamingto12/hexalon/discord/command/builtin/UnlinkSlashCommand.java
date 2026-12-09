package me.gamingto12.hexalon.discord.command.builtin;

import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import me.gamingto12.api.command.SlashCommand;
import me.gamingto12.hexalon.discord.Embeds;
import me.gamingto12.hexalon.link.LinkService;
import reactor.core.publisher.Mono;

/** {@code /unlink}: removes the link between the caller's Discord account and their Minecraft account. */
public final class UnlinkSlashCommand implements SlashCommand
{
    private final LinkService links;

    public UnlinkSlashCommand(LinkService links)
    {
        this.links = links;
    }

    @Override
    public String name()
    {
        return "unlink";
    }

    @Override
    public String description()
    {
        return "Remove the link between your Discord and Minecraft accounts.";
    }

    @Override
    public boolean runsOnServerThread()
    {
        return false;
    }

    @Override
    public Mono<Void> execute(ChatInputInteractionEvent event)
    {
        boolean removed = links.unlink(event.getInteraction().getUser().getId());
        var embed = removed
                ? Embeds.of("Unlinked", "Your accounts are no longer linked.", Embeds.SUCCESS)
                : Embeds.error("Not linked", "Your Discord account is not linked to a Minecraft account.");
        return event.reply().withEmbeds(embed).withEphemeral(true);
    }
}
