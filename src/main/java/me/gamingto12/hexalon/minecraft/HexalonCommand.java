package me.gamingto12.hexalon.minecraft;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.bukkit.command.CommandSender;
import org.jspecify.annotations.NonNull;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.gamingto12.api.HexalonApi;
import me.gamingto12.hexalon.Hexalon;
import me.gamingto12.api.BuildInfo;
import me.gamingto12.hexalon.util.Text;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

/** The {@code /hexalon} command. */
public final class HexalonCommand implements BasicCommand
{
    private static final String ADMIN_PERMISSION = "hexalon.admin";
    private static final List<String> PUBLIC_SUBCOMMANDS = List.of("help", "invite");
    private static final List<String> ADMIN_SUBCOMMANDS = List.of("help", "invite", "status", "reload", "broadcast");

    private final Hexalon plugin;
    private final HexalonApi api;
    private final BuildInfo build;

    public HexalonCommand(Hexalon plugin, HexalonApi api, BuildInfo build)
    {
        this.plugin = plugin;
        this.api = api;
        this.build = build;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args)
    {
        CommandSender sender = source.getSender();
        if (args.length == 0)
        {
            showInfo(sender);
            return;
        }

        switch (args[0].toLowerCase(Locale.ROOT))
        {
            case "help" -> sendHelp(sender);
            case "invite" -> sender.sendMessage(Text.mm("<gray>Discord invite <dark_gray>» <white><invite></white>",
                    Placeholder.unparsed("invite", invite())));
            case "status" -> adminOnly(sender, () -> showStatus(sender));
            case "reload" -> adminOnly(sender, () -> reload(sender));
            case "broadcast", "bcast", "bc" -> adminOnly(sender, () -> broadcast(sender, args));
            default -> sender.sendMessage(Text.mm("<red>Unknown subcommand. Use <white>/hexalon help</white>."));
        }
    }

    @Override
    public @NonNull List<String> suggest(@NonNull CommandSourceStack source, String[] args)
    {
        if (args.length != 1)
            return List.of();

        List<String> options = source.getSender().hasPermission(ADMIN_PERMISSION)
                ? ADMIN_SUBCOMMANDS : PUBLIC_SUBCOMMANDS;
        String input = args[0].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.startsWith(input)).toList();
    }

    private void adminOnly(CommandSender sender, Runnable action)
    {
        if (sender.hasPermission(ADMIN_PERMISSION))
            action.run();
        else
            sender.sendMessage(Text.mm("<red>You do not have permission to execute this command."));
    }

    private String invite()
    {
        String invite = plugin.settings().discord().invite();
        return invite.isEmpty() ? "Not configured" : invite;
    }

    private void showInfo(CommandSender sender)
    {
        sender.sendMessage(Text.mm("<gradient:#38d6c8:#8eb8ff><bold>Hexalon</bold></gradient> <dark_gray>•</dark_gray> <gray>Discord bridge"));
        sender.sendMessage(Text.mm("<gray>Version <white><v></white>",
                Placeholder.unparsed("v", build.version() + "." + build.number())));
        sender.sendMessage(Text.mm("<gray>Built <white><date> <dark_gray>by</dark_gray> <white><author>",
                Placeholder.unparsed("date", build.date()), Placeholder.unparsed("author", build.author())));
        sender.sendMessage(Text.mm("<gray>Use <white>/hexalon help</white> for a list of commands"));
    }

    private void sendHelp(CommandSender sender)
    {
        sender.sendMessage(Text.mm("<gradient:#38d6c8:#8eb8ff><bold>Hexalon commands</bold></gradient>"));
        sender.sendMessage(Text.mm("<gray>/hexalon <dark_gray>»</dark_gray> <white>Show plugin information"));
        sender.sendMessage(Text.mm("<gray>/hexalon invite <dark_gray>»</dark_gray> <white>Show the Discord invite"));
        if (sender.hasPermission(ADMIN_PERMISSION))
        {
            sender.sendMessage(Text.mm("<gray>/hexalon status <dark_gray>»</dark_gray> <white>Show the Discord connection status"));
            sender.sendMessage(Text.mm("<gray>/hexalon reload <dark_gray>»</dark_gray> <white>Reload configuration"));
            sender.sendMessage(Text.mm("<gray>/hexalon broadcast \\<message> <dark_gray>»</dark_gray> <white>Send a message to Discord"));
        }
    }

    private void showStatus(CommandSender sender)
    {
        String chat = plugin.settings().chat().channel();
        sender.sendMessage(Text.mm("<gray>Discord: <status>",
                Placeholder.parsed("status", api.isConnected() ? "<green>connected" : "<red>not connected")));
        sender.sendMessage(Text.mm("<gray>Chat channel <white><name></white>: <state>",
                Placeholder.unparsed("name", chat),
                Placeholder.parsed("state", api.channels().id(chat).isPresent() ? "<green>configured" : "<red>not configured")));
        sender.sendMessage(Text.mm("<gray>Webhook chat: <state>",
                Placeholder.parsed("state", api.webhooks().isEnabled() ? "<green>enabled" : "<yellow>disabled")));
        sender.sendMessage(Text.mm("<gray>Slash commands: <white><n></white>",
                Placeholder.unparsed("n", String.valueOf(api.commands().commands().size()))));
    }

    private void reload(CommandSender sender)
    {
        plugin.reloadAll();
        sender.sendMessage(Text.mm("<green>Configuration reloaded."));
    }

    private void broadcast(CommandSender sender, String[] args)
    {
        if (args.length < 2)
        {
            sender.sendMessage(Text.mm("<red>Usage: <white>/hexalon broadcast \\<message>"));
            return;
        }
        String channel = plugin.settings().chat().channel();
        if (api.channels().id(channel).isEmpty())
        {
            sender.sendMessage(Text.mm("<red>Discord chat channel is unavailable."));
            return;
        }

        String message = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        api.channels().send(channel, message).subscribe(null,
                error -> plugin.getSLF4JLogger().warn("Could not broadcast to Discord", error));
        sender.sendMessage(Text.mm("<green>Message sent to Discord."));
    }
}
