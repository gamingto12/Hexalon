package me.gamingto12.hexalon.util;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/** A Reactor {@link Scheduler} that runs work on the Minecraft server thread. */
public final class ServerThread
{
    private ServerThread()
    {
    }

    /**
     * Use with {@code Mono#subscribeOn}. Work runs immediately when already on the server thread and
     * is otherwise queued for the next tick.
     */
    public static Scheduler scheduler(Plugin plugin)
    {
        return Schedulers.fromExecutor(task ->
        {
            if (Bukkit.isPrimaryThread())
                task.run();
            else
                Bukkit.getScheduler().runTask(plugin, task);
        });
    }
}