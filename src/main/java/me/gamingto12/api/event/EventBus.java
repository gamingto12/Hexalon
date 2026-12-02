package me.gamingto12.api.event;

import org.bukkit.plugin.Plugin;

/**
 * Dispatches {@link HexalonEvent}s to objects that declare {@link Subscribe}-annotated methods.
 *
 * <p>Events are delivered synchronously on the thread that fires them. Game chat is fired from
 * Paper's asynchronous chat thread and Discord events from Discord4J's threads, so handlers must
 * not touch the Bukkit API directly unless they schedule onto the server thread first.
 */
public interface EventBus
{
    /**
     * Registers every {@link Subscribe} method of {@code listener}. Registrations are removed
     * automatically when {@code owner} is disabled.
     *
     * @throws IllegalArgumentException if an annotated method has an invalid signature
     */
    void subscribe(Plugin owner, Object listener);

    /** Removes a listener previously passed to {@link #subscribe(Plugin, Object)}. */
    void unsubscribe(Object listener);

    /** Removes every listener registered by {@code owner}. */
    void unsubscribeAll(Plugin owner);

    /**
     * Fires an event and returns it, so callers can read back changes and cancellation.
     */
    <T extends HexalonEvent> T call(T event);
}