package me.gamingto12.api.minecraft.listener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.bukkit.plugin.Plugin;

import me.gamingto12.api.minecraft.PluginClasses;

/**
 * Creates and registers {@link HexalonListener}s. Like {@code CommandLoader}, listeners can be listed explicitly,
 * discovered in a package of the plugin's own jar, or both.
 *
 * <pre>{@code
 * // in onEnable
 * listeners = new ListenerLoader(this, "com.example.myplugin.listeners").add(new ChatListener(this, config));
 * listeners.loadListeners();
 *
 * // in onDisable
 * listeners.unloadListeners();
 * }</pre>
 *
 * Discovery constructs each class with a {@code (Plugin)} constructor if it has one, otherwise a no-argument
 * one. A listener that fails to load is logged and skipped.
 */
public class ListenerLoader
{
    private final Plugin plugin;
    private final String basePackage; // null: explicit listeners only
    private final List<HexalonListener<?>> explicit = new ArrayList<>();
    private final List<HexalonListener<?>> listeners = new ArrayList<>();

    /** Registers only the listeners passed to {@link #add}. */
    public ListenerLoader(Plugin plugin)
    {
        this.plugin = plugin;
        this.basePackage = null;
    }

    /** Also discovers every {@link HexalonListener} under {@code basePackage} (and its sub-packages). */
    public ListenerLoader(Plugin plugin, String basePackage)
    {
        this.plugin = plugin;
        this.basePackage = basePackage;
    }

    /** Also discovers every {@link HexalonListener} in the same package as {@code packageSource}. */
    public ListenerLoader(Plugin plugin, Class<?> packageSource)
    {
        this(plugin, packageSource.getPackageName());
    }

    /** Adds listeners that are created by hand, for example because they need constructor arguments. */
    public ListenerLoader add(HexalonListener<?>... listeners)
    {
        Collections.addAll(explicit, listeners);
        return this;
    }

    /** Creates and registers every listener. Listeners that are already registered are left alone. */
    @SuppressWarnings("rawtypes")
    public synchronized void loadListeners()
    {
        Set<Class<?>> seen = new HashSet<>();
        listeners.forEach(listener -> seen.add(listener.getClass()));

        for (HexalonListener<?> listener : explicit)
        {
            if (seen.add(listener.getClass()))
                load(listener);
        }

        if (basePackage == null)
            return;

        PluginClasses.subtypes(plugin.getClass(), basePackage, HexalonListener.class,
                        (name, error) -> plugin.getSLF4JLogger().debug("Skipping {} while looking for listeners", name, error))
                .forEach(listenerClass ->
                {
                    if (!seen.add(listenerClass))
                        return;
                    try
                    {
                        load(PluginClasses.instantiate(plugin, listenerClass));
                    }
                    catch (Throwable error)
                    {
                        plugin.getSLF4JLogger().error("Failed to load listener {}", listenerClass.getName(), error);
                    }
                });
    }

    private void load(HexalonListener<?> listener)
    {
        try
        {
            listener.register();
            listeners.add(listener);
        }
        catch (Throwable error)
        {
            plugin.getSLF4JLogger().error("Failed to register listener {}", listener.getClass().getName(), error);
        }
    }

    /** Unregisters every listener that {@link #loadListeners()} registered. */
    public synchronized void unloadListeners()
    {
        listeners.forEach(HexalonListener::unregister);
        listeners.clear();
    }

    /** The listeners that are currently registered through this loader. */
    public synchronized List<HexalonListener<?>> getHexalonListeners()
    {
        return List.copyOf(listeners);
    }
}
