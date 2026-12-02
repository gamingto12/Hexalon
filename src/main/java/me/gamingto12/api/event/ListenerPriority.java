package me.gamingto12.api.event;

/** Order in which listeners run: {@link #LOWEST} first, {@link #MONITOR} last. */
public enum ListenerPriority
{
    LOWEST,
    LOW,
    NORMAL,
    HIGH,
    HIGHEST,
    /** For observing the final outcome; listeners should not modify the event. */
    MONITOR
}