package me.gamingto12.hexalon.discord.command.builtin;

import java.util.List;

import org.slf4j.Logger;

import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import discord4j.core.object.command.ApplicationCommandInteractionOption;
import discord4j.core.object.command.ApplicationCommandInteractionOptionValue;
import discord4j.core.object.command.ApplicationCommandOption;
import discord4j.discordjson.json.ApplicationCommandOptionData;
import me.gamingto12.api.command.SlashCommand;
import me.gamingto12.hexalon.discord.Embeds;
import me.gamingto12.hexalon.discord.command.ConsoleCommandService;
import reactor.core.publisher.Mono;

/** {@code /console <command>}: runs a server command as the console. Admin roles only. */
public final class ConsoleCommand implements SlashCommand
{
    private final Logger logger;
    private final ConsoleCommandService consoleCommands;

    public ConsoleCommand(Logger logger, ConsoleCommandService consoleCommands)
    {
        this.logger = logger;
        this.consoleCommands = consoleCommands;
    }

    @Override
    public String name()
    {
        return "console";
    }

    @Override
    public String description()
    {
        return "Run a server command from Discord.";
    }

    @Override
    public List<ApplicationCommandOptionData> options()
    {
        return List.of(ApplicationCommandOptionData.builder()
                .name("command")
                .description("The command to run on the server.")
                .type(ApplicationCommandOption.Type.STRING.getValue())
                .required(true)
                .build());
    }

    @Override
    public boolean adminOnly()
    {
        return true;
    }

    @Override
    public Mono<Void> execute(ChatInputInteractionEvent event)
    {
        String raw = event.getOption("command")
                .flatMap(ApplicationCommandInteractionOption::getValue)
                .map(ApplicationCommandInteractionOptionValue::asString)
                .orElse("");

        ConsoleCommandService.Validation validation = consoleCommands.validate(raw);
        if (!validation.isAccepted())
            return event.reply().withEmbeds(validation.rejection().toEmbed()).withEphemeral(true);

        String command = validation.command();
        logger.info("Discord console slash command by {} ({}): {}",
                event.getInteraction().getUser().getUsername(),
                event.getInteraction().getUser().getId().asString(), command);

        return event.deferReply().withEphemeral(true)
                .then(consoleCommands.dispatch(command))
                .flatMap(result ->
                {
                    if (result.hasError())
                    {
                        logger.error("Failed to dispatch Discord console command '{}'", command, result.error());
                        return event.editReply().withContentOrNull("The server command failed to execute.").then();
                    }
                    var embed = Embeds.of(result.accepted() ? "Command dispatched" : "Command rejected",
                            "`" + command + "`", result.accepted() ? Embeds.SUCCESS : Embeds.ERROR);
                    return event.editReply().withEmbeds(embed).then();
                });
    }
}
