package me.gamingto12.hexalon.util;

import org.bukkit.entity.Player;


/**
 * A player's account name and display name, both as plain text.
 *
 * @param username    the account name, e.g. {@code Steve}
 * @param displayName the display name without formatting, e.g. {@code [Admin] Steve}
 */
public record PlayerNames(String username, String displayName)
{
    public static PlayerNames of(Player player)
    {
        String username = player.getName();
        String display = Text.plainText(player.displayName()).strip();
        return new PlayerNames(username, display.isEmpty() ? username : display);
    }

    /** @return the display name if {@code useDisplayName}, otherwise the account name. */
    public String preferred(boolean useDisplayName)
    {
        return useDisplayName ? displayName : username;
    }
}