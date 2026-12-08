package me.gamingto12.api.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.bukkit.plugin.java.JavaPlugin;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import me.gamingto12.api.minecraft.PluginClasses;

/**
 * Builds and registers {@link HexalonCommand}s. Commands can be listed explicitly, discovered in a package of the
 * plugin's own jar, or both.
 *
 * <pre>{@code
 * // in onEnable
 * new CommandLoader(this, "com.example.myplugin.commands").registerOn();
 *
 * // or, for commands that need constructor arguments
 * new CommandLoader(this).add(new ReloadCommand(this, config)).registerOn();
 * }</pre>
 *
 * Discovery constructs each class with a {@code (Plugin)} constructor if it has one, otherwise a no-argument one.
 * A command that fails to load is logged and skipped; the others still register.
 */
public class CommandLoader
{
    private final JavaPlugin plugin;
    private final String basePackage; // null: explicit commands only
    private final List<HexalonCommand<?>> explicit = new ArrayList<>();
    private final List<HexalonCommand<?>> hexalonCommands = new ArrayList<>();

    /** Registers only the commands passed to {@link #add}. */
    public CommandLoader(JavaPlugin plugin)
    {
        this.plugin = plugin;
        this.basePackage = null;
    }

    /** Also discovers every {@link HexalonCommand} under {@code basePackage} (and its sub-packages). */
    public CommandLoader(JavaPlugin plugin, String basePackage)
    {
        this.plugin = plugin;
        this.basePackage = basePackage;
    }

    /** Also discovers every {@link HexalonCommand} in the same package as {@code packageSource}. */
    public CommandLoader(JavaPlugin plugin, Class<?> packageSource)
    {
        this(plugin, packageSource.getPackageName());
    }

    /**
     * Discovers commands in the package of {@code sacrifice}, for the plugin that provides it. This is the
     * constructor KoolSMPCore's loader had.
     */
    public CommandLoader(Class<? extends HexalonCommand<?>> sacrifice)
    {
        this(JavaPlugin.getProvidingPlugin(sacrifice), sacrifice.getPackageName());
    }

    /** Adds commands that are created by hand, for example because they need constructor arguments. */
    public CommandLoader add(HexalonCommand<?>... commands)
    {
        Collections.addAll(explicit, commands);
        return this;
    }

    /**
     * Registers the commands when Paper opens command registration. Call it from {@code onEnable}; this is the
     * only registration step most plugins need.
     */
    public CommandLoader registerOn()
    {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> loadCommands(event.registrar()));
        return this;
    }

    /**
     * Builds and registers every command.
     *
     * @param commands the registrar from a {@code LifecycleEvents.COMMANDS} event
     */
    public void loadCommands(Commands commands)
    {
        Set<Class<?>> seen = new HashSet<>();

        for (HexalonCommand<?> command : explicit)
        {
            if (seen.add(command.getClass()))
                register(commands, command);
        }

        if (basePackage == null)
            return;

        PluginClasses.subtypes(plugin.getClass(), basePackage, HexalonCommand.class,
                        (name, error) -> plugin.getSLF4JLogger().debug("Skipping {} while looking for commands", name, error))
                .forEach(commandClass ->
                {
                    if (!seen.add(commandClass))
                        return;
                    try
                    {
                        register(commands, PluginClasses.instantiate(plugin, commandClass));
                    }
                    catch (Throwable error)
                    {
                        plugin.getSLF4JLogger().error("Failed to load command {}", commandClass.getName(), error);
                    }
                });
    }

    private void register(Commands commands, HexalonCommand<?> command)
    {
        try
        {
            LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(command.getName())
                    .requires(source -> command.canUse(source.getSender()));

            command.build(root);

            LiteralCommandNode<CommandSourceStack> node = root.build();
            commands.register(node, command.getDescription(), command.getAliases());
            hexalonCommands.add(command);
        }
        catch (Throwable error)
        {
            plugin.getSLF4JLogger().error("Failed to load command {}", command.getClass().getName(), error);
        }
    }

    /** The commands that were registered successfully. */
    public List<HexalonCommand<?>> getHexalonCommands()
    {
        return Collections.unmodifiableList(hexalonCommands);
    }
}
