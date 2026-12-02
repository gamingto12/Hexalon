package me.gamingto12.api.event;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method as an event handler. The method must take exactly one parameter, a subtype of
 * {@link HexalonEvent}. Register the object that declares it with
 * {@link EventBus#subscribe(org.bukkit.plugin.Plugin, Object)}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Subscribe
{
    ListenerPriority priority() default ListenerPriority.NORMAL;

    /** Skip this handler when the event has already been cancelled by an earlier listener. */
    boolean ignoreCancelled() default false;
}