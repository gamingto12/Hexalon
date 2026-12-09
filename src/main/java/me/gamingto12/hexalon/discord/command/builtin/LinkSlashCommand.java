package me.gamingto12.hexalon.discord.command.builtin;

import java.util.List;

import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import discord4j.core.object.command.ApplicationCommandInteractionOption;
import discord4j.core.object.command.ApplicationCommandInteractionOptionValue;
import discord4j.core.object.command.ApplicationCommandOption;
import discord4j.core.object.entity.User;
import discord4j.discordjson.json.ApplicationCommandOptionData;
import me.gamingto12.api.command.SlashCommand;
import me.gamingto12.hexalon.discord.Embeds;
import me.gamingto12.hexalon.link.LinkService;
import reactor.core.publisher.Mono;

/** {@code /link <code>}: finishes linking a Discord account to the Minecraft account that ran {@code /link} in game. */
public final class LinkSlashCommand implements SlashCommand
{
    private final LinkService links;

    public LinkSlashCommand(LinkService links)
    {
        this.links = links;
    }

    @Override
    public String name()
    {
        return "link";
    }

    @Override
    public String description()
    {
        return "Link your Discord account to your Minecraft account.";
    }

    @Override
    public List<ApplicationCommandOptionData> options()
    {
        return List.of(ApplicationCommandOptionData.builder()
                .name("code")
                .description("The code you got from /link in Minecraft.")
                .type(ApplicationCommandOption.Type.STRING.getValue())
                .required(true)
                .build());
    }

    /** Only talks to Discord and the in-memory link table. */
    @Override
    public boolean runsOnServerThread()
    {
        return false;
    }

    @Override
    public Mono<Void> execute(ChatInputInteractionEvent event)
    {
        String code = event.getOption("code")
                .flatMap(ApplicationCommandInteractionOption::getValue)
                .map(ApplicationCommandInteractionOptionValue::asString)
                .orElse("");

        User user = event.getInteraction().getUser();
        LinkService.Completion completion = links.complete(code, user.getId(), user.getUsername());

        var embed = switch (completion.result())
        {
            case LINKED -> Embeds.of("Linked",
                    "Your Discord account is now linked to your Minecraft account.", Embeds.SUCCESS);
            case INVALID_CODE -> Embeds.error("That code did not work",
                    "It may have expired or been mistyped. Run `/link` in Minecraft for a new one.");
            case DISCORD_ALREADY_LINKED -> Embeds.error("Already linked",
                    "Your Discord account is already linked. Use `/unlink` first if you want to link a different account.");
            case LOCKED_OUT -> Embeds.error("Too many attempts",
                    "Please wait a few minutes before trying again.");
        };
        return event.reply().withEmbeds(embed).withEphemeral(true);
    }
}
