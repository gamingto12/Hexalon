package me.gamingto12.hexalon.event;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

import org.bukkit.plugin.Plugin;
import org.slf4j.Logger;

import me.gamingto12.api.event.CancellableEvent;
import me.gamingto12.api.event.EventBus;
import me.gamingto12.api.event.HexalonEvent;
import me.gamingto12.api.event.ListenerPriority;
import me.gamingto12.api.event.Subscribe;

/** Reflection-based {@link EventBus}. Handlers run in priority order, then registration order. */
public final class SimpleEventBus implements EventBus {
    private record Handler(Plugin owner, Object listener, Method method, Class<?> eventType,
                           ListenerPriority priority, boolean ignoreCancelled) {
    }

    private final Logger logger;
    private final List<Handler> handlers = new CopyOnWriteArrayList<>();

    public SimpleEventBus(Logger logger) {
        this.logger = logger;
    }

    @Override
    public void subscribe(Plugin owner, Object listener) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(listener, "listener");

        if (handlers.stream().anyMatch(handler -> handler.listener() == listener))
            return;

        List<Handler> found = new ArrayList<>();
        for (Class<?> type = listener.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                Subscribe annotation = method.getAnnotation(Subscribe.class);
                if (annotation == null || method.isBridge() || method.isSynthetic())
                    continue;

                if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 1
                        || !HexalonEvent.class.isAssignableFrom(method.getParameterTypes()[0])) {
                    throw new IllegalArgumentException("@Subscribe method " + type.getName() + "#"
                            + method.getName() + " must be non-static and take exactly one HexalonEvent parameter");
                }

                method.setAccessible(true);
                found.add(new Handler(owner, listener, method, method.getParameterTypes()[0],
                        annotation.priority(), annotation.ignoreCancelled()));
            }
        }

        if (found.isEmpty()) {
            logger.warn("{} subscribed {} but it has no @Subscribe methods.", owner.getName(),
                    listener.getClass().getName());
            return;
        }

        handlers.addAll(found);
        handlers.sort(Comparator.comparing(Handler::priority));
    }

    @Override
    public void unsubscribe(Object listener) {
        handlers.removeIf(handler -> handler.listener() == listener);
    }

    @Override
    public void unsubscribeAll(Plugin owner) {
        handlers.removeIf(handler -> handler.owner() == owner);
    }

    @Override
    public <T extends HexalonEvent> T call(T event) {
        for (Handler handler : handlers) {
            if (!handler.eventType().isInstance(event))
                continue;
            if (handler.ignoreCancelled() && event instanceof CancellableEvent cancellable && cancellable.isCancelled())
                continue;

            try {
                handler.method().invoke(handler.listener(), event);
            } catch (InvocationTargetException error) {
                logger.error("{} threw an exception while handling {}", handler.owner().getName(),
                        event.getClass().getSimpleName(), error.getCause());
            } catch (IllegalAccessException error) {
                logger.error("Could not invoke {}", handler.method(), error);
            }
        }
        return event;
    }
}
