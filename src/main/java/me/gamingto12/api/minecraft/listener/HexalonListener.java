package me.gamingto12.api.minecraft.listener;

import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * A base class for Bukkit listeners. It finds its owning plugin by itself and can register and unregister
 * itself; use a {@link ListenerLoader} to register many at once.
 *
 * <pre>{@code
 * public class JoinListener extends Hexalon<MyPlugin>
 * {
 *     @EventHandler
 *     public void onJoin(PlayerJoinEvent event)
 *     {
 *         event.joinMessage(mmDeserialize("<green>Welcome, <name>!", Placeholder.unparsed("name", event.getPlayer().getName())));
 *     }
 * }
 * }</pre>
 *
 * {@code P} is your plugin's main class, so {@link #plugin} has your own type and its methods are available
 * directly. Use {@code Hexalon<JavaPlugin>} if you do not need that.
 *
 * <p>Unlike a listener that registers itself in its constructor, nothing happens until {@link #register()} is
 * called, so a half-built listener is never exposed to events.
 */
public abstract class HexalonListener<P extends Plugin> implements Listener
{
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    /** The plugin that owns this listener, typed as your plugin's main class. */
    protected final P plugin;

    private boolean registered;

    protected HexalonListener()
    {
        this(null);
    }

    @SuppressWarnings("unchecked")
    protected HexalonListener(@Nullable P plugin)
    {
        this.plugin = plugin != null ? plugin : (P) JavaPlugin.getProvidingPlugin(getClass());
    }

    /** Registers this listener's event handlers. Calling it again does nothing. */
    public final synchronized void register()
    {
        if (registered)
            return;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        registered = true;
    }

    /** Stops this listener receiving events. */
    public final synchronized void unregister()
    {
        HandlerList.unregisterAll(this);
        registered = false;
    }

    public final synchronized boolean isRegistered()
    {
        return registered;
    }

    protected final Component mmDeserialize(String message, TagResolver... placeholders)
    {
        return MINI_MESSAGE.deserialize(message, placeholders);
    }

    /** Runs {@code task} on the server thread, now if this is already the server thread. */
    protected final void runSync(Runnable task)
    {
        if (Bukkit.isPrimaryThread())
            task.run();
        else
            Bukkit.getScheduler().runTask(plugin, task);
    }
}
