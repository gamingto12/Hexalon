package me.gamingto12.api.event;

import lombok.Getter;
import lombok.Setter;

/** An event whose default behavior can be prevented by a listener. */
@Setter
@Getter
public abstract class CancellableEvent extends HexalonEvent
{
    private boolean cancelled;
}