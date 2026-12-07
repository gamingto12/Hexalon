package me.gamingto12.hexalon.minecraft;

import java.util.List;

import org.bukkit.command.CommandSender;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.gamingto12.api.BuildInfo;
import me.gamingto12.api.HexalonApi;
import me.gamingto12.api.minecraft.command.annotation.CommandParameters;
import me.gamingto12.hexalon.Hexalon;
import me.gamingto12.hexalon.util.Text;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

/** The {@code /hexalon} command, built on the same {@link HexalonCommand} API that other plugins can use. */
@CommandParameters(name = "hexalon", description = "Hexalon plugin commands", usage = "/<command> [help|invite|status|reload|broadcast]")
public final class HexalonCommand extends me.gamingto12.api.minecraft.command.HexalonCommand
{
    private static final String ADMIN_PERMISSION = "hexalon.admin";

    private final Hexalon hexalon;
    private final HexalonApi api;
    private final BuildInfo build;

    public HexalonCommand(Hexalon hexalon, HexalonApi api, BuildInfo build)
    {
        super(hexalon);
        this.hexalon = hexalon;
        this.api = api;
        this.build = build;
    }

    /** Everyone may use /hexalon; the admin sub-commands check their own permission. */
    @Override
    public boolean canUse(CommandSender sender)
    {
        return true;
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSourceStack> root)
    {
        root.executes(executes(ctx -> showInfo(sender(ctx))));
        root.then(literal("help").executes(executes(ctx -> sendHelp(sender(ctx)))));
        root.then(literal("invite").executes(executes(ctx -> sender(ctx).sendMessage(
                Text.mm("<gray>Discord invite <dark_gray>» <white><invite></white>",
                        Placeholder.unparsed("invite", invite()))))));

        root.then(admin(literal("status")).executes(executes(ctx -> showStatus(sender(ctx)))));
        root.then(admin(literal("reload")).executes(executes(ctx -> reload(sender(ctx)))));

        for (String name : List.of("broadcast", "bcast", "bc"))
        {
            root.then(admin(literal(name))
                    .executes(executes(ctx -> sender(ctx).sendMessage(
                            Text.mm("<red>Usage: <white>/hexalon broadcast \\<message>"))))
                    .then(argument("message", StringArgumentType.greedyString())
                            .executes(executes(ctx -> broadcastToDiscord(sender(ctx),
                                    StringArgumentType.getString(ctx, "message"))))));
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(LiteralArgumentBuilder<CommandSourceStack> node)
    {
        return node.requires(source -> source.getSender().hasPermission(ADMIN_PERMISSION));
    }

    private String invite()
    {
        String invite = hexalon.settings().discord().invite();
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
        String chat = hexalon.settings().chat().channel();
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
        hexalon.reloadAll();
        sender.sendMessage(Text.mm("<green>Configuration reloaded."));
    }

    private void broadcastToDiscord(CommandSender sender, String message)
    {
        String channel = hexalon.settings().chat().channel();
        if (api.channels().id(channel).isEmpty())
        {
            sender.sendMessage(Text.mm("<red>Discord chat channel is unavailable."));
            return;
        }

        api.channels().send(channel, message).subscribe(null,
                error -> hexalon.getSLF4JLogger().warn("Could not broadcast to Discord", error));
        sender.sendMessage(Text.mm("<green>Message sent to Discord."));
    }
}
