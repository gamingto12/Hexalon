package me.gamingto12.api.event;

import lombok.Getter;
import me.gamingto12.api.link.LinkedAccount;

/**
 * Fired after a Minecraft and a Discord account were unlinked. It may be dispatched from a
 * non-server thread, so schedule onto the server thread before touching the Bukkit API.
 */
@Getter
public final class AccountUnlinkedEvent extends HexalonEvent
{
    private final LinkedAccount account;

    public AccountUnlinkedEvent(LinkedAccount account)
    {
        this.account = account;
    }

}
