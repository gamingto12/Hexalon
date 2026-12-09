package me.gamingto12.api.minecraft.command;

import java.util.List;
import java.util.Locale;

import me.gamingto12.api.HexalonApi;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import me.gamingto12.api.minecraft.command.annotation.CommandParameters;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * The foundation for Brigadier commands. Subclasses are annotated with {@link CommandParameters}, describe their
 * argument tree in {@link #build}, and are registered with a {@link CommandLoader}.
 *
 * <pre>{@code
 * @CommandParameters(name = "heal", description = "Heal a player", aliases = {"h"})
 * public class HealCommand extends HexalonCommand<MyPlugin>
 * {
 *     @Override
 *     public void build(LiteralArgumentBuilder<CommandSourceStack> root)
 *     {
 *         root.then(argument("target", ArgumentTypes.player())
 *                 .executes(executes(ctx -> player(ctx, "target").setHealth(20))));
 *     }
 * }
 * }</pre>
 *
 * <p>{@code P} is your plugin's main class, so {@link #plugin} has your own type and its methods are available
 * directly, for example {@code plugin.getHologramManager()}. The plugin is found automatically from the class's
 * own class loader, so subclasses need no constructor; call from a constructor if you
 * prefer to pass it explicitly. If you do not need your own type, use {@code HexalonCommand<JavaPlugin>}.
 */
public abstract class HexalonCommand<P extends Plugin>
{
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    protected static final String ADMIN_PERMISSION = "hexalon.admin";

    protected static final HexalonApi api = HexalonApi.get();

    protected final String playersOnly = "<red>This command can only be executed in-game.";
    protected final String noPermission = "<red>You do not have permission to execute this command!";
    protected final String playerNotFound = "<gray>Could not find specified player";

    /** The plugin that owns this command, typed as your plugin's main class. */
    protected final P plugin;

    private final CommandParameters parameters;

    protected HexalonCommand()
    {
        this(null);
    }

    @SuppressWarnings("unchecked")
    protected HexalonCommand(@Nullable P plugin)
    {
        CommandParameters annotation = getClass().getAnnotation(CommandParameters.class);
        if (annotation == null)
            throw new IllegalStateException(getClass().getName() + " must be annotated with @CommandParameters");

        this.parameters = annotation;
        this.plugin = plugin != null ? plugin : (P) JavaPlugin.getProvidingPlugin(getClass());
    }

    public final P getPlugin()
    {
        return plugin;
    }

    public final String getName()
    {
        return parameters.name();
    }

    public final String getDescription()
    {
        return parameters.description();
    }

    public final List<String> getAliases()
    {
        return List.of(parameters.aliases());
    }

    /** The usage text with {@code <command>} replaced by the command's name. */
    public final String getUsage()
    {
        return parameters.usage().replace("<command>", getName());
    }

    public final String getPermissionNode()
    {
        if (!parameters.permission().isBlank())
            return parameters.permission();
        return plugin.getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_") + ".command." + getName();
    }

    /**
     * Whether the sender may see and run this command. Override it for commands that everyone may use, and check
     * permissions on sub-commands with {@code requires(...)} instead.
     */
    public boolean canUse(CommandSender sender)
    {
        return sender.hasPermission(getPermissionNode());
    }

    /** Adds this command's arguments, sub-commands and executors to {@code root}. */
    public abstract void build(LiteralArgumentBuilder<CommandSourceStack> root);

    protected static LiteralArgumentBuilder<CommandSourceStack> literal(String name)
    {
        return Commands.literal(name);
    }

    protected static <T> RequiredArgumentBuilder<CommandSourceStack, T> argument(String name, ArgumentType<T> type)
    {
        return Commands.argument(name, type);
    }

    /**
     * A command body that does not need to return Brigadier's success code itself; {@link #executes} supplies that,
     * along with the permission check and error handling.
     */
    @FunctionalInterface
    protected interface FallibleCommand
    {
        void run(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException;
    }

    /**
     * Wraps a command body with a permission re-check, a guard for a disabled plugin, and catch-all error
     * handling. A {@link CommandSyntaxException} is left to propagate: that is Brigadier's own way of showing a red
     * error to the sender.
     */
    protected final Command<CommandSourceStack> executes(FallibleCommand logic)
    {
        return ctx ->
        {
            CommandSender sender = ctx.getSource().getSender();

            if (!plugin.isEnabled())
                return 0;

            if (!canUse(sender))
            {
                msg(sender, noPermission);
                return 0;
            }

            try
            {
                logic.run(ctx);
                return Command.SINGLE_SUCCESS;
            }
            catch (CommandSyntaxException error)
            {
                throw error;
            }
            catch (Throwable error)
            {
                msg(sender, "<red>Command execution error: <error>", Placeholder.unparsed("error", error.toString()));
                plugin.getSLF4JLogger().error("Command error in {}", getName(), error);
                return 0;
            }
        };
    }

    /**
     * Resolves a single-player argument registered with {@code ArgumentTypes.player()}. Throws a
     * {@link CommandSyntaxException}, which Brigadier shows to the sender, if the selector matched no one.
     */
    protected static Player player(CommandContext<CommandSourceStack> ctx, String argName) throws CommandSyntaxException
    {
        return ctx.getArgument(argName, PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
    }

    protected static CommandSender sender(CommandContext<CommandSourceStack> ctx)
    {
        return ctx.getSource().getSender();
    }

    protected static @Nullable Player playerSender(CommandContext<CommandSourceStack> ctx)
    {
        return sender(ctx) instanceof Player player ? player : null;
    }

    /** Sends a MiniMessage string to the sender. */
    protected final void msg(CommandSender sender, String message, TagResolver... placeholders)
    {
        sender.sendRichMessage(message, placeholders);
    }

    protected final void msg(CommandSender sender, Component message)
    {
        sender.sendMessage(message);
    }

    protected final void broadcast(Component message)
    {
        Bukkit.getServer().broadcast(message);
    }

    /** Broadcasts to everyone who has {@code permission}. */
    protected final void broadcast(Component message, String permission)
    {
        Bukkit.getServer().broadcast(message, permission);
    }

    protected final void broadcast(String message, TagResolver... placeholders)
    {
        broadcast(MINI_MESSAGE.deserialize(message, placeholders));
    }

    protected final void broadcast(String permission, String message, TagResolver... placeholders)
    {
        broadcast(MINI_MESSAGE.deserialize(message, placeholders), permission);
    }

    protected boolean isConsole(CommandSender sender)
    {
        return sender instanceof ConsoleCommandSender;
    }
}
